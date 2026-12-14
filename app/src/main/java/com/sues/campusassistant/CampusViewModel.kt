package com.sues.campusassistant

import android.app.Application
import android.Manifest
import android.app.AlarmManager
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import com.sues.campusassistant.data.NavigationOrderStore
import com.sues.campusassistant.data.PendingLogin
import com.sues.campusassistant.data.PerfectCampusClient
import com.sues.campusassistant.data.SessionStore
import com.sues.campusassistant.data.UjingClient
import com.sues.campusassistant.data.UjingException
import com.sues.campusassistant.data.UjingState
import com.sues.campusassistant.data.UjingStore
import com.sues.campusassistant.data.WebSessionCleaner
import com.sues.campusassistant.data.WebShortcutStore
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.PerfectCampusSession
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
    private var session: PerfectCampusSession? = store.read()
    private var ujingState: UjingState? = ujingStore.read()
    private var pendingLogin: PendingLogin? = null
    // 完美校园会话代次：退出/清空本地数据时递增，使在途登录/刷新结果失效。
    private var campusSessionEpoch = 0
    private var refreshJob: Job? = null
    private var authJob: Job? = null
    private var expressJob: Job? = null
    // 本地数据代次：清空本地数据时递增，阻止旧快递/外观任务在清空后回写 UI 或存储。
    private var localDataEpoch = 0

    var deviceId: String = store.deviceId()
        private set
    var loggedIn by mutableStateOf(session != null)
        private set
    var cardNeedsLogin by mutableStateOf(false)
        private set
    var card by mutableStateOf(cardStore.read())
        private set
    var electricityReading by mutableStateOf<ElectricityReading?>(null)
        private set
    var accessibilityEnabled by mutableStateOf(false)
        private set
    var electricityFeatureEnabled by mutableStateOf(
        ElectricityAutomationStore.readFeatureEnabled(application)
    )
        private set
    var needsReloginAfterElectricity by mutableStateOf(false)
        private set
    var automationStatus by mutableStateOf("")
        private set
    var roomPath by mutableStateOf(ElectricityAutomationStore.readRoomPath(application))
        private set
    var academicSnapshot by mutableStateOf(academicStore.read())
        private set
    var learningSnapshot by mutableStateOf(learningStore.read())
        private set
    var expressFeatureEnabled by mutableStateOf(ExpressFeatureStore.isEnabled(application))
        private set
    var expressSmsPermissionGranted by mutableStateOf(
        hasExpressSmsPermission(application)
    )
        private set
    var expressParcels by mutableStateOf(expressStore.read())
        private set
    var expressBusy by mutableStateOf(false)
        private set
    var expressMessage by mutableStateOf("")
        private set
    var homeModules by mutableStateOf(homeLayoutStore.read())
        private set
    var navigationOrder by mutableStateOf(navigationOrderStore.read())
        private set
    var navigationVisibility by mutableStateOf(navigationOrderStore.readVisibility())
        private set
    var academicUsername by mutableStateOf(academicCredentials.read()?.username.orEmpty())
        private set
    var hasAcademicCredentials by mutableStateOf(academicUsername.isNotBlank())
        private set
    var courseRemindersEnabled by mutableStateOf(
        AcademicReminderScheduler.isCourseEnabled(application)
    )
        private set
    var examRemindersEnabled by mutableStateOf(
        AcademicReminderScheduler.isExamEnabled(application)
    )
        private set
    var learningHomeworkRemindersEnabled by mutableStateOf(
        LearningReminderScheduler.isHomeworkEnabled(application)
    )
        private set
    var learningMonitorEnabled by mutableStateOf(
        LearningMonitorStore.isEnabled(application)
    )
        private set
    var learningMonitorSmsGranted by mutableStateOf(hasExpressSmsPermission(application))
        private set
    var learningNotificationAccessGranted by mutableStateOf(
        hasNotificationListenerAccess(application)
    )
        private set
    var appNotificationsAllowed by mutableStateOf(
        NotificationManagerCompat.from(application).areNotificationsEnabled()
    )
        private set
    var installUnknownAppsAllowed by mutableStateOf(
        application.packageManager.canRequestPackageInstalls()
    )
        private set
    var exactAlarmAllowed by mutableStateOf(
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            application.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    )
        private set
    var learningMonitorPendingEnable by mutableStateOf(
        LearningMonitorStore.hasPendingEnable(application)
    )
        private set
    var permissionNotice by mutableStateOf("")
        private set
    val learningMonitorEffective: Boolean
        get() = learningMonitorEnabled &&
            learningMonitorSmsGranted &&
            learningNotificationAccessGranted
    var laundryReminderEnabled by mutableStateOf(
        LaundryReminderScheduler.isEnabled(application)
    )
        private set
    var laundryLoggedIn by mutableStateOf(ujingState != null)
        private set
    var laundryPhoneMasked by mutableStateOf(ujingState?.session?.phone?.let(::maskPhone).orEmpty())
        private set
    var laundryOrder by mutableStateOf(ujingState?.order)
        private set
    var laundryHistory by mutableStateOf(ujingState?.history.orEmpty())
        private set
    var laundryBusy by mutableStateOf(false)
        private set
    var laundryCodeSent by mutableStateOf(false)
        private set
    var laundryMessage by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf(if (session == null) L10n.str(R.string.str_0662) else "")
        private set
    var appearance by mutableStateOf(appearanceStore.read())
        private set
    var appearanceBusy by mutableStateOf(false)
        private set
    var appearanceMessage by mutableStateOf("")
        private set

    init {
        electricityReading = ElectricityAutomationStore.readResult(application)
        automationStatus = ElectricityAutomationStore.readStatus(application)
        accessibilityEnabled = AccessibilityStatus.isEnabled(application)
        if (session != null && card == null) refresh()
        ujingState?.order?.takeIf {
            it.running && laundryReminderEnabled
        }?.let {
            LaundryReminderScheduler.schedule(application, it)
        }
    }

    fun sendCode(phone: String) {
        if (phone.trim().length < 5 || busy) return
        viewModelScope.launch {
            busy = true
            message = ""
            try {
                withContext(Dispatchers.IO) {
                    val pending = pendingLogin ?: client.beginLogin(deviceId).also { pendingLogin = it }
                    client.sendCode(pending, phone.trim())
                }
                message = L10n.str(R.string.str_0398)
            } catch (error: Exception) {
                message = friendly(error)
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
            message = L10n.str(R.string.str_0399)
            return
        }
        // 连点刷新或“下拉 + onResume”会并发进入 loadData，旧请求可能覆盖新数据。
        if (busy) return
        val startedEpoch = campusSessionEpoch
        val current = session ?: return
        busy = true
        message = ""
        refreshJob = viewModelScope.launch {
            try {
                loadData(startedEpoch, current)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (startedEpoch == campusSessionEpoch) message = friendly(error)
            } finally {
                if (startedEpoch == campusSessionEpoch) busy = false
            }
        }
    }

    fun onResume() {
        val context = getApplication<Application>()
        val previousAccessibility = accessibilityEnabled
        val previousSms = learningMonitorSmsGranted
        val previousNotificationAccess = learningNotificationAccessGranted
        val previousAppNotifications = appNotificationsAllowed
        val previousInstallUnknownApps = installUnknownAppsAllowed
        val previousExactAlarm = exactAlarmAllowed
        val previousExpressEnabled = expressFeatureEnabled
        val previousLearningMonitorEnabled = learningMonitorEnabled
        refreshPermissionState(context)
        electricityFeatureEnabled = ElectricityAutomationStore.readFeatureEnabled(context)
        val electricityWasEnabled = electricityFeatureEnabled
        if (electricityFeatureEnabled && !accessibilityEnabled) {
            ElectricityAutomationStore.writeFeatureEnabled(context, false)
            electricityFeatureEnabled = false
        }
        electricityReading = ElectricityAutomationStore.readResult(context)
        roomPath = ElectricityAutomationStore.readRoomPath(context)
        academicSnapshot = academicStore.read()
        learningSnapshot = learningStore.read()
        expressFeatureEnabled = ExpressFeatureStore.isEnabled(context)
        if (expressFeatureEnabled && !learningMonitorSmsGranted) {
            ExpressFeatureStore.writeEnabled(context, false)
            expressFeatureEnabled = false
        }
        expressParcels = expressStore.read()
        academicUsername = academicCredentials.read()?.username.orEmpty()
        hasAcademicCredentials = academicUsername.isNotBlank()
        courseRemindersEnabled = AcademicReminderScheduler.isCourseEnabled(context)
        examRemindersEnabled = AcademicReminderScheduler.isExamEnabled(context)
        learningHomeworkRemindersEnabled = LearningReminderScheduler.isHomeworkEnabled(context)
        laundryReminderEnabled = LaundryReminderScheduler.isEnabled(context)
        val remindersWereEnabled = courseRemindersEnabled ||
            examRemindersEnabled ||
            learningHomeworkRemindersEnabled ||
            laundryReminderEnabled
        if (
            !appNotificationsAllowed &&
            remindersWereEnabled
        ) {
            AcademicReminderScheduler.setCourseEnabled(context, academicSnapshot, false)
            AcademicReminderScheduler.setExamEnabled(context, academicSnapshot, false)
            LearningReminderScheduler.setHomeworkEnabled(context, learningSnapshot, false)
            LaundryReminderScheduler.clear(context)
            courseRemindersEnabled = false
            examRemindersEnabled = false
            learningHomeworkRemindersEnabled = false
            laundryReminderEnabled = false
        }
        if (learningMonitorPendingEnable) {
            if (learningMonitorSmsGranted && learningNotificationAccessGranted) {
                LearningMonitorStore.setPendingEnable(context, false)
                LearningMonitorStore.setEnabled(context, true)
                learningMonitorPendingEnable = false
                learningMonitorEnabled = true
                message = L10n.str(R.string.str_0400)
            } else {
                LearningMonitorStore.setEnabled(context, false)
                learningMonitorPendingEnable = false
                learningMonitorEnabled = false
                message = L10n.str(R.string.str_0401)
            }
        } else {
            val persistedEnabled = LearningMonitorStore.isEnabled(context)
            if (
                persistedEnabled &&
                (!learningMonitorSmsGranted || !learningNotificationAccessGranted)
            ) {
                LearningMonitorStore.setEnabled(context, false)
                LearningBackgroundScheduler.cancel(context)
                learningMonitorEnabled = false
                message = L10n.str(R.string.str_0402)
            } else {
                learningMonitorEnabled = persistedEnabled
            }
        }
        val permissionChanges = buildList {
            if (
                (previousAccessibility && !accessibilityEnabled) ||
                (electricityWasEnabled && !accessibilityEnabled)
            ) {
                add(L10n.str(R.string.str_0403))
            } else if (!previousAccessibility && accessibilityEnabled) {
                add(L10n.str(R.string.str_0404))
            }
            if (
                (previousSms && !learningMonitorSmsGranted) ||
                (
                    (previousExpressEnabled || previousLearningMonitorEnabled) &&
                        !learningMonitorSmsGranted
                    )
            ) {
                add(L10n.str(R.string.str_0405))
            } else if (!previousSms && learningMonitorSmsGranted) {
                add(L10n.str(R.string.str_0406))
            }
            if (
                (previousNotificationAccess && !learningNotificationAccessGranted) ||
                (previousLearningMonitorEnabled && !learningNotificationAccessGranted)
            ) {
                add(L10n.str(R.string.str_0407))
            } else if (!previousNotificationAccess && learningNotificationAccessGranted) {
                add(L10n.str(R.string.str_0408))
            }
            if (!appNotificationsAllowed && remindersWereEnabled) {
                add(L10n.str(R.string.str_0409))
            } else if (!previousAppNotifications && appNotificationsAllowed) {
                add(L10n.str(R.string.str_0410))
            }
            if (previousInstallUnknownApps && !installUnknownAppsAllowed) {
                add(L10n.str(R.string.str_0411))
            } else if (!previousInstallUnknownApps && installUnknownAppsAllowed) {
                add(L10n.str(R.string.str_0412))
            }
            if (previousExactAlarm && !exactAlarmAllowed) {
                add(L10n.str(R.string.str_0413))
            } else if (!previousExactAlarm && exactAlarmAllowed) {
                add(L10n.str(R.string.str_0414))
            }
        }
        if (permissionChanges.isNotEmpty()) {
            permissionNotice = permissionChanges.joinToString("；")
        }
        AcademicReminderScheduler.refresh(context, academicSnapshot)
        LearningReminderScheduler.refresh(context, learningSnapshot)
        if (ujingState?.order?.running == true) {
            refreshLaundry(silent = true)
        }
        if (ElectricityAutomationStore.consumeCompleted(context)) {
            needsReloginAfterElectricity = true
            message = L10n.str(R.string.str_0415)
            automationStatus = L10n.str(R.string.str_0416)
            ElectricityAutomationStore.writeStatus(context, automationStatus)
        } else {
            automationStatus = ElectricityAutomationStore.readStatus(context)
        }
    }

    fun startElectricityAutomation(): Boolean {
        if (!electricityFeatureEnabled) return false
        if (!accessibilityEnabled) return false
        if (!roomPath.all(String::isNotBlank)) return false
        if (isElectricityBlockedByParallelTask()) return false
        if (!ElectricityAutomationService.requestElectricityFlow()) return false
        message = L10n.str(R.string.str_0417)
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
        message = L10n.str(R.string.str_0419)
        automationStatus = L10n.str(R.string.str_0420)
        return true
    }

    /** 教务同步或 VPN 自动连接/断开进行中时，拒绝启动电费自动化，避免抢占前台界面。 */
    private fun isElectricityBlockedByParallelTask(): Boolean {
        if (!AcademicSyncStatus.running && !ElectricityAutomationService.isVpnBusy()) return false
        message = L10n.str(R.string.str_0466)
        return true
    }

    fun updateElectricityFeature(enabled: Boolean) {
        ElectricityAutomationStore.writeFeatureEnabled(getApplication(), enabled)
        electricityFeatureEnabled = enabled
        if (!enabled) {
            automationStatus = ""
            needsReloginAfterElectricity = false
            ElectricityAutomationStore.writeStatus(getApplication(), "")
        }
        message = if (enabled) {
            L10n.str(R.string.str_0421)
        } else {
            L10n.str(R.string.str_0422)
        }
    }

    fun saveRoomPath(values: List<String>) {
        if (values.size != ElectricityAutomationStore.roomPathLabels.size || values.any(String::isBlank)) {
            message = L10n.str(R.string.str_0423)
            return
        }
        ElectricityAutomationStore.writeRoomPath(getApplication(), values)
        roomPath = values
        message = L10n.str(R.string.str_0424)
    }

    fun saveAcademicCredentials(username: String, password: String) {
        val actualUsername = username.trim()
        if (actualUsername.isBlank() || password.isBlank()) {
            message = L10n.str(R.string.str_0425)
            return
        }
        runCatching { academicCredentials.write(actualUsername, password) }
            .onSuccess {
                academicUsername = actualUsername
                hasAcademicCredentials = true
                message = L10n.str(R.string.str_0426)
            }
            .onFailure {
                message = L10n.str(R.string.str_0427)
            }
    }

    fun logoutLearning() {
        val context = getApplication<Application>()
        // clear() 会递增 LearningStore 的 ownerEpoch：正在同步的前台页面/后台 Worker 结果随之作废。
        learningStore.clear()
        learningSessionStore.clear()
        LearningMonitorStore.clear(context)
        learningSnapshot = null
        WebSessionCleaner.clearLearning()
        LearningReminderScheduler.clear(context)
        LearningBackgroundScheduler.cancel(context)
        learningHomeworkRemindersEnabled = false
        learningMonitorEnabled = false
        message = L10n.str(R.string.str_0428)
    }

    fun updateCourseReminders(enabled: Boolean) {
        AcademicReminderScheduler.setCourseEnabled(
            getApplication(),
            academicSnapshot,
            enabled,
        )
        courseRemindersEnabled = enabled
        message = if (enabled && academicSnapshot == null) {
            L10n.str(R.string.str_0429)
        } else {
            if (enabled) L10n.str(R.string.str_0430) else L10n.str(R.string.str_0431)
        }
    }

    fun updateExamReminders(enabled: Boolean) {
        AcademicReminderScheduler.setExamEnabled(
            getApplication(),
            academicSnapshot,
            enabled,
        )
        examRemindersEnabled = enabled
        LearningReminderScheduler.refresh(getApplication(), learningSnapshot)
        message = if (enabled && academicSnapshot == null && learningSnapshot == null) {
            L10n.str(R.string.str_0432)
        } else {
            if (enabled) L10n.str(R.string.str_0433) else L10n.str(R.string.str_0434)
        }
    }

    fun updateLearningHomeworkReminders(enabled: Boolean) {
        LearningReminderScheduler.setHomeworkEnabled(
            getApplication(),
            learningSnapshot,
            enabled,
        )
        learningHomeworkRemindersEnabled = enabled
        message = when {
            enabled && learningSnapshot == null -> L10n.str(R.string.str_0663)
            enabled -> L10n.str(R.string.str_0435)
            else -> L10n.str(R.string.str_0436)
        }
    }

    fun requestLearningMonitorEnable(): LearningMonitorEnableResult {
        val context = getApplication<Application>()
        refreshPermissionState(context)
        if (!learningMonitorSmsGranted) {
            LearningMonitorStore.setPendingEnable(context, false)
            LearningMonitorStore.setEnabled(context, false)
            learningMonitorPendingEnable = false
            learningMonitorEnabled = false
            LearningBackgroundScheduler.cancel(context)
            return LearningMonitorEnableResult.NEEDS_SMS_PERMISSION
        }
        if (!learningNotificationAccessGranted) {
            LearningMonitorStore.setEnabled(context, false)
            LearningMonitorStore.setPendingEnable(context, true)
            learningMonitorPendingEnable = true
            learningMonitorEnabled = false
            LearningBackgroundScheduler.cancel(context)
            message = L10n.str(R.string.str_0437)
            return LearningMonitorEnableResult.NEEDS_NOTIFICATION_ACCESS
        }
        LearningMonitorStore.setPendingEnable(context, false)
        LearningMonitorStore.setEnabled(context, true)
        learningMonitorPendingEnable = false
        learningMonitorEnabled = true
        message = L10n.str(R.string.str_0438)
        return LearningMonitorEnableResult.ENABLED
    }

    fun updateLearningMonitor(enabled: Boolean) {
        if (enabled) {
            requestLearningMonitorEnable()
            return
        }
        val context = getApplication<Application>()
        LearningMonitorStore.setPendingEnable(context, false)
        LearningMonitorStore.setEnabled(context, false)
        learningMonitorPendingEnable = false
        learningMonitorEnabled = false
        LearningBackgroundScheduler.cancel(context)
        message = L10n.str(R.string.str_0439)
    }

    fun refreshPermissions() {
        refreshPermissionState(getApplication())
    }

    fun clearPermissionNotice() {
        permissionNotice = ""
    }

    fun updateLaundryReminder(enabled: Boolean) {
        LaundryReminderScheduler.setEnabled(getApplication(), enabled, laundryOrder)
        laundryReminderEnabled = enabled
        message = if (enabled) L10n.str(R.string.str_0440) else L10n.str(R.string.str_0441)
    }

    fun updateExpressFeature(enabled: Boolean) {
        val context = getApplication<Application>()
        if (enabled && !hasExpressSmsPermission(context)) {
            expressMessage = L10n.str(R.string.str_0442)
            return
        }
        ExpressFeatureStore.writeEnabled(context, enabled)
        expressFeatureEnabled = enabled
        expressSmsPermissionGranted = hasExpressSmsPermission(context)
        expressMessage = if (enabled) L10n.str(R.string.str_0443) else L10n.str(R.string.str_0444)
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
                expressParcels = parcels
                expressMessage = if (expressParcels.isEmpty()) {
                    L10n.str(R.string.str_0446)
                } else {
                    L10n.str(R.string.str_0664, expressParcels.size)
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
        expressParcels = expressStore.markPicked(id)
    }

    fun clearExpressMessage() {
        expressMessage = ""
    }

    fun sendLaundryCode(phone: String) {
        val actualPhone = phone.trim()
        if (actualPhone.length < 6 || laundryBusy) return
        viewModelScope.launch {
            laundryBusy = true
            laundryMessage = ""
            try {
                withContext(Dispatchers.IO) { ujingClient.sendCode(actualPhone) }
                laundryCodeSent = true
                laundryMessage = L10n.str(R.string.str_0449)
            } catch (error: Exception) {
                laundryMessage = friendly(error)
            } finally {
                laundryBusy = false
            }
        }
    }

    fun loginLaundry(phone: String, code: String) {
        val actualPhone = phone.trim()
        val actualCode = code.trim()
        if (actualPhone.length < 6 || actualCode.length < 4 || laundryBusy) return
        viewModelScope.launch {
            laundryBusy = true
            laundryMessage = ""
            try {
                val loginSession = withContext(Dispatchers.IO) {
                    ujingClient.login(actualPhone, actualCode)
                }
                val state = UjingState(loginSession, null)
                ujingStore.write(state)
                ujingState = state
                laundryLoggedIn = true
                laundryPhoneMasked = maskPhone(actualPhone)
                laundryOrder = null
        laundryHistory = emptyList()
                laundryCodeSent = false
                LaundryReminderScheduler.cancel(getApplication())
                refreshLaundryInternal(silent = false)
            } catch (error: Exception) {
                laundryMessage = friendly(error)
            } finally {
                laundryBusy = false
            }
        }
    }

    fun refreshLaundry(silent: Boolean = false) {
        if (laundryBusy) return
        val current = ujingState
        if (current == null) {
            if (!silent) laundryMessage = L10n.str(R.string.str_0450)
            return
        }
        viewModelScope.launch {
            laundryBusy = true
            if (!silent) laundryMessage = ""
            try {
                refreshLaundryInternal(silent)
            } catch (error: Exception) {
                laundryMessage = friendly(error)
            } finally {
                laundryBusy = false
            }
        }
    }

    fun logoutLaundry() {
        if (laundryBusy) {
            laundryMessage = L10n.str(R.string.str_0451)
            return
        }
        ujingStore.clear()
        ujingState = null
        laundryLoggedIn = false
        laundryPhoneMasked = ""
        laundryOrder = null
        laundryHistory = emptyList()
        laundryBusy = false
        laundryCodeSent = false
        LaundryReminderScheduler.cancel(getApplication())
        laundryMessage = L10n.str(R.string.str_0452)
    }

    fun clearLaundryMessage() {
        laundryMessage = ""
    }

    fun updateNavigationOrder(order: List<String>) {
        navigationOrderStore.write(order)
        navigationOrder = navigationOrderStore.read()
    }

    fun isNavigationVisible(pageName: String): Boolean =
        if (pageName in setOf("HOME", "TOOLBOX", "ACCOUNT")) true
        else navigationVisibility[pageName] ?: true

    fun updateNavigationVisibility(pageName: String, visible: Boolean) {
        if (pageName in setOf("HOME", "TOOLBOX", "ACCOUNT")) return
        navigationOrderStore.writeVisible(pageName, visible)
        navigationVisibility = navigationOrderStore.readVisibility()
    }

    fun updateHomeModules(modules: List<HomeWidgetPlacement>) {
        homeLayoutStore.write(modules)
        homeModules = homeLayoutStore.read()
    }

    fun dismissReloginPrompt() {
        needsReloginAfterElectricity = false
    }

    fun clearMessage() {
        message = ""
    }

    fun clearAutomationStatus() {
        automationStatus = ""
        ElectricityAutomationStore.writeStatus(getApplication(), "")
    }

    fun disconnect() {
        // 先让会话代次递增并取消在途登录/刷新；旧响应回来时代次不匹配，不会再写 cardStore/UI。
        campusSessionEpoch += 1
        refreshJob?.cancel()
        authJob?.cancel()
        refreshJob = null
        authJob = null
        busy = false
        store.clear()
        cardStore.clear()
        session = null
        pendingLogin = null
        loggedIn = false
        cardNeedsLogin = false
        card = null
        electricityReading = null
        needsReloginAfterElectricity = false
        message = L10n.str(R.string.str_0453)
    }

    fun updateAppearance(value: AppearanceSettings) {
        appearance = value.normalized()
        appearanceStore.write(appearance)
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
        appearanceStore.deleteBackground()
        updateAppearance(
            appearance.copy(
                backgroundMode = BackgroundMode.THEME,
                imagePath = null,
                blurRadius = 0f,
            )
        )
    }

    fun resetAppearance() {
        val keepImage = appearance.imagePath == AppearanceFiles.BACKGROUND &&
            appearanceStore.backgroundFile().isFile
        appearance = AppearanceSettings().copy(
            backgroundMode = if (keepImage) BackgroundMode.IMAGE else BackgroundMode.THEME,
            imagePath = if (keepImage) AppearanceFiles.BACKGROUND else null,
        ).normalized()
        appearanceStore.write(appearance)
        appearanceMessage = if (keepImage) {
            L10n.str(R.string.str_0456)
        } else {
            L10n.str(R.string.str_0457)
        }
    }

    fun clearAllLocalData(): Boolean {
        if (busy || laundryBusy || expressBusy || appearanceBusy || AcademicSyncStatus.running) {
            message = L10n.str(R.string.str_0458)
            return false
        }
        val context = getApplication<Application>()
        // 先立起代次屏障并取消在途任务，再清存储；旧任务即使在阻塞 IO 中真正落地，
        // 也无法通过代次校验重新发布 UI 或覆盖刚清空的数据。
        localDataEpoch += 1
        campusSessionEpoch += 1
        refreshJob?.cancel()
        authJob?.cancel()
        expressJob?.cancel()
        refreshJob = null
        authJob = null
        expressJob = null
        busy = false
        store.clear()
        store.clearDeviceId()
        ujingStore.clear()
        cardStore.clear()
        academicCredentials.clear()
        academicStore.clear()
        learningStore.clear()
        learningSessionStore.clear()
        LearningMonitorStore.clear(context)
        homeLayoutStore.clear()
        navigationOrderStore.clear()
        expressStore.clear()
        ExpressFeatureStore.clear(context)
        ElectricityAutomationStore.clear(context)
        AcademicReminderScheduler.clear(context)
        LearningReminderScheduler.clear(context)
        LearningBackgroundScheduler.cancel(context)
        LaundryReminderScheduler.clear(context)
        webShortcutStore.clear()
        AndroidUpdateStorage.clear(context)
        WebSessionCleaner.clearAll(context)
        appearanceStore.clear()

        deviceId = store.deviceId()
        ujingState = null
        session = null
        pendingLogin = null
        loggedIn = false
        cardNeedsLogin = false
        card = null
        electricityReading = null
        electricityFeatureEnabled = false
        needsReloginAfterElectricity = false
        automationStatus = ""
        roomPath = List(ElectricityAutomationStore.roomPathLabels.size) { "" }
        academicSnapshot = null
        learningSnapshot = null
        expressFeatureEnabled = false
        expressSmsPermissionGranted = hasExpressSmsPermission(context)
        expressParcels = emptyList()
        expressBusy = false
        expressMessage = ""
        homeModules = homeLayoutStore.read()
        navigationOrder = navigationOrderStore.read()
        navigationVisibility = navigationOrderStore.readVisibility()
        academicUsername = ""
        hasAcademicCredentials = false
        courseRemindersEnabled = false
        examRemindersEnabled = false
        learningHomeworkRemindersEnabled = false
        learningMonitorEnabled = false
        learningMonitorPendingEnable = false
        permissionNotice = ""
        laundryReminderEnabled = LaundryReminderScheduler.isEnabled(context)
        laundryLoggedIn = false
        laundryPhoneMasked = ""
        laundryOrder = null
        laundryHistory = emptyList()
        laundryBusy = false
        laundryCodeSent = false
        laundryMessage = ""
        appearance = AppearanceSettings()
        appearanceBusy = false
        appearanceMessage = ""
        message = L10n.str(R.string.str_0459)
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

    private fun refreshPermissionState(context: Application) {
        accessibilityEnabled = AccessibilityStatus.isEnabled(context)
        learningMonitorSmsGranted = hasExpressSmsPermission(context)
        expressSmsPermissionGranted = learningMonitorSmsGranted
        learningNotificationAccessGranted = hasNotificationListenerAccess(context)
        appNotificationsAllowed =
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        installUnknownAppsAllowed = context.packageManager.canRequestPackageInstalls()
        exactAlarmAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    private fun authenticate(block: () -> PerfectCampusSession) {
        if (busy) return
        val startedEpoch = campusSessionEpoch
        busy = true
        message = ""
        authJob = viewModelScope.launch {
            try {
                val value = withContext(Dispatchers.IO) { block() }
                // 登录期间用户已退出/清空：旧登录响应不得恢复会话。
                if (startedEpoch != campusSessionEpoch) return@launch
                store.write(value)
                session = value
                pendingLogin = null
                loggedIn = true
                cardNeedsLogin = false
                needsReloginAfterElectricity = false
                loadData(startedEpoch, value)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (startedEpoch == campusSessionEpoch) message = friendly(error)
            } finally {
                if (startedEpoch == campusSessionEpoch) busy = false
            }
        }
    }

    private suspend fun refreshLaundryInternal(silent: Boolean) {
        val current = ujingState ?: return
        try {
            val (order, history) = withContext(Dispatchers.IO) {
                val running = ujingClient.fetchRunningOrder(current.session)
                val washerAndDryer = ujingClient.fetchHistory(current.session)
                val water = try {
                    ujingClient.fetchWaterHistory(current.session)
                } catch (error: UjingException) {
                    if (error.authorizationFailure) throw error
                    emptyList()
                }
                running to (washerAndDryer + water)
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt }
            }
            val state = current.copy(order = order, history = history)
            ujingStore.write(state)
            ujingState = state
            laundryOrder = order
            laundryHistory = history
            if (laundryReminderEnabled && order?.running == true) {
                LaundryReminderScheduler.schedule(getApplication(), order)
            } else {
                LaundryReminderScheduler.cancel(getApplication())
            }
            if (!silent) {
                laundryMessage = if (order == null) {
                    L10n.str(R.string.str_0460)
                } else if (order.running) {
                    L10n.str(R.string.str_0461)
                } else {
                    L10n.str(R.string.str_0665, order.statusRemark.ifBlank { L10n.str(R.string.str_0666) })
                }
            }
        } catch (error: UjingException) {
            if (error.authorizationFailure) {
                ujingStore.clear()
                ujingState = null
                laundryLoggedIn = false
                laundryPhoneMasked = ""
                laundryOrder = null
                laundryHistory = emptyList()
                LaundryReminderScheduler.cancel(getApplication())
            }
            throw error
        }
    }

    private fun isCampusSessionCurrent(epoch: Int, value: PerfectCampusSession): Boolean =
        epoch == campusSessionEpoch && session === value

    private suspend fun loadData(startedEpoch: Int, current: PerfectCampusSession) {
        val cardResult = withContext(Dispatchers.IO) {
            runCatching { client.fetchCard(current) }
        }
        // 请求期间可能已退出/清空/重新登录：只丢弃旧会话的结果，不写存储也不动状态。
        if (!isCampusSessionCurrent(startedEpoch, current)) return
        cardResult.onSuccess { fetched ->
            val existing = card ?: runCatching { cardStore.read() }.getOrNull()
            val update = CardRefreshPolicy.onSuccess(
                fetchedCard = fetched.card,
                transactionsFailed = fetched.transactionsFailed,
                existing = existing,
            )
            val next = update.card
            if (next != null) {
                card = next
                if (update.persist) runCatching { cardStore.write(next) }
            } else if (existing != null && card == null) {
                // 仅内存状态缺失时用已有缓存恢复展示，不重复落盘。
                card = existing
            }
            cardNeedsLogin = false
            if (update.partialFailure) {
                // 余额请求成功但明细失败：提示部分失败，已有余额/交易保持不变。
                message = L10n.str(R.string.str_0463)
                return
            }
        }
        cardResult.exceptionOrNull()?.let { error ->
            if (error.isAuthFailure()) {
                store.clear()
                session = null
                loggedIn = false
                cardNeedsLogin = true
            }
            if (card != null) {
                message = if (error.isAuthFailure()) {
                    L10n.str(R.string.str_0462)
                } else {
                    L10n.str(R.string.str_0463)
                }
                return
            }
            if (error.isAuthFailure()) {
                message = L10n.str(R.string.str_0464)
                return
            }
            throw error
        }
        message = L10n.str(R.string.str_0667)
    }

    private fun Throwable.isAuthFailure(): Boolean {
        val failure = this as? CampusException ?: return false
        if (failure.code == 401 || failure.code == 403) return true
        // 业务层失效时对方通常返回 HTTP 200 + 中文提示；这里只匹配明确的失效措辞，
        // 避免把"sessionId 获取失败""token 刷新"这类普通文案误判为登录失效。
        val text = failure.message.orEmpty()
        return AUTH_FAILURE_MARKERS.any { it in text }
    }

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

    private fun friendly(error: Throwable): String = when (error) {
        is UjingException -> error.message
        is CampusException -> error.message.orEmpty()
        is IOException -> L10n.str(R.string.str_0465)
        else -> error.message ?: L10n.str(R.string.str_0466)
    }

    private fun maskPhone(phone: String): String =
        if (phone.length < 7) phone else "${phone.take(3)}****${phone.takeLast(4)}"
}
