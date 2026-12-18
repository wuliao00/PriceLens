package com.pricelens.data.remote

import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 拼多多「多多进宝」官方搜索条目（pdd.ddk.goods.search 的展示投影）。金额均为元。 */
data class PddOfficialItem(
    val goodsId: String,
    val goodsSign: String,
    val title: String,
    val priceText: String,
    val normalPriceText: String?,
    val couponText: String?,
    val commissionRate: String?,
    val salesTip: String?,
    val imageUrl: String?
)

/** 拼多多开放平台返回的业务错误（error_response / 缺少 goods_search_response）。 */
class PddDdkApiException(val code: Int, message: String) : Exception(message)

/**
 * 拼多多开放平台「多多客」官方 API 客户端（2026-12 接入，2.9.4）。
 *
 * 走官方 `https://gw-api.pinduoduo.com/api/router` 的 `pdd.ddk.goods.search`：
 *  - 签名：MD5(client_secret + 按参数名升序拼接的 k+v + client_secret)，大写；
 *  - 公共参数：type / client_id / timestamp(Unix 秒) / data_type=JSON；
 *  - 业务参数：keyword / page / page_size(10–100) / sort_type / **pid**（已通过授权备案的推广位；
 *    实测该账号必须带授权 PID，带 custom_parameters 会 60001；参数名是 pid 不是 p_id）；
 *  - 返回 `goods_search_response.goods_list`：`min_group_price` / `coupon_discount` 单位为分，
 *    `promotion_rate` 为千分比（30 → 3%）。
 *
 * 密钥只来自本机 SecretStore，不打印、不上传至自有服务器。价格/券是多多进宝推广口径，不是 App 结算价。
 */
object PddDdkApi {
    private const val ENDPOINT = "https://gw-api.pinduoduo.com/api/router"
    private const val METHOD_SEARCH = "pdd.ddk.goods.search"
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** 官方签名（纯函数，JVM 可测）。 */
    fun sign(params: Map<String, String>, clientSecret: String): String {
        val joined = StringBuilder()
        for (key in params.keys.sorted()) joined.append(key).append(params.getValue(key))
        return md5(clientSecret + joined.toString() + clientSecret).uppercase(Locale.US)
    }

    internal fun md5(text: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    @Throws(Exception::class)
    fun search(keyword: String, clientId: String, clientSecret: String, pid: String, pageSize: Int = 10): List<PddOfficialItem> {
        val params = linkedMapOf(
            "type" to METHOD_SEARCH,
            "client_id" to clientId.trim(),
            "timestamp" to (System.currentTimeMillis() / 1000L).toString(),
            "data_type" to "JSON",
            "keyword" to keyword.trim(),
            "page" to "1",
            "page_size" to pageSize.coerceIn(10, 100).toString(),
            "sort_type" to "0",
            "pid" to pid.trim()
        )
        val form = FormBody.Builder()
            .apply {
                for ((k, v) in params) add(k, v)
                add("sign", sign(params, clientSecret.trim()))
            }
            .build()
        val request = Request.Builder().url(ENDPOINT).post(form).build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw PddDdkApiException(-1, "拼多多接口 HTTP ${resp.code}")
            return parseSearch(body)
        }
    }

    /** 解析 `goods_search_response`；`error_response` 抛带 sub_code 与 sub_msg 的业务异常。 */
    internal fun parseSearch(body: String): List<PddOfficialItem> {
        val root = JSONObject(body)
        root.optJSONObject("error_response")?.let { err ->
            val code = err.optInt("sub_code", err.optInt("error_code", -1))
            val msg = err.optString("sub_msg").ifBlank { err.optString("error_msg").ifBlank { "拼多多接口业务错误" } }
            throw PddDdkApiException(code, "[$code] $msg")
        }
        val resp = root.optJSONObject("goods_search_response")
            ?: throw PddDdkApiException(-2, "拼多多接口返回格式异常")
        val list = resp.optJSONArray("goods_list") ?: return emptyList()
        val out = ArrayList<PddOfficialItem>(list.length())
        for (i in 0 until list.length()) {
            val g = list.optJSONObject(i) ?: continue
            val priceCents = g.optLong("min_group_price", 0L)
            if (priceCents <= 0L) continue
            val normalCents = g.optLong("min_normal_price", 0L).takeIf { it > 0L }
            val couponCents = g.optLong("coupon_discount", 0L)
            val rate = g.optDouble("promotion_rate", Double.NaN)
            out.add(
                PddOfficialItem(
                    goodsId = g.optString("goods_id"),
                    goodsSign = g.optString("goods_sign"),
                    title = g.optString("goods_name").ifBlank { "商品 ${g.optString("goods_id")}" },
                    priceText = yuan(priceCents),
                    normalPriceText = normalCents?.let { yuan(it) },
                    couponText = if (couponCents > 0L) "券 ¥${yuan(couponCents)}" else null,
                    commissionRate = if (!rate.isNaN()) "${trimNumber(rate / 10.0)}%" else null,
                    salesTip = g.optString("sales_tip").takeIf { it.isNotBlank() },
                    imageUrl = g.optString("goods_thumbnail_url").ifBlank { g.optString("goods_image_url") }.takeIf { it.isNotBlank() }
                )
            )
        }
        return out
    }

    /** 分 → 元，去掉无意义的尾零（17800 → "178"，1990 → "19.9"，1999 → "19.99"）。 */
    internal fun yuan(cents: Long): String = trimNumber(cents / 100.0)

    private fun trimNumber(v: Double): String {
        val s = String.format(Locale.US, "%.2f", v)
        val t = s.trimEnd('0').trimEnd('.')
        return if (t.isEmpty() || t == "-") "0" else t
    }
}
