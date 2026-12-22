package com.pricelens.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricelens.BuildConfig
import com.pricelens.R
import com.pricelens.data.repository.SettingsRepository
import com.pricelens.ui.profile.ProfileViewModel
import com.pricelens.ui.theme.Dims
import com.pricelens.update.UpdateRepository

/**
 * 设置页（阶段4 拆分）：主壳只负责 Scaffold / 顶栏 / 滚动容器与页脚，
 * 内容由同包各 Section 提供，2026-10-02 版式统一后**按五组分块**渲染（[SettingsBand]）：
 * 账号与凭证 / 通知与提醒 / 数据与备份 / 外观 / 关于与诊断。
 *
 * v2.6.0：关于区新增"检查更新"与"重新查看新手引导"，故把 [UpdateRepository]
 * 与重开引导的回调透传进来（沿用 MainActivity 注入的单例，不另建 ViewModel）。
 *
 * 2026-10：权限区新增「后台保活设置」入口（[KeepAliveScreen]，文档 §12），
 * 打开新页的回调由 MainScreen 透传，保持本页无导航职责。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SettingsRepository,
    updateRepository: UpdateRepository,
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenKeepAlive: () -> Unit,
    autoTrack: com.pricelens.ui.autotrack.AutoTrackCardState? = null,
    sourceBoard: List<com.pricelens.ui.components.SourceHealthCell> = emptyList(),
    onOpenAutoTrack: () -> Unit = {}
) {
    val profileViewModel: ProfileViewModel = hiltViewModel()
    val cacheStats by profileViewModel.cacheStats.collectAsStateWithLifecycle()

    // 进入设置页自动计算一次缓存占用（否则一直停在"计算中…"）
    LaunchedEffect(Unit) { profileViewModel.refreshCacheStats() }

    // 评审修复：与主屏 AppTopBar 一致，顶栏随内容滚动隐去（enterAlways）
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dims.SpacingL)
        ) {
            // 五组分块（顺序与相邻关系的来龙去脉见 [SettingsBand] 的注释）
            SettingsBand(stringResource(R.string.layout_settings_group_account)) {
                PermissionSection(onOpenKeepAlive = onOpenKeepAlive)
                CredentialsSection(settings)
            }
            // 2026-12 官方数据源：京东联盟（基础接口已实测；PDD/淘宝待各自的资质审核后再接）
            SettingsBand(stringResource(R.string.rd_settings_group_official)) {
                OfficialSourcesSection()
            }
            SettingsBand(stringResource(R.string.layout_settings_group_notify)) {
                NotifySection(settings)
            }
            // 2026-11 新增：自动追价（只读摘要 + 去中心页）
            SettingsBand(stringResource(R.string.rd_settings_group_autotrack)) {
                AutoTrackSettingsSection(state = autoTrack, onOpenCenter = onOpenAutoTrack)
            }
            // 端侧识别（可选）：能力检测 + 从仓库下载模型。放在通知之后、数据之前 ——
            // 它是"这台手机能多做一件事"的开关，不是数据管理，也不该挤在账号凭证那一组里
            SettingsBand(stringResource(R.string.ai_model_title)) {
                AiModelSection()
            }
            // 2026-12：AI 恰饭鉴定（云端大模型，需自备 Key）—— 紧挨端侧识别，
            // 两者是"要不要多一个 AI 能力"的同一条决策线，只是一个本地一个云端
            SettingsBand(stringResource(R.string.sponsor_settings_title)) {
                SponsorAiSection()
            }
            SettingsBand(stringResource(R.string.layout_settings_group_data)) {
                DataSection(
                    settings = settings,
                    cacheStats = cacheStats.asSentence,
                    onRefresh = { profileViewModel.refreshCacheStats() },
                    onClear = { profileViewModel.clearCache() }
                )
                // §五 备份与恢复（WebDAV 主路径 + SAF 本地导出兜底）：仍紧跟"数据"之后
                BackupSection(settings)
            }
            SettingsBand(stringResource(R.string.layout_settings_group_appearance)) {
                AppearanceSection(settings)
            }
            // 2026-11 新增：数据源可信度（只读；来源健康板与本轮搜索结果同源）
            SettingsBand(stringResource(R.string.rd_settings_group_trust)) {
                SourceTrustSection(cells = sourceBoard)
            }
            SettingsBand(stringResource(R.string.layout_settings_group_about)) {
                AboutSection(
                    versionName = BuildConfig.VERSION_NAME,
                    versionCode = BuildConfig.VERSION_CODE,
                    updateRepository = updateRepository,
                    onReplayOnboarding = onReplayOnboarding
                )
                // 诊断收尾（2.8.0 就是最后一格，崩溃日志导出是"出事了才找"的东西，不抢前面的路）
                DiagnosticsSection()
            }

            Spacer(Modifier.height(Dims.SpacingS))
            Text(
                stringResource(R.string.settings_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dims.SpacingXL),
                textAlign = TextAlign.Center
            )
        }
    }
}
