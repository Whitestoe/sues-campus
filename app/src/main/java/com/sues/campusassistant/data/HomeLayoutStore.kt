package com.sues.campusassistant.data

import android.content.Context
import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import org.json.JSONArray
import org.json.JSONObject

/**
 * 首页布局持久化，当前格式为 `module-layout-v3`：
 * `{"version":3,"items":[{"widget":"NEXT_CLASS_WIDE"}]}`。
 *
 * 读取时自动迁移 v2 的 `{"module":"NEXT_CLASS","size":"FULL"}` 数组和更早的
 * 纯模块名数组，未知 ID 直接清理，其余顺序保持不变。
 */
class HomeLayoutStore(private val context: Context) {
    fun read(): List<HomeWidgetPlacement> {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = preferences.getString(KEY_LAYOUT, null)
        if (raw != null) {
            val items = runCatching { parse(raw) }.getOrDefault(emptyList())
            // 布局数据损坏时回退到默认布局，而不是让首页整屏空白。
            return normalize(items).ifEmpty { DEFAULT }
        }
        val v2 = preferences.getString(KEY_LAYOUT_V2, null)
        if (v2 != null) {
            val items = runCatching { migrateV2(v2) }.getOrDefault(emptyList())
            return normalize(items)
        }
        val legacy = preferences.getString(KEY_LEGACY_LAYOUT, null) ?: return DEFAULT
        val names = runCatching {
            val array = JSONArray(legacy)
            List(array.length()) { array.optString(it) }
        }.getOrDefault(emptyList())
        return migrateLegacyNames(names).ifEmpty { DEFAULT }
    }

    fun write(items: List<HomeWidgetPlacement>) {
        val normalized = normalize(items)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, encode(normalized))
            .apply()
    }

    fun clear() {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    companion object {
        private const val PREFS = "home-layout"
        private const val KEY_LAYOUT = "module-layout-v3"
        private const val KEY_LAYOUT_V2 = "module-layout-v2"
        private const val KEY_LEGACY_LAYOUT = "module-order"

        val DEFAULT = listOf(
            HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
            HomeWidgetPlacement(HomeWidgetId.CAMPUS_CARD_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.UJING_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.LEARNING_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.EXAM_COMPACT),
        )

        /** 去重只针对完全相同的组件 ID，紧凑版和宽版互不影响。 */
        fun normalize(
            items: List<HomeWidgetPlacement>,
            useDefaultWhenEmpty: Boolean = false,
        ): List<HomeWidgetPlacement> {
            val result = items.distinctBy(HomeWidgetPlacement::widgetId)
            return if (result.isEmpty() && useDefaultWhenEmpty) DEFAULT else result
        }

        fun moveToIndex(
            items: List<HomeWidgetPlacement>,
            source: HomeWidgetId,
            targetIndex: Int,
        ): List<HomeWidgetPlacement> {
            val placement = items.firstOrNull { it.widgetId == source } ?: return items
            return items.filterNot { it.widgetId == source }
                .toMutableList()
                .also { it.add(targetIndex.coerceIn(0, it.size), placement) }
        }

        /** v2 的 HALF/FULL 尺寸属性迁移为独立的紧凑/宽版组件。 */
        fun migrateV2(raw: String): List<HomeWidgetPlacement> {
            val array = JSONArray(raw)
            return buildList {
                for (index in 0 until array.length()) {
                    val item = array.opt(index) ?: continue
                    if (item is JSONObject) {
                        val module = item.optString("module")
                        val size = item.optString("size")
                            .ifBlank { if (module == "NEXT_CLASS") "FULL" else "HALF" }
                        migrateV2Entry(module, size)?.let(::add)
                    } else {
                        val name = item.toString()
                        migrateV2Entry(name, if (name == "NEXT_CLASS") "FULL" else "HALF")
                            ?.let(::add)
                    }
                }
            }.let(::normalize)
        }

        /** 纯模块名列表沿用旧默认尺寸：下一节课宽版，其余紧凑。 */
        fun migrateLegacyNames(names: List<String>): List<HomeWidgetPlacement> =
            names.mapNotNull { name ->
                migrateV2Entry(name, if (name == "NEXT_CLASS") "FULL" else "HALF")
            }.distinctBy(HomeWidgetPlacement::widgetId)

        private fun migrateV2Entry(module: String, size: String): HomeWidgetPlacement? {
            val compact = size != "FULL"
            val id = when (module) {
                "NEXT_CLASS" -> if (compact) HomeWidgetId.NEXT_CLASS_COMPACT
                else HomeWidgetId.NEXT_CLASS_WIDE
                "CAMPUS_CARD" -> if (compact) HomeWidgetId.CAMPUS_CARD_COMPACT
                else HomeWidgetId.CAMPUS_CARD_WIDE
                "LEARNING" -> if (compact) HomeWidgetId.LEARNING_COMPACT
                else HomeWidgetId.LEARNING_WIDE
                "EXAM" -> if (compact) HomeWidgetId.EXAM_COMPACT else HomeWidgetId.EXAM_WIDE
                "ELECTRICITY" -> if (compact) HomeWidgetId.ELECTRICITY_COMPACT
                else HomeWidgetId.ELECTRICITY_WIDE
                "GRADES" -> if (compact) HomeWidgetId.GRADES_COMPACT else HomeWidgetId.GRADES_WIDE
                "UJING" -> if (compact) HomeWidgetId.UJING_COMPACT else HomeWidgetId.UJING_WIDE
                "DELIVERY" -> if (compact) HomeWidgetId.DELIVERY_COMPACT
                else HomeWidgetId.DELIVERY_WIDE
                else -> null
            }
            return id?.let(::HomeWidgetPlacement)
        }

        private fun parse(raw: String): List<HomeWidgetPlacement> {
            val root = JSONObject(raw)
            val array = root.optJSONArray("items") ?: return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = HomeWidgetId.entries.firstOrNull {
                        it.name == item.optString("widget")
                    } ?: continue
                    add(HomeWidgetPlacement(id))
                }
            }
        }

        private fun encode(items: List<HomeWidgetPlacement>): String =
            JSONObject()
                .put("version", 3)
                .put(
                    "items",
                    JSONArray().apply {
                        items.forEach {
                            put(JSONObject().put("widget", it.widgetId.name))
                        }
                    },
                )
                .toString()
    }
}