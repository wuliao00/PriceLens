package com.pricelens.data.repository

import android.content.Context
import com.pricelens.data.remote.BiliApi
import com.pricelens.data.remote.BiliVideoDetail
import com.pricelens.data.remote.LlmClient
import com.pricelens.data.remote.LlmMessage
import com.pricelens.data.remote.LlmRequest
import com.pricelens.domain.SponsorJudgePrompt
import com.pricelens.domain.SponsorVerdict
import com.pricelens.domain.SponsorVerdictParser
import com.pricelens.util.LogT
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 还没配 Key：UI 据此把人引导去设置页，而不是报一句"失败" */
class SponsorKeyMissingException(message: String) : Exception(message)

/** 一次鉴定的结果：结论 + 是否来自缓存 */
data class SponsorAnalysis(
    val verdict: SponsorVerdict,
    val detail: BiliVideoDetail,
    val fromCache: Boolean
)

/** 鉴定阶段（给 UI 的进度条：抓材料 → 判案） */
enum class SponsorPhase { IDLE, COLLECTING, ANALYZING }

/**
 * 恰饭鉴定仓储：抓材料 → 调大模型 → 本地校正 → 缓存。
 *
 * 缓存纪律（照搬豆沙包"同一视频不重复扣费"）：
 *  - 同一条视频的结果按 bvid 存本地，7 天内直接复用，点「重新鉴定」才重跑；
 *  - 只存结论，不存字幕（字幕是别人的内容，占空间又没必要）；
 *  - 换 Key/换模型不清缓存：旧结论依然有效，要新的就点重新鉴定。
 */
@Singleton
class SponsorAnalysisRepository @Inject constructor(
    private val biliApi: BiliApi,
    private val llmClient: LlmClient,
    private val settings: SettingsRepository,
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("pricelens_sponsor", Context.MODE_PRIVATE)

    private val _phase = MutableStateFlow(SponsorPhase.IDLE)
    val phase: StateFlow<SponsorPhase> = _phase

    /** 同一时刻只跑一次判案：两条视频并排点也不该同时烧两份 token */
    private val mutex = Mutex()

    /** 先看缓存：有就直接给（UI 立刻能画出结论，同时可提供"重新鉴定"） */
    fun cached(bvid: String): SponsorAnalysis? {
        val raw = prefs.getString(cacheKey(bvid), null) ?: return null
        val verdict = SponsorVerdictParser.fromJson(raw) ?: return null
        val ageMs = System.currentTimeMillis() - verdict.generatedAtMs
        if (verdict.generatedAtMs <= 0 || ageMs > CACHE_TTL_MS) return null
        return SponsorAnalysis(verdict, detail = emptyDetail(bvid), fromCache = true)
    }

    suspend fun analyze(bvid: String, force: Boolean = false): SponsorAnalysis = mutex.withLock {
        if (!force) cached(bvid)?.let { return it }
        val apiKey = settings.llmApiKey
        if (apiKey.isBlank()) {
            throw SponsorKeyMissingException("尚未配置大模型 API Key")
        }

        _phase.value = SponsorPhase.COLLECTING
        val detail = try {
            biliApi.fetchVideoDetail(bvid)
        } finally {
            // 抓材料失败也要把进度归位，否则下一行进度条会卡在"抓取中"
            if (_phase.value == SponsorPhase.COLLECTING) _phase.value = SponsorPhase.IDLE
        }

        _phase.value = SponsorPhase.ANALYZING
        try {
            val reply = llmClient.chat(
                LlmRequest(
                    provider = settings.llmProvider,
                    apiKey = apiKey,
                    baseUrl = settings.llmBaseUrl,
                    model = settings.llmModel,
                    messages = listOf(
                        LlmMessage("system", SponsorJudgePrompt.SYSTEM),
                        LlmMessage(
                            "user",
                            SponsorJudgePrompt.userMessage(detail, System.currentTimeMillis())
                        )
                    ),
                    jsonMode = true
                )
            )
            val verdict = SponsorVerdictParser.parse(
                raw = reply.content,
                subtitles = detail.subtitles,
                nowMs = System.currentTimeMillis(),
                degraded = !detail.hasSubtitles
            )
            val safeVerdict = SponsorVerdictParser.applyDeterministicRules(verdict)
            prefs.edit().putString(cacheKey(bvid), SponsorVerdictParser.toJson(safeVerdict)).apply()
            LogT.d(
                "恰饭鉴定完成 bvid=$bvid grade=${safeVerdict.gradeLabel} " +
                    "subtitles=${detail.subtitles?.size ?: 0} degraded=${safeVerdict.degraded}"
            )
            SponsorAnalysis(verdict = safeVerdict, detail = detail, fromCache = false)
        } finally {
            _phase.value = SponsorPhase.IDLE
        }
    }

    /** 清掉某条视频的结论（重新鉴定会覆盖写，这里只是给设置页"清缓存"留的入口） */
    fun forget(bvid: String) {
        prefs.edit().remove(cacheKey(bvid)).apply()
    }

    private fun cacheKey(bvid: String) = "verdict_$bvid"

    /** 缓存命中时没有材料，给个空壳（结论里已经有降级标记，UI 不需要材料） */
    private fun emptyDetail(bvid: String): BiliVideoDetail = BiliVideoDetail(
        bvid = bvid,
        title = "",
        desc = "",
        owner = "",
        pubdate = 0,
        durationSec = 0,
        tags = emptyList(),
        subtitles = null,
        subtitleLang = null,
        related = emptyList(),
        stats = null,
        errors = emptyList()
    )

    private companion object {
        /** 结论缓存 7 天：视频不会变，但模型/判例会更新，太久也不合适 */
        const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
