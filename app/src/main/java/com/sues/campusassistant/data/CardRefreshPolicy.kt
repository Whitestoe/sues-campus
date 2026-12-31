package com.sues.campusassistant.data

import com.sues.campusassistant.model.CampusCard

/**
 * 一次校园卡查询成功响应后的处理决定。
 * [card] 为 null 表示保留当前展示与已持久化的旧卡不变；[persist] 表示是否写入缓存。
 */
data class CardRefreshUpdate(
    val card: CampusCard?,
    val persist: Boolean,
    val partialFailure: Boolean,
)

/**
 * 纯 Kotlin 的校园卡刷新合并策略。
 * 明细失败不能把空交易列表当成“确实没有交易”：
 * - 有旧卡：接受刚读到的新余额，保留旧交易明细并落盘，同时提示部分失败；
 * - 无旧卡：接受刚读到的余额，交易为空，并提示部分失败；
 * - 明细成功：无论列表是否为空，都按新结果整体替换（真正成功的空列表才清空历史）。
 */
object CardRefreshPolicy {
    fun onSuccess(
        fetchedCard: CampusCard,
        transactionsFailed: Boolean,
        existing: CampusCard?,
    ): CardRefreshUpdate = when {
        !transactionsFailed -> CardRefreshUpdate(
            card = fetchedCard,
            persist = true,
            partialFailure = false,
        )
        existing != null -> CardRefreshUpdate(
            card = fetchedCard.copy(transactions = existing.transactions),
            persist = true,
            partialFailure = true,
        )
        else -> CardRefreshUpdate(
            card = fetchedCard.copy(transactions = emptyList()),
            persist = true,
            partialFailure = true,
        )
    }
}
