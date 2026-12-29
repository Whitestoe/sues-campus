package com.sues.campusassistant.ui.home

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.home.model.HomeWidgetCategory
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRegistry
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderState
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan
import com.sues.campusassistant.ui.home.model.isAvailable
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.SurfaceKind
import com.sues.campusassistant.ui.theme.surfaceSpec

@Composable
fun HomeWidgetPicker(
    state: HomeWidgetRenderState,
    added: Set<HomeWidgetId>,
    onAdd: (HomeWidgetId) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppearancePalette.current
    val sheetSpec = surfaceSpec(SurfaceKind.SHEET)
    val previewState = HomeWidgetPreviewSamples.state(rememberHomeNowMillis())
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .fillMaxHeight(0.92f),
                shape = sheetSpec.shape,
                color = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = palette.primaryText,
                shadowElevation = sheetSpec.elevation,
                tonalElevation = 0.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    sheetSpec.outlineColor.copy(alpha = sheetSpec.outlineAlpha),
                ),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(sheetSpec.brush, sheetSpec.shape),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.str_0161),
                                color = palette.primaryText,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.str_0162),
                                color = palette.secondaryText,
                                fontSize = SuesDesignTokens.Type.PageSubtitle,
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.str_0029), color = palette.accent, fontSize = SuesDesignTokens.Type.PageSubtitle)
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 4.dp,
                            bottom = 16.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                        verticalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                    ) {
                        HomeWidgetCategory.entries.forEach { category ->
                            item(
                                key = "category-${category.name}",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Text(
                                    stringResource(category.labelRes),
                                    color = palette.primaryText,
                                    fontSize = HomeWidgetTokens.TitleSize,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            items(
                                items = HomeWidgetRegistry.ofCategory(category).map { it.id },
                                key = HomeWidgetId::name,
                                span = { id ->
                                    GridItemSpan(
                                        if (id.span == HomeWidgetSpan.WIDE) maxLineSpan else 1
                                    )
                                },
                            ) { widgetId ->
                                WidgetPickerItem(
                                    widgetId = widgetId,
                                    state = previewState,
                                    available = widgetId.isAvailable(
                                        electricityEnabled = state.electricityFeatureEnabled,
                                        deliveryEnabled = state.expressFeatureEnabled,
                                    ),
                                    added = widgetId in added,
                                    onAdd = onAdd,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPickerItem(
    widgetId: HomeWidgetId,
    state: HomeWidgetRenderState,
    available: Boolean,
    added: Boolean,
    onAdd: (HomeWidgetId) -> Unit,
) {
    val palette = LocalAppearancePalette.current
    val addedLabel = stringResource(R.string.str_0789)
    val statusText = when {
        added -> addedLabel
        !available -> stringResource(R.string.str_0163)
        else -> null
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val widgetHeight = HomeWidgetTokens.heightForContentWidth(
            maxWidth,
            LocalDensity.current.fontScale,
        )
        val tileModifier = Modifier
            .fillMaxWidth()
            .height(widgetHeight)
            .clip(RoundedCornerShape(HomeWidgetTokens.CardRadius))
            .alpha(if (available) 1f else 0.42f)
            .clickable(enabled = available && !added, role = Role.Button) { onAdd(widgetId) }
            .semantics {
                selected = added
                if (!available) {
                    disabled()
                }
                if (statusText != null) {
                    stateDescription = statusText
                }
            }
        Box(
            modifier = tileModifier,
        ) {
            HomeWidgetRenderer(
                widgetId = widgetId,
                state = state,
                mode = HomeWidgetRenderMode.PREVIEW,
            )
            if (!available || added) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(palette.backgroundBottom.copy(alpha = 0.42f)),
                )
            }
            if (added) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .background(palette.surfaceRaised, CircleShape)
                        .semantics { contentDescription = addedLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "✓",
                        color = palette.success,
                        fontSize = SuesDesignTokens.Type.PageSubtitle,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (!available) {
                Text(
                    stringResource(R.string.str_0163),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(palette.surfaceRaised.copy(alpha = 0.94f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    color = palette.secondaryText,
                    fontSize = SuesDesignTokens.Type.WidgetTertiary,
                )
            }
        }
    }
}
