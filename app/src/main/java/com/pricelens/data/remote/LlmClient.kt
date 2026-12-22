package com.pricelens.data.remote

import com.pricelens.util.LogT
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** 接入被拒（Key 缺失 / Base URL 不在白名单 / 上游 4xx 5xx），文案直接给用户看 */
class LlmException(message: String) : Exception(message)

data class LlmMessage(val role: String, val content: String)

data class LlmUsage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0
)

/** 五家服务商统一出口形状：正文 + token 用量（上游无论怎么回，这里都是这一种） */
data class LlmReply(val content: String, val usage: LlmUsage)

/**
 * 大模型调用客户端（移植自「诚实豆沙包」`background.ts` 的 `callLLM`）。
 *
 * 三条实现纪律：
 *  1. **单次出口形状**：DeepSeek/Kimi/Qwen 走 OpenAI 兼容，Anthropic 走 Messages，
 *     Gemini 走 generateContent；无论哪家都返回 `{content, usage}`，上层解析不变。
 *  2. **超时单独配**：[ApiClient] 是给电商爬虫用的（10s 读超时），而一次判案
 *     要读几万 token、动辄 20~60s，复用它必然大面积超时。这里自建 90s 读超时的客户端，
 *     不走缓存、不参与爬虫那套限流（自家 Key、自家配额，没有反爬问题）。
 *  3. **两次白名单校验**：调用方校验一次，这里再校验一次 —— UI 被绕过（旧版本、
 *     手改 prefs、备份还原）时还有这一层兜底。
 */
@Singleton
class LlmClient @Inject constructor() {

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun chat(request: LlmRequest): LlmReply = withContext(Dispatchers.IO) {
        val meta = LlmProviders.meta(request.provider)
        val apiKey = request.apiKey.trim()
        if (apiKey.isEmpty()) {
            throw LlmException("${meta.label} 需要先填自有 API Key（设置 · AI 恰饭鉴定）")
        }
        val baseUrl = LlmProviders.normalizeBaseUrl(request.provider, request.baseUrl)
        if (!LlmProviders.isAllowedBaseUrl(request.provider, baseUrl)) {
            // 不打日志带 URL：Key 之外的输入也不该进日志
            throw LlmException("接口地址不在 ${meta.label} 官方域名白名单内（只允许 https + 官方域名）")
        }
        val model = request.model.trim().ifEmpty { meta.defaultModel }

        val reply = when (meta.apiStyle) {
            LlmApiStyle.ANTHROPIC -> callAnthropic(baseUrl, apiKey, model, request)
            LlmApiStyle.GEMINI -> callGemini(baseUrl, apiKey, model, request)
            LlmApiStyle.OPENAI -> callOpenAiCompatible(request.provider, baseUrl, apiKey, model, request)
        }
        LogT.d(
            "LLM 判案完成 provider=${request.provider} tokens=${reply.usage.totalTokens} chars=${reply.content.length}"
        )
        reply
    }

    /** 连通性测试：一句话 + 要求极短回复，花最少的钱确认 Key/端点可用 */
    suspend fun ping(request: LlmRequest): String {
        val reply = chat(
            LlmRequest(
                provider = request.provider,
                apiKey = request.apiKey,
                baseUrl = request.baseUrl,
                model = request.model,
                messages = listOf(
                    LlmMessage("system", "只回复两个字：正常"),
                    LlmMessage("user", "连通性测试")
                )
            )
        )
        return reply.content.trim().take(24).ifEmpty { "ok" }
    }

    // ---------- OpenAI 兼容：DeepSeek / Kimi / Qwen ----------

    private fun callOpenAiCompatible(
        provider: String,
        baseUrl: String,
        apiKey: String,
        model: String,
        request: LlmRequest
    ): LlmReply {
        val body = JSONObject()
            .put("model", model)
            .put("messages", messagesToJson(request.messages))
            .put("temperature", 0.3)
        if (request.jsonMode) {
            body.put("response_format", JSONObject().put("type", "json_object"))
        }
        // DeepSeek 的思考开关：默认关（速度优先）。开着时采样参数不生效，故不同时传。
        if (provider == "deepseek") {
            body.put("thinking", JSONObject().put("type", if (request.thinking) "enabled" else "disabled"))
        }
        val text = execute("${baseUrl}/chat/completions", body, mapOf("Authorization" to "Bearer $apiKey"))
        val data = JSONObject(text)
        val content = data.optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.optString("content").orEmpty()
        val usage = data.optJSONObject("usage")
        return LlmReply(
            content = content,
            usage = LlmUsage(
                promptTokens = usage?.optInt("prompt_tokens") ?: 0,
                completionTokens = usage?.optInt("completion_tokens") ?: 0,
                totalTokens = usage?.optInt("total_tokens") ?: 0
            )
        )
    }

    // ---------- Anthropic：Messages API ----------

    private fun callAnthropic(
        baseUrl: String,
        apiKey: String,
        model: String,
        request: LlmRequest
    ): LlmReply {
        val systemParts = mutableListOf<String>()
        val messages = JSONArray()
        for (m in request.messages) {
            if (m.role == "system") {
                systemParts += m.content
            } else {
                messages.put(JSONObject().put("role", if (m.role == "assistant") "assistant" else "user").put("content", m.content))
            }
        }
        var system = systemParts.joinToString("\n\n")
        if (request.jsonMode) {
            system = (if (system.isEmpty()) "" else "$system\n\n") + "只输出一个合法 JSON 对象，不要 markdown"
        }
        val body = JSONObject().put("model", model).put("max_tokens", 8192).put("messages", messages)
        if (system.isNotEmpty()) body.put("system", system)
        val text = execute(
            url = "${baseUrl}/messages",
            body = body,
            headers = mapOf(
                "x-api-key" to apiKey,
                "anthropic-version" to "2023-06-01",
                "anthropic-dangerous-direct-browser-access" to "true"
            )
        )
        val data = JSONObject(text)
        val blocks = data.optJSONArray("content")
        val content = buildString {
            for (i in 0 until (blocks?.length() ?: 0)) {
                val block = blocks?.optJSONObject(i) ?: continue
                if (block.optString("type") == "text") append(block.optString("text"))
            }
        }
        val input = data.optJSONObject("usage")?.optInt("input_tokens") ?: 0
        val output = data.optJSONObject("usage")?.optInt("output_tokens") ?: 0
        return LlmReply(content = content, usage = LlmUsage(input, output, input + output))
    }

    // ---------- Gemini：generateContent ----------

    private fun callGemini(
        baseUrl: String,
        apiKey: String,
        model: String,
        request: LlmRequest
    ): LlmReply {
        val systemParts = mutableListOf<String>()
        val contents = JSONArray()
        for (m in request.messages) {
            if (m.role == "system") {
                systemParts += m.content
            } else {
                contents.put(
                    JSONObject()
                        .put("role", if (m.role == "assistant") "model" else "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", m.content)))
                )
            }
        }
        val generationConfig = JSONObject().put("temperature", 0.3).put("maxOutputTokens", 8192)
        if (request.jsonMode) generationConfig.put("responseMimeType", "application/json")
        val body = JSONObject().put("contents", contents).put("generationConfig", generationConfig)
        if (systemParts.isNotEmpty()) {
            body.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemParts.joinToString("\n\n")))))
        }
        val modelId = model.removePrefix("models/")
        val text = execute(
            url = "${baseUrl}/models/${java.net.URLEncoder.encode(modelId, "UTF-8")}:generateContent",
            body = body,
            headers = mapOf("x-goog-api-key" to apiKey)
        )
        val data = JSONObject(text)
        val parts = data.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
        // 思考型模型会把 thought 混进来（thought:true），只拼正文
        val content = buildString {
            for (i in 0 until (parts?.length() ?: 0)) {
                val part = parts?.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                append(part.optString("text"))
            }
        }
        val um = data.optJSONObject("usageMetadata")
        return LlmReply(
            content = content,
            usage = LlmUsage(
                promptTokens = um?.optInt("promptTokenCount") ?: 0,
                completionTokens = um?.optInt("candidatesTokenCount") ?: 0,
                totalTokens = um?.optInt("totalTokenCount") ?: 0
            )
        )
    }

    // ---------- 共用：发请求 + 读响应 + 报错 ----------

    private fun execute(url: String, body: JSONObject, headers: Map<String, String>): String {
        val builder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON_MEDIA))
        for ((k, v) in headers) builder.header(k, v)
        val response = http.newCall(builder.build()).execute()
        response.use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                // 上游错误体截断：既给用户线索（401/404 一眼能看出 Key 错还是模型名错），又不刷屏
                throw LlmException("大模型接口 ${resp.code}：${text.take(240)}")
            }
            return text
        }
    }

    private fun messagesToJson(messages: List<LlmMessage>): JSONArray {
        val array = JSONArray()
        for (m in messages) {
            array.put(JSONObject().put("role", m.role).put("content", m.content))
        }
        return array
    }

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}

/** 一次判案调用的入参（[thinking] 仅 DeepSeek 生效，默认关：速度优先） */
data class LlmRequest(
    val provider: String,
    val apiKey: String,
    val baseUrl: String,
    val model: String,
    val messages: List<LlmMessage>,
    val jsonMode: Boolean = false,
    val thinking: Boolean = false
)
