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
import com.sues.campusassistant.widget.WidgetConfigStore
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
import kotlinx.coroutines.Dispatchers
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
    var message by mutableStateOf(if (session == null) "尚未连接完美校园" else "")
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
                message = "验证码已发送"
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
            message = "请先连接完美校园"
            return
        }
        viewModelScope.launch {
            busy = true
            message = ""
            try {
                loadData()
            } catch (error: Exception) {
                message = friendly(error)
            } finally {
                busy = false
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
                message = "学习通新事项监听测试已开启，可能失败"
            } else {
                LearningMonitorStore.setEnabled(context, false)
                learningMonitorPendingEnable = false
                learningMonitorEnabled = false
                message = "学习通监听未开启：需要短信权限和通知使用权"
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
                message = "学习通监听已关闭：短信权限或通知使用权已失效"
            } else {
                learningMonitorEnabled = persistedEnabled
            }
        }
        val permissionChanges = buildList {
            if (
                (previousAccessibility && !accessibilityEnabled) ||
                (electricityWasEnabled && !accessibilityEnabled)
            ) {
                add("无障碍服务已关闭，宿舍余电功能已停用")
            } else if (!previousAccessibility && accessibilityEnabled) {
                add("无障碍服务已恢复，请按需重新开启宿舍余电")
            }
            if (
                (previousSms && !learningMonitorSmsGranted) ||
                (
                    (previousExpressEnabled || previousLearningMonitorEnabled) &&
                        !learningMonitorSmsGranted
                    )
            ) {
                add("短信权限已关闭，校园快递和学习通短信监听已停用")
            } else if (!previousSms && learningMonitorSmsGranted) {
                add("短信权限已恢复，请按需重新开启相关监听")
            }
            if (
                (previousNotificationAccess && !learningNotificationAccessGranted) ||
                (previousLearningMonitorEnabled && !learningNotificationAccessGranted)
            ) {
                add("通知使用权已关闭，学习通通知监听已停用")
            } else if (!previousNotificationAccess && learningNotificationAccessGranted) {
                add("通知使用权已恢复，请按需重新开启学习通监听")
            }
            if (!appNotificationsAllowed && remindersWereEnabled) {
                add("校园通通知权限已关闭，所有事项提醒已停用")
            } else if (!previousAppNotifications && appNotificationsAllowed) {
                add("校园通通知权限已恢复，请按需重新开启事项提醒")
            }
            if (previousInstallUnknownApps && !installUnknownAppsAllowed) {
                add("安装未知应用权限已关闭，自动更新暂时无法安装")
            } else if (!previousInstallUnknownApps && installUnknownAppsAllowed) {
                add("安装未知应用权限已恢复")
            }
            if (previousExactAlarm && !exactAlarmAllowed) {
                add("精确提醒权限已关闭，提醒可能延迟")
            } else if (!previousExactAlarm && exactAlarmAllowed) {
                add("精确提醒权限已恢复")
            }
        }
        if (permissionChanges.isNotEmpty()) {
            permissionNotice = permissionChanges.joinToString("；")
        }
        AcademicReminderScheduler.refresh(context, academicSnapshot)
        LearningReminderScheduler.refresh(context, learningSnapshot)
        NextClassWidgetProvider.updateAll(context)
        if (ujingState?.order?.running == true) {
            refreshLaundry(silent = true)
        }
        if (ElectricityAutomationStore.consumeCompleted(context)) {
            needsReloginAfterElectricity = true
            message = "余电已更新；官方完美校园登录可能使校园卡会话失效"
            automationStatus = "余电查询已完成"
            ElectricityAutomationStore.writeStatus(context, automationStatus)
        } else {
            automationStatus = ElectricityAutomationStore.readStatus(context)
        }
    }

    fun startElectricityAutomation(): Boolean {
        if (!electricityFeatureEnabled) return false
        if (!accessibilityEnabled) return false
        if (!roomPath.all(String::isNotBlank)) return false
        if (!ElectricityAutomationService.requestElectricityFlow()) return false
        message = "已打开完美校园；如未登录请先登录，之后会自动查询余电"
        automationStatus = "等待完美校园首页；如未登录请先登录"
        return true
    }

    fun startElectricityRecharge(): Boolean {
        if (!electricityFeatureEnabled) return false
        if (!accessibilityEnabled) return false
        if (!roomPath.all(String::isNotBlank)) return false
        if (!ElectricityAutomationService.requestElectricityFlow(
                ElectricityAutomationAction.RECHARGE
            )
        ) return false
        message = "正在进入电费查询结果，之后请自行填写金额并确认充值"
        automationStatus = "正在准备电费充值页面"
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
            "宿舍余电功能已开启"
        } else {
            "宿舍余电功能已关闭，首页不再显示"
        }
    }

    fun saveRoomPath(values: List<String>) {
        if (values.size != ElectricityAutomationStore.roomPathLabels.size || values.any(String::isBlank)) {
            message = "请完整填写六项寝室路径"
            return
        }
        ElectricityAutomationStore.writeRoomPath(getApplication(), values)
        roomPath = values
        message = "寝室路径已保存"
    }

    fun saveAcademicCredentials(username: String, password: String) {
        val actualUsername = username.trim()
        if (actualUsername.isBlank() || password.isBlank()) {
            message = "请填写完整的教务账号和密码"
            return
        }
        runCatching { academicCredentials.write(actualUsername, password) }
            .onSuccess {
                academicUsername = actualUsername
                hasAcademicCredentials = true
                message = "教务账号已加密保存在本机"
            }
            .onFailure {
                message = "教务账号保存失败，请重试"
            }
    }

    fun logoutLearning() {
        val context = getApplication<Application>()
        learningStore.clear()
        learningSessionStore.clear()
        LearningMonitorStore.clear(context)
        learningSnapshot = null
        WebSessionCleaner.clearLearning()
        LearningReminderScheduler.clear(context)
        LearningBackgroundScheduler.cancel(context)
        learningHomeworkRemindersEnabled = false
        learningMonitorEnabled = false
        NextClassWidgetProvider.updateAll(context)
        message = "已退出学习通并清除本机缓存"
    }

    fun updateCourseReminders(enabled: Boolean) {
        AcademicReminderScheduler.setCourseEnabled(
            getApplication(),
            academicSnapshot,
            enabled,
        )
        courseRemindersEnabled = enabled
        message = if (enabled && academicSnapshot == null) {
            "课程提醒已开启，更新教务信息后生效"
        } else {
            if (enabled) "课程提醒已开启" else "课程提醒已关闭"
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
            "考试提醒已开启，更新教务或学习通信息后生效"
        } else {
            if (enabled) "考试提醒已开启" else "考试提醒已关闭"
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
            enabled && learningSnapshot == null -> "学习通作业提醒已开启，更新学习通信息后生效"
            enabled -> "学习通作业提醒已开启"
            else -> "学习通作业提醒已关闭"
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
            message = "通知使用权未开启，学习通监听尚未生效"
            return LearningMonitorEnableResult.NEEDS_NOTIFICATION_ACCESS
        }
        LearningMonitorStore.setPendingEnable(context, false)
        LearningMonitorStore.setEnabled(context, true)
        learningMonitorPendingEnable = false
        learningMonitorEnabled = true
        message = "学习通新事项监听测试已开启，可能失败"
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
        message = "学习通新事项监听测试已关闭"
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
        message = if (enabled) "U净洗衣完成提醒已开启" else "U净洗衣完成提醒已关闭"
    }

    fun updateExpressFeature(enabled: Boolean) {
        val context = getApplication<Application>()
        if (enabled && !hasExpressSmsPermission(context)) {
            expressMessage = "需要短信读取权限才能开启校园快递测试功能"
            return
        }
        ExpressFeatureStore.writeEnabled(context, enabled)
        expressFeatureEnabled = enabled
        expressSmsPermissionGranted = hasExpressSmsPermission(context)
        expressMessage = if (enabled) "校园快递测试功能已开启" else "校园快递测试功能已关闭"
        if (enabled) refreshExpress()
    }

    fun refreshExpress() {
        val context = getApplication<Application>()
        if (!expressFeatureEnabled || expressBusy) return
        if (!hasExpressSmsPermission(context)) {
            expressMessage = "短信权限已失效，请重新开启校园快递测试功能"
            return
        }
        viewModelScope.launch {
            expressBusy = true
            expressMessage = ""
            try {
                expressParcels = withContext(Dispatchers.IO) {
                    ExpressSmsImporter.importAll(context, expressStore)
                }
                expressMessage = if (expressParcels.isEmpty()) {
                    "没有找到含学校货架号的取件短信"
                } else {
                    "已更新 ${expressParcels.size} 条校园取件通知"
                }
            } catch (_: SecurityException) {
                expressSmsPermissionGranted = false
                expressMessage = "短信权限已失效，请重新授权"
            } catch (error: Exception) {
                expressMessage = error.message ?: "读取取件短信失败"
            } finally {
                expressBusy = false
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
                laundryMessage = "U净验证码已发送"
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
            if (!silent) laundryMessage = "请先在账户页登录 U净"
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
            laundryMessage = "请等待当前洗衣状态更新完成"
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
        laundryMessage = "已退出 U净并清除本机洗衣数据"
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
        store.clear()
        cardStore.clear()
        session = null
        pendingLogin = null
        loggedIn = false
        cardNeedsLogin = false
        card = null
        electricityReading = null
        needsReloginAfterElectricity = false
        NextClassWidgetProvider.updateAll(getApplication())
        message = "已清除本机完美校园登录"
    }

    fun updateAppearance(value: AppearanceSettings) {
        appearance = value.normalized()
        appearanceStore.write(appearance)
        NextClassWidgetProvider.updateAll(getApplication())
    }

    fun importAppearanceImage(uri: Uri) {
        if (appearanceBusy) return
        viewModelScope.launch {
            appearanceBusy = true
            appearanceMessage = ""
            val result = backgroundImageProcessor.import(uri)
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
                appearanceMessage = "背景图片已保存"
            } else {
                appearanceMessage = result.exceptionOrNull()?.message ?: "图片导入失败"
            }
            appearanceBusy = false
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
            "已恢复默认外观，图片背景已保留"
        } else {
            "已恢复默认外观"
        }
        NextClassWidgetProvider.updateAll(getApplication())
    }

    fun clearAllLocalData(): Boolean {
        if (busy || laundryBusy || AcademicSyncStatus.running) {
            message = "请等待当前操作结束后再清空本地数据"
            return false
        }
        val context = getApplication<Application>()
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
        WidgetConfigStore(context).clear()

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
        NextClassWidgetProvider.updateAll(context)
        message = "本地数据已清空"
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
        viewModelScope.launch {
            busy = true
            message = ""
            try {
                val value = withContext(Dispatchers.IO) { block() }
                store.write(value)
                session = value
                pendingLogin = null
                loggedIn = true
                cardNeedsLogin = false
                needsReloginAfterElectricity = false
                loadData()
            } catch (error: Exception) {
                message = friendly(error)
            } finally {
                busy = false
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
                    "暂无进行中的 U净订单"
                } else if (order.running) {
                    "U净订单运行中"
                } else {
                    "订单状态：${order.statusRemark.ifBlank { "等待启动" }}"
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

    private suspend fun loadData() {
        val current = session ?: return
        val cardResult = withContext(Dispatchers.IO) {
            runCatching { client.fetchCard(current) }
        }
        cardResult.onSuccess {
            card = it
            runCatching { cardStore.write(it) }
            NextClassWidgetProvider.updateAll(getApplication())
            cardNeedsLogin = false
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
                    "完美校园登录已失效，正在显示上次缓存"
                } else {
                    "校园卡更新失败，正在显示上次缓存"
                }
                return
            }
            if (error.isAuthFailure()) {
                message = "完美校园登录已失效，请重新登录"
                return
            }
            throw error
        }
        message = "校园卡数据已更新"
    }

    private fun Throwable.isAuthFailure(): Boolean {
        if (this !is CampusException) return false
        val text = message.orEmpty().lowercase()
        return "token" in text || "登录" in text || "session" in text
    }

    private fun friendly(error: Throwable): String = when (error) {
        is UjingException -> error.message
        is CampusException -> error.message.orEmpty()
        is IOException -> "网络连接失败，请检查网络后重试"
        else -> error.message ?: "操作暂未完成"
    }

    private fun maskPhone(phone: String): String =
        if (phone.length < 7) phone else "${phone.take(3)}****${phone.takeLast(4)}"
}
