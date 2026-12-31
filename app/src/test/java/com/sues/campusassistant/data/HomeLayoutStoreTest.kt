package com.sues.campusassistant.data

import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutStoreTest {
    @Test
    fun keepsCompactAndWideVariantsButRemovesExactDuplicates() {
        assertEquals(
            listOf(
                HomeWidgetPlacement(HomeWidgetId.GRADES_COMPACT),
                HomeWidgetPlacement(HomeWidgetId.GRADES_WIDE),
                HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
            ),
            HomeLayoutStore.normalize(
                listOf(
                    HomeWidgetPlacement(HomeWidgetId.GRADES_COMPACT),
                    HomeWidgetPlacement(HomeWidgetId.GRADES_WIDE),
                    HomeWidgetPlacement(HomeWidgetId.GRADES_WIDE),
                    HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
                )
            ),
        )
    }

    @Test
    fun allowsEmptyLayout() {
        assertEquals(
            emptyList<HomeWidgetPlacement>(),
            HomeLayoutStore.normalize(emptyList()),
        )
    }

    @Test
    fun `按占位符位置插入组件并保留其他组件顺序`() {
        val compactPair = listOf(
            HomeWidgetPlacement(HomeWidgetId.LEARNING_COMPACT),
            HomeWidgetPlacement(HomeWidgetId.EXAM_COMPACT),
        )
        val wide = HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE)

        assertEquals(
            listOf(wide) + compactPair,
            HomeLayoutStore.moveToIndex(compactPair + wide, wide.widgetId, 0),
        )
        assertEquals(
            compactPair + wide,
            HomeLayoutStore.moveToIndex(listOf(wide) + compactPair, wide.widgetId, 2),
        )
        assertEquals(
            listOf(wide, compactPair[1], compactPair[0]),
            HomeLayoutStore.moveToIndex(
                listOf(compactPair[0], wide, compactPair[1]),
                compactPair[0].widgetId,
                2,
            ),
        )
    }

    @Test
    fun `v2 尺寸属性迁移为独立组件并清理未知 ID`() {
        val raw = """
            [
              {"module":"NEXT_CLASS","size":"FULL"},
              {"module":"LEARNING","size":"HALF"},
              {"module":"EXAM","size":"FULL"},
              {"module":"UNKNOWN","size":"FULL"},
              {"module":"NEXT_CLASS","size":"HALF"},
              {"module":"NEXT_CLASS","size":"FULL"}
            ]
        """.trimIndent()
        assertEquals(
            listOf(
                HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
                HomeWidgetPlacement(HomeWidgetId.LEARNING_COMPACT),
                HomeWidgetPlacement(HomeWidgetId.EXAM_WIDE),
                HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_COMPACT),
            ),
            HomeLayoutStore.migrateV2(raw),
        )
    }

    @Test
    fun `v2 全部模块都能迁移到对应的紧凑和宽版`() {
        val modules = listOf(
            "NEXT_CLASS", "CAMPUS_CARD", "LEARNING", "EXAM",
            "ELECTRICITY", "GRADES", "UJING", "DELIVERY",
        )
        val raw = modules.joinToString(prefix = "[", postfix = "]") {
            """{"module":"$it","size":"HALF"},{"module":"$it","size":"FULL"}"""
        }
        val migrated = HomeLayoutStore.migrateV2(raw).map(HomeWidgetPlacement::widgetId)
        assertEquals(16, migrated.size)
        assertEquals(migrated.toSet(), HomeWidgetId.entries.toSet())
    }

    @Test
    fun migratesLegacyModuleNames() {
        assertEquals(
            listOf(
                HomeWidgetPlacement(HomeWidgetId.LEARNING_COMPACT),
                HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_WIDE),
            ),
            HomeLayoutStore.migrateLegacyNames(listOf("LEARNING", "NEXT_CLASS")),
        )
    }

    @Test
    fun defaultLayoutHasUniqueIds() {
        assertTrue(HomeLayoutStore.DEFAULT.isNotEmpty())
        assertEquals(
            HomeLayoutStore.DEFAULT.size,
            HomeLayoutStore.DEFAULT.distinctBy(HomeWidgetPlacement::widgetId).size,
        )
        assertEquals(
            listOf(
                HomeWidgetId.NEXT_CLASS_WIDE,
                HomeWidgetId.CAMPUS_CARD_COMPACT,
                HomeWidgetId.UJING_COMPACT,
                HomeWidgetId.LEARNING_COMPACT,
                HomeWidgetId.EXAM_COMPACT,
            ),
            HomeLayoutStore.DEFAULT.map(HomeWidgetPlacement::widgetId),
        )
    }

    @Test
    fun `v3 显式空布局解码为空列表`() {
        assertEquals(
            emptyList<HomeWidgetPlacement>(),
            HomeLayoutStore.decodeV3("""{"version":3,"items":[]}"""),
        )
    }

    @Test
    fun `v3 损坏或缺少 items 解码为 null`() {
        assertNull(HomeLayoutStore.decodeV3("{"))
        assertNull(HomeLayoutStore.decodeV3("""{"version":3}"""))
        assertNull(HomeLayoutStore.decodeV3("""{"version":3,"items":"bad"}"""))
        assertNull(HomeLayoutStore.decodeV3("[]"))
    }

    @Test
    fun `v3 解码保留顺序并清理未知组件`() {
        val raw = """
            {"version":3,"items":[
              {"widget":"GRADES_WIDE"},
              {"widget":"UNKNOWN"},
              {"widget":"GRADES_WIDE"},
              {"widget":"NEXT_CLASS_COMPACT"}
            ]}
        """.trimIndent()
        assertEquals(
            listOf(
                HomeWidgetPlacement(HomeWidgetId.GRADES_WIDE),
                HomeWidgetPlacement(HomeWidgetId.NEXT_CLASS_COMPACT),
            ),
            HomeLayoutStore.decodeV3(raw),
        )
    }

    @Test
    fun `v2 显式空数组保留为空且损坏为 null`() {
        assertEquals(emptyList<HomeWidgetPlacement>(), HomeLayoutStore.decodeV2("[]"))
        assertNull(HomeLayoutStore.decodeV2("{"))
        assertNull(HomeLayoutStore.decodeV2("""{"module":"NEXT_CLASS"}"""))
    }

    @Test
    fun `旧版数组显式空保留为空且损坏为 null`() {
        assertEquals(emptyList<HomeWidgetPlacement>(), HomeLayoutStore.decodeLegacy("[]"))
        assertNull(HomeLayoutStore.decodeLegacy("not-json"))
        assertNull(HomeLayoutStore.decodeLegacy("""{"module":"LEARNING"}"""))
    }
}
