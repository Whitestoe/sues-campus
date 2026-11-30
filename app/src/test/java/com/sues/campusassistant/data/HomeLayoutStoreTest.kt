package com.sues.campusassistant.data

import com.sues.campusassistant.ui.home.model.HomeWidgetId
import com.sues.campusassistant.ui.home.model.HomeWidgetPlacement
import org.junit.Assert.assertEquals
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
    }
}
