package com.pricelens.ui.product

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricelens.R
import com.pricelens.data.repository.SponsorPhase
import com.pricelens.domain.EqGrade
import com.pricelens.domain.SponsorVerdict
import com.pricelens.ui.theme.BadgeTone
import com.pricelens.ui.theme.bg
import com.pricelens.ui.theme.fg
import com.pricelens.util.TimeAgo
import com.pricelens.util.UrlOpener

/**
 * 判案结果面板（移植自「诚实豆沙包」的 ResultView：情商指数 + 证据 + 嘴替）。
 *
 * 三条设计约束，与豆沙包一致：
 *  1. **结论先给**：档位 + 一句判词在最上面，证据/理由往下排 —— 观众要的是"能不能信"，
 *     不是一篇小作文；
 *  2. **证据可核对**：每条证据带时间点，点一下跳到视频对应位置，观众自己去看；
 *  3. **嘴替不说坏话**：S/A 档提醒观众为主，不审判 up；B/C 档鼓励为主。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SponsorVerdictSheet(
    onOpenSettings: () -> Unit = {},
    onDismiss: () -> Unit = {},
    viewModel: SponsorAnalysisViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val video = state.video ?: return
    val context = LocalContext.current
    // 单独落一个局部变量：delegated State 读出来的属性不参与智能转换，
    // 下面 when 里要用 analysis 的非空形态，只能这样接（否则编译器要求 !!）
    val analysis = state.analysis

    ModalBottomSheet(
        // 两个动作都要：VM 清 video（下次点同一条还能重开），宿主清自己的 show 标记
        // （否则面板消失后宿主仍认为"开着"，重组时又把它画回来）
        onDismissRequest = {
            viewModel.close()
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.sponsor_sheet_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.width(8.dp))
                state.analysis?.verdict?.grade?.let { SponsorGradeBadge(grade = it) }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.sponsor_sheet_video, video.title, video.author),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))

            when {
                state.busy -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(
                                if (state.phase == SponsorPhase.COLLECTING) {
                                    R.string.sponsor_state_collecting
                                } else {
                                    R.string.sponsor_state_analyzing
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                // 没配 Key 且没有缓存结论：整块换成"去设置"的引导（不发起任何请求）
                state.keyMissing && analysis == null -> {
                    Text(stringResource(R.string.sponsor_no_key), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onOpenSettings) {
                        Text(stringResource(R.string.sponsor_settings_title))
                    }
                }
                analysis != null -> {
                    VerdictBody(
                        verdict = analysis.verdict,
                        fromCache = analysis.fromCache,
                        keyMissing = state.keyMissing,
                        onJump = { seconds ->
                            UrlOpener.open(context, "https://www.bilibili.com/video/${video.bvid}?t=$seconds")
                        },
                        onReanalyze = { viewModel.analyze(force = true) },
                        onOpenSettings = onOpenSettings
                    )
                }
                else -> {
                    if (state.error != null) {
                        Text(
                            stringResource(R.string.sponsor_state_failed, state.error.orEmpty()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        stringResource(R.string.sponsor_settings_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.analyze(force = false) }) {
                        Text(stringResource(R.string.sponsor_action_analyze))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** 判案正文：判词 → 档位说明 → 提醒/肯定 → 证据 → 嘴替 → 理由 */
@Composable
private fun VerdictBody(
    verdict: SponsorVerdict,
    fromCache: Boolean,
    keyMissing: Boolean,
    onJump: (Int) -> Unit,
    onReanalyze: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        // 有缓存结论但没配 Key：结论照给（它还有效），只是"重新鉴定"那条路要先去配 Key
        if (keyMissing) {
            NoteLine(stringResource(R.string.sponsor_no_key))
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.sponsor_settings_title))
            }
            Spacer(Modifier.height(8.dp))
        }

        if (!verdict.applicable) {
            Text(
                stringResource(R.string.sponsor_not_applicable, verdict.notApplicableReason),
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(8.dp))
            VerdictFooter(fromCache, verdict, onReanalyze)
            return
        }

        if (verdict.oneLiner.isNotBlank()) {
            Text(verdict.oneLiner, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.sponsor_grade_label, verdict.gradeLabel),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(
                    if (verdict.sponsorSuspect) R.string.sponsor_grade_suspect else R.string.sponsor_grade_clean
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(12.dp))

        if (verdict.degraded) {
            NoteLine(stringResource(R.string.sponsor_no_subtitle))
            Spacer(Modifier.height(8.dp))
        }
        if (fromCache) {
            NoteLine(
                stringResource(
                    R.string.sponsor_from_cache,
                    TimeAgo.format(verdict.generatedAtMs, System.currentTimeMillis())
                )
            )
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.reminder.isNotBlank()) {
            SectionTitle(stringResource(R.string.sponsor_reminder_title))
            BodyText(verdict.reminder)
            Spacer(Modifier.height(8.dp))
        }
        if (verdict.highlights.isNotBlank()) {
            SectionTitle(stringResource(R.string.sponsor_highlights_title))
            BodyText(verdict.highlights)
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.evidence.isNotEmpty()) {
            SectionTitle(stringResource(R.string.sponsor_evidence_title))
            verdict.evidence.forEach { e ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    if (e.seconds != null) {
                        AssistChip(
                            onClick = { onJump(e.seconds) },
                            label = { Text(e.time) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Schedule,
                                    contentDescription = stringResource(R.string.sponsor_evidence_time),
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                labelColor = BadgeTone.INFO.fg(),
                                containerColor = BadgeTone.INFO.bg()
                            ),
                            border = null
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            e.quote,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (e.reading.isNotBlank()) {
                            Text(
                                e.reading,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.signals.isNotEmpty()) {
            SectionTitle(stringResource(R.string.sponsor_signals_title))
            verdict.signals.forEach { BodyText("· $it") }
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.tactics.isNotEmpty()) {
            SectionTitle(stringResource(R.string.sponsor_tactics_title))
            verdict.tactics.forEach { tactic ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { tactic.seconds?.let(onJump) }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        tactic.time,
                        style = MaterialTheme.typography.labelMedium,
                        color = BadgeTone.INFO.fg()
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tactic.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.encouragement.isNotBlank()) {
            Text(
                verdict.encouragement,
                style = MaterialTheme.typography.bodyMedium,
                color = BadgeTone.POSITIVE.fg()
            )
            Spacer(Modifier.height(8.dp))
        }

        if (verdict.reasoning.isNotBlank()) {
            SectionTitle(stringResource(R.string.sponsor_reasoning_title))
            BodyText(verdict.reasoning)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    R.string.sponsor_confidence,
                    stringResource(
                        when (verdict.confidence) {
                            "high" -> R.string.sponsor_confidence_high
                            "mid" -> R.string.sponsor_confidence_mid
                            else -> R.string.sponsor_confidence_low
                        }
                    )
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }

        VerdictFooter(fromCache, verdict, onReanalyze)
    }
}

@Composable
private fun VerdictFooter(fromCache: Boolean, verdict: SponsorVerdict, onReanalyze: () -> Unit) {
    HorizontalDivider()
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.sponsor_footnote),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onReanalyze) {
        Text(
            stringResource(
                if (fromCache || verdict.generatedAtMs > 0) {
                    R.string.sponsor_action_reanalyze
                } else {
                    R.string.sponsor_action_analyze
                }
            )
        )
    }
}

/** 档位徽标：S 最刺眼（红），C 最温和（绿）—— 颜色即结论，不必读字 */
@Composable
fun SponsorGradeBadge(grade: EqGrade, onClick: () -> Unit = {}) {
    val tone = when (grade) {
        EqGrade.S, EqGrade.A -> BadgeTone.NEGATIVE
        EqGrade.B -> BadgeTone.INFO
        EqGrade.C -> BadgeTone.POSITIVE
    }
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(R.string.sponsor_chip_grade, grade.wire), maxLines = 1) },
        colors = AssistChipDefaults.assistChipColors(
            labelColor = tone.fg(),
            containerColor = tone.bg()
        ),
        border = null
    )
}

/** 档位一句话说明（列表卡片展开时用） */
@Composable
fun gradeDescription(grade: EqGrade): String = stringResource(
    when (grade) {
        EqGrade.S -> R.string.sponsor_grade_s
        EqGrade.A -> R.string.sponsor_grade_a
        EqGrade.B -> R.string.sponsor_grade_b
        EqGrade.C -> R.string.sponsor_grade_c
    }
)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(bottom = 2.dp)
    )
}

@Composable
private fun BodyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun NoteLine(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    )
}
