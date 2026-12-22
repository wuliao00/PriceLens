package com.pricelens.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pricelens.R
import com.pricelens.data.remote.LlmProviders
import com.pricelens.ui.theme.BadgeTone
import com.pricelens.ui.theme.bg
import com.pricelens.ui.theme.fg
import com.pricelens.ui.theme.Dims

/**
 * 设置页 · AI 恰饭鉴定：服务商 / 模型 / 接口地址 / API Key / 测试连通。
 *
 * 三条 UI 纪律：
 *  1. **Key 只显示脱敏串**（[SecretMask]），输入框用密码形态，绝不把明文回显出来；
 *  2. **白名单错误就地说明**（不是等"测试"失败才告诉人为什么）；
 *  3. **测试按钮永远可见**：配完 Key 的人第一件事一定是"这玩意能用吗"。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SponsorAiSection(viewModel: SponsorAiViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var keyInput by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.sponsor_settings_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Dims.SpacingS))

        SettingsSubtitle(stringResource(R.string.sponsor_settings_provider))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            LlmProviders.ORDER.forEach { id ->
                val meta = LlmProviders.meta(id)
                val selected = id == state.provider
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectProvider(id) },
                    label = { Text(meta.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = if (selected) BadgeTone.INFO.fg() else MaterialTheme.colorScheme.onSurface,
                        containerColor = if (selected) BadgeTone.INFO.bg() else MaterialTheme.colorScheme.surface
                    ),
                    border = null
                )
                Spacer(Modifier.width(Dims.SpacingXS))
            }
        }
        Spacer(Modifier.height(Dims.SpacingS))

        OutlinedTextField(
            value = state.model,
            onValueChange = viewModel::editModel,
            label = { Text(stringResource(R.string.sponsor_settings_model)) },
            supportingText = { Text(LlmProviders.meta(state.provider).note) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(Dims.SpacingS))

        OutlinedTextField(
            value = state.baseUrl,
            onValueChange = viewModel::editBaseUrl,
            label = { Text(stringResource(R.string.sponsor_settings_base_url)) },
            placeholder = { Text(LlmProviders.meta(state.provider).defaultBaseUrl) },
            isError = state.baseUrlRejected,
            supportingText = {
                Text(
                    stringResource(
                        if (state.baseUrlRejected) {
                            R.string.sponsor_settings_base_rejected
                        } else {
                            R.string.sponsor_settings_base_url
                        }
                    )
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(Dims.SpacingS))

        OutlinedTextField(
            value = keyInput,
            onValueChange = {
                keyInput = it
                viewModel.previewKey(it)
            },
            label = { Text(stringResource(R.string.sponsor_settings_key)) },
            placeholder = { Text(stringResource(R.string.sponsor_settings_key_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            supportingText = {
                Text(
                    if (state.keyMasked.isBlank()) {
                        stringResource(R.string.sponsor_settings_key_empty)
                    } else {
                        stringResource(R.string.sponsor_settings_key_saved, state.keyMasked)
                    }
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(Dims.SpacingXS))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { viewModel.saveKey(keyInput) }) {
                Text(stringResource(R.string.sponsor_settings_save))
            }
            Spacer(Modifier.width(Dims.SpacingS))
            TextButton(onClick = {
                keyInput = ""
                viewModel.clearKey()
            }) {
                Text(stringResource(R.string.settings_cache_clear))
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = viewModel::test) {
                Text(stringResource(R.string.sponsor_settings_test))
            }
        }

        when (val test = state.test) {
            SponsorTestState.Idle -> Unit
            SponsorTestState.Testing -> {
                Spacer(Modifier.height(Dims.SpacingXS))
                Text(stringResource(R.string.sponsor_settings_testing), style = MaterialTheme.typography.labelSmall)
            }
            is SponsorTestState.Ok -> {
                Spacer(Modifier.height(Dims.SpacingXS))
                Text(
                    stringResource(R.string.sponsor_settings_test_ok, test.reply),
                    style = MaterialTheme.typography.labelSmall,
                    color = BadgeTone.POSITIVE.fg()
                )
            }
            is SponsorTestState.Fail -> {
                Spacer(Modifier.height(Dims.SpacingXS))
                Text(
                    stringResource(R.string.sponsor_settings_test_fail, test.reason),
                    style = MaterialTheme.typography.labelSmall,
                    color = BadgeTone.NEGATIVE.fg()
                )
            }
        }

        state.note?.let { note ->
            Spacer(Modifier.height(Dims.SpacingXS))
            Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
