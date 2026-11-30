package com.sues.campusassistant.ui.home.model

import androidx.compose.runtime.Immutable
import com.sues.campusassistant.model.AcademicSnapshot
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.ElectricityReading
import com.sues.campusassistant.model.ExpressParcel
import com.sues.campusassistant.model.LaundryOrder
import com.sues.campusassistant.model.LearningSnapshot
import com.sues.campusassistant.model.UjingUsageRecord

@Immutable
data class WidgetTimeState(
    val nowMillis: Long,
)

@Immutable
data class WidgetCommonState(
    val time: WidgetTimeState,
    val loading: Boolean = false,
    val stale: Boolean = false,
    val errorText: String? = null,
)

/**
 * 首页与添加面板共享的只读渲染状态。由 ViewModel 已加载的数据组装，
 * 组件和预览都不访问网络、不读取账户凭据。
 */
@Immutable
data class HomeWidgetRenderState(
    val nowMillis: Long,
    val academic: AcademicSnapshot?,
    val card: CampusCard?,
    val learning: LearningSnapshot?,
    val electricity: ElectricityReading?,
    val laundryOrder: LaundryOrder?,
    val laundryHistory: List<UjingUsageRecord>,
    val laundryLoggedIn: Boolean,
    val expressParcels: List<ExpressParcel>,
    val expressFeatureEnabled: Boolean,
    val electricityFeatureEnabled: Boolean,
    val cardNeedsLogin: Boolean,
    val roomPath: List<String> = emptyList(),
    val accessibilityEnabled: Boolean = false,
) {
    val time: WidgetTimeState get() = WidgetTimeState(nowMillis)
}

/** CONTENT 可点击进入业务页；PREVIEW 仅用于添加面板，所有业务动作关闭。 */
enum class HomeWidgetRenderMode {
    CONTENT,
    PREVIEW,
}

@Immutable
data class HomeWidgetActions(
    val onOpen: (HomeWidgetId) -> Unit = {},
    val onConfigureRoom: () -> Unit = {},
    val onAccessibilityPrompt: () -> Unit = {},
    val onQueryElectricity: () -> Unit = {},
    val onRechargeElectricity: () -> Unit = {},
)
