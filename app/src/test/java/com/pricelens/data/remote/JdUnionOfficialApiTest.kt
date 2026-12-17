package com.pricelens.data.remote

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 京东联盟精选接口：签名确定性 + 实际响应形状（response 包装 → queryResult → data[]）解析。 */
class JdUnionOfficialApiTest {

    @Test
    fun sign_sortsParamsAndWrapsSecret() {
        val params = mapOf("b" to "2", "a" to "1")
        assertEquals("5EE29085AF57D942F21F1C5BA3C2A90A", JdUnionOfficialApi.sign(params, "s"))
    }

    @Test
    fun sign_handlesUtf8BizJson() {
        val biz = JSONObject().put("goodsReq", JSONObject().put("eliteId", 22)).toString()
        val params = mapOf("method" to "jd.union.open.goods.jingfen.query", "360buy_param_json" to biz)
        val a = JdUnionOfficialApi.sign(params, "secret")
        val b = JdUnionOfficialApi.sign(params.toList().reversed().toMap(), "secret")
        assertEquals(32, a.length)
        assertEquals(a, b)
    }

    @Test
    fun parseJingfen_readsPriceCouponCommission() {
        val data = JSONObject()
            .put("skuId", 100012345678L)
            .put("skuName", "测试商品 16GB+512GB")
            .put("priceInfo", JSONObject().put("price", "5999.00").put("lowestPrice", "5799"))
            .put(
                "couponInfo",
                JSONObject().put(
                    "couponList",
                    org.json.JSONArray().put(JSONObject().put("discount", 10.0)).put(JSONObject().put("discount", 120.5))
                )
            )
            .put("commissionInfo", JSONObject().put("commissionShare", 2.5))
            .put("imageInfo", JSONObject().put("imageList", org.json.JSONArray().put(JSONObject().put("url", "https://img.example/x.jpg"))))
        val tiny = JSONObject().put("skuId", 2L).put("skuName", "无价商品")
        val inner = JSONObject().put("code", 200).put("data", org.json.JSONArray().put(data).put(tiny))
        val outer = JSONObject().put(
            "jd_union_open_goods_jingfen_query_responce",
            JSONObject().put("code", "0").put("queryResult", inner.toString())
        )
        val items = JdUnionOfficialApi.parseJingfen(outer.toString())
        assertEquals(1, items.size)
        val item = items[0]
        assertEquals("100012345678", item.skuId)
        assertEquals("测试商品 16GB+512GB", item.title)
        assertEquals("5999.00", item.priceText)
        assertEquals("券 ¥120.50", item.couponText)
        assertEquals("2.50%", item.commissionRate)
        assertEquals("https://img.example/x.jpg", item.imageUrl)
    }

    @Test
    fun parseJingfen_noCoupon_noCommission_areNull() {
        val data = JSONObject().put("skuId", 1L).put("skuName", "无券商品").put("priceInfo", JSONObject().put("price", "99"))
        val inner = JSONObject().put("code", 200).put("data", org.json.JSONArray().put(data))
        val outer = JSONObject().put(
            "jd_union_open_goods_jingfen_query_responce",
            JSONObject().put("code", "0").put("queryResult", inner.toString())
        )
        val item = JdUnionOfficialApi.parseJingfen(outer.toString())[0]
        assertNull(item.couponText)
        assertNull(item.commissionRate)
        assertNull(item.imageUrl)
    }

    @Test(expected = JdUnionApiException::class)
    fun parseJingfen_business403_throwsWithMessage() {
        val inner = JSONObject().put("code", 403).put("message", "无权限")
        val outer = JSONObject().put(
            "jd_union_open_goods_jingfen_query_responce",
            JSONObject().put("code", "0").put("queryResult", inner.toString())
        )
        JdUnionOfficialApi.parseJingfen(outer.toString())
    }

    @Test
    fun parseJingfen_emptyData_returnsEmpty() {
        val inner = JSONObject().put("code", 200).put("data", org.json.JSONArray())
        val outer = JSONObject().put(
            "jd_union_open_goods_jingfen_query_responce",
            JSONObject().put("code", "0").put("queryResult", inner.toString())
        )
        assertTrue(JdUnionOfficialApi.parseJingfen(outer.toString()).isEmpty())
        assertNotNull(outer.optJSONObject("jd_union_open_goods_jingfen_query_responce"))
    }
}
