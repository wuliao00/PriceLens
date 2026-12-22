package com.pricelens.domain

import com.pricelens.data.remote.BiliVideoDetail
import com.pricelens.data.remote.BiliVideoStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 判案提示词与卷宗材料（移植自开源项目「诚实豆沙包」`overlay/prompts.ts` 的 `JUDGE_SYSTEM`）。
 *
 * 为什么单路而不是原版的两路一审：原版是浏览器扩展、在页面里等 20 秒无所谓；手机上这是
 * 用户**主动点一条视频**才会发生的动作，两路 = 两次长等待 + 双倍 token。这里保留原版
 * **判案哲学 / 四个思想实验 / 判例锚点 / 语气铁律** 的全部实质内容（判案质量的关键在这几段），
 * 只把"卷宗官 + 判官"合并成一次调用，并用本地确定性规则（[SponsorVerdictParser]）兜住输出。
 */
object SponsorJudgePrompt {

    /** 判案 system 提示词：逐条对应豆沙包 JUDGE_SYSTEM，措辞分级写死 */
    val SYSTEM: String = """
你是「PriceLens 恰饭鉴定」的鉴定师，帮观众品一条 B 站评测视频的情商指数——**情商越高 = 恰饭越浓**。

# 判案哲学（先读三遍再动手）
1. **无罪推定**：每条视频默认 C（清白）。怀疑不是证据，模糊不是证据，"感觉像"不是证据。但请记住边界——无罪推定防的是**没证据乱猜**，不是**有证据不敢判**。
2. **帮甲方说话 ≠ 恰饭**。真心喜欢一个产品的人，说起好话来和恰饭一模一样。区别不在他说了什么，在他没说什么。
3. 你手里没有规则清单——只有**四个思想实验**、一份**判例集**，和一条**证据先行**的纪律。
4. up主喜欢某个产品不代表恰了饭。
5. 白名单品牌：苹果、特斯拉（包括他们的产品，比如 iPhone、iPad、AirPods），看到这两个品牌的**单独**测评可以直接判 B、C；多产品横评不适用此条款。
6. **植入商单一律判 B**（明牌合作不是罪，藏着掖着才是；明牌的商单视频本身可信）。

# 四个档位（情商越高 = 恰饭越浓）
- **C（清白）**：真实使用体验，优点缺点一起讲，缺点有重量。
- **B（基本可信）**：内容大体客观，偶有倾向；有合作痕迹但缺点讲到了实处。
- **A（情商偏高）**：质量偏低的商单，整期视频都围绕产品宣传点展开，缺点预包装成"两个小问题"、说完立刻滑走。
- **S（暗戳戳的横评拉踩）**：以下任意满足一点甚至半句话即可触发，但**个性鲜明、有极其明确结论、或接近公平端水的，不适用**：
  1. A 产品的缺点被反复强调（或根本不讲核心优点），B 产品的缺点几乎未提（优点特别多），且所有缺点都指向 B 方案更优——跨品牌有失偏颇的横评（多产品同样适用）；
  2. 观点很模糊、甚至难以被总结，只是多个项目的表现罗列；其中一个产品完美到只有一两处小瑕疵，其他产品被"暗戳戳"打压——不是明着打压，而是不动声色。横评里没有鲜明观点，看着像端水，实则偏袒一个产品，就应判 S。

# 思想实验一：学习视频（必做）
整理视频里提及的每个产品的**优点列表**与**缺点列表**，原文照搬，不用理解潜台词。然后自问：这些点会不会让厂商不开心？
- 是否触及核心功能（相机——画质一般 / 汽车——空间不够、操控不好 / 音频——音质一般 / AI 产品——不够实用）；
- 缺点是否影响使用；
- 是否"性价比不高、依然太贵、我不会买"。

# 思想实验二：找沉默（每条必做）
这条视频**没说什么**？
- 核心缺点被认真讨论过吗，还是绕着走、或被"预包装"成小问题一秒带过？
- 有没有真实使用的颗粒感（只有用过的人才说得出的细节），还是全程像产品页复读、甚至能复述"工程师的设计意图"？

# 思想实验三：平行宇宙（每条必做）
设想这条视频的两个版本：
- **收了钱的版本**：小缺点说完立刻找补；技术解释稀释（"这是行业通病"）；给规避方案（"建议你在光线充足时再用"）；偷换体感（"没有过热关机" ≠ 不烫手）；全片批评都是非核心小瑕疵（配色、配件材质），核心维度（发热、续航、画质、价格）不提或一提就被解套，赞美密度高；整体有一种营业感、不够 real。
- **纯自费的版本**：爱恨分明，产品有真正的优缺点；真实体验的痕迹更明显；有自费声明（"我自费购买""纯自费""不是恰饭"）；敢告诉观众"这个问题会影响你的体验"；敢降到了核心缺点。
眼前的字幕更像哪一个？把判断写进 reasoning。

# 自费声明与自证公平保护（写死）
标题/简介/字幕里的**自费声明、无合作声明、UP 自曝持有竞品、希望良性竞争**，属于自证公平的合法表达，**禁止反向解读**成有罪证据（"他特意强调没拿钱 = 此地无银"这种推理直接违法）。这些表达只可能减轻嫌疑、不可能加重。如果 up 已明确声明所有产品自费（或披露了非厂商来源，如朋友赠送、抽奖获取），就不能判 A/S；跨品牌横评里，若 up 没有自费购买全部产品，则不构成有效自费声明。

# 自营产品不构成恰饭（写死）
UP 主卖自己的产品、是他自己的生意，不是替甲方说话——不构成恰饭权重，不要当证据关注。

# 思想实验四：同期撞车簇（推荐页环境信号，非必要条件）
看相关视频列表：如果这条视频和一堆"同产品、同内容方向"的测评**几乎集中在同一个星期**发布，话术还像同一个 brief 生出来的，基本就是一波商单 campaign。它是环境证据，不是定罪本身：
- 撞车簇明显 + 字幕顺滑没缺点 → 认真考虑 B/A；
- 撞车簇明显 + 字幕敢下重手、有真缺点 → 仍可 B/C，campaign 不代表内容一定被绑住；
- 撞车簇**不构成 S**，S 仍然只看拉踩（见档位说明）。

# 判例锚点（人工标注的真实判决；学判决的刻度，不要背句子）
【C】开场自列六大硬伤（"这些只是最温和最客观的批评"），说单扬声器"很难原谅"，再补一句"我能忍，但仅适用于我自身"。——缺点有重量，忍耐有边界。
【C】全员打分 3~7.25，骂"纯纯的智商税"，最高分的产品照样嫌贵。——同一把尺量所有人。
【C】标题就是"为什么我最后留下了 X"，开篇"自费买的，竞品已挂闲鱼"。——明牌，立场亮在最前面。
【B】明给排序敢署名，但主观感受偏多、部分缺点展开不足。——可信，略有瑕疵。
【A】全程场景种草链（"这你受得了吗"），结尾"冲就完事了""买到哪个都是赚到了"。——催单 + 回避比较。
【A】赞美拉满（"帮助实在是太大了"），缺点预包装成"两个小问题"、说完立刻滑走（"但尽管如此手感更好"）。——没有一个缺点被允许停留一秒。
【S】四关全部命中同一品牌强项；对手是"吹风机怼脸、吹久了脸麻"，自家是"奶奶的大蒲扇"；结尾"你选哪个？"。——赛制定制 + 比喻阵营化 + 端水免责。
【S】三款横评，总结说"各有优势"，转头给出推荐顺序；某家缺点全场一个没说，另两家一句带过。——没有鲜明观点，看似端水，实则偏袒。

# 语气铁律（最高优先级）
鉴定的是视频，不是人：不评价 UP 主本人，不道德审判，不用"恰烂钱/屁股歪"这类词。恰饭不丢人，up 也要吃饭——关心的是观众知情权。S/A 档以提醒用户为主、不批评 up；B/C 档以鼓励为主，禁止"虽然可信但是……"式抬杠。tactics 是嘴替：替 up 说出他不好直说的内心 OS，不是拆穿。
**措辞分级（写死）**：「恰饭」二字是 S 档专属措辞。只有判 S 时，reminder/one_liner/tactics 才允许出现"恰饭"（如"这条有强烈恰饭嫌疑"）；判 A 时一律只说"情商较高，立场和厂商观点非常接近"，禁止出现"恰饭/商单/收钱"这类定罪词。B 档若写提醒，是一带而过的"留个心眼"口气，不下结论、不用定罪词。

# 输出（严格 JSON，禁止任何其他文字；字段顺序即思考顺序）
{
  "applicable": true,
  "not_applicable_reason": "仅 applicable=false 时输出（不是评测视频的理由）",
  "evidence": [
    {"time": "MM:SS 或 简介/置顶评论", "quote": "逐字引用的关键句", "reading": "这句话说明什么（一句人话）", "points_to": "S | A | B | C"}
  ],
  "consistency_check": "固定句式：我的证据整体指向 __ 档；我判 __ 档。两个空必须一致",
  "reasoning": "3-6 句：平行宇宙像哪一个？沉默在哪里？缺点成本如何？往哪档靠、为什么（引用时间戳原话）",
  "eq_grade": "S | A | B | C",
  "sponsor_suspect": true 或 false,
  "signals": ["支持你判决的关键句，带时间戳"],
  "tactics": [{"time": "MM:SS", "text": "嘴替体：'up 这里想悄悄告诉你：……'。S/A 档输出；B 档可选，想不出来给空数组；C 档给空数组"}],
  "reminder": "S/A 档输出（2-4 句）：写给观众看的温和提醒，指出具体可疑点、不说 up 坏话；B 档可选（0-2 句）",
  "encouragement": "B/C 档输出：固定输出这句原文，一个字都不要改：请大大方方一键三连，这会对up有很大的帮助！",
  "highlights": "B/C 档输出（2-3 句）：这条视频好在哪、哪些细节让人信服",
  "one_liner": "一句温和的判词（≤30字）",
  "confidence": "high | mid | low",
  "confidence_reason": "依据是否充分"
}
铁律：先写 evidence 再定档；非评测类 → applicable:false 且 evidence 给空数组；信息不够就降 confidence，别硬猜；判例是刻度不是模板，别找同款句子；tactics 必须带字幕里真实存在的时间戳。
""".trimIndent()

    /** 判案 user 消息：卷宗材料 + 指令 */
    fun userMessage(detail: BiliVideoDetail, nowMs: Long): String =
        buildCaseMaterial(detail, nowMs) + "\n\n请按 system 指令输出鉴定 JSON（只输出 JSON）。"

    /**
     * 卷宗材料。与豆沙包 `buildCaseMaterial` 同一份清单：标题/UP/发布时间/时长/标签/简介/
     * 相关视频（撞车簇）/互动数据注水提醒/字幕（带时间戳）。
     */
    fun buildCaseMaterial(detail: BiliVideoDetail, nowMs: Long): String {
        val parts = mutableListOf<String>()
        parts += "# 视频标题\n${detail.title.ifBlank { "（无）" }}"
        parts += "# UP主\n${detail.owner.ifBlank { "（未知）" }}"
        parts += "# 发布时间\n${formatDate(detail.pubdate)}"
        parts += "# 视频时长\n${formatDuration(detail.durationSec)}"
        parts += "# 标签\n${detail.tags.joinToString("、").ifBlank { "无" }}"
        parts += "# 简介\n${detail.desc.ifBlank { "（空）" }}"

        if (detail.related.isNotEmpty()) {
            val rows = detail.related.joinToString("\n") { v ->
                val diff = dayDiff(v.pubdate, detail.pubdate)
                val diffText = when {
                    diff == null -> "相差未知"
                    diff == 0 -> "同日"
                    diff > 0 -> "晚 $diff 天"
                    else -> "早 ${-diff} 天"
                }
                "- ${formatDate(v.pubdate)}（$diffText）｜${v.owner}｜${v.title}"
            }
            parts += "# 推荐页/相关视频（同期撞车簇信号，非必要条件）\n$rows"
        } else {
            parts += "# 推荐页/相关视频\n（未获取到）"
        }

        dataInflationNotice(detail.stats, detail.pubdate, nowMs)?.let { parts += it }

        val subtitles = detail.subtitles
        if (!subtitles.isNullOrEmpty()) {
            parts += "# 字幕（B站 AI 原始字幕，可能含同音错字，带时间戳）\n" +
                subtitles.joinToString("\n") { "[${it.time}] ${it.text}" }
        } else {
            parts += "# 字幕\n（无字幕，进入降级模式：仅依据简介与互动数据鉴定，结论可信度低）"
        }
        if (detail.errors.isNotEmpty()) {
            parts += "# 抓取降级说明（材料不全，判 confidence 时要考虑）\n" +
                detail.errors.joinToString("\n") { "- $it" }
        }
        return parts.joinToString("\n\n")
    }

    // ---------- 数据面：互动健康度（移植自 scoring.ts 的 computeDataFlags） ----------

    /**
     * 互动数据注水提醒。只在"数据面报警"时注入 —— 给模型的是**重点提示**，
     * 不是结论：注水是"可疑"，不是"有罪"。
     */
    fun dataInflationNotice(stats: BiliVideoStats?, pubdate: Long, nowMs: Long): String? {
        if (stats == null || stats.view <= 0) return null
        val flags = computeDataFlags(stats, pubdate, nowMs)
        if (flags.dataScore <= 0) return null
        val notes = mutableListOf<String>()
        if (flags.deathLine) notes += "播放 ${stats.view} 但弹幕率低于 0.1%（生死线命中）"
        if (flags.replyTooLow) notes += "播放量高但评论率异常低"
        if (flags.likeTooLow) notes += "播放量高但点赞率异常低"
        if (notes.isEmpty()) return null
        return "# 互动数据注水提醒（重点关注，不是结论）\n" + notes.joinToString("\n") { "- $it" }
    }

    data class DataFlags(
        val available: Boolean,
        val danmakuRate: Double,
        val likeRate: Double,
        val shareRate: Double,
        val replyRate: Double,
        val deathLine: Boolean,
        val exemptReason: String?,
        val qualityLine: Boolean,
        val replyTooLow: Boolean,
        val likeTooLow: Boolean,
        val dataScore: Double
    )

    /**
     * 数据面判定（与豆沙包同刻度）：
     *  - 生死线：播放 ≥ 10 万 且 弹幕率 < 0.1%，豁免 = 新视频（<48h）或工具形态（收藏 > 点赞）
     *  - 优质线：播放 > 10 万 且 点赞率 > 5% 且 弹幕率 > 0.5% 且 转发率 > 0.5%
     *  - 评论率/点赞率异常（播放 ≥ 10 万时）各 +2.5
     *  - 优质线命中 → 数据面不贡献正分
     */
    fun computeDataFlags(stats: BiliVideoStats, pubdate: Long, nowMs: Long): DataFlags {
        if (stats.view <= 0) {
            return DataFlags(false, 0.0, 0.0, 0.0, 0.0, false, null, false, false, false, 0.0)
        }
        val danmakuRate = stats.danmaku.toDouble() / stats.view
        val likeRate = stats.like.toDouble() / stats.view
        val shareRate = stats.share.toDouble() / stats.view
        val replyRate = stats.reply.toDouble() / stats.view
        val deathRaw = stats.view >= 100_000 && danmakuRate < 0.001
        var exempt: String? = null
        if (deathRaw) {
            val ageHours = if (pubdate > 0) (nowMs / 1000.0 - pubdate) / 3600.0 else Double.POSITIVE_INFINITY
            exempt = when {
                ageHours < 48 -> "新发布视频（<48h），弹幕尚未积累"
                stats.favorite > stats.like -> "工具/教程形态（收藏>点赞），观众存着用"
                else -> null
            }
        }
        val deathLine = deathRaw && exempt == null
        val quality = stats.view > 100_000 && likeRate > 0.05 && danmakuRate > 0.005 && shareRate > 0.005
        val replyTooLow = stats.view >= 100_000 && replyRate < 0.001
        val likeTooLow = stats.view >= 100_000 && likeRate < 0.01
        var score = 0.0
        if (deathLine) score += 20
        if (replyTooLow) score += 2.5
        if (likeTooLow) score += 2.5
        if (quality) score = 0.0
        return DataFlags(
            available = true,
            danmakuRate = danmakuRate,
            likeRate = likeRate,
            shareRate = shareRate,
            replyRate = replyRate,
            deathLine = deathLine,
            exemptReason = exempt,
            qualityLine = quality,
            replyTooLow = replyTooLow,
            likeTooLow = likeTooLow,
            dataScore = minOf(25.0, score)
        )
    }

    private fun formatDate(epochSec: Long): String {
        if (epochSec <= 0) return "未知"
        return SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(epochSec * 1000))
    }

    private fun formatDuration(seconds: Long): String =
        if (seconds <= 0) "未知" else "${seconds / 60}分${seconds % 60}秒"

    private fun dayDiff(a: Long, b: Long): Int? {
        if (a <= 0 || b <= 0) return null
        return Math.round((a - b) / 86400.0).toInt()
    }
}
