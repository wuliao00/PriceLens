package com.pricelens.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * [KeywordCandidateGuard] 单测（2026-11 审计：关键词同款候选的附加闸）。
 *
 * 真实反例来自 CandidateRanking 注释里的实况池：
 *  - `iPhone15/14/13/12 全网通激活无使用`（二手 + 多机型混卖）；
 *  - 同关键词下 8GB+128GB 的候选价（规格与目标 16GB+512GB 不同）。
 */
class KeywordCandidateGuardTest {

    @Test
    fun `plain matching title passes`() {
        assertNull(
            KeywordCandidateGuard.rejectReason(
                "OPPO Find X8s 5G手机 16GB+512GB",
                "OPPO Find X8s 5G手机 16GB+512GB 星野黑"
            )
        )
    }

    @Test
    fun `title without spec combo passes`() {
        assertNull(
            KeywordCandidateGuard.rejectReason(
                "苹果 iPhone 15 5G手机",
                "Apple iPhone 15 5G手机 粉色 全新未拆封"
            )
        )
    }

    @Test
    fun `secondhand or activated listing is rejected`() {
        assertEquals(
            "候选疑似二手/官翻/激活机",
            KeywordCandidateGuard.rejectReason(
                "苹果 iPhone 15 5G手机 256GB",
                "Apple iPhone15/14/13/12 全网通激活无使用 黑色"
            )
        )
    }

    @Test
    fun `multi model listing is rejected`() {
        assertEquals(
            "候选是多机型混卖链接",
            KeywordCandidateGuard.rejectReason("iPhone 15 256GB", "iPhone15/14/13/12 全新 256GB")
        )
    }

    @Test
    fun `different spec combo is rejected`() {
        assertEquals(
            "候选规格 8GB+128GB 与目标 16GB+512GB 不一致",
            KeywordCandidateGuard.rejectReason(
                "OPPO Find X8s 16GB+512GB",
                "OPPO Find X8s 8GB+128GB"
            )
        )
    }

    @Test
    fun `tb storage is normalised before comparing`() {
        assertEquals(
            "候选规格 16GB+1024GB 与目标 16GB+512GB 不一致",
            KeywordCandidateGuard.rejectReason("游戏本 16GB+512GB", "游戏本 16GB+1TB")
        )
        assertNull(
            KeywordCandidateGuard.rejectReason("游戏本 16GB+1TB", "游戏本 16GB+1024GB")
        )
    }

    @Test
    fun `screen size plus capacity is not treated as memory combo`() {
        // "6.75英寸" 不能被当成 RAM=6.75/75 的组合；规格抽不出时不做规格断言
        assertNull(
            KeywordCandidateGuard.rejectReason(
                "某手机 6.75英寸 128GB",
                "某手机 6.75英寸 128GB 全网通"
            )
        )
    }

    @Test
    fun `invalid spec numbers do not create false combos`() {
        assertNull(KeywordCandidateGuard.specCombo("某型号 99+999GB 电池"))
        assertEquals(12 to 256, KeywordCandidateGuard.specCombo("OPPO Find X8s 12+256GB"))
        assertEquals(16 to 1024, KeywordCandidateGuard.specCombo("游戏本 16GB+1TB"))
    }
}
