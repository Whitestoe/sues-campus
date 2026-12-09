package com.sues.campusassistant.widget

import androidx.compose.ui.res.stringResource

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sues.campusassistant.NextClassWidgetProvider
import com.sues.campusassistant.R
import com.sues.campusassistant.ui.appearance.AppearanceBackground
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.AppearanceStore
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.appearance.ThemeMode
import com.sues.campusassistant.ui.home.HomeWidgetPreviewSamples
import com.sues.campusassistant.ui.home.HomeWidgetRenderer
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (
            appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID ||
            appWidgetManager.getAppWidgetInfo(appWidgetId) == null
        ) {
            finish()
            return
        }
        val configStore = WidgetConfigStore(this)
        val initialConfig = configStore.read(appWidgetId, providerKind(appWidgetId))
        val appSettings = AppearanceStore(this).read()
        val initialOptions = appWidgetManager.getAppWidgetOptions(appWidgetId)
        val initialSize = WidgetSize.forBounds(
            initialOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            initialOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
        )
        setContent {
            var config by remember { mutableStateOf(initialConfig) }
            val systemDark = (
                resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
                )
            val mode = appSettings.appearanceMode.resolveThemeMode(systemDark)
            val palette = AppearancePalettes.resolve(appSettings, mode)
            CompositionLocalProvider(
                LocalAppearanceSettings provides appSettings,
                LocalAppearancePalette provides palette,
            ) {
                MaterialTheme(
                    colorScheme = darkColorScheme(
                        primary = palette.accent,
                        onPrimary = palette.onAccent,
                        background = palette.backgroundBottom,
                        onBackground = palette.primaryText,
                        surface = palette.surface,
                        onSurface = palette.primaryText,
                        surfaceVariant = palette.surfaceRaised,
                        onSurfaceVariant = palette.secondaryText,
                        outline = palette.outline,
                    )
                ) {
                    AppearanceBackground(
                        settings = appSettings,
                        palette = palette,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(20.dp)
                        ) {
                            Text(
                                text = getString(R.string.widget_config_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primaryText,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.str_0605),
                                color = palette.secondaryText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(14.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                DesktopWidgetPreview(
                                    kind = config.kind,
                                    large = initialSize == WidgetSize.T3 ||
                                        initialSize == WidgetSize.T4,
                                )
                                Text(
                                    stringResource(R.string.str_0606),
                                    color = palette.primaryText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
                                )
                                WidgetKind.entries.chunked(2).forEach { rowKinds ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        rowKinds.forEach { kind ->
                                            WidgetKindChoice(
                                                kind = kind,
                                                selected = config.kind == kind,
                                                modifier = Modifier.weight(1f),
                                                onClick = {
                                                    config = config.copy(kind = kind)
                                                },
                                            )
                                        }
                                        if (rowKinds.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = ::finish) {
                                    Text(getString(R.string.widget_config_cancel))
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val simplified = config.copy(
                                            themePreset = null,
                                            backgroundMode = null,
                                            solidColor = null,
                                            opacity = WidgetConfig.DEFAULT_OPACITY,
                                        )
                                        configStore.write(appWidgetId, simplified)
                                        CampusAppWidgets.update(this@WidgetConfigActivity, appWidgetId)
                                        CampusAppWidgets.updateAll(this@WidgetConfigActivity)
                                        setResult(
                                            RESULT_OK,
                                            Intent().putExtra(
                                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                appWidgetId,
                                            ),
                                        )
                                        finish()
                                    }
                                ) {
                                    Text(getString(R.string.widget_config_save))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun providerKind(appWidgetId: Int): WidgetKind =
        when (AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className) {
            NextClassWidgetProvider::class.java.name -> WidgetKind.NEXT_CLASS
            ExamWidgetProvider::class.java.name -> WidgetKind.EXAMS
            LearningWidgetProvider::class.java.name -> WidgetKind.LEARNING
            CampusCardWidgetProvider::class.java.name -> WidgetKind.CAMPUS_CARD
            else -> WidgetKind.NEXT_CLASS
        }
}

@Composable
private fun DesktopWidgetPreview(
    kind: WidgetKind,
    large: Boolean,
) {
    val palette = LocalAppearancePalette.current
    val state = remember { HomeWidgetPreviewSamples.state(System.currentTimeMillis()) }
    val widgetId = kind.previewId(large)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surface)
            .border(
                1.dp,
                // v1.3：预览与 runtime 桌面组件同步改为浅色不透明中性边框
                if (palette.mode == ThemeMode.LIGHT) {
                    palette.widgetBorder
                } else {
                    palette.widgetOverlay.copy(alpha = 0.12f)
                },
                RoundedCornerShape(24.dp),
            )
            .padding(14.dp),
    ) {
        val widgetHeight = HomeWidgetTokens.heightForContentWidth(
            maxWidth,
            LocalDensity.current.fontScale,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(widgetHeight),
        ) {
            HomeWidgetRenderer(
                widgetId = widgetId,
                state = state,
                mode = HomeWidgetRenderMode.PREVIEW,
            )
        }
    }
}

@Composable
private fun WidgetKindChoice(
    kind: WidgetKind,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalAppearancePalette.current
    Column(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(com.sues.campusassistant.ui.theme.SuesDesignTokens.Radius.EntryTile))
            .background(if (selected) palette.primaryContainer else palette.surfaceRaised)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) palette.accent else palette.outline,
                shape = RoundedCornerShape(
                    com.sues.campusassistant.ui.theme.SuesDesignTokens.Radius.EntryTile
                ),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            kind.title,
            color = palette.primaryText,
            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            if (selected) stringResource(R.string.str_0607) else stringResource(R.string.str_0608),
            color = if (selected) palette.accent else palette.tertiaryText,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

private fun WidgetKind.previewId(large: Boolean): HomeWidgetId = when (this) {
    WidgetKind.NEXT_CLASS -> if (large) HomeWidgetId.NEXT_CLASS_WIDE else HomeWidgetId.NEXT_CLASS_COMPACT
    WidgetKind.EXAMS -> if (large) HomeWidgetId.EXAM_WIDE else HomeWidgetId.EXAM_COMPACT
    WidgetKind.LEARNING -> if (large) HomeWidgetId.LEARNING_WIDE else HomeWidgetId.LEARNING_COMPACT
    WidgetKind.CAMPUS_CARD -> if (large) HomeWidgetId.CAMPUS_CARD_WIDE else HomeWidgetId.CAMPUS_CARD_COMPACT
}
