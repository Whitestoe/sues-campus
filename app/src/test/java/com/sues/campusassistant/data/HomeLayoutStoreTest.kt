package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutStoreTest {
    @Test
    fun keepsCompactAndWideVariantsButRemovesExactDuplicates() {
        assertEquals(
            listOf(
                HomeModuleConfig(HomeModule.GRADES, HomeModuleSize.HALF),
                HomeModuleConfig(HomeModule.GRADES, HomeModuleSize.FULL),
                HomeModuleConfig(HomeModule.NEXT_CLASS, HomeModuleSize.FULL),
            ),
            HomeLayoutStore.normalize(
                listOf(
                    HomeModuleConfig(HomeModule.GRADES, HomeModuleSize.HALF),
                    HomeModuleConfig(HomeModule.GRADES, HomeModuleSize.FULL),
                    HomeModuleConfig(HomeModule.GRADES, HomeModuleSize.FULL),
                    HomeModuleConfig(HomeModule.NEXT_CLASS, HomeModuleSize.FULL),
                )
            ),
        )
    }

    @Test
    fun allowsEmptyLayout() {
        assertEquals(
            emptyList<HomeModuleConfig>(),
            HomeLayoutStore.normalize(emptyList()),
        )
    }

    @Test
    fun `按占位符位置插入组件并保留其他组件顺序`() {
        val compactPair = listOf(
            HomeModuleConfig(HomeModule.LEARNING, HomeModuleSize.HALF),
            HomeModuleConfig(HomeModule.EXAM, HomeModuleSize.HALF),
        )
        val wide = HomeModuleConfig(HomeModule.NEXT_CLASS, HomeModuleSize.FULL)

        assertEquals(
            listOf(wide) + compactPair,
            HomeLayoutStore.moveToIndex(compactPair + wide, wide.key, 0),
        )
        assertEquals(
            compactPair + wide,
            HomeLayoutStore.moveToIndex(listOf(wide) + compactPair, wide.key, 2),
        )
        assertEquals(
            listOf(wide, compactPair[1], compactPair[0]),
            HomeLayoutStore.moveToIndex(
                listOf(compactPair[0], wide, compactPair[1]),
                compactPair[0].key,
                2,
            ),
        )
    }

    @Test
    fun migratesLegacyModuleNames() {
        assertEquals(
            listOf(
                HomeModuleConfig(HomeModule.LEARNING, HomeModuleSize.HALF),
                HomeModuleConfig(HomeModule.NEXT_CLASS, HomeModuleSize.FULL),
            ),
            HomeLayoutStore.migrateLegacyNames(listOf("LEARNING", "NEXT_CLASS")),
        )
    }
}
