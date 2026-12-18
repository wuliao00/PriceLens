package com.pricelens.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import com.pricelens.data.remote.JdOfficialItem
import com.pricelens.data.remote.JdUnionOfficialApi
import com.pricelens.ui.theme.Dims
import com.pricelens.util.SecretKeys
import com.pricelens.util.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页 · 官方数据源（2026-12 接入京东联盟）。
 *
 * 只做三件事：本机加密保存 appkey/secretkey/PID；用官方 `jd.union.open.goods.jingfen.query` 拉「联盟精选」
 * 实时热销榜频道；把返回的商品名/推广参考价/券/佣金率展示出来。密钥输入后默认掩码，应用不打印、不上传、
 * 不参与备份（SecretStore 的既有边界）。关键词查询接口仍待京东审批，这里不调用。
 */
@Composable
fun OfficialSourcesSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var appKey by remember { mutableStateOf(SecretStore.getString(context, SecretKeys.JD_UNION_APP_KEY).orEmpty()) }
    var appSecret by remember { mutableStateOf(SecretStore.getString(context, SecretKeys.JD_UNION_APP_SECRET).orEmpty()) }
    var pid by remember { mutableStateOf(SecretStore.getString(context, SecretKeys.JD_UNION_PID).orEmpty()) }
    var revealSecret by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<JdOfficialItem>>(emptyList()) }
    var hasResult by remember { mutableStateOf(false) }

    fun save() {
        SecretStore.putString(context, SecretKeys.JD_UNION_APP_KEY, appKey.trim())
        SecretStore.putString(context, SecretKeys.JD_UNION_APP_SECRET, appSecret.trim())
        SecretStore.putString(context, SecretKeys.JD_UNION_PID, pid.trim())
        saved = true
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.rd_official_jd_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(Dims.SpacingS))
        OutlinedTextField(
            value = appKey,
            onValueChange = {
                appKey = it
                saved = false
            },
            label = { Text(stringResource(R.string.rd_official_jd_appkey)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = appSecret,
            onValueChange = {
                appSecret = it
                saved = false
            },
            label = { Text(stringResource(R.string.rd_official_jd_secret)) },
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
            label = { Text(stringResource(R.string.rd_official_jd_pid)) },
            supportingText = { Text(stringResource(R.string.rd_official_jd_pid_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth()) {
            Button(onClick = { save() }) { Text(stringResource(R.string.rd_official_jd_save)) }
            Spacer(Modifier.padding(horizontal = Dims.SpacingXS))
            Button(
                onClick = {
                    if (appKey.isBlank() || appSecret.isBlank()) {
                        error = context.getString(R.string.rd_official_jd_missing)
                        return@Button
                    }
                    save()
                    loading = true
                    error = null
                    hasResult = false
                    val key = appKey.trim()
                    val secret = appSecret.trim()
                    val position = pid.trim().ifBlank { null }
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { JdUnionOfficialApi.fetchJingfen(key, secret, position) }
                        }
                        loading = false
                        result.onSuccess {
                            items = it
                            hasResult = true
                        }
                            .onFailure { error = it.message ?: it.javaClass.simpleName }
                    }
                },
                enabled = !loading
            ) { Text(stringResource(R.string.rd_official_jd_test)) }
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
                stringResource(R.string.rd_official_jd_loading),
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
            Text(stringResource(R.string.rd_official_jd_result_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.rd_official_jd_result_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (items.isEmpty()) {
                Text(stringResource(R.string.rd_official_jd_empty), style = MaterialTheme.typography.bodySmall)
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
                    }
                }
            }
        }
        Spacer(Modifier.height(Dims.SpacingXS))
        Text(
            stringResource(R.string.rd_official_jd_not_ready_jd),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // 2026-12：同一分组下第二个官方源 —— 拼多多多多进宝（2.9.4）
        HorizontalDivider(Modifier.padding(vertical = Dims.SpacingM))
        PddOfficialSourcesBlock()
    }
}
