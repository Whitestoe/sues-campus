package com.sues.campusassistant.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class HomeModule(val label: String) {
    NEXT_CLASS("下一节课"),
    CAMPUS_CARD("校园卡"),
    LEARNING("学习通"),
    EXAM("考试安排"),
    ELECTRICITY("宿舍余电"),
    GRADES("成绩"),
    UJING("U净"),
    DELIVERY("校园快递"),
}

enum class HomeModuleSize(val label: String) {
    HALF("紧凑"),
    FULL("宽版"),
}

data class HomeModuleConfig(
    val module: HomeModule,
    val size: HomeModuleSize,
) {
    val key: String get() = "${module.name}_${size.name}"
}

class HomeLayoutStore(private val context: Context) {
    fun read(): List<HomeModuleConfig> {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = preferences.getString(KEY_LAYOUT, null)
        if (raw == null) {
            val legacy = preferences.getString(KEY_LEGACY_LAYOUT, null) ?: return DEFAULT
            val names = runCatching {
                val array = JSONArray(legacy)
                List(array.length()) { array.optString(it) }
            }.getOrDefault(emptyList())
            return migrateLegacyNames(names).ifEmpty { DEFAULT }
        }
        val configs = runCatching { parse(raw) }.getOrDefault(emptyList())
        return normalize(configs, useDefaultWhenEmpty = false)
    }

    fun write(modules: List<HomeModuleConfig>) {
        val normalized = normalize(modules, useDefaultWhenEmpty = false)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT, encode(normalized))
            .apply()
    }

    fun clear() {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    companion object {
        private const val PREFS = "home-layout"
        private const val KEY_LAYOUT = "module-layout-v2"
        private const val KEY_LEGACY_LAYOUT = "module-order"

        val DEFAULT = listOf(
            HomeModuleConfig(HomeModule.NEXT_CLASS, HomeModuleSize.FULL),
            HomeModuleConfig(HomeModule.CAMPUS_CARD, HomeModuleSize.HALF),
            HomeModuleConfig(HomeModule.UJING, HomeModuleSize.HALF),
            HomeModuleConfig(HomeModule.LEARNING, HomeModuleSize.HALF),
            HomeModuleConfig(HomeModule.EXAM, HomeModuleSize.HALF),
        )

        fun defaultSize(module: HomeModule): HomeModuleSize =
            if (module == HomeModule.NEXT_CLASS) HomeModuleSize.FULL else HomeModuleSize.HALF

        fun normalize(
            configs: List<HomeModuleConfig>,
            useDefaultWhenEmpty: Boolean = false,
        ): List<HomeModuleConfig> {
            val result = configs.distinctBy(HomeModuleConfig::key)
            return if (result.isEmpty() && useDefaultWhenEmpty) DEFAULT else result
        }

        fun moveToIndex(
            configs: List<HomeModuleConfig>,
            sourceKey: String,
            targetIndex: Int,
        ): List<HomeModuleConfig> {
            val source = configs.firstOrNull { it.key == sourceKey } ?: return configs
            return configs.filterNot { it.key == sourceKey }
                .toMutableList()
                .also { it.add(targetIndex.coerceIn(0, it.size), source) }
        }

        fun migrateLegacyNames(names: List<String>): List<HomeModuleConfig> =
            names.mapNotNull { name ->
                HomeModule.entries.firstOrNull { it.name == name }
            }.distinct().map { HomeModuleConfig(it, defaultSize(it)) }

        private fun parse(raw: String): List<HomeModuleConfig> {
            val array = JSONArray(raw)
            if (array.length() == 0) return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val item = array.opt(index)
                    if (item is JSONObject) {
                        val module = HomeModule.entries.firstOrNull {
                            it.name == item.optString("module")
                        } ?: continue
                        val size = HomeModuleSize.entries.firstOrNull {
                            it.name == item.optString("size")
                        } ?: defaultSize(module)
                        add(HomeModuleConfig(module, size))
                    } else {
                        HomeModule.entries.firstOrNull { it.name == item?.toString() }
                            ?.let { add(HomeModuleConfig(it, defaultSize(it))) }
                    }
                }
            }
        }

        private fun encode(configs: List<HomeModuleConfig>): String =
            JSONArray().apply {
                configs.forEach {
                    put(
                        JSONObject()
                            .put("module", it.module.name)
                            .put("size", it.size.name)
                    )
                }
            }.toString()
    }
}
