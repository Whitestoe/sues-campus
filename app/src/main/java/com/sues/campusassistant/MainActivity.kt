package com.sues.campusassistant

import androidx.compose.ui.res.stringResource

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
import androidx.annotation.StringRes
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.repeatOnLifecycle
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
import com.sues.campusassistant.ui.dialogs.AcademicCredentialDialog
import com.sues.campusassistant.ui.dialogs.FeedbackDialog
import com.sues.campusassistant.ui.dialogs.LaundryLoginDialog
import com.sues.campusassistant.ui.dialogs.LoginDialog
import com.sues.campusassistant.ui.dialogs.RoomConfigDialog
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
import com.sues.campusassistant.ui.motion.FeedbackMotion
import com.sues.campusassistant.ui.motion.rememberReduceMotion
import com.sues.campusassistant.ui.motion.rotationCardTransform
import com.sues.campusassistant.ui.motion.ROTATION_INTERVAL_MS
import com.sues.campusassistant.ui.schedule.courseColor
import com.sues.campusassistant.ui.schedule.formatCourseNumber
import com.sues.campusassistant.ui.theme.SuesColors
import com.sues.campusassistant.ui.theme.DialogDismissButton
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import com.sues.campusassistant.ui.theme.suesScreenBackground
import com.sues.campusassistant.ui.update.AndroidUpdateHost
import com.sues.campusassistant.ui.webshortcuts.WebShortcutsPage
import com.sues.campusassistant.data.VpnStatus
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.AcademicTerm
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

private enum class Page(@StringRes val labelRes: Int) {
    HOME(R.string.str_0241),
    CAMPUS_CARD(R.string.str_0185),
    ACADEMIC(R.string.str_0242),
    GRADES(R.string.str_0213),
    EXAMS(R.string.str_0211),
    DELIVERY(R.string.str_0243),
    LEARNING(R.string.str_0224),
    WEBSITES(R.string.str_0115),
    LAUNDRY(R.string.str_0124),
    TOOLBOX(R.string.str_0244),
    ACCOUNT(R.string.str_0245),
    APPEARANCE(R.string.str_0246),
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

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageSettings.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageSettings.applyTo(this)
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
                    if (viewModel.storageReady) {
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
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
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

/**
 * 自适应顶栏，替代固定 64dp 高度的 Material3 单行 TopAppBar：
 * 大字体下标题/副标题换行时由内容撑开高度，不再被裁切。
 * 配色、状态栏内边距、导航图标与操作区的排布与原 TopAppBar 保持一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdaptiveTopBar(
    navigationIcon: @Composable () -> Unit,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    containerColor: Color,
    titleContentColor: Color,
    showNavigationIcon: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .heightIn(min = 64.dp)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationIcon()
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = if (showNavigationIcon) 0.dp else 12.dp,
                    end = 4.dp,
                    top = 4.dp,
                    bottom = 4.dp,
                ),
        ) {
            CompositionLocalProvider(
                LocalContentColor provides titleContentColor,
                LocalTextStyle provides MaterialTheme.typography.titleLarge,
            ) {
                title()
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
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
    // 待授权的请求必须跨越旋转/进程重建：用可保存的 String 记录请求（"" = 仅连接 VPN，
    // null = 没有待确认的请求），避免把尚未确认的 mode 提前写入持久化存储而被服务自动消费。
    var vpnAccessibilityPromptVisible by rememberSaveable { mutableStateOf(false) }
    var pendingVpnModeName by rememberSaveable { mutableStateOf<String?>(null) }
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
    // 任意子页面按返回先回首页；首页再按返回才退出应用。
    // 抽屉打开时只消费“关闭抽屉”，不能同时触发页面导航；未打开时这两个才生效。
    BackHandler(enabled = !navigationVisible && page != Page.HOME) {
        pageName = Page.HOME.name
    }
    BackHandler(enabled = !navigationVisible && page == Page.APPEARANCE) {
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

    LaunchedEffect(lifecycleOwner) {
        // 只在界面可见时轮询 VPN 状态，退到后台就停，避免无意义的常驻计时器。
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                vpnConnected = VpnStatus.isConnected(context)
                delay(10_000)
            }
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
            pendingVpnModeName = mode?.name.orEmpty()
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
                            AcademicSyncStatus.forceStop()
                            Toast.makeText(context, context.getString(R.string.str_0247),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                    return@launch
                }
                delay(250)
            }
            Toast.makeText(context, context.getString(R.string.str_0248),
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
            Toast.makeText(context, context.getString(R.string.str_0126), Toast.LENGTH_SHORT).show()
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
        val current = viewModel.message
        if (current.isNotBlank()) {
            delay(3_000)
            // 3 秒内又来了新提示时不要把它清掉：只有内容仍是启动时那条才清除。
            if (viewModel.message == current) viewModel.clearMessage()
        }
    }
    LaunchedEffect(viewModel.automationStatus) {
        val current = viewModel.automationStatus
        if (current.isNotBlank()) {
            delay(4_000)
            if (viewModel.automationStatus == current) viewModel.clearAutomationStatus()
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
            val showNavigationIcon = !persistentNavigation && !(page == Page.HOME && layoutMode)
            AdaptiveTopBar(
                navigationIcon = {
                    if (showNavigationIcon) {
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
                            stringResource(page.labelRes),
                            fontSize = SuesDesignTokens.Type.PageTitle,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(R.string.str_0249),
                            fontSize = SuesDesignTokens.Type.PageSubtitle,
                            color = SuesColors.SecondaryText,
                        )
                    }
                },
                actions = {
                    if (page == Page.HOME && !layoutMode) {
                        TextButton(onClick = { layoutMode = true }) {
                            Text(stringResource(R.string.str_0250), fontSize = 12.sp)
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
                                            stringResource(R.string.str_0251)
                                        AcademicSyncStatus.label == "断开 VPN" ->
                                            stringResource(R.string.str_0252)
                                        AcademicSyncStatus.progress in 1..99 ->
                                            "${AcademicSyncStatus.label} ${AcademicSyncStatus.progress}%"
                                        else -> "${AcademicSyncStatus.label}同步…"
                                    }
                                } else {
                                    stringResource(R.string.str_0253)
                                },
                                fontSize = 12.sp,
                                color = SuesColors.SecondaryText,
                            )
                        }
                    }
                },
                containerColor = SuesColors.BackgroundTop.copy(
                    alpha = if (viewModel.appearance.backgroundMode == BackgroundMode.IMAGE) 0.86f else 1f
                ),
                titleContentColor = SuesColors.PrimaryText,
                showNavigationIcon = showNavigationIcon,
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
                                Toast.makeText(context, context.getString(R.string.str_0254), Toast.LENGTH_SHORT).show()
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
            // 侧栏展开时不加任何遮罩：既不要黑幕淡入，也不要方形水波纹，
            // 只留一层透明的点击接收层，点空白处收回侧栏。
            if (!persistentNavigation && navigationVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures { navigationVisible = false }
                        },
                )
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
            title = { Text(stringResource(R.string.str_0255)) },
            text = {
                Text(
                    stringResource(R.string.str_0256)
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
                ) { Text(stringResource(R.string.str_0257)) }
            },
            dismissButton = {
                DialogDismissButton(stringResource(R.string.str_0011), onClick = { clearDataConfirmVisible = false })
            },
        )
    }
    if (vpnAccessibilityPromptVisible) {
        AlertDialog(
            onDismissRequest = {
                vpnAccessibilityPromptVisible = false
                ElectricityAutomationStore.writePendingVpnResume(context, false)
                ElectricityAutomationStore.writePendingVpnMode(context, "")
                pendingVpnModeName = null
            },
            title = { Text(stringResource(R.string.str_0157)) },
            text = {
                Text(
                    stringResource(R.string.str_0258) +
                        stringResource(R.string.str_0259) +
                        stringResource(R.string.str_0260)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vpnAccessibilityPromptVisible = false
                        pendingVpnModeName?.let {
                            ElectricityAutomationStore.writePendingVpnMode(context, it)
                        }
                        pendingVpnModeName = null
                        ElectricityAutomationStore.writePendingVpnResume(context, true)
                        openAccessibilitySettings(context)
                    }
                ) { Text(stringResource(R.string.str_0159)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        vpnAccessibilityPromptVisible = false
                        pendingVpnModeName?.let {
                            ElectricityAutomationStore.writePendingVpnMode(context, it)
                        }
                        pendingVpnModeName = null
                        ElectricityAutomationStore.writePendingVpnResume(context, true)
                        openAppDetails(context)
                    }
                ) { Text(stringResource(R.string.str_0160)) }
            },
        )
    }
    if (restrictedSettingsGuideVisible) {
        AlertDialog(
            onDismissRequest = {
                restrictedSettingsGuideVisible = false
                ElectricityAutomationStore.markRestrictedSettingsGuideShown(context)
            },
            title = { Text(stringResource(R.string.str_0261)) },
            text = {
                Text(
                    stringResource(R.string.str_0262) +
                        stringResource(R.string.str_0263)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        restrictedSettingsGuideVisible = false
                        ElectricityAutomationStore.markRestrictedSettingsGuideShown(context)
                        openAppDetails(context)
                    }
                ) { Text(stringResource(R.string.str_0264)) }
            },
            dismissButton = {
                DialogDismissButton(
                    text = stringResource(R.string.str_0182),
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
            title = { Text(stringResource(R.string.str_0265)) },
            text = {
                Text(stringResource(R.string.str_0266))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissReloginPrompt()
                        pageName = Page.ACCOUNT.name
                        loginVisible = true
                    }
                ) { Text(stringResource(R.string.str_0267)) }
            },
            dismissButton = {
                DialogDismissButton(stringResource(R.string.str_0182), onClick = viewModel::dismissReloginPrompt)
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
    SuesPullRefreshBox(
        isSyncing = viewModel.laundryBusy,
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
                    Text(stringResource(R.string.str_0124), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (viewModel.laundryLoggedIn) {
                            stringResource(R.string.str_0268)
                        } else {
                            stringResource(R.string.str_0269)
                        },
                        color = if (viewModel.laundryLoggedIn) SuesColors.Success
                        else SuesColors.Notice,
                        fontSize = 11.sp,
                    )
                    Text(
                        stringResource(R.string.str_0270),
                        color = SuesColors.SecondaryText,
                        fontSize = 9.sp,
                    )
                    if (!viewModel.laundryLoggedIn) {
                        Button(onClick = onAccounts) { Text(stringResource(R.string.str_0271)) }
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
                        stringResource(R.string.str_0668, selectedKind.label),
                        color = SuesColors.SecondaryText,
                        fontSize = 10.sp,
                    )
                    Text(
                        "¥${monthlyAmount.setScale(2, RoundingMode.HALF_UP)}",
                        fontSize = 22.sp,
                    )
                    Text(
                        stringResource(R.string.str_0669, selectedRecords.size),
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
                        stringResource(R.string.str_0670, selectedKind.label),
                        color = SuesColors.SecondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (selectedRecords.isEmpty()) {
                    item {
                        CardBlock {
                            Text(stringResource(R.string.str_0671, selectedKind.label), fontWeight = FontWeight.SemiBold)
                            Text(
                                stringResource(R.string.str_0272),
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
                order.title.ifBlank { stringResource(R.string.str_0273) },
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
            formatMonthDayTime(order.createdAt),
            color = SuesColors.TertiaryText,
            fontSize = 10.sp,
        )
        order.amountText?.let {
            Text(it, color = SuesColors.Success, fontSize = 10.sp)
        }
        Text(
            stringResource(R.string.str_0672, order.id.drop(1).takeLast(6)),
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
            if (enabled) stringResource(R.string.str_0274) else stringResource(R.string.str_0275),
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
                AccountSectionTitle(stringResource(R.string.str_0012))
                AccountStatusText(
                    text = if (viewModel.hasAcademicCredentials) {
                        stringResource(R.string.str_0673, viewModel.academicUsername)
                    } else {
                        stringResource(R.string.str_0276)
                    },
                    active = viewModel.hasAcademicCredentials,
                )
                AccountDescription(
                    stringResource(R.string.str_0277),
                )
                AccountSecondaryButton(
                    text = stringResource(R.string.str_0278),
                    onClick = onConfigureAcademic,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            CardBlock {
                val snapshot = viewModel.learningSnapshot
                AccountSectionTitle(stringResource(R.string.str_0224))
                AccountStatusText(
                    text = if (snapshot == null) stringResource(R.string.str_0674) else {
                        snapshot.displayName.takeIf(String::isNotBlank) ?: stringResource(R.string.str_0279)
                    },
                    active = snapshot != null,
                )
                AccountDescription(
                    stringResource(R.string.str_0280),
                )
                if (snapshot == null) {
                    AccountPrimaryButton(
                        text = stringResource(R.string.str_0281),
                        onClick = onLearning,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = stringResource(R.string.str_0282),
                            onClick = onLearning,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = stringResource(R.string.str_0283),
                            onClick = onLogoutLearning,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle(stringResource(R.string.str_0121))
                val connected = viewModel.loggedIn && !viewModel.cardNeedsLogin
                AccountStatusText(
                    text = when {
                        viewModel.cardNeedsLogin -> stringResource(R.string.str_0284)
                        viewModel.loggedIn -> stringResource(R.string.str_0285)
                        else -> stringResource(R.string.str_0286)
                    },
                    active = connected,
                )
                if (viewModel.loggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = stringResource(R.string.str_0267),
                            onClick = onLogin,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = stringResource(R.string.str_0287),
                            onClick = viewModel::disconnect,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    AccountPrimaryButton(
                        text = stringResource(R.string.str_0288),
                        onClick = onLogin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AccountDescription(stringResource(R.string.str_0289))
            }
        }
        item {
            CardBlock {
                AccountSectionTitle(stringResource(R.string.str_0124))
                AccountStatusText(
                    text = if (viewModel.laundryLoggedIn) {
                        stringResource(R.string.str_0675, viewModel.laundryPhoneMasked)
                    } else {
                        stringResource(R.string.str_0290)
                    },
                    active = viewModel.laundryLoggedIn,
                )
                AccountDescription(
                    stringResource(R.string.str_0291),
                )
                if (viewModel.laundryLoggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountSecondaryButton(
                            text = stringResource(R.string.str_0267),
                            onClick = onLaundryLogin,
                            enabled = !viewModel.laundryBusy,
                            modifier = Modifier.weight(1f),
                        )
                        AccountDangerButton(
                            text = stringResource(R.string.str_0292),
                            onClick = viewModel::logoutLaundry,
                            enabled = !viewModel.laundryBusy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    AccountPrimaryButton(
                        text = stringResource(R.string.str_0031),
                        onClick = onLaundryLogin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle(stringResource(R.string.str_0123))
                AccountStatusText(
                    text = if (vpnConnected) stringResource(R.string.str_0293) else stringResource(R.string.str_0294),
                    active = vpnConnected,
                )
                AccountDescription(
                    stringResource(R.string.str_0295),
                )
                if (!viewModel.accessibilityEnabled) {
                    Text(
                        stringResource(R.string.str_0296),
                        color = SuesColors.Notice,
                        fontSize = 10.sp,
                    )
                }
                if (vpnConnected) {
                    AccountDangerButton(
                        text = stringResource(R.string.str_0297),
                        onClick = onDisconnectVpn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AccountPrimaryButton(
                        text = stringResource(R.string.str_0298),
                        onClick = onConnectVpn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            CardBlock {
                AccountSectionTitle(stringResource(R.string.str_0299))
                AccountDescription(
                    stringResource(R.string.str_0300),
                )
                AccountDangerButton(
                    text = stringResource(R.string.str_0301),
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
            Toast.makeText(context, context.getString(R.string.str_0302), Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        if (!viewModel.appNotificationsAllowed) {
            Toast.makeText(context, context.getString(R.string.str_0303), Toast.LENGTH_SHORT).show()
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
            Toast.makeText(context, context.getString(R.string.str_0304),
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
            Toast.makeText(context, context.getString(R.string.str_0305),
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
            if (granted) context.getString(R.string.str_0306) else context.getString(R.string.str_0307),
            Toast.LENGTH_SHORT,
        ).show()
    }
    val openLearningMonitorNotificationSettings = {
        Toast.makeText(context, context.getString(R.string.str_0308),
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
                    Toast.makeText(context, context.getString(R.string.str_0309), Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.updateLearningMonitor(false)
            Toast.makeText(context, context.getString(R.string.str_0310),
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
                Text(stringResource(R.string.str_0244), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0311),
                    color = SuesColors.SecondaryText,
                    fontSize = 11.sp,
                )
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0312), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.str_0313), fontSize = 13.sp)
                        Text(stringResource(R.string.str_0314), color = SuesColors.SecondaryText, fontSize = 10.sp)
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
                        Text(stringResource(R.string.str_0315), fontSize = 13.sp)
                        Text(
                            stringResource(R.string.str_0316),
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
                        Text(stringResource(R.string.str_0317), fontSize = 13.sp)
                        Text(stringResource(R.string.str_0318), color = SuesColors.SecondaryText, fontSize = 10.sp)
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
                        Text(stringResource(R.string.str_0319), fontSize = 13.sp)
                        Text(
                            stringResource(R.string.str_0320),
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
                        stringResource(R.string.str_0321),
                        color = SuesColors.Notice,
                        fontSize = 10.sp,
                    )
                    OutlinedButton(
                        onClick = { openExactAlarmSettings(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.str_0322))
                    }
                }
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0323), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0324),
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                TestFeatureToggle(
                    title = stringResource(R.string.str_0325),
                    description = stringResource(R.string.str_0326),
                    status = if (viewModel.electricityFeatureEnabled) {
                        stringResource(R.string.str_0327)
                    } else {
                        stringResource(R.string.str_0328)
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
                            Toast.makeText(context, context.getString(R.string.str_0329),
                                Toast.LENGTH_SHORT,
                            ).show()
                            onAccessibilitySettings()
                        }
                    },
                )
                if (viewModel.electricityFeatureEnabled) {
                    Text(
                        if (viewModel.accessibilityEnabled) {
                            stringResource(R.string.str_0330)
                        } else {
                            stringResource(R.string.str_0331)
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
                            stringResource(R.string.str_0676, viewModel.roomPath.joinToString(" / "))
                        } else {
                            stringResource(R.string.str_0332)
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
                        Text(stringResource(R.string.str_0333))
                    }
                }
                HorizontalDivider(color = SuesColors.Divider)
                TestFeatureToggle(
                    title = stringResource(R.string.str_0334),
                    description = stringResource(R.string.str_0335),
                    status = when {
                        !viewModel.expressSmsPermissionGranted ->
                            stringResource(R.string.str_0336)
                        viewModel.expressFeatureEnabled ->
                            stringResource(R.string.str_0337)
                        else -> stringResource(R.string.str_0328)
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
                    title = stringResource(R.string.str_0338),
                    description = stringResource(R.string.str_0339),
                    status = when {
                        viewModel.learningMonitorPendingEnable ->
                            stringResource(R.string.str_0340)
                        !viewModel.learningMonitorSmsGranted ->
                            stringResource(R.string.str_0341)
                        !viewModel.learningNotificationAccessGranted ->
                            stringResource(R.string.str_0342)
                        !viewModel.learningMonitorEnabled ->
                            stringResource(R.string.str_0328)
                        !viewModel.appNotificationsAllowed ->
                            stringResource(R.string.str_0343)
                        else -> stringResource(R.string.str_0344)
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
                Text(stringResource(R.string.str_0246), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0345),
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                Button(
                    onClick = onOpenAppearance,
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) { Text(stringResource(R.string.str_0346)) }
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0347), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0348),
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
                                        stringResource(navigationPage.labelRes),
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
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0349), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0350),
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionTile(
                        title = stringResource(R.string.str_0351),
                        detail = stringResource(R.string.str_0352),
                        enabled = viewModel.appNotificationsAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = openAppNotificationSettings,
                    )
                    PermissionTile(
                        title = stringResource(R.string.str_0353),
                        detail = stringResource(R.string.str_0354),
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
                        title = stringResource(R.string.str_0355),
                        detail = stringResource(R.string.str_0356),
                        enabled = viewModel.accessibilityEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = onAccessibilitySettings,
                    )
                    PermissionTile(
                        title = stringResource(R.string.str_0357),
                        detail = stringResource(R.string.str_0358),
                        enabled = viewModel.learningNotificationAccessGranted,
                        modifier = Modifier.weight(1f),
                        onClick = openLearningMonitorNotificationSettings,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionTile(
                        title = stringResource(R.string.str_0178),
                        detail = stringResource(R.string.str_0359),
                        enabled = viewModel.installUnknownAppsAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = openUnknownAppSettings,
                    )
                    PermissionTile(
                        title = stringResource(R.string.str_0360),
                        detail = stringResource(R.string.str_0361),
                        enabled = viewModel.exactAlarmAllowed,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                openExactAlarmSettings(context)
                            } else {
                                Toast.makeText(context, context.getString(R.string.str_0362),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }
                Text(
                    stringResource(R.string.str_0363),
                    color = SuesColors.Notice,
                    fontSize = 9.sp,
                )
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0364), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0365),
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                OutlinedButton(
                    onClick = onCheckUpdates,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                ) { Text(stringResource(R.string.str_0166)) }
            }
        }
        item {
            CardBlock {
                Text(stringResource(R.string.str_0002), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.str_0366),
                    color = SuesColors.SecondaryText,
                    fontSize = 10.sp,
                )
                OutlinedButton(
                    onClick = { feedbackVisible = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.str_0367))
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
    SuesPullRefreshBox(
        isSyncing = viewModel.busy,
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
                    Text(stringResource(R.string.str_0185), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            viewModel.cardNeedsLogin -> stringResource(R.string.str_0368)
                            viewModel.loggedIn -> stringResource(R.string.str_0369)
                            else -> stringResource(R.string.str_0370)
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
                            Text(stringResource(R.string.str_0371))
                        }
                    }
                }
            }
            item {
                CardBlock {
                    val card = viewModel.card
                    if (card == null) {
                        Text(stringResource(R.string.str_0372), fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.str_0373),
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
                delay(30_000)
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
    SuesPullRefreshBox(
        isSyncing = refreshing,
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
                        snapshot?.displayName?.takeIf(String::isNotBlank) ?: stringResource(R.string.str_0224),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (snapshot == null) stringResource(R.string.str_0677) else stringResource(R.string.str_0678),
                        color = if (snapshot == null) SuesColors.Notice else SuesColors.Success,
                        fontSize = 11.sp,
                    )
                    Text(
                        stringResource(R.string.str_0374),
                        color = SuesColors.SecondaryText,
                        fontSize = 10.sp,
                    )
                    if (snapshot == null) {
                        Button(
                            onClick = onAccounts,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.str_0371))
                        }
                    }
                    snapshot?.takeIf { it.fetchedAt > 0 }?.let {
                        Text(
                            stringResource(R.string.str_0679, formatMonthDayTime(it.fetchedAt)),
                            color = SuesColors.TertiaryText,
                            fontSize = 9.sp,
                        )
                    }
                }
            }
            item {
                LearningSection(
                    title = stringResource(R.string.str_0375),
                    items = homeworks,
                    emptyText = stringResource(R.string.str_0376),
                    nowMillis = nowMillis,
                )
            }
            item {
                LearningSection(
                    title = stringResource(R.string.str_0211),
                    items = exams,
                    emptyText = stringResource(R.string.str_0377),
                    nowMillis = nowMillis,
                )
            }
            item {
                LearningSection(
                    title = stringResource(R.string.str_0378),
                    items = signIns,
                    emptyText = stringResource(R.string.str_0379),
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
            Text(stringResource(R.string.str_0380), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenToolbox) {
                Text(stringResource(R.string.str_0381))
            }
        }
        return
    }
    val sections = expressParcelSections(viewModel.expressParcels, System.currentTimeMillis())
    val pending = sections.pending
    val completed = sections.completed
    val recent = pending + completed
    var showCompleted by rememberSaveable { mutableStateOf(false) }
    SuesPullRefreshBox(
        isSyncing = viewModel.expressBusy,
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
                    Text(stringResource(R.string.str_0334), fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (recent.isEmpty()) stringResource(R.string.str_0382)
                        else stringResource(R.string.str_0383),
                        color = SuesColors.Notice,
                        fontSize = 11.sp,
                    )
                    Text(
                        stringResource(R.string.str_0384),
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
                        stringResource(R.string.str_0680, pending.size),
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
                                stringResource(R.string.str_0681, completed.size)
                            } else {
                                stringResource(R.string.str_0682, completed.size)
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
                        stringResource(R.string.str_0683, parcel.source),
                        color = SuesColors.TertiaryText,
                        fontSize = 9.sp,
                    )
                }
            }
            if (parcel.picked) {
                Text(stringResource(R.string.str_0385), color = SuesColors.TertiaryText, fontSize = 10.sp)
            }
        }
        Text(stringResource(R.string.str_0386), color = SuesColors.SecondaryText, fontSize = 9.sp)
        Text(
            parcel.shelfCode,
            fontSize = 24.sp,
            color = if (parcel.picked) SuesColors.TertiaryText else SuesColors.PrimaryText,
        )
        Text(parcel.location, color = SuesColors.SecondaryText, fontSize = 11.sp)
        if (parcel.deadline.isNotBlank()) {
            Text(
                stringResource(R.string.str_0684, parcel.deadline),
                color = SuesColors.Notice,
                fontSize = 10.sp,
            )
        }
        Text(
            stringResource(R.string.str_0685, formatMonthDayTime(parcel.receivedAt)),
            color = SuesColors.TertiaryText,
            fontSize = 9.sp,
        )
        if (!parcel.picked && onMarkPicked != null) {
            Button(onClick = onMarkPicked) { Text(stringResource(R.string.str_0387)) }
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
                Text(stringResource(R.string.str_0686, items.size), color = SuesColors.Primary, fontSize = 10.sp)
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
                                LearningItemKind.HOMEWORK -> stringResource(R.string.str_0217)
                                LearningItemKind.SIGN_IN -> stringResource(R.string.str_0218)
                                LearningItemKind.EXAM -> stringResource(R.string.str_0219)
                            }
                            val deadlinePrefix = when (item.kind) {
                                LearningItemKind.HOMEWORK -> stringResource(R.string.str_0221)
                                LearningItemKind.SIGN_IN -> stringResource(R.string.str_0222)
                                LearningItemKind.EXAM -> stringResource(R.string.str_0223)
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


/**
 * 下拉刷新的进度圈只负责"手势反馈"：一旦真的开始刷新就收缩，
 * 长时间同步的进度统一交给右上角状态条，两者不再同时出现。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SuesPullRefreshBox(
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    var pulling by remember { mutableStateOf(false) }
    LaunchedEffect(pulling) {
        if (!pulling) return@LaunchedEffect
        kotlinx.coroutines.delay(500)
        pulling = false
    }
    LaunchedEffect(isSyncing) {
        if (isSyncing) pulling = false
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = pulling,
        onRefresh = {
            pulling = true
            onRefresh()
        },
        modifier = modifier,
        content = content,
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
    // 侧栏与页面共用圆角语言：只在右侧两个角收圆，左侧贴边不留缝。
    val panelShape = RoundedCornerShape(
        topEnd = SuesDesignTokens.Radius.Sheet,
        bottomEnd = SuesDesignTokens.Radius.Sheet,
    )
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(sidebarWidth)
            .shadow(elevation = 20.dp, shape = panelShape)
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    listOf(SuesColors.SurfaceTop, SuesColors.Surface),
                )
            )
            .border(1.dp, SuesColors.CardOutline, panelShape),
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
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
                        Text(stringResource(R.string.str_0388), color = SuesColors.TertiaryText, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = SuesColors.Divider)
            }
        }
        if (homePage != null) {
            item(key = homePage.name) {
                SideNavItem(stringResource(homePage.labelRes), selected == homePage) { onSelect(homePage) }
            }
        }
        pages.filterNot {
            it == Page.HOME || it == Page.TOOLBOX || it == Page.ACCOUNT
        }.forEach { page ->
            item(key = page.name) {
                SideNavItem(stringResource(page.labelRes), page == selected) { onSelect(page) }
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
                SideNavItem(stringResource(page.labelRes), page == selected) { onSelect(page) }
            }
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
            color = if (active) SuesColors.PrimaryText else SuesColors.NavInactive,
            fontSize = 13.sp,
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
    )
    Text(stringResource(R.string.str_0389), color = SuesColors.SecondaryText, fontSize = 12.sp)
    card.cardNumber?.let { Text(stringResource(R.string.str_0687, maskCardNumber(it)), fontSize = 12.sp) }
    Text(
        stringResource(R.string.str_0688, formatMonthDayTime(card.fetchedAt)),
        fontSize = 10.sp,
        color = SuesColors.TertiaryText,
    )
    HorizontalDivider(color = SuesColors.Divider)
    Text(stringResource(R.string.str_0390), fontWeight = FontWeight.Medium)
    if (card.transactions.isEmpty()) {
        Text(stringResource(R.string.str_0391), color = SuesColors.SecondaryText, fontSize = 12.sp)
        return
    }
    Text(stringResource(R.string.str_0689, card.transactions.size), color = SuesColors.TertiaryText, fontSize = 10.sp)
    TransactionCategory.entries.forEach { category ->
        val items = card.transactions.filter { it.category == category }
        if (items.isNotEmpty()) {
            val total = items.mapNotNull { it.amount }.fold(BigDecimal.ZERO, BigDecimal::add)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.str_0690, category.label, items.size), fontSize = 12.sp)
                Text(
                    stringResource(R.string.str_0691, formatSigned(total)),
                    color = if (total.signum() >= 0) SuesColors.Success else SuesColors.PrimaryText,
                    fontSize = 12.sp,
                )
            }
        }
    }
    HorizontalDivider(color = SuesColors.Divider)
    Text(stringResource(R.string.str_0392), fontWeight = FontWeight.Medium, fontSize = 12.sp)
    card.transactions.forEach { transaction ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(transaction.place, fontSize = 12.sp)
                Text(
                    "${transaction.time} · ${transaction.category.label} · ${if (transaction.isExpense) stringResource(R.string.str_0692) else stringResource(R.string.str_0693)}",
                    color = SuesColors.TertiaryText,
                    fontSize = 10.sp,
                )
            }
            Text(
                transaction.amount?.let { stringResource(R.string.str_0691, formatSigned(it)) } ?: stringResource(R.string.str_0193),
                color = if (transaction.isExpense) SuesColors.MutedText else SuesColors.Success,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
internal fun CardBlock(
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
        Toast.makeText(context, context.getString(R.string.str_0393),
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
    else Toast.makeText(context, context.getString(R.string.str_0394), Toast.LENGTH_SHORT).show()
}

private fun openPerfectCampus(context: Context) {
    val launch = context.packageManager.getLaunchIntentForPackage("com.newcapec.mobile.ncp")
    if (launch != null) context.startActivity(launch)
    else Toast.makeText(context, context.getString(R.string.str_0395), Toast.LENGTH_SHORT).show()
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
        Toast.makeText(context, context.getString(R.string.str_0396), Toast.LENGTH_SHORT).show()
    }
}

private fun openExactAlarmSettings(context: Context) {
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, context.getString(R.string.str_0397), Toast.LENGTH_SHORT).show()
        }
}
