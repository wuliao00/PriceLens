package com.pricelens.ui.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pricelens.R
import com.pricelens.data.remote.PddDdkApi
import com.pricelens.data.remote.PddOfficialItem
import com.pricelens.data.remote.PddPromoCache
import com.pricelens.data.remote.PddPromoDefaults
import com.pricelens.ui.theme.Dims
import com.pricelens.util.SecretKeys
import com.pricelens.util.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface PromoUi {
    data object Idle : PromoUi
    data object Hidden : PromoUi
    data object Loading : PromoUi
    data class Ready(val items: List<PddOfficialItem>) : PromoUi
}

/**
 * 空结果推广（2026-12，2.9.5）：普通搜索没搜到（NO_MATCH）时，用拼多多官方 `pdd.ddk.goods.search`
 * 对同一关键词再找一轮官方推广商品，作为「推广」明确标注在空态下方（不影响搜索本身的结论）。
 *
 * 边界：
 *  - 只有本机已在设置里填了拼多多 Client ID / Secret 才会出现；未配置或请求失败/无结果 → 什么都不显示，
 *    不弹错、不打断空态；凭证缺一不请求。
 *  - 推广位 PID：设置里填了用用户的，否则用内置的公开 PID（[PddPromoDefaults.PID]）；**不内置 Client Secret**。
 *  - 缓冲：[PddPromoCache] 同关键词 30 分钟 TTL + 24 条 LRU；空结果也缓存，避免反复打接口。
 *  - 价格/券/佣金是联盟推广口径，不是 App 内结算价；可能带来佣金已在卡片上披露。
 */
@Composable
fun PddPromoEmptyBlock(keyword: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ui by remember(keyword) { mutableStateOf<PromoUi>(PromoUi.Idle) }

    LaunchedEffect(keyword) {
        val kw = keyword.trim()
        val cid = SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_ID)?.trim().orEmpty()
        val secret = SecretStore.getString(context, SecretKeys.PDD_DDK_CLIENT_SECRET)?.trim().orEmpty()
        if (kw.isEmpty() || cid.isEmpty() || secret.isEmpty()) {
            ui = PromoUi.Hidden
            return@LaunchedEffect
        }
        val pid = PddPromoDefaults.pidOrBuiltIn(SecretStore.getString(context, SecretKeys.PDD_DDK_PID))
        val cacheKey = PddPromoCache.key(cid, pid, kw)
        val cached = PddPromoCache.shared.get(cacheKey)
        if (cached != null) {
            ui = if (cached.isEmpty()) PromoUi.Hidden else PromoUi.Ready(cached)
            return@LaunchedEffect
        }
        ui = PromoUi.Loading
        val result = withContext(Dispatchers.IO) {
            runCatching { PddDdkApi.search(kw, cid, secret, pid) }
        }
        result.onSuccess { items ->
            PddPromoCache.shared.put(cacheKey, items)
            ui = if (items.isEmpty()) PromoUi.Hidden else PromoUi.Ready(items)
        }.onFailure {
            // 推广失败对用户静默：空态不因推广请求失败而冒出额外报错
            ui = PromoUi.Hidden
        }
    }

    when (val state = ui) {
        PromoUi.Loading -> {
            Text(
                stringResource(R.string.rd_promo_loading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = modifier.padding(top = Dims.SpacingM)
            )
        }
        is PromoUi.Ready -> PromoCard(state.items, modifier)
        else -> Unit
    }
}

@Composable
private fun PromoCard(items: List<PddOfficialItem>, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(top = Dims.SpacingM),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(Modifier.padding(Dims.SpacingM)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        stringResource(R.string.rd_promo_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = Dims.SpacingS, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.width(Dims.SpacingS))
                Text(
                    stringResource(R.string.rd_promo_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                stringResource(R.string.rd_promo_disclosure),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Dims.SpacingXS)
            )
            items.take(PROMO_MAX_ITEMS).forEach { item ->
                Column(Modifier.fillMaxWidth().padding(top = Dims.SpacingM)) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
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
    }
}

/** 空结果推广最多展示 4 条：只占一屏一小块，不把空态变成广告墙。 */
private const val PROMO_MAX_ITEMS = 4
