package com.sues.campusassistant.ui.home.components

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.theme.SuesDesignTokens

/** 主数据：大数字或倒计时，衬线字体，单位与基线对齐。 */
@Composable
internal fun WidgetPrimaryValue(
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    valueColor: Color = HomeWidgetTokens.PrimaryText,
    unit: String = "",
) {
    Column(modifier = modifier) {
        // 信息顺序：标签 → 主值 → 元信息。标签先行，避免大字号下主值被固定高度裁切。
        if (caption.isNotBlank()) {
            Text(
                caption,
                color = HomeWidgetTokens.SecondaryText,
                fontSize = HomeWidgetTokens.PrimaryUnitSize,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row {
            Text(
                value,
                modifier = Modifier.alignByBaseline(),
                color = valueColor,
                fontSize = if (wide) HomeWidgetTokens.PrimaryWideValueSize
                else HomeWidgetTokens.PrimaryValueSize,
                style = TextStyle(
                    fontFeatureSettings = "tnum",
                ),
                maxLines = SuesDesignTokens.Type.MaxLinesPrimaryValue,
                overflow = TextOverflow.Ellipsis,
            )
            if (unit.isNotBlank()) {
                Spacer(Modifier.width(3.dp))
                Text(
                    unit,
                    modifier = Modifier.alignByBaseline(),
                    color = HomeWidgetTokens.SecondaryText,
                    fontSize = HomeWidgetTokens.PrimaryUnitSize,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun WidgetLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HomeWidgetTokens.SecondaryText,
    maxLines: Int = 2,
    tertiary: Boolean = false,
    semibold: Boolean = false,
) {
    Text(
        text,
        modifier = modifier,
        color = color,
        fontSize = if (tertiary) HomeWidgetTokens.TertiarySize else HomeWidgetTokens.SecondarySize,
        fontWeight = if (semibold) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun WidgetEmptyHint(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        WidgetLine(text, color = HomeWidgetTokens.TertiaryText, maxLines = 2)
    }
}

@Composable
internal fun TimeAnchorChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HomeWidgetTokens.Accent,
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(SuesDesignTokens.Radius.Chip))
            .background(HomeWidgetTokens.PlaceholderIdleFill)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = color,
        fontSize = HomeWidgetTokens.TertiarySize,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun ProgressMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = HomeWidgetTokens.Accent,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(SuesDesignTokens.Type.MeterHeight)
            .clip(RoundedCornerShape(SuesDesignTokens.Radius.AccentBar))
            .background(HomeWidgetTokens.PlaceholderIdleFill),
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .width(maxWidth * fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color),
        )
    }
}

@Composable
internal fun DenseStateLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = HomeWidgetTokens.SecondaryText,
) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        color = color,
        fontSize = HomeWidgetTokens.TertiarySize,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 宽版统一布局：左侧主指标区 55%，右侧第二层信息 45%。 */
@Composable
internal fun WidgetWideLayout(
    primary: @Composable ColumnScope.() -> Unit,
    secondary: @Composable ColumnScope.() -> Unit,
) {
    // 整组内容在卡片内垂直居中；两列保持顶部对齐，不能各自居中导致左右首行错位。
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.weight(HomeWidgetTokens.WidePrimaryFraction),
                verticalArrangement = Arrangement.spacedBy(
                    HomeWidgetTokens.GridGap / 3,
                    Alignment.Top,
                ),
                content = primary,
            )
            Column(
                modifier = Modifier.weight(1f - HomeWidgetTokens.WidePrimaryFraction),
                verticalArrangement = Arrangement.spacedBy(
                    HomeWidgetTokens.GridGap / 2,
                    Alignment.Top,
                ),
                content = secondary,
            )
        }
    }
}

/** 紧凑版统一布局：主数据占主要面积，底部保留一条上下文或一个操作。 */
@Composable
internal fun WidgetCompactLayout(
    primary: @Composable ColumnScope.() -> Unit,
    secondary: @Composable ColumnScope.() -> Unit,
) {
    // 整块内容垂直+水平居中：卡片被拉高或撑宽时，信息不会挤在左上角留出大片空白；
    // 也不再用「主信息贴顶、次要信息贴底」的两段式，避免卡片变矮时两块内容互相重叠。
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(
            HomeWidgetTokens.GridGap / 3,
            Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.Start,
    ) {
        primary()
        secondary()
    }
}

@Composable
internal fun RowScope.WidgetActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    outlined: Boolean = false,
) {
    val modifier = Modifier
        .weight(1f)
        .heightIn(min = HomeWidgetTokens.ActionHeight)
    val label: @Composable () -> Unit = {
        Text(
            text,
            fontSize = HomeWidgetTokens.ActionTextSize,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = HomeWidgetTokens.GridGap / 4
            ),
            content = { label() },
        )
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = HomeWidgetTokens.GridGap / 4
            ),
            content = { label() },
        )
    }
}

/** 组件在工具箱未开启时的正常业务状态，预览中同样如此展示。 */
@Composable
internal fun WidgetFeatureDisabled() {
    WidgetEmptyHint(stringResource(R.string.str_0604))
}
