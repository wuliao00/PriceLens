package com.pricelens.data.remote

import java.net.URI

/**
 * 大模型服务商元数据与接入规则（移植自开源项目「诚实豆沙包」的 `assets/llmProviders.ts`）。
 *
 * 为什么要把这层单独抽出来：五家服务商的差异只有三处 —— **鉴权头**、**请求体形状**、
 * **Base URL 白名单**。把这三处收口在这里，[LlmClient] 只按 [LlmApiStyle] 分流，
 * 上层（判案/设置页）永远只面对"服务商 id + Key + 模型"三样东西。
 *
 * 安全边界（与豆沙包一致，也是这里唯一不能妥协的地方）：
 *  1. **Key 必填**：开源版不内置任何共享 Key，空 Key 由调用方直接拒绝，不发请求；
 *  2. **Base URL 白名单**：只允许 https + 该服务商官方域名（[isAllowedBaseUrl]），
 *     前端与网络层都要校验 —— 防的是"用户被引导把 Bearer Key 打到第三方服务器"。
 */
enum class LlmApiStyle { OPENAI, ANTHROPIC, GEMINI }

/** 单家服务商的接入参数：默认端点、默认模型、允许的 host 规则 */
data class LlmProviderMeta(
    val id: String,
    val label: String,
    val apiStyle: LlmApiStyle,
    val defaultBaseUrl: String,
    val defaultModel: String,
    /** 精确域名，或以 `.` 开头的后缀规则（如 `.maas.aliyuncs.com`） */
    val allowedHostRules: List<String>,
    val note: String
)

object LlmProviders {

    /** 五家服务商的固定顺序（设置页下拉用；顺序即推荐度，deepseek 排第一是刻意的：最便宜） */
    val ORDER: List<String> = listOf("deepseek", "anthropic", "kimi", "gemini", "qwen")

    private val META: Map<String, LlmProviderMeta> = mapOf(
        "deepseek" to LlmProviderMeta(
            id = "deepseek",
            label = "DeepSeek",
            apiStyle = LlmApiStyle.OPENAI,
            defaultBaseUrl = "https://api.deepseek.com",
            defaultModel = "deepseek-chat",
            allowedHostRules = listOf("api.deepseek.com"),
            note = "OpenAI 兼容，按量计费，单次鉴定成本极低"
        ),
        "anthropic" to LlmProviderMeta(
            id = "anthropic",
            label = "Anthropic",
            apiStyle = LlmApiStyle.ANTHROPIC,
            defaultBaseUrl = "https://api.anthropic.com/v1",
            defaultModel = "claude-sonnet-4-5",
            allowedHostRules = listOf("api.anthropic.com"),
            note = "Messages API"
        ),
        "kimi" to LlmProviderMeta(
            id = "kimi",
            label = "Kimi",
            apiStyle = LlmApiStyle.OPENAI,
            // 默认国内端点：.ai 国际版密钥与 .cn 不通用（401 坑），与豆沙包一致
            defaultBaseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "moonshot-v1-8k",
            allowedHostRules = listOf("api.moonshot.ai", "api.moonshot.cn"),
            note = "OpenAI 兼容（Moonshot）"
        ),
        "gemini" to LlmProviderMeta(
            id = "gemini",
            label = "Gemini",
            apiStyle = LlmApiStyle.GEMINI,
            defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
            defaultModel = "gemini-2.0-flash",
            allowedHostRules = listOf("generativelanguage.googleapis.com"),
            note = "generateContent API；模型名滚动快，可自行修改"
        ),
        "qwen" to LlmProviderMeta(
            id = "qwen",
            label = "Qwen",
            apiStyle = LlmApiStyle.OPENAI,
            defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
            allowedHostRules = listOf(
                "dashscope.aliyuncs.com",
                "dashscope-intl.aliyuncs.com",
                "dashscope-us.aliyuncs.com",
                ".maas.aliyuncs.com"
            ),
            note = "OpenAI 兼容（阿里云百炼）"
        )
    )

    fun isKnown(id: String): Boolean = META.containsKey(id)

    /** 未知 id 一律回落 deepseek（老数据/手改 prefs 都不会崩） */
    fun meta(id: String): LlmProviderMeta = META[id] ?: META.getValue("deepseek")

    /** 归一 Base URL：去空白、去末尾斜杠；空值回落该服务商默认端点 */
    fun normalizeBaseUrl(id: String, baseUrl: String?): String {
        val trimmed = baseUrl.orEmpty().trim().trimEnd('/')
        return trimmed.ifEmpty { meta(id).defaultBaseUrl }
    }

    /**
     * Base URL 白名单校验：仅 https，host 必须命中该服务商的精确域名或 `.suffix` 规则。
     * 与豆沙包同一条纪律 —— 这是防 Key 外泄的唯一闸门，UI 与网络层都要调。
     */
    fun isAllowedBaseUrl(id: String, baseUrl: String): Boolean {
        val uri = runCatching { URI(baseUrl.trim()) }.getOrNull() ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return meta(id).allowedHostRules.any { rule ->
            val r = rule.lowercase()
            if (r.startsWith(".")) host == r.substring(1) || host.endsWith(r) else host == r
        }
    }
}
