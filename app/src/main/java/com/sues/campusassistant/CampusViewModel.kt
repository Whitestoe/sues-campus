package com.sues.campusassistant

import android.app.Application
import android.Manifest
import android.app.AlarmManager
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sues.campusassistant.data.AcademicCredentials
import com.sues.campusassistant.data.AcademicStore
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.AccessibilityStatus
import com.sues.campusassistant.data.AndroidUpdateStorage
import com.sues.campusassistant.data.CampusException
import com.sues.campusassistant.data.CampusCardStore
import com.sues.campusassistant.data.CacheReadResult
import com.sues.campusassistant.data.CardRefreshPolicy
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.data.ExpressFeatureStore
import com.sues.campusassistant.data.ExpressSmsImporter
import com.sues.campusassistant.data.ExpressSmsStore
import com.sues.campusassistant.data.HomeLayoutStore
import com.sues.campusassistant.ui.appearance.AppearanceFiles
import com.sues.campusassistant.ui.appearance.AppearanceSettings
import com.sues.campusassistant.ui.appearance.AppearanceStore
import com.sues.campusassistant.ui.appearance.BackgroundImageProcessor
import com.sues.campusassistant.ui.appearance.BackgroundMode
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.data.LearningSessionStore
import com.sues.campusassistant.data.LearningMonitorStore
import com.sues.campusassistant.data.LocalDataCategory
import com.sues.campusassistant.data.LocalDataClearReport
import com.sues.campusassistant.data.LocalDataClearRunner
import com.sues.campusassistant.data.LocalDataClearTask
import com.sues.campusassistant.data.LocalStorageExecutor
import com.sues.campusassistant.data.NavigationOrderStore
import com.sues.campusassistant.data.PendingLogin
import com.sues.campusassistant.data.PerfectCampusClient
import com.sues.campusassistant.data.RunningOrderState
import com.sues.campusassistant.data.SessionStore
import com.sues.campusassistant.data.UjingClient
import com.sues.campusassistant.data.UjingException
import com.sues.campusassistant.data.UjingState
import com.sues.campusassistant.data.UjingStore
import com.sues.campusassistant.data.WebSessionCleaner
import com.sues.campusassistant.data.WebShortcutStore
import com.sues.campusassistant.data.clearLegacyExpressFeedback
import com.sues.campusassistant.data.valueOrNull
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.LearningSnapshot
import com.sues.campusassistant.model.PerfectCampusSession
import com.sues.campusassistant.model.UjingUsageRecord
import com.sues.campusassistant.model.UjingUsageKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class LearningMonitorEnableResult {
    ENABLED,
    NEEDS_SMS_PERMISSION,
    NEEDS_NOTIFICATION_ACCESS,
}

private data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val smsGranted: Boolean,
    val notificationAccessGranted: Boolean,
    val appNotificationsAllowed: Boolean,
    val installUnknownAppsAllowed: Boolean,
    val exactAlarmAllowed: Boolean,
)

private data class LocalSnapshot(
    val session: PerfectCampusSession?,
    val deviceId: String,
    val card: CampusCard?,
    val electricityFeatureEnabled: Boolean,
    val electricityReading: ElectricityReading?,
    val roomPath: List<String>,
    val automationStatus: String,
    val academicSnapshot: AcademicSnapshot?,
    val learningSnapshot: LearningSnapshot?,
    val expressFeatureEnabled: Boolean,
    val expressParcels: List<ExpressParcel>,
    val homeModules: List<HomeWidgetPlacement>,
    val navigationOrder: List<String>,
    val navigationVisibility: Map<String, Boolean>,
    val academicUsername: String,
    val hasAcademicCredentials: Boolean,
    val courseRemindersEnabled: Boolean,
    val examRemindersEnabled: Boolean,
    val learningHomeworkRemindersEnabled: Boolean,
    val learningMonitorEnabled: Boolean,
    val learningMonitorPendingEnable: Boolean,
    val laundryReminderEnabled: Boolean,
    val ujingState: UjingState?,
    val appearance: AppearanceSettings,
    val cacheCorrupt: Boolean,
)

private data class ResumeSnapshot(
    val electricityFeatureEnabled: Boolean,
    val electricityWasEnabled: Boolean,
    val electricityReading: ElectricityReading?,
    val roomPath: List<String>,
    val academicSnapshot: AcademicSnapshot?,
    val learningSnapshot: LearningSnapshot?,
    val expressFeatureEnabled: Boolean,
    val expressWasEnabled: Boolean,
    val expressParcels: List<ExpressParcel>,
    val academicUsername: String,
    val hasAcademicCredentials: Boolean,
    val courseRemindersEnabled: Boolean,
    val examRemindersEnabled: Boolean,
    val learningHomeworkRemindersEnabled: Boolean,
    val laundryReminderEnabled: Boolean,
    val remindersWereEnabled: Boolean,
    val learningMonitorEnabled: Boolean,
    val learningMonitorPendingEnable: Boolean,
    val monitorMessageRes: Int?,
    val completedElectricity: Boolean,
    val automationStatus: String,
)

class CampusViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val cardStore = CampusCardStore(application)
    private val client = PerfectCampusClient()
    private val academicStore = AcademicStore(application)
    private val academicCredentials = AcademicCredentials(application)
    private val learningStore = LearningStore(application)
    private val learningSessionStore = LearningSessionStore(application)
    private val homeLayoutStore = HomeLayoutStore(application)
    private val navigationOrderStore = NavigationOrderStore(application)
    private val expressStore = ExpressSmsStore(application)
    private val ujingStore = UjingStore(application)
    private val webShortcutStore = WebShortcutStore(application)
    private val appearanceStore = AppearanceStore(application)
    private val backgroundImageProcessor = BackgroundImageProcessor(application)
    private val ujingClient = UjingClient()
    // 所有本地存储共享一个后台线程，既避开主线程 I/O，也避免并发读写导致 UI 与磁盘顺序不一致。
    private val storeDispatcher = LocalStorageExecutor.dispatcher
    private var hydrationJob: Job? = null
    private var resumeJob: Job? = null
    private var laundryJob: Job? = null
    private var pendingResume = false
    private var session: PerfectCampusSession? = null
    private var ujingState: UjingState? = null
    @Volatile
    private var pendingLogin: PendingLogin? = null
    // 完美校园会话代次：退出/清空本地数据时递增，使在途登录/刷新结果失效。
    @Volatile
    private var campusSessionEpoch = 0
    private var refreshJob: Job? = null
    private var authJob: Job? = null
    private var expressJob: Job? = null
    // 本地数据代次：清空本地数据时递增，阻止旧快递/外观任务在清空后回写 UI 或存储。
    @Volatile
    private var localDataEpoch = 0
    // 洗衣会话代次：退出/重新登录/清空时递增，阻止旧请求在成功或失败时回写状态。
    @Volatile
    private var laundryEpoch = 0
    // onResume 读取耗时时，用户刚改过的设置必须优先于随后返回的旧快照。
    @Volatile
    private var stateEpoch = 0
    // 外观操作代次：只让外观相关的旧任务失效，避免无关设置变更导致磁盘与 UI 分叉。
    @Volatile
    private var appearanceEpoch = 0
    private var clearingLocalData = false

    private fun persist(block: suspend () -> Unit): Job = LocalStorageExecutor.launch(block)

    var storageReady by mutableStateOf(false)
        private set
    var deviceId: String = ""
        private set
    var loggedIn by mutableStateOf(false)
        private set
    var cardNeedsLogin by mutableStateOf(false)
        private set
    var card by mutableStateOf<CampusCard?>(null)
        private set
    var electricityReading by mutableStateOf<ElectricityReading?>(null)
        private set
    var accessibilityEnabled by mutableStateOf(false)
        private set
    var electricityFeatureEnabled by mutableStateOf(false)
        private set
    var needsReloginAfterElectricity by mutableStateOf(false)
        private set
    var automationStatus by mutableStateOf("")
        private set
    var roomPath by mutableStateOf(List(ElectricityAutomationStore.roomPathLabels.size) { "" })
        private set
    var academicSnapshot by mutableStateOf<AcademicSnapshot?>(null)
        private set
    var learningSnapshot by mutableStateOf<LearningSnapshot?>(null)
        private set
    var expressFeatureEnabled by mutableStateOf(false)
        private set
    var expressSmsPermissionGranted by mutableStateOf(false)
        private set
    var expressParcels by mutableStateOf(emptyList<ExpressParcel>())
        private set
    var expressBusy by mutableStateOf(false)
        private set
    var expressMessage by mutableStateOf("")
        private set
    var homeModules by mutableStateOf(HomeLayoutStore.DEFAULT)
        private set
    var navigationOrder by mutableStateOf(NavigationOrderStore.DEFAULT_ORDER)
        private set
    var navigationVisibility by mutableStateOf(
        NavigationOrderStore.DEFAULT_ORDER.associateWith { true }
    )
        private set
    var academicUsername by mutableStateOf("")
        private set
    var hasAcademicCredentials by mutableStateOf(false)
        private set
    var courseRemindersEnabled by mutableStateOf(false)
        private set
    var examRemindersEnabled by mutableStateOf(false)
        private set
    var learningHomeworkRemindersEnabled by mutableStateOf(false)
        private set
    var learningMonitorEnabled by mutableStateOf(false)
        private set
    var learningMonitorSmsGranted by mutableStateOf(false)
        private set
    var learningNotificationAccessGranted by mutableStateOf(false)
        private set
    var appNotificationsAllowed by mutableStateOf(false)
        private set
    var installUnknownAppsAllowed by mutableStateOf(false)
        private set
    var exactAlarmAllowed by mutableStateOf(false)
        private set
    var learningMonitorPendingEnable by mutableStateOf(false)
        private set
    var permissionNotice by mutableStateOf("")
        private set
    val learningMonitorEffective: Boolean
        get() = learningMonitorEnabled &&
            learningMonitorSmsGranted &&
            learningNotificationAccessGranted
    var laundryReminderEnabled by mutableStateOf(false)
        private set
    var laundryLoggedIn by mutableStateOf(false)
        private set
    var laundryPhoneMasked by mutableStateOf("")
        private set
    var laundryOrder by mutableStateOf<LaundryOrder?>(null)
        private set
    var laundryHistory by mutableStateOf(emptyList<com.sues.campusassistant.model.UjingUsageRecord>())
        private set
    var laundryBusy by mutableStateOf(false)
        private set
    var laundryCodeSent by mutableStateOf(false)
        private set
    var laundryMessage by mutableStateOf("")
        private set
    var laundryMessageIsSuccess by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set
    var messageIsSuccess by mutableStateOf(false)
        private set
    var appearance by mutableStateOf(AppearanceSettings())
        private set
    var appearanceBusy by mutableStateOf(false)
        private set
    var appearanceMessage by mutableStateOf("")
        private set

    init {
        refreshPermissionState(application)
        hydrationJob = viewModelScope.launch {
            val snapshot = withContext(storeDispatcher) { readLocalSnapshot(application) }
            if (localDataEpoch != 0) return@launch
            applyLocalSnapshot(snapshot)
            storageReady = true
            if (snapshot.session != null && snapshot.card == null) refresh()
            if (snapshot.cacheCorrupt) showMessage(L10n.str(R.string.str_0749))
            val activeOrder = snapshot.ujingState?.order
            if (activeOrder?.running == true && snapshot.laundryReminderEnabled) {
                withContext(storeDispatcher) {
                    LaundryReminderScheduler.schedule(application, activeOrder)
                }
            }
            if (pendingResume) {
                pendingResume = false
                onResume()
            }
        }
    }

    fun sendCode(phone: String) {
        if (phone.trim().length < 5 || busy) return
        viewModelScope.launch {
            busy = true
            showMessage("")
            try {
                withContext(Dispatchers.IO) {
                    val pending = pendingLogin ?: client.beginLogin(deviceId).also { pendingLogin = it }
                    client.sendCode(pending, phone.trim())
                }
                showMessage(L10n.str(R.string.str_0398), success = true)
            } catch (error: Exception) {
                showMessage(friendly(error))
            } finally {
                busy = false
            }
        }
    }

    fun loginWithSms(phone: String, code: String) {
        if (phone.trim().length < 5 || code.trim().length < 4) return
        authenticate {
            val pending = pendingLogin ?: client.beginLogin(deviceId).also { pendingLogin = it }
            client.loginWithSms(pending, phone.trim(), code.trim())
        }
    }

    fun loginWithPassword(phone: String, password: String) {
        if (phone.trim().length < 5 || password.isEmpty()) return
        authenticate {
            client.loginWithPassword(client.beginLogin(deviceId), phone.trim(), password)
        }
    }

    fun refresh() {
        if (session == null) {
            showMessage(L10n.str(R.string.str_0399))
            return
        }
        // 连点刷新或“下拉 + onResume”会并发进入 loadData，旧请求可能覆盖新数据。
        if (busy) return
        val startedEpoch = campusSessionEpoch
        val current = session ?: return
        busy = true
        showMessage("")
        refreshJob = viewModelScope.launch {
            try {
                loadData(startedEpoch, current)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (startedEpoch == campusSessionEpoch) showMessage(friendly(error))
            } finally {
                if (startedEpoch == campusSessionEpoch) busy = false
            }
        }
    }

    fun onResume() {
        if (!storageReady) {
            pendingResume = true
            return
        }
        val context = getApplication<Application>()
        val previous = PermissionSnapshot(
            accessibilityEnabled = accessibilityEnabled,
            smsGranted = learningMonitorSmsGranted,
            notificationAccessGranted = learningNotificationAccessGranted,
            appNotificationsAllowed = appNotificationsAllowed,
            installUnknownAppsAllowed = installUnknownAppsAllowed,
            exactAlarmAllowed = exactAlarmAllowed,
        )
        val previousExpressEnabled = expressFeatureEnabled
        val previousLearningMonitorEnabled = learningMonitorEnabled
        val current = readPermissionState(context)
        applyPermissionState(current)
        val startedEpoch = localDataEpoch
        val startedCampusEpoch = campusSessionEpoch
        val startedStateEpoch = stateEpoch
        val pendingMonitorEnable = learningMonitorPendingEnable
        resumeJob?.cancel()
        resumeJob = viewModelScope.launch {
            try {
                val data = withContext(storeDispatcher) {
                    if (
                        startedEpoch != localDataEpoch ||
                        startedCampusEpoch != campusSessionEpoch ||
                        startedStateEpoch != stateEpoch
                    ) {
                        null
                    } else {
                        prepareResumeSnapshot(context, current, pendingMonitorEnable)
                    }
                }
                if (
                    data == null ||
                    startedEpoch != localDataEpoch ||
                    startedCampusEpoch != campusSessionEpoch ||
                    startedStateEpoch != stateEpoch
                ) {
                    return@launch
                }
                // 代次校验通过后不再挂起：提交写入与 UI 应用在同一主线程片段内完成，
                // 避免一次性标记已被消费、却因任务取消而没有对应的用户提示。
                val committed = commitResumeSnapshot(
                    data = data,
                    context = context,
                    permission = current,
                    pendingMonitorEnable = pendingMonitorEnable,
                )
                applyResumeSnapshot(
                    data = committed,
                    previous = previous,
                    current = current,
                    previousExpressEnabled = previousExpressEnabled,
                    previousLearningMonitorEnabled = previousLearningMonitorEnabled,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (
                    startedEpoch == localDataEpoch &&
                    startedCampusEpoch == campusSessionEpoch &&
                    startedStateEpoch == stateEpoch
                ) {
                    showMessage(friendly(error))
                }
            }
        }
    }

    private fun prepareResumeSnapshot(
        context: Application,
        permission: PermissionSnapshot,
        pendingMonitorEnable: Boolean,
    ): ResumeSnapshot {
        var electricityEnabled = ElectricityAutomationStore.readFeatureEnabled(context)
        val electricityWasEnabled = electricityEnabled
        if (electricityEnabled && !permission.accessibilityEnabled) {
            electricityEnabled = false
        }
        val electricityReading = ElectricityAutomationStore.readResult(context)
        val roomPath = ElectricityAutomationStore.readRoomPath(context)
        val academicSnapshot = academicStore.read()
        val learningSnapshot = learningStore.read()

        var expressEnabled = ExpressFeatureStore.isEnabled(context)
        val expressWasEnabled = expressEnabled
        if (expressEnabled && !permission.smsGranted) {
            expressEnabled = false
        }
        val expressParcels = expressStore.read()
        val credentials = runCatching { academicCredentials.read() }.getOrNull()

        var courseEnabled = AcademicReminderScheduler.isCourseEnabled(context)
        var examEnabled = AcademicReminderScheduler.isExamEnabled(context)
        var homeworkEnabled = LearningReminderScheduler.isHomeworkEnabled(context)
        var laundryEnabled = LaundryReminderScheduler.isEnabled(context)
        val remindersWereEnabled = courseEnabled || examEnabled || homeworkEnabled || laundryEnabled
        if (!permission.appNotificationsAllowed && remindersWereEnabled) {
            courseEnabled = false
            examEnabled = false
            homeworkEnabled = false
            laundryEnabled = false
        }

        var monitorEnabled: Boolean
        var monitorPending: Boolean
        var monitorMessageRes: Int? = null
        if (pendingMonitorEnable) {
            if (permission.smsGranted && permission.notificationAccessGranted) {
                monitorPending = false
                monitorEnabled = true
                monitorMessageRes = R.string.str_0400
            } else {
                monitorPending = false
                monitorEnabled = false
                monitorMessageRes = R.string.str_0401
            }
        } else {
            val persistedEnabled = LearningMonitorStore.isEnabled(context)
            if (
                persistedEnabled &&
                (!permission.smsGranted || !permission.notificationAccessGranted)
            ) {
                monitorEnabled = false
                monitorMessageRes = R.string.str_0402
            } else {
                monitorEnabled = persistedEnabled
            }
            monitorPending = false
        }
        val completedElectricity = ElectricityAutomationStore.hasCompleted(context)
        val automationStatus = if (completedElectricity) {
            L10n.str(R.string.str_0416)
        } else {
            ElectricityAutomationStore.readStatus(context)
        }
        return ResumeSnapshot(
            electricityFeatureEnabled = electricityEnabled,
            electricityWasEnabled = electricityWasEnabled,
            electricityReading = electricityReading,
            roomPath = roomPath,
            academicSnapshot = academicSnapshot,
            learningSnapshot = learningSnapshot,
            expressFeatureEnabled = expressEnabled,
            expressWasEnabled = expressWasEnabled,
            expressParcels = expressParcels,
            academicUsername = credentials?.username.orEmpty(),
            hasAcademicCredentials = credentials?.username?.isNotBlank() == true,
            courseRemindersEnabled = courseEnabled,
            examRemindersEnabled = examEnabled,
            learningHomeworkRemindersEnabled = homeworkEnabled,
            laundryReminderEnabled = laundryEnabled,
            remindersWereEnabled = remindersWereEnabled,
            learningMonitorEnabled = monitorEnabled,
            learningMonitorPendingEnable = monitorPending,
            monitorMessageRes = monitorMessageRes,
            completedElectricity = completedElectricity,
            automationStatus = automationStatus,
        )
    }

    private fun commitResumeSnapshot(
        data: ResumeSnapshot,
        context: Application,
        permission: PermissionSnapshot,
        pendingMonitorEnable: Boolean,
    ): ResumeSnapshot {
        if (data.electricityWasEnabled && !permission.accessibilityEnabled) {
            ElectricityAutomationStore.writeFeatureEnabled(context, false)
        }
        if (data.expressWasEnabled && !permission.smsGranted) {
            ExpressFeatureStore.writeEnabled(context, false)
        }
        if (!permission.appNotificationsAllowed && data.remindersWereEnabled) {
            AcademicReminderScheduler.setCourseEnabled(context, data.academicSnapshot, false)
            AcademicReminderScheduler.setExamEnabled(context, data.academicSnapshot, false)
            LearningReminderScheduler.setHomeworkEnabled(context, data.learningSnapshot, false)
            LaundryReminderScheduler.clear(context)
        }
        if (pendingMonitorEnable) {
            LearningMonitorStore.setEnabled(context, data.learningMonitorEnabled)
        } else if (data.monitorMessageRes == R.string.str_0402) {
            LearningMonitorStore.setEnabled(context, false)
            LearningBackgroundScheduler.cancel(context)
        }
        AcademicReminderScheduler.refresh(context, data.academicSnapshot)
        LearningReminderScheduler.refresh(context, data.learningSnapshot)

        val completedElectricity = ElectricityAutomationStore.consumeCompleted(context)
        var committed = data
        if (completedElectricity) {
            val status = L10n.str(R.string.str_0416)
            ElectricityAutomationStore.writeStatus(context, status)
            committed = committed.copy(
                completedElectricity = true,
                automationStatus = status,
            )
        } else if (data.completedElectricity) {
            // 极端情况下标记在读取后被其他组件消费：以实际消费结果为准，避免重复提示。
            committed = committed.copy(
                completedElectricity = false,
                automationStatus = ElectricityAutomationStore.readStatus(context),
            )
        }
        return committed
    }

    private fun applyResumeSnapshot(
        data: ResumeSnapshot,
        previous: PermissionSnapshot,
        current: PermissionSnapshot,
        previousExpressEnabled: Boolean,
        previousLearningMonitorEnabled: Boolean,
    ) {
        electricityFeatureEnabled = data.electricityFeatureEnabled
        electricityReading = data.electricityReading
        roomPath = data.roomPath
        academicSnapshot = data.academicSnapshot
        learningSnapshot = data.learningSnapshot
        expressFeatureEnabled = data.expressFeatureEnabled
        expressParcels = data.expressParcels
        academicUsername = data.academicUsername
        hasAcademicCredentials = data.hasAcademicCredentials
        courseRemindersEnabled = data.courseRemindersEnabled
        examRemindersEnabled = data.examRemindersEnabled
        learningHomeworkRemindersEnabled = data.learningHomeworkRemindersEnabled
        laundryReminderEnabled = data.laundryReminderEnabled
        learningMonitorEnabled = data.learningMonitorEnabled
        learningMonitorPendingEnable = data.learningMonitorPendingEnable
        automationStatus = data.automationStatus
        val permissionChanges = buildList {
            if (
                (previous.accessibilityEnabled && !current.accessibilityEnabled) ||
                (data.electricityWasEnabled && !current.accessibilityEnabled)
            ) {
                add(L10n.str(R.string.str_0403))
            } else if (!previous.accessibilityEnabled && current.accessibilityEnabled) {
                add(L10n.str(R.string.str_0404))
            }
            if (
                (previous.smsGranted && !current.smsGranted) ||
                (
                    (previousExpressEnabled || previousLearningMonitorEnabled) &&
                        !current.smsGranted
                    )
            ) {
                add(L10n.str(R.string.str_0405))
            } else if (!previous.smsGranted && current.smsGranted) {
                add(L10n.str(R.string.str_0406))
            }
            if (
                (previous.notificationAccessGranted && !current.notificationAccessGranted) ||
                (previousLearningMonitorEnabled && !current.notificationAccessGranted)
            ) {
                add(L10n.str(R.string.str_0407))
            } else if (
                !previous.notificationAccessGranted && current.notificationAccessGranted
            ) {
                add(L10n.str(R.string.str_0408))
            }
            if (!current.appNotificationsAllowed && data.remindersWereEnabled) {
                add(L10n.str(R.string.str_0409))
            } else if (
                !previous.appNotificationsAllowed && current.appNotificationsAllowed
            ) {
                add(L10n.str(R.string.str_0410))
            }
            if (previous.installUnknownAppsAllowed && !current.installUnknownAppsAllowed) {
                add(L10n.str(R.string.str_0411))
            } else if (
                !previous.installUnknownAppsAllowed && current.installUnknownAppsAllowed
            ) {
                add(L10n.str(R.string.str_0412))
            }
            if (previous.exactAlarmAllowed && !current.exactAlarmAllowed) {
                add(L10n.str(R.string.str_0413))
            } else if (!previous.exactAlarmAllowed && current.exactAlarmAllowed) {
                add(L10n.str(R.string.str_0414))
            }
        }
        if (permissionChanges.isNotEmpty()) {
            permissionNotice = permissionChanges.joinToString("；")
        }
        data.monitorMessageRes?.let { showMessage(L10n.str(it)) }
        if (data.completedElectricity) {
            needsReloginAfterElectricity = true
            showMessage(L10n.str(R.string.str_0415), success = true)
        }
        if (ujingState?.order?.running == true) {
            refreshLaundry(silent = true)
        }
    }

    private fun readLocalSnapshot(context: Application): LocalSnapshot {
        clearLegacyExpressFeedback(context)
        val ujing = ujingStore.read()
        val credentials = runCatching { academicCredentials.read() }.getOrNull()
        val sessionRead = store.readResult()
        val cardRead = cardStore.readResult()
        val academicRead = academicStore.readResult()
        val learningRead = learningStore.readResult()
        val cacheCorrupt = listOf(sessionRead, cardRead, academicRead, learningRead)
            .any { it is CacheReadResult.Corrupt }
        return LocalSnapshot(
            session = sessionRead.valueOrNull(),
            deviceId = store.deviceId(),
            card = cardRead.valueOrNull(),
            electricityFeatureEnabled = ElectricityAutomationStore.readFeatureEnabled(context),
            electricityReading = ElectricityAutomationStore.readResult(context),
            roomPath = ElectricityAutomationStore.readRoomPath(context),
            automationStatus = ElectricityAutomationStore.readStatus(context),
            academicSnapshot = academicRead.valueOrNull(),
            learningSnapshot = learningRead.valueOrNull(),
            expressFeatureEnabled = ExpressFeatureStore.isEnabled(context),
            expressParcels = expressStore.read(),
            homeModules = homeLayoutStore.read(),
            navigationOrder = navigationOrderStore.read(),
            navigationVisibility = navigationOrderStore.readVisibility(),
            academicUsername = credentials?.username.orEmpty(),
            hasAcademicCredentials = credentials?.username?.isNotBlank() == true,
            courseRemindersEnabled = AcademicReminderScheduler.isCourseEnabled(context),
            examRemindersEnabled = AcademicReminderScheduler.isExamEnabled(context),
            learningHomeworkRemindersEnabled = LearningReminderScheduler.isHomeworkEnabled(context),
            learningMonitorEnabled = LearningMonitorStore.isEnabled(context),
            learningMonitorPendingEnable = LearningMonitorStore.hasPendingEnable(context),
            laundryReminderEnabled = LaundryReminderScheduler.isEnabled(context),
            ujingState = ujing,
            appearance = appearanceStore.read(),
            cacheCorrupt = cacheCorrupt,
        )
    }

    private fun applyLocalSnapshot(snapshot: LocalSnapshot) {
        deviceId = snapshot.deviceId
        session = snapshot.session
        loggedIn = snapshot.session != null
        card = snapshot.card
        cardNeedsLogin = snapshot.session != null && snapshot.card == null
        electricityFeatureEnabled = snapshot.electricityFeatureEnabled
        electricityReading = snapshot.electricityReading
        roomPath = snapshot.roomPath
        automationStatus = snapshot.automationStatus
        academicSnapshot = snapshot.academicSnapshot
        learningSnapshot = snapshot.learningSnapshot
        expressFeatureEnabled = snapshot.expressFeatureEnabled
        expressParcels = snapshot.expressParcels
        homeModules = snapshot.homeModules
        navigationOrder = snapshot.navigationOrder
        navigationVisibility = snapshot.navigationVisibility
        academicUsername = snapshot.academicUsername
        hasAcademicCredentials = snapshot.hasAcademicCredentials
        courseRemindersEnabled = snapshot.courseRemindersEnabled
        examRemindersEnabled = snapshot.examRemindersEnabled
        learningHomeworkRemindersEnabled = snapshot.learningHomeworkRemindersEnabled
        learningMonitorEnabled = snapshot.learningMonitorEnabled
        learningMonitorPendingEnable = snapshot.learningMonitorPendingEnable
        laundryReminderEnabled = snapshot.laundryReminderEnabled
        ujingState = snapshot.ujingState
        laundryLoggedIn = snapshot.ujingState != null
        laundryPhoneMasked = snapshot.ujingState?.session?.phone?.let(::maskPhone).orEmpty()
        laundryOrder = snapshot.ujingState?.order
        laundryHistory = snapshot.ujingState?.history.orEmpty()
        appearance = snapshot.appearance
    }

    fun startElectricityAutomation(): Boolean {
        if (!electricityFeatureEnabled) return false
        if (!accessibilityEnabled) return false
        if (!roomPath.all(String::isNotBlank)) return false
        if (isElectricityBlockedByParallelTask()) return false
        if (!ElectricityAutomationService.requestElectricityFlow()) return false
        showMessage(L10n.str(R.string.str_0417))
        automationStatus = L10n.str(R.string.str_0418)
        return true
    }

    fun startElectricityRecharge(): Boolean {
        if (!electricityFeatureEnabled) return false
        if (!accessibilityEnabled) return false
        if (!roomPath.all(String::isNotBlank)) return false
        if (isElectricityBlockedByParallelTask()) return false
        if (!ElectricityAutomationService.requestElectricityFlow(
                ElectricityAutomationAction.RECHARGE
            )
        ) return false
        showMessage(L10n.str(R.string.str_0419))
        automationStatus = L10n.str(R.string.str_0420)
        return true
    }

    /** 教务同步或 VPN 自动连接/断开进行中时，拒绝启动电费自动化，避免抢占前台界面。 */
    private fun isElectricityBlockedByParallelTask(): Boolean {
        if (!AcademicSyncStatus.running && !ElectricityAutomationService.isVpnBusy()) return false
        showMessage(L10n.str(R.string.str_0466))
        return true
    }

    fun updateElectricityFeature(enabled: Boolean) {
        stateEpoch += 1
        val context = getApplication<Application>()
        val startedLocalEpoch = localDataEpoch
        electricityFeatureEnabled = enabled
        if (!enabled) {
            automationStatus = ""
            needsReloginAfterElectricity = false
        }
        showMessage(if (enabled) {
            L10n.str(R.string.str_0421)
        } else {
            L10n.str(R.string.str_0422)
        })
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching {
                ElectricityAutomationStore.writeFeatureEnabled(context, enabled)
                if (!enabled) ElectricityAutomationStore.writeStatus(context, "")
            }
        }
    }

    fun saveRoomPath(values: List<String>) {
        if (values.size != ElectricityAutomationStore.roomPathLabels.size || values.any(String::isBlank)) {
            showMessage(L10n.str(R.string.str_0423))
            return
        }
        stateEpoch += 1
        val context = getApplication<Application>()
        val startedLocalEpoch = localDataEpoch
        roomPath = values
        showMessage(L10n.str(R.string.str_0424), success = true)
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching { ElectricityAutomationStore.writeRoomPath(context, values) }
        }
    }

    fun saveAcademicCredentials(username: String, password: String) {
        val actualUsername = username.trim()
        if (actualUsername.isBlank() || password.isBlank()) {
            showMessage(L10n.str(R.string.str_0425))
            return
        }
        stateEpoch += 1
        val startedLocalEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedLocalEpoch != localDataEpoch) return@async null
            runCatching { academicCredentials.write(actualUsername, password) }
        }
        viewModelScope.launch {
            val saved = write.await()
            if (startedLocalEpoch != localDataEpoch) return@launch
            stateEpoch += 1
            saved?.onSuccess {
                academicUsername = actualUsername
                hasAcademicCredentials = true
                showMessage(L10n.str(R.string.str_0426), success = true)
            }?.onFailure {
                showMessage(L10n.str(R.string.str_0427))
            }
        }
    }

    fun logoutLearning() {
        val context = getApplication<Application>()
        stateEpoch += 1
        val startedLocalEpoch = localDataEpoch
        learningSnapshot = null
        learningHomeworkRemindersEnabled = false
        learningMonitorEnabled = false
        showMessage(L10n.str(R.string.str_0428))
        WebSessionCleaner.clearLearning()
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching {
                // clear() 会递增 LearningStore 的 ownerEpoch：正在同步的前台页面/后台 Worker 结果随之作废。
                learningStore.clear()
                learningSessionStore.clear()
                LearningMonitorStore.clear(context)
                LearningReminderScheduler.clear(context)
                LearningBackgroundScheduler.cancel(context)
            }
        }
    }

    fun updateCourseReminders(enabled: Boolean) {
        val context = getApplication<Application>()
        val snapshot = academicSnapshot
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            val commit = commitReminderSetting(courseRemindersEnabled, enabled) {
                AcademicReminderScheduler.setCourseEnabled(context, snapshot, enabled)
            }
            if (!commit.succeeded) {
                showMessage(L10n.str(R.string.reminder_save_failed))
                return@persist
            }
            courseRemindersEnabled = commit.enabled
            showMessage(if (enabled && snapshot == null) {
                L10n.str(R.string.str_0429)
            } else {
                if (enabled) L10n.str(R.string.str_0430) else L10n.str(R.string.str_0431)
            })
        }
    }

    fun updateExamReminders(enabled: Boolean) {
        val context = getApplication<Application>()
        val academic = academicSnapshot
        val learning = learningSnapshot
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            val commit = commitReminderSetting(examRemindersEnabled, enabled) {
                val previousAcademic = AcademicReminderScheduler.isExamEnabled(context)
                if (!AcademicReminderScheduler.setExamEnabled(context, academic, enabled)) {
                    return@commitReminderSetting false
                }
                runCatching { LearningReminderScheduler.refresh(context, learning) }.isSuccess
                    .also { refreshed ->
                        if (!refreshed) {
                            runCatching {
                                AcademicReminderScheduler.setExamEnabled(
                                    context,
                                    academic,
                                    previousAcademic,
                                )
                            }
                            runCatching { LearningReminderScheduler.refresh(context, learning) }
                        }
                    }
            }
            if (!commit.succeeded) {
                showMessage(L10n.str(R.string.reminder_save_failed))
                return@persist
            }
            examRemindersEnabled = commit.enabled
            showMessage(if (enabled && academic == null && learning == null) {
                L10n.str(R.string.str_0432)
            } else {
                if (enabled) L10n.str(R.string.str_0433) else L10n.str(R.string.str_0434)
            })
        }
    }

    fun updateLearningHomeworkReminders(enabled: Boolean) {
        val context = getApplication<Application>()
        val snapshot = learningSnapshot
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            val commit = commitReminderSetting(learningHomeworkRemindersEnabled, enabled) {
                LearningReminderScheduler.setHomeworkEnabled(context, snapshot, enabled)
            }
            if (!commit.succeeded) {
                showMessage(L10n.str(R.string.reminder_save_failed))
                return@persist
            }
            learningHomeworkRemindersEnabled = commit.enabled
            showMessage(when {
                enabled && snapshot == null -> L10n.str(R.string.str_0663)
                enabled -> L10n.str(R.string.str_0435)
                else -> L10n.str(R.string.str_0436)
            })
        }
    }

    fun requestLearningMonitorEnable(): LearningMonitorEnableResult {
        val context = getApplication<Application>()
        refreshPermissionState(context)
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        if (!learningMonitorSmsGranted) {
            learningMonitorPendingEnable = false
            learningMonitorEnabled = false
            persist {
                if (startedLocalEpoch != localDataEpoch) return@persist
                runCatching {
                    LearningMonitorStore.setPendingEnable(context, false)
                    LearningMonitorStore.setEnabled(context, false)
                    LearningBackgroundScheduler.cancel(context)
                }
            }
            return LearningMonitorEnableResult.NEEDS_SMS_PERMISSION
        }
        if (!learningNotificationAccessGranted) {
            learningMonitorPendingEnable = true
            learningMonitorEnabled = false
            showMessage(L10n.str(R.string.str_0437))
            persist {
                if (startedLocalEpoch != localDataEpoch) return@persist
                runCatching {
                    LearningMonitorStore.setEnabled(context, false)
                    LearningMonitorStore.setPendingEnable(context, true)
                    LearningBackgroundScheduler.cancel(context)
                }
            }
            return LearningMonitorEnableResult.NEEDS_NOTIFICATION_ACCESS
        }
        learningMonitorPendingEnable = false
        learningMonitorEnabled = true
        showMessage(L10n.str(R.string.str_0438))
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching {
                LearningMonitorStore.setPendingEnable(context, false)
                LearningMonitorStore.setEnabled(context, true)
            }
        }
        return LearningMonitorEnableResult.ENABLED
    }

    fun updateLearningMonitor(enabled: Boolean) {
        if (enabled) {
            requestLearningMonitorEnable()
            return
        }
        val context = getApplication<Application>()
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        learningMonitorPendingEnable = false
        learningMonitorEnabled = false
        showMessage(L10n.str(R.string.str_0439))
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching {
                LearningMonitorStore.setPendingEnable(context, false)
                LearningMonitorStore.setEnabled(context, false)
                LearningBackgroundScheduler.cancel(context)
            }
        }
    }

    fun refreshPermissions() {
        refreshPermissionState(getApplication())
    }

    fun clearPermissionNotice() {
        permissionNotice = ""
    }

    fun updateLaundryReminder(enabled: Boolean) {
        val context = getApplication<Application>()
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            val commit = commitReminderSetting(laundryReminderEnabled, enabled) {
                runCatching {
                    LaundryReminderScheduler.setEnabled(context, enabled, ujingStore.read()?.order)
                }.getOrDefault(false)
            }
            if (!commit.succeeded) {
                showMessage(L10n.str(R.string.reminder_save_failed))
                return@persist
            }
            laundryReminderEnabled = commit.enabled
            showMessage(if (enabled) L10n.str(R.string.str_0440) else L10n.str(R.string.str_0441))
        }
    }

    fun updateExpressFeature(enabled: Boolean) {
        val context = getApplication<Application>()
        if (enabled && !hasExpressSmsPermission(context)) {
            expressMessage = L10n.str(R.string.str_0442)
            return
        }
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        expressFeatureEnabled = enabled
        expressSmsPermissionGranted = hasExpressSmsPermission(context)
        expressMessage = if (enabled) L10n.str(R.string.str_0443) else L10n.str(R.string.str_0444)
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching { ExpressFeatureStore.writeEnabled(context, enabled) }
        }
        if (enabled) refreshExpress()
    }

    fun refreshExpress() {
        val context = getApplication<Application>()
        if (!expressFeatureEnabled || expressBusy) return
        if (!hasExpressSmsPermission(context)) {
            expressMessage = L10n.str(R.string.str_0445)
            return
        }
        val startedEpoch = localDataEpoch
        stateEpoch += 1
        // 启动前同步置位，确保主线程上的 clearAllLocalData 能看见导入在途并拒绝清空。
        expressBusy = true
        expressMessage = ""
        expressJob = viewModelScope.launch {
            try {
                val parcels = withContext(Dispatchers.IO) {
                    ExpressSmsImporter.importAll(context, expressStore)
                }
                // 旧代次结果只允许丢弃，不能发布到 UI。
                if (startedEpoch != localDataEpoch) return@launch
                stateEpoch += 1
                expressParcels = parcels
                expressMessage = if (expressParcels.isEmpty()) {
                    L10n.str(R.string.str_0446)
                } else {
                    L10n.pluralStr(R.plurals.str_0664, expressParcels.size, expressParcels.size)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: SecurityException) {
                if (startedEpoch == localDataEpoch) {
                    expressSmsPermissionGranted = false
                    expressMessage = L10n.str(R.string.str_0447)
                }
            } catch (error: Exception) {
                if (startedEpoch == localDataEpoch) {
                    expressMessage = error.message ?: L10n.str(R.string.str_0448)
                }
            } finally {
                if (startedEpoch == localDataEpoch) {
                    expressBusy = false
                    expressJob = null
                }
            }
        }
    }

    fun markExpressPicked(id: String) {
        stateEpoch += 1
        val startedEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedEpoch != localDataEpoch) return@async null
            runCatching { expressStore.markPicked(id) }.getOrNull()
        }
        viewModelScope.launch {
            val parcels = write.await()
            if (parcels != null && startedEpoch == localDataEpoch) {
                stateEpoch += 1
                expressParcels = parcels
            }
        }
    }

    /** 用户确认当前识别结果无误，避免低置信度/新模板记录一直处于待确认状态。 */
    fun confirmExpressParcel(id: String) {
        stateEpoch += 1
        val startedEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedEpoch != localDataEpoch) return@async null
            runCatching { expressStore.confirmParcel(id) }.getOrNull()
        }
        viewModelScope.launch {
            val parcels = write.await()
            if (parcels != null && parcels.isNotEmpty() && startedEpoch == localDataEpoch) {
                stateEpoch += 1
                expressParcels = parcels
            }
        }
    }

    fun clearExpressMessage() {
        expressMessage = ""
    }

    fun sendLaundryCode(phone: String) {
        val actualPhone = phone.trim()
        if (actualPhone.length < 6 || laundryBusy) return
        val startedLocalEpoch = localDataEpoch
        val startedLaundryEpoch = laundryEpoch
        laundryBusy = true
        showLaundryMessage("")
        laundryJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { ujingClient.sendCode(actualPhone) }
                if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@launch
                laundryCodeSent = true
                showLaundryMessage(L10n.str(R.string.str_0449), success = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) showLaundryMessage(friendly(error))
            } finally {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                    laundryBusy = false
                    laundryJob = null
                }
            }
        }
    }

    fun loginLaundry(phone: String, code: String) {
        val actualPhone = phone.trim()
        val actualCode = code.trim()
        if (actualPhone.length < 6 || actualCode.length < 4 || laundryBusy) return
        val startedLocalEpoch = localDataEpoch
        val startedLaundryEpoch = ++laundryEpoch
        laundryBusy = true
        showLaundryMessage("")
        laundryJob = viewModelScope.launch {
            try {
                val loginSession = withContext(Dispatchers.IO) {
                    ujingClient.login(actualPhone, actualCode)
                }
                if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@launch
                val state = UjingState(loginSession, null)
                val saved = withContext(storeDispatcher) {
                    if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@withContext false
                    runCatching {
                        ujingStore.write(state)
                        LaundryReminderScheduler.cancel(getApplication())
                    }.isSuccess
                }
                if (!saved) {
                    if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                        showLaundryMessage(L10n.str(R.string.str_0427))
                    }
                    return@launch
                }
                if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@launch
                ujingState = state
                laundryLoggedIn = true
                laundryPhoneMasked = maskPhone(actualPhone)
                laundryOrder = null
                laundryHistory = emptyList()
                laundryCodeSent = false
                showLaundryMessage("")
                val outcome = refreshLaundryInternal(
                    silent = false,
                    startedLocalEpoch = startedLocalEpoch,
                    startedLaundryEpoch = startedLaundryEpoch,
                    current = state,
                )
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                    val error = outcome.error
                    if (error != null) {
                        showLaundryMessage(friendly(error))
                    } else if (outcome.partial) {
                        showLaundryMessage(L10n.str(R.string.str_ujing_partial))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) showLaundryMessage(friendly(error))
            } finally {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                    laundryBusy = false
                    laundryJob = null
                }
            }
        }
    }

    fun refreshLaundry(silent: Boolean = false) {
        if (laundryBusy) return
        val current = ujingState
        if (current == null) {
            if (!silent) showLaundryMessage(L10n.str(R.string.str_0450))
            return
        }
        val startedLocalEpoch = localDataEpoch
        val startedLaundryEpoch = laundryEpoch
        laundryBusy = true
        if (!silent) showLaundryMessage("")
        laundryJob = viewModelScope.launch {
            try {
                val outcome = refreshLaundryInternal(silent, startedLocalEpoch, startedLaundryEpoch, current)
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                    val error = outcome.error
                    if (error != null) {
                        showLaundryMessage(friendly(error))
                    } else if (outcome.partial && !silent) {
                        showLaundryMessage(L10n.str(R.string.str_ujing_partial))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) showLaundryMessage(friendly(error))
            } finally {
                if (isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) {
                    laundryBusy = false
                    laundryJob = null
                }
            }
        }
    }

    fun logoutLaundry() {
        val context = getApplication<Application>()
        val startedLocalEpoch = localDataEpoch
        stateEpoch += 1
        laundryEpoch += 1
        laundryJob?.cancel()
        laundryJob = null
        ujingState = null
        laundryLoggedIn = false
        laundryPhoneMasked = ""
        laundryOrder = null
        laundryHistory = emptyList()
        laundryBusy = false
        laundryCodeSent = false
        showLaundryMessage(L10n.str(R.string.str_0452))
        persist {
            if (startedLocalEpoch != localDataEpoch) return@persist
            runCatching {
                ujingStore.clear()
                LaundryReminderScheduler.cancel(context)
            }
        }
    }

    fun clearLaundryMessage() {
        showLaundryMessage("")
    }

    fun updateNavigationOrder(order: List<String>) {
        val startedEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedEpoch != localDataEpoch) return@async null
            runCatching {
                navigationOrderStore.write(order)
                navigationOrderStore.read()
            }.getOrNull()
        }
        viewModelScope.launch {
            val saved = write.await()
            if (startedEpoch == localDataEpoch && saved != null) {
                stateEpoch += 1
                navigationOrder = saved
            }
        }
    }

    fun isNavigationVisible(pageName: String): Boolean =
        if (pageName in setOf("HOME", "TOOLBOX", "ACCOUNT")) true
        else navigationVisibility[pageName] ?: true

    fun updateNavigationVisibility(pageName: String, visible: Boolean) {
        if (pageName in setOf("HOME", "TOOLBOX", "ACCOUNT")) return
        val startedEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedEpoch != localDataEpoch) return@async null
            runCatching {
                navigationOrderStore.writeVisible(pageName, visible)
                navigationOrderStore.readVisibility()
            }.getOrNull()
        }
        viewModelScope.launch {
            val saved = write.await()
            if (startedEpoch == localDataEpoch && saved != null) {
                stateEpoch += 1
                navigationVisibility = saved
            }
        }
    }

    fun updateHomeModules(modules: List<HomeWidgetPlacement>) {
        val startedEpoch = localDataEpoch
        val write = LocalStorageExecutor.async {
            if (startedEpoch != localDataEpoch) return@async null
            runCatching {
                homeLayoutStore.write(modules)
                homeLayoutStore.read()
            }.getOrNull()
        }
        viewModelScope.launch {
            val saved = write.await()
            if (startedEpoch == localDataEpoch && saved != null) {
                stateEpoch += 1
                homeModules = saved
            }
        }
    }

    fun dismissReloginPrompt() {
        needsReloginAfterElectricity = false
    }

    fun clearMessage() {
        showMessage("")
    }

    private fun showMessage(text: String, success: Boolean = false) {
        message = text
        messageIsSuccess = success && text.isNotBlank()
    }

    private fun showLaundryMessage(text: String, success: Boolean = false) {
        laundryMessage = text
        laundryMessageIsSuccess = success && text.isNotBlank()
    }

    fun clearAutomationStatus() {
        automationStatus = ""
        val context = getApplication<Application>()
        persist { runCatching { ElectricityAutomationStore.writeStatus(context, "") } }
    }

    fun disconnect() {
        // 先让会话代次递增并取消在途登录/刷新；旧响应回来时代次不匹配，不会再写 cardStore/UI。
        campusSessionEpoch += 1
        refreshJob?.cancel()
        authJob?.cancel()
        refreshJob = null
        authJob = null
        busy = false
        session = null
        pendingLogin = null
        loggedIn = false
        cardNeedsLogin = false
        card = null
        electricityReading = null
        needsReloginAfterElectricity = false
        showMessage(L10n.str(R.string.str_0453))
        persist {
            runCatching {
                store.clear()
                cardStore.clear()
            }
        }
    }

    fun updateAppearance(value: AppearanceSettings) {
        val next = value.normalized()
        val startedEpoch = localDataEpoch
        stateEpoch += 1
        appearanceEpoch += 1
        appearance = next
        persist {
            if (startedEpoch == localDataEpoch) runCatching { appearanceStore.write(next) }
        }
    }

    fun importAppearanceImage(uri: Uri) {
        if (appearanceBusy) return
        val startedEpoch = localDataEpoch
        viewModelScope.launch {
            appearanceBusy = true
            appearanceMessage = ""
            try {
                // 读流 + BitmapFactory 解码 + 缩放 + 落盘都可能在数百毫秒以上，不能占主线程。
                val result = withContext(Dispatchers.IO) { backgroundImageProcessor.import(uri) }
                if (startedEpoch != localDataEpoch) return@launch
                if (result.isSuccess) {
                    updateAppearance(
                        appearance.copy(
                            backgroundMode = BackgroundMode.IMAGE,
                            imagePath = AppearanceFiles.BACKGROUND,
                            imageScale = 1.05f,
                            imageOffsetX = 0f,
                            imageOffsetY = 0f,
                            widgetOpacity = if (appearance.backgroundMode == BackgroundMode.IMAGE) {
                                appearance.widgetOpacity
                            } else {
                                0.78f
                            },
                        )
                    )
                    appearanceMessage = L10n.str(R.string.str_0454)
                } else {
                    appearanceMessage = result.exceptionOrNull()?.message ?: L10n.str(R.string.str_0455)
                }
            } finally {
                if (startedEpoch == localDataEpoch) appearanceBusy = false
            }
        }
    }

    fun removeAppearanceBackground() {
        val next = appearance.copy(
            backgroundMode = BackgroundMode.THEME,
            imagePath = null,
            blurRadius = 0f,
        ).normalized()
        val startedEpoch = localDataEpoch
        stateEpoch += 1
        appearanceEpoch += 1
        appearance = next
        persist {
            if (startedEpoch == localDataEpoch) {
                runCatching {
                    appearanceStore.deleteBackground()
                    appearanceStore.write(next)
                }
            }
        }
    }

    fun resetAppearance() {
        val startedEpoch = localDataEpoch
        val startedAppearanceEpoch = ++appearanceEpoch
        val current = appearance
        val write = LocalStorageExecutor.async {
            if (
                startedEpoch != localDataEpoch ||
                startedAppearanceEpoch != appearanceEpoch
            ) {
                return@async null
            }
            val keepImage = current.imagePath == AppearanceFiles.BACKGROUND &&
                appearanceStore.backgroundFile().isFile
            val next = AppearanceSettings().copy(
                backgroundMode = if (keepImage) BackgroundMode.IMAGE else BackgroundMode.THEME,
                imagePath = if (keepImage) AppearanceFiles.BACKGROUND else null,
            ).normalized()
            runCatching {
                appearanceStore.write(next)
                keepImage to next
            }.getOrNull()
        }
        viewModelScope.launch {
            val result = write.await()
            if (
                result == null ||
                startedEpoch != localDataEpoch ||
                startedAppearanceEpoch != appearanceEpoch
            ) {
                return@launch
            }
            stateEpoch += 1
            appearance = result.second
            appearanceMessage = if (result.first) {
                L10n.str(R.string.str_0456)
            } else {
                L10n.str(R.string.str_0457)
            }
        }
    }

    fun clearAllLocalData(): Boolean {
        if (clearingLocalData || busy || laundryBusy || expressBusy || appearanceBusy || AcademicSyncStatus.running) {
            showMessage(L10n.str(R.string.str_0458))
            return false
        }
        val context = getApplication<Application>()
        val startedLocalEpoch: Int
        // 先立起代次屏障并取消在途任务，再清存储；旧任务即使在阻塞 IO 中真正落地，
        // 也无法通过代次校验重新发布 UI 或覆盖刚清空的数据。
        localDataEpoch += 1
        startedLocalEpoch = localDataEpoch
        campusSessionEpoch += 1
        laundryEpoch += 1
        clearingLocalData = true
        refreshJob?.cancel()
        authJob?.cancel()
        expressJob?.cancel()
        laundryJob?.cancel()
        refreshJob = null
        authJob = null
        expressJob = null
        laundryJob = null
        busy = false
        expressBusy = false
        laundryBusy = false
        appearanceBusy = false
        var refreshedDeviceId: String? = null
        val cleanup = LocalStorageExecutor.async {
            val report = LocalDataClearRunner.run(
                listOf(
                    LocalDataClearTask(LocalDataCategory.SESSION) {
                        store.clear()
                    },
                    LocalDataClearTask(LocalDataCategory.DEVICE_ID) {
                        store.clearDeviceId()
                        refreshedDeviceId = store.deviceId()
                    },
                    LocalDataClearTask(LocalDataCategory.UJING) {
                        ujingStore.clear()
                        LaundryReminderScheduler.clear(context)
                    },
                    LocalDataClearTask(LocalDataCategory.CARD) {
                        cardStore.clear()
                    },
                    LocalDataClearTask(LocalDataCategory.ACADEMIC) {
                        academicCredentials.clear()
                        academicStore.clear()
                        AcademicReminderScheduler.clear(context)
                    },
                    LocalDataClearTask(LocalDataCategory.LEARNING) {
                        learningStore.clear()
                        learningSessionStore.clear()
                        LearningMonitorStore.clear(context)
                        LearningReminderScheduler.clear(context)
                        LearningBackgroundScheduler.cancel(context)
                    },
                    LocalDataClearTask(LocalDataCategory.HOME) {
                        homeLayoutStore.clear()
                        navigationOrderStore.clear()
                    },
                    LocalDataClearTask(LocalDataCategory.EXPRESS) {
                        expressStore.clear()
                        ExpressFeatureStore.clear(context)
                    },
                    LocalDataClearTask(LocalDataCategory.ELECTRICITY) {
                        ElectricityAutomationStore.clear(context)
                    },
                    LocalDataClearTask(LocalDataCategory.WEB) {
                        webShortcutStore.clear()
                        WebSessionCleaner.clearAll(context)
                    },
                    LocalDataClearTask(LocalDataCategory.UPDATES) {
                        AndroidUpdateStorage.clear(context)
                    },
                    LocalDataClearTask(LocalDataCategory.APPEARANCE) {
                        appearanceStore.clear()
                    },
                )
            )
            if (startedLocalEpoch != localDataEpoch) {
                null
            } else {
                ClearAllResult(refreshedDeviceId, report)
            }
        }
        viewModelScope.launch {
            val result = cleanup.await()
            if (result == null || startedLocalEpoch != localDataEpoch) {
                clearingLocalData = false
                return@launch
            }
            val report = result.report
            if (report.succeeded(LocalDataCategory.DEVICE_ID)) {
                result.deviceId?.let { deviceId = it }
            }
            if (report.succeeded(LocalDataCategory.SESSION)) {
                session = null
                pendingLogin = null
                loggedIn = false
            }
            if (report.succeeded(LocalDataCategory.CARD)) {
                card = null
            }
            cardNeedsLogin = session != null && card == null
            if (report.succeeded(LocalDataCategory.UJING)) {
                ujingState = null
                laundryLoggedIn = false
                laundryPhoneMasked = ""
                laundryOrder = null
                laundryHistory = emptyList()
                laundryReminderEnabled = false
                showLaundryMessage("")
            }
            if (report.succeeded(LocalDataCategory.ELECTRICITY)) {
                electricityFeatureEnabled = false
                needsReloginAfterElectricity = false
                electricityReading = null
                automationStatus = ""
                roomPath = List(ElectricityAutomationStore.roomPathLabels.size) { "" }
            }
            if (report.succeeded(LocalDataCategory.EXPRESS)) {
                expressFeatureEnabled = false
                expressParcels = emptyList()
                expressMessage = ""
            }
            if (report.succeeded(LocalDataCategory.HOME)) {
                homeModules = HomeLayoutStore.DEFAULT
                navigationOrder = NavigationOrderStore.DEFAULT_ORDER
                navigationVisibility = NavigationOrderStore.DEFAULT_ORDER.associateWith { true }
            }
            if (report.succeeded(LocalDataCategory.ACADEMIC)) {
                academicSnapshot = null
                academicUsername = ""
                hasAcademicCredentials = false
                courseRemindersEnabled = false
                examRemindersEnabled = false
            }
            if (report.succeeded(LocalDataCategory.LEARNING)) {
                learningSnapshot = null
                learningHomeworkRemindersEnabled = false
                learningMonitorEnabled = false
                learningMonitorPendingEnable = false
            }
            if (report.succeeded(LocalDataCategory.APPEARANCE)) {
                appearance = AppearanceSettings()
                appearanceMessage = ""
            }
            expressSmsPermissionGranted = hasExpressSmsPermission(context)
            expressBusy = false
            permissionNotice = ""
            laundryBusy = false
            laundryCodeSent = false
            appearanceBusy = false
            clearingLocalData = false
            showMessage(if (report.allSucceeded) {
                L10n.str(R.string.str_0459)
            } else {
                L10n.str(R.string.str_0750)
            }, success = report.allSucceeded)
        }
        return true
    }

    private fun hasExpressSmsPermission(context: Application): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasNotificationListenerAccess(context: Application): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

    private fun readPermissionState(context: Application): PermissionSnapshot =
        PermissionSnapshot(
            accessibilityEnabled = AccessibilityStatus.isEnabled(context),
            smsGranted = hasExpressSmsPermission(context),
            notificationAccessGranted = hasNotificationListenerAccess(context),
            appNotificationsAllowed =
                NotificationManagerCompat.from(context).areNotificationsEnabled(),
            installUnknownAppsAllowed = context.packageManager.canRequestPackageInstalls(),
            exactAlarmAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        )

    private fun applyPermissionState(permission: PermissionSnapshot) {
        accessibilityEnabled = permission.accessibilityEnabled
        learningMonitorSmsGranted = permission.smsGranted
        expressSmsPermissionGranted = permission.smsGranted
        learningNotificationAccessGranted = permission.notificationAccessGranted
        appNotificationsAllowed = permission.appNotificationsAllowed
        installUnknownAppsAllowed = permission.installUnknownAppsAllowed
        exactAlarmAllowed = permission.exactAlarmAllowed
    }

    private fun refreshPermissionState(context: Application) {
        applyPermissionState(readPermissionState(context))
    }

    private fun authenticate(block: () -> PerfectCampusSession) {
        if (busy) return
        val startedEpoch = campusSessionEpoch
        busy = true
        showMessage("")
        authJob = viewModelScope.launch {
            try {
                val value = withContext(Dispatchers.IO) { block() }
                // 登录期间用户已退出/清空：旧登录响应不得恢复会话。
                if (startedEpoch != campusSessionEpoch) return@launch
                val stored = withContext(storeDispatcher) {
                    if (startedEpoch != campusSessionEpoch) return@withContext false
                    runCatching { store.write(value) }.isSuccess
                }
                if (!stored || startedEpoch != campusSessionEpoch) return@launch
                session = value
                pendingLogin = null
                loggedIn = true
                cardNeedsLogin = false
                needsReloginAfterElectricity = false
                loadData(startedEpoch, value)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (startedEpoch == campusSessionEpoch) showMessage(friendly(error))
            } finally {
                if (startedEpoch == campusSessionEpoch) busy = false
            }
        }
    }

    private data class LaundryRefreshOutcome(
        val error: Throwable? = null,
        val partial: Boolean = false,
    )

    private suspend fun refreshLaundryInternal(
        silent: Boolean,
        startedLocalEpoch: Int,
        startedLaundryEpoch: Int,
        current: UjingState,
    ): LaundryRefreshOutcome {
        if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return LaundryRefreshOutcome()
        try {
            val (orderResult, washerAndDryer, water) = withContext(Dispatchers.IO) {
                val orderResult = try {
                    ujingClient.fetchRunningOrderState(current.session)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: UjingException) {
                    if (error.authorizationFailure) throw error
                    RunningOrderState.Unknown
                } catch (_: IOException) {
                    RunningOrderState.Unknown
                }
                suspend fun fetchDomain(block: suspend () -> List<UjingUsageRecord>): List<UjingUsageRecord>? =
                    try {
                        block()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: UjingException) {
                        if (error.authorizationFailure) throw error
                        null
                    } catch (_: IOException) {
                        null
                    }
                val washerAndDryer = fetchDomain { ujingClient.fetchHistory(current.session) }
                val water = fetchDomain { ujingClient.fetchWaterHistory(current.session) }
                Triple(orderResult, washerAndDryer, water)
            }
            if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return LaundryRefreshOutcome()
            val order = when (orderResult) {
                is RunningOrderState.Known -> orderResult.order
                RunningOrderState.Unknown -> current.order
            }
            val oldWasher = current.history.filter { it.kind != UjingUsageKind.WATER }
            val oldWater = current.history.filter { it.kind == UjingUsageKind.WATER }
            val history = ((washerAndDryer ?: oldWasher) + (water ?: oldWater))
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
            val partial = orderResult is RunningOrderState.Unknown ||
                washerAndDryer == null ||
                water == null
            val state = current.copy(order = order, history = history)
            val app = getApplication<Application>()
            val applied = withContext(storeDispatcher) {
                if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@withContext null
                runCatching {
                    ujingStore.write(state)
                    when (orderResult) {
                        RunningOrderState.Unknown -> Unit
                        is RunningOrderState.Known -> {
                            if (LaundryReminderScheduler.isEnabled(app) && order?.running == true) {
                                LaundryReminderScheduler.schedule(app, order)
                            } else {
                                LaundryReminderScheduler.cancel(app)
                            }
                        }
                    }
                }
            }
            applied?.exceptionOrNull()?.let { return LaundryRefreshOutcome(error = it) }
            if (applied == null || !isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return LaundryRefreshOutcome()
            ujingState = state
            laundryOrder = order
            laundryHistory = history
            if (!silent && !partial) {
                showLaundryMessage(
                    if (order == null) {
                        L10n.str(R.string.str_0460)
                    } else if (order.running) {
                        L10n.str(R.string.str_0461)
                    } else {
                        L10n.str(R.string.str_0665, order.statusRemark.ifBlank { L10n.str(R.string.str_0666) })
                    },
                    success = true,
                )
            }
            return LaundryRefreshOutcome(partial = partial)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return LaundryRefreshOutcome()
            if (error is UjingException && error.authorizationFailure) {
                withContext(storeDispatcher) {
                    if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return@withContext
                    ujingStore.clear()
                    LaundryReminderScheduler.cancel(getApplication())
                }
                if (!isLaundryCurrent(startedLocalEpoch, startedLaundryEpoch)) return LaundryRefreshOutcome()
                ujingState = null
                laundryLoggedIn = false
                laundryPhoneMasked = ""
                laundryOrder = null
                laundryHistory = emptyList()
            }
            return LaundryRefreshOutcome(error = error)
        }
    }

    private fun isCampusSessionCurrent(epoch: Int, value: PerfectCampusSession): Boolean =
        epoch == campusSessionEpoch && session === value

    private fun isLaundryCurrent(startedLocalEpoch: Int, startedLaundryEpoch: Int): Boolean =
        startedLocalEpoch == localDataEpoch && startedLaundryEpoch == laundryEpoch

    override fun onCleared() {
        hydrationJob?.cancel()
        resumeJob?.cancel()
        refreshJob?.cancel()
        authJob?.cancel()
        expressJob?.cancel()
        laundryJob?.cancel()
        super.onCleared()
    }

    private suspend fun loadData(startedEpoch: Int, current: PerfectCampusSession) {
        val cardResult = withContext(Dispatchers.IO) {
            runCatching { client.fetchCard(current) }
        }
        // 请求期间可能已退出/清空/重新登录：只丢弃旧会话的结果，不写存储也不动状态。
        if (!isCampusSessionCurrent(startedEpoch, current)) return
        val fetched = cardResult.getOrNull()
        if (fetched == null) {
            val error = cardResult.exceptionOrNull() ?: return
            val authFailure = error.isAuthFailure()
            if (authFailure) {
                withContext(storeDispatcher) {
                    if (isCampusSessionCurrent(startedEpoch, current)) {
                        runCatching { store.clear() }
                    }
                }
                if (!isCampusSessionCurrent(startedEpoch, current)) return
                session = null
                loggedIn = false
                cardNeedsLogin = true
            }
            if (card != null) {
                showMessage(if (authFailure) {
                    L10n.str(R.string.str_0462)
                } else {
                    L10n.str(R.string.str_0463)
                })
                return
            }
            if (authFailure) {
                showMessage(L10n.str(R.string.str_0464))
                return
            }
            throw error
        }
        val existing = card ?: withContext(storeDispatcher) {
            if (!isCampusSessionCurrent(startedEpoch, current)) return@withContext null
            runCatching { cardStore.read() }.getOrNull()
        }
        if (!isCampusSessionCurrent(startedEpoch, current)) return
        val update = CardRefreshPolicy.onSuccess(
            fetchedCard = fetched.card,
            transactionsFailed = fetched.transactionsFailed,
            existing = existing,
        )
        val next = update.card
        if (next != null) {
            if (update.persist) {
                withContext(storeDispatcher) {
                    if (isCampusSessionCurrent(startedEpoch, current)) {
                        runCatching { cardStore.write(next) }
                    }
                }
                if (!isCampusSessionCurrent(startedEpoch, current)) return
            }
            card = next
        } else if (existing != null && card == null) {
            // 仅内存状态缺失时用已有缓存恢复展示，不重复落盘。
            card = existing
        }
        cardNeedsLogin = false
        if (update.partialFailure) {
            // 余额请求成功但明细失败：提示部分失败，已有余额/交易保持不变。
            showMessage(L10n.str(R.string.str_0463))
            return
        }
        showMessage(L10n.str(R.string.str_0667), success = true)
    }

    private fun Throwable.isAuthFailure(): Boolean {
        val failure = this as? CampusException ?: return false
        if (failure.code == 401 || failure.code == 403) return true
        // 业务层失效时对方通常返回 HTTP 200 + 中文提示；这里只匹配明确的失效措辞，
        // 避免把"sessionId 获取失败""token 刷新"这类普通文案误判为登录失效。
        val text = failure.message.orEmpty()
        return AUTH_FAILURE_MARKERS.any { it in text }
    }

    private data class ClearAllResult(
        val deviceId: String?,
        val report: LocalDataClearReport,
    )

    private companion object {
        private val AUTH_FAILURE_MARKERS = listOf(
            "登录已失效",
            "登录失效",
            "登录过期",
            "登录已过期",
            "未登录",
            "请重新登录",
            "会话失效",
            "token失效",
            "token 失效",
        )
    }

    private fun friendly(error: Throwable): String {
        Log.w("SuesCampus", "User-facing operation failed", error)
        return when (error) {
            is IOException -> L10n.str(R.string.str_0465)
            else -> L10n.str(R.string.str_0466)
        }
    }

    private fun maskPhone(phone: String): String =
        if (phone.length < 7) phone else "${phone.take(3)}****${phone.takeLast(4)}"
}
