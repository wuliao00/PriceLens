package com.pricelens.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.pricelens.R
import com.pricelens.data.remote.OfficialSearchService
import com.pricelens.data.remote.PddOfficialItem
import com.pricelens.data.remote.PddPromoDefaults
import com.pricelens.ui.theme.Dims
import com.pricelens.util.SecretKeys
import com.pricelens.util.SecretStore
import kotlinx.coroutines.launch

/**
 * 设置页 · 官方数据源（拼多多多多进宝，2026-12 接入 / 2.9.4）。
 *
 * 凭证（Client ID / Client Secret / 已授权备案的 PID）只经 SecretStore 加密存本机；
 * 表单状态与保存仍由本块负责，实际搜索交给 [OfficialSearchService.searchPdd]：
 * 先用 [OfficialSearchService.pddCredentials] 读回刚保存的凭证，再以 `useCache = false` 强制走官方
 * `pdd.ddk.goods.search`（不读旧缓冲，但成功后回写共享缓冲），展示团购参考价、券、佣金率。
 * 实测注意：必须带 **已授权备案** 的 `pid`（参数名 pid），page_size 10–100；授权失败的 PID 会被官方拒绝（60001）。
 */
@Composable
fun PddOfficialSourcesBlock() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var clientId by remember { mutableStateOf(SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_ID).orEmpty()) }
    var clientSecret by remember { mutableStateOf(SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_SECRET).orEmpty()) }
    var pid by remember { mutableStateOf(PddPromoDefaults.pidOrBuiltIn(SecretStore.getString(context, SecretKeys.PDD_DDK_PID))) }
    var keyword by remember { mutableStateOf("耳机") }
    var revealSecret by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<PddOfficialItem>>(emptyList()) }
    var hasResult by remember { mutableStateOf(false) }
    var resultKeyword by remember { mutableStateOf("") }

    fun save() {
        SecretStore.putString(context, SecretKeys.PDD_DDK_CLIENT_ID, clientId.trim())
        SecretStore.putString(context, SecretKeys.PDD_DDK_CLIENT_SECRET, clientSecret.trim())
        SecretStore.putString(context, SecretKeys.PDD_DDK_PID, pid.trim())
        saved = true
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.rd_official_pdd_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Dims.SpacingS))
        OutlinedTextField(
            value = clientId,
            onValueChange = {
                clientId = it
                saved = false
            },
            label = { Text(stringResource(R.string.rd_official_pdd_client_id)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = clientSecret,
            onValueChange = {
                clientSecret = it
                saved = false
            },
            label = { Text(stringResource(R.string.rd_official_pdd_secret)) },
            singleLine = true,
            visualTransformation = if (revealSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { revealSecret = !revealSecret }) {
                    Text(stringResource(if (revealSecret) R.string.settings_secret_hide else R.string.settings_secret_show))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = pid,
            onValueChange = {
                pid = it
                saved = false
            },
            label = { Text(stringResource(R.string.rd_official_pdd_pid)) },
            supportingText = { Text(stringResource(R.string.rd_official_pdd_pid_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = keyword,
            onValueChange = { keyword = it },
            label = { Text(stringResource(R.string.rd_official_pdd_keyword)) },
            supportingText = { Text(stringResource(R.string.rd_official_pdd_keyword_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth()) {
            Button(onClick = { save() }) { Text(stringResource(R.string.rd_official_jd_save)) }
            Spacer(Modifier.padding(horizontal = Dims.SpacingXS))
            Button(
                onClick = {
                    if (clientId.isBlank() || clientSecret.isBlank() || pid.isBlank()) {
                        error = context.getString(R.string.rd_official_pdd_missing)
                        return@Button
                    }
                    if (keyword.isBlank()) {
                        error = context.getString(R.string.rd_official_pdd_keyword_missing)
                        return@Button
                    }
                    save()
                    val creds = OfficialSearchService.pddCredentials(context)
                    if (creds == null) {
                        error = context.getString(R.string.rd_official_pdd_missing)
                        return@Button
                    }
                    loading = true
                    error = null
                    hasResult = false
                    val kw = keyword.trim()
                    scope.launch {
                        // 手动测试不读旧缓冲（强制最新结果），成功后由服务回写共享缓冲
                        val result = OfficialSearchService.searchPdd(creds, kw, useCache = false)
                        loading = false
                        result.onSuccess {
                            items = it
                            resultKeyword = kw
                            hasResult = true
                        }.onFailure { error = it.message ?: it.javaClass.simpleName }
                    }
                },
                enabled = !loading
            ) { Text(stringResource(R.string.rd_official_pdd_test)) }
        }
        if (saved) {
            Text(
                stringResource(R.string.rd_official_jd_saved),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (loading) {
            Text(
                stringResource(R.string.rd_official_pdd_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        error?.let {
            Text(
                stringResource(R.string.rd_official_jd_error, it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (hasResult) {
            Spacer(Modifier.height(Dims.SpacingS))
            Text(
                stringResource(R.string.rd_official_pdd_result_title, resultKeyword),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.rd_official_pdd_result_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (items.isEmpty()) {
                Text(stringResource(R.string.rd_official_pdd_empty), style = MaterialTheme.typography.bodySmall)
            }
            items.forEach { item ->
                Column(Modifier.fillMaxWidth().padding(top = Dims.SpacingS)) {
                    Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row {
                        Text(
                            "¥${item.priceText}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        item.couponText?.let {
                            Text(" · $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        item.commissionRate?.let {
                            Text(
                                " · " + stringResource(R.string.rd_official_jd_commission, it),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item.salesTip?.let {
                            Text(
                                " · " + stringResource(R.string.rd_official_pdd_sales, it),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Dims.SpacingXS))
        Text(
            stringResource(R.string.rd_official_pdd_not_ready),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
