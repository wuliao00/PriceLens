package com.pricelens.ui.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pricelens.data.remote.BiliApi
import com.pricelens.data.repository.SettingsRepository
import com.pricelens.data.repository.SponsorAnalysis
import com.pricelens.data.repository.SponsorAnalysisRepository
import com.pricelens.data.repository.SponsorKeyMissingException
import com.pricelens.data.repository.SponsorPhase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 恰饭鉴定的界面状态。
 *
 * 为什么需要 ViewModel 而不是在 Composable 里 remember + 协程：
 * 判案要跑 20~60 秒，用户在这期间几乎一定会滑动列表、关掉底部弹层、甚至切后台；
 * 状态挂在 ViewModel 上才能"关掉再打开还在跑/还有结果"，挂 remember 上就全丢了。
 */
data class SponsorUiState(
    /** 正在鉴定（或正在看结论）的那条视频 */
    val video: BiliApi.BiliVideo? = null,
    val phase: SponsorPhase = SponsorPhase.IDLE,
    val analysis: SponsorAnalysis? = null,
    val error: String? = null,
    /** 错误类型：没配 Key → 按钮直接给"去设置"，而不是"重试" */
    val keyMissing: Boolean = false,
    val hasKey: Boolean = false
) {
    val busy: Boolean get() = phase != SponsorPhase.IDLE
}

@HiltViewModel
class SponsorAnalysisViewModel @Inject constructor(
    private val repository: SponsorAnalysisRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SponsorUiState())
    val state: StateFlow<SponsorUiState> = _state

    init {
        // 抓材料/判案两个阶段的进度由仓储统一驱动（一次只跑一条视频）
        viewModelScope.launch {
            repository.phase.collect { phase -> _state.update { it.copy(phase = phase) } }
        }
    }

    /** 点开一条视频的鉴定面板：先给缓存结论（如果有），没结论就等用户点"开始鉴定" */
    fun open(video: BiliApi.BiliVideo) {
        _state.update {
            it.copy(
                video = video,
                analysis = repository.cached(video.bvid),
                error = null,
                keyMissing = false,
                hasKey = settings.llmApiKey.isNotBlank()
            )
        }
    }

    fun close() {
        _state.update { it.copy(video = null, error = null) }
    }

    /** 开始/重新鉴定；没 Key 时直接给出"去设置"的错误态，不发起网络请求 */
    fun analyze(force: Boolean) {
        val video = _state.value.video ?: return
        if (_state.value.busy) return
        if (settings.llmApiKey.isBlank()) {
            _state.update { it.copy(error = null, keyMissing = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(error = null, keyMissing = false, hasKey = true) }
            runCatching { repository.analyze(video.bvid, force) }
                .onSuccess { analysis ->
                    _state.update { it.copy(analysis = analysis, error = null) }
                }
                .onFailure { t ->
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    _state.update {
                        it.copy(
                            error = t.message ?: "未知错误",
                            keyMissing = t is SponsorKeyMissingException
                        )
                    }
                }
        }
    }

    /** 列表卡片上显示的档位（只读缓存，不触发任何网络请求） */
    fun cachedGrade(bvid: String): String? = repository.cached(bvid)?.verdict?.gradeLabel
}
