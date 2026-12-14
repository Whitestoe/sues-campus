package com.sues.campusassistant

import com.sues.campusassistant.data.LearningCommitDecision
import com.sues.campusassistant.data.LearningCommitPolicy
import com.sues.campusassistant.data.LearningStoreStamp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 纯 JVM 测试：只依赖 LearningCommitPolicy / LearningStoreStamp（不含 Android/Compose/OkHttp 类型），
 * 验证 LearningStore 的 generation(ownerEpoch) 与 revision(CAS) 判定规则。
 */
class DataLifecycleLearningCommitTest {
    private val started = LearningStoreStamp(ownerEpoch = 2L, revision = 5L)

    @Test
    fun workerCommitSucceedsWhenNothingChanged() {
        assertEquals(
            LearningCommitDecision.COMMITTED,
            LearningCommitPolicy.decide(
                started = started,
                current = started,
                requireSameRevision = true,
                candidateFetchedAt = 200L,
                storedFetchedAt = 100L,
            ),
        )
    }

    @Test
    fun logoutOrClearInvalidatesInflightWorker() {
        val afterClear = started.afterClear()
        assertEquals(3L, afterClear.ownerEpoch)
        assertEquals(6L, afterClear.revision)
        assertEquals(
            LearningCommitDecision.OWNER_CHANGED,
            LearningCommitPolicy.decide(
                started = started,
                current = afterClear,
                requireSameRevision = true,
                candidateFetchedAt = 300L,
                storedFetchedAt = null,
            ),
        )
        // 即使不要求 revision 相同（前台保存），退出/清空后也必须拒绝旧结果。
        assertEquals(
            LearningCommitDecision.OWNER_CHANGED,
            LearningCommitPolicy.decide(
                started = started,
                current = afterClear,
                requireSameRevision = false,
                candidateFetchedAt = 300L,
                storedFetchedAt = null,
            ),
        )
    }

    @Test
    fun newerWriteMakesOldWorkerSnapshotStale() {
        val current = started.afterWrite()
        assertEquals(2L, current.ownerEpoch)
        assertEquals(6L, current.revision)
        assertEquals(
            LearningCommitDecision.STALE_REVISION,
            LearningCommitPolicy.decide(
                started = started,
                current = current,
                requireSameRevision = true,
                candidateFetchedAt = 400L,
                storedFetchedAt = 100L,
            ),
        )
    }

    @Test
    fun olderSnapshotNeverOverwritesNewerData() {
        // 前台保存不要求 revision 相同，但旧 fetchedAt 的快照仍必须被拒绝。
        assertEquals(
            LearningCommitDecision.STALE_SNAPSHOT,
            LearningCommitPolicy.decide(
                started = started,
                current = started.afterWrite(),
                requireSameRevision = false,
                candidateFetchedAt = 99L,
                storedFetchedAt = 100L,
            ),
        )
    }

    @Test
    fun foregroundFreshSnapshotCanReplaceNewerRevision() {
        assertEquals(
            LearningCommitDecision.COMMITTED,
            LearningCommitPolicy.decide(
                started = started,
                current = started.afterWrite(),
                requireSameRevision = false,
                candidateFetchedAt = 100L,
                storedFetchedAt = 100L,
            ),
        )
    }

    @Test
    fun stoppedDisabledOrSessionChangedBlocksCommit() {
        assertEquals(
            LearningCommitDecision.BLOCKED,
            LearningCommitPolicy.decide(
                started = started,
                current = started,
                allowed = false,
                requireSameRevision = true,
                candidateFetchedAt = 500L,
                storedFetchedAt = null,
            ),
        )
    }

    @Test
    fun clearingTwiceAdvancesGenerationAndRevision() {
        val cleared = started.afterClear().afterClear()
        assertEquals(4L, cleared.ownerEpoch)
        assertEquals(7L, cleared.revision)
        assertEquals(
            LearningCommitDecision.OWNER_CHANGED,
            LearningCommitPolicy.decide(
                started = started,
                current = cleared,
                requireSameRevision = false,
                candidateFetchedAt = 500L,
                storedFetchedAt = null,
            ),
        )
    }
}
