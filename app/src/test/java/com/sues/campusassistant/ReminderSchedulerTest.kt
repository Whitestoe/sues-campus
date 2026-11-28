package com.sues.campusassistant

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ReminderSchedulerTest {
    @Test
    fun academicExamReminderTriggersTwoHoursBeforeStart() {
        val startsAt = LocalDateTime.of(2026, 12, 8, 12, 15)

        assertEquals(
            LocalDateTime.of(2026, 12, 8, 10, 15),
            AcademicReminderScheduler.examReminderTrigger(startsAt),
        )
    }

    @Test
    fun learningReminderTriggersTwoHoursBeforeEvent() {
        val eventAt = 1_800_000_000_000L

        assertEquals(
            eventAt - 2L * 60 * 60 * 1000,
            LearningReminderScheduler.reminderTriggerAt(eventAt),
        )
    }
}
