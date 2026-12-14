package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.ui.home.AtomicWidgetSurface
import com.sues.campusassistant.ui.home.HomeWidgetSelectors
import com.sues.campusassistant.ui.home.WidgetBadge
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

/** 余电 · 宽版：剩余电量为主，右侧提供更新时间、寝室完整路径和查询/充值操作。 */
@Composable
fun ElectricityWideWidget(
    reading: ElectricityReading?,
    featureEnabled: Boolean,
    accessibilityEnabled: Boolean,
    roomPath: List<String>,
    nowMillis: Long,
    onQuery: (() -> Unit)?,
    onRecharge: (() -> Unit)?,
) {
    val res = LocalContext.current.resources
    AtomicWidgetSurface(
        title = stringResource(R.string.str_0197),
        badge = WidgetBadge(
            text = when {
                !featureEnabled -> stringResource(R.string.str_0198)
                accessibilityEnabled -> stringResource(R.string.str_0199)
                else -> stringResource(R.string.str_0200)
            },
            color = if (featureEnabled && accessibilityEnabled) {
                HomeWidgetTokens.Success
            } else {
                HomeWidgetTokens.Notice
            },
        ),
        onClick = null,
    ) {
        if (!featureEnabled) {
            WidgetFeatureDisabled()
        } else {
            WidgetWideLayout(
                primary = {
                    WidgetPrimaryValue(
                        value = reading?.remaining ?: "—",
                        caption = stringResource(R.string.str_0201),
                        wide = true,
                    )
                    WidgetLine(
                        text = reading?.let {
                            HomeWidgetSelectors.lastUpdatedLabel(it.fetchedAt, nowMillis, res)
                        } ?: stringResource(R.string.str_0205),
                        color = HomeWidgetTokens.TertiaryText,
                        tertiary = true,
                    )
                },
                secondary = {
                    WidgetLine(
                        roomPath.filter(String::isNotBlank).joinToString(" / ")
                            .ifBlank { reading?.roomName ?: stringResource(R.string.str_0206) },
                        color = HomeWidgetTokens.SecondaryText,
                        maxLines = 2,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap / 2),
                    ) {
                        WidgetActionButton(
                            text = stringResource(R.string.str_0207),
                            enabled = onQuery != null,
                            onClick = { onQuery?.invoke() },
                        )
                        WidgetActionButton(
                            text = stringResource(R.string.str_0208),
                            enabled = onRecharge != null,
                            onClick = { onRecharge?.invoke() },
                            outlined = true,
                        )
                    }
                },
            )
        }
    }
}
