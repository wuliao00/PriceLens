package com.pricelens.domain

import com.pricelens.data.remote.BiliSubtitleLine
import org.json.JSONArray
import org.json.JSONObject

/**
 * 情商指数四档（**情商越高 = 恰饭越浓**），移植自开源项目「诚实豆沙包」的判案刻度。
 *
 * 为什么是四档而不是 0-100 分：豆沙包在 v3.0.0 就把积分制废了 —— 分数会让人误以为
 * "82 分比 78 分更恰饭"，而观众真正要的只是一个能一眼看完的结论 + 几条可核对的证据。
 * 四档的刻度（原版 README 与判例集）：
 *  - **C** 清白：真实使用体验，优点缺点一起讲；
 *  - **B** 基本可信：内容大体客观，偶有倾向；有合作痕迹但缺点讲到了实处；
 *  - **A** 情商偏高：立场与厂商观点非常接近；
 *  - **S** 恰饭浓度拉满：暗戳戳横评拉踩、赛制定制、剧本痕迹实锤。
 */
enum class EqGrade(val wire: String, val weight: Int) {
    C("C", 0),
    B("B", 1),
    A("A", 2),
    S("S", 3);

    companion object {
        /** 与豆沙包一致的顺序：越靠后越"情商高" */
        val ORDER: List<EqGrade> = listOf(C, B, A, S)

        fun parse(raw: String?): EqGrade? {
            val v = raw?.trim()?.uppercase().orEmpty()
            return ORDER.firstOrNull { it.wire == v }
        }
    }
}

/** 一条证据：时间点 + 逐字引用 + 这句话说明什么 + 指向哪一档 */
data class SponsorEvidence(
    val time: String,
    val seconds: Int?,
    val quote: String,
    val reading: String,
    val pointsTo: EqGrade?
)

/** 一条"嘴替"：替 UP 主说出他不好直说的内心 OS（不是拆穿） */
data class SponsorTactic(
    val time: String,
    val seconds: Int?,
    val text: String
)

/** 一次鉴定的完整结论 */
data class SponsorVerdict(
    val applicable: Boolean,
    val notApplicableReason: String,
    val grade: EqGrade?,
    val sponsorSuspect: Boolean,
    val evidence: List<SponsorEvidence>,
    val signals: List<String>,
    val tactics: List<SponsorTactic>,
    val reminder: String,
    val highlights: String,
    val encouragement: String,
    val oneLiner: String,
    val reasoning: String,
    val confidence: String,
    val confidenceReason: String,
    /** 鉴定时刻（毫秒），UI 显示"X 分钟前鉴定"用 */
    val generatedAtMs: Long,
    /** 降级判案：没抓到字幕，只依据简介/互动数据判 —— 可信度要如实说 */
    val degraded: Boolean
) {
    val gradeLabel: String get() = grade?.wire ?: "-"

    /** B/C 档的固定鼓励语（v3.4.2 定稿：恰饭不是罪，藏着掖着才是） */
    companion object {
        const val BC_ENCOURAGEMENT = "请大大方方一键三连，这会对up有很大的帮助！"

        fun empty(degraded: Boolean = false): SponsorVerdict = SponsorVerdict(
            applicable = true,
            notApplicableReason = "",
            grade = null,
            sponsorSuspect = false,
            evidence = emptyList(),
            signals = emptyList(),
            tactics = emptyList(),
            reminder = "",
            highlights = "",
            encouragement = "",
            oneLiner = "",
            reasoning = "",
            confidence = "low",
            confidenceReason = "尚未鉴定",
            generatedAtMs = 0L,
            degraded = degraded
        )
    }
}

/**
 * 判案结果的解析、校正与序列化。
 *
 * 分工原则（照搬豆沙包 `scoring.ts` 的"本地确定性"纪律）：
 *  **LLM 只负责"判命中"**，所有确定性修正都在这里做 —— 鼓励语固定文案、
 *  S/A 恒有嫌疑、C 档不给嘴替、A 档不许出现"恰饭/商单"这类定罪词、
 *  嘽替必须落在字幕真实存在的时间戳上。模型每次发挥不一样，但产品输出必须一样。
 */
object SponsorVerdictParser {

    /** 从模型回复里抠出 JSON：容忍 ```json 围栏与前后杂讯 */
    fun extractJson(raw: String): JSONObject? {
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```").find(raw)?.groupValues?.getOrNull(1)
        for (candidate in listOfNotNull(fenced, raw)) {
            val start = candidate.indexOf('{')
            if (start < 0) continue
            // 括号配对：字符串里的 {} 会被误伤，但模型被要求"只输出 JSON"，实测够用
            var depth = 0
            var end = -1
            for (i in start until candidate.length) {
                when (candidate[i]) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            end = i
                            break
                        }
                    }
                }
            }
            if (end <= start) continue
            val json = runCatching { JSONObject(candidate.substring(start, end + 1)) }.getOrNull()
            if (json != null) return json
        }
        return null
    }

    /**
     * 解析 + 校正。
     *
     * @param subtitles 用于校验嘴替的时间戳（模型最容易在这里编造）
     * @param nowMs 鉴定时刻
     * @param degraded 没抓到字幕（降级判案）
     */
    fun parse(
        raw: String,
        subtitles: List<BiliSubtitleLine>?,
        nowMs: Long,
        degraded: Boolean
    ): SponsorVerdict {
        val json = extractJson(raw) ?: throw IllegalArgumentException("模型没有返回合法 JSON")
        val grade = EqGrade.parse(json.optString("eq_grade"))
            ?: gradeFromEvidence(json.optJSONArray("evidence"))
        val evidence = parseEvidence(json.optJSONArray("evidence"))
        val sponsorSuspect = json.optBoolean("sponsor_suspect", grade == EqGrade.S || grade == EqGrade.A)
        val confidence = normalizeConfidence(json.optString("confidence"))

        return applyDeterministicRules(
            SponsorVerdict(
                applicable = json.optBoolean("applicable", true),
                notApplicableReason = json.optString("not_applicable_reason").orEmpty(),
                grade = grade,
                sponsorSuspect = sponsorSuspect,
                evidence = evidence,
                signals = stringList(json.optJSONArray("signals")),
                tactics = parseTactics(json.optJSONArray("tactics"), subtitles),
                reminder = json.optString("reminder").orEmpty(),
                highlights = json.optString("highlights").orEmpty(),
                encouragement = json.optString("encouragement").orEmpty(),
                oneLiner = json.optString("one_liner").orEmpty(),
                reasoning = json.optString("reasoning").orEmpty(),
                confidence = confidence,
                confidenceReason = json.optString("confidence_reason").orEmpty(),
                generatedAtMs = nowMs,
                degraded = degraded
            )
        )
    }

    /** 确定性修正：把"模型可能犯的错"全部在本地按住 */
    fun applyDeterministicRules(v: SponsorVerdict): SponsorVerdict {
        // 非评测视频：清空所有判案输出，只留理由（不该给一条开箱视频打情商指数）
        if (!v.applicable) {
            return v.copy(
                grade = null,
                sponsorSuspect = false,
                evidence = emptyList(),
                signals = emptyList(),
                tactics = emptyList(),
                reminder = "",
                highlights = "",
                encouragement = "",
                oneLiner = ""
            )
        }
        val grade = v.grade ?: return v.copy(confidence = "low")

        // S/A 恒有嫌疑；B/C 恒无嫌疑（模型偶尔会把 B 写成 true，这与"基本可信"自相矛盾）
        val suspect = grade == EqGrade.S || grade == EqGrade.A
        // B/C 固定鼓励语：一个字都不让模型改（原文照搬豆沙包）
        val encouragement = if (grade == EqGrade.B || grade == EqGrade.C) {
            SponsorVerdict.BC_ENCOURAGEMENT
        } else {
            ""
        }
        // 嘴替：C 档不给；A 档不许出现"恰饭/商单/收钱"这类定罪词（措辞分级写死）
        val tactics = when (grade) {
            EqGrade.C -> emptyList()
            EqGrade.A -> v.tactics.filter { !containsVerdictWords(it.text) }
            else -> v.tactics
        }.take(3)

        val oneLiner = v.oneLiner.ifBlank { defaultOneLiner(grade) }
        return v.copy(
            sponsorSuspect = suspect,
            encouragement = encouragement,
            tactics = tactics,
            oneLiner = oneLiner
        )
    }

    // ---------- 子字段解析 ----------

    private fun parseEvidence(array: JSONArray?): List<SponsorEvidence> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val quote = item.optString("quote").orEmpty().trim()
            val time = item.optString("time").orEmpty().trim()
            if (quote.isEmpty() && time.isEmpty()) return@mapNotNull null
            SponsorEvidence(
                time = time,
                seconds = secondsOf(time),
                quote = quote,
                reading = item.optString("reading").orEmpty().trim(),
                pointsTo = EqGrade.parse(item.optString("points_to"))
            )
        }.take(8)
    }

    private fun parseTactics(array: JSONArray?, subtitles: List<BiliSubtitleLine>?): List<SponsorTactic> {
        if (array == null) return emptyList()
        val valid = (0 until array.length()).mapNotNull { i ->
            val item = array.optJSONObject(i) ?: return@mapNotNull null
            val time = item.optString("time").orEmpty().trim()
            val text = item.optString("text").orEmpty().trim()
            if (time.isEmpty() || text.isEmpty()) return@mapNotNull null
            val seconds = secondsOf(time) ?: return@mapNotNull null
            // 时间戳必须在字幕里真实存在：模型编的时间点会把用户带到不存在的画面
            if (!timeExists(seconds, subtitles)) return@mapNotNull null
            SponsorTactic(time = time, seconds = seconds, text = text)
        }
        return valid.take(3)
    }

    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i -> array.optString(i)?.takeIf { it.isNotBlank() } }
    }

    /** "03:12" → 192 秒；"1:02:33" 也认；解析不了（"简介/置顶评论"）→ null */
    fun secondsOf(time: String): Int? {
        val parts = time.split(':').map { it.trim().toIntOrNull() ?: return null }
        if (parts.isEmpty() || parts.size > 3) return null
        return parts.fold(0) { acc, v -> acc * 60 + v }
    }

    /** 字幕时间戳容差 ±2 秒：B站字幕的 from 有细微漂移 */
    private fun timeExists(seconds: Int, subtitles: List<BiliSubtitleLine>?): Boolean {
        if (subtitles.isNullOrEmpty()) return false
        return subtitles.any { kotlin.math.abs(it.seconds - seconds) <= 2 }
    }

    /** A 档禁用的定罪词：情商高 ≠ 收了钱，措辞分级是写死的 */
    private val VERDICT_WORDS = listOf("恰饭", "商单", "收钱", "恰烂钱", "广告费")

    private fun containsVerdictWords(text: String): Boolean = VERDICT_WORDS.any { text.contains(it) }

    private fun normalizeConfidence(raw: String): String = when (raw.trim().lowercase()) {
        "high" -> "high"
        "mid", "medium" -> "mid"
        else -> "low"
    }

    /** 模型没给判词时的兜底（与豆沙包档位说明一致） */
    private fun defaultOneLiner(grade: EqGrade): String = when (grade) {
        EqGrade.S -> "这条横评看着端水，实则偏向一个产品。"
        EqGrade.A -> "全程绕着产品宣传点走，缺点基本没停留。"
        EqGrade.B -> "大体客观，偶有倾向，缺点讲到了实处。"
        EqGrade.C -> "优点缺点一起讲，是真实使用体验。"
    }

    /** 证据指向的多数档（模型漏写 eq_grade 时兜底，不让结论空着） */
    private fun gradeFromEvidence(array: JSONArray?): EqGrade? {
        val grades = (0 until (array?.length() ?: 0)).mapNotNull { i ->
            EqGrade.parse(array?.optJSONObject(i)?.optString("points_to"))
        }
        if (grades.isEmpty()) return null
        return grades.groupBy { it }.maxByOrNull { it.value.size }?.key
    }

    // ---------- 缓存序列化（org.json，与仓库其它缓存层一致，不引序列化库） ----------

    fun toJson(v: SponsorVerdict): String {
        val json = JSONObject()
            .put("applicable", v.applicable)
            .put("not_applicable_reason", v.notApplicableReason)
            .put("grade", v.grade?.wire ?: "")
            .put("sponsor_suspect", v.sponsorSuspect)
            .put("reminder", v.reminder)
            .put("highlights", v.highlights)
            .put("encouragement", v.encouragement)
            .put("one_liner", v.oneLiner)
            .put("reasoning", v.reasoning)
            .put("confidence", v.confidence)
            .put("confidence_reason", v.confidenceReason)
            .put("generated_at", v.generatedAtMs)
            .put("degraded", v.degraded)
        json.put("signals", JSONArray().also { arr -> v.signals.forEach { s -> arr.put(s) } })
        json.put(
            "evidence",
            JSONArray().also { arr ->
                v.evidence.forEach { e ->
                    arr.put(
                        JSONObject()
                            .put("time", e.time)
                            .put("quote", e.quote)
                            .put("reading", e.reading)
                            .put("points_to", e.pointsTo?.wire ?: "")
                    )
                }
            }
        )
        json.put(
            "tactics",
            JSONArray().also { arr ->
                v.tactics.forEach { t ->
                    arr.put(JSONObject().put("time", t.time).put("text", t.text))
                }
            }
        )
        return json.toString()
    }

    fun fromJson(raw: String): SponsorVerdict? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return SponsorVerdict(
            applicable = json.optBoolean("applicable", true),
            notApplicableReason = json.optString("not_applicable_reason").orEmpty(),
            grade = EqGrade.parse(json.optString("grade")),
            sponsorSuspect = json.optBoolean("sponsor_suspect"),
            evidence = parseEvidence(json.optJSONArray("evidence")),
            signals = stringList(json.optJSONArray("signals")),
            tactics = (0 until (json.optJSONArray("tactics")?.length() ?: 0)).mapNotNull { i ->
                val item = json.optJSONArray("tactics")?.optJSONObject(i) ?: return@mapNotNull null
                val time = item.optString("time")
                SponsorTactic(time, secondsOf(time), item.optString("text"))
            },
            reminder = json.optString("reminder").orEmpty(),
            highlights = json.optString("highlights").orEmpty(),
            encouragement = json.optString("encouragement").orEmpty(),
            oneLiner = json.optString("one_liner").orEmpty(),
            reasoning = json.optString("reasoning").orEmpty(),
            confidence = json.optString("confidence").orEmpty().ifBlank { "low" },
            confidenceReason = json.optString("confidence_reason").orEmpty(),
            generatedAtMs = json.optLong("generated_at"),
            degraded = json.optBoolean("degraded")
        )
    }
}
