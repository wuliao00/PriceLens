package com.pricelens.domain

/**
 * 关键词搜索候选的**同款附加校验**（2026-11 审计修复）。
 *
 * 背景：`AutoTrackPolicy.matchOffer` 只做标题相关性 + 正价，`isPriceRatioReasonable` 的窗口是
 * 0.5x–2.0x；对「已经盯了一个 SKU、只靠关键词搜同款」的自动追价通道来说，这两道闸仍然会放进
 * 二手/官翻链接、多机型混卖链接，以及明显不同规格（内存/存储组合不同）的低价候选——它们足以
 * 触发降价通知或写进曲线，属于审计点名的「标题模糊匹配太松」。
 *
 * 本类只服务 [PriceSource.KEYWORD_SEARCH] 通道：有平台 ID 的直查/慢慢买/星罗样本不经过这里。
 * 纯函数，可 JVM 单测；判定顺序固定，返回 null 表示通过、否则返回人读拒绝原因（日志/调试用）。
 */
object KeywordCandidateGuard {

    /** 二手 / 官翻 / 激活机信号（与 CandidateRanking 同一套词，避免两处规则漂移） */
    private val SECONDHAND = Regex("二手|激活|官换|官翻|翻新|准新|备用机|9[589]新|9\\.[589]新")

    /** 多机型混卖：三个及以上型号数字用 / 、 , 串联（"iPhone15/14/13/12"） */
    private val MULTI_MODEL = Regex("\\d{2,4}\\s*(?:/|、|,)\\s*\\d{2,4}\\s*(?:/|、|,)\\s*\\d{1,4}")

    /** 内存+存储组合："12GB+512GB" / "12+256GB" / "16GB+1TB"；排除 "6.75+128GB" 这类小数误命 */
    private val MEMORY_STORAGE_COMBO = Regex(
        "(?<![\\d.])(\\d{1,2})\\s*(?:gb)?\\s*\\+\\s*(\\d{1,4})\\s*(gb|tb)",
        RegexOption.IGNORE_CASE
    )

    /** RAM 合理区间（GB）：2–32；超出视为型号数字误命 */
    private const val MIN_RAM_GB = 2
    private const val MAX_RAM_GB = 32

    /** 存储合理区间（GB，1TB 归一为 1024）：16–8192 */
    private const val MIN_STORAGE_GB = 16
    private const val MAX_STORAGE_GB = 8192

    /**
     * @return null = 通过；否则是可读的拒绝原因（调用方只用于日志/说明，不展示给用户）
     */
    fun rejectReason(targetTitle: String, candidateTitle: String): String? {
        if (candidateTitle.isBlank()) return "候选没有标题"
        val lower = candidateTitle.lowercase()
        if (SECONDHAND.containsMatchIn(lower)) return "候选疑似二手/官翻/激活机"
        if (MULTI_MODEL.containsMatchIn(lower)) return "候选是多机型混卖链接"
        val targetSpec = specCombo(targetTitle)
        val candidateSpec = specCombo(candidateTitle)
        if (targetSpec != null && candidateSpec != null && targetSpec != candidateSpec) {
            return "候选规格 ${candidateSpec.first}GB+${candidateSpec.second}GB 与目标 " +
                "${targetSpec.first}GB+${targetSpec.second}GB 不一致"
        }
        return null
    }

    /**
     * 从标题里抽「内存+存储」组合，归一成 (RAM GB, 存储 GB)；抽不到或数值不合理返回 null。
     * "16GB+1TB" → (16, 1024)；"12+256GB" → (12, 256)。
     */
    internal fun specCombo(title: String): Pair<Int, Int>? {
        val match = MEMORY_STORAGE_COMBO.find(title) ?: return null
        val ram = match.groupValues[1].toIntOrNull() ?: return null
        val storageRaw = match.groupValues[2].toIntOrNull() ?: return null
        val storage = if (match.groupValues[3].equals("tb", ignoreCase = true)) storageRaw * 1024 else storageRaw
        if (ram !in MIN_RAM_GB..MAX_RAM_GB) return null
        if (storage !in MIN_STORAGE_GB..MAX_STORAGE_GB) return null
        return ram to storage
    }
}
