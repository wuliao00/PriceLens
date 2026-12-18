package com.pricelens.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 官方推广商品（拼多多多多进宝 / 京东联盟）的「关键词 → 标题」相关度守卫（纯 JVM，无 Android 依赖）。
 *
 * 背景：`pdd.ddk.goods.search` 是模糊搜索，实测即使关键词是乱码（如 `fajfafj`）也可能返回商品；
 * 旧逻辑把接口返回的每一条都当「推广推荐」展示，标题与搜索词无关的广告会直接出现在空结果下方，
 * 让用户觉得「搜不到就乱推」。本守卫在展示前做一次可解释的相关度分级：
 *
 *  - 归一化：NFKC 全角转半角、转小写、标点/空白折叠为分隔符；中文与拉丁字母/数字按文字种类切词。
 *  - 中文词：整词出现在标题的连续中文片段里 → 满分；否则按中文二元组（bigram）覆盖率给部分分
 *    （例如「降噪耳机」对「无线耳机 主动降噪」命中「降噪」「耳机」两个 bigram，得 2/3）。
 *  - 拉丁词/型号：按完整 token 或相邻 token 拼接匹配（`iphone 15` 能匹配标题里的 `iPhone 15`，
 *    `MK2` 能匹配 `MK-2`，`iphone15` 也能匹配 `iPhone 15`）；`15` 不会匹配 `150` 或 `128GB`。
 *  - 有效词：长度至少 2、不是停用词；纯数字词（如 `15`）只有与其它有效词同现时才保留，
 *    因此「a」「的」「the」「15」这类关键词直接判 IRRELEVANT，不会把无关商品放出来。
 *  - 分级（[Confidence]）：
 *      HIGH       全部有效关键词都命中（含整词/整型号）；
 *      MEDIUM     覆盖率 ≥ [MEDIUM_THRESHOLD]（60%），且没有缺失型号/数字限定词；
 *      LOW        部分命中但覆盖率不足，或缺失型号/数字限定词（如搜 `华为 mate 60` 命中 Mate 50）；
 *      IRRELEVANT 完全无关，或关键词/标题无效。
 *  - 数字/型号限定词（长度 ≥ 2 且含数字的拉丁词，如 `15`、`a30`、`mk2`）是硬条件：缺失即降到 LOW，
 *    避免「iPhone 14」「QCY A31」「华为 Mate 50」只靠品牌词+覆盖率混进 MEDIUM。
 *  - [isDisplayable] 只放行 HIGH / MEDIUM；LOW 与 IRRELEVANT 一律隐藏。
 *
 * 这是纯文本规则，不做语义理解、不查商品库、不联网；只用于「是否与搜索词相关」的广告降噪，
 * 不代表价格准确性或商品质量。阈值与规则可在后续用更大规模的真实标注集校准。
 */
object OfficialOfferConfidence {

    /** 单条推广商品相对搜索关键词的相关度等级；只有 HIGH / MEDIUM 可展示。 */
    enum class Confidence {
        HIGH,
        MEDIUM,
        LOW,
        IRRELEVANT
    }

    /**
     * 一次判定的结果。
     *
     * @property confidence 相关度等级
     * @property score 0..100 的整数分：与等级单调对齐（HIGH=100，MEDIUM=60..99，LOW=1..59，IRRELEVANT=0）
     * @property reason 可读的判定依据（中文，便于日志与测试定位，不用于展示给用户）
     */
    data class Evaluation(val confidence: Confidence, val score: Int, val reason: String) {
        /** HIGH / MEDIUM 可展示；LOW / IRRELEVANT 隐藏。 */
        val isDisplayable: Boolean
            get() = confidence == Confidence.HIGH || confidence == Confidence.MEDIUM
    }

    /** [filterAndRank] 的返回元素：原条目 + 它的相关度判定。 */
    data class Ranked<T>(val item: T, val evaluation: Evaluation)

    /** 覆盖率（有效关键词命中比例）达到该值才算 MEDIUM。 */
    const val MEDIUM_THRESHOLD: Double = 0.6

    /** 模型/数字限定词缺失时 LOW 的分数上限，保证分数与等级单调对齐。 */
    private const val LOW_SCORE_CAP = 59

    private const val MEDIUM_SCORE_FLOOR = 60

    private const val MEDIUM_SCORE_CAP = 99

    private const val EPSILON = 1e-9

    private enum class TermKind { HAN, LATIN }

    private data class Term(val text: String, val kind: TermKind)

    private data class ScoredTerm(val term: Term, val score: Double)

    private class TitleIndex(
        val latinGroups: List<List<String>>,
        val hanRuns: List<String>,
        val hanBigrams: Set<String>
    )

    /** 仅含语法虚词或电商套话的中文词；整词等于其中之一才算停用词。 */
    private val HAN_STOPWORDS: Set<String> = setOf(
        "的", "了", "和", "与", "及", "或", "是", "在", "有", "吗", "呢", "啊", "吧", "呀", "哦", "嘛", "之",
        "请", "求", "买", "购", "要", "想", "找",
        "正品", "官方", "官方正品", "旗舰店", "包邮", "特价", "优惠", "推荐"
    )

    /** 英文虚词与无信息量的购物套话。 */
    private val LATIN_STOPWORDS: Set<String> = setOf(
        "a", "an", "the", "of", "for", "and", "or", "with", "to", "in", "on", "at", "by", "is", "are",
        "this", "that", "it", "official", "store", "shop", "buy", "cheap", "best", "new", "sale"
    )

    /**
     * 评估标题与关键词的相关度。
     *
     * @param keyword 用户搜索词（可为中文、英文、型号或混合）
     * @param title 官方接口返回的商品标题
     * @return 等级、0..100 分数与原因；任何空白/无效输入都返回 IRRELEVANT
     */
    fun evaluate(keyword: String, title: String): Evaluation {
        val rawTerms = extractTerms(keyword)
        val terms = meaningfulTerms(rawTerms)
        if (terms.isEmpty()) {
            val reason = when {
                keyword.isBlank() -> "关键词为空"
                rawTerms.isEmpty() -> "关键词无有效字符"
                else -> "关键词过短或仅含停用词"
            }
            return Evaluation(Confidence.IRRELEVANT, 0, reason)
        }
        if (title.isBlank()) {
            return Evaluation(Confidence.IRRELEVANT, 0, "标题为空")
        }

        val index = indexTitle(title)
        val scored = terms.map { ScoredTerm(it, scoreTerm(it, index)) }
        val coverage = scored.sumOf { it.score } / scored.size
        if (scored.all { it.score >= 1.0 - EPSILON }) {
            return Evaluation(Confidence.HIGH, 100, "全部关键词命中")
        }

        val percent = (coverage * 100.0).roundToInt()
        val missingQualifier = scored.firstOrNull { it.term.isHardQualifier() && it.score < 1.0 - EPSILON }
        if (missingQualifier != null) {
            return Evaluation(
                Confidence.LOW,
                minOf(percent, LOW_SCORE_CAP),
                "型号/数字限定词未命中：${missingQualifier.term.text}"
            )
        }
        if (coverage >= MEDIUM_THRESHOLD - EPSILON) {
            return Evaluation(
                Confidence.MEDIUM,
                percent.coerceIn(MEDIUM_SCORE_FLOOR, MEDIUM_SCORE_CAP),
                "关键词覆盖 $percent%"
            )
        }
        if (coverage > 0.0) {
            return Evaluation(Confidence.LOW, minOf(percent, LOW_SCORE_CAP), "关键词覆盖不足（$percent%）")
        }
        return Evaluation(Confidence.IRRELEVANT, 0, "标题与关键词无关")
    }

    /** 是否可展示：仅 HIGH / MEDIUM 为 true；LOW / IRRELEVANT 隐藏。 */
    fun isDisplayable(keyword: String, title: String): Boolean = evaluate(keyword, title).isDisplayable

    /**
     * 过滤并排序官方推广条目：丢弃 LOW / IRRELEVANT，HIGH 排在 MEDIUM 前面。
     *
     * 同等级内保持输入顺序（依赖 Kotlin `sortedBy` 的稳定排序），不修改传入列表。
     * 没有任何可展示条目时返回空列表，调用方据此隐藏整个推广区块。
     *
     * @param keyword 搜索关键词
     * @param items 官方接口返回（或缓存）的原始条目
     * @param titleOf 从条目中取标题
     */
    fun <T> filterAndRank(keyword: String, items: List<T>, titleOf: (T) -> String): List<Ranked<T>> {
        val kept = ArrayList<Ranked<T>>(items.size)
        for (item in items) {
            val evaluation = evaluate(keyword, titleOf(item))
            if (evaluation.isDisplayable) kept.add(Ranked(item, evaluation))
        }
        return kept.sortedBy { it.evaluation.confidence.ordinal }
    }

    // ---------- 归一化与切词 ----------

    /** NFKC 全角转半角 → 小写 → 仅保留字母/数字，其余字符（标点、空白）折叠为单个空格。 */
    private fun normalize(text: String): String {
        val folded = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        val sb = StringBuilder(folded.length)
        var pendingSpace = false
        for (ch in folded) {
            if (ch.isLetterOrDigit()) {
                if (pendingSpace && sb.isNotEmpty()) sb.append(' ')
                pendingSpace = false
                sb.append(ch)
            } else {
                pendingSpace = true
            }
        }
        return sb.toString()
    }

    private fun isHan(ch: Char): Boolean = Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.HAN

    /** 按空白切块后，再按「中文 / 非中文」边界拆成词项；中文连续串作为一个词项，拉丁串作为一个词项。 */
    private fun extractTerms(text: String): List<Term> {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return emptyList()
        val terms = ArrayList<Term>()
        for (chunk in normalized.split(' ')) {
            if (chunk.isEmpty()) continue
            var start = 0
            for (i in 1..chunk.length) {
                if (i == chunk.length || isHan(chunk[i]) != isHan(chunk[i - 1])) {
                    val piece = chunk.substring(start, i)
                    terms.add(Term(piece, if (isHan(piece[0])) TermKind.HAN else TermKind.LATIN))
                    start = i
                }
            }
        }
        return terms
    }

    private fun meaningfulTerms(terms: List<Term>): List<Term> {
        val hasWordLike = terms.any { term ->
            when (term.kind) {
                TermKind.HAN -> term.text.length >= 2 && term.text !in HAN_STOPWORDS
                TermKind.LATIN -> term.text.length >= 2 && term.text !in LATIN_STOPWORDS && !term.isPureDigits()
            }
        }
        return terms.filter { term ->
            when (term.kind) {
                TermKind.HAN -> term.text.length >= 2 && term.text !in HAN_STOPWORDS
                TermKind.LATIN -> {
                    if (term.text.length < 2 || term.text in LATIN_STOPWORDS) {
                        false
                    } else {
                        !term.isPureDigits() || hasWordLike
                    }
                }
            }
        }
    }

    private fun Term.isPureDigits(): Boolean = kind == TermKind.LATIN && text.all { it in '0'..'9' }

    /** 含数字的拉丁词（长度 ≥ 2）视为型号/数字限定词：15、a30、mk2、iphone15、5g 等。 */
    private fun Term.isHardQualifier(): Boolean = kind == TermKind.LATIN && text.length >= 2 && text.any { it in '0'..'9' }

    // ---------- 标题索引与匹配 ----------

    private fun indexTitle(title: String): TitleIndex {
        val normalized = normalize(title)
        val latinGroups = ArrayList<List<String>>()
        val hanRuns = ArrayList<String>()
        var currentLatin: MutableList<String>? = null
        for (chunk in normalized.split(' ')) {
            if (chunk.isEmpty()) continue
            var start = 0
            for (i in 1..chunk.length) {
                if (i == chunk.length || isHan(chunk[i]) != isHan(chunk[i - 1])) {
                    val piece = chunk.substring(start, i)
                    if (isHan(piece[0])) {
                        hanRuns.add(piece)
                        currentLatin = null
                    } else {
                        var group = currentLatin
                        if (group == null) {
                            group = ArrayList()
                            latinGroups.add(group)
                            currentLatin = group
                        }
                        group.add(piece)
                    }
                    start = i
                }
            }
        }
        val bigrams = HashSet<String>()
        for (run in hanRuns) {
            for (i in 0 until run.length - 1) bigrams.add(run.substring(i, i + 2))
        }
        return TitleIndex(latinGroups, hanRuns, bigrams)
    }

    private fun scoreTerm(term: Term, index: TitleIndex): Double = when (term.kind) {
        TermKind.HAN -> scoreHanTerm(term.text, index)
        TermKind.LATIN -> if (latinMatches(term.text, index.latinGroups)) 1.0 else 0.0
    }

    /** 中文：整词出现在任一连续中文片段 → 1.0；否则（长度 ≥ 3 时）返回 bigram 覆盖率。 */
    private fun scoreHanTerm(term: String, index: TitleIndex): Double {
        if (index.hanRuns.any { it.contains(term) }) return 1.0
        if (term.length < 3) return 0.0
        var total = 0
        var hit = 0
        for (i in 0 until term.length - 1) {
            total++
            if (term.substring(i, i + 2) in index.hanBigrams) hit++
        }
        return if (total == 0) 0.0 else hit.toDouble() / total
    }

    /**
     * 拉丁/型号：命中标题里某个完整 token，或命中相邻 token 的拼接（`iphone` + `15` → `iphone15`），
     * 拼接只在长度恰好等于关键词词项时比较，因此不会把 `15` 误配到 `150`/`128gb` 的子串上。
     */
    private fun latinMatches(term: String, groups: List<List<String>>): Boolean {
        for (group in groups) {
            for (start in group.indices) {
                val sb = StringBuilder()
                for (i in start until group.size) {
                    sb.append(group[i])
                    if (sb.length >= term.length) {
                        if (sb.toString() == term) return true
                        break
                    }
                }
            }
        }
        return false
    }
}
