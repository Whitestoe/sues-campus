package com.sues.campusassistant.data

import android.content.Context
import com.sues.campusassistant.model.ElectricityReading
import org.json.JSONObject

object ElectricityAutomationStore {
    private const val FILE = "electricity-automation"
    private const val KEY_RESULT = "result"
    private const val KEY_COMPLETED = "completed"
    private const val KEY_STATUS = "status"
    private const val KEY_PATH = "room_path"
    private const val KEY_PENDING_VPN_MODE = "pending_vpn_mode"
    private const val KEY_PENDING_VPN_RESUME = "pending_vpn_resume"
    private const val KEY_FEATURE_ENABLED = "feature_enabled"
    private const val KEY_RESTRICTED_SETTINGS_GUIDE_SHOWN = "restricted_settings_guide_shown"

    val roomPathLabels = listOf(
        "电控校区",
        "缴费校区",
        "缴费区域",
        "缴费楼栋",
        "缴费楼层",
        "缴费房间",
    )

    fun readRoomPath(context: Context): List<String> {
        val saved = preferences(context).getString(KEY_PATH, "").orEmpty()
        val values = if (saved.isBlank()) emptyList() else saved.split(PATH_SEPARATOR)
        return List(roomPathLabels.size) { values.getOrElse(it) { "" } }
    }

    fun writeRoomPath(context: Context, values: List<String>) {
        require(values.size == roomPathLabels.size)
        preferences(context).edit()
            .putString(KEY_PATH, values.joinToString(PATH_SEPARATOR))
            .apply()
    }

    fun hasRoomPath(context: Context): Boolean =
        readRoomPath(context).all(String::isNotBlank)

    fun readFeatureEnabled(context: Context): Boolean =
        preferences(context).getBoolean(KEY_FEATURE_ENABLED, false)

    fun writeFeatureEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_FEATURE_ENABLED, enabled).apply()
    }

    fun writeResult(context: Context, value: ElectricityReading, completed: Boolean = true) {
        preferences(context).edit()
            .putString(
                KEY_RESULT,
                JSONObject()
                    .put("roomName", value.roomName ?: "")
                    .put("remaining", value.remaining)
                    .put("fetchedAt", value.fetchedAt)
                    .toString(),
            )
            .putBoolean(KEY_COMPLETED, completed)
            .apply()
    }

    fun readResult(context: Context): ElectricityReading? = runCatching {
        val text = preferences(context).getString(KEY_RESULT, null) ?: return null
        val json = JSONObject(text)
        ElectricityReading(
            roomName = json.optString("roomName").takeIf { it.isNotBlank() },
            remaining = json.getString("remaining"),
            fetchedAt = json.getLong("fetchedAt"),
        )
    }.getOrNull()

    fun hasCompleted(context: Context): Boolean =
        preferences(context).getBoolean(KEY_COMPLETED, false)

    fun consumeCompleted(context: Context): Boolean {
        val prefs = preferences(context)
        val completed = hasCompleted(context)
        if (completed) prefs.edit().putBoolean(KEY_COMPLETED, false).apply()
        return completed
    }

    fun writeStatus(context: Context, value: String) {
        preferences(context).edit().putString(KEY_STATUS, value).apply()
    }

    fun readStatus(context: Context): String =
        preferences(context).getString(KEY_STATUS, "").orEmpty()

    fun readPendingVpnMode(context: Context): String =
        preferences(context).getString(KEY_PENDING_VPN_MODE, "").orEmpty()

    fun writePendingVpnMode(context: Context, value: String) {
        preferences(context).edit().putString(KEY_PENDING_VPN_MODE, value).apply()
    }

    fun writePendingVpnResume(context: Context, pending: Boolean) {
        preferences(context).edit().putBoolean(KEY_PENDING_VPN_RESUME, pending).apply()
    }

    fun hasPendingVpnResume(context: Context): Boolean =
        preferences(context).getBoolean(KEY_PENDING_VPN_RESUME, false)

    fun hasShownRestrictedSettingsGuide(context: Context): Boolean =
        preferences(context).getBoolean(KEY_RESTRICTED_SETTINGS_GUIDE_SHOWN, false)

    fun markRestrictedSettingsGuideShown(context: Context) {
        preferences(context).edit().putBoolean(KEY_RESTRICTED_SETTINGS_GUIDE_SHOWN, true).apply()
    }

    fun clear(context: Context) {
        preferences(context).edit().clear().apply()
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private const val PATH_SEPARATOR = "\u001F"
}
