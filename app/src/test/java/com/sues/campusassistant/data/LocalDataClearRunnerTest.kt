package com.sues.campusassistant.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LocalDataClearRunnerTest {
    @Test
    fun failingCategoryKeepsRunningOtherTasksAndOtherCategories() = runBlocking {
        val ran = mutableListOf<String>()
        val report = LocalDataClearRunner.run(
            listOf(
                LocalDataClearTask(LocalDataCategory.CARD) {
                    ran += "card-first"
                    throw IllegalStateException("card clear failed")
                },
                LocalDataClearTask(LocalDataCategory.SESSION) {
                    ran += "session"
                },
                LocalDataClearTask(LocalDataCategory.CARD) {
                    ran += "card-second"
                },
            )
        )

        assertEquals(listOf("card-first", "card-second", "session"), ran)
        assertFalse(report.succeeded(LocalDataCategory.CARD))
        assertTrue(report.failures.containsKey(LocalDataCategory.CARD))
        assertTrue(report.succeeded(LocalDataCategory.SESSION))
        assertFalse(report.allSucceeded)
    }

    @Test
    fun allSucceededOnlyWhenEveryCategoryCompleted() = runBlocking {
        val report = LocalDataClearRunner.run(
            listOf(
                LocalDataClearTask(LocalDataCategory.SESSION) { },
                LocalDataClearTask(LocalDataCategory.CARD) { },
            )
        )

        assertTrue(report.succeeded(LocalDataCategory.SESSION))
        assertTrue(report.succeeded(LocalDataCategory.CARD))
        assertTrue(report.allSucceeded)
    }

    @Test
    fun cancellationPropagatesAndStopsRemainingTasks() = runBlocking {
        val ran = mutableListOf<String>()
        try {
            LocalDataClearRunner.run(
                listOf(
                    LocalDataClearTask(LocalDataCategory.SESSION) {
                        ran += "session"
                        throw CancellationException("stop")
                    },
                    LocalDataClearTask(LocalDataCategory.CARD) {
                        ran += "card"
                    },
                )
            )
            fail("CancellationException should propagate")
        } catch (expected: CancellationException) {
            assertEquals("stop", expected.message)
        }

        assertEquals(listOf("session"), ran)
    }
}
