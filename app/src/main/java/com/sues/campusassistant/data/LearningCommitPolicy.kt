package com.sues.campusassistant.data

/**
 * 学习缓存的所有者代次 + 写入版本。
 * 退出/清空本地数据时 [ownerEpoch] 递增，使清空前启动的任务全部失效；
 * 每次成功写入时 [revision] 递增，供后台任务做比较并写入（CAS）。
 */
data class LearningStoreStamp(
    val ownerEpoch: Long = 0L,
    val revision: Long = 0L,
) {
    fun afterWrite(): LearningStoreStamp = copy(revision = revision + 1)

    fun afterClear(): LearningStoreStamp = LearningStoreStamp(ownerEpoch + 1, revision + 1)
}

enum class LearningCommitDecision {
    COMMITTED,
    OWNER_CHANGED,
    STALE_REVISION,
    STALE_SNAPSHOT,
    BLOCKED,
}

/** 纯 Kotlin 的写入判定规则，不依赖 Android，可直接在 JVM 单测中验证。 */
object LearningCommitPolicy {
    fun decide(
        started: LearningStoreStamp,
        current: LearningStoreStamp,
        allowed: Boolean = true,
        requireSameRevision: Boolean,
        candidateFetchedAt: Long,
        storedFetchedAt: Long?,
    ): LearningCommitDecision {
        // 写入前在同一临界区内复查 isStopped/启用/会话等前置条件。
        if (!allowed) return LearningCommitDecision.BLOCKED
        if (started.ownerEpoch != current.ownerEpoch) return LearningCommitDecision.OWNER_CHANGED
        if (requireSameRevision && started.revision != current.revision) {
            return LearningCommitDecision.STALE_REVISION
        }
        // 无论哪个来源，较旧时间戳的快照都不能覆盖已有较新快照。
        if (storedFetchedAt != null && candidateFetchedAt < storedFetchedAt) {
            return LearningCommitDecision.STALE_SNAPSHOT
        }
        return LearningCommitDecision.COMMITTED
    }
}
