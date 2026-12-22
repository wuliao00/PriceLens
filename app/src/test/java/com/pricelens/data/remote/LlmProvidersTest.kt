package com.pricelens.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Base URL 白名单是"Key 不被打到第三方服务器"的唯一闸门，逐条钉死：
 *  - 官方域名（含 https 前缀）放行；
 *  - http 一律拒绝（哪怕域名是对的）；
 *  - 相似域名（deepseek.com.evil.cn / api.deepseek.com.evil.cn）必须拒绝；
 *  - 后缀规则只对声明过的服务商生效（`.maas.aliyuncs.com` 只属于 Qwen）。
 */
class LlmProvidersTest {

    @Test
    fun `官方域名放行`() {
        assertTrue(LlmProviders.isAllowedBaseUrl("deepseek", "https://api.deepseek.com"))
        assertTrue(LlmProviders.isAllowedBaseUrl("anthropic", "https://api.anthropic.com/v1"))
        assertTrue(LlmProviders.isAllowedBaseUrl("kimi", "https://api.moonshot.cn/v1"))
        assertTrue(LlmProviders.isAllowedBaseUrl("gemini", "https://generativelanguage.googleapis.com/v1beta"))
        assertTrue(LlmProviders.isAllowedBaseUrl("qwen", "https://dashscope.aliyuncs.com/compatible-mode/v1"))
    }

    @Test
    fun `http 一律拒绝`() {
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "http://api.deepseek.com"))
    }

    @Test
    fun `相似域名拒绝`() {
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "https://api.deepseek.com.evil.cn"))
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "https://evil.cn/https://api.deepseek.com"))
        assertFalse(LlmProviders.isAllowedBaseUrl("anthropic", "https://api.anthropic.com.evil.io/v1"))
    }

    @Test
    fun `后缀规则只对声明过的服务商生效`() {
        assertTrue(LlmProviders.isAllowedBaseUrl("qwen", "https://demo.maas.aliyuncs.com/x"))
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "https://demo.maas.aliyuncs.com/x"))
    }

    @Test
    fun `非 https 与无法解析的地址都拒绝`() {
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "ftp://api.deepseek.com"))
        assertFalse(LlmProviders.isAllowedBaseUrl("deepseek", "not a url"))
    }

    @Test
    fun `归一 base url：去空白去尾斜杠，空值回落默认`() {
        assertEquals(
            "https://api.deepseek.com",
            LlmProviders.normalizeBaseUrl("deepseek", "  https://api.deepseek.com/  ")
        )
        assertEquals(
            "https://api.anthropic.com/v1",
            LlmProviders.normalizeBaseUrl("anthropic", "   ")
        )
    }

    @Test
    fun `未知服务商回落 deepseek`() {
        assertEquals("deepseek", LlmProviders.meta("nope").id)
        assertFalse(LlmProviders.isKnown("nope"))
        assertEquals("DeepSeek", LlmProviders.meta("deepseek").label)
    }
}
