package com.sues.campusassistant

import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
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
import com.sues.campusassistant.model.ExamStatus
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AcademicPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    var selectedCourse by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var selectedBlock by remember { mutableStateOf<List<CourseScheduleEntry>>(emptyList()) }
    var selectedBlockIndex by remember { mutableIntStateOf(0) }
    var showWholeSemester by rememberSaveable { mutableStateOf(false) }
    // 学期选择：默认教务给的当前学期，可以切到已同步的历史学期。
    var selectedTermId by rememberSaveable { mutableStateOf("") }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            currentDate = LocalDate.now()
        }
    }
    val terms = snapshot?.terms.orEmpty()
    val currentTermId = snapshot?.currentTermId.orEmpty()
    val activeTermId = selectedTermId
        .takeIf { id -> id.isNotBlank() && (terms.isEmpty() || terms.any { it.id == id }) }
        ?: currentTermId
    val activeTerm = terms.firstOrNull { it.id == activeTermId }
    val viewingHistory = activeTermId.isNotBlank() && activeTermId != currentTermId
    val semesterCourses = if (viewingHistory) {
        snapshot?.coursesByTerm?.get(activeTermId).orEmpty()
    } else {
        snapshot?.courses.orEmpty()
    }
    val startDate = if (viewingHistory) {
        activeTerm?.startDate?.takeIf(String::isNotBlank) ?: snapshot?.semesterStartDate
    } else {
        snapshot?.semesterStartDate
    }
    val currentWeek = AcademicRules.currentWeek(
        startDate,
        if (viewingHistory) 0 else snapshot?.currentWeek ?: 0,
        currentDate,
    )
    val currentWeekCourses = CourseTimetableLayout.coursesForWeek(semesterCourses, currentWeek)
    // 历史学期没有可靠的开学日期，直接按全学期展示，避免周次过滤把课程全部隐藏。
    val wholeSemesterView = showWholeSemester || viewingHistory
    val courses = if (wholeSemesterView) semesterCourses else currentWeekCourses
    val context = LocalContext.current
    SuesPullRefreshBox(
        isSyncing = AcademicSyncStatus.running,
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
                        if (viewingHistory) {
                            activeTerm?.name ?: stringResource(R.string.str_0034)
                        } else {
                            snapshot?.semester?.takeIf(String::isNotBlank) ?: stringResource(R.string.str_0035)
                        },
                        fontSize = 18.sp,
                    )
                    if (snapshot != null) {
                        Text(
                            buildString {
                                if (currentWeek > 0 && !viewingHistory) {
                                    append(stringResource(R.string.str_0626, currentWeek))
                                    append(" · ")
                                }
                                val courseCount = courses.map(CourseScheduleEntry::course).distinct().size
                                append(pluralStringResource(R.plurals.str_0627, courseCount, courseCount))
                                if (snapshot.fetchedAt > 0) {
                                    append(" · ")
                                    append(formatMonthDayTime(snapshot.fetchedAt))
                                }
                            },
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                    }
                    if (terms.size > 1) {
                        TermSelector(
                            terms = terms,
                            activeTermId = activeTermId,
                            currentTermId = currentTermId,
                            onSelect = { selectedTermId = it },
                        )
                    }
                    if (!viewingHistory) {
                        ScheduleScopeSelector(
                            showWholeSemester = showWholeSemester,
                            onSelect = { showWholeSemester = it },
                        )
                    }
                    Text(
                        if (viewingHistory) {
                            stringResource(R.string.str_0037)
                        } else if (showWholeSemester) {
                            stringResource(R.string.str_0038)
                        } else if (currentWeek <= 0) {
                            stringResource(R.string.str_0039)
                        } else if (viewModel.hasAcademicCredentials) {
                            stringResource(R.string.str_0040)
                        } else {
                            stringResource(R.string.str_0041)
                        },
                        color = SuesColors.TertiaryText,
                        fontSize = 12.sp,
                    )
                }
            }
            if (snapshot == null) {
                item {
                    CardBlock {
                        Text(stringResource(R.string.str_0042), fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.str_0043),
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                        if (!viewModel.hasAcademicCredentials) {
                            OutlinedButton(onClick = onAccounts) { Text(stringResource(R.string.str_0044)) }
                        }
                    }
                }
            } else {
                if (courses.isEmpty()) {
                    item {
                        Text(
                            if (viewingHistory) {
                                stringResource(R.string.str_0045)
                            } else if (showWholeSemester) {
                                stringResource(R.string.str_0046)
                            } else {
                                stringResource(R.string.str_0047)
                            },
                            color = SuesColors.TertiaryText,
                            fontSize = 12.sp,
                        )
                        if (viewingHistory) {
                            OutlinedButton(
                                onClick = {
                                    if (!AcademicSyncStatus.running) {
                                        context.startActivity(
                                            AcademicWebActivity.intent(
                                                context,
                                                AcademicSyncMode.COURSES,
                                            )
                                        )
                                    }
                                },
                            ) { Text(stringResource(R.string.str_0048)) }
                        }
                    }
                } else {
                    item {
                        TimetableGrid(
                            courses = courses,
                            onBlockClick = { entries, index ->
                                if (entries.size == 1) {
                                    selectedCourse = entries.first()
                                } else {
                                    selectedBlock = entries
                                    selectedBlockIndex = index
                                }
                            },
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
    if (selectedBlock.size > 1) {
        OverlappingCoursesDialog(
            entries = selectedBlock,
            initialIndex = selectedBlockIndex,
            onPick = { course ->
                selectedBlock = emptyList()
                selectedCourse = course
            },
            onDismiss = { selectedBlock = emptyList() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradesPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    val student = snapshot?.student
    val scores = snapshot?.scores.orEmpty()
    val grouped = remember(scores) {
        scores.groupBy(ScoreRecord::semester)
            .toList()
            .sortedByDescending { it.first }
    }
    val scoreSemesters = grouped.map { it.first }
    // 学期列表与课表/考试页共用同一份教务学期数据；旧缓存里没有 terms 时退回到成绩里的学期名。
    val termOptions = remember(snapshot?.terms, scoreSemesters) {
        snapshot?.terms.orEmpty().ifEmpty {
            scoreSemesters.map { AcademicTerm(id = it, name = it) }
        }
    }
    val currentSemester = snapshot?.semester.orEmpty()
    val currentTermId = snapshot?.currentTermId.orEmpty()
        .ifBlank { termOptions.firstOrNull { it.name == currentSemester }?.id.orEmpty() }
    var selectedTermId by rememberSaveable { mutableStateOf("") }
    val activeTermId = selectedTermId
        .takeIf { id -> id.isNotBlank() && termOptions.any { it.id == id } }
        ?: termOptions.firstOrNull { it.id == currentTermId }?.id
        ?: termOptions.firstOrNull()?.id.orEmpty()
    val activeTerm = termOptions.firstOrNull { it.id == activeTermId }
    val activeSemester = activeTerm?.name?.takeIf(String::isNotBlank)
        ?: currentSemester
    val selectedScores = scores.filter { it.semester == activeSemester }
    SuesPullRefreshBox(
        isSyncing = AcademicSyncStatus.running,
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
                    Text(stringResource(R.string.str_0049), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.str_0050),
                        color = SuesColors.SecondaryText,
                        fontSize = 12.sp,
                    )
                    if (!viewModel.hasAcademicCredentials) {
                        OutlinedButton(onClick = onAccounts) { Text(stringResource(R.string.str_0044)) }
                    }
                }
            }
        } else {
            item {
                CardBlock {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                student?.name?.ifBlank { stringResource(R.string.str_0051) } ?: stringResource(R.string.str_0051),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            student?.let {
                                Text(
                                    listOf(it.studentNo, it.major, it.adminClass)
                                        .filter(String::isNotBlank)
                                        .joinToString(" · "),
                                    color = SuesColors.SecondaryText,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.str_0628, formatGpa(AcademicMetrics.gpa(scores))),
                            color = SuesColors.Primary,
                            fontSize = 12.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(
                            stringResource(if (activeSemester == currentSemester) R.string.str_0629 else R.string.str_0630),
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                        Text(
                            "GPA ${formatGpa(AcademicMetrics.gpa(selectedScores))}",
                            color = SuesColors.Success,
                            fontSize = 12.sp,
                        )
                        Text(
                            stringResource(R.string.str_0631, formatCredit(AcademicMetrics.credits(selectedScores))),
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                    }
                    if (termOptions.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        TermSelector(
                            terms = termOptions,
                            activeTermId = activeTermId,
                            currentTermId = currentTermId,
                            onSelect = { selectedTermId = it },
                        )
                    }
                }
            }
            item {
                CardBlock {
                    if (selectedScores.isEmpty()) {
                        Text(
                            stringResource(R.string.str_0632, activeSemester),
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                activeSemester.ifBlank { stringResource(R.string.str_0053) },
                                modifier = Modifier.weight(1f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${formatGpa(AcademicMetrics.gpa(selectedScores))} GPA",
                                color = SuesColors.Primary,
                                fontSize = 12.sp,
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
internal fun ScoreRow(score: ScoreRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(score.course, fontSize = 12.sp, maxLines = 2)
            Text(
                stringResource(
                    R.string.str_0765,
                    formatCredit(score.credit),
                    formatGpa(score.gradePoint),
                ),
                color = SuesColors.TertiaryText,
                fontSize = 12.sp,
            )
        }
        Text(
            score.grade.ifBlank { if (score.evaluated) "—" else stringResource(R.string.str_0054) },
            color = if (score.evaluated) SuesColors.PrimaryText else SuesColors.Notice,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExamsPage(
    viewModel: CampusViewModel,
    modifier: Modifier,
    onAccounts: () -> Unit,
    onRefresh: () -> Unit,
) {
    val snapshot = viewModel.academicSnapshot
    // 考试页不再做学期筛选：考试数据本身就只覆盖当前学期 + 已同步的历史学期，
    // 再放一排学期 chip 只会增加一次多余的点击。成绩页仍保留按学期查看。
    val exams = snapshot?.exams.orEmpty().sortedBy(ExamItem::time)
    // 默认只看待考：全部考试一次铺开太长；已结束的考试按需切换。
    var showFinished by rememberSaveable { mutableStateOf(false) }
    val pendingExams = exams.filter { !ExamStatus.isFinished(it.status) }
    val finishedExams = exams.filter { ExamStatus.isFinished(it.status) }
    val visibleExams = if (showFinished) finishedExams else pendingExams
    SuesPullRefreshBox(
        isSyncing = AcademicSyncStatus.running,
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
                    Text(
                        stringResource(R.string.str_0055),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(R.string.str_0056),
                        color = SuesColors.SecondaryText,
                        fontSize = 12.sp,
                    )
                    if (!viewModel.hasAcademicCredentials) {
                        OutlinedButton(onClick = onAccounts) { Text(stringResource(R.string.str_0044)) }
                    }
                }
            }
        } else {
            item {
                ExamFilterRow(
                    pendingCount = pendingExams.size,
                    finishedCount = finishedExams.size,
                    showFinished = showFinished,
                    onSelect = { showFinished = it },
                )
            }
            item {
                Text(
                    if (showFinished) pluralStringResource(R.plurals.str_0633, visibleExams.size, visibleExams.size)
                    else pluralStringResource(R.plurals.str_0634, visibleExams.size, visibleExams.size, exams.size),
                    color = SuesColors.SecondaryText,
                    fontSize = 12.sp,
                )
            }
            if (visibleExams.isEmpty()) {
                item {
                    CardBlock {
                        Text(
                            if (showFinished) stringResource(R.string.str_0057) else stringResource(R.string.str_0058),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (showFinished) {
                                stringResource(R.string.str_0059)
                            } else {
                                stringResource(R.string.str_0060)
                            },
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            visibleExams.forEach { exam ->
                // 列表 key 必须包含时间地点：同一门课可能有多次考试，只用课名会 Duplicate key 崩溃。
                item(key = exam.course + exam.time + exam.location + exam.type) {
                    CardBlock {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                exam.course.ifBlank { stringResource(R.string.str_0061) },
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                exam.type.ifBlank { examStatusLabel(exam.status) },
                                color = if (ExamStatus.isFinished(exam.status)) {
                                    SuesColors.TertiaryText
                                } else {
                                    SuesColors.Secondary
                                },
                                fontSize = 12.sp,
                            )
                        }
                        Text(exam.time, color = SuesColors.Primary, fontSize = 12.sp)
                        Text(
                            exam.location,
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ExamFilterRow(
    pendingCount: Int,
    finishedCount: Int,
    showFinished: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            false to pluralStringResource(R.plurals.str_0635, pendingCount, pendingCount),
            true to pluralStringResource(R.plurals.str_0636, finishedCount, finishedCount),
        ).forEach { (finished, label) ->
            val selected = showFinished == finished
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) SuesColors.Primary else SuesColors.SurfaceVariant)
                    .clickable { onSelect(finished) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    color = if (selected) SuesColors.OnPrimary else SuesColors.SecondaryText,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
internal fun CourseDetailDialog(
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
                DetailLine(stringResource(R.string.str_0062), course.courseCode.ifBlank { stringResource(R.string.str_0063) })
                DetailLine(stringResource(R.string.str_0064), course.teacher.ifBlank { stringResource(R.string.str_0063) })
                DetailLine(stringResource(R.string.str_0065), course.room.ifBlank { stringResource(R.string.str_0063) })
                DetailLine(stringResource(R.string.str_0066), course.periods.ifBlank { stringResource(R.string.str_0063) })
                DetailLine(stringResource(R.string.str_0067), course.weeks.ifBlank { stringResource(R.string.str_0063) })
                DetailLine(
                    stringResource(R.string.str_0068),
                    listOf(course.weekday, classTime?.let { "${it.start}–${it.end}" })
                        .filterNotNull()
                        .joinToString(" · ")
                        .ifBlank { stringResource(R.string.str_0063) },
                )
                if (detail != null) {
                    HorizontalDivider(color = SuesColors.Divider)
                    detail.courseCode.takeIf(String::isNotBlank)?.let {
                        DetailLine(stringResource(R.string.str_0062), it)
                    }
                    detail.courseType.takeIf(String::isNotBlank)?.let {
                        DetailLine(stringResource(R.string.str_0069), it)
                    }
                    detail.examMode.takeIf(String::isNotBlank)?.let {
                        DetailLine(stringResource(R.string.str_0070), it)
                    }
                    detail.openDepartment.takeIf(String::isNotBlank)?.let {
                        DetailLine(stringResource(R.string.str_0071), it)
                    }
                    detail.teachingFormat.takeIf(String::isNotBlank)?.let {
                        DetailLine(stringResource(R.string.str_0072), it)
                    }
                    if (detail.credits > 0.0) {
                        DetailLine(stringResource(R.string.str_0073), formatCourseNumber(detail.credits))
                    }
                    detail.totalHours?.let { DetailLine(stringResource(R.string.str_0074), formatCourseNumber(it)) }
                    detail.teachingWeeks?.let { DetailLine(stringResource(R.string.str_0075), "$it") }
                    val components = listOf(
                        stringResource(R.string.str_0076) to detail.theoryHours,
                        stringResource(R.string.str_0077) to detail.practiceHours,
                        stringResource(R.string.str_0078) to detail.focusedPracticeHours,
                        stringResource(R.string.str_0079) to detail.dispersedPracticeHours,
                        stringResource(R.string.str_0080) to detail.testHours,
                        stringResource(R.string.str_0081) to detail.experimentHours,
                        stringResource(R.string.str_0082) to detail.machineHours,
                        stringResource(R.string.str_0083) to detail.designHours,
                        stringResource(R.string.str_0084) to detail.extraHours,
                    ).filter { (_, value) -> value != null && value > 0.0 }
                    if (components.isNotEmpty()) {
                        HorizontalDivider(color = SuesColors.Divider)
                        Text(stringResource(R.string.str_0085), color = SuesColors.Primary, fontSize = 12.sp)
                        components.forEach { (label, value) ->
                            DetailLine(stringResource(R.string.str_0637, label), formatCourseNumber(value ?: 0.0))
                        }
                    }
                }
            }
        },
        confirmButton = {
            DialogDismissButton(stringResource(R.string.str_0029), onClick = onDismiss)
        },
    )
}

@Composable
internal fun OverlappingCoursesDialog(
    entries: List<CourseScheduleEntry>,
    initialIndex: Int,
    onPick: (CourseScheduleEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0)),
    ) { entries.size }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                pluralStringResource(R.plurals.str_0753, entries.size, entries.size),
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = 10.dp,
                ) { page ->
                    val entry = entries[page]
                    val color = courseColor(entry.course)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SuesColors.SurfaceVariant)
                            .border(
                                1.dp,
                                color.copy(alpha = 0.55f),
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onPick(entry) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 3.dp, height = 16.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color),
                            )
                            Text(
                                entry.course,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val code = entry.courseCode.takeIf(String::isNotBlank)?.let {
                            stringResource(R.string.str_0754, it)
                        }
                        if (code != null) {
                            Text(code, color = SuesColors.TertiaryText, fontSize = 12.sp)
                        }
                        Text(
                            entry.periods,
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            entry.weeks,
                            color = SuesColors.SecondaryText,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val place = listOf(entry.room, entry.teacher)
                            .filter(String::isNotBlank)
                            .joinToString(" · ")
                        if (place.isNotBlank()) {
                            Text(
                                place,
                                color = SuesColors.MutedText,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            stringResource(R.string.str_0087),
                            color = color,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${pagerState.currentPage + 1} / ${entries.size}",
                        color = SuesColors.TertiaryText,
                        fontSize = 12.sp,
                    )
                }
            }
        },
        confirmButton = {
            DialogDismissButton(stringResource(R.string.str_0029), onClick = onDismiss)
        },
    )
}

@Composable
internal fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.width(76.dp), color = SuesColors.SecondaryText, fontSize = 12.sp)
        Text(value, modifier = Modifier.weight(1f), fontSize = 12.sp)
    }
}

@Composable
internal fun TermSelector(
    terms: List<AcademicTerm>,
    activeTermId: String,
    currentTermId: String = "",
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.str_0088),
            color = SuesColors.SecondaryText,
            fontSize = 12.sp,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            terms.forEach { term ->
                val active = term.id == activeTermId
                val isCurrent = currentTermId.isNotBlank() && term.id == currentTermId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (active) SuesColors.Primary else SuesColors.SurfaceVariant
                        )
                        .clickable { onSelect(term.id) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        if (isCurrent) "${term.name} · ${stringResource(R.string.str_0638)}" else term.name,
                        color = if (active) SuesColors.OnPrimary else SuesColors.SecondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ScheduleScopeSelector(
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
        listOf(false to stringResource(R.string.str_0639), true to stringResource(R.string.str_0640)).forEach { (wholeSemester, label) ->
            val selected = showWholeSemester == wholeSemester
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) SuesColors.Primary else Color.Transparent)
                    .clickable { onSelect(wholeSemester) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) SuesColors.OnPrimary else SuesColors.SecondaryText,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * 课表网格的尺寸计算。单独抽成纯计算对象，便于按系统字号用 JUnit 验证。
 *
 * 行高不再写死：覆盖单节卡片最坏情况下的文字行数（2 行课名 + 2 行起止时间 + 1 行地点 + 1 行“等 N 条”），
 * 并随 fontScale 线性增长。列宽随字号放大，但封顶到 [MaxWidthScale] 倍，避免大屏上过度横向滚动。
 */
internal object TimetableMetrics {
    // 课表格子字号下限：课名/表头/详情均不低于 12sp（可读性基线）。
    const val TitleFontSp = 12f
    const val TitleLineHeightSp = 16f
    const val DetailFontSp = 12f
    const val DetailLineHeightSp = 15f
    const val HeaderFontSp = 12f
    const val HeaderLineHeightSp = 16f
    const val TitleMaxLines = 2
    const val TimeMaxLines = 2
    const val RoomMaxLines = 1
    const val CountMaxLines = 1
    const val MaxWidthScale = 2f

    val TitleFontSize = TitleFontSp.sp
    val TitleLineHeight = TitleLineHeightSp.sp
    val DetailFontSize = DetailFontSp.sp
    val DetailLineHeight = DetailLineHeightSp.sp
    val HeaderFontSize = HeaderFontSp.sp
    val HeaderLineHeight = HeaderLineHeightSp.sp

    val BlockPadding = 2.dp
    val BlockOuterInset = 1.5.dp
    val RowExtraSlop = 6.dp
    val HeaderMinHeight = 34.dp
    val HeaderVerticalPadding = 16.dp
    val PeriodColumnMinWidth = 34.dp

    /** 单节卡片最坏情况下的文字总行高（sp，未乘 fontScale）。 */
    private const val BlockTextLineHeightSp =
        TitleLineHeightSp * TitleMaxLines +
            DetailLineHeightSp * (TimeMaxLines + RoomMaxLines + CountMaxLines)

    private fun effectiveScale(fontScale: Float): Float = fontScale.coerceAtLeast(1f)

    /** 列宽缩放：随字号放大，封顶到 2 倍，超出后只增高不继续加宽。 */
    fun widthScale(fontScale: Float): Float = fontScale.coerceIn(1f, MaxWidthScale)

    fun textBlockHeight(fontScale: Float) =
        (BlockTextLineHeightSp * effectiveScale(fontScale)).dp

    /** 单节格子最少需要的高度：文字 + 卡片上下留白（1.5dp × 2）+ 卡片内边距（2dp × 2）。 */
    fun minRowContentHeight(fontScale: Float) =
        textBlockHeight(fontScale) + BlockOuterInset * 2 + BlockPadding * 2

    fun rowHeight(fontScale: Float) =
        minRowContentHeight(fontScale) + RowExtraSlop

    fun headerHeight(fontScale: Float) = maxOf(
        HeaderMinHeight,
        (HeaderLineHeightSp * effectiveScale(fontScale)).dp + HeaderVerticalPadding,
    )
}

@Composable
internal fun TimetableGrid(
    courses: List<CourseScheduleEntry>,
    onBlockClick: (List<CourseScheduleEntry>, Int) -> Unit,
) {
    val weekdays = stringArrayResource(R.array.timetable_weekdays).toList()
    val fontScale = LocalDensity.current.fontScale
    val rowHeight = TimetableMetrics.rowHeight(fontScale)
    val headerHeight = TimetableMetrics.headerHeight(fontScale)
    val widthScale = TimetableMetrics.widthScale(fontScale)
    val lineColor = SuesColors.Divider
    val scroll = rememberScrollState()
    val blocks = CourseTimetableLayout.blocks(courses)
    // 同一时段有多门课时，把该天整列加宽，几门课并排；其它天保持原宽。
    val lanesPerDay = remember(blocks) {
        IntArray(7) { day -> blocks.filter { it.day == day }.maxOfOrNull { it.laneCount } ?: 1 }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val periodWidth = TimetableMetrics.PeriodColumnMinWidth * widthScale
        val baseDayWidth =
            ((maxWidth - TimetableMetrics.PeriodColumnMinWidth).coerceAtLeast(0.dp) / 7f) * widthScale
        val dayWidths = lanesPerDay.map { baseDayWidth * it.toFloat() }
        val dayOffsets = dayWidths.runningFold(periodWidth) { acc, width -> acc + width }
        val tableWidth = dayOffsets.last()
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
                    Text(
                        stringResource(R.string.str_0066),
                        fontSize = TimetableMetrics.HeaderFontSize,
                        lineHeight = TimetableMetrics.HeaderLineHeight,
                        color = SuesColors.SecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                weekdays.forEachIndexed { index, day ->
                    Box(
                        modifier = Modifier
                            .offset(x = dayOffsets[index])
                            .width(dayWidths[index])
                            .height(headerHeight)
                            .background(SuesColors.SurfaceVariant)
                            .border(0.5.dp, lineColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            day,
                            fontSize = TimetableMetrics.HeaderFontSize,
                            lineHeight = TimetableMetrics.HeaderLineHeight,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                            .background(SuesColors.Surface)
                            .border(0.5.dp, lineColor)
                            .padding(1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$period",
                                fontSize = TimetableMetrics.HeaderFontSize,
                                lineHeight = TimetableMetrics.HeaderLineHeight,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                    weekdays.indices.forEach { day ->
                        Box(
                            modifier = Modifier
                                .offset(
                                    x = dayOffsets[day],
                                    y = y,
                                )
                                .width(dayWidths[day])
                                .height(rowHeight)
                                .border(0.5.dp, lineColor),
                        )
                    }
                }
                blocks.forEach { block ->
                    val blockHeight = rowHeight * (block.endPeriod - block.startPeriod + 1) - 3.dp
                    val laneWidth = dayWidths[block.day] / block.laneCount.toFloat()
                    Box(
                        modifier = Modifier
                            .offset(
                                x = dayOffsets[block.day] + laneWidth * block.lane.toFloat() + 1.5.dp,
                                y = headerHeight + rowHeight * (block.startPeriod - 1).toFloat() + 1.5.dp,
                            )
                            .width(laneWidth - 3.dp)
                            .height(blockHeight),
                    ) {
                        val entry = block.entries.first()
                        val color = courseColor(entry.course)
                        val timeText = ClassTimeTable.forPeriods(
                            entry.periods,
                            entry.room,
                        )?.let {
                            "${it.start}\n${it.end}"
                        }.orEmpty()
                        val shape = RoundedCornerShape(8.dp)
                        // 圆角裁剪只作用于背景和边框这一层；文字层不裁剪，字号放大时不会被卡片边缘切掉。
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(shape)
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
                                    shape,
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { onBlockClick(block.entries, 0) }
                                .padding(TimetableMetrics.BlockPadding),
                            verticalArrangement = Arrangement.Top,
                        ) {
                            Text(
                                entry.course,
                                fontSize = TimetableMetrics.TitleFontSize,
                                lineHeight = TimetableMetrics.TitleLineHeight,
                                fontWeight = FontWeight.Medium,
                                maxLines = TimetableMetrics.TitleMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (timeText.isNotBlank()) {
                                Text(
                                    timeText,
                                    fontSize = TimetableMetrics.DetailFontSize,
                                    lineHeight = TimetableMetrics.DetailLineHeight,
                                    color = SuesColors.TertiaryText,
                                    maxLines = TimetableMetrics.TimeMaxLines,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                entry.room,
                                fontSize = TimetableMetrics.DetailFontSize,
                                lineHeight = TimetableMetrics.DetailLineHeight,
                                color = SuesColors.MutedText,
                                maxLines = TimetableMetrics.RoomMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (block.entries.size > 1) {
                                Text(
                                    pluralStringResource(R.plurals.timetable_block_more, block.entries.size, block.entries.size),
                                    modifier = Modifier.align(Alignment.End),
                                    color = SuesColors.Warning,
                                    fontSize = TimetableMetrics.DetailFontSize,
                                    lineHeight = TimetableMetrics.DetailLineHeight,
                                    maxLines = TimetableMetrics.CountMaxLines,
                                    overflow = TextOverflow.Ellipsis,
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
private fun examStatusLabel(status: String): String = when {
    ExamStatus.isFinished(status) -> stringResource(R.string.str_0220)
    ExamStatus.isPending(status) -> stringResource(R.string.str_0752)
    else -> status
}

internal fun periodStartLabel(period: Int): String? = when (period) {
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
