package com.sues.campusassistant.data

import com.sues.campusassistant.model.ExpressParcel

data class ExpressParcelSections(
    val pending: List<ExpressParcel>,
    val completed: List<ExpressParcel>,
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
    )
}
