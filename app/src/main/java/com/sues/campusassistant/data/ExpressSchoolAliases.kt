package com.sues.campusassistant.data

/**
 * 校内地点的高辨识度线索。
 *
 * 只用于判断“完全未知的地点是否与学校有关”；北门、快递柜、学生公寓等通用词
 * 不能单独作为校内证据。已内置或用户确认过的地点由 [ExpressEntityLinker] 直接匹配，
 * 不依赖这里的正文线索。
 */
internal object ExpressSchoolAliases {
    val markers: List<String> = listOf(
        "工程大",
        "工程学院",
        "工技大",
        "工程技术大学",
        "龙腾路333号",
        "登灵超市",
        "SUES",
    )

    fun matches(body: String): Boolean =
        markers.any { body.contains(it, ignoreCase = true) }
}
