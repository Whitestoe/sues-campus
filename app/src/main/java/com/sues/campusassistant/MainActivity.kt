package com.sues.campusassistant

import android.Manifest
import android.app.AlarmManager
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.sues.campusassistant.data.HomeModule
import com.sues.campusassistant.data.VpnStatus
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CourseCatalogEntry
import com.sues.campusassistant.model.CourseScheduleEntry
import com.sues.campusassistant.model.ExamItem
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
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

private enum class Page(val label: String) {
    HOME("首页"),
    CAMPUS_CARD("校园卡"),
    ACADEMIC("课表"),
    GRADES("成绩"),
    EXAMS("考试"),
    DELIVERY("快递"),
    LEARNING("学习通"),
    CAMPUS_RUN("校园跑"),
    TOOLBOX("工具箱"),
    ACCOUNT("账户"),
}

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
    var roomConfigVisible by remember { mutableStateOf(false) }
    var layoutVisible by remember { mutableStateOf(false) }
    var academicConfigVisible by remember { mutableStateOf(false) }
    var clearDataConfirmVisible by remember { mutableStateOf(false) }
    var vpnAccessibilityPromptVisible by remember { mutableStateOf(false) }
    var pendingVpnMode by remember { mutableStateOf<AcademicSyncMode?>(null) }
    val page = Page.entries.firstOrNull { it.name == pageName } ?: Page.HOME
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var vpnConnected by remember { mutableStateOf(VpnStatus.isConnected(context)) }

    BackHandler(enabled = navigationVisible) {
        navigationVisible = false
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
                    if (page == Page.HOME) {
                        TextButton(onClick = { layoutVisible = true }) {
                            Text("布局", fontSize = 11.sp)
                        }
                    }
                    if (AcademicSyncStatus.running || viewModel.busy) {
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
                    Page.CAMPUS_RUN -> ComingSoonPage(
                        title = "校园跑",
                        description = "校园跑次数和有效记录接口接入后将在这里显示。",
                        modifier = Modifier.fillMaxSize(),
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
                SideNavigation(page) {
                    pageName = it.name
                    navigationVisible = false
                }
            }
        }
    }

    if (loginVisible) {
        LoginDialog(viewModel) { loginVisible = false }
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
                    "将删除完美校园、教务、学习通、VPN 自动化配置、寝室路径、首页布局、课程、成绩、考试、学习通缓存及网页登录状态。不会卸载 App，也不会主动断开当前 VPN。"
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
    if (layoutVisible) {
        HomeLayoutDialog(
            current = viewModel.homeModules,
            electricityAvailable = viewModel.electricityFeatureEnabled,
            onDismiss = { layoutVisible = false },
            onSave = {
                viewModel.updateHomeModules(it)
                layoutVisible = false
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomePage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onNavigate: (Page) -> Unit,
    onConfigureRoom: () -> Unit,
    onAccessibilitySettings: () -> Unit,
) {
    val context = LocalContext.current
    var accessibilityPromptVisible by remember { mutableStateOf(false) }
    val modules = viewModel.homeModules.filter {
        it != HomeModule.ELECTRICITY || viewModel.electricityFeatureEnabled
    }
    PullToRefreshBox(
        isRefreshing = viewModel.busy || AcademicSyncStatus.running,
        onRefresh = {
            if (!AcademicSyncStatus.running) {
                if (viewModel.loggedIn) viewModel.refresh()
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (viewModel.message.isNotBlank()) {
                item {
                    Text(
                        viewModel.message,
                        color = if (viewModel.message.contains("已更新")) Color(0xFF8FE0C5)
                        else Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                }
            }
            modules.forEach { module ->
                item(key = module.name) {
                    when (module) {
                        HomeModule.NEXT_CLASS -> NextClassCard(
                            snapshot = viewModel.academicSnapshot,
                            onClick = { onNavigate(Page.ACADEMIC) },
                        )
                        HomeModule.CAMPUS_CARD -> CampusCardHomeModule(
                            viewModel = viewModel,
                            onClick = { onNavigate(Page.CAMPUS_CARD) },
                        )
                        HomeModule.LEARNING -> LearningHomeModule(
                            viewModel = viewModel,
                            onClick = { onNavigate(Page.LEARNING) },
                        )
                        HomeModule.EXAM -> ExamHomeCard(
                            snapshot = viewModel.academicSnapshot,
                            onClick = { onNavigate(Page.EXAMS) },
                        )
                        HomeModule.ELECTRICITY -> ElectricityHomeModule(
                            viewModel = viewModel,
                            onConfigureRoom = onConfigureRoom,
                            onAccessibilityPrompt = { accessibilityPromptVisible = true },
                        )
                        HomeModule.GRADES -> GradesHomeModule(
                            viewModel = viewModel,
                            onClick = { onNavigate(Page.GRADES) },
                        )
                    }
                }
            }
            if (viewModel.electricityFeatureEnabled && viewModel.automationStatus.isNotBlank()) {
                item {
                    Text(
                        viewModel.automationStatus,
                        color = Color(0xFF8FE0C5),
                        fontSize = 9.sp,
                        maxLines = 2,
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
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

@Composable
private fun CampusCardHomeModule(
    viewModel: CampusViewModel,
    onClick: () -> Unit,
) {
    DashboardCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("校园卡", fontSize = 11.sp, color = Color(0xFF9CB6CC))
            Spacer(Modifier.weight(1f))
            if (viewModel.busy) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
            }
        }
        Text(
            viewModel.card?.balance?.setScale(2, RoundingMode.HALF_UP)?.toPlainString() ?: "—",
            fontSize = 24.sp,
            fontFamily = FontFamily.Serif,
        )
        Text(
            "本月 ${viewModel.card?.transactions?.size ?: 0} 笔 · 点击查看全部分类与明细",
            color = if (viewModel.cardNeedsLogin) Color(0xFFFFCC80) else Color(0xFF67C2FF),
            fontSize = 9.sp,
        )
        viewModel.card?.transactions?.firstOrNull()?.let { latest ->
            Text(
                "最近  ${latest.place} · ${latest.amount?.let(::formatSigned) ?: "金额未识别"} 元",
                color = Color(0xFF9CB6CC),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ElectricityHomeModule(
    viewModel: CampusViewModel,
    onConfigureRoom: () -> Unit,
    onAccessibilityPrompt: () -> Unit,
) {
    val context = LocalContext.current
    DashboardCard {
        Text("宿舍余电", fontSize = 11.sp, color = Color(0xFF9CB6CC))
        Text(
            viewModel.electricityReading?.remaining ?: "—",
            fontSize = 24.sp,
            fontFamily = FontFamily.Serif,
        )
        Text(
            viewModel.electricityReading?.roomName ?: "尚未查询",
            color = Color(0xFF718BA2),
            fontSize = 9.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    when {
                        !viewModel.roomPath.all(String::isNotBlank) -> onConfigureRoom()
                        !viewModel.accessibilityEnabled -> onAccessibilityPrompt()
                        !viewModel.startElectricityAutomation() ->
                            Toast.makeText(context, "自动查询服务尚未就绪", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) { Text("查询余电", fontSize = 10.sp) }
            OutlinedButton(
                onClick = {
                    when {
                        !viewModel.roomPath.all(String::isNotBlank) -> onConfigureRoom()
                        !viewModel.accessibilityEnabled -> onAccessibilityPrompt()
                        !viewModel.startElectricityRecharge() ->
                            Toast.makeText(context, "自动充值服务尚未就绪", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) { Text("充值", fontSize = 10.sp) }
        }
    }
}

@Composable
private fun LearningHomeModule(
    viewModel: CampusViewModel,
    onClick: () -> Unit,
) {
    val items = viewModel.learningSnapshot?.items.orEmpty()
    val pending = items.count { it.kind == LearningItemKind.HOMEWORK && it.active }
    val signIns = items.count { it.kind == LearningItemKind.SIGN_IN && it.active }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = LocalDateTime.now()
        }
    }
    val nextHomework = items.filter { it.kind == LearningItemKind.HOMEWORK && it.active }
        .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
    val nextSignIn = items.filter { it.kind == LearningItemKind.SIGN_IN && it.active }
        .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
    val nextEvent = listOfNotNull(nextHomework, nextSignIn)
        .minByOrNull { it.eventAt ?: Long.MAX_VALUE }
    DashboardCard(modifier = Modifier.clickable(onClick = onClick)) {
        Text("学习通", fontSize = 11.sp, color = Color(0xFF9CB6CC))
        Text(
            "作业 $pending · 签到 $signIns",
            fontSize = 14.sp,
            fontFamily = FontFamily.Serif,
        )
        if (nextEvent != null) {
            Text(
                "${nextEvent.course} · ${nextEvent.title}",
                color = Color(0xFF67C2FF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 9.sp,
            )
            Text(
                remainingTimeLabel(nextEvent.eventAt, now),
                color = Color(0xFFFFCC66),
                fontSize = 9.sp,
            )
        } else {
            Text("暂无待交作业或进行中签到", color = Color(0xFF718BA2), fontSize = 9.sp)
        }
    }
}

@Composable
private fun GradesHomeModule(
    viewModel: CampusViewModel,
    onClick: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    val currentSemester = snapshot?.semester.orEmpty()
    val scores = snapshot?.scores.orEmpty().filter { it.semester == currentSemester }
    DashboardCard(modifier = Modifier.clickable(onClick = onClick)) {
        Text("成绩", fontSize = 11.sp, color = Color(0xFF9CB6CC))
        Text(
            "本学期 GPA ${formatGpa(AcademicMetrics.gpa(scores))}",
            fontSize = 16.sp,
            fontFamily = FontFamily.Serif,
        )
        Text(
            "${scores.size} 门已评课程 · ${formatCredit(AcademicMetrics.credits(scores))} 学分",
            color = Color(0xFF67C2FF),
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun AccountPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onLogin: () -> Unit,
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
                Text("本地数据", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "清空后会退出所有已保存账户，并删除课程、成绩、考试、校园卡、学习通和自动化配置。",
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
        }
    }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.READ_SMS] == true &&
            result[Manifest.permission.RECEIVE_SMS] == true
        if (granted) {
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
                Text("课程与事项提醒", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
                Text("测试功能", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("校园快递", fontSize = 13.sp)
                        Text(
                            if (viewModel.expressFeatureEnabled) {
                                "已开启，仅显示含学校取件码的短信"
                            } else {
                                "默认关闭，需要短信权限"
                            },
                            color = Color(0xFF9CB6CC),
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.expressFeatureEnabled &&
                            viewModel.expressSmsPermissionGranted,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.updateExpressFeature(false)
                            } else {
                                val hasPermissions =
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.READ_SMS,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECEIVE_SMS,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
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
                }
                Text(
                    "测试功能：短信只在本机解析，不保存短信正文；识别规则可能随通知模板变化。",
                    color = Color(0xFFFFCC80),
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
    val context = LocalContext.current
    val parcels = viewModel.expressParcels.sortedWith(
        compareBy<ExpressParcel> { it.picked }
            .thenByDescending { it.receivedAt }
    )
    PullToRefreshBox(
        isRefreshing = viewModel.expressBusy,
        onRefresh = {
            if (viewModel.expressFeatureEnabled && viewModel.expressSmsPermissionGranted) {
                viewModel.refreshExpress()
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
                    Text("校园快递 · 测试", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            !viewModel.expressFeatureEnabled -> "功能未开启，请先在工具箱开启"
                            !viewModel.expressSmsPermissionGranted -> "短信权限不可用，请重新开启功能"
                            parcels.isEmpty() -> "下拉读取最近 90 天取件短信"
                            else -> "仅显示同时含学校地点和取件码的短信"
                        },
                        color = Color(0xFFFFCC80),
                        fontSize = 11.sp,
                    )
                    Text(
                        "测试功能可能受短信模板变化影响；短信正文不会保存。",
                        color = Color(0xFF9CB6CC),
                        fontSize = 9.sp,
                    )
                    if (!viewModel.expressFeatureEnabled || !viewModel.expressSmsPermissionGranted) {
                        OutlinedButton(onClick = onOpenToolbox) {
                            Text("前往工具箱开启")
                        }
                    }
                    if (viewModel.expressMessage.isNotBlank()) {
                        Text(
                            viewModel.expressMessage,
                            color = Color(0xFF67C2FF),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            if (viewModel.expressFeatureEnabled && viewModel.expressSmsPermissionGranted) {
                if (parcels.isNotEmpty()) {
                    item {
                        Text(
                            "${parcels.count { !it.picked }} 件待取 · ${parcels.size} 条记录",
                            color = Color(0xFF9CB6CC),
                            fontSize = 11.sp,
                        )
                    }
                }
                parcels.forEach { parcel ->
                    item(key = parcel.id) {
                        CardBlock {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        parcel.courier,
                                        fontSize = 13.sp,
                                        color = Color(0xFF67C2FF),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (parcel.source.isNotBlank() &&
                                        parcel.source != parcel.courier
                                    ) {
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
                            Text(
                                parcel.pickupCode,
                                fontSize = 24.sp,
                                fontFamily = FontFamily.Serif,
                                color = if (parcel.picked) Color(0xFF718BA2)
                                else Color(0xFFEAF6FF),
                            )
                            Text(
                                parcel.location,
                                color = Color(0xFF9CB6CC),
                                fontSize = 11.sp,
                            )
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(
                                            ClipboardManager::class.java
                                        )
                                        clipboard.setPrimaryClip(
                                            ClipData.newPlainText("取件码", parcel.pickupCode)
                                        )
                                        Toast.makeText(
                                            context,
                                            "取件码已复制",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                ) { Text("复制取件码") }
                                Button(
                                    onClick = {
                                        viewModel.setExpressPicked(parcel.id, !parcel.picked)
                                    },
                                ) { Text(if (parcel.picked) "恢复待取" else "标记已取") }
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

@Composable
private fun ComingSoonPage(
    title: String,
    description: String,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
    ) {
        CardBlock {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = Color(0xFF9CB6CC), fontSize = 12.sp)
            Text(
                "接口已预留，接入后直接在此页面展示。",
                color = Color(0xFF718BA2),
                fontSize = 10.sp,
            )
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
private fun NextClassCard(snapshot: AcademicSnapshot?, onClick: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = LocalDateTime.now()
        }
    }
    val next = AcademicSchedule.nextCourse(snapshot, now)
    DashboardCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("下一节课", fontSize = 10.sp, color = Color(0xFF9CB6CC))
            next?.let {
                Text(
                    remainingTimeLabel(
                        it.startsAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                        now,
                    ),
                    color = Color(0xFFFFCC66),
                    fontSize = 9.sp,
                )
            }
        }
        when {
            snapshot == null -> Text("同步课表后显示下一节课", fontSize = 12.sp)
            next == null -> Text("近期没有课程安排", fontSize = 16.sp, fontFamily = FontFamily.Serif)
            else -> {
                Text(next.entry.course, fontSize = 16.sp, fontFamily = FontFamily.Serif, maxLines = 1)
                val classTime = ClassTimeTable.forPeriods(next.entry.periods, next.entry.room)
                Text(
                    listOfNotNull(
                        relativeDateLabel(next.date, now.toLocalDate()),
                        classTime?.let { "${it.start}–${it.end}" },
                        next.entry.periods,
                    ).joinToString(" · "),
                    color = Color(0xFF67C2FF),
                    fontSize = 10.sp,
                )
                Text(
                    listOf(next.entry.room, next.entry.teacher)
                        .filter(String::isNotBlank)
                        .joinToString(" · "),
                    color = Color(0xFF9CB6CC),
                    fontSize = 9.sp,
                )
            }
        }
    }
}

@Composable
private fun ExamHomeCard(snapshot: AcademicSnapshot?, onClick: () -> Unit) {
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
    DashboardCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("最近考试", fontSize = 10.sp, color = Color(0xFF9CB6CC))
            if (exams.isNotEmpty()) {
                Text("${exams.size} 场待考", color = Color(0xFFFFCC66), fontSize = 10.sp)
            }
        }
        if (next == null) {
            Text("暂无待考考试", fontSize = 12.sp)
            return@DashboardCard
        }
        Text(
            next.entry.course.ifBlank { "考试" },
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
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
private fun SideNavigation(selected: Page, onSelect: (Page) -> Unit) {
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
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Page.entries.forEach { page ->
                item {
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
private fun HomeLayoutDialog(
    current: List<HomeModule>,
    electricityAvailable: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<HomeModule>) -> Unit,
) {
    var selected by remember(current) { mutableStateOf(current) }
    val unselected = HomeModule.entries.filterNot(selected::contains)

    fun label(module: HomeModule): String =
        if (module == HomeModule.ELECTRICITY && !electricityAvailable) {
            "${module.label}（需在工具箱开启）"
        } else {
            module.label
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义首页") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "已显示模块",
                    color = Color(0xFF67C2FF),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                selected.forEachIndexed { index, module ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label(module), modifier = Modifier.weight(1f), fontSize = 12.sp)
                        TextButton(
                            onClick = {
                                selected = selected.toMutableList().also {
                                    val moved = it.removeAt(index)
                                    it.add(index - 1, moved)
                                }
                            },
                            enabled = index > 0,
                            contentPadding = PaddingValues(4.dp),
                        ) { Text("↑") }
                        TextButton(
                            onClick = {
                                selected = selected.toMutableList().also {
                                    val moved = it.removeAt(index)
                                    it.add(index + 1, moved)
                                }
                            },
                            enabled = index < selected.lastIndex,
                            contentPadding = PaddingValues(4.dp),
                        ) { Text("↓") }
                        Switch(
                            checked = true,
                            onCheckedChange = {
                                if (selected.size > 1) selected = selected - module
                            },
                        )
                    }
                }
                if (unselected.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF24435D))
                    Text(
                        "可选模块",
                        color = Color(0xFF67C2FF),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    unselected.forEach { module ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label(module), modifier = Modifier.weight(1f), fontSize = 12.sp)
                            Switch(
                                checked = false,
                                enabled = module != HomeModule.ELECTRICITY || electricityAvailable,
                                onCheckedChange = { selected = selected + module },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(selected) },
                enabled = selected.isNotEmpty(),
            ) { Text("保存布局") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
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
private fun DashboardCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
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
