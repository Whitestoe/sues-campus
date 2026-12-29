package com.sues.campusassistant.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 设置/工具页统一的分组列表：一个 TONAL 分组容器 + 组标题 + 组脚注，
 * 组内每行一个操作或开关。取代以往「每张功能一张大卡」的堆叠。
 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = containerSpec(CardTier.TONAL)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (title != null) {
            Text(
                text = title,
                modifier = Modifier.padding(start = 4.dp),
                color = SuesColors.Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(spec.shape)
                .background(spec.brush, spec.shape),
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.padding(horizontal = 4.dp),
                color = SuesColors.SecondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

/** 组内分隔线，从图标列之后开始，保持左侧视觉连续。 */
@Composable
fun SettingsDivider(insetStart: Int = 52) {
    HorizontalDivider(
        modifier = Modifier.padding(start = insetStart.dp),
        color = SuesColors.Divider,
    )
}

/** 单行设置项：图标 + 标题/状态/说明 + 右侧尾巴（开关或箭头）。整行 ≥56dp 可点。 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    supporting: String? = null,
    supportingColor: Color = SuesColors.SecondaryText,
    titleColor: Color? = null,
    icon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    role: Role = Role.Button,
) {
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(enabled = enabled, role = role, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(clickableModifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            SettingsIconContainer(content = icon)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = titleColor
                    ?: if (enabled) SuesColors.PrimaryText else SuesColors.TertiaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    color = supportingColor,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            if (description != null) {
                Text(
                    text = description,
                    color = SuesColors.SecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsIconContainer(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(SuesDesignTokens.Radius.SM))
            .background(SuesColors.PrimaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 整行 switchable 的开关项，语义为 Role.Switch。 */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    supporting: String? = null,
    supportingColor: Color = SuesColors.SecondaryText,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    SettingsRow(
        title = title,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        description = description,
        supporting = supporting,
        supportingColor = supportingColor,
        icon = icon,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        },
        enabled = enabled,
    )
}

/** 可点击的操作行，右侧带箭头。 */
@Composable
fun SettingsActionRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    supporting: String? = null,
    supportingColor: Color = SuesColors.SecondaryText,
    titleColor: Color? = null,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        modifier = modifier,
        description = description,
        supporting = supporting,
        supportingColor = supportingColor,
        titleColor = titleColor,
        icon = icon,
        trailing = { SettingsChevron(enabled = enabled) },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
fun SettingsArrow(tint: Color = SuesColors.TertiaryText) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = 1.8.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.22f)
            lineTo(size.width * 0.64f, size.height * 0.50f)
            lineTo(size.width * 0.36f, size.height * 0.78f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun SettingsChevron(enabled: Boolean) {
    SettingsArrow(tint = if (enabled) SuesColors.TertiaryText else SuesColors.Divider)
}

/** 选中态对勾（主题预览等使用）。 */
@Composable
fun SettingsCheck(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = 2.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.52f)
            lineTo(size.width * 0.42f, size.height * 0.78f)
            lineTo(size.width * 0.86f, size.height * 0.24f)
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** 不依赖 material-icons 的轻量矢量图标。 */
enum class SettingsGlyph { BELL, SHIELD, DOC, LINK, INFO, BOLT, PHONE, LOCK, UPDATE, FEEDBACK, PALETTE, GRID, CARD }

@Composable
fun SettingsGlyphIcon(
    glyph: SettingsGlyph,
    modifier: Modifier = Modifier,
    tint: Color = SuesColors.Primary,
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val outline = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, Offset(w * x1, h * y1), Offset(w * x2, h * y2), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        when (glyph) {
            SettingsGlyph.BELL -> {
                val path = Path().apply {
                    moveTo(w * 0.22f, h * 0.70f)
                    lineTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.28f, h * 0.44f)
                    cubicTo(w * 0.28f, h * 0.18f, w * 0.72f, h * 0.18f, w * 0.72f, h * 0.44f)
                    lineTo(w * 0.72f, h * 0.62f)
                    lineTo(w * 0.78f, h * 0.70f)
                    close()
                }
                drawPath(path, tint, style = outline)
                line(0.42f, 0.84f, 0.58f, 0.84f)
            }
            SettingsGlyph.SHIELD -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.80f, h * 0.58f)
                    cubicTo(w * 0.74f, h * 0.78f, w * 0.58f, h * 0.86f, w * 0.50f, h * 0.90f)
                    cubicTo(w * 0.42f, h * 0.86f, w * 0.26f, h * 0.78f, w * 0.20f, h * 0.58f)
                    lineTo(w * 0.16f, h * 0.24f)
                    close()
                }
                drawPath(path, tint, style = outline)
            }
            SettingsGlyph.DOC -> {
                drawRoundRect(tint, Offset(w * 0.24f, h * 0.12f), Size(w * 0.52f, h * 0.76f), CornerRadius(w * 0.08f), style = outline)
                line(0.36f, 0.38f, 0.64f, 0.38f)
                line(0.36f, 0.54f, 0.64f, 0.54f)
                line(0.36f, 0.70f, 0.54f, 0.70f)
            }
            SettingsGlyph.LINK -> {
                drawCircle(tint, w * 0.16f, Offset(w * 0.34f, h * 0.50f), style = outline)
                drawCircle(tint, w * 0.16f, Offset(w * 0.66f, h * 0.50f), style = outline)
                line(0.42f, 0.50f, 0.58f, 0.50f)
            }
            SettingsGlyph.INFO -> {
                drawCircle(tint, w * 0.36f, Offset(w * 0.50f, h * 0.50f), style = outline)
                drawCircle(tint, w * 0.05f, Offset(w * 0.50f, h * 0.33f))
                line(0.50f, 0.46f, 0.50f, 0.68f)
            }
            SettingsGlyph.BOLT -> {
                val path = Path().apply {
                    moveTo(w * 0.56f, h * 0.10f)
                    lineTo(w * 0.24f, h * 0.56f)
                    lineTo(w * 0.46f, h * 0.56f)
                    lineTo(w * 0.42f, h * 0.90f)
                    lineTo(w * 0.76f, h * 0.42f)
                    lineTo(w * 0.53f, h * 0.42f)
                    close()
                }
                drawPath(path, tint, style = outline)
            }
            SettingsGlyph.PHONE -> {
                drawRoundRect(tint, Offset(w * 0.26f, h * 0.10f), Size(w * 0.48f, h * 0.80f), CornerRadius(w * 0.10f), style = outline)
                drawCircle(tint, w * 0.05f, Offset(w * 0.50f, h * 0.78f))
            }
            SettingsGlyph.LOCK -> {
                drawRoundRect(tint, Offset(w * 0.22f, h * 0.44f), Size(w * 0.56f, h * 0.44f), CornerRadius(w * 0.08f), style = outline)
                val arc = Path().apply {
                    moveTo(w * 0.32f, h * 0.44f)
                    lineTo(w * 0.32f, h * 0.32f)
                    cubicTo(w * 0.32f, h * 0.06f, w * 0.68f, h * 0.06f, w * 0.68f, h * 0.32f)
                    lineTo(w * 0.68f, h * 0.44f)
                }
                drawPath(arc, tint, style = outline)
                drawCircle(tint, w * 0.06f, Offset(w * 0.50f, h * 0.64f))
            }
            SettingsGlyph.UPDATE -> {
                drawArc(tint, startAngle = -60f, sweepAngle = 300f, useCenter = false, topLeft = Offset(w * 0.16f, h * 0.16f), size = Size(w * 0.68f, h * 0.68f), style = outline)
                line(0.62f, 0.14f, 0.80f, 0.20f)
                line(0.80f, 0.20f, 0.74f, 0.38f)
            }
            SettingsGlyph.FEEDBACK -> {
                val path = Path().apply {
                    moveTo(w * 0.16f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.18f)
                    lineTo(w * 0.84f, h * 0.66f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.28f, h * 0.86f)
                    lineTo(w * 0.28f, h * 0.66f)
                    lineTo(w * 0.16f, h * 0.66f)
                    close()
                }
                drawPath(path, tint, style = outline)
            }
            SettingsGlyph.PALETTE -> {
                drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.50f), style = outline)
                drawCircle(tint, w * 0.06f, Offset(w * 0.38f, h * 0.40f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.56f, h * 0.34f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.64f, h * 0.54f))
            }
            SettingsGlyph.GRID -> {
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.14f), Size(w * 0.30f, h * 0.30f), CornerRadius(w * 0.06f), style = outline)
                drawRoundRect(tint, Offset(w * 0.56f, h * 0.14f), Size(w * 0.30f, h * 0.30f), CornerRadius(w * 0.06f), style = outline)
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.56f), Size(w * 0.30f, h * 0.30f), CornerRadius(w * 0.06f), style = outline)
                drawRoundRect(tint, Offset(w * 0.56f, h * 0.56f), Size(w * 0.30f, h * 0.30f), CornerRadius(w * 0.06f), style = outline)
            }
            SettingsGlyph.CARD -> {
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.56f), CornerRadius(w * 0.10f), style = outline)
                line(0.16f, 0.44f, 0.84f, 0.44f)
            }
        }
    }
}
