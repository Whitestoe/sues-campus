package com.sues.campusassistant

import android.app.Application
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sues.campusassistant.data.AcademicCredentials
import com.sues.campusassistant.data.AcademicStore
import com.sues.campusassistant.data.AcademicSyncStatus
import com.sues.campusassistant.data.AccessibilityStatus
import com.sues.campusassistant.data.CampusException
import com.sues.campusassistant.data.CampusCardStore
import com.sues.campusassistant.data.ElectricityAutomationStore
import com.sues.campusassistant.data.ExpressFeatureStore
import com.sues.campusassistant.data.ExpressSmsImporter
import com.sues.campusassistant.data.ExpressSmsStore
import com.sues.campusassistant.data.HomeLayoutStore
import com.sues.campusassistant.data.HomeModule
import com.sues.campusassistant.data.LearningStore
import com.sues.campusassistant.data.PendingLogin
import com.sues.campusassistant.data.PerfectCampusClient
import com.sues.campusassistant.data.SessionStore
import com.sues.campusassistant.data.WebSessionCleaner
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.PerfectCampusSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class CampusViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val cardStore = CampusCardStore(application)
    private val client = PerfectCampusClient()
    private val academicStore = AcademicStore(application)
    private val academicCredentials = AcademicCredentials(application)
    private val learningStore = LearningStore(application)
    private val homeLayoutStore = HomeLayoutStore(application)
    private val expressStore = ExpressSmsStore(application)
    private var session: PerfectCampusSession? = store.read()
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
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf(if (session == null) "尚未连接完美校园" else "")
        private set

    init {
        electricityReading = ElectricityAutomationStore.readResult(application)
        automationStatus = ElectricityAutomationStore.readStatus(application)
        accessibilityEnabled = AccessibilityStatus.isEnabled(application)
        if (session != null) refresh()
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
        accessibilityEnabled = AccessibilityStatus.isEnabled(context)
        electricityFeatureEnabled = ElectricityAutomationStore.readFeatureEnabled(context)
        electricityReading = ElectricityAutomationStore.readResult(context)
        roomPath = ElectricityAutomationStore.readRoomPath(context)
        academicSnapshot = academicStore.read()
        learningSnapshot = learningStore.read()
        expressFeatureEnabled = ExpressFeatureStore.isEnabled(context)
        expressSmsPermissionGranted = hasExpressSmsPermission(context)
        if (expressFeatureEnabled && !expressSmsPermissionGranted) {
            ExpressFeatureStore.writeEnabled(context, false)
            expressFeatureEnabled = false
        }
        expressParcels = expressStore.read()
        academicUsername = academicCredentials.read()?.username.orEmpty()
        hasAcademicCredentials = academicUsername.isNotBlank()
        courseRemindersEnabled = AcademicReminderScheduler.isCourseEnabled(context)
        examRemindersEnabled = AcademicReminderScheduler.isExamEnabled(context)
        learningHomeworkRemindersEnabled = LearningReminderScheduler.isHomeworkEnabled(context)
        AcademicReminderScheduler.refresh(context, academicSnapshot)
        LearningReminderScheduler.refresh(context, learningSnapshot)
        NextClassWidgetProvider.updateAll(context)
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
        learningSnapshot = null
        WebSessionCleaner.clearLearning()
        LearningReminderScheduler.clear(context)
        learningHomeworkRemindersEnabled = false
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
                    ExpressSmsImporter.importRecent(context, expressStore)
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

    fun setExpressPicked(id: String, picked: Boolean) {
        expressParcels = expressStore.setPicked(id, picked)
    }

    fun clearExpressMessage() {
        expressMessage = ""
    }

    fun updateHomeModules(modules: List<HomeModule>) {
        if (modules.isEmpty()) {
            message = "首页至少保留一个模块"
            return
        }
        homeLayoutStore.write(modules)
        homeModules = homeLayoutStore.read()
        message = "首页布局已保存"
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
        message = "已清除本机完美校园登录"
    }

    fun clearAllLocalData(): Boolean {
        if (busy || AcademicSyncStatus.running) {
            message = "请等待当前操作结束后再清空本地数据"
            return false
        }
        val context = getApplication<Application>()
        store.clear()
        store.clearDeviceId()
        cardStore.clear()
        academicCredentials.clear()
        academicStore.clear()
        learningStore.clear()
        homeLayoutStore.clear()
        expressStore.clear()
        ExpressFeatureStore.clear(context)
        ElectricityAutomationStore.clear(context)
        AcademicReminderScheduler.clear(context)
        LearningReminderScheduler.clear(context)
        WebSessionCleaner.clearAll(context)

        deviceId = store.deviceId()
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
        academicUsername = ""
        hasAcademicCredentials = false
        courseRemindersEnabled = false
        examRemindersEnabled = false
        learningHomeworkRemindersEnabled = false
        NextClassWidgetProvider.updateAll(context)
        message = "本地数据已清空"
        return true
    }

    private fun hasExpressSmsPermission(context: Application): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED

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

    private suspend fun loadData() {
        val current = session ?: return
        val cardResult = withContext(Dispatchers.IO) {
            runCatching { client.fetchCard(current) }
        }
        cardResult.onSuccess {
            card = it
            runCatching { cardStore.write(it) }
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
        is CampusException -> error.message.orEmpty()
        is IOException -> "网络连接失败，请检查网络后重试"
        else -> error.message ?: "操作暂未完成"
    }
}
