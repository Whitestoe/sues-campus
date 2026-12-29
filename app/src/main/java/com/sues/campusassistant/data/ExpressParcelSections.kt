package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressParcel

data class ExpressParcelSections(
    val pending: List<ExpressParcel>,
    val completed: List<ExpressParcel>,
    val history: List<ExpressParcel> = emptyList(),
)

fun expressParcelSections(
    parcels: List<ExpressParcel>,
    now: Long,
    retentionDays: Int = 15,
): ExpressParcelSections {
    val cutoff = now - retentionDays * 24L * 60 * 60 * 1000
    val recent = parcels.filter { it.receivedAt >= cutoff }
    return ExpressParcelSections(
        pending = recent.filterNot(ExpressParcel::picked)
            .sortedByDescending(ExpressParcel::receivedAt),
        completed = recent.filter(ExpressParcel::picked)
            .sortedByDescending(ExpressParcel::receivedAt),
        // 超过保留期的有效取件短信仍然展示在“历史”折叠区，避免用户误以为
        // 解析器漏掉了旧取件通知；首页徽标和待取数量仍只统计近 15 天。
        history = parcels.filter { it.receivedAt < cutoff }
            .sortedByDescending(ExpressParcel::receivedAt),
    )
}
