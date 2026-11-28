package com.sues.campusassistant.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutStoreTest {
    @Test
    fun removesUnknownAndDuplicateModules() {
        assertEquals(
            listOf(HomeModule.GRADES, HomeModule.NEXT_CLASS),
            HomeLayoutStore.normalize(listOf("GRADES", "UNKNOWN", "GRADES", "NEXT_CLASS")),
        )
    }

    @Test
    fun emptyLayoutFallsBackToDefault() {
        assertEquals(
            listOf(
                HomeModule.NEXT_CLASS,
                HomeModule.CAMPUS_CARD,
                HomeModule.LEARNING,
                HomeModule.EXAM,
            ),
            HomeLayoutStore.normalize(emptyList()),
        )
    }
}
