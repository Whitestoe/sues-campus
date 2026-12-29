package com.sues.campusassistant.data

import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.TransactionCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CacheReadResultTest {
    @Test
    fun missingCacheDoesNotRunDecoder() {
        var decoded = false
        val result = cacheRead<Int>(exists = false) {
            decoded = true
            1
        }

        assertEquals(CacheReadResult.Missing, result)
        assertFalse(decoded)
    }

    @Test
    fun validCacheReportsOk() {
        val result = cacheRead(exists = true) { "ok" }

        assertEquals(CacheReadResult.Ok("ok"), result)
        assertEquals("ok", result.valueOrNull())
    }

    @Test
    fun throwingDecoderReportsCorruptWithCause() {
        val failure = IllegalStateException("broken payload")

        val result = cacheRead<Int>(exists = true) { throw failure }

        assertTrue(result is CacheReadResult.Corrupt)
        assertEquals(failure, (result as CacheReadResult.Corrupt).cause)
        assertNull(result.valueOrNull())
    }

    @Test
    fun sessionPayloadReadsFieldsAndMalformedJsonIsCorrupt() {
        val session = parseSessionJson(
            """
            {
              "deviceId": "device-1",
              "sessionId": "session-1",
              "appKey": "app-key",
              "phone": "10000000000",
              "studentNo": "",
              "schoolCustomerId": "customer-1",
              "savedAt": 42
            }
            """.trimIndent()
        )

        assertEquals("device-1", session.deviceId)
        assertEquals("session-1", session.sessionId)
        assertNull(session.studentNo)
        assertEquals("customer-1", session.schoolCustomerId)
        assertEquals(42L, session.savedAt)

        val corrupt = cacheRead(exists = true) { parseSessionJson("{not-json") }
        assertTrue(corrupt is CacheReadResult.Corrupt)
    }

    @Test
    fun malformedTransactionAmountKeepsOtherCardData() {
        val card = parseCampusCardJson(
            """
            {
              "balance": "12.50",
              "cardNumber": "card-1",
              "expiresOn": "",
              "fetchedAt": 99,
              "transactions": [
                {"time":"t1","place":"canteen","amount":"3.50","category":"FOOD","isExpense":true},
                {"time":"t2","place":"shop","amount":"not-a-number","category":"UNKNOWN","isExpense":false}
              ]
            }
            """.trimIndent()
        )

        assertEquals(0, card.balance.compareTo(BigDecimal("12.50")))
        assertEquals("card-1", card.cardNumber)
        assertNull(card.expiresOn)
        assertEquals(99L, card.fetchedAt)
        assertEquals(2, card.transactions.size)
        assertEquals(0, card.transactions[0].amount?.compareTo(BigDecimal("3.50")))
        assertEquals(TransactionCategory.FOOD, card.transactions[0].category)
        assertNull(card.transactions[1].amount)
        assertEquals(TransactionCategory.OTHER, card.transactions[1].category)
        assertFalse(card.transactions[1].isExpense)

        val corrupt = cacheRead(exists = true) { parseCampusCardJson("{not-json") }
        assertTrue(corrupt is CacheReadResult.Corrupt)
    }

    @Test
    fun academicPayloadReadsTermsAndMalformedJsonIsCorrupt() {
        val academic = parseAcademicSnapshot(
            """
            {
              "semester": "2026-2027-1",
              "currentWeek": 12,
              "fetchedAt": 123,
              "semesterStartDate": "2026-09-01",
              "courses": [{"course":"Math"}],
              "exams": [],
              "scores": [{"course":"Math","credit":3,"gradePoint":3.5,"grade":"A"}],
              "terms": [{"id":"2026-1","name":"2026 Fall","startDate":"2026-09-01"}],
              "currentTermId": "2026-1"
            }
            """.trimIndent()
        )

        assertEquals("2026-2027-1", academic.semester)
        assertEquals(12, academic.currentWeek)
        assertEquals(1, academic.courses.size)
        assertEquals("Math", academic.courses.single().course)
        assertEquals("2026-1", academic.terms.single().id)
        assertEquals(3.0, academic.scores.single().credit, 0.0)
        assertEquals("2026-1", academic.currentTermId)

        val corrupt = cacheRead(exists = true) { parseAcademicSnapshot("{not-json") }
        assertTrue(corrupt is CacheReadResult.Corrupt)
    }

    @Test
    fun learningPayloadSkipsUnknownKindAndMalformedJsonIsCorrupt() {
        val learning = parseLearningSnapshot(
            """
            {
              "displayName": "Student",
              "fetchedAt": 1000,
              "items": [
                {"id":"1","kind":"HOMEWORK","title":"Homework","course":"Math","status":"open","detail":"","url":"","active":true,"eventAt":2000},
                {"id":"2","kind":"UNKNOWN","title":"Legacy"}
              ]
            }
            """.trimIndent()
        )

        assertEquals("Student", learning.displayName)
        assertEquals(1000L, learning.fetchedAt)
        assertEquals(1, learning.items.size)
        assertEquals(LearningItemKind.HOMEWORK, learning.items.single().kind)
        assertEquals(2000L, learning.items.single().eventAt)

        val corrupt = cacheRead(exists = true) { parseLearningSnapshot("{not-json") }
        assertTrue(corrupt is CacheReadResult.Corrupt)
    }
}
