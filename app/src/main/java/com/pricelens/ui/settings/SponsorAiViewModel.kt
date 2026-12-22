package com.pricelens.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pricelens.data.remote.LlmClient
import com.pricelens.data.remote.LlmProviders
import com.pricelens.data.remote.LlmRequest
import com.pricelens.data.repository.SettingsRepository
import com.pricelens.util.SecretMask
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 连通性测试的四态：没测 / 测中 / 通了（带一句模型回复）/ 失败（带原因） */
sealed interface SponsorTestState {
    data object Idle : SponsorTestState
    data object Testing : SponsorTestState
    data class Ok(val reply: String) : SponsorTestState
    data class Fail(val reason: String) : SponsorTestState
}

data class SponsorAiUiState(
    val provider: String = "deepseek",
    val model: String = "",
    val baseUrl: String = "",
    val keyMasked: String = "",
    val hasKey: Boolean = false,
    /** 自定义 Base URL 不在白名单时如实说，保存按钮禁用 */
    val baseUrlRejected: Boolean = false,
    val test: SponsorTestState = SponsorTestState.Idle,
    val note: String? = null
)

/**
 * AI 恰饭鉴定的接入配置：选服务商 → 填 Key（加密存）→ 可选改模型/端点 → 测连通。
 *
 * 纪律：Key 只进 [SecretStore]（KeyStore AES-GCM），ViewModel 与 UI 都只拿脱敏串；
 * 自定义 Base URL 必须过 [LlmProviders.isAllowedBaseUrl]，否则连保存都不给。
 */
@HiltViewModel
class SponsorAiViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val llmClient: LlmClient
) : ViewModel() {

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<SponsorAiUiState> = _state

    private fun initialState(): SponsorAiUiState {
        val provider = settings.llmProvider.ifBlank { "deepseek" }
        val baseUrl = settings.llmBaseUrl
        return SponsorAiUiState(
            provider = provider,
            model = settings.llmModel.ifBlank { LlmProviders.meta(provider).defaultModel },
            baseUrl = baseUrl,
            keyMasked = SecretMask.mask(settings.llmApiKey),
            hasKey = settings.llmApiKey.isNotBlank(),
            baseUrlRejected = baseUrl.isNotBlank() && !LlmProviders.isAllowedBaseUrl(provider, baseUrl)
        )
    }

    fun selectProvider(provider: String) {
        if (provider == _state.value.provider) return
        settings.setLlmProvider(provider)
        // 换服务商时模型与端点一起回默认：上一家的模型名在新端点上多半 404
        settings.setLlmModel("")
        settings.setLlmBaseUrl("")
        _state.value = initialState()
    }

    fun editModel(model: String) {
        _state.update { it.copy(model = model) }
        settings.setLlmModel(model.trim())
    }

    fun editBaseUrl(baseUrl: String) {
        _state.update {
            it.copy(
                baseUrl = baseUrl,
                baseUrlRejected = baseUrl.isNotBlank() && !LlmProviders.isAllowedBaseUrl(it.provider, baseUrl)
            )
        }
    }

    /** 端点只在合法时才落盘（白名单外的不给存 —— 存进去也只会被网络层再拒一次） */
    fun commitBaseUrl() {
        val s = _state.value
        settings.setLlmBaseUrl(if (s.baseUrlRejected) "" else s.baseUrl)
        _state.update { it.copy(note = if (s.baseUrlRejected) "接口地址不在白名单内，已恢复默认端点" else null) }
    }

    /** Key 输入框的实时预览：不写盘，只有"保存"才落 KeyStore */
    fun previewKey(input: String) {
        _state.update { it.copy(keyMasked = SecretMask.mask(input), hasKey = input.isNotBlank()) }
    }

    fun saveKey(input: String) {
        settings.setLlmApiKey(input.trim())
        _state.update {
            it.copy(
                keyMasked = SecretMask.mask(input.trim()),
                hasKey = input.isNotBlank(),
                note = if (input.isBlank()) "已清除 Key（鉴定功能将不可用）" else "已保存",
                test = SponsorTestState.Idle
            )
        }
    }

    fun clearKey() {
        settings.setLlmApiKey("")
        _state.update { it.copy(keyMasked = "", hasKey = false, test = SponsorTestState.Idle, note = "已清除 Key") }
    }

    /** 测连通：一次极短对话（几个 token），花最少的钱确认 Key/端点/模型名可用 */
    fun test() {
        val s = _state.value
        if (!s.hasKey) {
            _state.update { it.copy(test = SponsorTestState.Fail("还没填 API Key")) }
            return
        }
        if (s.baseUrlRejected) {
            _state.update { it.copy(test = SponsorTestState.Fail("接口地址不在白名单内")) }
            return
        }
        _state.update { it.copy(test = SponsorTestState.Testing) }
        viewModelScope.launch {
            runCatching {
                llmClient.ping(
                    LlmRequest(
                        provider = s.provider,
                        apiKey = settings.llmApiKey,
                        baseUrl = settings.llmBaseUrl,
                        model = s.model,
                        // 极短对话：测连通只为确认 Key/端点/模型名可用，几个 token 就够
                        messages = listOf(com.pricelens.data.remote.LlmMessage("user", "连通性测试"))
                    )
                )
            }.onSuccess { reply ->
                _state.update { it.copy(test = SponsorTestState.Ok(reply)) }
            }.onFailure { t ->
                if (t is kotlinx.coroutines.CancellationException) throw t
                _state.update { it.copy(test = SponsorTestState.Fail(t.message ?: "未知错误")) }
            }
        }
    }
}
