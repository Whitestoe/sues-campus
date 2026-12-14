package com.sues.campusassistant.ui.webshortcuts

import androidx.compose.ui.res.stringResource
import com.sues.campusassistant.R

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sues.campusassistant.data.CampusNetworkProbe
import com.sues.campusassistant.data.WebShortcut
import com.sues.campusassistant.data.WebShortcutStore
import com.sues.campusassistant.ui.appearance.CropBackgroundActivity
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.appearance.SHORTCUT_ICON_MAX_EDGE
import com.sues.campusassistant.ui.appearance.copyPickedImage
import com.sues.campusassistant.ui.appearance.decodeBoundedBitmap
import com.sues.campusassistant.ui.theme.DialogDismissButton
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.SurfaceKind
import com.sues.campusassistant.ui.theme.surfaceSpec
import com.sues.campusassistant.ui.theme.suesScreenBackground
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import java.io.File

@Composable
fun WebShortcutsPage(
    modifier: Modifier,
    vpnConnected: Boolean,
    onConnectVpn: () -> Unit,
    onOpenPerfectCampus: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenUjing: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { WebShortcutStore(context) }
    var shortcuts by remember { mutableStateOf(store.read()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<WebShortcut?>(null) }
    var managementMode by remember { mutableStateOf(false) }
    var orderDirty by remember { mutableStateOf(false) }
    var pendingVpnShortcut by remember { mutableStateOf<WebShortcut?>(null) }
    var checkingShortcutId by remember { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    val reorderState = rememberReorderableLazyGridState(gridState) { from, to ->
        val fromIndex = shortcuts.indexOfFirst { it.id == from.key }
        val toIndex = shortcuts.indexOfFirst { it.id == to.key }
        if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            shortcuts = shortcuts.toMutableList().also {
                it.add(toIndex, it.removeAt(fromIndex))
            }
            orderDirty = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(vpnConnected, pendingVpnShortcut?.id) {
        val pending = pendingVpnShortcut ?: return@LaunchedEffect
        if (!vpnConnected) return@LaunchedEffect
        // VPN transport 就绪只代表隧道建立，校园网路由和门户登录可能尚未完成。
        // 必须等校内入口真正可达后再跳转，否则外部浏览器会停在打不开的页面。
        if (awaitCampusReachable()) {
            openWebsite(context, pending.url)
            pendingVpnShortcut = null
        } else {
            pendingVpnShortcut = null
            Toast.makeText(
                context,
                context.getString(R.string.str_0727),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    LaunchedEffect(pendingVpnShortcut?.id) {
        if (pendingVpnShortcut == null) return@LaunchedEffect
        delay(30_000)
        if (!com.sues.campusassistant.data.VpnStatus.isConnected(context)) {
            pendingVpnShortcut = null
            Toast.makeText(context, context.getString(R.string.str_0114), Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(reorderState.isAnyItemDragging, orderDirty) {
        if (orderDirty && !reorderState.isAnyItemDragging) {
            store.replace(shortcuts)
            orderDirty = false
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        userScrollEnabled = !reorderState.isAnyItemDragging,
        modifier = modifier
            .fillMaxSize()
            .suesScreenBackground(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "shortcut-header", span = { GridItemSpan(maxLineSpan) }) {
            ShortcutCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.str_0115), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (managementMode) {
                                stringResource(R.string.str_0116)
                            } else {
                                stringResource(R.string.str_0117)
                            },
                            color = SuesColors.SecondaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                    TextButton(
                        onClick = {
                            managementMode = !managementMode
                            if (!managementMode && orderDirty) {
                                store.replace(shortcuts)
                                orderDirty = false
                            }
                        },
                        enabled = shortcuts.isNotEmpty() || managementMode,
                    ) {
                        Text(if (managementMode) stringResource(R.string.str_0119) else stringResource(R.string.str_0120))
                    }
                }
            }
        }
        item(key = "builtin-perfect-campus") {
            QuickLaunchTile(
                name = stringResource(R.string.str_0121),
                symbol = stringResource(R.string.str_0122),
                modifier = Modifier,
                onClick = onOpenPerfectCampus,
            )
        }
        item(key = "builtin-vpn") {
            QuickLaunchTile(
                name = stringResource(R.string.str_0123),
                symbol = "V",
                modifier = Modifier,
                onClick = onOpenVpn,
            )
        }
        item(key = "builtin-ujing") {
            QuickLaunchTile(
                name = stringResource(R.string.str_0124),
                symbol = "U",
                modifier = Modifier,
                onClick = onOpenUjing,
            )
        }
        item(key = "custom-shortcuts-title", span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.str_0125),
                color = SuesColors.SecondaryText,
                fontSize = SuesDesignTokens.Type.PageSubtitle,
                fontWeight = FontWeight.SemiBold,
            )
        }
        items(
            items = shortcuts,
            key = WebShortcut::id,
        ) { shortcut ->
            ReorderableItem(reorderState, shortcut.id) { isDragging ->
                val interactionSource = remember { MutableInteractionSource() }
                ShortcutTile(
                    shortcut = shortcut,
                    modifier = Modifier
                        .longPressDraggableHandle(
                            enabled = managementMode,
                            interactionSource = interactionSource,
                            onDragStarted = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragStopped = {
                                store.replace(shortcuts)
                                orderDirty = false
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                        )
                        .zIndex(if (isDragging) 2f else 0f)
                        .graphicsLayer {
                            scaleX = if (isDragging) 1.04f else 1f
                            scaleY = if (isDragging) 1.04f else 1f
                            alpha = if (isDragging) 0.92f else 1f
                        },
                    managementMode = managementMode,
                    onClick = {
                        if (managementMode) {
                            editingShortcut = shortcut
                        } else {
                            if (shortcut.requiresVpn) {
                                if (checkingShortcutId == null) {
                                    checkingShortcutId = shortcut.id
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.str_0126),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    scope.launch {
                                        val reachable = CampusNetworkProbe.isAvailable()
                                        checkingShortcutId = null
                                        if (reachable) {
                                            pendingVpnShortcut = null
                                            openWebsite(context, shortcut.url)
                                            return@launch
                                        }
                                        // 已连 VPN 也要继续等环境就绪：transport 建立不等于
                                        // 校园网路由和门户登录完成，直接跳转只会打开失败页面。
                                        pendingVpnShortcut = shortcut
                                        if (com.sues.campusassistant.data.VpnStatus.isConnected(context)) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.str_0726),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.str_0127),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            onConnectVpn()
                                        }
                                    }
                                }
                            } else {
                                openWebsite(context, shortcut.url)
                            }
                        }
                    },
                    onDelete = {
                        pendingVpnShortcut = pendingVpnShortcut
                            ?.takeUnless { it.id == shortcut.id }
                        store.remove(shortcut.id)
                        shortcuts = store.read()
                    },
                )
            }
        }
        if (!managementMode) {
            item(key = "add-shortcut") {
                AddShortcutTile(
                    modifier = Modifier,
                    onClick = { showAddDialog = true },
                )
            }
        }
        if (shortcuts.isEmpty()) {
            item(key = "shortcut-empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.str_0128),
                    color = SuesColors.TertiaryText,
                    fontSize = SuesDesignTokens.Type.PageSubtitle,
                )
            }
        }
        item(key = "shortcut-bottom-space", span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.size(16.dp))
        }
    }

    if (showAddDialog || editingShortcut != null) {
        WebShortcutDialog(
            initial = editingShortcut,
            onDismiss = {
                showAddDialog = false
                editingShortcut = null
            },
            onSave = { name, url, requiresVpn, iconUri, removeIcon ->
                val existing = editingShortcut
                val shortcutId = existing?.id ?: WebShortcutStore.newId()
                val iconPath = iconUri?.let { uri ->
                    withContext(Dispatchers.IO) { store.saveIcon(uri, shortcutId) }
                }
                if (removeIcon && iconUri == null) {
                    store.deleteIcon(existing?.iconPath)
                }
                if (iconUri != null && iconPath == null) {
                    Toast.makeText(context, context.getString(R.string.str_0129), Toast.LENGTH_SHORT).show()
                }
                val updated = WebShortcut(
                    id = shortcutId,
                    name = name,
                    url = url,
                    requiresVpn = requiresVpn,
                    iconPath = when {
                        iconPath != null -> iconPath
                        removeIcon -> null
                        else -> existing?.iconPath
                    },
                )
                if (existing == null) {
                    store.add(updated)
                } else {
                    if (
                        iconPath != null &&
                        existing.iconPath != null &&
                        iconPath != existing.iconPath
                    ) {
                        store.deleteIcon(existing.iconPath)
                    }
                    store.update(updated)
                }
                shortcuts = store.read()
                showAddDialog = false
                editingShortcut = null
            },
        )
    }
}

@Composable
private fun ShortcutCard(content: @Composable ColumnScope.() -> Unit) {
    val spec = surfaceSpec(SurfaceKind.SECTION_CARD)
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = spec.shape,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = spec.elevation,
                shape = spec.shape,
                ambientColor = spec.ambientColor,
                spotColor = spec.spotColor,
            )
            .background(spec.brush, spec.shape)
            .border(
                1.dp,
                spec.outlineColor.copy(alpha = spec.outlineAlpha),
                spec.shape,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

private val ShortcutIconSize = 56.dp

@Composable
private fun entryTileHeight(width: Dp): Dp =
    calculatedEntryTileHeight(width, LocalDensity.current.fontScale)

@Composable
private fun entryIconSize(width: Dp): Dp =
    calculatedEntryIconSize(width, LocalDensity.current.fontScale)

internal fun calculatedEntryTileHeight(width: Dp, fontScale: Float): Dp {
    val fontExtra = ((fontScale - 1f).coerceAtLeast(0f) * 56f).dp
    return maxOf(width / 0.82f, 136.dp) + fontExtra
}

internal fun calculatedEntryIconSize(width: Dp, fontScale: Float): Dp =
    if (width < 120.dp || fontScale > 1.3f) 40.dp else ShortcutIconSize

@Composable
private fun ShortcutTile(
    shortcut: WebShortcut,
    modifier: Modifier,
    managementMode: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth(),
    ) {
        val compact = maxWidth < 96.dp
        val iconSize = entryIconSize(maxWidth)
        val cardHeight = entryTileHeight(maxWidth)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.EntryTile))
                .background(
                    SuesColors.EntryBrush,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .border(
                    1.dp,
                    SuesColors.EntryOutline,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .clickable(onClick = onClick)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. 图标区：固定尺寸（大字体时按比例缩小）
            ShortcutIcon(shortcut, Modifier.requiredSize(iconSize))
            Spacer(Modifier.size(if (compact) 5.dp else 7.dp))
            // 2. 名称区：吃掉剩余空间，最多两行，超出省略；不参与状态行布局
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    shortcut.name,
                    modifier = Modifier.fillMaxWidth(),
                    color = SuesColors.PrimaryText,
                    fontSize = SuesDesignTokens.Type.EntryName,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            // 3. VPN 独立、不可压缩的底部状态行。heightIn(min=20dp) 在
            //    大字体下自动撑高，weight 名称区相应收缩，标签永不被挤掉。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SuesDesignTokens.Type.TitleRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                if (shortcut.requiresVpn) {
                    Text(
                        stringResource(R.string.str_0130),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SuesColors.CardAlt)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        // v1.3：浅色下 accentSecondary 近白不可读，改用 accent
                        color = SuesColors.Primary,
                        fontSize = SuesDesignTokens.Type.EntryStatus,
                    )
                }
            }
        }
        if (managementMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(SuesDesignTokens.Touch.MinTarget)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SuesColors.Error.copy(alpha = 0.2f))
                        .border(1.dp, SuesColors.Error.copy(alpha = 0.7f), RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", color = SuesColors.Error, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun AddShortcutTile(modifier: Modifier, onClick: () -> Unit) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val cardHeight = entryTileHeight(maxWidth)
        val iconSize = entryIconSize(maxWidth)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.EntryTile))
                .background(
                    SuesColors.EntryBrush,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .border(
                    1.dp,
                    SuesColors.EntryOutline,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .clickable(onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(iconSize)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuesColors.PrimaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "＋",
                    color = SuesColors.Primary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.size(7.dp))
            Text(stringResource(R.string.str_0131), color = SuesColors.Primary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun QuickLaunchTile(
    name: String,
    symbol: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth(),
    ) {
        val compact = maxWidth < 96.dp
        val cardHeight = entryTileHeight(maxWidth)
        val iconSize = entryIconSize(maxWidth)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.EntryTile))
                .background(
                    SuesColors.EntryBrush,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .border(
                    1.dp,
                    SuesColors.EntryOutline,
                    RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
                )
                .clickable(onClick = onClick)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .requiredSize(iconSize)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SuesColors.PrimaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    symbol,
                    color = SuesColors.Primary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.size(if (compact) 5.dp else 7.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ShortcutIcon(shortcut: WebShortcut, modifier: Modifier) {
    val bitmap = rememberShortcutIconBitmap(uri = null, existingPath = shortcut.iconPath)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = shortcut.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SuesColors.PrimaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                shortcut.name.trim().firstOrNull()?.toString()?.uppercase() ?: "?",
                color = SuesColors.Primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun WebShortcutDialog(
    initial: WebShortcut?,
    onDismiss: () -> Unit,
    onSave: suspend (String, String, Boolean, Uri?, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var url by remember(initial?.id) { mutableStateOf(initial?.url.orEmpty()) }
    var requiresVpn by remember(initial?.id) { mutableStateOf(initial?.requiresVpn == true) }
    var iconUri by remember { mutableStateOf<Uri?>(null) }
    var removeIcon by remember(initial?.id) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var preparingIcon by remember { mutableStateOf(false) }
    val themeId = LocalAppearanceSettings.current.themePreset
    val iconCropper = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            iconUri = uri
            removeIcon = false
        }
    }
    val iconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            preparingIcon = true
            scope.launch {
                val copyResult = try {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            copyPickedImage(context, uri, prefix = "selected-shortcut-icon")
                        }
                    }
                } finally {
                    preparingIcon = false
                }
                val localUri = copyResult.getOrNull()
                if (localUri == null) {
                    val message = copyResult.exceptionOrNull()?.message
                        ?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.str_0132)
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                } else {
                    iconCropper.launch(
                        CropBackgroundActivity.intent(
                            context = context,
                            inputUri = localUri,
                            themeId = themeId,
                            title = context.getString(R.string.str_0133),
                            instruction = context.getString(R.string.str_0134),
                            aspectRatioX = 1,
                            aspectRatioY = 1,
                            outputName = "cropped-shortcut-icon.png",
                            maxOutputEdge = SHORTCUT_ICON_MAX_EDGE,
                        )
                    )
                }
            }
        }
    }
    val normalizedUrl = normalizeWebsiteUrl(url)

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial == null) "添加网站快捷" else "编辑网站快捷") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectedIconPreview(
                        name = name,
                        uri = iconUri,
                        existingPath = initial?.iconPath.takeUnless { removeIcon },
                        modifier = Modifier.size(58.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { iconPicker.launch("image/*") },
                            enabled = !saving && !preparingIcon,
                        ) {
                            Text(
                                if (preparingIcon) stringResource(R.string.str_0135) else stringResource(R.string.str_0136),
                            )
                        }
                        if (iconUri != null || (initial?.iconPath != null && !removeIcon)) {
                            OutlinedButton(
                                onClick = {
                                    iconUri = null
                                    removeIcon = true
                                },
                                enabled = !saving && !preparingIcon,
                            ) { Text(stringResource(R.string.str_0137)) }
                        }
                        Text(
                            stringResource(R.string.str_0138),
                            color = SuesColors.TertiaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text(stringResource(R.string.str_0139)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(500) },
                    label = { Text(stringResource(R.string.str_0140)) },
                    placeholder = { Text("https://example.com") },
                    isError = url.isNotBlank() && normalizedUrl == null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.str_0141), fontSize = 13.sp)
                        Text(
                            stringResource(R.string.str_0142),
                            color = SuesColors.SecondaryText,
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                        )
                    }
                    Switch(
                        checked = requiresVpn,
                        onCheckedChange = { requiresVpn = it },
                        enabled = !saving,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val validUrl = normalizedUrl ?: return@Button
                    saving = true
                    scope.launch {
                        try {
                            onSave(name.trim(), validUrl, requiresVpn, iconUri, removeIcon)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.str_0455),
                                Toast.LENGTH_SHORT,
                            ).show()
                        } finally {
                            saving = false
                        }
                    }
                },
                enabled = !saving &&
                    !preparingIcon &&
                    name.isNotBlank() &&
                    normalizedUrl != null,
            ) { Text(if (saving) stringResource(R.string.str_0143) else stringResource(R.string.str_0020)) }
        },
        dismissButton = {
            DialogDismissButton(
                text = stringResource(R.string.str_0011),
                enabled = !saving,
                onClick = {
                    if (!saving) {
                        iconUri = null
                        onDismiss()
                    }
                },
            )
        },
    )
}

@Composable
private fun rememberShortcutIconBitmap(uri: Uri?, existingPath: String?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri, existingPath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri, existingPath) {
        if (uri == null && existingPath == null) return@LaunchedEffect
        var pending: Bitmap? = null
        try {
            withContext(Dispatchers.IO) {
                pending = if (uri != null) {
                    runCatching {
                        decodeBoundedBitmap(context, uri, SHORTCUT_ICON_MAX_EDGE)
                    }.getOrNull() ?: existingPath?.let { path ->
                        runCatching {
                            decodeBoundedBitmap(File(path), SHORTCUT_ICON_MAX_EDGE)
                        }.getOrNull()
                    }
                } else {
                    existingPath?.let { path ->
                        runCatching {
                            decodeBoundedBitmap(File(path), SHORTCUT_ICON_MAX_EDGE)
                        }.getOrNull()
                    }
                }
            }
            bitmap = pending
            pending = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            val previous = bitmap
            bitmap = null
            if (previous != null && !previous.isRecycled) previous.recycle()
        } finally {
            val leftover = pending
            if (leftover != null && !leftover.isRecycled) leftover.recycle()
        }
    }
    DisposableEffect(uri, existingPath) {
        onDispose {
            val current = bitmap
            bitmap = null
            if (current != null && !current.isRecycled) current.recycle()
        }
    }
    return bitmap
}

@Composable
private fun SelectedIconPreview(
    name: String,
    uri: Uri?,
    existingPath: String?,
    modifier: Modifier,
) {
    val bitmap = rememberShortcutIconBitmap(uri = uri, existingPath = existingPath)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(SuesColors.PrimaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.trim().firstOrNull()?.toString()?.uppercase() ?: "?",
                color = SuesColors.Primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun normalizeWebsiteUrl(value: String): String? {
    val trimmed = value.trim()
    if (trimmed.isBlank()) return null
    val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
    val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return null
    return withScheme.takeIf {
        uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()
    }
}

/**
 * 轮询校内入口，直到 VPN 隧道真正可用或超时。
 *
 * 自定义网站通过外部浏览器打开，一旦放出去就无法在应用内重试，因此必须先确认
 * 校园网已经可达，不能只看 [com.sues.campusassistant.data.VpnStatus.isConnected]。
 */
private suspend fun awaitCampusReachable(timeoutMs: Long = 20_000L): Boolean {
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    while (SystemClock.elapsedRealtime() < deadline) {
        if (CampusNetworkProbe.isAvailable()) return true
        delay(700)
    }
    return CampusNetworkProbe.isAvailable()
}

private fun openWebsite(context: android.content.Context, url: String) {
    val normalized = normalizeWebsiteUrl(url)
    if (normalized == null) {
        Toast.makeText(context, context.getString(R.string.str_0144), Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.str_0145), Toast.LENGTH_SHORT).show()
    }
}
