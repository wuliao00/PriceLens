package com.pricelens.data.remote

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 多多进宝官方搜索：签名确定性、金额分→元、佣金千分比→百分比、业务错误解析。 */
class PddDdkApiTest {

    @Test
    fun sign_sortsAndWrapsClientSecret() {
        assertEquals("5EE29085AF57D942F21F1C5BA3C2A90A", PddDdkApi.sign(mapOf("b" to "2", "a" to "1"), "s"))
    }

    @Test
    fun sign_isOrderIndependent() {
        val a = mapOf("type" to "pdd.ddk.goods.search", "client_id" to "abc", "timestamp" to "1", "keyword" to "耳机")
        val b = a.toList().reversed().toMap()
        assertEquals(PddDdkApi.sign(a, "sec"), PddDdkApi.sign(b, "sec"))
    }

    @Test
    fun parseSearch_mapsCentsAndPermilleRate() {
        val first = JSONObject()
            .put("goods_id", 1027892355002L)
            .put("goods_sign", "SIGN_A")
            .put("goods_name", "测试耳机")
            .put("min_group_price", 17800)
            .put("min_normal_price", 21900)
            .put("coupon_discount", 0)
            .put("promotion_rate", 30)
            .put("sales_tip", "6548")
            .put("goods_thumbnail_url", "https://img.example/a.jpg")
        val second = JSONObject()
            .put("goods_id", 2L)
            .put("goods_sign", "SIGN_B")
            .put("goods_name", "测试水杯")
            .put("min_group_price", 1990)
            .put("coupon_discount", 400)
            .put("promotion_rate", 186)
        val resp = JSONObject().put("total_count", 1000).put("goods_list", JSONArray().put(first).put(second))
        val items = PddDdkApi.parseSearch(JSONObject().put("goods_search_response", resp).toString())
        assertEquals(2, items.size)
        val a = items[0]
        assertEquals("1027892355002", a.goodsId)
        assertEquals("SIGN_A", a.goodsSign)
        assertEquals("测试耳机", a.title)
        assertEquals("178", a.priceText)
        assertEquals("219", a.normalPriceText)
        assertNull(a.couponText)
        assertEquals("3%", a.commissionRate)
        assertEquals("6548", a.salesTip)
        assertEquals("https://img.example/a.jpg", a.imageUrl)
        val b = items[1]
        assertEquals("19.9", b.priceText)
        assertEquals("券 ¥4", b.couponText)
        assertEquals("18.6%", b.commissionRate)
        assertNull(b.normalPriceText)
    }

    @Test
    fun parseSearch_skipsZeroPriceAndParsesEmptyList() {
        val zero = JSONObject().put("goods_id", 1L).put("goods_name", "无价").put("min_group_price", 0)
        val resp = JSONObject().put("goods_list", JSONArray().put(zero))
        assertTrue(PddDdkApi.parseSearch(JSONObject().put("goods_search_response", resp).toString()).isEmpty())
        val empty = JSONObject().put("goods_list", JSONArray()).put("total_count", 0)
        assertTrue(PddDdkApi.parseSearch(JSONObject().put("goods_search_response", empty).toString()).isEmpty())
    }

    @Test
    fun parseSearch_errorResponse_throwsWithSubCodeAndMessage() {
        val err = JSONObject()
            .put("error_code", 50001)
            .put("sub_code", "60001")
            .put("error_msg", "业务服务错误")
            .put("sub_msg", "未设置已经授权的推广位相关参数(pid/custom_parameters)")
        try {
            PddDdkApi.parseSearch(JSONObject().put("error_response", err).toString())
            throw AssertionError("expected PddDdkApiException")
        } catch (e: PddDdkApiException) {
            assertEquals(60001, e.code)
            assertTrue(e.message.orEmpty().contains("60001"))
            assertTrue(e.message.orEmpty().contains("推广位"))
        }
    }

    @Test
    fun yuan_trimsTrailingZeros() {
        assertEquals("178", PddDdkApi.yuan(17800))
        assertEquals("19.9", PddDdkApi.yuan(1990))
        assertEquals("19.99", PddDdkApi.yuan(1999))
        assertEquals("0.5", PddDdkApi.yuan(50))
        assertEquals("0", PddDdkApi.yuan(0))
    }
}
