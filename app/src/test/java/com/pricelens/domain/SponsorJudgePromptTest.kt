package com.pricelens.domain

import com.pricelens.data.remote.BiliRelatedVideo
import com.pricelens.data.remote.BiliSubtitleLine
import com.pricelens.data.remote.BiliVideoDetail
import com.pricelens.data.remote.BiliVideoStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卷宗材料与数据面判定（移植「诚实豆沙包」buildCaseMaterial / computeDataFlags）。
 *
 * 判案质量的大半在这两处：材料缺一段，模型就只能猜；数据面算错，
 * "播放 50 万但零弹幕"这种一眼假的信号就漏了。
 */
class SponsorJudgePromptTest {

    private val nowMs = 1_760_000_000_000L // 2025-10-09 前后

    private fun detail(
        stats: BiliVideoStats? = null,
        subtitles: List<BiliSubtitleLine>? = listOf(BiliSubtitleLine("01:00", 60, "缺点一个没提")),
        related: List<BiliRelatedVideo> = emptyList()
    ) = BiliVideoDetail(
        bvid = "BV1xx411c7mD",
        title = "四款风扇对决，你选哪个？",
        desc = "自费购买，没有恰饭",
        owner = "某测评",
        pubdate = nowMs / 1000 - 3 * 86_400,
        durationSec = 620,
        tags = listOf("风扇", "横评"),
        subtitles = subtitles,
        subtitleLang = "中文（自动生成）",
        related = related,
        stats = stats,
        errors = emptyList()
    )

    @Test
    fun `材料包含标题 简介 标签 与带时间戳的字幕`() {
        val material = SponsorJudgePrompt.buildCaseMaterial(detail(), nowMs)
        assertTrue(material.contains("# 视频标题"))
        assertTrue(material.contains("四款风扇对决，你选哪个？"))
        assertTrue(material.contains("自费购买，没有恰饭"))
        assertTrue(material.contains("# 标签"))
        assertTrue(material.contains("风扇、横评"))
        assertTrue(material.contains("[01:00] 缺点一个没提"))
    }

    @Test
    fun `无字幕时如实写降级模式而不是空着`() {
        val material = SponsorJudgePrompt.buildCaseMaterial(detail(subtitles = null), nowMs)
        assertTrue(material.contains("无字幕，进入降级模式"))
    }

    @Test
    fun `相关视频算出同期撞车簇天数差`() {
        val related = listOf(
            BiliRelatedVideo("同款风扇横评", "别的up", nowMs / 1000 - 2 * 86_400)
        )
        val material = SponsorJudgePrompt.buildCaseMaterial(detail(related = related), nowMs)
        assertTrue(material.contains("同期撞车簇"))
        assertTrue(material.contains("晚 1 天"))
    }

    @Test
    fun `播放十万但弹幕率低于千分之一 命中生死线`() {
        val stats = BiliVideoStats(view = 500_000, danmaku = 10, reply = 500, like = 50_000, favorite = 5_000, coin = 100, share = 1_000)
        val flags = SponsorJudgePrompt.computeDataFlags(stats, nowMs / 1000 - 30 * 86_400, nowMs)
        assertTrue(flags.deathLine)
        assertTrue(flags.dataScore > 0)
        val notice = SponsorJudgePrompt.dataInflationNotice(stats, nowMs / 1000 - 30 * 86_400, nowMs)
        assertNotNull(notice)
        assertTrue(notice!!.contains("生死线"))
    }

    @Test
    fun `新视频豁免生死线`() {
        val stats = BiliVideoStats(view = 500_000, danmaku = 10, reply = 500, like = 50_000, favorite = 5_000, coin = 100, share = 1_000)
        // 发布 1 小时前：弹幕还没积累，不该判死
        val flags = SponsorJudgePrompt.computeDataFlags(stats, nowMs / 1000 - 3_600, nowMs)
        assertFalse(flags.deathLine)
        assertEquals("新发布视频（<48h），弹幕尚未积累", flags.exemptReason)
    }

    @Test
    fun `工具形态收藏大于点赞也豁免`() {
        val stats = BiliVideoStats(view = 500_000, danmaku = 10, reply = 500, like = 2_000, favorite = 20_000, coin = 100, share = 1_000)
        val flags = SponsorJudgePrompt.computeDataFlags(stats, nowMs / 1000 - 30 * 86_400, nowMs)
        assertFalse(flags.deathLine)
        assertEquals("工具/教程形态（收藏>点赞），观众存着用", flags.exemptReason)
    }

    @Test
    fun `优质线命中时数据面不贡献正分`() {
        val stats = BiliVideoStats(
            view = 500_000,
            danmaku = 10_000,
            reply = 500,
            like = 50_000,
            favorite = 5_000,
            coin = 100,
            share = 5_000
        )
        val flags = SponsorJudgePrompt.computeDataFlags(stats, nowMs / 1000 - 30 * 86_400, nowMs)
        assertTrue(flags.qualityLine)
        assertEquals(0.0, flags.dataScore, 0.0)
        assertNull(SponsorJudgePrompt.dataInflationNotice(stats, nowMs / 1000 - 30 * 86_400, nowMs))
    }

    @Test
    fun `播放不足十万不判数据面`() {
        val stats = BiliVideoStats(view = 999, danmaku = 0, reply = 0, like = 0, favorite = 0, coin = 0, share = 0)
        val flags = SponsorJudgePrompt.computeDataFlags(stats, nowMs / 1000, nowMs)
        assertFalse(flags.deathLine)
        assertEquals(0.0, flags.dataScore, 0.0)
        assertNull(SponsorJudgePrompt.dataInflationNotice(stats, nowMs / 1000, nowMs))
    }

    @Test
    fun `system 提示词把四档与语气铁律写清楚`() {
        val s = SponsorJudgePrompt.SYSTEM
        assertTrue(s.contains("情商越高 = 恰饭越浓"))
        assertTrue(s.contains("无罪推定"))
        assertTrue(s.contains("植入商单一律判 B"))
        assertTrue(s.contains("措辞分级"))
        assertTrue(s.contains("eq_grade"))
    }
}
