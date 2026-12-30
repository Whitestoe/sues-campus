package com.sues.campusassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.data.ElectricityScreenParser
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.AcademicSyncPhase
import com.sues.campusassistant.data.VpnStatus
import kotlin.math.abs

enum class ElectricityAutomationAction {
    QUERY,
    RECHARGE,
}

class ElectricityAutomationService : AccessibilityService() {
    private enum class VpnStage {
        IDLE,
        CONNECTING,
        DISCONNECTING,
    }

    private enum class Stage {
        IDLE,
        WAIT_HOME,
        WAIT_ALL_APPS,
        WAIT_PAYMENT,
        SELECTING_ROOM,
        WAIT_RESULT,
        RETURN_TO_APP,
    }

    private data class UiNode(
        val label: String,
        val viewId: String?,
        val bounds: Rect,
        val node: AccessibilityNodeInfo,
        val scrollable: Boolean,
    )

    private val handler = Handler(Looper.getMainLooper())
    private var stage = Stage.IDLE
    private var deadline = 0L
    private var lastTapAt = 0L
    private var lastScrollAt = 0L
    private var selectingReadyAt = 0L
    private var awaitingPicker = false
    private var pendingOptionKey: String? = null
    private var pendingOptionSince = 0L
    private var pendingOptionBounds: Rect? = null
    private var activePickerIndex = -1
    private var pickerScrollAttempts = 0
    private var homeReadyAt = 0L
    private var nextReturnAt = 0L
    private var returnDeadline = 0L
    private var lastForegroundPackage = ""
    private var lastForegroundPackageAt = 0L
    private var action = ElectricityAutomationAction.QUERY
    private var vpnStage = VpnStage.IDLE
    private var vpnDeadline = 0L
    private var vpnAgreementClickedAt = 0L
    private var vpnConnectClickedAt = 0L
    private var vpnDisconnectStopClickedAt = 0L
    private var vpnDisconnectConfirmClickedAt = 0L
    private var pendingAcademicMode: AcademicSyncMode? = null

    override fun onServiceConnected() {
        instance = this
        val savedMode = ElectricityAutomationStore.readPendingVpnMode(this)
            .let { runCatching { AcademicSyncMode.valueOf(it) }.getOrNull() }
        if (savedMode != null) {
            pendingAcademicMode = savedMode
            vpnStage = VpnStage.CONNECTING
            vpnDeadline = System.currentTimeMillis() + VPN_TIMEOUT_MS
            AcademicSyncStatus.start(
                this,
                L10n.str(R.string.str_0467),
                AcademicSyncPhase.CONNECT_VPN,
            )
            scheduleVpn()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.takeIf(String::isNotBlank)?.let {
                lastForegroundPackage = it
                lastForegroundPackageAt = System.currentTimeMillis()
            }
        }
        if (stage != Stage.IDLE) evaluate()
        if (vpnStage != VpnStage.IDLE) evaluateVpn()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        cancelAll()
        AcademicSyncStatus.stop(this)
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun evaluate() {
        if (stage == Stage.IDLE) return
        if (stage == Stage.RETURN_TO_APP) {
            handleReturnToApp()
            return
        }
        if (System.currentTimeMillis() > deadline) {
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0468))
            finishFlow(returnToApp = true)
            return
        }
        val root = rootInActiveWindow
        if (root?.packageName?.toString() != PERFECT_CAMPUS_PACKAGE) {
            schedule()
            return
        }
        val nodes = snapshot(root)
        if (stage == Stage.WAIT_RESULT) {
            if (
                action == ElectricityAutomationAction.QUERY &&
                captureResult(nodes)
            ) return
            if (
                action == ElectricityAutomationAction.RECHARGE &&
                nodes.any { it.label == "剩余电量" || it.label == "电费查询结果" }
            ) {
                stage = Stage.IDLE
                cancelFlow()
                ElectricityAutomationStore.writeStatus(
                    this,
                    L10n.str(R.string.str_0469),
                )
                return
            }
        }
        when (stage) {
            Stage.WAIT_HOME -> {
                val homeReady = nodes.any { it.label == "全部应用" } &&
                    nodes.any { it.label == "缴费" }
                if (!homeReady) return schedule()
                if (homeReadyAt == 0L) {
                    homeReadyAt = System.currentTimeMillis() + 800
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0470))
                    return schedule()
                }
                if (System.currentTimeMillis() < homeReadyAt) return schedule()
                val directPay = nodes.firstOrNull {
                    it.label == "缴费" && it.viewId?.endsWith(":id/menuTitle") == true
                }
                if (directPay != null) {
                    activate(directPay)
                    lastTapAt = System.currentTimeMillis()
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0471))
                    stage = Stage.WAIT_PAYMENT
                } else if (tapFirst(nodes, ALL_APPS_LABEL)) {
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0473))
                    stage = Stage.WAIT_ALL_APPS
                }
            }
            Stage.WAIT_ALL_APPS -> {
                val allAppsPage = nodes.any { it.label == "首页应用" || it.label == "最近使用" || it.label == "编辑" }
                val pay = nodes.firstOrNull {
                    it.label == "缴费" && it.viewId?.endsWith(":id/menuTitle") == true
                }
                if (allAppsPage && pay != null) {
                    activate(pay)
                    lastTapAt = System.currentTimeMillis()
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0474))
                    stage = Stage.WAIT_PAYMENT
                }
            }
            Stage.WAIT_PAYMENT -> {
                if (nodes.any { it.label.contains("数据未加载") }) {
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0475))
                    finishFlow(returnToApp = true)
                    return
                }
                if (
                    nodes.any { it.label == "电费" } &&
                    nodes.any { it.label.startsWith("缴费房间") } &&
                    nodes.any { it.label.startsWith("电控校区") }
                ) {
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0476))
                    selectingReadyAt = System.currentTimeMillis() + 500
                    awaitingPicker = false
                    stage = Stage.SELECTING_ROOM
                } else if (
                    nodes.any { it.label == "全部应用" } &&
                    nodes.any { it.label == "缴费" } &&
                    System.currentTimeMillis() - lastTapAt > 1800
                ) {
                    tapAt(
                        resources.displayMetrics.widthPixels * 0.11f,
                        resources.displayMetrics.heightPixels * 0.375f,
                    )
                    ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0477))
                    lastTapAt = System.currentTimeMillis()
                }
            }
            Stage.SELECTING_ROOM -> selectRoom(nodes)
            Stage.WAIT_RESULT -> Unit
            Stage.RETURN_TO_APP -> Unit
            Stage.IDLE -> Unit
        }
        schedule()
    }

    private fun selectRoom(nodes: List<UiNode>) {
        if (System.currentTimeMillis() < selectingReadyAt) return
        val labels = ROOM_LABELS
        val path = ElectricityAutomationStore.readRoomPath(this)
        if (path.size != labels.size || path.any(String::isBlank)) {
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0484))
            finishFlow(returnToApp = true)
            return
        }
        val fields = labels.map { label ->
            nodes.firstOrNull { it.label.startsWith(label + " ") }
        }
        if (fields.any { it == null }) return
        val firstMismatch = labels.indices.firstOrNull { index ->
            fields[index]?.label?.endsWith(path[index]) != true
        }
        val popupIndex = labels.indices.firstOrNull { index ->
            nodes.any {
                it.label == "选择${labels[index]}" &&
                    it.bounds.top >= resources.displayMetrics.heightPixels * 0.35f
            }
        }
        val popupOpen = popupIndex != null || nodes.any { it.label == "取消" }
        if (popupOpen) {
            val currentIndex = popupIndex ?: return
            selectPickerOption(nodes, currentIndex, labels[currentIndex], path[currentIndex])
            return
        }
        if (firstMismatch != null) {
            val field = fields[firstMismatch] ?: return
            val wait = if (awaitingPicker) 1200 else 500
            if (System.currentTimeMillis() - lastTapAt > wait) {
                tap(field)
                awaitingPicker = true
                lastTapAt = System.currentTimeMillis()
            }
            return
        }
        val next = nodes.firstOrNull { it.label == "下一步" } ?: return
        ElectricityAutomationStore.writeStatus(
            this,
            if (action == ElectricityAutomationAction.RECHARGE) getString(R.string.str_0641)
            else L10n.str(R.string.str_0485),
        )
        tap(next)
        stage = Stage.WAIT_RESULT
        lastTapAt = System.currentTimeMillis()
    }

    private fun selectPickerOption(
        nodes: List<UiNode>,
        index: Int,
        label: String,
        expected: String,
    ) {
        awaitingPicker = false
        if (activePickerIndex != index) {
            activePickerIndex = index
            pickerScrollAttempts = 0
        }
        val title = nodes.firstOrNull {
            it.label == "选择$label" &&
                it.bounds.top >= resources.displayMetrics.heightPixels * 0.35f
        }
        val option = nodes.filter {
            it.label == expected &&
                (title == null || it.bounds.top >= title.bounds.bottom)
        }.minByOrNull { it.bounds.top }
        val optionInPicker = option != null &&
            (title != null || option.bounds.top >= resources.displayMetrics.heightPixels * 0.45f)
        if (optionInPicker && option.bounds.height() >= 40) {
            val key = "$index|${option.label}"
            val bounds = Rect(option.bounds)
            if (key != pendingOptionKey || bounds != pendingOptionBounds) {
                pendingOptionKey = key
                pendingOptionBounds = bounds
                pendingOptionSince = System.currentTimeMillis()
            } else if (
                System.currentTimeMillis() - pendingOptionSince >= 520 &&
                System.currentTimeMillis() - lastTapAt >= 450 &&
                System.currentTimeMillis() - lastScrollAt >= 650
            ) {
                tap(option, preferGesture = true)
                pendingOptionKey = null
                pendingOptionBounds = null
                pickerScrollAttempts = 0
                lastTapAt = System.currentTimeMillis()
                ElectricityAutomationStore.writeStatus(
                    this,
                    getString(R.string.str_0642, index + 1),
                )
            }
            return
        }
        if (System.currentTimeMillis() - lastScrollAt <= 350) return
        pendingOptionKey = null
        pendingOptionBounds = null
        pickerScrollAttempts++
        if (pickerScrollAttempts > MAX_PICKER_SCROLLS) {
            ElectricityAutomationStore.writeStatus(this, getString(R.string.str_0643, label))
            finishFlow(returnToApp = true)
            return
        }
        val scroller = nodes.filter {
            it.scrollable &&
                it.bounds.height() > 80 &&
                (title == null || it.bounds.bottom > title.bounds.bottom)
        }.maxByOrNull { it.bounds.width() * it.bounds.height() }
        val bounds = scroller?.bounds ?: title?.let {
            Rect(
                0,
                it.bounds.bottom,
                resources.displayMetrics.widthPixels,
                resources.displayMetrics.heightPixels - 64,
            )
        }
        if (bounds != null) {
            if (scroller != null && scrollForward(scroller.node)) {
                ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0486))
                lastScrollAt = System.currentTimeMillis()
            } else {
                swipeUpInside(bounds, scroller?.node)
            }
        }
    }

    private fun captureResult(nodes: List<UiNode>): Boolean {
        if (nodes.none { it.label == "剩余电量" || it.label == "电费查询结果" }) return false
        val result = ElectricityScreenParser.parse(
            nodes.map(UiNode::label),
            System.currentTimeMillis(),
        ) ?: return false
        ElectricityAutomationStore.writeResult(this, result)
        ElectricityAutomationStore.writeStatus(this, getString(R.string.str_0644, result.remaining))
        finishFlow(returnToApp = true)
        return true
    }

    private fun snapshot(root: AccessibilityNodeInfo): List<UiNode> {
        val result = mutableListOf<UiNode>()
        val screen = Rect(
            0,
            0,
            resources.displayMetrics.widthPixels,
            resources.displayMetrics.heightPixels,
        )
        collect(root, result, 0, screen)
        return result.distinctBy { it.label to it.bounds }
    }

    private fun collect(
        node: AccessibilityNodeInfo,
        output: MutableList<UiNode>,
        depth: Int,
        screen: Rect,
    ) {
        if (depth > 45 || output.size >= 500) return
        val label = node.contentDescription?.toString()?.trim()?.takeIf(String::isNotBlank)
            ?: node.text?.toString()?.trim()?.takeIf(String::isNotBlank)
        if (label != null) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            if (!bounds.isEmpty && Rect.intersects(screen, bounds)) {
                output += UiNode(
                    label = label,
                    viewId = node.viewIdResourceName,
                    bounds = bounds,
                    node = node,
                    scrollable = node.isScrollable,
                )
            }
        }
        for (index in 0 until node.childCount) {
            node.getChild(index)?.let { collect(it, output, depth + 1, screen) }
        }
    }

    private fun tapFirst(nodes: List<UiNode>, label: String): Boolean {
        val node = nodes.firstOrNull { it.label == label } ?: return false
        activate(node)
        lastTapAt = System.currentTimeMillis()
        return true
    }

    private fun activate(node: UiNode): Boolean {
        var current: AccessibilityNodeInfo? = node.node
        repeat(5) {
            val target = current ?: return false
            if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            current = target.parent
        }
        return false
    }

    private fun tap(node: UiNode, preferGesture: Boolean = true) {
        if (!preferGesture && activate(node)) return
        val current = rootInActiveWindow ?: node.node
        val fresh = if (current === node.node) {
            node
        } else {
            snapshot(current)
                .filter { it.label == node.label && it.viewId == node.viewId }
                .minByOrNull { abs(it.bounds.top - node.bounds.top) + abs(it.bounds.left - node.bounds.left) }
                ?: node
        }
        val target = touchTarget(fresh.node) ?: fresh.node
        val currentBounds = Rect()
        target.getBoundsInScreen(currentBounds)
        val bounds = currentBounds.takeIf { !it.isEmpty } ?: fresh.bounds
        if (bounds.height() < 1 || !tapAt(bounds.exactCenterX(), bounds.exactCenterY())) {
            activate(fresh)
        }
    }

    private fun touchTarget(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        repeat(5) {
            val target = current ?: return null
            if (target.isClickable || target.isEditable) return target
            current = target.parent
        }
        return null
    }

    private fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        return dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
                .build(),
            null,
            null,
        )
    }

    private fun swipeUpInside(bounds: Rect, scroller: AccessibilityNodeInfo?) {
        val travel = bounds.height() * 0.52f
        val path = Path().apply {
            moveTo(bounds.exactCenterX(), bounds.bottom - 80f)
            lineTo(bounds.exactCenterX(), bounds.bottom - 80f - travel)
        }
        val dispatched = dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 680))
                .build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    lastScrollAt = System.currentTimeMillis()
                    ElectricityAutomationStore.writeStatus(this@ElectricityAutomationService, L10n.str(R.string.str_0487))
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    lastScrollAt = System.currentTimeMillis()
                    if (scroller != null && scrollForward(scroller)) {
                        ElectricityAutomationStore.writeStatus(this@ElectricityAutomationService, L10n.str(R.string.str_0488))
                    } else {
                        ElectricityAutomationStore.writeStatus(this@ElectricityAutomationService, L10n.str(R.string.str_0489))
                    }
                }
            },
            null,
        )
        if (!dispatched) {
            if (scroller != null && scrollForward(scroller)) {
                ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0490))
            } else {
                ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0491))
            }
        } else {
            lastScrollAt = System.currentTimeMillis() + 680
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0492))
        }
    }

    private fun scrollForward(scroller: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = scroller
        repeat(5) {
            val target = current ?: return false
            if (target.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true
            current = target.parent
        }
        return false
    }

    private fun schedule() {
        if (stage == Stage.IDLE) return
        handler.removeCallbacks(evaluateRunnable)
        handler.postDelayed(evaluateRunnable, 220)
    }

    private val evaluateRunnable = Runnable { evaluate() }

    private fun startVpnConnection(mode: AcademicSyncMode?): Boolean {
        if (stage != Stage.IDLE || vpnStage != VpnStage.IDLE) return false
        val launch = packageManager.getLaunchIntentForPackage(VPN_PACKAGE) ?: return false
        pendingAcademicMode = mode
        ElectricityAutomationStore.writePendingVpnMode(this, mode?.name.orEmpty())
        ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0493))
        vpnStage = VpnStage.CONNECTING
        vpnDeadline = System.currentTimeMillis() + VPN_TIMEOUT_MS
        vpnAgreementClickedAt = 0L
        vpnConnectClickedAt = 0L
        AcademicSyncStatus.start(
            this,
            L10n.str(R.string.str_0494),
            AcademicSyncPhase.CONNECT_VPN,
        )
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(launch)
        scheduleVpn()
        return true
    }

    @Suppress("DEPRECATION")
    private fun evaluateVpn() {
        when (vpnStage) {
            VpnStage.CONNECTING -> evaluateVpnConnection()
            VpnStage.DISCONNECTING -> evaluateVpnDisconnection()
            VpnStage.IDLE -> Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun evaluateVpnConnection() {
        if (VpnStatus.isConnected(this)) {
            completeVpnConnection()
            return
        }
        if (System.currentTimeMillis() > vpnDeadline) {
            failVpnOperation(L10n.str(R.string.str_0495))
            return
        }
        val root = rootInActiveWindow
        if (root?.packageName?.toString() != VPN_PACKAGE) {
            scheduleVpn()
            return
        }
        val agreement = root.findAccessibilityNodeInfosByViewId(
            "$VPN_PACKAGE:id/checkBox_chose_secrecy"
        ).firstOrNull()
        if (
            agreement != null &&
            !agreement.isChecked &&
            System.currentTimeMillis() - vpnAgreementClickedAt >= 800
        ) {
            if (!activateNode(agreement)) tapNode(agreement)
            vpnAgreementClickedAt = System.currentTimeMillis()
            scheduleVpn()
            return
        }
        val connect = root.findAccessibilityNodeInfosByViewId(
            "$VPN_PACKAGE:id/portal_connect_button"
        ).firstOrNull()
        if (
            connect != null &&
            System.currentTimeMillis() - vpnConnectClickedAt >= 1_500
        ) {
            if (activateNode(connect)) {
                vpnConnectClickedAt = System.currentTimeMillis()
            } else {
                tapNode(connect)
                vpnConnectClickedAt = System.currentTimeMillis()
            }
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0496))
        }
        scheduleVpn()
    }

    private fun evaluateVpnDisconnection() {
        if (!VpnStatus.isConnected(this)) {
            completeVpnDisconnection()
            return
        }
        if (System.currentTimeMillis() > vpnDeadline) {
            failVpnOperation(L10n.str(R.string.str_0497))
            return
        }
        val root = rootInActiveWindow
        if (root?.packageName?.toString() != SETTINGS_PACKAGE) {
            scheduleVpn()
            return
        }
        val nodes = snapshot(root)
        if (nodes.any { it.label == "要强行停止吗？" }) {
            if (System.currentTimeMillis() - vpnDisconnectConfirmClickedAt >= 800) {
                nodes.firstOrNull { it.label == "确定" }?.let { tap(it) }
                vpnDisconnectConfirmClickedAt = System.currentTimeMillis()
            }
            scheduleVpn()
            return
        }
        if (System.currentTimeMillis() - vpnDisconnectStopClickedAt >= 800) {
            nodes.firstOrNull {
                it.label == "强行停止" || it.label == "结束运行" || it.label == "停止"
            }?.let { tap(it) }
            vpnDisconnectStopClickedAt = System.currentTimeMillis()
        }
        scheduleVpn()
    }

    private fun startVpnDisconnection(): Boolean {
        if (stage != Stage.IDLE || vpnStage != VpnStage.IDLE || !VpnStatus.isConnected(this)) {
            return false
        }
        vpnStage = VpnStage.DISCONNECTING
        vpnDeadline = System.currentTimeMillis() + VPN_TIMEOUT_MS
        vpnDisconnectStopClickedAt = 0L
        vpnDisconnectConfirmClickedAt = 0L
        AcademicSyncStatus.start(
            this,
            L10n.str(R.string.str_0498),
            AcademicSyncPhase.DISCONNECT_VPN,
        )
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$VPN_PACKAGE"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        scheduleVpn()
        return true
    }

    private fun completeVpnConnection() {
        val mode = pendingAcademicMode
        vpnStage = VpnStage.IDLE
        pendingAcademicMode = null
        ElectricityAutomationStore.writeStatus(
            this,
            if (mode == null) "VPN 已连接" else "VPN 已连接，正在继续刷新教务",
        )
        // 连接完成后本次 VPN 流程对同步状态条的持有已经结束；只在 mode==null 时 stop
        // 会漏掉“连接 VPN 后刷新成绩”，让成绩页一直停在“更新中”。
        AcademicSyncStatus.stop(this)
        if (mode == null) {
            ElectricityAutomationStore.writePendingVpnMode(this, "")
        }
        handler.removeCallbacks(vpnRunnable)
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun completeVpnDisconnection() {
        vpnStage = VpnStage.IDLE
        handler.removeCallbacks(vpnRunnable)
        AcademicSyncStatus.stop(this)
        ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0499))
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun failVpnOperation(message: String) {
        vpnStage = VpnStage.IDLE
        pendingAcademicMode = null
        ElectricityAutomationStore.writePendingVpnMode(this, "")
        ElectricityAutomationStore.writeStatus(this, message)
        handler.removeCallbacks(vpnRunnable)
        AcademicSyncStatus.stop(this)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun activateNode(node: AccessibilityNodeInfo): Boolean =
        node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

    private fun tapNode(node: AccessibilityNodeInfo) {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (!bounds.isEmpty) tapAt(bounds.exactCenterX(), bounds.exactCenterY())
    }

    private fun scheduleVpn() {
        if (vpnStage == VpnStage.IDLE) return
        handler.removeCallbacks(vpnRunnable)
        handler.postDelayed(vpnRunnable, 300)
    }

    private val vpnRunnable = Runnable { evaluateVpn() }

    private fun finishFlow(returnToApp: Boolean) {
        if (returnToApp) {
            stage = Stage.RETURN_TO_APP
            nextReturnAt = 0L
            returnDeadline = System.currentTimeMillis() + RETURN_TIMEOUT_MS
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0500))
            schedule()
        } else {
            stage = Stage.IDLE
            cancelFlow()
        }
    }

    private fun handleReturnToApp() {
        val now = System.currentTimeMillis()
        val activePackage = activePackageName()
        if (activePackage == packageName) {
            stage = Stage.IDLE
            cancelFlow()
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0501))
            return
        }
        if (now < nextReturnAt) {
            schedule()
            return
        }
        if (now >= returnDeadline) {
            stage = Stage.IDLE
            cancelFlow()
            ElectricityAutomationStore.writeStatus(
                this,
                L10n.str(R.string.str_0502),
            )
            return
        }
        runCatching { startActivity(returnIntent()) }
        nextReturnAt = now + 650
        schedule()
    }

    private fun activePackageName(): String? {
        val windowPackage = runCatching {
            windows.firstOrNull { it.isActive }?.root?.packageName?.toString()
                ?: rootInActiveWindow?.packageName?.toString()
        }.getOrNull()
        return windowPackage?.takeIf(String::isNotBlank)
            ?: lastForegroundPackage.takeIf {
                System.currentTimeMillis() - lastForegroundPackageAt <= 2_000
            }
    }

    private fun returnIntent(): Intent =
        Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            )

    private fun cancelFlow() {
        handler.removeCallbacks(evaluateRunnable)
    }

    // 只取消两个任务，绝不能用 removeCallbacksAndMessages(null)：它会把并行中的 VPN 自唤醒任务一起清掉，
    // 导致 vpnStage 永远停在 CONNECTING 且无法自恢复。
    private fun cancelAll() {
        handler.removeCallbacks(evaluateRunnable)
        handler.removeCallbacks(vpnRunnable)
    }

    private fun startFlow(requestedAction: ElectricityAutomationAction): Boolean {
        // 只有电费流程与 VPN 自动化都完全空闲时才允许启动；不能抢占正在连接/断开的 VPN，
        // 也不能打断另一条已在进行的电费流程。所有判断与状态修改都在主线程同一段代码内完成。
        if (stage != Stage.IDLE || vpnStage != VpnStage.IDLE || AcademicSyncStatus.running) {
            return false
        }
        action = requestedAction
        stage = Stage.WAIT_HOME
        deadline = System.currentTimeMillis() + FLOW_TIMEOUT_MS
        lastTapAt = 0L
        lastScrollAt = 0L
        selectingReadyAt = 0L
        awaitingPicker = false
        pendingOptionKey = null
        pendingOptionSince = 0L
        pendingOptionBounds = null
        activePickerIndex = -1
        pickerScrollAttempts = 0
        homeReadyAt = 0L
        ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0503))
        val launchIntent = packageManager.getLaunchIntentForPackage(PERFECT_CAMPUS_PACKAGE)
        if (launchIntent == null) {
            // 未安装时不能继续轮询 5 分钟，直接结束并给出明确提示。
            ElectricityAutomationStore.writeStatus(this, L10n.str(R.string.str_0395))
            finishFlow(returnToApp = false)
            return true
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(launchIntent)
        schedule()
        return true
    }

    companion object {
        private const val PERFECT_CAMPUS_PACKAGE = "com.newcapec.mobile.ncp"
        private const val VPN_PACKAGE = "com.legendsec.sslvpn"
        private const val SETTINGS_PACKAGE = "com.android.settings"
        private const val FLOW_TIMEOUT_MS = 5 * 60 * 1000L
        private const val RETURN_TIMEOUT_MS = 8_000L
        private const val VPN_TIMEOUT_MS = 30_000L
        private const val MAX_PICKER_SCROLLS = 15
        private var instance: ElectricityAutomationService? = null

        /** 完美校园的控件文案固定为中文，不随应用语言变化，不能走 L10n。 */
        private const val ALL_APPS_LABEL = "全部应用"
        private val ROOM_LABELS = listOf("电控校区", "缴费校区", "缴费区域", "缴费楼栋", "缴费楼层", "缴费房间")

        fun requestElectricityFlow(
            action: ElectricityAutomationAction = ElectricityAutomationAction.QUERY,
        ): Boolean {
            val service = instance ?: return false
            // 在真正启动前再检查一次：教务 WebView 同步、VPN 自动化或另一条电费流程进行中时拒绝。
            return service.startFlow(action)
        }

        /** VPN 自动连接/断开是否进行中（供 ViewModel 在启动电费自动化前做互斥提示）。 */
        fun isVpnBusy(): Boolean = instance?.let { it.vpnStage != VpnStage.IDLE } ?: false

        fun requestVpnConnection(mode: AcademicSyncMode? = null): Boolean {
            val service = instance ?: return false
            return service.startVpnConnection(mode)
        }

        fun requestVpnDisconnection(): Boolean {
            val service = instance ?: return false
            return service.startVpnDisconnection()
        }
    }
}
