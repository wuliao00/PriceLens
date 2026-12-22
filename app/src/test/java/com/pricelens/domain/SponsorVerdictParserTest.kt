package com.pricelens.domain

import com.pricelens.data.remote.BiliSubtitleLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 判案结果的解析与确定性修正（移植「诚实豆沙包」时最要紧的一层）。
 *
 * 覆盖四条本地纪律，一条一测：
 *  1. 鼓励语固定文案不许模型改（B/C 档）；
 *  2. S/A 恒有嫌疑、B/C 恒无嫌疑；
 *  3. 措辞分级：A 档嘴替不许出现"恰饭/商单"这类定罪词，C 档不给嘴替；
 *  4. 嘴替的时间戳必须在字幕里真实存在（模型最爱编时间点）。
 */
class SponsorVerdictParserTest {

    private val now = 1_760_000_000_000L

    private val subtitles = listOf(
        BiliSubtitleLine("00:10", 10, "今天我们来聊这款相机"),
        BiliSubtitleLine("01:30", 90, "画质一般，但是价格很香"),
        BiliSubtitleLine("03:12", 192, "这你受得了吗")
    )

    private fun json(grade: String, extra: String = ""): String = """
        {
          "applicable": true,
          "evidence": [{"time": "03:12", "quote": "这你受得了吗", "reading": "催单话术", "points_to": "$grade"}],
          "eq_grade": "$grade",
          "reminder": "这条有恰饭嫌疑",
          "encouragement": "模型自己编的鼓励语",
          "one_liner": "看着像端水实则偏袒",
          $extra
          "confidence": "mid",
          "confidence_reason": "字幕完整"
        }
    """.trimIndent()

    @Test
    fun `S 档保留提醒并恒有嫌疑`() {
        val v = SponsorVerdictParser.parse(json("S"), subtitles, now, degraded = false)
        assertEquals(EqGrade.S, v.grade)
        assertTrue(v.sponsorSuspect)
        assertEquals("这条有恰饭嫌疑", v.reminder)
        assertEquals("", v.encouragement)
    }

    @Test
    fun `B 档鼓励语被固定文案覆盖且无嫌疑`() {
        val v = SponsorVerdictParser.parse(json("B"), subtitles, now, degraded = false)
        assertEquals(EqGrade.B, v.grade)
        assertFalse(v.sponsorSuspect)
        assertEquals(SponsorVerdict.BC_ENCOURAGEMENT, v.encouragement)
    }

    @Test
    fun `A 档嘴替不许出现定罪词`() {
        val raw = json(
            "A",
            """"tactics": [{"time": "01:30", "text": "up 这里想悄悄告诉你：这条有强烈恰饭嫌疑"}],
               "signals": ["催单"],"""
        )
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertEquals(EqGrade.A, v.grade)
        assertTrue(v.tactics.isEmpty())
    }

    @Test
    fun `C 档不给嘴替`() {
        val raw = json(
            "C",
            """"tactics": [{"time": "00:10", "text": "up 这里想悄悄告诉你：其实我挺喜欢它的"}],"""
        )
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertEquals(EqGrade.C, v.grade)
        assertTrue(v.tactics.isEmpty())
    }

    @Test
    fun `嘴替时间戳不在字幕里就丢弃`() {
        val raw = json("S", """"tactics": [{"time": "09:99", "text": "编造的时间点"}],""")
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertTrue(v.tactics.isEmpty())
    }

    @Test
    fun `嘴替落在字幕里就保留并带秒数`() {
        val raw = json("S", """"tactics": [{"time": "03:12", "text": "up 这里想悄悄告诉你：这价格是真的香"}],""")
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertEquals(1, v.tactics.size)
        assertEquals(192, v.tactics.first().seconds)
    }

    @Test
    fun `非评测视频清空所有判案输出`() {
        val raw = """
            {"applicable": false, "not_applicable_reason": "开箱视频，没有评测", "eq_grade": "S",
             "reminder": "不该出现", "sponsor_suspect": true}
        """.trimIndent()
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertFalse(v.applicable)
        assertNull(v.grade)
        assertFalse(v.sponsorSuspect)
        assertEquals("", v.reminder)
    }

    @Test
    fun `漏写 eq_grade 时按证据多数档兜底`() {
        val raw = """
            {"applicable": true,
             "evidence": [{"time": "01:30", "quote": "画质一般", "reading": "提了核心缺点", "points_to": "C"},
                          {"time": "03:12", "quote": "价格很香", "reading": "顺便夸了一句", "points_to": "C"},
                          {"time": "00:10", "quote": "今天来聊", "reading": "开场", "points_to": "B"}]}
        """.trimIndent()
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertEquals(EqGrade.C, v.grade)
    }

    @Test
    fun `容忍 markdown 围栏与前后杂讯`() {
        val raw = "好的，以下是结果：\n```json\n{\"eq_grade\": \"B\", \"applicable\": true}\n```\n以上。"
        val v = SponsorVerdictParser.parse(raw, subtitles, now, degraded = false)
        assertEquals(EqGrade.B, v.grade)
    }

    @Test
    fun `序列化往返不丢字段`() {
        val original = SponsorVerdictParser.parse(json("S"), subtitles, now, degraded = true)
        val restored = SponsorVerdictParser.fromJson(SponsorVerdictParser.toJson(original))
        assertNotNull(restored)
        assertEquals(original.grade, restored?.grade)
        assertEquals(original.reminder, restored?.reminder)
        assertEquals(original.evidence.size, restored?.evidence?.size)
        assertEquals(original.degraded, restored?.degraded)
        assertEquals(original.generatedAtMs, restored?.generatedAtMs)
    }

    @Test
    fun `时间字符串解析`() {
        assertEquals(192, SponsorVerdictParser.secondsOf("03:12"))
        assertEquals(3753, SponsorVerdictParser.secondsOf("1:02:33"))
        assertNull(SponsorVerdictParser.secondsOf("简介/置顶评论"))
        assertNull(SponsorVerdictParser.secondsOf("03-12"))
    }
}
