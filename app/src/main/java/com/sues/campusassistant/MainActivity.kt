package com.sues.campusassistant

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sues.campusassistant.data.AcademicSchedule
import com.sues.campusassistant.data.AcademicRules
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.AcademicMetrics
import com.sues.campusassistant.data.AccessibilityStatus
import com.sues.campusassistant.data.AndroidUpdateViewModel
import com.sues.campusassistant.data.ACTION_OPEN_UPDATE_DIALOG
import com.sues.campusassistant.data.CampusNetworkProbe
import com.sues.campusassistant.data.ClassTimeTable
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.data.expressParcelSections
import com.sues.campusassistant.ui.appearance.AppearanceBackground
import com.sues.campusassistant.ui.appearance.AppearancePage
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.BackgroundMode
import com.sues.campusassistant.ui.appearance.animatedAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.appearance.ThemeMode
import com.sues.campusassistant.ui.home.HomeScreen
import com.sues.campusassistant.ui.schedule.CourseTimetableLayout
import com.sues.campusassistant.ui.home.components.UjingWideWidget
import com.sues.campusassistant.ui.home.formatCredit
import com.sues.campusassistant.ui.home.formatGpa
import com.sues.campusassistant.ui.home.formatLaundryCountdown
import com.sues.campusassistant.ui.home.formatSigned
import com.sues.campusassistant.ui.home.formatMonthDayTime
import com.sues.campusassistant.ui.home.remainingTimeLabel
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.theme.HomeWidgetTokens
import com.sues.campusassistant.ui.home.theme.LocalWidgetTheme
import com.sues.campusassistant.ui.home.theme.widgetTheme
import com.sues.campusassistant.ui.motion.ROTATION_INTERVAL_MS
import com.sues.campusassistant.ui.motion.FeedbackMotion
import com.sues.campusassistant.ui.motion.rememberReduceMotion
import com.sues.campusassistant.ui.motion.rotationCardTransform
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.DialogDismissButton
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.suesScreenBackground
import com.sues.campusassistant.ui.update.AndroidUpdateHost
import com.sues.campusassistant.ui.webshortcuts.WebShortcutsPage
import com.sues.campusassistant.widget.CampusAppWidgets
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
import kotlinx.coroutines.launch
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
    WEBSITES("便捷入口"),
    LAUNDRY("U净"),
    TOOLBOX("工具箱"),
    ACCOUNT("账户"),
    APPEARANCE("外观设置"),
}

/** 组件整卡点击进入的业务页面；紧凑版和宽版指向同一页面。 */
private fun HomeWidgetId.targetPage(): Page = when (this) {
    HomeWidgetId.NEXT_CLASS_COMPACT, HomeWidgetId.NEXT_CLASS_WIDE -> Page.ACADEMIC
    HomeWidgetId.LEARNING_COMPACT, HomeWidgetId.LEARNING_WIDE -> Page.LEARNING
    HomeWidgetId.EXAM_COMPACT, HomeWidgetId.EXAM_WIDE -> Page.EXAMS
    HomeWidgetId.CAMPUS_CARD_COMPACT, HomeWidgetId.CAMPUS_CARD_WIDE -> Page.CAMPUS_CARD
    HomeWidgetId.UJING_COMPACT, HomeWidgetId.UJING_WIDE -> Page.LAUNDRY
    HomeWidgetId.ELECTRICITY_COMPACT, HomeWidgetId.ELECTRICITY_WIDE -> Page.TOOLBOX
    HomeWidgetId.DELIVERY_COMPACT, HomeWidgetId.DELIVERY_WIDE -> Page.DELIVERY
    HomeWidgetId.GRADES_COMPACT, HomeWidgetId.GRADES_WIDE -> Page.GRADES
}

class MainActivity : ComponentActivity() {
    private val viewModel: CampusViewModel by viewModels()
    private val vpnResumeHandler = Handler(Looper.getMainLooper())
    private var vpnResumeAttempts = 0
    private var updateDialogRequest by mutableIntStateOf(0)
    private var requestedPage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val systemDark = (
            resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            ) == Configuration.UI_MODE_NIGHT_YES
        val lightSystemBars = viewModel.appearance.appearanceMode.resolveThemeMode(
            systemDark,
        ) == ThemeMode.LIGHT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightSystemBars
            isAppearanceLightNavigationBars = lightSystemBars
        }
        if (savedInstanceState == null && intent?.action == ACTION_OPEN_UPDATE_DIALOG) {
            updateDialogRequest++
        }
        if (savedInstanceState == null) requestedPage = intent.widgetPageRequest()
        setContent {
            val settings = viewModel.appearance
            val mode = settings.appearanceMode.resolveThemeMode(isSystemInDarkTheme())
            val palette = animatedAppearancePalette(AppearancePalettes.resolve(settings, mode))
            LaunchedEffect(mode) {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = mode == ThemeMode.LIGHT
                    isAppearanceLightNavigationBars = mode == ThemeMode.LIGHT
                }
            }
            CompositionLocalProvider(
                LocalAppearanceSettings provides settings,
                LocalAppearancePalette provides palette,
                LocalWidgetTheme provides widgetTheme(palette, settings),
            ) {
                SuesTheme(mode) {
                    AppearanceBackground(
                        settings = settings,
                        palette = palette,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        CampusApp(
                            viewModel = viewModel,
                            updateDialogRequest = updateDialogRequest,
                            requestedPage = requestedPage,
                            onRequestedPageHandled = { requestedPage = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_OPEN_UPDATE_DIALOG) {
            updateDialogRequest++
        }
        intent.widgetPageRequest()?.let { requestedPage = it }
    }

    private fun Intent?.widgetPageRequest(): String? =
        this?.takeIf { it.action == "com.sues.campusassistant.action.OPEN_PAGE" }
            ?.getStringExtra("page")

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

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val systemDark =
            (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val lightSystemBars = viewModel.appearance.appearanceMode.resolveThemeMode(
            systemDark,
        ) == ThemeMode.LIGHT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightSystemBars
            isAppearanceLightNavigationBars = lightSystemBars
        }
        CampusAppWidgets.updateAll(this)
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
private fun SuesTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val colors = if (mode == ThemeMode.DARK) {
        darkColorScheme(
            primary = SuesColors.Primary,
            onPrimary = SuesColors.OnPrimary,
            primaryContainer = SuesColors.PrimaryContainer,
            onPrimaryContainer = SuesColors.PrimaryText,
            secondary = SuesColors.Secondary,
            onSecondary = SuesColors.OnPrimary,
            secondaryContainer = SuesColors.SecondaryContainer,
            onSecondaryContainer = SuesColors.SecondaryText,
            tertiary = SuesColors.Secondary,
            onTertiary = SuesColors.OnPrimary,
            background = SuesColors.Background,
            onBackground = SuesColors.PrimaryText,
            surface = SuesColors.Surface,
            onSurface = SuesColors.PrimaryText,
            surfaceVariant = SuesColors.SurfaceVariant,
            onSurfaceVariant = SuesColors.SecondaryText,
            surfaceDim = SuesColors.SurfaceDim,
            surfaceBright = SuesColors.SurfaceBright,
            surfaceContainerLowest = SuesColors.SurfaceContainerLowest,
            surfaceContainerLow = SuesColors.SurfaceContainerLow,
            surfaceContainer = SuesColors.SurfaceContainer,
            surfaceContainerHigh = SuesColors.SurfaceContainerHigh,
            surfaceContainerHighest = SuesColors.SurfaceContainerHighest,
            outline = SuesColors.Outline,
            outlineVariant = SuesColors.OutlineVariant,
            scrim = SuesColors.Scrim,
            error = SuesColors.Error,
        )
    } else {
        lightColorScheme(
            primary = SuesColors.Primary,
            onPrimary = SuesColors.OnPrimary,
            primaryContainer = SuesColors.PrimaryContainer,
            onPrimaryContainer = SuesColors.PrimaryText,
            secondary = SuesColors.Secondary,
            onSecondary = SuesColors.OnPrimary,
            secondaryContainer = SuesColors.SecondaryContainer,
            onSecondaryContainer = SuesColors.SecondaryText,
            tertiary = SuesColors.Secondary,
            onTertiary = SuesColors.OnPrimary,
            background = SuesColors.Background,
            onBackground = SuesColors.PrimaryText,
            surface = SuesColors.Surface,
            onSurface = SuesColors.PrimaryText,
            surfaceVariant = SuesColors.SurfaceVariant,
            onSurfaceVariant = SuesColors.SecondaryText,
            surfaceDim = SuesColors.SurfaceDim,
            surfaceBright = SuesColors.SurfaceBright,
            surfaceContainerLowest = SuesColors.SurfaceContainerLowest,
            surfaceContainerLow = SuesColors.SurfaceContainerLow,
            surfaceContainer = SuesColors.SurfaceContainer,
            surfaceContainerHigh = SuesColors.SurfaceContainerHigh,
            surfaceContainerHighest = SuesColors.SurfaceContainerHighest,
            outline = SuesColors.Outline,
            outlineVariant = SuesColors.OutlineVariant,
            scrim = SuesColors.Scrim,
            error = SuesColors.Error,
        )
    }
    MaterialTheme(
        colorScheme = colors,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides SuesColors.PrimaryText,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusApp(
    viewModel: CampusViewModel,
    updateDialogRequest: Int,
    requestedPage: String?,
    onRequestedPageHandled: () -> Unit,
) {
    val updateViewModel: AndroidUpdateViewModel = viewModel()
    var pageName by rememberSaveable { mutableStateOf(Page.HOME.name) }
    var navigationVisible by rememberSaveable { mutableStateOf(false) }
    var loginVisible by remember { mutableStateOf(false) }
    var laundryLoginVisible by remember { mutableStateOf(false) }
    var roomConfigVisible by remember { mutableStateOf(false) }
    var layoutMode by rememberSaveable { mutableStateOf(false) }
    var academicConfigVisible by remember { mutableStateOf(false) }
    var clearDataConfirmVisible by remember { mutableStateOf(false) }
    var vpnAccessibilityPromptVisible by remember { mutableStateOf(false) }
    var pendingVpnMode by remember { mutableStateOf<AcademicSyncMode?>(null) }
    var academicAccessChecking by remember { mutableStateOf(false) }
    var restrictedSettingsGuideVisible by remember { mutableStateOf(false) }
    val page = Page.entries.firstOrNull { it.name == pageName } ?: Page.HOME
    val visiblePages = viewModel.navigationOrder
        .mapNotNull { name -> Page.entries.firstOrNull { it.name == name } }
        .ifEmpty { Page.entries }
        .filter { candidate ->
            candidate != Page.APPEARANCE &&
                viewModel.isNavigationVisible(candidate.name) &&
                (candidate != Page.DELIVERY || viewModel.expressFeatureEnabled)
        }
    val context = LocalContext.current
    val persistentNavigation = LocalConfiguration.current.screenWidthDp >= 840
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    var vpnConnected by remember { mutableStateOf(VpnStatus.isConnected(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(updateDialogRequest) {
        if (updateDialogRequest > 0) {
            updateViewModel.openFromNotification()
        }
    }

    LaunchedEffect(requestedPage) {
        if (requestedPage != null) {
            Page.entries.firstOrNull { it.name == requestedPage && it != Page.APPEARANCE }?.let {
                pageName = it.name
            }
            onRequestedPageHandled()
        }
    }

    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AccessibilityStatus.isEnabled(context) &&
            !ElectricityAutomationStore.hasShownRestrictedSettingsGuide(context)
        ) {
            restrictedSettingsGuideVisible = true
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (
                event == Lifecycle.Event.ON_RESUME &&
                ElectricityAutomationStore.hasPendingVpnResume(context) &&
                !AccessibilityStatus.isEnabled(context)
            ) {
                vpnAccessibilityPromptVisible = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = navigationVisible) {
        navigationVisible = false
    }
    BackHandler(enabled = page == Page.APPEARANCE) {
        pageName = Page.TOOLBOX.name
    }
    LaunchedEffect(layoutMode) {
        if (layoutMode) navigationVisible = false
    }
    LaunchedEffect(pageName, visiblePages, viewModel.expressFeatureEnabled) {
        if (page != Page.APPEARANCE && visiblePages.none { it.name == pageName }) {
            pageName = Page.HOME.name
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            vpnConnected = VpnStatus.isConnected(context)
            delay(1_000)
        }
    }

    LaunchedEffect(
        viewModel.laundryOrder?.orderId,
        viewModel.laundryOrder?.fetchedAt,
        viewModel.laundryOrder?.remainSeconds,
        viewModel.laundryLoggedIn,
    ) {
        val order = viewModel.laundryOrder
        if (!viewModel.laundryLoggedIn || order?.running != true) return@LaunchedEffect
        val finishAt = LaundryReminderScheduler.finishAtMillis(order) ?: return@LaunchedEffect
        val waitMs = (finishAt - System.currentTimeMillis() + 2_000L).coerceAtLeast(2_000L)
        delay(waitMs)
        if (
            viewModel.laundryLoggedIn &&
            viewModel.laundryOrder?.orderId == order.orderId &&
            viewModel.laundryOrder?.running == true
        ) {
            viewModel.refreshLaundry(silent = true)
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
                    if (mode != null) {
                        delay(30_000)
                        val stillPending = ElectricityAutomationStore.readPendingVpnMode(context) ==
                            mode.name
                        if (stillPending && !VpnStatus.isConnected(context)) {
                            ElectricityAutomationStore.writePendingVpnMode(context, "")
                            ElectricityAutomationStore.writePendingVpnResume(context, false)
                            AcademicSyncStatus.stop()
                            Toast.makeText(
                                context,
                                "教务刷新超时，请手动连接 VPN 后重试",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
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
        if (AcademicSyncStatus.running || academicAccessChecking) return
        if (VpnStatus.isConnected(context)) {
            context.startActivity(AcademicWebActivity.intent(context, mode))
        } else {
            academicAccessChecking = true
            Toast.makeText(context, "正在检测校园网", Toast.LENGTH_SHORT).show()
            scope.launch {
                val campusAvailable = CampusNetworkProbe.isAvailable()
                academicAccessChecking = false
                if (campusAvailable || VpnStatus.isConnected(context)) {
                    context.startActivity(AcademicWebActivity.intent(context, mode))
                } else {
                    requestVpnAutomation(mode)
                }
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
    LaunchedEffect(viewModel.permissionNotice) {
        if (viewModel.permissionNotice.isNotBlank()) {
            Toast.makeText(context, viewModel.permissionNotice, Toast.LENGTH_LONG).show()
            viewModel.clearPermissionNotice()
        }
    }

    Row(Modifier.fillMaxSize()) {
        if (persistentNavigation && !(page == Page.HOME && layoutMode)) {
            SideNavigation(
                selected = page,
                pages = visiblePages,
            ) {
                pageName = it.name
                navigationVisible = false
            }
        }
        Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (!persistentNavigation && !(page == Page.HOME && layoutMode)) {
                        IconButton(
                            onClick = { navigationVisible = !navigationVisible },
                        ) {
                            Text(
                                if (navigationVisible) "✕" else "☰",
                                fontSize = 21.sp,
                                color = SuesColors.PrimaryText,
                            )
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            page.label,
                            fontSize = SuesDesignTokens.Type.PageTitle,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "SUES 校园通",
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                            color = SuesColors.SecondaryText,
                        )
                    }
                },
                actions = {
                    if (page == Page.HOME && !layoutMode) {
                        TextButton(onClick = { layoutMode = true }) {
                            Text("布局", fontSize = 12.sp)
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
                                fontSize = 12.sp,
                                color = SuesColors.SecondaryText,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SuesColors.BackgroundTop.copy(
                        alpha = if (viewModel.appearance.backgroundMode == BackgroundMode.IMAGE) 0.86f else 1f
                    ),
                    titleContentColor = SuesColors.PrimaryText,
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
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                    } else {
                        (
                            fadeIn(tween(400)) +
                                slideInVertically(tween(400)) { height -> height / 40 }
                            ) togetherWith (
                            fadeOut(tween(160)) +
                                slideOutVertically(tween(400)) { height -> -height / 40 }
                            )
                    }
                },
                label = "page-transition",
            ) { visiblePage ->
                when (visiblePage) {
                    Page.HOME -> HomeScreen(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize(),
                        layoutMode = layoutMode,
                        updateVersion = updateViewModel.state.release?.versionName,
                        onOpenWidget = { pageName = it.targetPage().name },
                        onOpenUpdate = {
                            pageName = Page.TOOLBOX.name
                            updateViewModel.openFromNotification()
                        },
                        onConfigureRoom = { roomConfigVisible = true },
                        onAccessibilitySettings = { openAccessibilitySettings(context) },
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
                    Page.WEBSITES -> WebShortcutsPage(
                        modifier = Modifier.fillMaxSize(),
                        vpnConnected = vpnConnected,
                        onConnectVpn = { requestVpnAutomation() },
                        onOpenPerfectCampus = { openPerfectCampus(context) },
                        onOpenVpn = { openQiAnXinVpn(context) },
                        onOpenUjing = { openUjing(context) },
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
                        onOpenAppDetails = { openAppDetails(context) },
                        onConfigureRoom = { roomConfigVisible = true },
                        onCheckUpdates = updateViewModel::checkManually,
                        onOpenAppearance = { pageName = Page.APPEARANCE.name },
                    )
                    Page.APPEARANCE -> AppearancePage(
                        settings = viewModel.appearance,
                        busy = viewModel.appearanceBusy,
                        message = viewModel.appearanceMessage,
                        modifier = Modifier.fillMaxSize(),
                        onUpdate = viewModel::updateAppearance,
                        onPickImage = viewModel::importAppearanceImage,
                        onRemoveImage = viewModel::removeAppearanceBackground,
                        onReset = viewModel::resetAppearance,
                        onBack = { pageName = Page.TOOLBOX.name },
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
            AnimatedContent(
                targetState = !persistentNavigation && navigationVisible,
                transitionSpec = {
                    fadeIn(tween(FeedbackMotion.ScrimMs)) togetherWith
                        fadeOut(tween(FeedbackMotion.DismissMs))
                },
                label = "navigation-scrim",
            ) { visible ->
                if (visible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { navigationVisible = false },
                    )
                }
            }
            OverlaySideNavigation(
                visible = !persistentNavigation && navigationVisible,
                reduceMotion = reduceMotion,
                selected = page,
                pages = visiblePages,
                modifier = Modifier.align(Alignment.CenterStart),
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
                    "将退出所有账号，并删除本机缓存、配置和网页登录状态；不会卸载 App 或断开 VPN。"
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
                DialogDismissButton("取消", onClick = { clearDataConfirmVisible = false })
            },
        )
    }
    if (vpnAccessibilityPromptVisible) {
        AlertDialog(
            onDismissRequest = {
                vpnAccessibilityPromptVisible = false
                ElectricityAutomationStore.writePendingVpnResume(context, false)
                ElectricityAutomationStore.writePendingVpnMode(context, "")
                pendingVpnMode = null
            },
            title = { Text("需要开启无障碍服务") },
            text = {
                Text(
                    "VPN 自动跳转、勾选协议和点击连接依赖无障碍服务。\n\n" +
                        "如果“SUES 校园通自动操作”的无障碍开关不可用或显示为灰色，请先打开应用信息，" +
                        "点击右上角菜单中的“允许受限设置”，再开启无障碍服务。"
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
                ) { Text("无障碍设置") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vpnAccessibilityPromptVisible = false
                        pendingVpnMode?.let {
                            ElectricityAutomationStore.writePendingVpnMode(context, it.name)
                        }
                        ElectricityAutomationStore.writePendingVpnResume(context, true)
                        openAppDetails(context)
                    }
                ) { Text("应用信息") }
            },
        )
    }
    if (restrictedSettingsGuideVisible) {
        AlertDialog(
            onDismissRequest = {
                restrictedSettingsGuideVisible = false
                ElectricityAutomationStore.markRestrictedSettingsGuideShown(context)
            },
            title = { Text("首次使用：解除应用限制") },
            text = {
                Text(
                    "Android 13+：应用信息 → 右上角菜单 → 允许受限设置，" +
                        "再开启“SUES 校园通自动操作”。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        restrictedSettingsGuideVisible = false
                        ElectricityAutomationStore.markRestrictedSettingsGuideShown(context)
                        openAppDetails(context)
                    }
                ) { Text("打开应用信息") }
            },
            dismissButton = {
                DialogDismissButton(
                    text = "稍后",
                    onClick = {
                        restrictedSettingsGuideVisible = false
                        ElectricityAutomationStore.markRestrictedSettingsGuideShown(context)
                    }
                )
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
                DialogDismissButton("稍后", onClick = viewModel::dismissReloginPrompt)
            },
        )
    }
    AndroidUpdateHost(updateViewModel)
}

@Composable
private fun OverlaySideNavigation(
    visible: Boolean,
    reduceMotion: Boolean,
    selected: Page,
    pages: List<Page>,
    modifier: Modifier = Modifier,
    onSelect: (Page) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduceMotion) {
            fadeIn(tween(FeedbackMotion.DismissMs))
        } else {
            slideInHorizontally(tween(FeedbackMotion.StandardMs)) { -it } +
                fadeIn(tween(FeedbackMotion.StandardMs))
        },
        exit = if (reduceMotion) {
            fadeOut(tween(FeedbackMotion.DismissMs))
        } else {
            slideOutHorizontally(tween(FeedbackMotion.DismissMs)) { -it } +
                fadeOut(tween(FeedbackMotion.DismissMs))
        },
    ) {
        SideNavigation(
            selected = selected,
            pages = pages,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun NavigationRowPreview(
    page: Page,
    viewModel: CampusViewModel,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SuesColors.SurfaceVariant),
        shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
        modifier = Modifier.fillMaxSize(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("⋮⋮", color = SuesColors.SecondaryText, fontSize = 11.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (page == Page.DELIVERY) "校园快递 · 测试" else page.label,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
                if (page == Page.DELIVERY) {
                        Text("拖动排序中", color = SuesColors.Notice, fontSize = 12.sp)
                }
            }
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SuesColors.Primary),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(2.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(SuesColors.Background),
                )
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
                .suesScreenBackground()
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
                        color = if (viewModel.laundryLoggedIn) SuesColors.Success
                        else SuesColors.Notice,
                        fontSize = 11.sp,
                    )
                    Text(
                        "只读展示洗衣、烘干和饮水记录；金额来自官方订单详情或饮水记录。",
                        color = SuesColors.SecondaryText,
                        fontSize = 9.sp,
                    )
                    if (!viewModel.laundryLoggedIn) {
                        Button(onClick = onAccounts) { Text("前往账户登录") }
                    }
                    if (viewModel.laundryMessage.isNotBlank()) {
                        Text(
                            viewModel.laundryMessage,
                            color = SuesColors.Primary,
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
                                    .height(SuesDesignTokens.Touch.MinTarget),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuesColors.Primary,
                                    contentColor = SuesColors.OnPrimary,
                                ),
                            ) { Text(label, fontSize = 12.sp) }
                        } else {
                            OutlinedButton(
                                onClick = { selectedKindName = kind.name },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(SuesDesignTokens.Touch.MinTarget),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                border = BorderStroke(1.dp, SuesColors.CardOutline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = SuesColors.SurfaceVariant,
                                    contentColor = SuesColors.PrimaryText,
                                ),
                            ) { Text(label, fontSize = 12.sp) }
                        }
                    }
                }
            }
            item {
                CardBlock {
                    Text(
                        "${selectedKind.label} · 本月花费",
                        color = SuesColors.SecondaryText,
                        fontSize = 10.sp,
                    )
                    Text(
                        "¥${monthlyAmount.setScale(2, RoundingMode.HALF_UP)}",
                        fontSize = 22.sp,
                        fontFamily = FontFamily.Serif,
                    )
                    Text(
                        "最近 30 天 ${selectedRecords.size} 条记录",
                        color = SuesColors.Primary,
                        fontSize = 9.sp,
                    )
                }
            }
            viewModel.laundryOrder?.takeIf { it.running }?.let { order ->
                item(key = "active-order") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(
                                HomeWidgetTokens.heightForContentWidth(
                                    LocalConfiguration.current.screenWidthDp.dp,
                                    LocalDensity.current.fontScale,
                                )
                            ),
                    ) {
                        UjingWideWidget(
                            order = viewModel.laundryOrder,
                            history = viewModel.laundryHistory,
                            loggedIn = viewModel.laundryLoggedIn,
                            nowMillis = System.currentTimeMillis(),
                            onClick = null,
                        )
                    }
                }
            }
            if (viewModel.laundryLoggedIn) {
                item {
                    Text(
                        "${selectedKind.label}记录",
                        color = SuesColors.SecondaryText,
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
                                color = SuesColors.SecondaryText,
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
                // v1.3：浅色下 accentSecondary 近白、在浅卡上不可读；
                // 改用中性次级文字，仍与水的 emphasis 色形成区分。
                color = if (order.kind == UjingUsageKind.WATER) {
                    SuesColors.Primary
                } else {
                    SuesColors.SecondaryText
                },
                fontSize = 12.sp,
            )
        }
        order.storeName?.let {
            Text(it, color = SuesColors.Primary, fontSize = 11.sp)
        }
        Text(
            SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(order.createdAt)),
            color = SuesColors.TertiaryText,
            fontSize = 10.sp,
        )
        order.amountText?.let {
            Text(it, color = SuesColors.Success, fontSize = 10.sp)
        }
        Text(
            "记录尾号 ${order.id.drop(1).takeLast(6)}",
            color = SuesColors.TertiaryText,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun PermissionTile(
    title: String,
    detail: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(SuesDesignTokens.Radius.EntryTile))
            .background(SuesColors.CardAlt)
            .border(
                1.dp,
                SuesColors.CardOutline,
                RoundedCornerShape(SuesDesignTokens.Radius.EntryTile),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(
            if (enabled) "已开启" else "未开启",
            color = if (enabled) SuesColors.Success else SuesColors.Notice,
            fontSize = 10.sp,
        )
        Text(
            detail,
            color = SuesColors.TertiaryText,
            fontSize = 9.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FeedbackDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    var category by remember { mutableStateOf("问题反馈") }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("意见反馈") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("问题反馈", "功能建议", "数据错误").forEach { value ->
                        OutlinedButton(
                            onClick = { category = value },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Text(
                                value,
                                fontSize = 10.sp,
                                color = if (category == value) SuesColors.Primary
                                else SuesColors.SecondaryText,
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(2_000) },
                    label = { Text("问题描述") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "请勿填写账号、Cookie、寝室或其他隐私信息。",
                    color = SuesColors.Notice,
                    fontSize = 9.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val title = "[$category] Android $versionName"
                    val body = buildString {
                        appendLine("### 反馈类型")
                        appendLine(category)
                        appendLine()
                        appendLine("### 问题描述")
                        appendLine(details.trim())
                        appendLine()
                        appendLine("### 环境")
                        appendLine("- 平台：Android ${Build.VERSION.RELEASE}")
                        appendLine("- App 版本：$versionName")
                    }
                    val issueUrl = Uri.Builder()
                        .scheme("https")
                        .authority("github.com")
                        .appendPath("Whitestoe")
                        .appendPath("sues-campus")
                        .appendPath("issues")
                        .appendPath("new")
                        .appendQueryParameter("title", title)
                        .appendQueryParameter("body", body)
                        .build()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, issueUrl)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, "无法打开 GitHub", Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                },
                enabled = details.isNotBlank(),
            ) {
                Text("打开 GitHub")
            }
        },
        dismissButton = {
            DialogDismissButton(text = "取消", onClick = onDismiss)
        },
    )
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
            .suesScreenBackground()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            CardBlock {
                AccountSectionTitle("教务账号")
                AccountStatusText(
                    text = if (viewModel.hasAcademicCredentials) {
                        "已在本机加密保存：${viewModel.academicUsername}"
                    } else {
                        "尚未保存教务账号"
                    },
                    active = viewModel.hasAcademicCredentials,
                )
                AccountDescription(
                    "账号仅用于自动填写，密码加密保存在本机。无法直连时再使用 VPN。",
                )
                AccountSecondaryButton(
                    text = "设置账号",
                    onClick = onConfigureAcademic,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            CardBlock {
                val snapshot = viewModel.learningSnapshot
                AccountSectionTitle("学习通")
                AccountStatusText(
                    text = if (snapshot == null) "尚未登录" else {
                        snapshot.displayName.takeIf(String::isNotBlank) ?: "已登录"
                    },
                    active = snapshot != null,
                )
                AccountDescription(
                    "独立网页会话，不保存密码。",
                )
                if (snapshot == null) {
                    AccountPrimaryButton(
                        text = "登录学习通",
                        onClick = onLearning,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = "切换账号",
                            onClick = onLearning,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = "退出学习通",
                            onClick = onLogoutLearning,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle("完美校园")
                val connected = viewModel.loggedIn && !viewModel.cardNeedsLogin
                AccountStatusText(
                    text = when {
                        viewModel.cardNeedsLogin -> "登录已失效，请重新连接"
                        viewModel.loggedIn -> "已连接本机账户"
                        else -> "尚未连接"
                    },
                    active = connected,
                )
                if (viewModel.loggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = "重新登录",
                            onClick = onLogin,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = "断开",
                            onClick = viewModel::disconnect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    AccountPrimaryButton(
                        text = "连接账号",
                        onClick = onLogin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AccountDescription("单会话登录，可能使官方完美校园下线。")
            }
        }
        item {
            CardBlock {
                AccountSectionTitle("U净")
                AccountStatusText(
                    text = if (viewModel.laundryLoggedIn) {
                        "已登录 ${viewModel.laundryPhoneMasked}"
                    } else {
                        "尚未登录"
                    },
                    active = viewModel.laundryLoggedIn,
                )
                AccountDescription(
                    "只读洗衣、烘干和饮水记录；可能使官方 U净下线。",
                )
                if (viewModel.laundryLoggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = "重新登录",
                            onClick = onLaundryLogin,
                            enabled = !viewModel.laundryBusy,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = "退出 U净",
                            onClick = viewModel::logoutLaundry,
                            enabled = !viewModel.laundryBusy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    AccountPrimaryButton(
                        text = "登录 U净",
                        onClick = onLaundryLogin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle("奇安信 VPN")
                AccountStatusText(
                    text = if (vpnConnected) "已连接" else "未连接",
                    active = vpnConnected,
                )
                AccountDescription(
                    "自动连接依赖无障碍；断开需关闭官方 VPN。",
                )
                if (!viewModel.accessibilityEnabled) {
                    Text(
                        "自动连接不可用：请先开启本 App 的无障碍服务。",
                        color = SuesColors.Notice,
                        fontSize = 10.sp,
                    )
                }
                if (vpnConnected) {
                    AccountDangerButton(
                        text = "断开 VPN",
                        onClick = onDisconnectVpn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AccountPrimaryButton(
                        text = "连接 VPN",
                        onClick = onConnectVpn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle("本地数据")
                AccountDescription(
                    "退出全部账号，并删除本机缓存、配置和网页会话。",
                )
                AccountDangerButton(
                    text = "清空本地数据",
                    onClick = onClearLocalData,
                    enabled = !viewModel.busy && !AcademicSyncStatus.running,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AccountSectionTitle(text: String) {
    Text(
        text,
        color = SuesColors.PrimaryText,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun AccountStatusText(text: String, active: Boolean) {
    Text(
        text,
        color = if (active) SuesColors.Success else SuesColors.Notice,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun AccountDescription(text: String) {
    Text(
        text,
        color = SuesColors.SecondaryText,
        fontSize = 10.sp,
    )
}

@Composable
private fun AccountPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = SuesColors.Primary,
            contentColor = SuesColors.OnPrimary,
            disabledContainerColor = SuesColors.PrimaryContainer,
            disabledContentColor = SuesColors.TertiaryText,
        ),
    ) { Text(text) }
}

@Composable
private fun AccountSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            1.dp,
            if (enabled) SuesColors.Primary.copy(alpha = 0.72f) else SuesColors.Outline,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SuesColors.SurfaceVariant,
            contentColor = SuesColors.PrimaryText,
            disabledContentColor = SuesColors.TertiaryText,
        ),
    ) { Text(text) }
}

@Composable
private fun AccountDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            1.dp,
            if (enabled) SuesColors.Error.copy(alpha = 0.72f) else SuesColors.Outline,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SuesColors.Error.copy(alpha = 0.12f),
            contentColor = SuesColors.Error,
            disabledContentColor = SuesColors.TertiaryText,
        ),
    ) { Text(text) }
}

@Composable
private fun ToolboxPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccessibilitySettings: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onConfigureRoom: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenAppearance: () -> Unit,
) {
    val context = LocalContext.current
    var pendingReminderType by remember { mutableStateOf("") }
    var feedbackVisible by remember { mutableStateOf(false) }
    val openAppNotificationSettings = {
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (!opened) onOpenAppDetails()
        Unit
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val type = pendingReminderType
        pendingReminderType = ""
        viewModel.refreshPermissions()
        if (!granted) {
            Toast.makeText(context, "需要通知权限才能启用提醒", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        if (!viewModel.appNotificationsAllowed) {
            Toast.makeText(context, "校园通通知仍处于关闭状态", Toast.LENGTH_SHORT).show()
            openAppNotificationSettings()
            return@rememberLauncherForActivityResult
        }
        when (type) {
            "course" -> viewModel.updateCourseReminders(true)
            "exam" -> viewModel.updateExamReminders(true)
            "learning" -> viewModel.updateLearningHomeworkReminders(true)
            "laundry" -> viewModel.updateLaundryReminder(true)
        }
    }
    val requestReminderNotificationPermission: (String) -> Unit = { type ->
        val runtimePermissionMissing =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (runtimePermissionMissing) {
            pendingReminderType = type
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Toast.makeText(
                context,
                "校园通通知已关闭，正在打开通知设置",
                Toast.LENGTH_SHORT,
            ).show()
            openAppNotificationSettings()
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
    val permissionManagerSmsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        viewModel.refreshPermissions()
        val granted = result[Manifest.permission.READ_SMS] == true &&
            result[Manifest.permission.RECEIVE_SMS] == true
        Toast.makeText(
            context,
            if (granted) "短信权限已开启" else "短信权限未开启，相关功能不会运行",
            Toast.LENGTH_SHORT,
        ).show()
    }
    val openLearningMonitorNotificationSettings = {
        Toast.makeText(
            context,
            "学习通测试监听需要通知使用权，正在打开设置",
            Toast.LENGTH_SHORT,
        ).show()
        runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        Unit
    }
    val openUnknownAppSettings = {
        val opened = runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (!opened) onOpenAppDetails()
        Unit
    }
    val learningMonitorPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.READ_SMS] == true &&
            result[Manifest.permission.RECEIVE_SMS] == true
        if (granted) {
            when (viewModel.requestLearningMonitorEnable()) {
                LearningMonitorEnableResult.NEEDS_NOTIFICATION_ACCESS ->
                    openLearningMonitorNotificationSettings()
                LearningMonitorEnableResult.ENABLED -> Unit
                LearningMonitorEnableResult.NEEDS_SMS_PERMISSION ->
                    Toast.makeText(context, "短信权限未生效，请重试", Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.updateLearningMonitor(false)
            Toast.makeText(
                context,
                "学习通监听测试需要短信权限；未授权时无法接收短信触发",
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val needsNotificationPermission = !viewModel.appNotificationsAllowed
    val exactAlarmAllowed = viewModel.exactAlarmAllowed
    val fixedNavigationPages = setOf(Page.HOME, Page.TOOLBOX, Page.ACCOUNT, Page.APPEARANCE)
    val optionalNavigationPages = Page.entries.filterNot(fixedNavigationPages::contains)
    val initialNavigationPages = viewModel.navigationOrder
        .mapNotNull { name -> Page.entries.firstOrNull { it.name == name } }
        .filterNot(fixedNavigationPages::contains)
        .ifEmpty { optionalNavigationPages }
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
            .suesScreenBackground()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }
        item {
            CardBlock {
                Text("工具箱", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "集中放置常用入口和需要手动开启的扩展功能。",
                    color = SuesColors.SecondaryText,
                    fontSize = 11.sp,
                )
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
                        Text("上课前 15 分钟提醒", color = SuesColors.SecondaryText, fontSize = 10.sp)
                    }
                    Switch(
                        checked = viewModel.courseRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                requestReminderNotificationPermission("course")
                            } else {
                                viewModel.updateCourseReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = SuesColors.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("考试提醒", fontSize = 13.sp)
                        Text(
                            "教务与学习通考试开始前 2 小时提醒",
                            color = SuesColors.SecondaryText,
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.examRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                requestReminderNotificationPermission("exam")
                            } else {
                                viewModel.updateExamReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = SuesColors.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("学习通作业提醒", fontSize = 13.sp)
                        Text("作业截止前 2 小时提醒", color = SuesColors.SecondaryText, fontSize = 10.sp)
                    }
                    Switch(
                        checked = viewModel.learningHomeworkRemindersEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                requestReminderNotificationPermission("learning")
                            } else {
                                viewModel.updateLearningHomeworkReminders(enabled)
                            }
                        },
                    )
                }
                HorizontalDivider(color = SuesColors.Divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("U净洗衣完成提醒", fontSize = 13.sp)
                        Text(
                            "订单到达预计结束时间时提醒",
                            color = SuesColors.SecondaryText,
                            fontSize = 10.sp,
                        )
                    }
                    Switch(
                        checked = viewModel.laundryReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && needsNotificationPermission) {
                                requestReminderNotificationPermission("laundry")
                            } else {
                                viewModel.updateLaundryReminder(enabled)
                            }
                        },
                    )
                }
                if (!exactAlarmAllowed) {
                    HorizontalDivider(color = SuesColors.Divider)
                    Text(
                        "当前使用省电兼容提醒，系统可能延后触发；允许精确提醒后会更准时。",
                        color = SuesColors.Notice,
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
                Text(
                    "默认关闭；需要时在这里统一开启或停用。",
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                TestFeatureToggle(
                    title = "宿舍余电 · 测试",
                    description = "通过无障碍查询完美校园缴费页；可能使校园卡会话失效。",
                    status = if (viewModel.electricityFeatureEnabled) {
                        "已开启，首页显示余电查询入口"
                    } else {
                        "默认关闭"
                    },
                    statusColor = if (viewModel.electricityFeatureEnabled) {
                        SuesColors.Success
                    } else {
                        SuesColors.TertiaryText
                    },
                    checked = viewModel.electricityFeatureEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.updateElectricityFeature(enabled)
                        if (enabled && !viewModel.accessibilityEnabled) {
                            Toast.makeText(
                                context,
                                "宿舍余电需要无障碍服务，正在打开设置",
                                Toast.LENGTH_SHORT,
                            ).show()
                            onAccessibilitySettings()
                        }
                    },
                )
                if (viewModel.electricityFeatureEnabled) {
                    Text(
                        if (viewModel.accessibilityEnabled) {
                            "无障碍服务已启用"
                        } else {
                            "无障碍服务未启用"
                        },
                        color = if (viewModel.accessibilityEnabled) {
                            SuesColors.Success
                        } else {
                            SuesColors.Notice
                        },
                        fontSize = 10.sp,
                    )
                    Text(
                        if (viewModel.roomPath.all(String::isNotBlank)) {
                            "寝室：${viewModel.roomPath.joinToString(" / ")}"
                        } else {
                            "寝室路径尚未配置"
                        },
                        color = SuesColors.SecondaryText,
                        fontSize = 10.sp,
                    )
                    OutlinedButton(
                        onClick = onConfigureRoom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    ) {
                        Text("设置寝室")
                    }
                }
                HorizontalDivider(color = SuesColors.Divider)
                TestFeatureToggle(
                    title = "校园快递 · 测试",
                    description = "只识别含学校货架号的短信，正文不保存。",
                    status = when {
                        !viewModel.expressSmsPermissionGranted ->
                            "短信权限未开启，功能不会运行"
                        viewModel.expressFeatureEnabled ->
                            "已开启，导航排序中显示校园快递"
                        else -> "默认关闭"
                    },
                    statusColor = when {
                        !viewModel.expressSmsPermissionGranted -> SuesColors.Notice
                        viewModel.expressFeatureEnabled -> SuesColors.Success
                        else -> SuesColors.TertiaryText
                    },
                    checked = viewModel.expressFeatureEnabled &&
                        viewModel.expressSmsPermissionGranted,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            viewModel.updateExpressFeature(false)
                            viewModel.updateNavigationVisibility(Page.DELIVERY.name, false)
                        } else {
                            viewModel.updateNavigationVisibility(Page.DELIVERY.name, true)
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
                HorizontalDivider(color = SuesColors.Divider)
                TestFeatureToggle(
                    title = "学习通新事项监听 · 测试",
                    description = "监听学习通通知或关键词短信并触发刷新。",
                    status = when {
                        viewModel.learningMonitorPendingEnable ->
                            "等待通知使用权，监听尚未开启"
                        !viewModel.learningMonitorSmsGranted ->
                            "短信权限未开启，监听未生效"
                        !viewModel.learningNotificationAccessGranted ->
                            "通知使用权未开启，监听未生效"
                        !viewModel.learningMonitorEnabled ->
                            "默认关闭"
                        !viewModel.appNotificationsAllowed ->
                            "监听已开启；校园通通知已关闭，提醒不可见"
                        else -> "已开启，可能失败"
                    },
                    statusColor = when {
                        viewModel.learningMonitorEffective &&
                            viewModel.appNotificationsAllowed -> SuesColors.Success
                        viewModel.learningMonitorEnabled ||
                            viewModel.learningMonitorPendingEnable ||
                            !viewModel.learningMonitorSmsGranted ||
                            !viewModel.learningNotificationAccessGranted ->
                            SuesColors.Notice
                        else -> SuesColors.TertiaryText
                    },
                    checked = viewModel.learningMonitorEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            viewModel.updateLearningMonitor(false)
                        } else {
                            when (viewModel.requestLearningMonitorEnable()) {
                                LearningMonitorEnableResult.NEEDS_SMS_PERMISSION ->
                                    learningMonitorPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.READ_SMS,
                                            Manifest.permission.RECEIVE_SMS,
                                        )
                                    )
                                LearningMonitorEnableResult.NEEDS_NOTIFICATION_ACCESS ->
                                    openLearningMonitorNotificationSettings()
                                LearningMonitorEnableResult.ENABLED -> Unit
                            }
                        }
                    },
                )
            }
        }
        item {
            CardBlock {
                Text("外观设置", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "主题、背景图片、首页组件配色与透明度。",
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                Button(
                    onClick = onOpenAppearance,
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) { Text("打开外观设置") }
            }
        }
        item {
            CardBlock {
                Text("导航栏与排序", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "首页固定在最前，长按整行排序，开关控制显隐；工具箱、账户固定保留。",
                    color = SuesColors.SecondaryText,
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
                    items(
                        items = navigationPages.filter {
                            it != Page.DELIVERY || viewModel.expressFeatureEnabled
                        },
                        key = Page::name,
                    ) { navigationPage ->
                        ReorderableItem(navigationReorderState, navigationPage.name) { isDragging ->
                            val interactionSource = remember {
                                MutableInteractionSource()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .graphicsLayer {
                                        scaleX = if (isDragging) 1.015f else 1f
                                        scaleY = if (isDragging) 1.015f else 1f
                                    }
                                    .shadow(
                                        elevation = if (isDragging) 6.dp else 0.dp,
                                        shape = RoundedCornerShape(SuesDesignTokens.Radius.Control),
                                        ambientColor = SuesColors.Scrim.copy(alpha = 0.16f),
                                        spotColor = SuesColors.Scrim.copy(alpha = 0.12f),
                                    )
                                    .clip(RoundedCornerShape(SuesDesignTokens.Radius.Control))
                                    .background(SuesColors.NavItem)
                                    .then(
                                        if (isDragging) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = SuesColors.Primary.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(
                                                    SuesDesignTokens.Radius.Control
                                                ),
                                            )
                                        } else {
                                            Modifier
                                        }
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
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("⋮⋮", color = SuesColors.TertiaryText, fontSize = 11.sp)
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (navigationPage == Page.DELIVERY) {
                                            "快递"
                                        } else {
                                            navigationPage.label
                                        },
                                        fontSize = 13.sp,
                                    )
                                }
                                Switch(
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
                if (viewModel.expressMessage.isNotBlank()) {
                    Text(
                        viewModel.expressMessage,
                        color = SuesColors.Primary,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        item {
            CardBlock {
                Text("权限管理", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "点击模块进入系统设置；关闭权限后，依赖功能会自动停用。",
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionTile(
                        title = "通知显示",
                        detail = "提醒与下载通知",
                        enabled = viewModel.appNotificationsAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = openAppNotificationSettings,
                    )
                    PermissionTile(
                        title = "短信权限",
                        detail = "快递与学习通短信",
                        enabled = viewModel.learningMonitorSmsGranted,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!viewModel.learningMonitorSmsGranted) {
                                permissionManagerSmsLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_SMS,
                                        Manifest.permission.RECEIVE_SMS,
                                    )
                                )
                            } else {
                                onOpenAppDetails()
                            }
                        },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionTile(
                        title = "无障碍服务",
                        detail = "余电与 VPN 辅助",
                        enabled = viewModel.accessibilityEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = onAccessibilitySettings,
                    )
                    PermissionTile(
                        title = "通知使用权",
                        detail = "学习通通知监听",
                        enabled = viewModel.learningNotificationAccessGranted,
                        modifier = Modifier.weight(1f),
                        onClick = openLearningMonitorNotificationSettings,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionTile(
                        title = "安装更新",
                        detail = "未知来源应用安装",
                        enabled = viewModel.installUnknownAppsAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = openUnknownAppSettings,
                    )
                    PermissionTile(
                        title = "精确提醒",
                        detail = "准时触发事项提醒",
                        enabled = viewModel.exactAlarmAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                openExactAlarmSettings(context)
                            } else {
                                Toast.makeText(
                                    context,
                                    "当前 Android 版本无需单独授权",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }
                Text(
                    "无障碍开关灰显时：应用信息 → 右上角菜单 → 允许受限设置，再返回开启。",
                    color = SuesColors.Notice,
                    fontSize = 9.sp,
                )
            }
        }
        item {
            CardBlock {
                Text("版本更新", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "从 GitHub 检查正式 Android 版本。",
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                OutlinedButton(
                    onClick = onCheckUpdates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) { Text("检查更新") }
            }
        }
        item {
            CardBlock {
                Text("意见反馈", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "提交到 GitHub Issue，需要登录 GitHub。",
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                OutlinedButton(
                    onClick = { feedbackVisible = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("填写反馈")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (feedbackVisible) {
        FeedbackDialog(onDismiss = { feedbackVisible = false })
    }
}

@Composable
private fun TestFeatureToggle(
    title: String,
    description: String,
    status: String,
    statusColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(description, color = SuesColors.SecondaryText, fontSize = 9.sp)
            Text(status, color = statusColor, fontSize = 9.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
                .suesScreenBackground()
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
                        color = if (viewModel.loggedIn) SuesColors.Success
                        else SuesColors.Notice,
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
                            color = SuesColors.SecondaryText,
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
    var showWholeSemester by rememberSaveable { mutableStateOf(false) }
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
    val semesterCourses = snapshot?.courses.orEmpty()
    val currentWeekCourses = CourseTimetableLayout.coursesForWeek(semesterCourses, currentWeek)
    val courses = if (showWholeSemester) semesterCourses else currentWeekCourses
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
                .suesScreenBackground()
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
                            color = SuesColors.SecondaryText,
                            fontSize = 10.sp,
                        )
                    }
                    ScheduleScopeSelector(
                        showWholeSemester = showWholeSemester,
                        onSelect = { showWholeSemester = it },
                    )
                    Text(
                        if (showWholeSemester) {
                            "已显示本学期全部课程；重叠课程每 4 秒轮换，点击当前课程查看详情。"
                        } else if (currentWeek <= 0) {
                            "当前周次尚未确定，暂显示全部课程。"
                        } else if (viewModel.hasAcademicCredentials) {
                            "默认只显示本周；重叠课程每 4 秒轮换，点击当前课程查看详情。"
                        } else {
                            "请先在账户页保存教务账号，再下拉刷新课表。"
                        },
                        color = SuesColors.TertiaryText,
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
                            color = SuesColors.SecondaryText,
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
                            if (showWholeSemester) "本学期没有课程" else "本周没有课程",
                            color = SuesColors.TertiaryText,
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
                .suesScreenBackground()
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
                        color = SuesColors.SecondaryText,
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
                                    color = SuesColors.SecondaryText,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                        Text(
                            "累计 GPA ${formatGpa(AcademicMetrics.gpa(scores))}",
                            color = SuesColors.Primary,
                            fontSize = 12.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(
                            if (activeSemester == currentSemester) "本学期" else "所选学期",
                            color = SuesColors.SecondaryText,
                            fontSize = 11.sp,
                        )
                        Text(
                            "GPA ${formatGpa(AcademicMetrics.gpa(selectedScores))}",
                            color = SuesColors.Success,
                            fontSize = 11.sp,
                        )
                        Text(
                            "已评学分 ${formatCredit(AcademicMetrics.credits(selectedScores))}",
                            color = SuesColors.SecondaryText,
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
                        color = SuesColors.SecondaryText,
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
                                        if (active) SuesColors.NavActive
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable { selectedSemester = semester }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    semester,
                                    color = if (active) SuesColors.Primary else SuesColors.SecondaryText,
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
                            color = SuesColors.SecondaryText,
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
                                color = SuesColors.Primary,
                                fontSize = 11.sp,
                            )
                        }
                        selectedScores.forEachIndexed { index, score ->
                            if (index > 0) HorizontalDivider(color = SuesColors.Divider)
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
                color = SuesColors.TertiaryText,
                fontSize = 9.sp,
            )
        }
        Text(
            score.grade.ifBlank { if (score.evaluated) "—" else "待评教" },
            color = if (score.evaluated) SuesColors.PrimaryText else SuesColors.Notice,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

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
                .suesScreenBackground()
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
                        color = SuesColors.SecondaryText,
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
                    color = SuesColors.SecondaryText,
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
                                color = SuesColors.Secondary,
                                fontSize = 10.sp,
                            )
                        }
                        Text(exam.time, color = SuesColors.Primary, fontSize = 12.sp)
                        Text(
                            exam.location,
                            color = SuesColors.SecondaryText,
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
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            nowMillis = System.currentTimeMillis()
        }
    }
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
                .suesScreenBackground()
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
                        color = if (snapshot == null) SuesColors.Notice else SuesColors.Success,
                        fontSize = 11.sp,
                    )
                    Text(
                        "独立会话，不保存密码；下拉刷新。",
                        color = SuesColors.SecondaryText,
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
                            color = SuesColors.TertiaryText,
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
                    nowMillis = nowMillis,
                )
            }
            item {
                LearningSection(
                    title = "考试",
                    items = exams,
                    emptyText = "暂无待考或待查看考试",
                    nowMillis = nowMillis,
                )
            }
            item {
                LearningSection(
                    title = "签到",
                    items = signIns,
                    emptyText = "暂无进行中或近期签到",
                    nowMillis = nowMillis,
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
                .suesScreenBackground()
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
                .suesScreenBackground()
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
                        color = SuesColors.Notice,
                        fontSize = 11.sp,
                    )
                    Text(
                        "测试功能可能受短信模板变化影响；短信正文不会保存。",
                        color = SuesColors.SecondaryText,
                        fontSize = 9.sp,
                    )
                    if (viewModel.expressMessage.isNotBlank()) {
                        Text(
                            viewModel.expressMessage,
                            color = SuesColors.Primary,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
            if (pending.isNotEmpty()) {
                item {
                    Text(
                        "${pending.size} 件待取",
                        color = SuesColors.SecondaryText,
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
                    color = SuesColors.Primary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (parcel.source.isNotBlank() && parcel.source != parcel.courier) {
                    Text(
                        "通知来源：${parcel.source}",
                        color = SuesColors.TertiaryText,
                        fontSize = 9.sp,
                    )
                }
            }
            if (parcel.picked) {
                Text("已取", color = SuesColors.TertiaryText, fontSize = 10.sp)
            }
        }
        Text("货架号", color = SuesColors.SecondaryText, fontSize = 9.sp)
        Text(
            parcel.shelfCode,
            fontSize = 24.sp,
            fontFamily = FontFamily.Serif,
            color = if (parcel.picked) SuesColors.TertiaryText else SuesColors.PrimaryText,
        )
        Text(parcel.location, color = SuesColors.SecondaryText, fontSize = 11.sp)
        if (parcel.deadline.isNotBlank()) {
            Text(
                "请在 ${parcel.deadline} 前取件",
                color = SuesColors.Notice,
                fontSize = 10.sp,
            )
        }
        Text(
            "收到 ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(parcel.receivedAt))}",
            color = SuesColors.TertiaryText,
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
    nowMillis: Long,
) {
    CardBlock {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (items.isNotEmpty()) {
                Text("${items.size} 项", color = SuesColors.Primary, fontSize = 10.sp)
            }
        }
        if (items.isEmpty()) {
            Text(emptyText, color = SuesColors.TertiaryText, fontSize = 11.sp)
        } else {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = SuesColors.Divider)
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
                                        SuesColors.Secondary
                                    item.active -> SuesColors.Primary
                                    else -> SuesColors.TertiaryText
                                }
                            ),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(item.title.ifBlank { item.kind.label }, fontSize = 13.sp)
                        Text(
                            listOf(item.course, item.status).filter(String::isNotBlank)
                                .joinToString(" · "),
                            color = if (item.active) SuesColors.Success else SuesColors.SecondaryText,
                            fontSize = 10.sp,
                        )
                        item.eventAt?.let { eventAt ->
                            val pastLabel = when (item.kind) {
                                LearningItemKind.HOMEWORK -> "已截止"
                                LearningItemKind.SIGN_IN -> "签到已结束"
                                LearningItemKind.EXAM -> "考试已开始"
                            }
                            val deadlinePrefix = when (item.kind) {
                                LearningItemKind.HOMEWORK -> "截止"
                                LearningItemKind.SIGN_IN -> "结束"
                                LearningItemKind.EXAM -> "开始"
                            }
                            Text(
                                "$deadlinePrefix ${formatMonthDayTime(eventAt)}",
                                color = SuesColors.PrimaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                remainingTimeLabel(
                                    eventAt = eventAt,
                                    nowMillis = nowMillis,
                                    pastLabel = pastLabel,
                                ),
                                color = if (eventAt > nowMillis) {
                                    SuesColors.Primary
                                } else {
                                    SuesColors.TertiaryText
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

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
                DetailLine("课程代码", course.courseCode.ifBlank { "未提供" })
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
                    HorizontalDivider(color = SuesColors.Divider)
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
                        HorizontalDivider(color = SuesColors.Divider)
                        Text("学时构成", color = SuesColors.Primary, fontSize = 11.sp)
                        components.forEach { (label, value) ->
                            DetailLine("${label}学时", formatCourseNumber(value!!))
                        }
                    }
                }
            }
        },
        confirmButton = {
            DialogDismissButton("关闭", onClick = onDismiss)
        },
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.width(76.dp), color = SuesColors.SecondaryText, fontSize = 11.sp)
        Text(value, modifier = Modifier.weight(1f), fontSize = 11.sp)
    }
}

private fun formatCourseNumber(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

@Composable
private fun ScheduleScopeSelector(
    showWholeSemester: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SuesColors.SurfaceVariant)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(false to "本周", true to "全学期").forEach { (wholeSemester, label) ->
            val selected = showWholeSemester == wholeSemester
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SuesColors.PrimaryContainer else Color.Transparent)
                    .clickable { onSelect(wholeSemester) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) SuesColors.Primary else SuesColors.SecondaryText,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    courses: List<CourseScheduleEntry>,
    onCourseClick: (CourseScheduleEntry) -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
    val rowHeight = 50.dp
    val headerHeight = 34.dp
    val lineColor = SuesColors.Divider
    val scroll = rememberScrollState()
    val blocks = CourseTimetableLayout.blocks(courses)
    var rotationTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(blocks) {
        if (blocks.none { it.entries.size > 1 }) return@LaunchedEffect
        while (true) {
            delay(ROTATION_INTERVAL_MS)
            rotationTick++
        }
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
                    .background(SuesColors.SurfaceVariant)
                    .border(0.5.dp, lineColor),
                contentAlignment = Alignment.Center,
            ) {
                Text("节次", fontSize = 9.sp, color = SuesColors.SecondaryText)
            }
            weekdays.forEachIndexed { index, day ->
                Box(
                    modifier = Modifier
                        .offset(x = periodWidth + dayWidth * index.toFloat())
                        .width(dayWidth)
                        .height(headerHeight)
                        .background(SuesColors.SurfaceVariant)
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
                            Text(it, fontSize = 6.sp, color = SuesColors.TertiaryText)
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
            blocks.forEach { block ->
                val blockHeight = rowHeight * (block.endPeriod - block.startPeriod + 1) - 3.dp
                val entries = block.entries
                val overlapping = entries.size > 1
                val rotationOffset = block.day * 7 + block.startPeriod
                val current = entries[(rotationTick + rotationOffset) % entries.size]
                Box(
                    modifier = Modifier
                        .offset(
                            x = periodWidth + dayWidth * block.day.toFloat() + 1.5.dp,
                            y = headerHeight + rowHeight * (block.startPeriod - 1).toFloat() + 1.5.dp,
                        )
                        .width(dayWidth - 3.dp)
                        .height(blockHeight),
                ) {
                    AnimatedContent(
                        targetState = current,
                        transitionSpec = { rotationCardTransform(reduceMotion) },
                        label = "timetable-course-rotation",
                    ) { visibleCourse ->
                        val color = courseColor(visibleCourse.course)
                        val timeText = ClassTimeTable.forPeriods(
                            visibleCourse.periods,
                            visibleCourse.room,
                        )?.let {
                            "${it.start}\n${it.end}"
                        }.orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    androidx.compose.ui.graphics.lerp(
                                        SuesColors.Surface,
                                        color,
                                        0.18f,
                                    ),
                                )
                                .border(
                                    1.dp,
                                    color.copy(alpha = 0.88f),
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { onCourseClick(visibleCourse) }
                                .padding(2.dp),
                            verticalArrangement = Arrangement.Top,
                        ) {
                            Text(
                                visibleCourse.course,
                                fontSize = 7.sp,
                                lineHeight = 8.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (timeText.isNotBlank()) {
                                Text(
                                    timeText,
                                    fontSize = 6.sp,
                                    color = SuesColors.TertiaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                visibleCourse.room,
                                fontSize = 6.sp,
                                color = SuesColors.MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (overlapping) {
                                val position = entries.indexOf(visibleCourse) + 1
                                Text(
                                    "$position/${entries.size}",
                                    modifier = Modifier.align(Alignment.End),
                                    color = SuesColors.Warning,
                                    fontSize = 6.sp,
                                )
                            }
                        }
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

@Composable
private fun courseColor(course: String): Color {
    val colors = listOf(
        SuesColors.Primary,
        SuesColors.Success,
        SuesColors.Notice,
        SuesColors.Warning,
        SuesColors.AccentRed,
    )
    return colors[(course.hashCode() and Int.MAX_VALUE) % colors.size]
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
                    color = SuesColors.SecondaryText,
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
            DialogDismissButton("取消", onClick = onDismiss)
        },
    )
}

@Composable
private fun SideNavigation(
    selected: Page,
    pages: List<Page>,
    onSelect: (Page) -> Unit,
) {
    val homePage = pages.firstOrNull { it == Page.HOME }
    // v1.3：侧栏宽度按屏幕断点收敛（240dp 过宽，挤占主内容区）。
    // 在容器宽度处修正，不靠改文字或 padding 蒙混。
    val sidebarWidth = SuesDesignTokens.Space.sidebarWidth(
        LocalConfiguration.current.screenWidthDp,
    )
    LazyColumn(
        modifier = Modifier
            .width(sidebarWidth)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    listOf(SuesColors.SurfaceTop, SuesColors.Surface),
                )
            )
            .border(1.dp, SuesColors.CardOutline)
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "navigation-header") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(SuesColors.Primary),
                    )
                    Spacer(Modifier.width(7.dp))
                    Column {
                        Text(
                            "SUES",
                            color = SuesColors.PrimaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("校园速查", color = SuesColors.TertiaryText, fontSize = 12.sp)
                    }
                }
                Text(
                    "排序在工具箱",
                    color = SuesColors.TertiaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = SuesColors.Divider)
            }
        }
        if (homePage != null) {
            item(key = homePage.name) {
                SideNavItem(homePage.label, selected == homePage) { onSelect(homePage) }
            }
        }
        pages.filterNot {
            it == Page.HOME || it == Page.TOOLBOX || it == Page.ACCOUNT
        }.forEach { page ->
            item(key = page.name) {
                SideNavItem(page.label, page == selected) { onSelect(page) }
            }
        }
        item(key = "navigation-footer-divider") {
            Column {
                HorizontalDivider(color = SuesColors.Divider)
                Spacer(Modifier.height(3.dp))
            }
        }
        pages.filter { it == Page.TOOLBOX || it == Page.ACCOUNT }.forEach { page ->
            item(key = page.name) {
                SideNavItem(page.label, page == selected) { onSelect(page) }
            }
        }
    }
}

@Composable
private fun SideNavItem(label: String, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(SuesDesignTokens.Radius.SidebarItem)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SuesDesignTokens.Touch.MinTarget)
            .clip(shape)
            .then(
                if (active) {
                    Modifier
                        .background(SuesColors.PrimaryContainer)
                        .border(1.dp, SuesColors.Primary.copy(alpha = 0.45f), shape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.AccentBar))
                .background(if (active) SuesColors.Primary else Color.Transparent),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            label,
            color = if (active) SuesColors.Primary else SuesColors.NavInactive,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            // v1.3：188dp 起即可完整容纳最长 4 字标签，单行显示且不依赖省略号。
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CardContent(card: CampusCard) {
    Text(
        card.balance.setScale(2, RoundingMode.HALF_UP).toPlainString(),
        fontSize = 42.sp,
        fontFamily = FontFamily.Serif,
    )
    Text("校园卡余额 · 元", color = SuesColors.SecondaryText, fontSize = 12.sp)
    card.cardNumber?.let { Text("卡号  ${maskCardNumber(it)}", fontSize = 12.sp) }
    Text(
        "更新时间  ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(card.fetchedAt))}",
        fontSize = 10.sp,
        color = SuesColors.TertiaryText,
    )
    HorizontalDivider(color = SuesColors.Divider)
    Text("本月交易", fontWeight = FontWeight.Medium)
    if (card.transactions.isEmpty()) {
        Text("没有读取到消费记录", color = SuesColors.SecondaryText, fontSize = 12.sp)
        return
    }
    Text("共 ${card.transactions.size} 笔", color = SuesColors.TertiaryText, fontSize = 10.sp)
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
                    color = if (total.signum() >= 0) SuesColors.Success else SuesColors.PrimaryText,
                    fontSize = 12.sp,
                )
            }
        }
    }
    HorizontalDivider(color = SuesColors.Divider)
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
                    color = SuesColors.TertiaryText,
                    fontSize = 10.sp,
                )
            }
            Text(
                transaction.amount?.let { "${formatSigned(it)} 元" } ?: "金额未识别",
                color = if (transaction.isExpense) SuesColors.MutedText else SuesColors.Success,
                fontSize = 12.sp,
            )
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
                    color = SuesColors.SecondaryText,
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
            DialogDismissButton("取消", onClick = onDismiss)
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
                    color = SuesColors.Notice,
                    fontSize = 11.sp,
                )
                if (viewModel.message.isNotBlank()) {
                    Text(viewModel.message, color = SuesColors.Notice, fontSize = 11.sp)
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
        confirmButton = { DialogDismissButton("关闭", onClick = onDismiss) },
    )
}

@Composable
private fun LaundryLoginDialog(viewModel: CampusViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var loginAttempted by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel.laundryLoggedIn, viewModel.laundryBusy, loginAttempted) {
        if (loginAttempted && viewModel.laundryLoggedIn && !viewModel.laundryBusy) {
            Toast.makeText(context, "U净登录成功", Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("登录 U净") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "短信登录；凭证仅存本机，可能使官方 App 下线。",
                    color = SuesColors.Notice,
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
                        color = if (viewModel.laundryMessage.contains("已发送")) SuesColors.Success
                        else SuesColors.Notice,
                        fontSize = 11.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.sendLaundryCode(phone) },
                        enabled = !viewModel.laundryBusy && phone.length >= 6,
                    ) { Text(if (viewModel.laundryCodeSent) "重新发送" else "发送验证码") }
                    Button(
                        onClick = {
                            loginAttempted = true
                            viewModel.loginLaundry(phone, code)
                        },
                        enabled = !viewModel.laundryBusy && phone.length >= 6 && code.length >= 4,
                    ) { Text(if (viewModel.laundryBusy) "连接中…" else "登录") }
                }
            }
        },
        confirmButton = { DialogDismissButton("关闭", onClick = onDismiss) },
    )
}

@Composable
private fun CardBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spec = com.sues.campusassistant.ui.theme.surfaceSpec(
        com.sues.campusassistant.ui.theme.SurfaceKind.SECTION_CARD
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = spec.elevation,
                shape = spec.shape,
                ambientColor = spec.ambientColor,
                spotColor = spec.spotColor,
            )
            .clip(spec.shape)
            .background(spec.brush)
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

private fun maskCardNumber(value: String): String =
    if (value.length <= 4) value else "**** ${value.takeLast(4)}"

private fun openAccessibilitySettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(
            context,
            "若无障碍开关不可用，请在应用信息右上角允许受限设置",
            Toast.LENGTH_LONG,
        ).show()
    }
    context.startActivity(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun openAppDetails(context: Context) {
    context.startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
