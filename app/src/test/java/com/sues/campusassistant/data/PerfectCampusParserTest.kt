package com.sues.campusassistant.data

import com.sues.campusassistant.model.TransactionCategory
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class PerfectCampusParserTest {
    @Test
    fun parsesCardAndTransactions() {
        val card = CampusCardParser.parse(
            JSONObject(
                """{"body":"{\"mainFare\":\"20.00\",\"subsidyFare\":\"2.00\",\"outid\":\"12345678\"}"}"""
            ),
            1L,
        )
        val transactions = CampusCardParser.parseTransactions(
            JSONObject(
                """{"body":"{\"items\":[{\"opdt\":\"2026-11-27 12:00\",\"termName\":\"第二食堂\",\"opfare\":\"-12.50\"},{\"opdt\":\"2026-11-26 18:00\",\"termName\":\"热水充值\",\"opfare\":\"-10.00\"},{\"opdt\":\"2026-11-25 09:00\",\"termName\":\"电费充值\",\"opfare\":\"-30.00\"}]}"}"""
            )
        )

        assertEquals("22.00", card.balance.toPlainString())
        assertEquals(3, transactions.size)
        assertEquals("第二食堂", transactions[0].place)
        assertEquals("-12.50", transactions[0].amount?.toPlainString())
        assertEquals(true, transactions[0].isExpense)
        assertEquals(TransactionCategory.FOOD, transactions[0].category)
        assertEquals(TransactionCategory.WATER, transactions[1].category)
        assertEquals(TransactionCategory.ELECTRICITY, transactions[2].category)
    }

    @Test
    fun categorizesRecharge() {
        assertEquals(
            TransactionCategory.RECHARGE,
            TransactionClassifier.classify("校园卡充值", isExpense = false),
        )
    }

    @Test
    fun usesAccountDescriptionWhenMerchantIsHash() {
        val transactions = CampusCardParser.parseTransactions(
            JSONObject(
                """{"body":"{\"items\":[{\"accdscrp\":\"饮食\",\"description\":\"#\",\"termName\":\"#\",\"opfare\":\"-8.00\"},{\"accdscrp\":\"充值\",\"description\":\"#\",\"termName\":\"#\",\"opfare\":\"100.00\"}]}"}"""
            )
        )

        assertEquals(TransactionCategory.FOOD, transactions[0].category)
        assertEquals(TransactionCategory.RECHARGE, transactions[1].category)
    }

    @Test
    fun usesFlagToDistinguishExpenseAndRecharge() {
        val transactions = CampusCardParser.parseTransactions(
            JSONObject(
                """{"body":"{\"items\":[{\"flag\":\"1\",\"opfare\":\"8.00\",\"termName\":\"超市\"},{\"flag\":\"0\",\"opfare\":\"100.00\",\"termName\":\"充值\"}]}"}"""
            )
        )

        assertEquals(true, transactions[0].isExpense)
        assertEquals("-8.00", transactions[0].amount?.toPlainString())
        assertEquals(TransactionCategory.OTHER, transactions[0].category)
        assertEquals(false, transactions[1].isExpense)
        assertEquals("100.00", transactions[1].amount?.toPlainString())
        assertEquals(TransactionCategory.RECHARGE, transactions[1].category)
    }
}
