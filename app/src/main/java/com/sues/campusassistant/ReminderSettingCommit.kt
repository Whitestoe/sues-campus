package com.sues.campusassistant

/** Result of persisting a reminder switch; UI state must only follow a successful commit. */
internal data class ReminderSettingCommit(
    val enabled: Boolean,
    val succeeded: Boolean,
)

internal fun commitReminderSetting(
    currentEnabled: Boolean,
    requestedEnabled: Boolean,
    persist: () -> Boolean,
): ReminderSettingCommit = try {
    if (persist()) {
        ReminderSettingCommit(enabled = requestedEnabled, succeeded = true)
    } else {
        ReminderSettingCommit(enabled = currentEnabled, succeeded = false)
    }
} catch (_: Exception) {
    ReminderSettingCommit(enabled = currentEnabled, succeeded = false)
}
