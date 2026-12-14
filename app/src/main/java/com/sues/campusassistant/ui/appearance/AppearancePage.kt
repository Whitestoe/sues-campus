package com.sues.campusassistant.ui.appearance

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import android.app.Activity
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sues.campusassistant.LanguageSettings
import com.sues.campusassistant.ui.home.HomeWidgetPreviewSamples
import com.sues.campusassistant.ui.home.HomeWidgetRenderer
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.SurfaceKind
import com.sues.campusassistant.ui.theme.currentThemeMode
import com.sues.campusassistant.ui.theme.surfaceSpec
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                fontSize = SuesDesignTokens.Type.PageSubtitle,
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
                            message.ifBlank { stringResource(R.string.str_0094) },
                            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                            color = palette.secondaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                }
            }

            item(key = "preview") {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val widgetWidth = ((maxWidth - 30.dp) / 2).coerceAtLeast(0.dp)
                    // 预览框只用来示意配色，高度按内容上限收一下，别占掉大半屏。
                    val widgetHeight = HomeWidgetTokens.heightForContentWidth(
                        widgetWidth,
                        LocalDensity.current.fontScale,
                    ).coerceIn(120.dp, 152.dp)
                    AppearanceBackground(
                        settings = draft,
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(SuesDesignTokens.Radius.Card))
                            .border(
                                1.dp,
                                palette.outline,
                                RoundedCornerShape(SuesDesignTokens.Radius.Card),
                            ),
                    ) {
                        Column(Modifier.padding(10.dp)) {
                            Text(
                                stringResource(R.string.str_0095),
                                color = palette.primaryText,
                                fontSize = SuesDesignTokens.Type.PageSubtitle,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(widgetHeight),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(Modifier.weight(1f).fillMaxHeight()) {
                                    HomeWidgetRenderer(
                                        widgetId = HomeWidgetId.NEXT_CLASS_COMPACT,
                                        state = previewState,
                                        mode = HomeWidgetRenderMode.PREVIEW,
                                    )
                                }
                                Box(Modifier.weight(1f).fillMaxHeight()) {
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
            }

            item(key = "theme") {
                SettingsCard(title = stringResource(R.string.str_0096), palette = palette) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearancePalettes.presets.forEach { preset ->
                            ThemePresetOption(
                                label = preset.label,
                                palette = preset.palette(mode),
                                selected = draft.themePreset == preset.id,
                                enabled = !busy,
                                modifier = Modifier.width(94.dp),
                                onClick = {
                                    commit(
                                        draft.copy(
                                            themePreset = preset.id,
                                            customAccent = null,
                                            widgetCategoryThemes = emptyMap(),
                                        ),
                                    )
                                },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.str_0097),
                        color = palette.tertiaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                    Text(
                        stringResource(R.string.str_0098),
                        color = palette.secondaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppearanceMode.entries.forEach { appearanceMode ->
                            val selected = draft.appearanceMode == appearanceMode
                            val label = when (appearanceMode) {
                                AppearanceMode.SYSTEM -> stringResource(R.string.str_0099)
                                AppearanceMode.LIGHT -> stringResource(R.string.str_0100)
                                AppearanceMode.DARK -> stringResource(R.string.str_0101)
                            }
                            if (selected) {
                                Button(
                                    onClick = {
                                        commit(draft.copy(appearanceMode = appearanceMode))
                                    },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(SuesDesignTokens.Touch.MinTarget)
                                        .semantics(mergeDescendants = true) {
                                            this.selected = selected
                                            this.role = Role.RadioButton
                                        },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent,
                                    ),
                                ) {
                                    Text(
                                        label,
                                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        commit(draft.copy(appearanceMode = appearanceMode))
                                    },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(SuesDesignTokens.Touch.MinTarget)
                                        .semantics(mergeDescendants = true) {
                                            this.selected = selected
                                            this.role = Role.RadioButton
                                        },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        SuesColors.CardOutline,
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.surfaceVariant,
                                        contentColor = palette.primaryText,
                                    ),
                                ) {
                                    Text(
                                        label,
                                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "language") {
                SettingsCard(title = stringResource(R.string.str_0732), palette = palette) {
                    val currentLanguage = LanguageSettings.current(context)
                    Text(
                        stringResource(R.string.str_0736),
                        color = palette.tertiaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LanguageChoices.forEach { (tag, labelRes) ->
                            val selected = currentLanguage == tag
                            val label = stringResource(labelRes)
                            if (selected) {
                                Button(
                                    onClick = { LanguageSettings.apply(context, tag) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(SuesDesignTokens.Touch.MinTarget)
                                        .semantics(mergeDescendants = true) {
                                            this.selected = selected
                                            this.role = Role.RadioButton
                                        },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent,
                                    ),
                                ) {
                                    Text(
                                        label,
                                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { LanguageSettings.apply(context, tag) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(SuesDesignTokens.Touch.MinTarget)
                                        .semantics(mergeDescendants = true) {
                                            this.selected = selected
                                            this.role = Role.RadioButton
                                        },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        SuesColors.CardOutline,
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = palette.surfaceVariant,
                                        contentColor = palette.primaryText,
                                    ),
                                ) {
                                    Text(
                                        label,
                                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "background") {
                SettingsCard(title = stringResource(R.string.str_0102), palette = palette) {
                    Text(
                        stringResource(R.string.str_0103),
                        color = palette.secondaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                imagePicker.launch("image/*")
                            },
                            enabled = !busy && !preparingImage,
                        ) {
                            Text(
                                if (draft.imagePath == AppearanceFiles.BACKGROUND) "更换图片" else "选择图片",
                                fontSize = SuesDesignTokens.Type.PageSubtitle,
                            )
                        }
                        if (draft.imagePath == AppearanceFiles.BACKGROUND) {
                            OutlinedButton(
                                onClick = onRemoveImage,
                                enabled = !busy && !preparingImage,
                            ) {
                                Text(stringResource(R.string.str_0104), fontSize = SuesDesignTokens.Type.PageSubtitle)
                            }
                        }
                    }
                    Text(
                        if (preparingImage) {
                            stringResource(R.string.str_0105)
                        } else if (
                            draft.backgroundMode == BackgroundMode.IMAGE &&
                            draft.imagePath == AppearanceFiles.BACKGROUND
                        ) {
                            stringResource(R.string.str_0106)
                        } else {
                            stringResource(R.string.str_0107)
                        },
                        color = palette.tertiaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.str_0108),
                            modifier = Modifier.weight(1f),
                            color = palette.secondaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                        Text(
                            "${draft.blurRadius.roundToInt()} dp",
                            color = palette.primaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                    Slider(
                        value = draft.blurRadius,
                        onValueChange = { next ->
                            draft = draft.copy(blurRadius = next)
                        },
                        onValueChangeFinished = { commit(draft) },
                        valueRange = 0f..24f,
                        enabled = !busy,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.outline,
                        ),
                    )
                    Text(
                        if (draft.backgroundMode == BackgroundMode.IMAGE) {
                            stringResource(R.string.str_0109)
                        } else {
                            stringResource(R.string.str_0110)
                        },
                        color = palette.tertiaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                }
            }

            item(key = "component-glass") {
                SettingsCard(title = stringResource(R.string.str_0111), palette = palette) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.str_0112),
                            modifier = Modifier.weight(1f),
                            color = palette.secondaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                        Text(
                            "${(draft.widgetOpacity * 100).roundToInt()}%",
                            color = palette.primaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                    Slider(
                        value = draft.widgetOpacity,
                        onValueChange = { next ->
                            draft = draft.copy(widgetOpacity = next)
                        },
                        onValueChangeFinished = { commit(draft) },
                        valueRange = 0.5f..1f,
                        enabled = !busy,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.outline,
                        ),
                    )
                    Text(
                        stringResource(R.string.str_0113),
                        color = palette.tertiaryText,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                    )
                }
            }

        }
    }
}

private fun AppearanceSettings.simplifiedForEditor(): AppearanceSettings = copy(
    customAccent = null,
    backgroundMode = if (backgroundMode == BackgroundMode.SOLID) {
        BackgroundMode.THEME
    } else {
        backgroundMode
    },
    solidColor = null,
    imageScale = 1f,
    imageOffsetX = 0f,
    imageOffsetY = 0f,
    dimAmount = 0.48f,
    widgetCategoryThemes = emptyMap(),
)

@Composable
private fun SettingsCard(
    title: String,
    palette: SemanticPalette,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = surfaceSpec(SurfaceKind.SECTION_CARD)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = spec.elevation,
                shape = spec.shape,
                ambientColor = spec.ambientColor,
                spotColor = spec.spotColor,
            )
            .clip(spec.shape)
            .background(spec.brush, spec.shape)
            .border(
                1.dp,
                spec.outlineColor.copy(alpha = spec.outlineAlpha),
                spec.shape,
            ),
    ) {
        Column(
            modifier = Modifier.padding(SuesDesignTokens.Space.MD),
            verticalArrangement = Arrangement.spacedBy(SuesDesignTokens.Space.XS),
        ) {
            Text(
                title,
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun ThemePresetOption(
    label: String,
    palette: SemanticPalette,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(SuesDesignTokens.Radius.Control))
            .background(palette.surfaceRaised)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.outline,
                shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.SM))
                .background(palette.backgroundBrush),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .weight(1.3f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(SuesDesignTokens.Radius.XS))
                        .background(palette.accent),
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(SuesDesignTokens.Radius.XS))
                        .background(palette.surfaceRaised),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                label,
                color = palette.primaryText,
                fontSize = SuesDesignTokens.Type.PageSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (selected) {
                Box(Modifier.size(4.dp).background(palette.accent, CircleShape))
            }
        }
    }
}

private val LanguageChoices = listOf(
    LanguageSettings.SYSTEM to R.string.str_0733,
    LanguageSettings.CHINESE to R.string.str_0734,
    LanguageSettings.ENGLISH to R.string.str_0735,
)
