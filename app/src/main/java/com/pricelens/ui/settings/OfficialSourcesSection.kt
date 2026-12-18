package com.pricelens.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pricelens.ui.theme.Dims

/**
 * 设置页 · 官方数据源分组容器。
 *
 * 只负责纵向排布：京东联盟（[JdOfficialSourcesBlock]）在上，分隔线之后是拼多多多多进宝
 * （[PddOfficialSourcesBlock]）。两个官方源各自维护状态与 UI，互不共享表单状态。
 */
@Composable
fun OfficialSourcesSection() {
    Column(Modifier.fillMaxWidth()) {
        JdOfficialSourcesBlock()
        // 2026-12：同一分组下第二个官方源 —— 拼多多多多进宝（2.9.4）
        HorizontalDivider(Modifier.padding(vertical = Dims.SpacingM))
        PddOfficialSourcesBlock()
    }
}
