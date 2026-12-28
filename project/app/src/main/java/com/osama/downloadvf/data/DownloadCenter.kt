package com.osama.downloadvf.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small durable download history store. The service remains the source of live progress. */
object DownloadCenter {
    private const val PREFS = "download_vf_downloads"
    private const val KEY_ITEMS = "items"
    private lateinit var appContext: Context
    private val mutableItems = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items = mutableItems.asStateFlow()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        val raw = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, "[]") ?: "[]"
        val restored = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val o = array.optJSONObject(index) ?: return@mapNotNull null
                DownloadItem(
                    id = o.optString("id"), title = o.optString("title"), quality = o.optString("quality"),
                    progress = o.optInt("progress"), status = runCatching { DownloadStatus.valueOf(o.optString("status")) }.getOrDefault(DownloadStatus.FAILED),
                    outputPath = o.optString("outputPath").takeIf { it.isNotBlank() },
                    message = o.optString("message").takeIf { it.isNotBlank() },
                    sourceUrl = o.optString("sourceUrl").takeIf { it.isNotBlank() },
                    selector = o.optString("selector").takeIf { it.isNotBlank() },
                    thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                    expectedBytes = o.optLong("expectedBytes", -1L).takeIf { it > 0 },
                    outputBytes = o.optLong("outputBytes", -1L).takeIf { it > 0 },
                    speedText = o.optString("speedText").takeIf { it.isNotBlank() },
                    etaText = o.optString("etaText").takeIf { it.isNotBlank() },
                    audioOnly = o.optBoolean("audioOnly", false)
                ).let { if (it.status == DownloadStatus.RUNNING) it.copy(status = DownloadStatus.PAUSED, message = "Paused after app restart") else it }
            }
        }.getOrDefault(emptyList())
        mutableItems.value = restored
        persist()
    }

    @Synchronized fun upsert(item: DownloadItem) {
        mutableItems.value = (mutableItems.value.filterNot { it.id == item.id } + item).takeLast(100)
        persist()
    }

    @Synchronized fun remove(id: String) {
        mutableItems.value = mutableItems.value.filterNot { it.id == id }
        persist()
    }

    @Synchronized fun clearFinished() {
        mutableItems.value = mutableItems.value.filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.CANCELLED }
        persist()
    }

    private fun persist() {
        if (!::appContext.isInitialized) return
        val array = JSONArray()
        mutableItems.value.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id); put("title", item.title); put("quality", item.quality)
                put("progress", item.progress); put("status", item.status.name)
                put("outputPath", item.outputPath ?: ""); put("message", item.message ?: "")
                put("sourceUrl", item.sourceUrl ?: ""); put("selector", item.selector ?: "")
                put("thumbnailUrl", item.thumbnailUrl ?: "")
                put("expectedBytes", item.expectedBytes ?: -1L)
                put("outputBytes", item.outputBytes ?: -1L)
                put("speedText", item.speedText ?: "")
                put("etaText", item.etaText ?: "")
                put("audioOnly", item.audioOnly)
            })
        }
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ITEMS, array.toString()).apply()
    }
}
