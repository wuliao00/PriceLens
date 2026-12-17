package com.pricelens.data.remote

import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 京东联盟开放平台「官方精选」条目（jd.union.open.goods.jingfen.query 的展示投影）。 */
data class JdOfficialItem(
    val skuId: String,
    val title: String,
    val priceText: String,
    val couponText: String?,
    val commissionRate: String?,
    val imageUrl: String?
)

/** 官方接口返回的业务错误（code != 200）；message 会直接展示给用户，不含密钥。 */
class JdUnionApiException(val code: Int, message: String) : Exception(message)

/**
 * 京东联盟官方 API 客户端（2026-12 接入）。
 *
 * 只用联盟给本应用签发的 appkey/secretkey（本机加密保存），走官方 `api.jd.com/routerjson`；
 * **不抓商品页**。当前用已开通的基础权限包里的 `jd.union.open.goods.jingfen.query`（联盟精选商品池：
 * 实时热销榜/数码家电/超市等频道），不需要额外流量证明。关键词商品查询接口 `goods.query` 仍待京东审批，
 * 审批通过前本类不会调用它。
 *
 * 签名规则（官方）：除 sign 外的系统参数与业务参数按参数名升序拼接为 k1v1k2v2…，
 * sign = MD5(secret + 拼接串 + secret).toUpperCase()。
 */
object JdUnionOfficialApi {
    private const val ENDPOINT = "https://api.jd.com/routerjson"
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** 与官方文档一致的签名（纯函数，JVM 可测）。 */
    fun sign(params: Map<String, String>, secret: String): String {
        val joined = StringBuilder()
        for (key in params.keys.sorted()) joined.append(key).append(params.getValue(key))
        return md5(secret + joined.toString() + secret).uppercase(Locale.US)
    }

    internal fun md5(text: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    /**
     * 拉取京东联盟精选商品池某一频道的前 [pageSize] 条。
     * 网络/解析失败抛异常；调用方在 IO 线程执行并转成 UI 状态。
     */
    @Throws(Exception::class)
    fun fetchJingfen(appKey: String, appSecret: String, pid: String?, eliteId: Int = 22, pageSize: Int = 6): List<JdOfficialItem> {
        val biz = JSONObject().put(
            "goodsReq",
            JSONObject()
                .put("eliteId", eliteId)
                .put("pageIndex", 1)
                .put("pageSize", pageSize.coerceIn(1, 50))
                .apply { if (!pid.isNullOrBlank()) put("pid", pid) }
        ).toString()
        val params = linkedMapOf(
            "method" to "jd.union.open.goods.jingfen.query",
            "app_key" to appKey,
            "timestamp" to java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(java.util.Date()),
            "format" to "json",
            "v" to "1.0",
            "sign_method" to "md5",
            "360buy_param_json" to biz
        )
        val form = FormBody.Builder()
            .apply {
                for ((k, v) in params) add(k, v)
                add("sign", sign(params, appSecret))
            }
            .build()
        val request = Request.Builder().url(ENDPOINT).post(form).build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw JdUnionApiException(-1, "京东接口 HTTP ${resp.code}")
            return parseJingfen(body)
        }
    }

    /** 解析 `{"jd_union_open_goods_jingfen_query_responce":{"code":"0","queryResult":"{...}"}}`。 */
    internal fun parseJingfen(body: String): List<JdOfficialItem> {
        val root = JSONObject(body)
        val outer = root.keys().asSequence().mapNotNull { root.optJSONObject(it) }.firstOrNull()
            ?: throw JdUnionApiException(-2, "京东接口返回格式异常")
        val qr = outer.optString("queryResult")
        val inner = if (qr.isNotBlank()) JSONObject(qr) else outer
        val code = inner.optInt("code", -1)
        if (code != 200) {
            val msg = inner.optString("message").ifBlank { "京东接口返回 code=$code" }
            throw JdUnionApiException(code, msg)
        }
        val data = inner.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<JdOfficialItem>(data.length())
        for (i in 0 until data.length()) {
            val o = data.optJSONObject(i) ?: continue
            val priceInfo = o.optJSONObject("priceInfo")
            val price = priceInfo?.optString("price")?.takeIf { it.isNotBlank() && it != "null" }
                ?: priceInfo?.optString("lowestPrice")?.takeIf { it.isNotBlank() && it != "null" }
                ?: continue
            val title = o.optString("skuName").ifBlank { o.optString("brandName") }.ifBlank { "商品 ${o.optString("skuId")}" }
            val discounts = o.optJSONObject("couponInfo")?.optJSONArray("couponList")
            var best = 0.0
            if (discounts != null) {
                for (j in 0 until discounts.length()) {
                    val d = discounts.optJSONObject(j)?.optDouble("discount", 0.0) ?: 0.0
                    if (d > best) best = d
                }
            }
            val rate = o.optJSONObject("commissionInfo")?.optDouble("commissionShare", Double.NaN)
            val img = o.optJSONObject("imageInfo")?.optJSONArray("imageList")
                ?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
            out.add(
                JdOfficialItem(
                    skuId = o.optString("skuId"),
                    title = title,
                    priceText = price,
                    couponText = if (best > 0.0) "券 ¥${trimNumber(best)}" else null,
                    commissionRate = if (rate != null && !rate.isNaN()) "${trimNumber(rate)}%" else null,
                    imageUrl = img
                )
            )
        }
        return out
    }

    private fun trimNumber(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else String.format(Locale.US, "%.2f", v)
}
