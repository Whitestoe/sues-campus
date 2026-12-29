package com.sues.campusassistant.data

/** Result of reading a locally cached payload, without collapsing corruption into "missing". */
sealed interface CacheReadResult<out T> {
    data object Missing : CacheReadResult<Nothing>

    data class Ok<T>(val value: T) : CacheReadResult<T>

    data class Corrupt(val cause: Throwable) : CacheReadResult<Nothing>
}

internal inline fun <T> cacheRead(exists: Boolean, block: () -> T): CacheReadResult<T> {
    if (!exists) return CacheReadResult.Missing
    return try {
        CacheReadResult.Ok(block())
    } catch (error: Exception) {
        CacheReadResult.Corrupt(error)
    }
}

internal fun <T> CacheReadResult<T>.valueOrNull(): T? = (this as? CacheReadResult.Ok)?.value
