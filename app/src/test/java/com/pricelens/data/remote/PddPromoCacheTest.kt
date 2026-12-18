package com.pricelens.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 空结果推广的本地缓冲与内置 PID 规则（不触网，纯 JVM）。 */
class PddPromoCacheTest {

    private val item = PddOfficialItem(
        goodsId = "1", goodsSign = "s", title = "测试", priceText = "9.9",
        normalPriceText = null, couponText = null, commissionRate = "1%", salesTip = "10", imageUrl = null
    )

    @Test
    fun pidOrBuiltIn_usesTrimmedStoredOrPublicDefault() {
        assertEquals(PddPromoDefaults.PID, PddPromoDefaults.pidOrBuiltIn(null))
        assertEquals(PddPromoDefaults.PID, PddPromoDefaults.pidOrBuiltIn("   "))
        assertEquals("123_456", PddPromoDefaults.pidOrBuiltIn("  123_456 "))
        assertEquals("45030248_319535171", PddPromoDefaults.PID)
    }

    @Test
    fun key_normalizesKeywordAndSeparatesCredentials() {
        assertEquals(
            PddPromoCache.key("client", "pid", "  iPhone 15 "),
            PddPromoCache.key("client", "pid", "iphone 15")
        )
        assertEquals(false, PddPromoCache.key("a", "p", "k") == PddPromoCache.key("b", "p", "k"))
        assertEquals(false, PddPromoCache.key("a", "p", "k") == PddPromoCache.key("a", "q", "k"))
    }

    @Test
    fun cache_hitsWithinTtl_andExpiresAfter() {
        var now = 1_000_000L
        val cache = PddPromoCache(ttlMs = 1000L, maxEntries = 4, clock = { now })
        cache.put("k", listOf(item))
        assertEquals(1, cache.get("k")?.size)
        now += 1000L
        assertNotNull(cache.get("k"))
        now += 1L
        assertNull(cache.get("k"))
    }

    @Test
    fun cache_cachesEmptyResultSoNoRepeatRequests() {
        val cache = PddPromoCache(clock = { 5L })
        cache.put("k", emptyList())
        val hit = cache.get("k")
        assertNotNull(hit)
        assertEquals(0, hit?.size)
    }

    @Test
    fun cache_evictsLeastRecentlyUsedBeyondMax() {
        val cache = PddPromoCache(ttlMs = 100_000L, maxEntries = 2, clock = { 100L })
        cache.put("a", listOf(item))
        cache.put("b", listOf(item))
        // get("a") 让它成为最近使用；再放 c 淘汰 b
        assertNotNull(cache.get("a"))
        cache.put("c", listOf(item))
        assertNotNull(cache.get("a"))
        assertNull(cache.get("b"))
        assertNotNull(cache.get("c"))
        assertEquals(2, cache.size())
    }
}
