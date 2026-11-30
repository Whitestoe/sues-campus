package com.sues.campusassistant.ui.home.model

import androidx.compose.runtime.Immutable

/** 组件跨度：紧凑占 1 列，宽版占满 2 列。 */
enum class HomeWidgetSpan {
    COMPACT,
    WIDE,
}

enum class HomeWidgetCategory(val label: String) {
    STUDY("学习规划"),
    CAMPUS("校园生活"),
    ACADEMIC("学业数据"),
}

/**
 * 业务分组。同一业务的紧凑版与宽版属于同一组，在「添加模块」面板中
 * 合成为一张可左右滑动预览的卡片；添加到首页后两者各自独立占位，不合并。
 */
enum class HomeWidgetBusiness {
    NEXT_CLASS,
    LEARNING,
    EXAM,
    CAMPUS_CARD,
    GRADES,
    UJING,
    ELECTRICITY,
    DELIVERY,
}

/**
 * 稳定的组件持久化键。同一业务的紧凑版和宽版是两个独立组件，
 * 不是同一组件的尺寸开关。发布后不要改名，也不得作为可见名称展示。
 */
enum class HomeWidgetId(
    val category: HomeWidgetCategory,
    val span: HomeWidgetSpan,
    val business: HomeWidgetBusiness,
) {
    NEXT_CLASS_COMPACT(HomeWidgetCategory.STUDY, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.NEXT_CLASS),
    NEXT_CLASS_WIDE(HomeWidgetCategory.STUDY, HomeWidgetSpan.WIDE, HomeWidgetBusiness.NEXT_CLASS),

    LEARNING_COMPACT(HomeWidgetCategory.STUDY, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.LEARNING),
    LEARNING_WIDE(HomeWidgetCategory.STUDY, HomeWidgetSpan.WIDE, HomeWidgetBusiness.LEARNING),

    EXAM_COMPACT(HomeWidgetCategory.STUDY, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.EXAM),
    EXAM_WIDE(HomeWidgetCategory.STUDY, HomeWidgetSpan.WIDE, HomeWidgetBusiness.EXAM),

    CAMPUS_CARD_COMPACT(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.CAMPUS_CARD),
    CAMPUS_CARD_WIDE(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.WIDE, HomeWidgetBusiness.CAMPUS_CARD),

    UJING_COMPACT(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.UJING),
    UJING_WIDE(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.WIDE, HomeWidgetBusiness.UJING),

    ELECTRICITY_COMPACT(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.ELECTRICITY),
    ELECTRICITY_WIDE(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.WIDE, HomeWidgetBusiness.ELECTRICITY),

    DELIVERY_COMPACT(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.DELIVERY),
    DELIVERY_WIDE(HomeWidgetCategory.CAMPUS, HomeWidgetSpan.WIDE, HomeWidgetBusiness.DELIVERY),

    GRADES_COMPACT(HomeWidgetCategory.ACADEMIC, HomeWidgetSpan.COMPACT, HomeWidgetBusiness.GRADES),
    GRADES_WIDE(HomeWidgetCategory.ACADEMIC, HomeWidgetSpan.WIDE, HomeWidgetBusiness.GRADES),
}

@Immutable
data class HomeWidgetDefinition(
    val id: HomeWidgetId,
    val category: HomeWidgetCategory,
    val span: HomeWidgetSpan,
)

/** 首页顺序和跨度决定布局，持久化层不保存像素坐标。 */
@Immutable
data class HomeWidgetPlacement(
    val widgetId: HomeWidgetId,
) {
    val key: String get() = widgetId.name
    val span: HomeWidgetSpan get() = widgetId.span
}

object HomeWidgetRegistry {
    val definitions: List<HomeWidgetDefinition> = HomeWidgetId.entries.map {
        HomeWidgetDefinition(id = it, category = it.category, span = it.span)
    }

    fun definition(id: HomeWidgetId): HomeWidgetDefinition =
        definitions.first { it.id == id }

    fun ofCategory(category: HomeWidgetCategory): List<HomeWidgetDefinition> =
        definitions.filter { it.category == category }

    /**
     * 添加面板按业务分组：同一业务的紧凑版与宽版合为一组，
     * 组内紧凑版在前、宽版在后，供一张卡片左右滑动预览。
     */
    fun variantsByBusiness(category: HomeWidgetCategory): List<List<HomeWidgetDefinition>> =
        ofCategory(category)
            .groupBy { it.id.business }
            .values
            .map { group -> group.sortedBy { it.span } }
}

/** 余电和快递属于工具箱开关功能，未开启时不提供添加。 */
fun HomeWidgetId.isAvailable(
    electricityEnabled: Boolean,
    deliveryEnabled: Boolean,
): Boolean = when (this) {
    HomeWidgetId.ELECTRICITY_COMPACT, HomeWidgetId.ELECTRICITY_WIDE -> electricityEnabled
    HomeWidgetId.DELIVERY_COMPACT, HomeWidgetId.DELIVERY_WIDE -> deliveryEnabled
    else -> true
}
