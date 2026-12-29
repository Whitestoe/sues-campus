package com.sues.campusassistant.ui.appearance

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.LanguageSettings
import com.sues.campusassistant.ui.home.HomeWidgetPreviewSamples
import com.sues.campusassistant.ui.home.HomeWidgetRenderer
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.theme.CardTier
import com.sues.campusassistant.ui.theme.SettingsCheck
import com.sues.campusassistant.ui.theme.SettingsGroup
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.containerSpec
import com.sues.campusassistant.ui.theme.currentThemeMode
import com.sues.campusassistant.ui.theme.effectiveSurfaceOpacity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun AppearancePage(
    settings: AppearanceSettings,
    busy: Boolean,
    message: String,
    modifier: Modifier = Modifier,
    onUpdate: (AppearanceSettings) -> Unit,
    onPickImage: (Uri) -> Unit,
    onRemoveImage: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val normalizedSettings = remember(settings) { settings.normalized() }
    var draft by remember(settings) { mutableStateOf(settings.simplifiedForEditor()) }
    var preparingImage by remember { mutableStateOf(false) }
    val mode = currentThemeMode()
    val palette = remember(draft.themePreset, mode) {
        AppearancePalettes.find(draft.themePreset).palette(mode)
    }
    val previewState = remember { HomeWidgetPreviewSamples.state(System.currentTimeMillis()) }
    val imageCropper = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            onPickImage(uri)
        }
    }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            preparingImage = true
            scope.launch {
                val localUri = withContext(Dispatchers.IO) {
                    runCatching {
                        copyPickedImage(context, uri, prefix = "selected-background")
                    }.getOrNull()
                }
                preparingImage = false
                if (localUri == null) {
                    Toast.makeText(context, context.getString(R.string.str_0090), Toast.LENGTH_SHORT).show()
                } else {
                    imageCropper.launch(
                        CropBackgroundActivity.intent(
                            context = context,
                            inputUri = localUri,
                            themeId = draft.themePreset,
                            aspectRatioX = configuration.screenWidthDp.coerceAtLeast(1),
                            aspectRatioY = configuration.screenHeightDp.coerceAtLeast(1),
                        )
                    )
                }
            }
        }
    }

    fun commit(value: AppearanceSettings) {
        val normalized = value.normalized().simplifiedForEditor()
        draft = normalized
        onUpdate(normalized)
    }

    LaunchedEffect(normalizedSettings) {
        val simplified = normalizedSettings.simplifiedForEditor()
        if (simplified != normalizedSettings) onUpdate(simplified)
    }

    CompositionLocalProvider(
        LocalAppearancePalette provides palette,
        LocalAppearanceSettings provides draft,
    ) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.str_0091), color = palette.accent, fontSize = 14.sp)
                        }
                        Text(
                            stringResource(R.string.str_0092),
                            modifier = Modifier.weight(1f),
                            color = palette.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(
                            onClick = {
                                draft = AppearanceSettings()
                                onReset()
                            },
                            enabled = !busy,
                        ) {
                            Text(
                                stringResource(R.string.str_0093),
                                color = if (busy) palette.tertiaryText else palette.accent,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (busy) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.accent,
                            trackColor = palette.outline,
                        )
                    }
                    if (message.isNotBlank() || busy) {
                        Text(
                            text = message.ifBlank { stringResource(R.string.str_0094) },
                            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                            color = palette.secondaryText,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // 每页唯一的 PRIMARY 强调容器：真实首页组件的实时预览。
            item(key = "preview") {
                val spec = containerSpec(CardTier.PRIMARY)
                val density = LocalDensity.current
                val previewDesc = stringResource(R.string.appearance_widget_preview)
                AppearanceBackground(
                    settings = draft,
                    palette = palette,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(spec.shape)
                        .background(spec.brush, spec.shape)
                        .border(spec.outlineWidth, spec.outlineColor, spec.shape)
                        .semantics { contentDescription = previewDesc },
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.str_0095),
                            color = palette.primaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val widgetHeight = HomeWidgetTokens
                                .heightForContentWidth(140.dp, density.fontScale)
                                .coerceIn(120.dp, 156.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = widgetHeight),
                            ) {
                                HomeWidgetRenderer(
                                    widgetId = HomeWidgetId.NEXT_CLASS_COMPACT,
                                    state = previewState,
                                    mode = HomeWidgetRenderMode.PREVIEW,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = widgetHeight),
                            ) {
                                HomeWidgetRenderer(
                                    widgetId = HomeWidgetId.CAMPUS_CARD_COMPACT,
                                    state = previewState,
                                    mode = HomeWidgetRenderMode.PREVIEW,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "theme") {
                val modeLabel = stringResource(
                    if (mode == ThemeMode.DARK) R.string.str_0101 else R.string.str_0100
                )
                val selectedLabel = stringResource(R.string.appearance_selected)
                SettingsGroup(
                    title = stringResource(R.string.str_0096),
                    footer = stringResource(R.string.str_0097),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .selectableGroup()
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppearancePalettes.presets.forEach { preset ->
                            ThemePreviewOption(
                                label = stringResource(preset.labelRes),
                                modeLabel = modeLabel,
                                selectedLabel = selectedLabel,
                                palette = preset.palette(mode),
                                selected = draft.themePreset == preset.id,
                                enabled = !busy,
                                onClick = {
                                    commit(
                                        draft.copy(
                                            themePreset = preset.id,
                                            customAccent = null,
                                            widgetCategoryThemes = emptyMap(),
                                        )
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item(key = "mode") {
                SettingsGroup(title = stringResource(R.string.str_0098)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearanceMode.entries.forEach { appearanceMode ->
                            val selected = draft.appearanceMode == appearanceMode
                            val label = when (appearanceMode) {
                                AppearanceMode.SYSTEM -> stringResource(R.string.str_0099)
                                AppearanceMode.LIGHT -> stringResource(R.string.str_0100)
                                AppearanceMode.DARK -> stringResource(R.string.str_0101)
                            }
                            ModeOption(
                                label = label,
                                selected = selected,
                                enabled = !busy,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { commit(draft.copy(appearanceMode = appearanceMode)) },
                            )
                        }
                    }
                }
            }

            item(key = "language") {
                val currentLanguage = LanguageSettings.current(context)
                SettingsGroup(
                    title = stringResource(R.string.str_0732),
                    footer = stringResource(R.string.str_0736),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LanguageChoices.forEach { (tag, labelRes) ->
                            val selected = currentLanguage == tag
                            ModeOption(
                                label = stringResource(labelRes),
                                selected = selected,
                                enabled = !busy,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { LanguageSettings.apply(context, tag) },
                            )
                        }
                    }
                }
            }

            item(key = "background") {
                val hasImage = draft.backgroundMode == BackgroundMode.IMAGE &&
                    draft.imagePath == AppearanceFiles.BACKGROUND
                val previewDesc = stringResource(R.string.appearance_background_preview)
                val shape = RoundedCornerShape(14.dp)
                SettingsGroup(
                    title = stringResource(R.string.str_0102),
                    footer = stringResource(R.string.str_0103),
                ) {
                    // 单层大图预览：直接展示实际遮罩/模糊效果，并叠一张示例卡体现组件透明度。
                    AppearanceBackground(
                        settings = draft,
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 12.dp)
                            .heightIn(min = 176.dp)
                            .clip(shape)
                            .border(1.dp, palette.outline.copy(alpha = 0.8f), shape)
                            .semantics { contentDescription = previewDesc },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(12.dp),
                        ) {
                            val sampleShape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(sampleShape)
                                    .background(
                                        palette.surfaceRaised.copy(
                                            alpha = effectiveSurfaceOpacity(draft, mode),
                                        ),
                                        sampleShape,
                                    )
                                    .border(1.dp, palette.outline.copy(alpha = 0.6f), sampleShape)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.accent),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(72.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.primaryText.copy(alpha = 0.85f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(52.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.secondaryText.copy(alpha = 0.8f)),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { imagePicker.launch("image/*") },
                            enabled = !busy && !preparingImage,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (hasImage) R.string.str_0755 else R.string.str_0756
                                ),
                                fontSize = 13.sp,
                            )
                        }
                        if (hasImage) {
                            OutlinedButton(
                                onClick = onRemoveImage,
                                enabled = !busy && !preparingImage,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                border = BorderStroke(1.dp, palette.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = palette.surfaceVariant,
                                    contentColor = palette.primaryText,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(stringResource(R.string.str_0104), fontSize = 13.sp)
                            }
                        }
                    }
                    Text(
                        text = when {
                            preparingImage -> stringResource(R.string.str_0105)
                            hasImage -> stringResource(R.string.str_0106)
                            else -> stringResource(R.string.str_0107)
                        },
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp),
                        color = palette.tertiaryText,
                        fontSize = 12.sp,
                    )
                    SliderRow(
                        label = stringResource(R.string.appearance_scrim_label),
                        valueText = "${(draft.backgroundScrim * 100f).roundToInt()}%",
                        value = draft.backgroundScrim,
                        valueRange = 0f..1f,
                        enabled = !busy,
                        palette = palette,
                        helper = stringResource(R.string.appearance_scrim_hint),
                        onValueChange = { draft = draft.copy(backgroundScrim = it) },
                        onValueChangeFinished = { commit(draft) },
                    )
                    SliderRow(
                        label = stringResource(R.string.str_0108),
                        valueText = "${draft.blurRadius.roundToInt()} dp",
                        value = draft.blurRadius,
                        valueRange = 0f..24f,
                        enabled = !busy,
                        palette = palette,
                        helper = stringResource(
                            if (draft.backgroundMode == BackgroundMode.IMAGE) {
                                R.string.str_0109
                            } else {
                                R.string.str_0110
                            }
                        ),
                        onValueChange = { draft = draft.copy(blurRadius = it) },
                        onValueChangeFinished = { commit(draft) },
                    )
                }
            }

            item(key = "opacity") {
                SettingsGroup(title = stringResource(R.string.str_0111)) {
                    SliderRow(
                        label = stringResource(R.string.str_0112),
                        valueText = "${(draft.widgetOpacity * 100f).roundToInt()}%",
                        value = draft.widgetOpacity,
                        valueRange = 0.5f..1f,
                        enabled = !busy,
                        palette = palette,
                        helper = stringResource(R.string.str_0113),
                        onValueChange = { draft = draft.copy(widgetOpacity = it) },
                        onValueChangeFinished = { commit(draft) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    palette: SemanticPalette,
    helper: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                valueText,
                color = palette.secondaryText,
                fontSize = 12.sp,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.outline,
            ),
        )
        Text(
            helper,
            color = palette.tertiaryText,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun ModeOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    palette: SemanticPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(SuesDesignTokens.Radius.Control)
    val semanticsModifier = Modifier.semantics {
        this.selected = selected
        role = Role.RadioButton
    }
    if (selected) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .heightIn(min = SuesDesignTokens.Touch.MinTarget)
                .then(semanticsModifier),
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Text(
                label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .heightIn(min = SuesDesignTokens.Touch.MinTarget)
                .then(semanticsModifier),
            shape = shape,
            border = BorderStroke(1.dp, palette.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = palette.surfaceVariant,
                contentColor = palette.primaryText,
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        ) {
            Text(
                label,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 9:16 迷你手机预览：真实使用该主题的 palette 绘制迷你首页
 * （背景渐变、唯一强调主卡、轻量次卡、底部导航条）。
 */
@Composable
private fun ThemePreviewOption(
    label: String,
    modeLabel: String,
    selectedLabel: String,
    palette: SemanticPalette,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val outerShape = RoundedCornerShape(14.dp)
    val screenShape = RoundedCornerShape(10.dp)
    val description = buildString {
        append(label)
        append(", ")
        append(modeLabel)
        if (selected) {
            append(", ")
            append(selectedLabel)
        }
    }
    Column(
        modifier = modifier
            .width(116.dp)
            .clip(outerShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
                .clip(screenShape)
                .background(palette.backgroundBrush, screenShape)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) palette.accent else palette.outline.copy(alpha = 0.55f),
                    shape = screenShape,
                ),
        ) {
            ThemeMiniPhone(palette = palette)
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsCheck(tint = palette.onAccent, modifier = Modifier.size(12.dp))
                }
            }
        }
        Text(
            text = label,
            color = SuesColors.PrimaryText,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
        Text(
            text = modeLabel,
            color = SuesColors.SecondaryText,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ThemeMiniPhone(palette: SemanticPalette, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundBrush)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // 顶栏：标题条 + 头像圆点
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.primaryText.copy(alpha = 0.72f)),
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
            )
        }
        // 唯一强调主卡（对应校园卡 PRIMARY）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.15f)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(palette.primaryContainer, palette.surfaceRaised),
                    ),
                )
                .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(palette.accent),
            )
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.primaryText.copy(alpha = 0.90f)),
            )
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(palette.secondaryText.copy(alpha = 0.80f)),
            )
        }
        // 两张轻量次卡（STANDARD）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.85f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceContainerLow)
                    .border(1.dp, palette.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(palette.secondaryText.copy(alpha = 0.8f)),
                )
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.primaryText.copy(alpha = 0.85f)),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceContainerLow)
                    .border(1.dp, palette.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.primaryText.copy(alpha = 0.8f)),
                )
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(palette.secondaryText.copy(alpha = 0.7f)),
                )
            }
        }
        // 通栏轻量次卡（TONAL）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.62f)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surfaceContainerLow)
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(palette.secondaryText.copy(alpha = 0.8f)),
            )
            Box(
                modifier = Modifier
                    .width(30.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.primaryText.copy(alpha = 0.85f)),
            )
        }
        // 底部导航条
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.navItem)
                .border(1.dp, palette.outline.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(4) { index ->
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == 0) palette.accent
                            else palette.navInactive.copy(alpha = 0.7f)
                        ),
                )
            }
        }
    }
}

private val LanguageChoices = listOf(
    LanguageSettings.SYSTEM to R.string.str_0733,
    LanguageSettings.CHINESE to R.string.str_0734,
    LanguageSettings.ENGLISH to R.string.str_0735,
)

private fun AppearanceSettings.simplifiedForEditor(): AppearanceSettings = copy(
    customAccent = null,
    backgroundMode = if (backgroundMode == BackgroundMode.SOLID) BackgroundMode.THEME else backgroundMode,
    solidColor = null,
    imageScale = 1f,
    imageOffsetX = 0f,
    imageOffsetY = 0f,
    dimAmount = 0.48f,
    widgetCategoryThemes = emptyMap(),
)
