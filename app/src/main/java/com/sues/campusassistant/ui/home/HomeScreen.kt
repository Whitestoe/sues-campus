package com.sues.campusassistant.ui.home

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sues.campusassistant.CampusViewModel
import com.sues.campusassistant.ui.home.model.HomeWidgetActions
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderState
import com.sues.campusassistant.ui.home.model.HomeWidgetSpan
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.motion.FeedbackMotion
import com.sues.campusassistant.ui.motion.rememberReduceMotion
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.suesScreenBackground
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * 首页：按窗口宽度自适应的原子组件网格 + 布局编辑。
 * 组件只接收 HomeWidgetRenderState；拖拽期间只更新预览顺序，松手后才保存。
 */
@Composable
fun HomeScreen(
    viewModel: CampusViewModel,
    modifier: Modifier,
    layoutMode: Boolean,
    updateVersion: String?,
    onOpenWidget: (HomeWidgetId) -> Unit,
    onOpenUpdate: () -> Unit,
    onConfigureRoom: () -> Unit,
    onAccessibilitySettings: () -> Unit,
    onFinishLayout: () -> Unit,
) {
    val context = LocalContext.current
    var accessibilityPromptVisible by remember { mutableStateOf(false) }
    var pickerVisible by remember { mutableStateOf(false) }
    var ordered by remember(viewModel.homeModules) { mutableStateOf(viewModel.homeModules) }
    val haptic = LocalHapticFeedback.current
    // 洗衣订单在跑时保留秒级刷新（卡片要显示 mm:ss），其余时间降到 60 秒，避免整页每秒重组。
    val tickingSecond = viewModel.laundryOrder?.let {
        HomeWidgetSelectors.laundryRemainingSeconds(it, System.currentTimeMillis()) in 1..7_200
    } == true
    val nowMillis = rememberHomeNowMillis(if (tickingSecond) 1_000L else 60_000L)
    val renderState = remember(
        nowMillis,
        viewModel.academicSnapshot,
        viewModel.card,
        viewModel.learningSnapshot,
        viewModel.electricityReading,
        viewModel.laundryOrder,
        viewModel.laundryHistory,
        viewModel.laundryLoggedIn,
        viewModel.expressParcels,
        viewModel.expressFeatureEnabled,
        viewModel.electricityFeatureEnabled,
        viewModel.cardNeedsLogin,
        viewModel.roomPath,
        viewModel.accessibilityEnabled,
    ) {
        HomeWidgetRenderState(
            nowMillis = nowMillis,
            academic = viewModel.academicSnapshot,
            card = viewModel.card,
            learning = viewModel.learningSnapshot,
            electricity = viewModel.electricityReading,
            laundryOrder = viewModel.laundryOrder,
            laundryHistory = viewModel.laundryHistory,
            laundryLoggedIn = viewModel.laundryLoggedIn,
            expressParcels = viewModel.expressParcels,
            expressFeatureEnabled = viewModel.expressFeatureEnabled,
            electricityFeatureEnabled = viewModel.electricityFeatureEnabled,
            cardNeedsLogin = viewModel.cardNeedsLogin,
            roomPath = viewModel.roomPath,
            accessibilityEnabled = viewModel.accessibilityEnabled,
        )
    }
    val currentOnOpenWidget by rememberUpdatedState(onOpenWidget)
    val currentOnConfigureRoom by rememberUpdatedState(onConfigureRoom)
    val actions = remember(viewModel, context) {
        HomeWidgetActions(
            onOpen = { currentOnOpenWidget(it) },
            onConfigureRoom = { currentOnConfigureRoom() },
            onAccessibilityPrompt = { accessibilityPromptVisible = true },
            onQueryElectricity = {
                when {
                    !viewModel.roomPath.all(String::isNotBlank) -> currentOnConfigureRoom()
                    !viewModel.accessibilityEnabled -> accessibilityPromptVisible = true
                    !viewModel.startElectricityAutomation() ->
                        Toast.makeText(context, context.getString(R.string.str_0146), Toast.LENGTH_SHORT).show()
                }
            },
            onRechargeElectricity = {
                when {
                    !viewModel.roomPath.all(String::isNotBlank) -> currentOnConfigureRoom()
                    !viewModel.accessibilityEnabled -> accessibilityPromptVisible = true
                    !viewModel.startElectricityRecharge() ->
                        Toast.makeText(context, context.getString(R.string.str_0147), Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
    // 已放置的模块一律渲染：余电/快递在工具箱里关闭时，卡片由组件自身显示「已关闭」，
    // 而不是从首页消失，免得用户以为布局被重置（isAvailable 只用于「能否添加」）。
    val visibleItems = ordered
    val hiddenItems = emptyList<HomeWidgetPlacement>()
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    val hitSlop = with(LocalDensity.current) { 8.dp.toPx() }
    var pageBounds by remember { mutableStateOf(Rect.Zero) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var dragging by remember { mutableStateOf<HomeGridEntry?>(null) }
    var dragPreview by remember { mutableStateOf<List<HomeGridEntry>>(emptyList()) }
    var dragSlots by remember { mutableStateOf<List<HomeDragSlot>>(emptyList()) }
    var dragSourceBounds by remember { mutableStateOf(Rect.Zero) }
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dropActive by remember { mutableStateOf(false) }
    /** 承载拖拽手势的容器在根坐标中的位置（网格外层 Box）。 */
    var dragLayerBounds by remember { mutableStateOf(Rect.Zero) }
    /** 手指最近一次的根坐标位置，供拖拽自动滚动使用。 */
    var lastDragPoint by remember { mutableStateOf(Offset.Zero) }
    val renderedEntries = if (dragging == null) {
        HomeLayoutEditor.entriesOf(visibleItems)
    } else {
        dragPreview
    }

    fun resetDrag() {
        dragging = null
        dragPreview = emptyList()
        dragSlots = emptyList()
        dragSourceBounds = Rect.Zero
        dragOrigin = Offset.Zero
        dragOffset = Offset.Zero
        dropActive = false
    }

    fun finishDrag() {
        if (dragging != null) {
            val committed = HomeLayoutEditor.commit(
                visible = visibleItems,
                hidden = hiddenItems,
                preview = dragPreview,
                dropActive = dropActive,
            )
            if (committed != null) {
                ordered = committed
                viewModel.updateHomeModules(committed)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        resetDrag()
    }

    fun updateDropPoint(point: Offset) {
        val targetIndex = HomeDragTargetResolver.resolve(
            point = point,
            gridBounds = gridBounds,
            slots = dragSlots,
            itemCount = visibleItems.size,
            hitSlop = hitSlop,
        )
        dropActive = targetIndex != null
        if (targetIndex == null) return

        val next = HomeLayoutEditor.movePlaceholder(dragPreview, targetIndex)
        if (next.map(HomeGridEntry::key) != dragPreview.map(HomeGridEntry::key)) {
            dragPreview = next
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun beginDrag(layerPosition: Offset) {
        val point = dragLayerBounds.topLeft + layerPosition
        val hitKey = itemBounds.entries.firstOrNull { (_, bounds) ->
            Rect(
                left = bounds.left - hitSlop,
                top = bounds.top - hitSlop,
                right = bounds.right + hitSlop,
                bottom = bounds.bottom + hitSlop,
            ).contains(point)
        }?.key ?: return
        val source = renderedEntries.firstOrNull { it.key == hitKey && !it.isPlaceholder } ?: return
        dragPreview = HomeLayoutEditor.withPlaceholder(visibleItems, source.key)
        dragSlots = visibleItems.mapIndexedNotNull { index, placement ->
            itemBounds[placement.key]
                ?.takeIf { bounds ->
                    bounds.width > 0f &&
                        bounds.height > 0f &&
                        bounds.right > gridBounds.left &&
                        bounds.left < gridBounds.right &&
                        bounds.bottom > gridBounds.top &&
                        bounds.top < gridBounds.bottom
                }
                ?.let { bounds ->
                    HomeDragSlot(
                        originalIndex = index,
                        bounds = bounds,
                    )
                }
        }
        dragging = source
        dragSourceBounds = itemBounds[source.key] ?: Rect.Zero
        dragOrigin = point
        lastDragPoint = point
        dragOffset = Offset.Zero
        dropActive = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun removeEntry(entry: HomeGridEntry) {
        val ids = entry.widgetIds.toSet()
        ordered = ordered.filterNot { it.widgetId in ids }
        viewModel.updateHomeModules(ordered)
    }

    /**
     * TalkBack 等无障碍服务的“上移/下移/置顶/置底”动作：复用拖拽的占位符移动与提交逻辑，
     * 一步提交最终顺序，不经过拖拽预览状态，也不影响长按拖拽手势。
     */
    fun moveEntryAccessible(placement: HomeWidgetPlacement, targetIndex: Int) {
        if (dragging != null) return
        val preview = HomeLayoutEditor.movePlaceholder(
            HomeLayoutEditor.withPlaceholder(visibleItems, placement.key),
            targetIndex,
        )
        val committed = HomeLayoutEditor.commit(
            visible = visibleItems,
            hidden = hiddenItems,
            preview = preview,
            dropActive = true,
        ) ?: return
        if (committed.map(HomeWidgetPlacement::key) == visibleItems.map(HomeWidgetPlacement::key)) return
        ordered = committed
        viewModel.updateHomeModules(committed)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    // 拖拽到网格上下边缘时自动滚动，便于把组件拖到屏幕外的位置。
    LaunchedEffect(dragging) {
        if (dragging == null) return@LaunchedEffect
        val edge = with(density) { FeedbackMotion.AutoScrollEdgeDp.dp.toPx() }
        val maxStep = with(density) { 12.dp.toPx() }
        while (dragging != null) {
            val y = lastDragPoint.y
            val topTrigger = gridBounds.top + edge
            val bottomTrigger = gridBounds.bottom - edge
            val delta = when {
                y < topTrigger -> -maxStep * ((topTrigger - y) / edge).coerceIn(0.15f, 1f)
                y > bottomTrigger -> maxStep * ((y - bottomTrigger) / edge).coerceIn(0.15f, 1f)
                else -> 0f
            }
            if (delta != 0f) {
                val consumed = gridState.scrollBy(delta)
                if (consumed != 0f) {
                    dragSlots = dragSlots.map { slot ->
                        slot.copy(bounds = slot.bounds.translate(0f, -consumed))
                    }
                    updateDropPoint(lastDragPoint)
                }
            }
            delay(16)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { pageBounds = it.boundsInRoot() },
    ) {
        val contentWidth = (maxWidth - HomeWidgetTokens.ScreenPadding * 2).coerceAtLeast(0.dp)
        val homeColumns = HomeWidgetTokens.columnsFor(contentWidth)
        val compactCellWidth = (
            contentWidth - HomeWidgetTokens.GridGap * (homeColumns - 1)
        ) / homeColumns
        val cardHeight = HomeWidgetTokens.heightForContentWidth(
            compactCellWidth,
            density.fontScale,
        )
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .suesScreenBackground()
                    .padding(horizontal = HomeWidgetTokens.ScreenPadding),
            ) {
                if (viewModel.message.isNotBlank()) {
                    Text(
                        viewModel.message,
                        color = if (viewModel.messageIsSuccess) {
                            HomeWidgetTokens.Success
                        } else {
                            HomeWidgetTokens.Notice
                        },
                        fontSize = HomeWidgetTokens.TertiarySize,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (visibleItems.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        shape = RoundedCornerShape(HomeWidgetTokens.CardRadius),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(HomeWidgetTokens.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(stringResource(R.string.str_0148), fontWeight = FontWeight.SemiBold)
                            Text(
                                if (layoutMode) stringResource(R.string.str_0149)
                                else stringResource(R.string.str_0150),
                                color = HomeWidgetTokens.SecondaryText,
                                fontSize = HomeWidgetTokens.SecondarySize,
                            )
                        }
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp)
                        .onGloballyPositioned { dragLayerBounds = it.boundsInRoot() }
                        .then(
                            // 手势挂在外层容器而不是覆盖层：子级网格仍能正常上下滚动，
                            // 长按后才进入拖拽，从而同时支持滚动与拖拽重排。
                            if (layoutMode) {
                                Modifier.pointerInput(layoutMode, visibleItems) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { offset -> beginDrag(offset) },
                                        onDrag = { change, amount ->
                                            if (dragging != null) {
                                                change.consume()
                                                dragOffset += amount
                                                lastDragPoint = dragOrigin + dragOffset
                                                updateDropPoint(lastDragPoint)
                                            }
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = { resetDrag() },
                                    )
                                }
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    val adaptiveColumns = HomeWidgetTokens.columnsFor(maxWidth)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(adaptiveColumns),
                        state = gridState,
                        // 拖拽进行时关闭网格自身滚动，避免与重排手势抢事件；
                        // 此时由自动滚动逻辑代劳。
                        userScrollEnabled = dragging == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { gridBounds = it.boundsInRoot() },
                        contentPadding = PaddingValues(
                            // 布局模式的底部操作条会随大字号换行变高，这里同步留出更多底部空间，
                            // 避免最后一行卡片被操作条盖住。
                            bottom = if (layoutMode) {
                                96.dp + 64.dp * (density.fontScale - 1f).coerceAtLeast(0f)
                            } else {
                                16.dp
                            },
                        ),
                        horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                        verticalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                    ) {
                        if (updateVersion != null && !layoutMode) {
                            item(
                                key = "available-update",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 58.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(HomeWidgetTokens.CardBrush)
                                        .border(
                                            width = 1.dp,
                                            color = HomeWidgetTokens.Accent.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(18.dp),
                                        )
                                        .clickable(onClick = onOpenUpdate)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            stringResource(R.string.str_0151),
                                            color = HomeWidgetTokens.SecondaryText,
                                            fontSize = HomeWidgetTokens.TertiarySize,
                                        )
                                        Text(
                                            updateVersion,
                                            color = HomeWidgetTokens.PrimaryText,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        stringResource(R.string.str_0152),
                                        modifier = Modifier.weight(0.6f),
                                        color = HomeWidgetTokens.Accent,
                                        fontSize = HomeWidgetTokens.SecondarySize,
                                        textAlign = TextAlign.End,
                                    )
                                }
                            }
                        }
                        items(
                            items = renderedEntries,
                            key = HomeGridEntry::key,
                            span = { entry ->
                                if (entry.span == HomeWidgetSpan.WIDE) {
                                    GridItemSpan(maxLineSpan)
                                } else {
                                    GridItemSpan(1)
                                }
                            },
                        ) { entry ->
                            if (entry.isPlaceholder) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = cardHeight)
                                        .then(if (reduceMotion) Modifier else Modifier.animateItem())
                                        .clip(RoundedCornerShape(HomeWidgetTokens.CardRadius))
                                        .background(
                                            if (dropActive) HomeWidgetTokens.PlaceholderFill
                                            else HomeWidgetTokens.PlaceholderIdleFill
                                        )
                                        .border(
                                            width = if (dropActive) 3.dp else 2.dp,
                                            color = if (dropActive) HomeWidgetTokens.Accent
                                            else HomeWidgetTokens.PlaceholderIdleBorder,
                                            shape = RoundedCornerShape(HomeWidgetTokens.CardRadius),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (dropActive) stringResource(R.string.str_0153) else stringResource(R.string.str_0154),
                                        color = if (dropActive) HomeWidgetTokens.Accent
                                        else HomeWidgetTokens.TertiaryText,
                                        fontSize = HomeWidgetTokens.TertiarySize,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                val removeLabel = stringResource(R.string.home_remove_module)
                                val moveUpLabel = stringResource(R.string.home_move_up)
                                val moveDownLabel = stringResource(R.string.home_move_down)
                                val moveTopLabel = stringResource(R.string.home_move_top)
                                val moveBottomLabel = stringResource(R.string.home_move_bottom)
                                val placement = entry.placement
                                val visibleIndex = placement?.let { current ->
                                    visibleItems.indexOfFirst { it.widgetId == current.widgetId }
                                } ?: -1
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(cardHeight)
                                        .then(if (reduceMotion) Modifier else Modifier.animateItem())
                                        // 布局模式下给整卡提供 TalkBack 可聚焦的自定义操作（上移/下移/置顶/置底），
                                        // 与长按拖拽共用同一套排序逻辑，不改变现有手势。
                                        .then(
                                            if (
                                                layoutMode &&
                                                dragging == null &&
                                                placement != null &&
                                                visibleIndex >= 0
                                            ) {
                                                Modifier.semantics(mergeDescendants = true) {
                                                    customActions = buildList {
                                                        if (visibleIndex > 0) {
                                                            add(
                                                                CustomAccessibilityAction(moveUpLabel) {
                                                                    moveEntryAccessible(placement, visibleIndex - 1)
                                                                    true
                                                                },
                                                            )
                                                            add(
                                                                CustomAccessibilityAction(moveTopLabel) {
                                                                    moveEntryAccessible(placement, 0)
                                                                    true
                                                                },
                                                            )
                                                        }
                                                        if (visibleIndex < visibleItems.lastIndex) {
                                                            add(
                                                                CustomAccessibilityAction(moveDownLabel) {
                                                                    moveEntryAccessible(placement, visibleIndex + 1)
                                                                    true
                                                                },
                                                            )
                                                            add(
                                                                CustomAccessibilityAction(moveBottomLabel) {
                                                                    moveEntryAccessible(placement, visibleItems.lastIndex)
                                                                    true
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .onGloballyPositioned {
                                            val bounds = it.boundsInRoot()
                                            if (itemBounds[entry.key] != bounds) {
                                                itemBounds[entry.key] = bounds
                                            }
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        propagateMinConstraints = true,
                                    ) {
                                        val contentMode = if (layoutMode) {
                                            HomeWidgetRenderMode.PREVIEW
                                        } else {
                                            HomeWidgetRenderMode.CONTENT
                                        }
                                        entry.placement?.let { placement ->
                                            HomeWidgetRenderer(
                                                widgetId = placement.widgetId,
                                                state = renderState,
                                                mode = contentMode,
                                                actions = actions,
                                            )
                                        }
                                    }
                                    // 删除按钮放在卡片内部，随网格滚动一起移动，不会与内容错位。
                                    if (layoutMode && dragging == null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 4.dp, end = 4.dp)
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .clickable(
                                                    onClickLabel = removeLabel,
                                                    role = Role.Button,
                                                ) { removeEntry(entry) }
                                                .semantics { contentDescription = removeLabel },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(HomeWidgetTokens.PillScrim)
                                                    .border(
                                                        width = 1.dp,
                                                        color = HomeWidgetTokens.Error.copy(alpha = 0.7f),
                                                        shape = RoundedCornerShape(50),
                                                    )
                                                    // 视觉上的 “×” 不再单独朗读，由外层按钮的 contentDescription 统一描述。
                                                    .clearAndSetSemantics { },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    "×",
                                                    color = HomeWidgetTokens.Error,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (viewModel.electricityFeatureEnabled &&
                    viewModel.automationStatus.isNotBlank()
                ) {
                    Text(
                        viewModel.automationStatus,
                        color = HomeWidgetTokens.Success,
                        fontSize = SuesDesignTokens.Type.WidgetTertiary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
        }
        dragging?.let { entry ->
            val width = with(density) { dragSourceBounds.width.toDp() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (dragSourceBounds.left - pageBounds.left + dragOffset.x)
                                .roundToInt(),
                            y = (dragSourceBounds.top - pageBounds.top + dragOffset.y)
                                .roundToInt(),
                        )
                    }
                    .width(width)
                    .heightIn(min = cardHeight)
                    .zIndex(20f)
                    .graphicsLayer {
                        scaleX = 1.02f
                        scaleY = 1.02f
                    }
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(HomeWidgetTokens.CardRadius),
                    ),
            ) {
                entry.placement?.let { placement ->
                    HomeWidgetRenderer(
                        widgetId = placement.widgetId,
                        state = renderState,
                        mode = HomeWidgetRenderMode.PREVIEW,
                        actions = actions,
                    )
                }
            }
        }
        if (layoutMode) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                shape = RoundedCornerShape(28.dp),
                color = SuesColors.BackgroundTop,
                border = BorderStroke(1.dp, SuesColors.Outline),
                shadowElevation = 10.dp,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(HomeWidgetTokens.GridGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { pickerVisible = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            SuesColors.Primary.copy(alpha = 0.72f),
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SuesColors.SurfaceVariant,
                            contentColor = SuesColors.PrimaryText,
                        ),
                    ) {
                        Text(stringResource(R.string.str_0155), fontWeight = FontWeight.Medium)
                    }
                    Button(
                        onClick = onFinishLayout,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuesColors.Primary,
                            contentColor = SuesColors.OnPrimary,
                        ),
                    ) {
                        Text(stringResource(R.string.str_0156), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    if (pickerVisible) {
        HomeWidgetPicker(
            state = renderState,
            added = ordered.map(HomeWidgetPlacement::widgetId).toSet(),
            onAdd = { id -> viewModel.updateHomeModules(ordered + HomeWidgetPlacement(id)) },
            onDismiss = { pickerVisible = false },
        )
    }
    if (accessibilityPromptVisible) {
        AlertDialog(
            onDismissRequest = { accessibilityPromptVisible = false },
            title = { Text(stringResource(R.string.str_0157)) },
            text = {
                Text(
                    stringResource(R.string.str_0158)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        accessibilityPromptVisible = false
                        onAccessibilitySettings()
                    },
                ) { Text(stringResource(R.string.str_0159)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        accessibilityPromptVisible = false
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                ) { Text(stringResource(R.string.str_0160)) }
            },
        )
    }
}
