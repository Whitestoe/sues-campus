package com.sues.campusassistant

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sues.campusassistant.data.AcademicSchedule
import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.AcademicMetrics
import com.sues.campusassistant.data.AccessibilityStatus
import com.sues.campusassistant.data.ClassTimeTable
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.data.expressParcelSections
import com.sues.campusassistant.data.HomeModule
import com.sues.campusassistant.data.HomeModuleConfig
import com.sues.campusassistant.data.HomeModuleSize
import com.sues.campusassistant.data.HomeLayoutStore
import com.sues.campusassistant.data.VpnStatus
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CourseCatalogEntry
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.UjingUsageKind
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.model.ScoreRecord
import com.sues.campusassistant.model.TransactionCategory
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private enum class Page(val label: String) {
    HOME("首页"),
    CAMPUS_CARD("校园卡"),
    ACADEMIC("课表"),
    GRADES("成绩"),
    EXAMS("考试"),
    DELIVERY("快递"),
    LEARNING("学习通"),
    LAUNDRY("U净"),
    TOOLBOX("工具箱"),
    ACCOUNT("账户"),
}

private val HOME_MODULE_HEIGHT = 182.dp
private const val HOME_DROP_PLACEHOLDER_KEY = "__home_drop_placeholder__"

private data class HomeGridEntry(
    val key: String,
    val config: HomeModuleConfig?,
    val size: HomeModuleSize,
)

class MainActivity : ComponentActivity() {
    private val viewModel: CampusViewModel by viewModels()
    private val vpnResumeHandler = Handler(Looper.getMainLooper())
    private var vpnResumeAttempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuesTheme {
                CampusApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
        resumePendingVpnIfReady()
        val pendingMode = ElectricityAutomationStore.readPendingVpnMode(this)
            .let { runCatching { AcademicSyncMode.valueOf(it) }.getOrNull() }
        if (pendingMode != null && VpnStatus.isConnected(this)) {
            ElectricityAutomationStore.writePendingVpnMode(this, "")
            startActivity(AcademicWebActivity.intent(this, pendingMode))
        }
    }

    override fun onPause() {
        vpnResumeHandler.removeCallbacksAndMessages(null)
        vpnResumeAttempts = 0
        super.onPause()
    }

    private fun resumePendingVpnIfReady() {
        if (
            !ElectricityAutomationStore.hasPendingVpnResume(this) ||
            !AccessibilityStatus.isEnabled(this)
        ) {
            return
        }
        val mode = ElectricityAutomationStore.readPendingVpnMode(this)
            .let { runCatching { AcademicSyncMode.valueOf(it) }.getOrNull() }
        if (mode == null) ElectricityAutomationStore.writePendingVpnMode(this, "")
        if (ElectricityAutomationService.requestVpnConnection(mode)) {
            ElectricityAutomationStore.writePendingVpnResume(this, false)
            vpnResumeAttempts = 0
        } else if (vpnResumeAttempts++ < 20) {
            vpnResumeHandler.postDelayed(::resumePendingVpnIfReady, 500)
        }
    }
}

@Composable
private fun SuesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF67C2FF),
            secondary = Color(0xFFFFCC66),
            background = Color(0xFF071320),
            surface = Color(0xFF102235),
            surfaceVariant = Color(0xFF17324A),
            onPrimary = Color(0xFF001C2C),
            onBackground = Color(0xFFEAF6FF),
            onSurface = Color(0xFFEAF6FF),
            error = Color(0xFFFF8A80),
        ),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusApp(viewModel: CampusViewModel) {
    var pageName by rememberSaveable { mutableStateOf(Page.HOME.name) }
    var navigationVisible by rememberSaveable { mutableStateOf(false) }
    var loginVisible by remember { mutableStateOf(false) }
    var laundryLoginVisible by remember { mutableStateOf(false) }
    var roomConfigVisible by remember { mutableStateOf(false) }
    var layoutMode by rememberSaveable { mutableStateOf(false) }
    var modulePickerVisible by remember { mutableStateOf(false) }
    var academicConfigVisible by remember { mutableStateOf(false) }
    var clearDataConfirmVisible by remember { mutableStateOf(false) }
    var vpnAccessibilityPromptVisible by remember { mutableStateOf(false) }
    var pendingVpnMode by remember { mutableStateOf<AcademicSyncMode?>(null) }
    val page = Page.entries.firstOrNull { it.name == pageName } ?: Page.HOME
    val visiblePages = viewModel.navigationOrder
        .mapNotNull { name -> Page.entries.firstOrNull { it.name == name } }
        .ifEmpty { Page.entries }
        .filter { candidate ->
            viewModel.isNavigationVisible(candidate.name) &&
                (candidate != Page.DELIVERY || viewModel.expressFeatureEnabled)
        }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var vpnConnected by remember { mutableStateOf(VpnStatus.isConnected(context)) }

    BackHandler(enabled = navigationVisible) {
        navigationVisible = false
    }
    LaunchedEffect(layoutMode) {
        if (layoutMode) navigationVisible = false
    }
    LaunchedEffect(pageName, visiblePages, viewModel.expressFeatureEnabled) {
        if (visiblePages.none { it.name == pageName }) {
            pageName = Page.HOME.name
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            vpnConnected = VpnStatus.isConnected(context)
            delay(1_000)
        }
    }

    fun requestVpnAutomation(mode: AcademicSyncMode? = null) {
        if (!AccessibilityStatus.isEnabled(context)) {
            pendingVpnMode = mode
            vpnAccessibilityPromptVisible = true
            return
        }
        scope.launch {
            repeat(12) {
                if (ElectricityAutomationService.requestVpnConnection(mode)) {
                    vpnAccessibilityPromptVisible = false
                    return@launch
                }
                delay(250)
            }
            Toast.makeText(
                context,
                "VPN 自动连接服务尚未就绪，已打开奇安信 VPN",
                Toast.LENGTH_LONG,
            ).show()
            openQiAnXinVpn(context)
        }
    }

    fun startAcademicSync(mode: AcademicSyncMode) {
        if (AcademicSyncStatus.running) return
        if (VpnStatus.isConnected(context)) {
            context.startActivity(AcademicWebActivity.intent(context, mode))
            return
        }
        AcademicSyncStatus.start("检测校园网")
        scope.launch {
            val reachable = withContext(Dispatchers.IO) {
                VpnStatus.canReachAcademicDirectly()
            }
            if (reachable) {
                context.startActivity(AcademicWebActivity.intent(context, mode))
            } else {
                AcademicSyncStatus.stop()
                requestVpnAutomation(mode)
            }
        }
    }

    LaunchedEffect(viewModel.loggedIn) {
        if (viewModel.loggedIn) loginVisible = false
    }
    LaunchedEffect(viewModel.message) {
        if (viewModel.message.isNotBlank()) {
            delay(3_000)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(viewModel.automationStatus) {
        if (viewModel.automationStatus.isNotBlank()) {
            delay(4_000)
            viewModel.clearAutomationStatus()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = { navigationVisible = !navigationVisible },
                        enabled = !(page == Page.HOME && layoutMode),
                    ) {
                        Text(
                            if (navigationVisible) "✕" else "☰",
                            fontSize = 21.sp,
                            color = Color(0xFFEAF6FF),
                        )
                    }
                },
                title = {
                    Column {
                        Text(page.label, fontWeight = FontWeight.SemiBold)
                        Text("SUES 校园速查", fontSize = 10.sp, color = Color(0xFF9CB6CC))
                    }
                },
                actions = {
                    if (page == Page.HOME && !layoutMode) {
                        TextButton(onClick = { layoutMode = true }) {
                            Text("布局", fontSize = 11.sp)
                        }
                    }
                    if (
                        !(page == Page.HOME && layoutMode) &&
                        (AcademicSyncStatus.running || viewModel.busy || viewModel.laundryBusy)
                    ) {
                        Row(
                            modifier = Modifier.padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (
                                AcademicSyncStatus.running &&
                                AcademicSyncStatus.progress in 1..99
                            ) {
                                CircularProgressIndicator(
                                    progress = { AcademicSyncStatus.progress / 100f },
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (AcademicSyncStatus.running) {
                                    when {
                                        AcademicSyncStatus.label == "检测校园网" ->
                                            "检测校园网…"
                                        AcademicSyncStatus.label == "连接 VPN" ->
                                            "正在连接 VPN…"
                                        AcademicSyncStatus.label == "断开 VPN" ->
                                            "正在断开 VPN…"
                                        AcademicSyncStatus.progress in 1..99 ->
                                            "${AcademicSyncStatus.label} ${AcademicSyncStatus.progress}%"
                                        else -> "${AcademicSyncStatus.label}同步…"
                                    }
                                } else {
                                    "更新中"
                                },
                                fontSize = 10.sp,
                                color = Color(0xFF9CB6CC),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF071320),
                    titleContentColor = Color(0xFFEAF6FF),
                ),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxSize()) {
                when (page) {
                    Page.HOME -> HomePage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onNavigate = { pageName = it.name },
                        onConfigureRoom = { roomConfigVisible = true },
                        onAccessibilitySettings = { openAccessibilitySettings(context) },
                        layoutMode = layoutMode,
                        onAddModule = { modulePickerVisible = true },
                        onFinishLayout = { layoutMode = false },
                    )
                    Page.CAMPUS_CARD -> CampusCardPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccounts = { pageName = Page.ACCOUNT.name },
                    )
                    Page.ACADEMIC -> AcademicPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccounts = { pageName = Page.ACCOUNT.name },
                        onRefresh = {
                            startAcademicSync(AcademicSyncMode.COURSES)
                        },
                    )
                    Page.GRADES -> GradesPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccounts = { pageName = Page.ACCOUNT.name },
                        onRefresh = {
                            startAcademicSync(AcademicSyncMode.GRADES)
                        },
                    )
                    Page.EXAMS -> ExamsPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccounts = { pageName = Page.ACCOUNT.name },
                        onRefresh = {
                            startAcademicSync(AcademicSyncMode.EXAMS)
                        },
                    )
                    Page.DELIVERY -> ExpressPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onOpenToolbox = { pageName = Page.TOOLBOX.name },
                    )
                    Page.LEARNING -> LearningPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onOpen = { context.startActivity(LearningWebActivity.intent(context)) },
                        onAccounts = { pageName = Page.ACCOUNT.name },
                    )
                    Page.LAUNDRY -> LaundryPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccounts = { pageName = Page.ACCOUNT.name },
                    )
                    Page.TOOLBOX -> ToolboxPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onAccessibilitySettings = { openAccessibilitySettings(context) },
                        onConfigureRoom = { roomConfigVisible = true },
                    )
                    Page.ACCOUNT -> AccountPage(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        onLogin = { loginVisible = true },
                        onLaundryLogin = {
                            viewModel.clearLaundryMessage()
                            laundryLoginVisible = true
                        },
                        vpnConnected = vpnConnected,
                        onConnectVpn = { requestVpnAutomation() },
                        onDisconnectVpn = {
                            if (!ElectricityAutomationService.requestVpnDisconnection()) {
                                Toast.makeText(context, "VPN 断开服务尚未就绪", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onConfigureAcademic = { academicConfigVisible = true },
                        onLearning = {
                            context.startActivity(LearningWebActivity.intent(context))
                        },
                        onLogoutLearning = viewModel::logoutLearning,
                        onClearLocalData = { clearDataConfirmVisible = true },
                    )
                }
            }
            if (navigationVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.46f))
                        .clickable { navigationVisible = false },
                )
            }
            AnimatedVisibility(
                visible = navigationVisible,
                modifier = Modifier.align(Alignment.CenterStart),
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                SideNavigation(
                    selected = page,
                    pages = visiblePages,
                ) {
                    pageName = it.name
                    navigationVisible = false
                }
            }
        }
    }

    if (loginVisible) {
        LoginDialog(viewModel) { loginVisible = false }
    }
    if (laundryLoginVisible) {
        LaundryLoginDialog(viewModel) {
            laundryLoginVisible = false
            viewModel.clearLaundryMessage()
        }
    }
    if (roomConfigVisible) {
        RoomConfigDialog(
            current = viewModel.roomPath,
            onDismiss = { roomConfigVisible = false },
            onSave = {
                viewModel.saveRoomPath(it)
                roomConfigVisible = false
            },
        )
    }
    if (academicConfigVisible) {
        AcademicCredentialDialog(
            initialUsername = viewModel.academicUsername,
            hasSavedCredentials = viewModel.hasAcademicCredentials,
            onDismiss = { academicConfigVisible = false },
            onSave = { username, password ->
                viewModel.saveAcademicCredentials(username, password)
                academicConfigVisible = false
            },
        )
    }
    if (clearDataConfirmVisible) {
        AlertDialog(
            onDismissRequest = { clearDataConfirmVisible = false },
            title = { Text("清空全部本地数据？") },
            text = {
                Text(
                    "将删除完美校园、教务、学习通、U净、VPN 自动化配置、寝室路径、首页布局、导航顺序、课程、成绩、考试、缓存及网页登录状态。不会卸载 App，也不会主动断开当前 VPN。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clearDataConfirmVisible = false
                        viewModel.clearAllLocalData()
                    },
                    enabled = !viewModel.busy && !AcademicSyncStatus.running,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text("确认清空") }
            },
            dismissButton = {
                TextButton(onClick = { clearDataConfirmVisible = false }) {
                    Text("取消")
                }
            },
        )
    }
    if (vpnAccessibilityPromptVisible) {
        AlertDialog(
            onDismissRequest = {
                vpnAccessibilityPromptVisible = false
                pendingVpnMode = null
            },
            title = { Text("需要开启无障碍服务") },
            text = {
                Text(
                    "VPN 自动跳转、勾选协议和点击连接依赖无障碍服务。未开启时只会打开 VPN 页面，无法自动完成操作。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vpnAccessibilityPromptVisible = false
                        pendingVpnMode?.let {
                            ElectricityAutomationStore.writePendingVpnMode(context, it.name)
                        }
                        ElectricityAutomationStore.writePendingVpnResume(context, true)
                        openAccessibilitySettings(context)
                    }
                ) { Text("去开启") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vpnAccessibilityPromptVisible = false
                        ElectricityAutomationStore.writePendingVpnResume(context, false)
                        ElectricityAutomationStore.writePendingVpnMode(context, "")
                        pendingVpnMode = null
                    }
                ) { Text("取消") }
            },
        )
    }
    if (modulePickerVisible) {
        HomeModulePickerDialog(
            current = viewModel.homeModules,
            electricityAvailable = viewModel.electricityFeatureEnabled,
            deliveryAvailable = viewModel.expressFeatureEnabled,
            onDismiss = { modulePickerVisible = false },
            onAdd = { config ->
                viewModel.updateHomeModules(viewModel.homeModules + config)
            },
        )
    }
    if (viewModel.electricityFeatureEnabled && viewModel.needsReloginAfterElectricity) {
        AlertDialog(
            onDismissRequest = viewModel::dismissReloginPrompt,
            title = { Text("余电查询完成") },
            text = {
                Text("官方完美校园登录可能已使校园通内的校园卡会话失效，请重新登录完美校园账号。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissReloginPrompt()
                        pageName = Page.ACCOUNT.name
                        loginVisible = true
                    }
                ) { Text("重新登录") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissReloginPrompt) { Text("稍后") }
            },
        )
    }
}

@Composable
private fun NavigationRowPreview(
    page: Page,
    viewModel: CampusViewModel,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF17324A)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("⋮⋮", color = Color(0xFF9CB6CC), fontSize = 11.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (page == Page.DELIVERY) "校园快递 · 测试" else page.label,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
                if (page == Page.DELIVERY) {
                    Text("拖动排序中", color = Color(0xFFFFCC80), fontSize = 8.sp)
                }
            }
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF67C2FF)),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(2.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF071320)),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomePage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onNavigate: (Page) -> Unit,
    onConfigureRoom: () -> Unit,
    onAccessibilitySettings: () -> Unit,
    layoutMode: Boolean,
    onAddModule: () -> Unit,
    onFinishLayout: () -> Unit,
) {
    val context = LocalContext.current
    var accessibilityPromptVisible by remember { mutableStateOf(false) }
    var ordered by remember(viewModel.homeModules) {
        mutableStateOf(viewModel.homeModules)
    }
    val haptic = LocalHapticFeedback.current
    val visibleConfigs = ordered.filter { config ->
        config.module.isAvailable(
            electricityEnabled = viewModel.electricityFeatureEnabled,
            deliveryEnabled = viewModel.expressFeatureEnabled,
        )
    }
    val hiddenConfigs = ordered.filterNot(visibleConfigs::contains)
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    val hitSlop = with(LocalDensity.current) { 8.dp.toPx() }
    var pageBounds by remember { mutableStateOf(Rect.Zero) }
    var gridBounds by remember { mutableStateOf(Rect.Zero) }
    var draggingConfig by remember { mutableStateOf<HomeModuleConfig?>(null) }
    var dragPreview by remember { mutableStateOf<List<HomeGridEntry>>(emptyList()) }
    var dragSourceBounds by remember { mutableStateOf(Rect.Zero) }
    var dragOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dropActive by remember { mutableStateOf(false) }
    val restingEntries = visibleConfigs.map {
        HomeGridEntry(key = it.key, config = it, size = it.size)
    }
    val renderedEntries = if (draggingConfig == null) restingEntries else dragPreview
    fun resetDrag() {
        draggingConfig = null
        dragPreview = emptyList()
        dragSourceBounds = Rect.Zero
        dragOrigin = Offset.Zero
        dragOffset = Offset.Zero
        dropActive = false
    }
    fun finishDrag() {
        val source = draggingConfig
        if (dropActive && source != null) {
            val targetIndex = dragPreview.indexOfFirst {
                it.key == HOME_DROP_PLACEHOLDER_KEY
            }
            val finalVisible = HomeLayoutStore.moveToIndex(
                configs = visibleConfigs,
                sourceKey = source.key,
                targetIndex = targetIndex,
            )
            ordered = finalVisible + hiddenConfigs
            viewModel.updateHomeModules(ordered)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        resetDrag()
    }
    fun moduleRows(entries: List<HomeGridEntry>): List<Pair<List<HomeGridEntry>, Rect>> {
        val rows = mutableListOf<Pair<List<HomeGridEntry>, Rect>>()
        entries
            .filter { it.config != null }
            .mapNotNull { entry -> itemBounds[entry.key]?.let { entry to it } }
            .sortedWith(compareBy({ it.second.top }, { it.second.left }))
            .forEach { pair ->
                val current = rows.lastOrNull()
                if (current == null || pair.second.top - current.second.top > hitSlop) {
                    rows += listOf(pair.first) to pair.second
                } else {
                    val row = current.first + pair.first
                    val bounds = current.second
                    val expanded = Rect(
                        left = minOf(bounds.left, pair.second.left),
                        top = minOf(bounds.top, pair.second.top),
                        right = maxOf(bounds.right, pair.second.right),
                        bottom = maxOf(bounds.bottom, pair.second.bottom),
                    )
                    rows[rows.lastIndex] = row to expanded
                }
            }
        return rows
    }
    fun movePlaceholder(targetIndex: Int) {
        val placeholder = dragPreview.firstOrNull {
            it.key == HOME_DROP_PLACEHOLDER_KEY
        } ?: return
        val modules = dragPreview.filterNot {
            it.key == HOME_DROP_PLACEHOLDER_KEY
        }
        val next = modules.toMutableList().apply {
            add(targetIndex.coerceIn(0, size), placeholder)
        }
        if (next != dragPreview) {
            dragPreview = next
        }
    }
    fun updateDropPoint(point: Offset) {
        if (!gridBounds.contains(point)) {
            dropActive = false
            return
        }
        dropActive = true
        val source = draggingConfig ?: return
        val modules = dragPreview.filter { it.config != null }
        if (modules.isEmpty()) {
            movePlaceholder(0)
            return
        }
        val rows = moduleRows(modules)
        if (rows.isEmpty()) {
            movePlaceholder(0)
            return
        }
        val targetIndex = when {
            point.y < rows.first().second.top - hitSlop -> 0
            point.y > rows.last().second.bottom + hitSlop -> modules.size
            else -> {
                val row = rows.minBy { (_, bounds) ->
                    when {
                        point.y < bounds.top -> bounds.top - point.y
                        point.y > bounds.bottom -> point.y - bounds.bottom
                        else -> 0f
                    }
                }
                val rowEntries = row.first
                val rowBounds = row.second
                val globalIndex = { entry: HomeGridEntry ->
                    modules.indexOfFirst { it.key == entry.key }
                }
                if (source.size == HomeModuleSize.FULL) {
                    if (point.y < rowBounds.center.y) {
                        globalIndex(rowEntries.first())
                    } else {
                        globalIndex(rowEntries.last()) + 1
                    }
                } else if (rowEntries.size == 1) {
                    val only = rowEntries.first()
                    if (only.size == HomeModuleSize.FULL) {
                        if (point.y < rowBounds.center.y) {
                            globalIndex(only)
                        } else {
                            globalIndex(only) + 1
                        }
                    } else if (point.x < rowBounds.center.x) {
                        globalIndex(only)
                    } else {
                        globalIndex(only) + 1
                    }
                } else {
                    val ordered = rowEntries.sortedBy {
                        itemBounds[it.key]?.left ?: Float.MAX_VALUE
                    }
                    val left = ordered.first()
                    val right = ordered.last()
                    when {
                        point.x < (itemBounds[left.key]?.center?.x ?: rowBounds.center.x) ->
                            globalIndex(left)
                        point.x < (itemBounds[right.key]?.center?.x ?: rowBounds.center.x) ->
                            globalIndex(right)
                        else -> globalIndex(right) + 1
                    }
                }
            }
        }
        movePlaceholder(targetIndex)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    fun beginDrag(gridPosition: Offset) {
        val point = gridBounds.topLeft + gridPosition
        val sourceEntry = itemBounds.entries.firstOrNull { (_, bounds) ->
            Rect(
                left = bounds.left - hitSlop,
                top = bounds.top - hitSlop,
                right = bounds.right + hitSlop,
                bottom = bounds.bottom + hitSlop,
            ).contains(point)
        }?.key?.let { key -> visibleConfigs.firstOrNull { it.key == key } } ?: return
        val sourceIndex = visibleConfigs.indexOf(sourceEntry)
        val placeholder = HomeGridEntry(
            key = HOME_DROP_PLACEHOLDER_KEY,
            config = null,
            size = sourceEntry.size,
        )
        dragPreview = visibleConfigs.map {
            HomeGridEntry(key = it.key, config = it, size = it.size)
        }.toMutableList().also {
            it[sourceIndex] = placeholder
        }
        draggingConfig = sourceEntry
        dragSourceBounds = itemBounds[sourceEntry.key] ?: Rect.Zero
        dragOrigin = point
        dragOffset = Offset.Zero
        dropActive = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { pageBounds = it.boundsInRoot() },
    ) {
        PullToRefreshBox(
            isRefreshing = !layoutMode &&
                (viewModel.busy || AcademicSyncStatus.running || viewModel.laundryBusy),
            onRefresh = {
                if (!layoutMode && !AcademicSyncStatus.running) {
                    if (viewModel.loggedIn) viewModel.refresh()
                    viewModel.refreshLaundry(silent = true)
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp),
            ) {
                if (viewModel.message.isNotBlank()) {
                    Text(
                        viewModel.message,
                        color = if (viewModel.message.contains("已更新")) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 10.sp,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (visibleConfigs.isEmpty()) {
                    CardBlock(modifier = Modifier.padding(top = 10.dp)) {
                        Text("首页还没有模块", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (layoutMode) "点击屏幕下方的“添加模块”开始配置。"
                            else "点击右上角“布局”，再添加需要的模块。",
                            color = Color(0xFF9CB6CC),
                            fontSize = 11.sp,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 8.dp),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned {
                                gridBounds = it.boundsInRoot()
                            },
                        contentPadding = PaddingValues(
                            bottom = if (layoutMode) 96.dp else 16.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = renderedEntries,
                            key = HomeGridEntry::key,
                            span = { entry ->
                                if (entry.size == HomeModuleSize.FULL) {
                                    GridItemSpan(maxLineSpan)
                                } else {
                                    GridItemSpan(1)
                                }
                            },
                        ) { entry ->
                            val config = entry.config
                            if (config == null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(HOME_MODULE_HEIGHT)
                                        .animateItem()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (dropActive) Color(0x22FFCC66)
                                            else Color(0x141A3550)
                                        )
                                        .border(
                                            width = if (dropActive) 3.dp else 2.dp,
                                            color = if (dropActive) Color(0xFFFFCC66)
                                            else Color(0xFF365571),
                                            shape = RoundedCornerShape(18.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (dropActive) "松手放置" else "拖动到这里",
                                        color = if (dropActive) Color(0xFFFFCC66)
                                        else Color(0xFF718BA2),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(HOME_MODULE_HEIGHT)
                                        .animateItem()
                                        .onGloballyPositioned {
                                            val bounds = it.boundsInRoot()
                                            if (itemBounds[config.key] != bounds) {
                                                itemBounds[config.key] = bounds
                                            }
                                        },
                                ) {
                                    HomeModuleFrame(
                                        config = config,
                                        viewModel = viewModel,
                                        layoutMode = layoutMode,
                                        showRemove = false,
                                        onNavigate = onNavigate,
                                        onConfigureRoom = onConfigureRoom,
                                        onAccessibilityPrompt = {
                                            accessibilityPromptVisible = true
                                        },
                                        onRemove = {
                                            ordered = ordered.filterNot {
                                                it.key == config.key
                                            }
                                            viewModel.updateHomeModules(ordered)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (layoutMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(layoutMode, visibleConfigs) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = ::beginDrag,
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                            updateDropPoint(dragOrigin + dragOffset)
                                        },
                                        onDragEnd = ::finishDrag,
                                        onDragCancel = ::resetDrag,
                                    )
                                },
                        )
                        if (draggingConfig == null) {
                            val buttonSize = with(density) { 32.dp.toPx() }
                            val buttonInset = with(density) { 4.dp.toPx() }
                            visibleConfigs.forEach { config ->
                                val bounds = itemBounds[config.key] ?: return@forEach
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = (bounds.right - gridBounds.left -
                                                    buttonSize - buttonInset).roundToInt(),
                                                y = (bounds.top - gridBounds.top +
                                                    buttonInset).roundToInt(),
                                            )
                                        }
                                        .size(32.dp)
                                        .zIndex(2f)
                                        .clickable {
                                            ordered = ordered.filterNot {
                                                it.key == config.key
                                            }
                                            viewModel.updateHomeModules(ordered)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color(0xFFE34848)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("×", color = Color.White, fontSize = 15.sp)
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
                        color = Color(0xFF8FE0C5),
                        fontSize = 9.sp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
        }
        draggingConfig?.let { config ->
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
                    .height(HOME_MODULE_HEIGHT)
                    .zIndex(20f)
                    .graphicsLayer {
                        scaleX = 1.025f
                        scaleY = 1.025f
                    }
                    .shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(18.dp),
                    ),
            ) {
                HomeModuleFrame(
                    config = config,
                    viewModel = viewModel,
                    layoutMode = true,
                    showRemove = false,
                    onNavigate = onNavigate,
                    onConfigureRoom = onConfigureRoom,
                    onAccessibilityPrompt = {
                        accessibilityPromptVisible = true
                    },
                    onRemove = {},
                )
            }
        }
        if (layoutMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = onFinishLayout) {
                    Text("完成布局")
                }
                Button(onClick = onAddModule) {
                    Text("＋ 添加模块")
                }
            }
        }
    }
    LaunchedEffect(viewModel.laundryOrder?.orderId, viewModel.laundryLoggedIn) {
        if (viewModel.laundryLoggedIn && viewModel.laundryOrder?.running == true) {
            while (true) {
                delay(30_000)
                viewModel.refreshLaundry(silent = true)
            }
        }
    }
    if (accessibilityPromptVisible) {
        AlertDialog(
            onDismissRequest = { accessibilityPromptVisible = false },
            title = { Text("需要开启无障碍服务") },
            text = {
                Text("查询余电需要自动操作完美校园。请在系统设置中开启“SUES 校园通”的无障碍服务。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        accessibilityPromptVisible = false
                        onAccessibilitySettings()
                    },
                ) { Text("去开启") }
            },
            dismissButton = {
                TextButton(onClick = { accessibilityPromptVisible = false }) { Text("取消") }
            },
        )
    }
}

private enum class HomeModuleCategory(val label: String) {
    STUDY("学习规划"),
    CAMPUS("校园生活"),
    ACADEMIC("学业数据"),
}

private fun HomeModule.category(): HomeModuleCategory = when (this) {
    HomeModule.NEXT_CLASS, HomeModule.LEARNING, HomeModule.EXAM -> HomeModuleCategory.STUDY
    HomeModule.CAMPUS_CARD, HomeModule.UJING, HomeModule.ELECTRICITY,
    HomeModule.DELIVERY -> HomeModuleCategory.CAMPUS
    HomeModule.GRADES -> HomeModuleCategory.ACADEMIC
}

private fun HomeModule.description(): String = when (this) {
    HomeModule.NEXT_CLASS -> "课程、时间、教室和倒计时"
    HomeModule.LEARNING -> "作业、签到和最近截止事项"
    HomeModule.EXAM -> "最近考试、地点和剩余时间"
    HomeModule.GRADES -> "本学期 GPA、学分和课程数"
    HomeModule.CAMPUS_CARD -> "余额、本月消费和最近交易"
    HomeModule.UJING -> "运行倒计时、本月花费和最近记录"
    HomeModule.ELECTRICITY -> "寝室剩余电量与查询入口"
    HomeModule.DELIVERY -> "待取快递、货架位置和通知"
}

private fun HomeModule.isAvailable(
    electricityEnabled: Boolean,
    deliveryEnabled: Boolean,
): Boolean = when (this) {
    HomeModule.ELECTRICITY -> electricityEnabled
    HomeModule.DELIVERY -> deliveryEnabled
    else -> true
}

@Composable
private fun HomeModuleFrame(
    config: HomeModuleConfig,
    viewModel: CampusViewModel,
    layoutMode: Boolean,
    showRemove: Boolean = layoutMode,
    onNavigate: (Page) -> Unit,
    onConfigureRoom: () -> Unit,
    onAccessibilityPrompt: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (layoutMode) 32.dp else 0.dp),
        ) {
            HomeWidgetBody(
                config = config,
                viewModel = viewModel,
                interactive = !layoutMode,
                onNavigate = onNavigate,
                onConfigureRoom = onConfigureRoom,
                onAccessibilityPrompt = onAccessibilityPrompt,
            )
        }
        if (layoutMode && showRemove) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFE34848))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun HomeWidgetBody(
    config: HomeModuleConfig,
    viewModel: CampusViewModel,
    interactive: Boolean,
    onNavigate: (Page) -> Unit,
    onConfigureRoom: () -> Unit,
    onAccessibilityPrompt: () -> Unit,
) {
    val clickAt = { page: Page ->
        if (interactive) {
            ({ onNavigate(page) })
        } else {
            null
        }
    }
    when (config.module) {
        HomeModule.NEXT_CLASS -> NextClassHomeModule(
            snapshot = viewModel.academicSnapshot,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.ACADEMIC),
        )
        HomeModule.CAMPUS_CARD -> CampusCardHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.CAMPUS_CARD),
        )
        HomeModule.LEARNING -> LearningHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.LEARNING),
        )
        HomeModule.EXAM -> ExamHomeModule(
            snapshot = viewModel.academicSnapshot,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.EXAMS),
        )
        HomeModule.ELECTRICITY -> ElectricityHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            enabled = interactive,
            onConfigureRoom = onConfigureRoom,
            onAccessibilityPrompt = onAccessibilityPrompt,
        )
        HomeModule.GRADES -> GradesHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.GRADES),
        )
        HomeModule.UJING -> UjingHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.LAUNDRY),
        )
        HomeModule.DELIVERY -> DeliveryHomeModule(
            viewModel = viewModel,
            compact = config.size == HomeModuleSize.HALF,
            onClick = clickAt(Page.DELIVERY),
        )
    }
}

@Composable
private fun HomeModuleCard(
    title: String,
    badge: String,
    badgeColor: Color = Color(0xFF67C2FF),
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(badge, color = badgeColor, fontSize = 9.sp, maxLines = 1)
            }
            Spacer(Modifier.height(7.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.SpaceBetween,
                content = content,
            )
        }
    }
}

@Composable
private fun CampusCardHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val card = viewModel.card
    HomeModuleCard(
        title = "校园卡",
        badge = if (viewModel.cardNeedsLogin) "需登录" else "本月",
        badgeColor = if (viewModel.cardNeedsLogin) Color(0xFFFFCC80) else Color(0xFF67C2FF),
        onClick = onClick,
    ) {
        Column {
            Text(
                card?.balance?.setScale(2, RoundingMode.HALF_UP)?.toPlainString() ?: "—",
                fontSize = if (compact) 22.sp else 27.sp,
                fontFamily = FontFamily.Serif,
            )
            Text(
                "余额 · 元",
                color = Color(0xFF9CB6CC),
                fontSize = 9.sp,
            )
        }
        Column {
            card?.transactions?.firstOrNull()?.let { latest ->
                Text(
                    latest.place,
                    color = Color(0xFFEAF6FF),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    latest.amount?.let { "${formatSigned(it)} 元" } ?: "金额未识别",
                    color = if (latest.isExpense) Color(0xFFFFCC66) else Color(0xFF8FE0C5),
                    fontSize = 9.sp,
                )
            } ?: Text("暂无最近交易", color = Color(0xFF718BA2), fontSize = 9.sp)
            Text(
                "本月 ${card?.transactions?.size ?: 0} 笔",
                color = Color(0xFF67C2FF),
                fontSize = 9.sp,
            )
            if (!compact) {
                card?.transactions?.drop(1)?.firstOrNull()?.let { previous ->
                    Text(
                        "${previous.place} · ${previous.amount?.let(::formatSigned) ?: "金额未识别"} 元",
                        color = Color(0xFF718BA2),
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ElectricityHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    enabled: Boolean,
    onConfigureRoom: () -> Unit,
    onAccessibilityPrompt: () -> Unit,
) {
    val context = LocalContext.current
    HomeModuleCard(
        title = "宿舍余电",
        badge = if (viewModel.accessibilityEnabled) "可查询" else "需无障碍",
        badgeColor = if (viewModel.accessibilityEnabled) Color(0xFF8FE0C5)
        else Color(0xFFFFCC80),
        onClick = null,
    ) {
        Text(
            viewModel.electricityReading?.remaining ?: "—",
            fontSize = if (compact) 22.sp else 27.sp,
            fontFamily = FontFamily.Serif,
        )
        Text(
            viewModel.electricityReading?.roomName ?: "尚未查询",
            color = Color(0xFF9CB6CC),
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Button(
                onClick = {
                    if (!enabled) return@Button
                    when {
                        !viewModel.roomPath.all(String::isNotBlank) -> onConfigureRoom()
                        !viewModel.accessibilityEnabled -> onAccessibilityPrompt()
                        !viewModel.startElectricityAutomation() ->
                            Toast.makeText(context, "自动查询服务尚未就绪", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp),
                contentPadding = PaddingValues(horizontal = 3.dp),
            ) { Text("查询", fontSize = 9.sp) }
            OutlinedButton(
                onClick = {
                    if (!enabled) return@OutlinedButton
                    when {
                        !viewModel.roomPath.all(String::isNotBlank) -> onConfigureRoom()
                        !viewModel.accessibilityEnabled -> onAccessibilityPrompt()
                        !viewModel.startElectricityRecharge() ->
                            Toast.makeText(context, "自动充值服务尚未就绪", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp),
                contentPadding = PaddingValues(horizontal = 3.dp),
            ) { Text("充值", fontSize = 9.sp) }
        }
    }
}

@Composable
private fun LearningHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val items = viewModel.learningSnapshot?.items.orEmpty()
    val pending = items.count { it.kind == LearningItemKind.HOMEWORK && it.active }
    val signIns = items.count { it.kind == LearningItemKind.SIGN_IN && it.active }
    val nowMillis = rememberWallClockMillis(60_000)
    val now = java.time.Instant.ofEpochMilli(nowMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
    val upcomingEvents = items
        .filter {
            it.active && (
                it.kind == LearningItemKind.HOMEWORK ||
                    it.kind == LearningItemKind.SIGN_IN
                )
        }
        .sortedBy { it.eventAt ?: Long.MAX_VALUE }
        .take(if (compact) 1 else 2)
    HomeModuleCard(
        title = "学习通",
        badge = "待办 ${pending + signIns}",
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("$pending", fontSize = if (compact) 19.sp else 23.sp, fontFamily = FontFamily.Serif)
                Text("作业", color = Color(0xFF9CB6CC), fontSize = 8.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("$signIns", fontSize = if (compact) 19.sp else 23.sp, fontFamily = FontFamily.Serif)
                Text("签到", color = Color(0xFF9CB6CC), fontSize = 8.sp)
            }
        }
        if (upcomingEvents.isNotEmpty()) {
            Column {
                upcomingEvents.forEach { event ->
                    Text(
                        "${event.course} · ${event.title}",
                        color = Color(0xFF67C2FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 9.sp,
                    )
                    Text(
                        remainingTimeLabel(event.eventAt, now),
                        color = Color(0xFFFFCC66),
                        fontSize = 8.sp,
                    )
                }
            }
        } else {
            Text("暂无待交作业或签到", color = Color(0xFF718BA2), fontSize = 9.sp)
        }
    }
}

@Composable
private fun rememberWallClockMillis(intervalMillis: Long): Long {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycleOwner, intervalMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(intervalMillis)
        }
    }
    return nowMillis
}

@Composable
private fun GradesHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val snapshot = viewModel.academicSnapshot
    val currentSemester = snapshot?.semester.orEmpty()
    val scores = snapshot?.scores.orEmpty().filter { it.semester == currentSemester }
    val best = scores.maxByOrNull { it.gradePoint }
    HomeModuleCard(
        title = "成绩",
        badge = "本学期",
        onClick = onClick,
    ) {
        Column {
            Text(
                formatGpa(AcademicMetrics.gpa(scores)),
                fontSize = if (compact) 22.sp else 27.sp,
                fontFamily = FontFamily.Serif,
            )
            Text("GPA", color = Color(0xFF9CB6CC), fontSize = 9.sp)
        }
        Column {
            Text(
                "${scores.size} 门 · ${formatCredit(AcademicMetrics.credits(scores))} 学分",
                color = Color(0xFF67C2FF),
                fontSize = 9.sp,
            )
            Text(
                best?.let { "最高 ${it.course}" } ?: "暂无已评课程",
                color = Color(0xFF718BA2),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                val lowest = scores.minByOrNull { it.gradePoint }
                Text(
                    lowest?.let { "最低 ${it.course} · ${it.grade}" } ?: "暂无最低成绩",
                    color = Color(0xFF718BA2),
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UjingHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val order = viewModel.laundryOrder?.takeIf { it.running }
    val now = System.currentTimeMillis()
    val monthStart = LocalDate.now()
        .withDayOfMonth(1)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val monthRecords = viewModel.laundryHistory.filter {
        it.createdAt >= monthStart && it.amountUnit == "元"
    }
    val monthly = monthRecords.mapNotNull(UjingUsageRecord::amount)
        .fold(BigDecimal.ZERO, BigDecimal::add)
    val latest = viewModel.laundryHistory.maxByOrNull(UjingUsageRecord::createdAt)
    HomeModuleCard(
        title = "U净",
        badge = if (order != null) "运行中" else if (viewModel.laundryLoggedIn) "本月" else "未登录",
        badgeColor = if (order != null) Color(0xFF8FE0C5) else Color(0xFF67C2FF),
        onClick = onClick,
    ) {
        if (order != null) {
            val estimatedEnd = LaundryReminderScheduler.finishAtMillis(order)
            val remaining = when {
                order.remainSeconds > 0 ->
                    (
                        order.remainSeconds -
                            (now - order.fetchedAt).coerceAtLeast(0) / 1_000
                        ).coerceAtLeast(0L).toInt()
                estimatedEnd != null -> ((estimatedEnd - now).coerceAtLeast(0) / 1_000).toInt()
                else -> 0
            }
            Column {
                Text(
                    formatLaundryCountdown(remaining),
                    fontSize = if (compact) 22.sp else 27.sp,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    listOfNotNull(order.storeName, order.deviceNo)
                        .joinToString(" · ")
                        .ifBlank { "${order.kind.label}订单" },
                    color = Color(0xFF67C2FF),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Column {
                Text(
                    "¥${monthly.setScale(2, RoundingMode.HALF_UP)}",
                    fontSize = if (compact) 22.sp else 27.sp,
                    fontFamily = FontFamily.Serif,
                )
                Text(
                    if (viewModel.laundryLoggedIn) "本月花费" else "登录后查看",
                    color = Color(0xFF9CB6CC),
                    fontSize = 9.sp,
                )
            }
        }
        Column {
            val washers = viewModel.laundryHistory.count {
                it.createdAt >= monthStart && it.kind == UjingUsageKind.WASH
            }
            val dryers = viewModel.laundryHistory.count {
                it.createdAt >= monthStart && it.kind == UjingUsageKind.DRY
            }
            val water = viewModel.laundryHistory.count {
                it.createdAt >= monthStart && it.kind == UjingUsageKind.WATER
            }
            if (compact) {
                Text(
                    "洗衣 $washers · 烘干 $dryers · 饮水 $water",
                    color = Color(0xFF67C2FF),
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            } else {
                val kindTotals = UjingUsageKind.entries
                    .filter { it != UjingUsageKind.OTHER }
                    .joinToString(" · ") { kind ->
                        val total = viewModel.laundryHistory
                            .filter {
                                it.createdAt >= monthStart &&
                                    it.kind == kind &&
                                    it.amountUnit == "元"
                            }
                            .mapNotNull(UjingUsageRecord::amount)
                            .fold(BigDecimal.ZERO, BigDecimal::add)
                        "${kind.label} ¥${total.setScale(2, RoundingMode.HALF_UP)}"
                    }
                Text(
                    kindTotals,
                    color = Color(0xFF67C2FF),
                    fontSize = 8.sp,
                    maxLines = 1,
                )
            }
            Text(
                latest?.let {
                    "${it.kind.label} · ${it.title}"
                } ?: "暂无 U净记录",
                color = Color(0xFF718BA2),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeliveryHomeModule(
    viewModel: CampusViewModel,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    val sections = expressParcelSections(viewModel.expressParcels, System.currentTimeMillis())
    val latest = sections.pending.firstOrNull()
    HomeModuleCard(
        title = "校园快递",
        badge = "${sections.pending.size} 待取",
        badgeColor = if (sections.pending.isEmpty()) Color(0xFF8FE0C5)
        else Color(0xFFFFCC66),
        onClick = onClick,
    ) {
        Column {
            Text(
                "${sections.pending.size}",
                fontSize = if (compact) 22.sp else 27.sp,
                fontFamily = FontFamily.Serif,
            )
            Text("待取快递", color = Color(0xFF9CB6CC), fontSize = 9.sp)
        }
        Column {
            if (latest != null) {
                Text(
                    latest.courier,
                    color = Color(0xFF67C2FF),
                    fontSize = 9.sp,
                )
                Text(
                    "${latest.location} · ${latest.shelfCode}",
                    color = Color(0xFFEAF6FF),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text("暂无待取通知", color = Color(0xFF718BA2), fontSize = 9.sp)
            }
            Text(
                "已完成 ${sections.completed.size}",
                color = Color(0xFF718BA2),
                fontSize = 8.sp,
            )
            if (!compact) {
                sections.pending.drop(1).firstOrNull()?.let { second ->
                    Text(
                        "${second.courier} · ${second.location} · ${second.shelfCode}",
                        color = Color(0xFF9CB6CC),
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LaundryPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
) {
    var selectedKindName by rememberSaveable { mutableStateOf(UjingUsageKind.WASH.name) }
    val selectedKind = runCatching {
        UjingUsageKind.valueOf(selectedKindName)
    }.getOrDefault(UjingUsageKind.WASH)
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val cutoff = now - 30L * 24 * 60 * 60 * 1_000
    val recent = viewModel.laundryHistory.filter { it.createdAt >= cutoff }
    val counts = UjingUsageKind.entries
        .filter { it != UjingUsageKind.OTHER }
        .associateWith { kind -> recent.count { it.kind == kind } }
    val selectedRecords = recent.filter { it.kind == selectedKind }
    val monthStart = LocalDate.now()
        .withDayOfMonth(1)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
    val monthlyAmount = selectedRecords
        .filter { it.createdAt >= monthStart && it.amountUnit == "元" }
        .mapNotNull(UjingUsageRecord::amount)
        .fold(BigDecimal.ZERO, BigDecimal::add)
    PullToRefreshBox(
        isRefreshing = viewModel.laundryBusy,
        onRefresh = {
            if (viewModel.laundryLoggedIn && !viewModel.laundryBusy) {
                viewModel.refreshLaundry()
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                CardBlock {
                    Text("U净", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (viewModel.laundryLoggedIn) {
                            "最近 30 天 · 下拉刷新"
                        } else {
                            "尚未登录 U净"
                        },
                        color = if (viewModel.laundryLoggedIn) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                    Text(
                        "只读展示洗衣、烘干和饮水记录；金额来自官方订单详情或饮水记录。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 9.sp,
                    )
                    if (!viewModel.laundryLoggedIn) {
                        Button(onClick = onAccounts) { Text("前往账户登录") }
                    }
                    if (viewModel.laundryMessage.isNotBlank()) {
                        Text(
                            viewModel.laundryMessage,
                            color = Color(0xFF67C2FF),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        UjingUsageKind.WASH,
                        UjingUsageKind.DRY,
                        UjingUsageKind.WATER,
                    ).forEach { kind ->
                        val selected = kind == selectedKind
                        val label = "${kind.label} ${counts[kind] ?: 0}"
                        if (selected) {
                            Button(
                                onClick = { selectedKindName = kind.name },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) { Text(label, fontSize = 10.sp) }
                        } else {
                            OutlinedButton(
                                onClick = { selectedKindName = kind.name },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) { Text(label, fontSize = 10.sp) }
                        }
                    }
                }
            }
            item {
                CardBlock {
                    Text(
                        "${selectedKind.label} · 本月花费",
                        color = Color(0xFF9CB6CC),
                        fontSize = 10.sp,
                    )
                    Text(
                        "¥${monthlyAmount.setScale(2, RoundingMode.HALF_UP)}",
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Serif,
                    )
                    Text(
                        "最近 30 天 ${selectedRecords.size} 条记录",
                        color = Color(0xFF67C2FF),
                        fontSize = 9.sp,
                    )
                }
            }
            viewModel.laundryOrder?.takeIf { it.running }?.let { order ->
                item(key = "active-order") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HOME_MODULE_HEIGHT),
                    ) {
                        UjingHomeModule(
                            viewModel = viewModel,
                            compact = false,
                            onClick = null,
                        )
                    }
                }
            }
            if (viewModel.laundryLoggedIn) {
                item {
                    Text(
                        "${selectedKind.label}记录",
                        color = Color(0xFF9CB6CC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (selectedRecords.isEmpty()) {
                    item {
                        CardBlock {
                            Text("最近 30 天没有${selectedKind.label}记录", fontWeight = FontWeight.SemiBold)
                            Text(
                                "完成一次洗衣后，可在这里查看设备、洗衣房、时间和状态。",
                                color = Color(0xFF9CB6CC),
                                fontSize = 10.sp,
                            )
                        }
                    }
                } else {
                    selectedRecords.forEach { order ->
                        item(key = order.id) {
                            LaundryHistoryCard(order)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LaundryHistoryCard(order: UjingUsageRecord) {
    CardBlock {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                order.title.ifBlank { "U净记录" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            )
            Text(
                "${order.kind.label} · ${order.statusText}",
                color = if (order.kind == UjingUsageKind.WATER) {
                    Color(0xFF67C2FF)
                } else {
                    Color(0xFFFFCC66)
                },
                fontSize = 10.sp,
            )
        }
        order.storeName?.let {
            Text(it, color = Color(0xFF67C2FF), fontSize = 11.sp)
        }
        Text(
            SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(order.createdAt)),
            color = Color(0xFF718BA2),
            fontSize = 10.sp,
        )
        order.amountText?.let {
            Text(it, color = Color(0xFF8FE0C5), fontSize = 10.sp)
        }
        Text(
            "记录尾号 ${order.id.drop(1).takeLast(6)}",
            color = Color(0xFF718BA2),
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun AccountPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onLogin: () -> Unit,
    onLaundryLogin: () -> Unit,
    vpnConnected: Boolean,
    onConnectVpn: () -> Unit,
    onDisconnectVpn: () -> Unit,
    onConfigureAcademic: () -> Unit,
    onLearning: () -> Unit,
    onLogoutLearning: () -> Unit,
    onClearLocalData: () -> Unit,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            CardBlock {
                Text("完美校园", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                viewModel.cardNeedsLogin -> "登录已失效，请重新连接"
                                viewModel.loggedIn -> "已连接本机账户"
                                else -> "尚未连接"
                            },
                    color = if (viewModel.loggedIn) Color(0xFF8FE0C5) else Color(0xFFFFCC80),
                    fontSize = 12.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onLogin) {
                        Text(if (viewModel.loggedIn) "重新登录" else "连接账号")
                    }
                    if (viewModel.loggedIn) {
                        OutlinedButton(onClick = viewModel::disconnect) { Text("断开") }
                    }
                }
                Text(
                    "小字说明：登录本 App 后，官方完美校园 App 可能下线。",
                    color = Color(0xFF718BA2),
                    fontSize = 10.sp,
                )
            }
        }
        item {
            CardBlock {
                Text("奇安信 VPN", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (vpnConnected) "已连接" else "未连接",
                    color = if (vpnConnected) Color(0xFF8FE0C5) else Color(0xFFFFCC80),
                    fontSize = 12.sp,
                )
                Text(
                    "连接时会自动勾选协议并登录；断开需要关闭奇安信 VPN 应用。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                if (!viewModel.accessibilityEnabled) {
                    Text(
                        "自动连接当前不可用：请先开启本 App 的无障碍服务。",
                        color = Color(0xFFFFCC80),
                        fontSize = 10.sp,
                    )
                }
                if (vpnConnected) {
                    OutlinedButton(onClick = onDisconnectVpn) { Text("断开 VPN") }
                } else {
                    Button(onClick = onConnectVpn) { Text("连接 VPN") }
                }
            }
        }
        item {
            CardBlock {
                Text("教务账号", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (viewModel.hasAcademicCredentials) {
                        "已在本机加密保存：${viewModel.academicUsername}"
                    } else {
                        "尚未保存教务账号"
                    },
                    color = if (viewModel.hasAcademicCredentials) Color(0xFF8FE0C5)
                    else Color(0xFFFFCC80),
                    fontSize = 12.sp,
                )
                Text(
                    "同步前请连接奇安信 VPN。账号用于自动填写学校登录页，密码不会写入日志。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                OutlinedButton(onClick = onConfigureAcademic) { Text("设置账号") }
            }
        }
        item {
            CardBlock {
                val snapshot = viewModel.learningSnapshot
                Text("学习通", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (snapshot == null) "尚未登录" else {
                        snapshot.displayName.takeIf(String::isNotBlank) ?: "已登录"
                    },
                    color = if (snapshot == null) Color(0xFFFFCC80) else Color(0xFF8FE0C5),
                    fontSize = 12.sp,
                )
                Text(
                    "使用独立网页会话，不保存学习通密码，也不会影响学习通官方 App 的登录。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (snapshot == null) {
                        Button(onClick = onLearning) {
                            Text("登录学习通")
                        }
                    }
                    if (snapshot != null) {
                        OutlinedButton(onClick = onLogoutLearning) {
                            Text("退出学习通")
                        }
                    }
                }
            }
        }
        item {
            CardBlock {
                Text("U净", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (viewModel.laundryLoggedIn) {
                        "已登录 ${viewModel.laundryPhoneMasked}"
                    } else {
                        "尚未登录"
                    },
                    color = if (viewModel.laundryLoggedIn) Color(0xFF8FE0C5)
                    else Color(0xFFFFCC80),
                    fontSize = 12.sp,
                )
                Text(
                    "测试功能：读取全部可访问的洗衣、烘干和饮水记录，不会下单、付款、启动或控制设备。第三方登录可能使官方 U净 App 下线。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (viewModel.laundryLoggedIn) {
                        OutlinedButton(onClick = onLaundryLogin) {
                            Text("重新登录")
                        }
                        OutlinedButton(
                            onClick = viewModel::logoutLaundry,
                            enabled = !viewModel.laundryBusy,
                        ) {
                            Text("退出 U净")
                        }
                    } else {
                        Button(onClick = onLaundryLogin) {
                            Text("登录 U净")
                        }
                    }
                }
            }
        }
        item {
            CardBlock {
                Text("本地数据", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "清空后会退出所有已保存账户，并删除课程、成绩、考试、校园卡、学习通、U净和自动化配置。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                OutlinedButton(
                    onClick = onClearLocalData,
                    enabled = !viewModel.busy && !AcademicSyncStatus.running,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("清空本地数据")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ToolboxPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccessibilitySettings: () -> Unit,
    onConfigureRoom: () -> Unit,
) {
    val context = LocalContext.current
    var pendingReminderType by remember { mutableStateOf("") }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val type = pendingReminderType
        pendingReminderType = ""
        if (!granted) {
            Toast.makeText(context, "需要通知权限才能启用提醒", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        when (type) {
            "course" -> viewModel.updateCourseReminders(true)
            "exam" -> viewModel.updateExamReminders(true)
            "learning" -> viewModel.updateLearningHomeworkReminders(true)
            "laundry" -> viewModel.updateLaundryReminder(true)
        }
    }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.READ_SMS] == true &&
            result[Manifest.permission.RECEIVE_SMS] == true
        if (granted) {
            viewModel.updateNavigationVisibility(Page.DELIVERY.name, true)
            viewModel.updateExpressFeature(true)
        } else {
            Toast.makeText(
                context,
                "需要短信读取和接收权限才能开启校园快递测试功能",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
    val exactAlarmAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    val fixedNavigationPages = setOf(Page.HOME, Page.TOOLBOX, Page.ACCOUNT)
    val initialNavigationPages = viewModel.navigationOrder
        .mapNotNull { name -> Page.entries.firstOrNull { it.name == name } }
        .filterNot(fixedNavigationPages::contains)
        .ifEmpty { Page.entries.filterNot(fixedNavigationPages::contains) }
    var navigationPages by remember(viewModel.navigationOrder) {
        mutableStateOf(initialNavigationPages)
    }
    val haptic = LocalHapticFeedback.current
    val pageListState = rememberLazyListState()
    val navigationListState = rememberLazyListState()
    var navigationOrderDirty by remember { mutableStateOf(false) }
    val navigationReorderState = rememberReorderableLazyListState(navigationListState) { from, to ->
        val fromIndex = navigationPages.indexOfFirst { it.name == from.key }
        val toIndex = navigationPages.indexOfFirst { it.name == to.key }
        if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
            navigationPages = navigationPages.toMutableList().also {
                it.add(toIndex, it.removeAt(fromIndex))
            }
            navigationOrderDirty = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(navigationReorderState.isAnyItemDragging, navigationOrderDirty) {
        if (navigationOrderDirty && !navigationReorderState.isAnyItemDragging) {
            viewModel.updateNavigationOrder(
                listOf(Page.HOME.name) +
                    navigationPages.map(Page::name) +
                    listOf(Page.TOOLBOX.name, Page.ACCOUNT.name)
            )
            navigationOrderDirty = false
        }
    }
    LazyColumn(
        state = pageListState,
        userScrollEnabled = !navigationReorderState.isAnyItemDragging,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            CardBlock {
                Text("工具箱", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "集中放置常用入口和需要手动开启的扩展功能。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 11.sp,
                )
            }
        }
        item {
            CardBlock {
                Text("便捷入口", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { openPerfectCampus(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) { Text("完美校园") }
                    OutlinedButton(
                        onClick = { openQiAnXinVpn(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) { Text("奇安信 VPN") }
                }
                OutlinedButton(
                    onClick = { openUjing(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) { Text("U净") }
                OutlinedButton(
                    onClick = onAccessibilitySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) { Text("无障碍服务设置") }
                Text(
                    "桌面小组件：长按桌面 → 小组件 → SUES 下一节课。",
                    color = Color(0xFF718BA2),
                    fontSize = 9.sp,
                )
            }
        }
        item {
            CardBlock {
                Text("导航栏与排序", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "首页固定在最上方。长按整行可调整顺序，松手后保存；开关控制是否显示，工具箱和账户固定保留。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                LazyColumn(
                    state = navigationListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    userScrollEnabled = !navigationReorderState.isAnyItemDragging,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(navigationPages, key = Page::name) { navigationPage ->
                        ReorderableItem(navigationReorderState, navigationPage.name) { isDragging ->
                            val interactionSource = remember {
                                MutableInteractionSource()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isDragging) Color(0xFF274E69)
                                        else Color(0xFF10283D)
                                    )
                                    .longPressDraggableHandle(
                                        interactionSource = interactionSource,
                                        onDragStarted = {
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        },
                                        onDragStopped = {
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove
                                            )
                                        },
                                    )
                                    .graphicsLayer {
                                        scaleX = if (isDragging) 1.015f else 1f
                                        scaleY = if (isDragging) 1.015f else 1f
                                    }
                                    .shadow(
                                        elevation = if (isDragging) 12.dp else 0.dp,
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("⋮⋮", color = Color(0xFF718BA2), fontSize = 11.sp)
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f)) {
                                    if (navigationPage == Page.DELIVERY) {
                                        Text("校园快递 · 测试", fontSize = 13.sp)
                                        Text(
                                            "只读取含学校货架号的短信，正文不保存；关闭后同时停用功能并隐藏导航。",
                                            color = Color(0xFFFFCC80),
                                            fontSize = 8.sp,
                                        )
                                    } else {
                                        Text(navigationPage.label, fontSize = 13.sp)
                                    }
                                }
                                when (navigationPage) {
                                    Page.DELIVERY -> Switch(
                                        checked = viewModel.expressFeatureEnabled &&
                                            viewModel.expressSmsPermissionGranted,
                                        onCheckedChange = { enabled ->
                                            if (!enabled) {
                                                viewModel.updateExpressFeature(false)
                                                viewModel.updateNavigationVisibility(
                                                    Page.DELIVERY.name,
                                                    false,
                                                )
                                            } else {
                                                viewModel.updateNavigationVisibility(
                                                    Page.DELIVERY.name,
                                                    true,
                                                )
                                                val hasPermissions =
                                                    ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.READ_SMS,
                                                    ) == android.content.pm.PackageManager
                                                        .PERMISSION_GRANTED &&
                                                    ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.RECEIVE_SMS,
                                                    ) == android.content.pm.PackageManager
                                                        .PERMISSION_GRANTED
                                                if (hasPermissions) {
                                                    viewModel.updateExpressFeature(true)
                                                } else {
                                                    smsPermissionLauncher.launch(
                                                        arrayOf(
                                                            Manifest.permission.READ_SMS,
                                                            Manifest.permission.RECEIVE_SMS,
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                    )
                                    else -> Switch(
                                        checked = viewModel.isNavigationVisible(navigationPage.name),
                                        onCheckedChange = {
                                            viewModel.updateNavigationVisibility(
                                                navigationPage.name,
                                                it,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (viewModel.expressMessage.isNotBlank()) {
                    Text(
                        viewModel.expressMessage,
                        color = Color(0xFF67C2FF),
                        fontSize = 9.sp,
                    )
                }
            }
        }
        item {
            CardBlock {
                Text("事项提醒", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("课程提醒", fontSize = 13.sp)
                        Text("上课前 15 分钟提醒", color = Color(0xFF9CB6CC), fontSize = 10.sp)
                    }
                    Switch(
                        checked = viewModel.courseRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                pendingReminderType = "course"
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateCourseReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = Color(0xFF24435D))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("考试提醒", fontSize = 13.sp)
                        Text(
                            "教务与学习通考试开始前 2 小时提醒",
                            color = Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.examRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                pendingReminderType = "exam"
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.updateExamReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = Color(0xFF24435D))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("学习通作业提醒", fontSize = 13.sp)
                        Text("作业截止前 2 小时提醒", color = Color(0xFF9CB6CC), fontSize = 10.sp)
                    }
                    Switch(
                        checked = viewModel.learningHomeworkRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                pendingReminderType = "learning"
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            } else {
                                viewModel.updateLearningHomeworkReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = Color(0xFF24435D))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("U净洗衣完成提醒", fontSize = 13.sp)
                        Text(
                            "订单到达预计结束时间时提醒",
                            color = Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.laundryReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                pendingReminderType = "laundry"
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            } else {
                                viewModel.updateLaundryReminder(enabled)
                            }
                        },
                    )
                }
                if (!exactAlarmAllowed) {
                    HorizontalDivider(color = Color(0xFF24435D))
                    Text(
                        "当前使用省电兼容提醒，系统可能延后触发；允许精确提醒后会更准时。",
                        color = Color(0xFFFFCC80),
                        fontSize = 10.sp,
                    )
                    OutlinedButton(
                        onClick = { openExactAlarmSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("允许精确提醒")
                    }
                }
            }
        }
        item {
            CardBlock {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("宿舍余电", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (viewModel.electricityFeatureEnabled) {
                                "已开启，首页显示余电查询入口"
                            } else {
                                "已关闭，首页不显示该功能"
                            },
                            color = if (viewModel.electricityFeatureEnabled) {
                                Color(0xFF8FE0C5)
                            } else {
                                Color(0xFF718BA2)
                            },
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.electricityFeatureEnabled,
                        onCheckedChange = viewModel::updateElectricityFeature,
                    )
                }
                Text(
                    "功能限制",
                    color = Color(0xFFFFCC80),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "只能通过 Android 无障碍服务操作完美校园的缴费页面完成查询。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                Text(
                    "必须保持完美校园正常登录；退出登录或登录失效时无法查询。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 10.sp,
                )
                Text(
                    "查询会使用官方完美校园，并可能使校园通内的校园卡会话失效，导致校园卡功能需要重新登录。",
                    color = Color(0xFFFFCC80),
                    fontSize = 10.sp,
                )
                if (viewModel.electricityFeatureEnabled) {
                    HorizontalDivider(color = Color(0xFF24435D))
                    Text(
                        if (viewModel.accessibilityEnabled) "无障碍服务已启用" else "无障碍服务未启用",
                        color = if (viewModel.accessibilityEnabled) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 10.sp,
                    )
                    Text(
                        if (viewModel.roomPath.all(String::isNotBlank)) {
                            "寝室：${viewModel.roomPath.joinToString(" / ")}"
                        } else {
                            "寝室路径尚未配置"
                        },
                        color = Color(0xFF9CB6CC),
                        fontSize = 10.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!viewModel.accessibilityEnabled) {
                            OutlinedButton(
                                onClick = onAccessibilitySettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                            ) { Text("开启无障碍") }
                        }
                        OutlinedButton(
                            onClick = onConfigureRoom,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                        ) { Text("设置寝室") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusCardPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = viewModel.busy,
        onRefresh = {
            if (viewModel.loggedIn && !viewModel.busy) viewModel.refresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                CardBlock {
                    Text("校园卡", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            viewModel.cardNeedsLogin -> "登录已失效，可继续查看上次缓存"
                            viewModel.loggedIn -> "本月余额与消费记录 · 下拉刷新"
                            else -> "尚未连接完美校园"
                        },
                        color = if (viewModel.loggedIn) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                    if (!viewModel.loggedIn) {
                        OutlinedButton(
                            onClick = onAccounts,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("前往账户页登录")
                        }
                    }
                }
            }
            item {
                CardBlock {
                    val card = viewModel.card
                    if (card == null) {
                        Text("暂无校园卡缓存", fontWeight = FontWeight.SemiBold)
                        Text(
                            "连接完美校园并下拉更新成功后，本月消费会保存在本机。",
                            color = Color(0xFF9CB6CC),
                            fontSize = 11.sp,
                        )
                    } else {
                        CardContent(card)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AcademicPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    var selectedCourse by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            currentDate = LocalDate.now()
        }
    }
    val currentWeek = AcademicRules.currentWeek(
        snapshot?.semesterStartDate,
        snapshot?.currentWeek ?: 0,
        currentDate,
    )
    val courses = snapshot?.courses.orEmpty().filter {
        AcademicRules.hasNotFinished(it.weeks, currentWeek)
    }
    PullToRefreshBox(
        isRefreshing = AcademicSyncStatus.running,
        onRefresh = {
            if (viewModel.hasAcademicCredentials && !AcademicSyncStatus.running) onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                CardBlock {
                    Text(
                        snapshot?.semester?.takeIf(String::isNotBlank) ?: "本学期课表",
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Serif,
                    )
                    if (snapshot != null) {
                        Text(
                            buildString {
                                if (currentWeek > 0) append("第 $currentWeek 周 · ")
                                append("${courses.map(CourseScheduleEntry::course).distinct().size} 门课程")
                                if (snapshot.fetchedAt > 0) {
                                    append(" · ")
                                    append(
                                        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
                                            .format(Date(snapshot.fetchedAt))
                                    )
                                }
                            },
                            color = Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                    }
                    Text(
                        if (viewModel.hasAcademicCredentials) {
                            "点击课程格查看详情；下拉刷新课表。"
                        } else {
                            "请先在账户页保存教务账号，再下拉刷新课表。"
                        },
                        color = Color(0xFF718BA2),
                        fontSize = 9.sp,
                    )
                }
            }
            if (snapshot == null) {
                item {
                    CardBlock {
                        Text("还没有课表缓存", fontWeight = FontWeight.SemiBold)
                        Text(
                            "连接奇安信 VPN 后下拉刷新，数据会保存在本机；之后断网也能查看。",
                            color = Color(0xFF9CB6CC),
                            fontSize = 12.sp,
                        )
                        if (!viewModel.hasAcademicCredentials) {
                            OutlinedButton(onClick = onAccounts) { Text("前往账户页") }
                        }
                    }
                }
            } else {
                if (courses.isEmpty()) {
                    item {
                        Text(
                            "当前及未来周次没有课程",
                            color = Color(0xFF718BA2),
                            fontSize = 12.sp,
                        )
                    }
                } else {
                    item {
                        TimetableGrid(
                            courses = courses,
                            onCourseClick = { selectedCourse = it },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    selectedCourse?.let { course ->
        CourseDetailDialog(
            course = course,
            detail = snapshot?.courseDetails?.firstOrNull {
                it.courseName.trim() == course.course.trim()
            },
            onDismiss = { selectedCourse = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradesPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    val student = snapshot?.student
    val scores = snapshot?.scores.orEmpty()
    val grouped = scores.groupBy(ScoreRecord::semester)
        .toList()
        .sortedByDescending { it.first }
    val semesterOptions = (
        listOf(snapshot?.semester.orEmpty()) +
            grouped.map { it.first }
        ).filter(String::isNotBlank).distinct()
    val currentSemester = snapshot?.semester.orEmpty()
    val hasHistoricalScores = grouped.any { it.first != currentSemester }
    var selectedSemester by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val activeSemester = selectedSemester.ifBlank {
        snapshot?.semester?.takeIf(String::isNotBlank)
            ?: semesterOptions.firstOrNull().orEmpty()
    }
    val selectedScores = scores.filter { it.semester == activeSemester }
    PullToRefreshBox(
        isRefreshing = AcademicSyncStatus.running,
        onRefresh = {
            if (viewModel.hasAcademicCredentials && !AcademicSyncStatus.running) onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item { Spacer(Modifier.height(4.dp)) }
        if (scores.isEmpty()) {
            item {
                CardBlock {
                    Text("还没有成绩缓存", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "下拉页面可单独刷新本学期及历史成绩，不会覆盖课表或考试。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 12.sp,
                    )
                    if (!viewModel.hasAcademicCredentials) {
                        OutlinedButton(onClick = onAccounts) { Text("前往账户页") }
                    }
                }
            }
        } else {
            item {
                CardBlock {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                student?.name?.ifBlank { "成绩与绩点" } ?: "成绩与绩点",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            student?.let {
                                Text(
                                    listOf(it.studentNo, it.major, it.adminClass)
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    color = Color(0xFF9CB6CC),
                                    fontSize = 10.sp,
                                )
                            }
                        }
                        Text(
                            "累计 GPA ${formatGpa(AcademicMetrics.gpa(scores))}",
                            color = Color(0xFF67C2FF),
                            fontSize = 12.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(
                            if (activeSemester == currentSemester) "本学期" else "所选学期",
                            color = Color(0xFF9CB6CC),
                            fontSize = 11.sp,
                        )
                        Text(
                            "GPA ${formatGpa(AcademicMetrics.gpa(selectedScores))}",
                            color = Color(0xFF8FE0C5),
                            fontSize = 11.sp,
                        )
                        Text(
                            "已评学分 ${formatCredit(AcademicMetrics.credits(selectedScores))}",
                            color = Color(0xFF9CB6CC),
                            fontSize = 11.sp,
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        activeSemester.ifBlank { "本学期" },
                        modifier = Modifier.weight(1f),
                        color = Color(0xFF9CB6CC),
                        fontSize = 11.sp,
                    )
                    if (hasHistoricalScores) {
                        TextButton(
                            onClick = {
                                showHistory = !showHistory
                                if (!showHistory) selectedSemester = ""
                            },
                        ) {
                            Text(if (showHistory) "收起历史" else "历史成绩", fontSize = 11.sp)
                        }
                    }
                }
            }
            if (showHistory) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        semesterOptions.forEach { semester ->
                            val active = semester == activeSemester
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (active) Color(0xFF1A3D57)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable { selectedSemester = semester }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    semester,
                                    color = if (active) Color(0xFF67C2FF) else Color(0xFF9CB6CC),
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                }
            }
            item {
                CardBlock {
                    if (selectedScores.isEmpty()) {
                        Text(
                            "$activeSemester 暂无成绩",
                            color = Color(0xFF9CB6CC),
                            fontSize = 12.sp,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                activeSemester.ifBlank { "未知学期" },
                                modifier = Modifier.weight(1f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${formatGpa(AcademicMetrics.gpa(selectedScores))} GPA",
                                color = Color(0xFF67C2FF),
                                fontSize = 11.sp,
                            )
                        }
                        selectedScores.forEachIndexed { index, score ->
                            if (index > 0) HorizontalDivider(color = Color(0xFF24435D))
                            ScoreRow(score)
                        }
                    }
                }
            }
        }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ScoreRow(score: ScoreRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(score.course, fontSize = 12.sp, maxLines = 2)
            Text(
                "${formatCredit(score.credit)} 学分 · 绩点 ${formatGpa(score.gradePoint)}",
                color = Color(0xFF718BA2),
                fontSize = 9.sp,
            )
        }
        Text(
            score.grade.ifBlank { if (score.evaluated) "—" else "待评教" },
            color = if (score.evaluated) Color(0xFFEAF6FF) else Color(0xFFFFCC80),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun formatGpa(value: Double): String =
    if (value > 0.0) String.format(Locale.CHINA, "%.3f", value) else "—"

private fun formatCredit(value: Double): String =
    if (value > 0.0) String.format(Locale.CHINA, "%.1f", value) else "0"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExamsPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val exams = viewModel.academicSnapshot?.exams.orEmpty()
        .filter { it.status != "已结束" }
        .sortedBy(ExamItem::time)
    PullToRefreshBox(
        isRefreshing = AcademicSyncStatus.running,
        onRefresh = {
            if (viewModel.hasAcademicCredentials && !AcademicSyncStatus.running) onRefresh()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item { Spacer(Modifier.height(4.dp)) }
        if (exams.isEmpty()) {
            item {
                CardBlock {
                    Text("暂无待考安排", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "下拉页面可单独刷新考试安排。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 12.sp,
                    )
                    if (!viewModel.hasAcademicCredentials) {
                        OutlinedButton(onClick = onAccounts) { Text("前往账户页") }
                    }
                }
            }
        } else {
            item {
                Text(
                    "${exams.size} 场待考",
                    color = Color(0xFF9CB6CC),
                    fontSize = 11.sp,
                )
            }
            exams.forEach { exam ->
                item {
                    CardBlock {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                exam.course.ifBlank { "未命名考试" },
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                exam.type.ifBlank { exam.status },
                                color = Color(0xFFFFCC66),
                                fontSize = 10.sp,
                            )
                        }
                        Text(exam.time, color = Color(0xFF67C2FF), fontSize = 12.sp)
                        Text(
                            exam.location,
                            color = Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LearningPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onOpen: () -> Unit,
    onAccounts: () -> Unit,
) {
    val snapshot = viewModel.learningSnapshot
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshing by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshing = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val items = snapshot?.items.orEmpty()
    val homeworks = items.filter { it.kind == LearningItemKind.HOMEWORK }
        .sortedWith(compareBy<LearningItem> { it.eventAt ?: Long.MAX_VALUE }.thenBy { it.course })
    val exams = items.filter { it.kind == LearningItemKind.EXAM }
        .sortedWith(compareBy<LearningItem> { it.eventAt ?: Long.MAX_VALUE }.thenBy { it.course })
    val signIns = items.filter { it.kind == LearningItemKind.SIGN_IN }
        .sortedWith(
            compareByDescending<LearningItem> { it.active }
                .thenBy { it.eventAt ?: Long.MAX_VALUE }
        )
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (snapshot == null) {
                refreshing = false
                onAccounts()
            } else {
                refreshing = true
                onOpen()
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                CardBlock {
                    Text(
                        snapshot?.displayName?.takeIf(String::isNotBlank) ?: "学习通",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (snapshot == null) "尚未登录学习通" else "独立网页会话已连接",
                        color = if (snapshot == null) Color(0xFFFFCC80) else Color(0xFF8FE0C5),
                        fontSize = 11.sp,
                    )
                    Text(
                        "不保存学习通密码，也不在后台自动提交登录。登录后可下拉页面更新课程、作业、考试和签到信息。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 10.sp,
                    )
                    if (snapshot == null) {
                        Button(
                            onClick = onAccounts,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("前往账户页登录")
                        }
                    }
                    snapshot?.takeIf { it.fetchedAt > 0 }?.let {
                        Text(
                            "更新于 ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(it.fetchedAt))}",
                            color = Color(0xFF718BA2),
                            fontSize = 9.sp,
                        )
                    }
                }
            }
            item {
                LearningSection(
                    title = "待交作业",
                    items = homeworks,
                    emptyText = "暂无需要处理的作业",
                )
            }
            item {
                LearningSection(
                    title = "考试",
                    items = exams,
                    emptyText = "暂无待考或待查看考试",
                )
            }
            item {
                LearningSection(
                    title = "签到",
                    items = signIns,
                    emptyText = "暂无进行中或近期签到",
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpressPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onOpenToolbox: () -> Unit,
) {
    if (!viewModel.expressFeatureEnabled || !viewModel.expressSmsPermissionGranted) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("校园快递已关闭", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenToolbox) {
                Text("前往工具箱开启")
            }
        }
        return
    }
    val sections = expressParcelSections(viewModel.expressParcels, System.currentTimeMillis())
    val pending = sections.pending
    val completed = sections.completed
    val recent = pending + completed
    var showCompleted by rememberSaveable { mutableStateOf(false) }
    PullToRefreshBox(
        isRefreshing = viewModel.expressBusy,
        onRefresh = {
            viewModel.refreshExpress()
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                CardBlock {
                    Text("校园快递 · 测试", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (recent.isEmpty()) "最近 15 天没有有效取件短信"
                        else "仅显示最近 15 天且含学校货架号的取件短信",
                        color = Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                    Text(
                        "测试功能可能受短信模板变化影响；短信正文不会保存。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 9.sp,
                    )
                    if (viewModel.expressMessage.isNotBlank()) {
                        Text(
                            viewModel.expressMessage,
                            color = Color(0xFF67C2FF),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            if (pending.isNotEmpty()) {
                item {
                    Text(
                        "${pending.size} 件待取",
                        color = Color(0xFF9CB6CC),
                        fontSize = 11.sp,
                    )
                }
            }
            pending.forEach { parcel ->
                item(key = parcel.id) {
                    ExpressParcelCard(parcel) {
                        viewModel.markExpressPicked(parcel.id)
                        showCompleted = false
                    }
                }
            }
            if (completed.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = { showCompleted = !showCompleted },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (showCompleted) {
                                "收起已完成取件（${completed.size}）"
                            } else {
                                "展开已完成取件（${completed.size}）"
                            }
                        )
                    }
                }
            }
            if (showCompleted) {
                completed.forEach { parcel ->
                    item(key = parcel.id) {
                        ExpressParcelCard(parcel, onMarkPicked = null)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ExpressParcelCard(
    parcel: ExpressParcel,
    onMarkPicked: (() -> Unit)?,
) {
    CardBlock {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    parcel.courier,
                    fontSize = 13.sp,
                    color = Color(0xFF67C2FF),
                    fontWeight = FontWeight.SemiBold,
                )
                if (parcel.source.isNotBlank() && parcel.source != parcel.courier) {
                    Text(
                        "通知来源：${parcel.source}",
                        color = Color(0xFF718BA2),
                        fontSize = 9.sp,
                    )
                }
            }
            if (parcel.picked) {
                Text("已取", color = Color(0xFF718BA2), fontSize = 10.sp)
            }
        }
        Text("货架号", color = Color(0xFF9CB6CC), fontSize = 9.sp)
        Text(
            parcel.shelfCode,
            fontSize = 24.sp,
            fontFamily = FontFamily.Serif,
            color = if (parcel.picked) Color(0xFF718BA2) else Color(0xFFEAF6FF),
        )
        Text(parcel.location, color = Color(0xFF9CB6CC), fontSize = 11.sp)
        if (parcel.deadline.isNotBlank()) {
            Text(
                "请在 ${parcel.deadline} 前取件",
                color = Color(0xFFFFCC80),
                fontSize = 10.sp,
            )
        }
        Text(
            "收到 ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(parcel.receivedAt))}",
            color = Color(0xFF718BA2),
            fontSize = 9.sp,
        )
        if (!parcel.picked && onMarkPicked != null) {
            Button(onClick = onMarkPicked) { Text("标记已取") }
        }
    }
}

@Composable
private fun LearningSection(
    title: String,
    items: List<LearningItem>,
    emptyText: String,
) {
    CardBlock {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (items.isNotEmpty()) {
                Text("${items.size} 项", color = Color(0xFF67C2FF), fontSize = 10.sp)
            }
        }
        if (items.isEmpty()) {
            Text(emptyText, color = Color(0xFF718BA2), fontSize = 11.sp)
        } else {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = Color(0xFF24435D))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                when {
                                    item.active && item.kind == LearningItemKind.SIGN_IN ->
                                        Color(0xFFFFCC66)
                                    item.active -> Color(0xFF67C2FF)
                                    else -> Color(0xFF718BA2)
                                }
                            ),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(item.title.ifBlank { item.kind.label }, fontSize = 13.sp)
                        Text(
                            listOf(item.course, item.status).filter(String::isNotBlank)
                                .joinToString(" · "),
                            color = if (item.active) Color(0xFF8FE0C5) else Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                        if (item.detail.isNotBlank()) {
                            Text(
                                item.detail,
                                color = Color(0xFF718BA2),
                                fontSize = 9.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class TimetableBlock(
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val entries: List<CourseScheduleEntry>,
)

@Composable
private fun CourseDetailDialog(
    course: CourseScheduleEntry,
    detail: CourseCatalogEntry?,
    onDismiss: () -> Unit,
) {
    val classTime = ClassTimeTable.forPeriods(course.periods, course.room)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(course.course) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailLine("教师", course.teacher.ifBlank { "未提供" })
                DetailLine("教室", course.room.ifBlank { "未提供" })
                DetailLine("节次", course.periods.ifBlank { "未提供" })
                DetailLine("周次", course.weeks.ifBlank { "未提供" })
                DetailLine(
                    "时间",
                    listOf(course.weekday, classTime?.let { "${it.start}–${it.end}" })
                        .filterNotNull()
                        .joinToString(" · ")
                        .ifBlank { "未提供" },
                )
                if (detail != null) {
                    HorizontalDivider(color = Color(0xFF24435D))
                    detail.courseCode.takeIf(String::isNotBlank)?.let {
                        DetailLine("课程代码", it)
                    }
                    detail.courseType.takeIf(String::isNotBlank)?.let {
                        DetailLine("课程类型", it)
                    }
                    detail.examMode.takeIf(String::isNotBlank)?.let {
                        DetailLine("考核方式", it)
                    }
                    detail.openDepartment.takeIf(String::isNotBlank)?.let {
                        DetailLine("开课部门", it)
                    }
                    detail.teachingFormat.takeIf(String::isNotBlank)?.let {
                        DetailLine("教学形式", it)
                    }
                    if (detail.credits > 0.0) {
                        DetailLine("学分", formatCourseNumber(detail.credits))
                    }
                    detail.totalHours?.let { DetailLine("总学时", formatCourseNumber(it)) }
                    detail.teachingWeeks?.let { DetailLine("教学周数", "$it") }
                    val components = listOf(
                        "理论" to detail.theoryHours,
                        "实践" to detail.practiceHours,
                        "集中实践" to detail.focusedPracticeHours,
                        "分散实践" to detail.dispersedPracticeHours,
                        "考核" to detail.testHours,
                        "实验" to detail.experimentHours,
                        "上机" to detail.machineHours,
                        "设计" to detail.designHours,
                        "课外" to detail.extraHours,
                    ).filter { (_, value) -> value != null && value > 0.0 }
                    if (components.isNotEmpty()) {
                        HorizontalDivider(color = Color(0xFF24435D))
                        Text("学时构成", color = Color(0xFF67C2FF), fontSize = 11.sp)
                        components.forEach { (label, value) ->
                            DetailLine("${label}学时", formatCourseNumber(value!!))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.width(76.dp), color = Color(0xFF9CB6CC), fontSize = 11.sp)
        Text(value, modifier = Modifier.weight(1f), fontSize = 11.sp)
    }
}

private fun formatCourseNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

@Composable
private fun TimetableGrid(
    courses: List<CourseScheduleEntry>,
    onCourseClick: (CourseScheduleEntry) -> Unit,
) {
    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
    val rowHeight = 50.dp
    val headerHeight = 34.dp
    val lineColor = Color(0xFF24435D)
    val scroll = rememberScrollState()
    val blocks = courses.mapNotNull { entry ->
        val day = weekdayOrder(entry.weekday).takeIf { it in 0..6 } ?: return@mapNotNull null
        val span = AcademicRules.periodSpan(entry.periods) ?: return@mapNotNull null
        TimetableBlock(day, span.first, span.last, listOf(entry))
    }.groupBy { Triple(it.day, it.startPeriod, it.endPeriod) }
        .map { (key, grouped) ->
            TimetableBlock(key.first, key.second, key.third, grouped.flatMap { it.entries })
        }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val periodWidth = 34.dp
        val dayWidth = (maxWidth - periodWidth) / 7f
        val tableWidth = periodWidth + dayWidth * 7f
        val tableHeight = headerHeight + rowHeight * 15f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll),
        ) {
            Box(Modifier.width(tableWidth).height(tableHeight)) {
            Box(
                modifier = Modifier
                    .width(periodWidth)
                    .height(headerHeight)
                    .background(Color(0xFF17324A))
                    .border(0.5.dp, lineColor),
                contentAlignment = Alignment.Center,
            ) {
                Text("节次", fontSize = 9.sp, color = Color(0xFF9CB6CC))
            }
            weekdays.forEachIndexed { index, day ->
                Box(
                    modifier = Modifier
                        .offset(x = periodWidth + dayWidth * index.toFloat())
                        .width(dayWidth)
                        .height(headerHeight)
                        .background(Color(0xFF17324A))
                        .border(0.5.dp, lineColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("周$day", fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            repeat(15) { index ->
                val period = index + 1
                val y = headerHeight + rowHeight * index.toFloat()
                Box(
                    modifier = Modifier
                        .offset(y = y)
                        .width(periodWidth)
                        .height(rowHeight)
                        .border(0.5.dp, lineColor)
                        .padding(1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$period", fontSize = 9.sp, fontWeight = FontWeight.Medium)
                        periodStartLabel(period)?.let {
                            Text(it, fontSize = 6.sp, color = Color(0xFF718BA2))
                        }
                    }
                }
                weekdays.indices.forEach { day ->
                    Box(
                        modifier = Modifier
                            .offset(
                                x = periodWidth + dayWidth * day.toFloat(),
                                y = y,
                            )
                            .width(dayWidth)
                            .height(rowHeight)
                            .border(0.5.dp, lineColor),
                    )
                }
            }
            // shortcut: identical period ranges are merged; partially overlapping rare slots may layer.
            blocks.forEach { block ->
                val blockHeight = rowHeight * (block.endPeriod - block.startPeriod + 1) - 3.dp
                val color = courseColor(block.entries.first().course)
                val courseText = block.entries.map(CourseScheduleEntry::course).distinct()
                    .joinToString(" / ")
                val roomText = block.entries.map(CourseScheduleEntry::room)
                    .filter(String::isNotBlank).distinct().joinToString(" / ")
                val timeText = block.entries.firstOrNull()?.let { entry ->
                    ClassTimeTable.forPeriods(entry.periods, entry.room)?.let {
                        "${it.start}\n${it.end}"
                    }
                }.orEmpty()
                Box(
                    modifier = Modifier
                        .offset(
                            x = periodWidth + dayWidth * block.day.toFloat() + 1.5.dp,
                            y = headerHeight + rowHeight * (block.startPeriod - 1).toFloat() + 1.5.dp,
                        )
                        .width(dayWidth - 3.dp)
                        .height(blockHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.28f))
                        .border(1.dp, color.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .clickable { block.entries.firstOrNull()?.let(onCourseClick) }
                        .padding(2.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Top,
                    ) {
                        Text(
                            courseText,
                            fontSize = 7.sp,
                            lineHeight = 8.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (timeText.isNotBlank()) {
                            Text(
                                timeText,
                                fontSize = 6.sp,
                                color = Color(0xFF8FB0C8),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            roomText,
                            fontSize = 6.sp,
                            color = Color(0xFFB7CADB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            }
        }
    }
}

private fun periodStartLabel(period: Int): String? = when (period) {
    1 -> "08:15"
    3 -> "09:55"
    6 -> "13:20"
    8 -> "15:00"
    10 -> "16:35"
    12 -> "18:10"
    14 -> "19:35"
    15 -> "20:20"
    else -> null
}

private fun courseColor(course: String): Color {
    val colors = listOf(
        Color(0xFF67C2FF),
        Color(0xFF8FE0C5),
        Color(0xFFFFCC66),
        Color(0xFFCFA7FF),
        Color(0xFFFF9F91),
    )
    return colors[(course.hashCode() and Int.MAX_VALUE) % colors.size]
}

@Composable
private fun NextClassHomeModule(
    snapshot: AcademicSnapshot?,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = LocalDateTime.now()
        }
    }
    val next = AcademicSchedule.nextCourse(snapshot, now)
    HomeModuleCard(
        title = "下一节课",
        badge = next?.let {
            remainingTimeLabel(
                it.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                now,
            )
        } ?: "近期",
        badgeColor = Color(0xFFFFCC66),
        onClick = onClick,
    ) {
        when {
            snapshot == null -> Text("同步课表后显示下一节课", fontSize = 11.sp)
            next == null -> Text(
                "近期没有课程安排",
                fontSize = 16.sp,
                fontFamily = FontFamily.Serif,
            )
            else -> {
                Text(
                    next.entry.course,
                    fontSize = if (compact) 16.sp else 18.sp,
                    fontFamily = FontFamily.Serif,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        "${snapshot.semester} · 第 ${
                            AcademicRules.currentWeek(
                                snapshot.semesterStartDate,
                                snapshot.currentWeek,
                                now.toLocalDate(),
                            )
                        } 周",
                        color = Color(0xFF718BA2),
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val classTime = ClassTimeTable.forPeriods(next.entry.periods, next.entry.room)
                Text(
                    listOfNotNull(
                        relativeDateLabel(next.date, now.toLocalDate()),
                        classTime?.let { "${it.start}–${it.end}" },
                        next.entry.periods,
                    ).joinToString(" · "),
                    color = Color(0xFF67C2FF),
                    fontSize = 9.sp,
                )
                Text(
                    listOf(next.entry.room, next.entry.teacher)
                        .filter(String::isNotBlank)
                        .joinToString(" · "),
                    color = Color(0xFF9CB6CC),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ExamHomeModule(
    snapshot: AcademicSnapshot?,
    compact: Boolean,
    onClick: (() -> Unit)?,
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = LocalDateTime.now()
        }
    }
    val exams = snapshot?.exams.orEmpty()
        .asSequence()
        .filter { it.status != "已结束" }
        .mapNotNull(AcademicSchedule::examOccurrence)
        .filter { it.startsAt >= now }
        .sortedBy { it.startsAt }
        .toList()
    val next = exams.firstOrNull()
    HomeModuleCard(
        title = "考试安排",
        badge = "${exams.size} 场待考",
        badgeColor = Color(0xFFFFCC66),
        onClick = onClick,
    ) {
        if (next == null) {
            Text("暂无待考考试", fontSize = 11.sp)
            Text(
                "同步教务考试后显示最近安排",
                color = Color(0xFF718BA2),
                fontSize = 9.sp,
            )
            return@HomeModuleCard
        }
        Text(
            next.entry.course.ifBlank { "考试" },
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compact) 14.sp else 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOf(
                SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(
                    Date(next.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                ),
                remainingTimeLabel(
                    next.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    now,
                ),
            ).joinToString(" · "),
            color = Color(0xFF67C2FF),
            fontSize = 10.sp,
        )
        Text(
            listOf(next.entry.location, next.entry.type)
                .filter(String::isNotBlank)
                .joinToString(" · "),
            color = Color(0xFF9CB6CC),
            fontSize = 9.sp,
        )
        if (!compact) {
            exams.getOrNull(1)?.let { second ->
                Text(
                    "下一场：${second.entry.course} · ${
                        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(
                            Date(
                                second.startsAt.atZone(ZoneId.systemDefault())
                                    .toInstant()
                                    .toEpochMilli()
                            )
                        )
                    }",
                    color = Color(0xFF9CB6CC),
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun relativeDateLabel(date: LocalDate, today: LocalDate): String = when {
    date == today -> "今天"
    date == today.plusDays(1) -> "明天"
    else -> {
        val weekday = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[
            date.dayOfWeek.value - 1
        ]
        "$weekday ${date.monthValue}-${date.dayOfMonth}"
    }
}

private fun remainingTimeLabel(eventAt: Long?, now: LocalDateTime): String {
    if (eventAt == null || eventAt <= 0L) return "时间待确认"
    val target = java.time.Instant.ofEpochMilli(eventAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDateTime()
    val minutes = Duration.between(now, target).toMinutes()
    if (minutes <= 0) return "已到期"
    val days = minutes / (24 * 60)
    val hours = minutes % (24 * 60) / 60
    val remainingMinutes = minutes % 60
    return when {
        days > 0 -> "剩余 ${days}天${hours}小时"
        hours > 0 -> "剩余 ${hours}小时${remainingMinutes}分钟"
        else -> "剩余 ${remainingMinutes}分钟"
    }
}

@Composable
private fun AcademicCredentialDialog(
    initialUsername: String,
    hasSavedCredentials: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("教务账号") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "账号和密码仅加密保存在本机，用于自动填写学校教务登录页。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 11.sp,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.trim() },
                    label = { Text("学号或账号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (hasSavedCredentials) "新密码" else "密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank(),
            ) { Text("加密保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun weekdayOrder(value: String): Int =
    listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日", "星期天")
        .indexOf(value)
        .let { if (it < 0) 99 else it }

@Composable
private fun SideNavigation(
    selected: Page,
    pages: List<Page>,
    onSelect: (Page) -> Unit,
) {
    val homePage = pages.firstOrNull { it == Page.HOME }
    Column(
        modifier = Modifier
            .width(108.dp)
            .fillMaxHeight()
            .background(Color(0xFF0B1725))
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Text(
            "SUES",
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFEAF6FF),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "校园速查",
            color = Color(0xFF718BA2),
            fontSize = 8.sp,
        )
        Text(
            "首页固定 · 排序在工具箱",
            color = Color(0xFF718BA2),
            fontSize = 7.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (homePage != null) {
            val active = selected == homePage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Color(0xFF1A3D57) else Color.Transparent)
                    .clickable { onSelect(homePage) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    homePage.label,
                    color = if (active) Color(0xFF67C2FF) else Color(0xFFB7CADB),
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            pages.filterNot {
                it == Page.HOME || it == Page.TOOLBOX || it == Page.ACCOUNT
            }.forEach { page ->
                item(key = page.name) {
                    val active = page == selected
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) Color(0xFF1A3D57) else Color.Transparent
                            )
                            .clickable { onSelect(page) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            page.label,
                            color = if (active) Color(0xFF67C2FF) else Color(0xFFB7CADB),
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        pages.filter { it == Page.TOOLBOX || it == Page.ACCOUNT }.forEach { page ->
            val active = page == selected
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Color(0xFF1A3D57) else Color.Transparent)
                    .clickable { onSelect(page) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    page.label,
                    color = if (active) Color(0xFF67C2FF) else Color(0xFFB7CADB),
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun CardContent(card: CampusCard) {
    Text(
        card.balance.setScale(2, RoundingMode.HALF_UP).toPlainString(),
        fontSize = 42.sp,
        fontFamily = FontFamily.Serif,
    )
    Text("校园卡余额 · 元", color = Color(0xFF9CB6CC), fontSize = 12.sp)
    card.cardNumber?.let { Text("卡号  ${maskCardNumber(it)}", fontSize = 12.sp) }
    Text(
        "更新时间  ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(card.fetchedAt))}",
        fontSize = 10.sp,
        color = Color(0xFF718BA2),
    )
    HorizontalDivider(color = Color(0xFF24435D))
    Text("本月交易", fontWeight = FontWeight.Medium)
    if (card.transactions.isEmpty()) {
        Text("没有读取到消费记录", color = Color(0xFF9CB6CC), fontSize = 12.sp)
        return
    }
    Text("共 ${card.transactions.size} 笔", color = Color(0xFF718BA2), fontSize = 10.sp)
    TransactionCategory.entries.forEach { category ->
        val items = card.transactions.filter { it.category == category }
        if (items.isNotEmpty()) {
            val total = items.mapNotNull { it.amount }.fold(BigDecimal.ZERO, BigDecimal::add)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${category.label}  ${items.size} 笔", fontSize = 12.sp)
                Text(
                    "${formatSigned(total)} 元",
                    color = if (total.signum() >= 0) Color(0xFF8FE0C5) else Color(0xFFFFCC66),
                    fontSize = 12.sp,
                )
            }
        }
    }
    HorizontalDivider(color = Color(0xFF24435D))
    Text("全部明细", fontWeight = FontWeight.Medium, fontSize = 12.sp)
    card.transactions.forEach { transaction ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(transaction.place, fontSize = 12.sp)
                Text(
                    "${transaction.time} · ${transaction.category.label} · ${if (transaction.isExpense) "支出" else "入账"}",
                    color = Color(0xFF718BA2),
                    fontSize = 10.sp,
                )
            }
            Text(
                transaction.amount?.let { "${formatSigned(it)} 元" } ?: "金额未识别",
                color = if (transaction.isExpense) Color(0xFFB7CADB) else Color(0xFF8FE0C5),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun HomeModulePickerDialog(
    current: List<HomeModuleConfig>,
    electricityAvailable: Boolean,
    deliveryAvailable: Boolean,
    onDismiss: () -> Unit,
    onAdd: (HomeModuleConfig) -> Unit,
) {
    val selectedVariants = current.map(HomeModuleConfig::key).toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加首页模块") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                HomeModuleCategory.entries.forEach { category ->
                    Text(
                        category.label,
                        color = Color(0xFF67C2FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        HomeModule.entries.filter { it.category() == category }
                            .forEach { module ->
                                HomeModuleSize.entries.forEach { size ->
                                    val config = HomeModuleConfig(module, size)
                                    item(key = config.key) {
                                        HomeModuleThumbnail(
                                            config = config,
                                            added = config.key in selectedVariants,
                                            available = module.isAvailable(
                                                electricityEnabled = electricityAvailable,
                                                deliveryEnabled = deliveryAvailable,
                                            ),
                                            onAdd = { onAdd(config) },
                                        )
                                    }
                                }
                            }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )
}

@Composable
private fun HomeModuleThumbnail(
    config: HomeModuleConfig,
    added: Boolean,
    available: Boolean,
    onAdd: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D1B2A)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(154.dp)
            .then(
                if (available && !added) Modifier.clickable(onClick = onAdd)
                else Modifier
            ),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "${config.module.label} · ${config.size.label}组件",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                "${config.module.description()}\n${
                    if (config.size == HomeModuleSize.HALF) "仅显示核心指标"
                    else "扩展显示第二层数据"
                }",
                color = Color(0xFF718BA2),
                fontSize = 8.sp,
                minLines = 2,
                maxLines = 2,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF17324A))
                    .padding(7.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(
                        if (config.size == HomeModuleSize.HALF) 0.58f else 1f
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.68f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF67C2FF))
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.9f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF355873))
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.5f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF355873))
                    )
                }
            }
            when {
                !available -> Text(
                    "需在工具箱开启",
                    color = Color(0xFFFFCC80),
                    fontSize = 8.sp,
                )
                added -> Text(
                    "已添加",
                    color = Color(0xFF8FE0C5),
                    fontSize = 8.sp,
                )
                else -> Text(
                    "点击添加",
                    color = Color(0xFF67C2FF),
                    fontSize = 8.sp,
                )
            }
        }
    }
}

@Composable
private fun RoomConfigDialog(
    current: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val labels = ElectricityAutomationStore.roomPathLabels
    var values by remember {
        mutableStateOf(List(labels.size) { current.getOrElse(it) { "" } })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置寝室路径") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "按完美校园缴费页中的实际选项填写，保存后每次自动查询都会复用。",
                    color = Color(0xFF9CB6CC),
                    fontSize = 11.sp,
                )
                labels.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values[index],
                        onValueChange = { changed ->
                            values = values.toMutableList().also { it[index] = changed.trim() }
                        },
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(values) },
                enabled = values.all(String::isNotBlank),
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun LoginDialog(viewModel: CampusViewModel, onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("连接完美校园") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(20) },
                    label = { Text("手机号") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码（可选）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(8) },
                    label = { Text("短信验证码") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "完美校园只允许一个有效会话，登录本 App 可能使官方 App 下线。",
                    color = Color(0xFFFFCC80),
                    fontSize = 11.sp,
                )
                if (viewModel.message.isNotBlank()) {
                    Text(viewModel.message, color = Color(0xFFFFCC80), fontSize = 11.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendCode(phone) },
                        enabled = !viewModel.busy && phone.length >= 5,
                    ) { Text("发送验证码") }
                    Button(
                        onClick = {
                            if (code.isNotBlank()) viewModel.loginWithSms(phone, code)
                            else viewModel.loginWithPassword(phone, password)
                        },
                        enabled = !viewModel.busy && phone.length >= 5 &&
                            (code.length >= 4 || password.isNotEmpty()),
                    ) { Text(if (viewModel.busy) "连接中…" else "登录") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun LaundryLoginDialog(viewModel: CampusViewModel, onDismiss: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录 U净") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "使用 U净账号短信登录。JWT 仅加密保存在本机，不保存密码。登录可能使官方 U净 App 下线。",
                    color = Color(0xFFFFCC80),
                    fontSize = 11.sp,
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(20) },
                    label = { Text("手机号") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(8) },
                    label = { Text("短信验证码") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (viewModel.laundryMessage.isNotBlank()) {
                    Text(
                        viewModel.laundryMessage,
                        color = if (viewModel.laundryMessage.contains("已发送")) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendLaundryCode(phone) },
                        enabled = !viewModel.laundryBusy && phone.length >= 6,
                    ) { Text(if (viewModel.laundryCodeSent) "重新发送" else "发送验证码") }
                    Button(
                        onClick = { viewModel.loginLaundry(phone, code) },
                        enabled = !viewModel.laundryBusy && phone.length >= 6 && code.length >= 4,
                    ) { Text(if (viewModel.laundryBusy) "连接中…" else "登录") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun CardBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

private fun formatSigned(value: BigDecimal): String =
    (if (value.signum() > 0) "+" else "") +
        value.setScale(2, RoundingMode.HALF_UP).toPlainString()

private fun maskCardNumber(value: String): String =
    if (value.length <= 4) value else "**** ${value.takeLast(4)}"

private fun openAccessibilitySettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun openQiAnXinVpn(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("com.legendsec.sslvpn")
    if (launch != null) context.startActivity(launch)
    else Toast.makeText(context, "未安装奇安信 VPN", Toast.LENGTH_SHORT).show()
}

private fun openPerfectCampus(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("com.newcapec.mobile.ncp")
    if (launch != null) context.startActivity(launch)
    else Toast.makeText(context, "未安装完美校园", Toast.LENGTH_SHORT).show()
}

private fun openUjing(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("com.midea.vm.washer")
        ?: runCatching {
            Intent(Intent.ACTION_VIEW, Uri.parse("ujing://index")).apply {
                setPackage("com.midea.vm.washer")
            }
        }.getOrNull()
    if (launch != null) {
        context.startActivity(launch)
    } else {
        Toast.makeText(context, "未安装 U净", Toast.LENGTH_SHORT).show()
    }
}

private fun formatLaundryCountdown(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3_600
    val minutes = safe % 3_600 / 60
    val remainingSeconds = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.CHINA, hours, minutes, remainingSeconds)
    } else {
        "%02d:%02d".format(Locale.CHINA, minutes, remainingSeconds)
    }
}

private fun openExactAlarmSettings(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "系统未提供精确提醒设置", Toast.LENGTH_SHORT).show()
        }
}
