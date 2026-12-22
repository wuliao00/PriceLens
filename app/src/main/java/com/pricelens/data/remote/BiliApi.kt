package com.pricelens.data.remote

import com.pricelens.util.ContentRisk
import com.pricelens.util.ContentRiskRules
import com.pricelens.util.LogT
import com.pricelens.util.WbiSigner
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/**
 * §6.1 B站评测聚合：api.bilibili.com wbi 签名搜索（无需 headless）。
 */
@Singleton
class BiliApi @Inject constructor(private val client: ApiClient) {

    data class BiliVideo(
        val title: String,        // 原始标题（含 b 站 em 标签已剥离）
        val cleanTitle: String,   // 关键词高亮用纯文本
        val author: String,
        val play: Long,
        val pic: String,
        val bvid: String,
        /**
         * 发布时间（epoch 秒）。§十一 详情页的「近半年」筛选要用它。
         * 接口没给（或走 L2 缓存的旧条目没有该字段）时为 0 —— 0 的含义是"不知道"，
         * 不是"1970 年"：筛选逻辑必须保留 0，否则开关一按列表就空。
         */
        val pubdate: Long = 0,
        /** 内容风险判定（诚实豆沙包思路轻量版：商单/夸大宣传标记） */
        val risk: ContentRisk = ContentRisk.NONE
    )

    /** wbi key 会随版本轮换，进程内缓存一份 */
    @Volatile private var cachedKeys: Pair<String, String>? = null

    /**
     * F4（2026-09-29）：两条塌缩点一起收口——
     *  1. `getJson`（可空桥）→ `getJsonResult`（四态），Blocked/Network 冒泡；
     *  2. **业务码 `code` 终于被读**（以前完全不看，`code=-412` 风控与"这关键词真没视频"
     *     在下游同为 `emptyList()`，于是 B站徽标写「正常」、页面写「请先搜索商品」）。
     *     对齐桌面端 `desktop/src/main/crawlers/bilibili.js:114-116`。
     * 现在空列表只剩一种含义：B站答了我们，且 result 里确实没有视频。
     */
    suspend fun searchVideos(keyword: String, page: Int = 1): List<BiliVideo> {
        var keys = cachedKeys
        if (keys == null) {
            val nav = fetchWbiKeys()
            nav.toSourceFailure()?.let { throw it }
            keys = (nav as? CrawlerResult.Success)?.data
                ?: throw SourceUnreachableException("B站 wbi 签名密钥不可得（nav 未返回 wbi_img）")
            cachedKeys = keys
        }
        val signed = WbiSigner.sign(
            mapOf(
                "search_type" to "video",
                "keyword" to keyword,
                "page" to page.toString(),
                "platform" to "pc"
            ),
            keys.first, keys.second
        )
        val query = signed.entries.joinToString("&") { (k, v) ->
            k + "=" + java.net.URLEncoder.encode(v, "UTF-8")
        }
        // 未登录态注入随机 buvid3 设备指纹 + Referer，降低 -412 风控概率（与桌面版一致）
        val cookie = "buvid3=${randomBuvid()}; b_nut=${System.currentTimeMillis() / 1000}"
        val net = client.getJsonResult(
            "https://api.bilibili.com/x/web-interface/wbi/search/type?$query",
            referer = "https://www.bilibili.com",
            cookie = cookie
        )
        net.toSourceFailure()?.let { throw it }
        val body = (net as? CrawlerResult.Success)?.data ?: return emptyList()
        return parseSearchResponse(body)
    }

    companion object {
        /** 字幕条数上限：再长的转录稿也只会把 token 烧光，不会让判案更准 */
        private const val MAX_SUBTITLE_LINES = 1600

        /** 字幕字符预算：判案看"讲法"，40k 字够用（约 1.5~2 万 token） */
        private const val MAX_SUBTITLE_CHARS = 40_000

        /**
         * 纯解析（无网络），供夹具单测覆盖——与 `DangdangApi`/`SmzdmApi`/`GwdangApi`/`ShihuoApi`
         * 的 `parseSearchPage` 同一套约定（`data/remote` 靠夹具测，不靠 ktlint/风格门禁用例）。
         *
         * F16 顺带收口（与 F4 同一处塌缩）：**业务码 `code` 必须读**。
         * 修复前这里完全不看 `code`，于是 `code=-412`（风控）/签名失效 与"这关键词真没视频"
         * 在下游同为 `emptyList()`，B站徽标因此能写成「正常」。桌面端一直是看的
         * （`desktop/src/main/crawlers/bilibili.js:114-116`），本函数把两端拉平。
         *
         *  - `code != 0` → 抛 [CrawlerBlockedException]（不是空结果）
         *  - `code == 0` 且无 `data.result` → 空表（够着了、确实 0 条）
         *  - 非 JSON 响应体 → `JSONObject` 抛错，由上层同样记为失败
         */
        fun parseSearchResponse(body: String): List<BiliVideo> {
            val json = JSONObject(body)
            val code = json.optInt("code")
            if (code != 0) {
                LogT.w("B站搜索接口业务码异常 code=$code message=${json.optString("message")}")
                throw CrawlerBlockedException("B站接口业务码 code=$code ${json.optString("message")}".trim())
            }
            val rows = json.optJSONObject("data")?.optJSONArray("result") ?: return emptyList()

            val videos = mutableListOf<BiliVideo>()
            for (i in 0 until rows.length()) {
                val item = rows.optJSONObject(i) ?: continue
                val rawTitle = item.optString("title")
                    .replace(Regex("<[^>]+>"), "")
                    .replace("&quot;", "\"").replace("&amp;", "&")
                val tags = item.optString("tag")
                val union = item.optInt("is_union_video") == 1
                videos += BiliVideo(
                    title = rawTitle,
                    cleanTitle = rawTitle,
                    author = item.optString("author"),
                    play = item.optLong("play"),
                    pic = if (item.optString("pic").startsWith("http"))
                        item.optString("pic") else "https:${item.optString("pic")}",
                    bvid = item.optString("bvid"),
                    // §十一 详情页「近半年」筛选：接口没给 pubdate 时落 0（"不知道"，不是 1970）
                    pubdate = item.optLong("pubdate"),
                    risk = ContentRiskRules.assess("$rawTitle $tags", union)
                )
            }
            return videos
        }
    }

    /**
     * wbi 密钥取数：返回四态而不是 `Pair?`。
     * nav 拿不到（域名被拒/断网）冒泡失败；拿到了但没有 `wbi_img` 属"够着了但内容无效"→ [CrawlerResult.Empty]。
     */
    private suspend fun fetchWbiKeys(): CrawlerResult<Pair<String, String>> {
        // nav 未登录也返回 wbi_img（注意字段名是 wbi_img，不是 wbi）
        val net = client.getJsonAllowCacheResult("https://api.bilibili.com/x/web-interface/nav")
        net.toSourceFailure()?.let { throw it }
        val body = (net as? CrawlerResult.Success)?.data ?: return CrawlerResult.Empty
        val wbi = runCatching { JSONObject(body) }.getOrNull()
            ?.optJSONObject("data")?.optJSONObject("wbi_img") ?: return CrawlerResult.Empty
        val imgKey = wbi.optString("img_url").substringAfterLast('/').substringBefore('.')
        val subKey = wbi.optString("sub_url").substringAfterLast('/').substringBefore('.')
        if (imgKey.isEmpty() || subKey.isEmpty()) return CrawlerResult.Empty
        return CrawlerResult.Success(imgKey to subKey)
    }

    private fun randomBuvid(): String =
        java.security.MessageDigest.getInstance("MD5")
            .digest((Math.random().toString() + System.currentTimeMillis()).toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ==================== 2026-12 AI 恰饭鉴定：单条视频的判案材料 ====================
    //
    // 以下整段移植自开源项目「诚实豆沙包」`overlay/collect.ts` 的抓取链路（原版跑在 B 站
    // 页面上下文、自带登录 cookie；这里是未登录态，所以每个接口都可能失败 —— 因此
    // 每一环都只"尽力而为"，失败写进 [BiliVideoDetail.errors]，不阻断整条链）：
    //  1. view 接口 → 标题/简介/UP 主/发布时间/时长/cid/互动数据（判案的核心材料）
    //  2. tags 接口 → 标签（辅助判定"是不是评测视频"）
    //  3. related 接口 → 相关视频（同期撞车簇：同产品同方向的测评扎堆 = 商单 campaign 的环境证据）
    //  4. player/wbi/v2 → 字幕轨列表（wbi 签名版才能拿到完整轨；免签名 /x/player/v2 只有残缺预览轨）
    //  5. 字幕 JSON（常在 aisubtitle.hdslb.com，无 CORS 头，故必须端侧下载）

    /**
     * 抓单条视频的完整判案材料。
     *
     * 不抛异常（除非连 view 都拿不到 —— 那就等于"这条视频没法鉴定"）：
     * 字幕/标签/相关视频任一缺失都只是"材料不全"，判案仍可降级进行。
     */
    suspend fun fetchVideoDetail(bvid: String): BiliVideoDetail {
        val errors = mutableListOf<String>()
        val cookie = "buvid3=${randomBuvid()}; b_nut=${System.currentTimeMillis() / 1000}"

        val viewJson = fetchJsonObject(
            "https://api.bilibili.com/x/web-interface/view?bvid=$bvid",
            cookie = cookie,
            errors = errors,
            label = "view"
        ) ?: throw SourceUnreachableException("B站 view 接口不可得，无法鉴定 $bvid")
        val data = viewJson.optJSONObject("data") ?: JSONObject()

        val cid = data.optLong("cid")
        val title = data.optString("title")
        val desc = data.optString("desc")
        val owner = data.optJSONObject("owner")?.optString("name").orEmpty()
        val pubdate = data.optLong("pubdate")
        val durationSec = data.optLong("duration")
        val stat = data.optJSONObject("stat")

        val tags = fetchJsonArray(
            "https://api.bilibili.com/x/tag/archive/tags?bvid=$bvid",
            cookie = cookie,
            errors = errors,
            label = "tags"
        )?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("tag_name") }
        }.orEmpty()

        val related = fetchJsonArray(
            "https://api.bilibili.com/x/web-interface/archive/related?bvid=$bvid",
            cookie = cookie,
            errors = errors,
            label = "related"
        )?.let { arr ->
            (0 until minOf(arr.length(), 12)).mapNotNull { i ->
                val item = arr.optJSONObject(i) ?: return@mapNotNull null
                BiliRelatedVideo(
                    title = item.optString("title"),
                    owner = item.optJSONObject("owner")?.optString("name").orEmpty(),
                    pubdate = item.optLong("pubdate")
                )
            }
        }.orEmpty()

        var subtitleLang: String? = null
        var subtitles: List<BiliSubtitleLine>? = null
        if (cid > 0) {
            val tracks = fetchSubtitleTracks(bvid, cid, cookie, errors)
            // 轨道挑选：中文优先（zh-CN / zh-Hans / ai-zh），否则第一条
            val picked = tracks.firstOrNull { it.first.startsWith("zh") || it.first.startsWith("ai-zh") }
                ?: tracks.firstOrNull()
            if (picked != null) {
                subtitleLang = picked.second.ifEmpty { picked.first }
                subtitles = fetchSubtitleBody(picked.third, errors)
            }
        }

        return BiliVideoDetail(
            bvid = bvid,
            title = title,
            desc = desc,
            owner = owner,
            pubdate = pubdate,
            durationSec = durationSec,
            tags = tags,
            subtitles = subtitles,
            subtitleLang = subtitleLang,
            related = related,
            stats = stat?.let { BiliVideoStats.from(it) },
            errors = errors
        )
    }

    /** 字幕轨列表：`lan to (lanDoc, subtitleUrl)`；wbi 签名版失败就回落免签名版 */
    private suspend fun fetchSubtitleTracks(
        bvid: String,
        cid: Long,
        cookie: String,
        errors: MutableList<String>
    ): List<Triple<String, String, String>> {
        val urls = mutableListOf<String>()
        // 与 searchVideos 同一套 wbi 签名：先保证拿到 key，拿不到就只剩免签名端点
        runCatching {
            var keys = cachedKeys
            if (keys == null) {
                val nav = fetchWbiKeys()
                keys = (nav as? CrawlerResult.Success)?.data
                    ?: throw SourceUnreachableException("wbi 密钥不可得")
                cachedKeys = keys
            }
            val signed = WbiSigner.sign(
                mapOf("bvid" to bvid, "cid" to cid.toString()),
                keys.first, keys.second
            )
            val query = signed.entries.joinToString("&") { (k, v) ->
                "$k=" + java.net.URLEncoder.encode(v, "UTF-8")
            }
            urls += "https://api.bilibili.com/x/player/wbi/v2?$query"
        }.onFailure { errors += "player/wbi 签名失败：${it.message}" }
        urls += "https://api.bilibili.com/x/player/v2?bvid=$bvid&cid=$cid"

        for (url in urls) {
            val json = fetchJsonObject(url, cookie = cookie, errors = null, label = "player")
                ?: continue
            val list = json.optJSONObject("data")?.optJSONObject("subtitle")
                ?.optJSONArray("subtitles") ?: continue
            val tracks = (0 until list.length()).mapNotNull { i ->
                val s = list.optJSONObject(i) ?: return@mapNotNull null
                val lan = s.optString("lan")
                val raw = s.optString("subtitle_url")
                if (lan.isEmpty() || raw.isEmpty()) return@mapNotNull null
                val absolute = if (raw.startsWith("//")) "https:$raw" else raw
                Triple(lan, s.optString("lan_doc"), absolute)
            }
            if (tracks.isNotEmpty()) return tracks
        }
        errors += "该视频没有可用字幕轨（未登录态常见：AI 字幕需登录才下发）"
        return emptyList()
    }

    /** 字幕正文：`body[] {from, to, content}` → 带时间戳的行；超长时截断（成本与上下文都扛不住全量） */
    private suspend fun fetchSubtitleBody(
        url: String,
        errors: MutableList<String>
    ): List<BiliSubtitleLine>? {
        val net = client.getJsonResult(url, referer = "https://www.bilibili.com")
        net.toSourceFailure()?.let {
            errors += "字幕正文下载失败：${it.message}"
            return null
        }
        val body = (net as? CrawlerResult.Success)?.data ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val rows = json.optJSONArray("body") ?: return null
        val lines = (0 until minOf(rows.length(), MAX_SUBTITLE_LINES)).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val text = row.optString("content").trim()
            if (text.isEmpty()) return@mapNotNull null
            val seconds = row.optDouble("from", 0.0).toInt()
            BiliSubtitleLine(time = formatSubtitleTime(seconds), seconds = seconds, text = text)
        }
        // 字幕太长（长视频/转录稿）时按字符预算截断：判案只需要"讲法"，不需要全文
        val budget = StringBuilder()
        val kept = mutableListOf<BiliSubtitleLine>()
        for (line in lines) {
            if (budget.length + line.text.length > MAX_SUBTITLE_CHARS) {
                errors += "字幕过长，已截断到约 ${budget.length} 字"
                break
            }
            budget.append(line.text)
            kept += line
        }
        return kept
    }

    private suspend fun fetchJsonObject(
        url: String,
        cookie: String,
        errors: MutableList<String>?,
        label: String
    ): JSONObject? {
        val net = client.getJsonResult(url, referer = "https://www.bilibili.com", cookie = cookie)
        net.toSourceFailure()?.let {
            errors?.add("$label 接口失败：${it.message}")
            return null
        }
        val body = (net as? CrawlerResult.Success)?.data ?: run {
            errors?.add("$label 接口空响应")
            return null
        }
        val json = runCatching { JSONObject(body) }.getOrNull() ?: run {
            errors?.add("$label 接口返回非 JSON")
            return null
        }
        val code = json.optInt("code", -1)
        if (code != 0) {
            // 风控/参数错误都写进材料清单：UI 能告诉用户"为什么字幕拿不到"，而不是一句"失败"
            errors?.add("$label 业务码 code=$code ${json.optString("message")}".trim())
            return null
        }
        return json
    }

    private suspend fun fetchJsonArray(
        url: String,
        cookie: String,
        errors: MutableList<String>,
        label: String
    ): JSONArray? {
        val json = fetchJsonObject(url, cookie, errors, label) ?: return null
        return json.optJSONArray("data") ?: json.optJSONObject("data")?.optJSONArray("list")
    }

    private fun formatSubtitleTime(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return "%02d:%02d".format(m, s)
    }
}

/** 互动数据（判案里"数据面"的原始字段：播放/弹幕/评论/点赞/收藏/投币/转发） */
data class BiliVideoStats(
    val view: Long,
    val danmaku: Long,
    val reply: Long,
    val like: Long,
    val favorite: Long,
    val coin: Long,
    val share: Long
) {
    companion object {
        fun from(stat: JSONObject): BiliVideoStats = BiliVideoStats(
            view = stat.optLong("view"),
            danmaku = stat.optLong("danmaku"),
            reply = stat.optLong("reply"),
            like = stat.optLong("like"),
            favorite = stat.optLong("favorite"),
            coin = stat.optLong("coin"),
            share = stat.optLong("share")
        )
    }
}

/** 一条字幕：`time` 是给人看的 MM:SS，`seconds` 给跳转用（B站 `?t=` 认秒） */
data class BiliSubtitleLine(
    val time: String,
    val seconds: Int,
    val text: String
)

/** 相关视频（同期撞车簇的环境信号，只取标题/UP 主/发布时间三样） */
data class BiliRelatedVideo(
    val title: String,
    val owner: String,
    val pubdate: Long
)

/**
 * 单条视频的判案材料。`subtitles == null` 不是异常，是"降级模式"：
 * 没字幕只能依据简介与互动数据判，结论可信度低，UI 要如实说。
 */
data class BiliVideoDetail(
    val bvid: String,
    val title: String,
    val desc: String,
    val owner: String,
    val pubdate: Long,
    val durationSec: Long,
    val tags: List<String>,
    val subtitles: List<BiliSubtitleLine>?,
    val subtitleLang: String?,
    val related: List<BiliRelatedVideo>,
    val stats: BiliVideoStats?,
    val errors: List<String>
) {
    val hasSubtitles: Boolean get() = !subtitles.isNullOrEmpty()
}
