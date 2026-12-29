package com.sues.campusassistant.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.sues.campusassistant.ui.appearance.LocalAppearancePalette
import com.sues.campusassistant.ui.appearance.LocalAppearanceSettings
import com.sues.campusassistant.ui.home.theme.LocalWidgetTheme
import com.sues.campusassistant.ui.home.theme.LocalWidgetTier
import com.sues.campusassistant.ui.home.theme.widgetTheme
import com.sues.campusassistant.ui.theme.CardTier
import com.sues.campusassistant.ui.home.components.CampusCardCompactWidget
import com.sues.campusassistant.ui.home.components.CampusCardWideWidget
import com.sues.campusassistant.ui.home.components.DeliveryCompactWidget
import com.sues.campusassistant.ui.home.components.DeliveryWideWidget
import com.sues.campusassistant.ui.home.components.ElectricityCompactWidget
import com.sues.campusassistant.ui.home.components.ElectricityWideWidget
import com.sues.campusassistant.ui.home.components.ExamCompactWidget
import com.sues.campusassistant.ui.home.components.ExamWideWidget
import com.sues.campusassistant.ui.home.components.GradesCompactWidget
import com.sues.campusassistant.ui.home.components.GradesWideWidget
import com.sues.campusassistant.ui.home.components.LearningCompactWidget
import com.sues.campusassistant.ui.home.components.LearningWideWidget
import com.sues.campusassistant.ui.home.components.NextClassCompactWidget
import com.sues.campusassistant.ui.home.components.NextClassWideWidget
import com.sues.campusassistant.ui.home.components.UjingCompactWidget
import com.sues.campusassistant.ui.home.components.UjingWideWidget
import com.sues.campusassistant.ui.home.model.HomeWidgetActions
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderMode
import com.sues.campusassistant.ui.home.model.HomeWidgetRenderState

/**
 * 按组件 ID 分派到独立 Composable，不再传入 compact 布尔值。
 * 首页正文与添加面板预览共用此渲染器、同一份状态和同一个分钟级时钟。
 */
@Composable
fun HomeWidgetRenderer(
    widgetId: HomeWidgetId,
    state: HomeWidgetRenderState,
    mode: HomeWidgetRenderMode,
    actions: HomeWidgetActions = HomeWidgetActions(),
    reserveEditControlSpace: Boolean = false,
) {
    val interactive = mode == HomeWidgetRenderMode.CONTENT
    val onOpen: (() -> Unit)? = remember(interactive, actions, widgetId) {
        if (interactive) {
            { actions.onOpen(widgetId) }
        } else {
            null
        }
    }
    val onQuery = remember(interactive, actions) {
        if (interactive) actions.onQueryElectricity else null
    }
    val onRecharge = remember(interactive, actions) {
        if (interactive) actions.onRechargeElectricity else null
    }
    val palette = LocalAppearancePalette.current
    val appearanceSettings = LocalAppearanceSettings.current
    val resolvedWidgetTheme = remember(palette, appearanceSettings) {
        widgetTheme(palette = palette, settings = appearanceSettings)
    }
    // 首页所有组件使用同一层级，避免左上角校园卡出现与其他卡片不同的描边、圆角和阴影。
    val tier = CardTier.STANDARD
    CompositionLocalProvider(
        LocalWidgetTheme provides resolvedWidgetTheme,
        LocalWidgetTier provides tier,
        LocalWidgetReserveEditControlSpace provides reserveEditControlSpace,
    ) {
    when (widgetId) {
        HomeWidgetId.NEXT_CLASS_COMPACT -> NextClassCompactWidget(
            snapshot = state.academic,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.NEXT_CLASS_WIDE -> NextClassWideWidget(
            snapshot = state.academic,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.LEARNING_COMPACT -> LearningCompactWidget(
            items = state.learning?.items.orEmpty(),
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.LEARNING_WIDE -> LearningWideWidget(
            items = state.learning?.items.orEmpty(),
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.EXAM_COMPACT -> ExamCompactWidget(
            exams = state.academic?.exams.orEmpty(),
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.EXAM_WIDE -> ExamWideWidget(
            exams = state.academic?.exams.orEmpty(),
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.CAMPUS_CARD_COMPACT -> CampusCardCompactWidget(
            card = state.card,
            needsLogin = state.cardNeedsLogin,
            onClick = onOpen,
        )
        HomeWidgetId.CAMPUS_CARD_WIDE -> CampusCardWideWidget(
            card = state.card,
            needsLogin = state.cardNeedsLogin,
            onClick = onOpen,
        )
        HomeWidgetId.GRADES_COMPACT -> GradesCompactWidget(
            scores = HomeWidgetSelectors.currentSemesterScores(state.academic),
            onClick = onOpen,
        )
        HomeWidgetId.GRADES_WIDE -> GradesWideWidget(
            scores = HomeWidgetSelectors.currentSemesterScores(state.academic),
            onClick = onOpen,
        )
        HomeWidgetId.UJING_COMPACT -> UjingCompactWidget(
            order = state.laundryOrder,
            history = state.laundryHistory,
            loggedIn = state.laundryLoggedIn,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.UJING_WIDE -> UjingWideWidget(
            order = state.laundryOrder,
            history = state.laundryHistory,
            loggedIn = state.laundryLoggedIn,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.ELECTRICITY_COMPACT -> ElectricityCompactWidget(
            reading = state.electricity,
            featureEnabled = state.electricityFeatureEnabled,
            accessibilityEnabled = state.accessibilityEnabled,
            onQuery = onQuery,
        )
        HomeWidgetId.ELECTRICITY_WIDE -> ElectricityWideWidget(
            reading = state.electricity,
            featureEnabled = state.electricityFeatureEnabled,
            accessibilityEnabled = state.accessibilityEnabled,
            roomPath = state.roomPath,
            nowMillis = state.nowMillis,
            onQuery = onQuery,
            onRecharge = onRecharge,
        )
        HomeWidgetId.DELIVERY_COMPACT -> DeliveryCompactWidget(
            parcels = state.expressParcels,
            featureEnabled = state.expressFeatureEnabled,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
        HomeWidgetId.DELIVERY_WIDE -> DeliveryWideWidget(
            parcels = state.expressParcels,
            featureEnabled = state.expressFeatureEnabled,
            nowMillis = state.nowMillis,
            onClick = onOpen,
        )
    }
    }
}
