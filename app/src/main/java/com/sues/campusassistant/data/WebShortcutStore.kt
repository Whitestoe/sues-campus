package com.sues.campusassistant.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class WebShortcut(
    val id: String,
    val name: String,
    val url: String,
    val requiresVpn: Boolean,
    val iconPath: String? = null,
)

internal object WebShortcutCodec {
    fun encode(items: List<WebShortcut>): String =
        JSONArray().apply {
            items.forEach { item ->
                put(
                    JSONObject()
                        .put("id", item.id)
                        .put("name", item.name)
                        .put("url", item.url)
                        .put("requiresVpn", item.requiresVpn)
                        .put("iconPath", item.iconPath.orEmpty())
                )
            }
        }.toString()

    fun decode(raw: String?): List<WebShortcut> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    val name = item.optString("name")
                    val url = item.optString("url")
                    if (id.isBlank() || name.isBlank() || url.isBlank()) continue
                    add(
                        WebShortcut(
                            id = id,
                            name = name,
                            url = url,
                            requiresVpn = item.optBoolean("requiresVpn"),
                            iconPath = item.optString("iconPath").takeIf(String::isNotBlank),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class WebShortcutStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(): List<WebShortcut> =
        WebShortcutCodec.decode(preferences.getString(KEY_ITEMS, null))

    fun add(item: WebShortcut) {
        write(read() + item)
    }

    fun replace(items: List<WebShortcut>) {
        write(items)
    }

    fun update(item: WebShortcut) {
        write(read().map { if (it.id == item.id) item else it })
    }

    fun deleteIcon(path: String?) {
        path?.let { runCatching { File(it).delete() } }
    }

    fun remove(id: String) {
        val current = read()
        current.firstOrNull { it.id == id }?.iconPath?.let { runCatching { File(it).delete() } }
        write(current.filterNot { it.id == id })
    }

    fun saveIcon(uri: Uri, shortcutId: String): String? {
        val source = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        val maxSide = maxOf(source.width, source.height).coerceAtLeast(1)
        val scale = minOf(1f, 256f / maxSide)
        val output = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            source
        }
        val directory = File(appContext.filesDir, ICON_DIRECTORY).apply { mkdirs() }
        val file = File(directory, "$shortcutId.png")
        FileOutputStream(file).use { stream ->
            if (!output.compress(Bitmap.CompressFormat.PNG, 100, stream)) return null
        }
        if (output !== source) output.recycle()
        source.recycle()
        return file.absolutePath
    }

    fun clear() {
        preferences.edit().clear().apply()
        File(appContext.filesDir, ICON_DIRECTORY).deleteRecursively()
    }

    private fun write(items: List<WebShortcut>) {
        preferences.edit().putString(KEY_ITEMS, WebShortcutCodec.encode(items)).apply()
    }

    companion object {
        private const val PREFS = "web-shortcuts"
        private const val KEY_ITEMS = "items"
        private const val ICON_DIRECTORY = "web-shortcut-icons"

        fun newId(): String = UUID.randomUUID().toString()
    }
}
