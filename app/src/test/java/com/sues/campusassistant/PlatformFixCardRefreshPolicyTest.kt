package com.sues.campusassistant

import com.sues.campusassistant.data.CardRefreshPolicy
import com.sues.campusassistant.model.CampusCard
import com.sues.campusassistant.model.CardTransaction
import com.sues.campusassistant.model.TransactionCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * 纯 JVM 测试：CardRefreshPolicy 只依赖纯数据类 CampusCard/CardTransaction 与 BigDecimal，
 * 验证“明细失败 ≠ 成功空列表”的合并策略（不加载 Android/ViewModel）。
 */
class PlatformFixCardRefreshPolicyTest {
    private val oldTransaction = CardTransaction(
        time = "2026-12-01 12:00",
        place = "食堂",
        amount = BigDecimal("-12.50"),
        category = TransactionCategory.FOOD,
        isExpense = true,
    )

    private fun card(
        balance: String,
        transactions: List<CardTransaction>,
        fetchedAt: Long,
    ) = CampusCard(
        balance = BigDecimal(balance),
        cardNumber = "card-1",
        expiresOn = "2027-01-01",
        transactions = transactions,
        fetchedAt = fetchedAt,
    )

    @Test
    fun detailFailureKeepsExistingBalanceAndTransactions() {
        val existing = card("100.00", listOf(oldTransaction), fetchedAt = 1_000L)
        val fetched = card("88.00", emptyList(), fetchedAt = 2_000L)

        val update = CardRefreshPolicy.onSuccess(
            fetchedCard = fetched,
            transactionsFailed = true,
            existing = existing,
        )

        assertTrue(update.partialFailure)
        assertNull(update.card)
        assertFalse(update.persist)
        assertEquals(BigDecimal("100.00"), existing.balance)
        assertEquals(listOf(oldTransaction), existing.transactions)
    }

    @Test
    fun detailFailureWithoutCacheStillKeepsFreshBalance() {
        val fetched = card("88.00", emptyList(), fetchedAt = 2_000L)

        val update = CardRefreshPolicy.onSuccess(
            fetchedCard = fetched,
            transactionsFailed = true,
            existing = null,
        )

        assertTrue(update.partialFailure)
        assertTrue(update.persist)
        assertEquals(BigDecimal("88.00"), update.card?.balance)
        assertTrue(update.card?.transactions?.isEmpty() == true)
    }

    @Test
    fun trulySuccessfulEmptyListClearsHistory() {
        val existing = card("100.00", listOf(oldTransaction), fetchedAt = 1_000L)
        val fetched = card("88.00", emptyList(), fetchedAt = 2_000L)

        val update = CardRefreshPolicy.onSuccess(
            fetchedCard = fetched,
            transactionsFailed = false,
            existing = existing,
        )

        assertFalse(update.partialFailure)
        assertTrue(update.persist)
        assertEquals(fetched, update.card)
        assertTrue(update.card?.transactions?.isEmpty() == true)
    }

    @Test
    fun successfulDetailsReplaceTransactionsAndBalance() {
        val existing = card("100.00", listOf(oldTransaction), fetchedAt = 1_000L)
        val freshTransaction = oldTransaction.copy(time = "2026-12-14 08:00", amount = BigDecimal("-6.00"))
        val fetched = card("82.00", listOf(freshTransaction), fetchedAt = 3_000L)

        val update = CardRefreshPolicy.onSuccess(
            fetchedCard = fetched,
            transactionsFailed = false,
            existing = existing,
        )

        assertFalse(update.partialFailure)
        assertTrue(update.persist)
        assertEquals(fetched, update.card)
        assertEquals(BigDecimal("82.00"), update.card?.balance)
        assertEquals(listOf(freshTransaction), update.card?.transactions)
    }
}
