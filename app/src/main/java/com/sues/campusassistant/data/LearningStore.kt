package com.sues.campusassistant.data

import android.content.Context
import android.util.Log
import com.sues.campusassistant.model.LearningItem
import com.sues.campusassistant.model.LearningItemKind
import com.sues.campusassistant.model.LearningSnapshot
import org.json.JSONArray
import org.json.JSONObject

/** 一次读取得到的快照与写入戳；两者在同一把锁内读取，保证彼此对应。 */
data class LearningStoreState(
    val readResult: CacheReadResult<LearningSnapshot>,
    val stamp: LearningStoreStamp,
) {
    val snapshot: LearningSnapshot? get() = readResult.valueOrNull()
}

/** [commitMerged] 的结果：写入成功时 [snapshot] 为实际落盘的合并后快照。 */
data class LearningCommitOutcome(
    val decision: LearningCommitDecision,
    val snapshot: LearningSnapshot? = null,
)

class LearningStore(context: Context) {
    private val preferences = context.getSharedPreferences("learning", Context.MODE_PRIVATE)

    fun readState(): LearningStoreState = synchronized(lock) {
        LearningStoreState(readSnapshotLocked(), readStampLocked())
    }

    fun readResult(): CacheReadResult<LearningSnapshot> = synchronized(lock) { readSnapshotLocked() }

    fun read(): LearningSnapshot? = readResult().valueOrNull()

    /** 无条件整包写入，仍递增 revision，让更早启动的任务在 CAS 时失败。 */
    fun write(snapshot: LearningSnapshot) {
        synchronized(lock) {
            persistLocked(snapshot, readStampLocked().afterWrite())
        }
    }

    /**
     * 仅当 [started] 的所有者代次未变（没有退出/清空）且满足 CAS 规则时才写入整个快照。
     * [requireSameRevision] 为 true 时还要求期间没有任何其他写入（后台 Worker 使用），
     * 避免用较早读到的旧快照覆盖前台刚保存的新数据。
     * [canCommit] 在同一把锁内执行，用于写入前再检查 isStopped、启用状态等条件。
     */
    fun commit(
        snapshot: LearningSnapshot,
        started: LearningStoreStamp,
        requireSameRevision: Boolean,
        canCommit: () -> Boolean = { true },
    ): LearningCommitDecision = synchronized(lock) {
        val current = readStampLocked()
        val stored = readSnapshotLocked().valueOrNull()
        val decision = LearningCommitPolicy.decide(
            started = started,
            current = current,
            allowed = canCommit(),
            requireSameRevision = requireSameRevision,
            candidateFetchedAt = snapshot.fetchedAt,
            storedFetchedAt = stored?.fetchedAt,
        )
        if (decision != LearningCommitDecision.COMMITTED) return@synchronized decision
        persistLocked(snapshot, current.afterWrite())
        LearningCommitDecision.COMMITTED
    }

    /**
     * 与 [commit] 相同的 CAS 规则，但候选快照由 [merge] 在同一把锁内基于最新落盘快照生成，
     * 避免“先读旧快照→合并→再写”期间被其他写入覆盖。合并函数抛出异常时不会落盘。
     */
    fun commitMerged(
        started: LearningStoreStamp,
        requireSameRevision: Boolean,
        canCommit: () -> Boolean = { true },
        merge: (LearningSnapshot?) -> LearningSnapshot,
    ): LearningCommitOutcome = synchronized(lock) {
        val current = readStampLocked()
        val stored = readSnapshotLocked().valueOrNull()
        val candidate = merge(stored)
        val decision = LearningCommitPolicy.decide(
            started = started,
            current = current,
            allowed = canCommit(),
            requireSameRevision = requireSameRevision,
            candidateFetchedAt = candidate.fetchedAt,
            storedFetchedAt = stored?.fetchedAt,
        )
        if (decision != LearningCommitDecision.COMMITTED) {
            return@synchronized LearningCommitOutcome(decision)
        }
        persistLocked(candidate, current.afterWrite())
        LearningCommitOutcome(LearningCommitDecision.COMMITTED, candidate)
    }

    fun clear() {
        synchronized(lock) {
            val next = readStampLocked().afterClear()
            preferences.edit()
                .remove(KEY_SNAPSHOT)
                .putLong(KEY_OWNER_EPOCH, next.ownerEpoch)
                .putLong(KEY_REVISION, next.revision)
                .apply()
        }
    }

    private fun readSnapshotLocked(): CacheReadResult<LearningSnapshot> {
        val stored = preferences.getString(KEY_SNAPSHOT, null)
        val encrypted = stored?.let(LocalCacheCrypto::isEncrypted) == true
        val result = cacheRead(stored != null) {
            val raw = if (encrypted) LocalCacheCrypto.decrypt(stored!!) else stored!!
            parseLearningSnapshot(raw)
        }
        if (result is CacheReadResult.Corrupt) {
            Log.w(TAG, "Ignoring unreadable learning cache", result.cause)
        } else if (result is CacheReadResult.Ok && stored != null && !encrypted) {
            // 旧版本明文缓存：解析成功后立即加密覆盖。
            runCatching {
                preferences.edit()
                    .putString(KEY_SNAPSHOT, LocalCacheCrypto.encrypt(stored))
                    .apply()
            }.onFailure { Log.w(TAG, "Failed to encrypt learning cache", it) }
        }
        return result
    }

    private fun persistLocked(snapshot: LearningSnapshot, stamp: LearningStoreStamp) {
        val root = JSONObject()
            .put("displayName", snapshot.displayName)
            .put("fetchedAt", snapshot.fetchedAt)
            .put("items", JSONArray().apply {
                snapshot.items.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("kind", item.kind.name)
                            .put("title", item.title)
                            .put("course", item.course)
                            .put("status", item.status)
                            .put("detail", item.detail)
                            .put("url", item.url)
                            .put("active", item.active)
                            .put("eventAt", item.eventAt ?: JSONObject.NULL)
                    )
                }
            })
        preferences.edit()
            .putString(KEY_SNAPSHOT, LocalCacheCrypto.encrypt(root.toString()))
            .putLong(KEY_OWNER_EPOCH, stamp.ownerEpoch)
            .putLong(KEY_REVISION, stamp.revision)
            .apply()
    }

    private fun readStampLocked(): LearningStoreStamp = LearningStoreStamp(
        ownerEpoch = preferences.getLong(KEY_OWNER_EPOCH, 0L),
        revision = preferences.getLong(KEY_REVISION, 0L),
    )

    private companion object {
        // 进程内所有 LearningStore 实例共享锁：@Synchronized 只是实例锁，无法保护多实例/Worker 的读改写。
        val lock = Any()
        const val TAG = "LearningStore"
        const val KEY_SNAPSHOT = "snapshot-v1"
        const val KEY_OWNER_EPOCH = "owner-epoch-v1"
        const val KEY_REVISION = "revision-v1"
    }
}

internal fun parseLearningSnapshot(raw: String): LearningSnapshot {
    val root = JSONObject(raw)
    val rows = root.optJSONArray("items") ?: JSONArray()
    val fetchedAt = root.optLong("fetchedAt")
    return LearningSnapshot(
        displayName = root.optString("displayName"),
        fetchedAt = fetchedAt,
        items = buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val kind = runCatching {
                    LearningItemKind.valueOf(row.optString("kind"))
                }.getOrNull() ?: continue
                val detail = row.optString("detail")
                val savedEventAt = if (row.isNull("eventAt")) {
                    ChaoxingParser.parseEventTime(detail, fetchedAt)
                } else {
                    row.optLong("eventAt")
                }
                add(
                    LearningItem(
                        id = row.optString("id"),
                        kind = kind,
                        title = row.optString("title"),
                        course = row.optString("course"),
                        status = row.optString("status"),
                        detail = detail,
                        url = row.optString("url"),
                        active = row.optBoolean("active"),
                        eventAt = savedEventAt,
                    )
                )
            }
        },
    )
}
