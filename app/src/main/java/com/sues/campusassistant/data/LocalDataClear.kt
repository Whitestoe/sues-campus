package com.sues.campusassistant.data

import kotlinx.coroutines.CancellationException

internal enum class LocalDataCategory {
    SESSION,
    DEVICE_ID,
    UJING,
    CARD,
    ACADEMIC,
    LEARNING,
    HOME,
    EXPRESS,
    ELECTRICITY,
    WEB,
    UPDATES,
    APPEARANCE,
}

internal data class LocalDataClearTask(
    val category: LocalDataCategory,
    val action: suspend () -> Unit,
)

internal data class LocalDataClearReport(
    val succeeded: Set<LocalDataCategory>,
    val failures: Map<LocalDataCategory, Throwable>,
) {
    val allSucceeded: Boolean get() = failures.isEmpty()

    fun succeeded(category: LocalDataCategory): Boolean = category in succeeded
}

internal object LocalDataClearRunner {
    /**
     * Runs every task, even after a failure, so one broken store cannot keep other data on disk.
     * A category is reported as succeeded only when all of its tasks completed.
     */
    suspend fun run(tasks: List<LocalDataClearTask>): LocalDataClearReport {
        val succeeded = mutableSetOf<LocalDataCategory>()
        val failures = linkedMapOf<LocalDataCategory, Throwable>()
        for ((category, categoryTasks) in tasks.groupBy { it.category }) {
            var failure: Throwable? = null
            for (task in categoryTasks) {
                try {
                    task.action()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (failure == null) failure = error
                }
            }
            if (failure == null) {
                succeeded += category
            } else {
                failures[category] = failure
            }
        }
        return LocalDataClearReport(succeeded, failures)
    }
}
