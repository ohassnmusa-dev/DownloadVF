package com.osama.downloadvf.data

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Updates yt-dlp from its official stable GitHub release and restores the previous binary on failure. */
object YtDlpMaintenance {
    private const val PREFS = "download_vf_engine"
    private const val LAST_CHECK = "last_update_check"
    private const val CHECK_INTERVAL = 24L * 60L * 60L * 1000L

    suspend fun updateIfDue(context: Context, force: Boolean = false): String = withContext(Dispatchers.IO) {
        synchronized(YoutubeDLOperationLock.monitor) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong(LAST_CHECK, 0L) < CHECK_INTERVAL) {
            return@withContext YoutubeDL.getInstance().versionName(app)
                ?: YoutubeDL.getInstance().version(app) ?: "Bundled version"
        }

        val engineDir = File(app.noBackupFilesDir, "youtubedl-android/yt-dlp")
        val binary = File(engineDir, "yt-dlp")
        val backup = File(app.cacheDir, "yt-dlp-previous")
        val hadPrevious = binary.isFile && binary.length() > 0L
        if (hadPrevious) binary.copyTo(backup, overwrite = true)

        try {
            YoutubeDL.getInstance().updateYoutubeDL(app, YoutubeDL.UpdateChannel.STABLE)
            val updated = binary.isFile && binary.length() > 1024L
            if (!updated) throw IllegalStateException("yt-dlp update did not produce a valid executable.")
            binary.setExecutable(true, false)
            val version = YoutubeDL.getInstance().versionName(app)
                ?: YoutubeDL.getInstance().version(app) ?: "Updated"
            prefs.edit().putLong(LAST_CHECK, now).apply()
            backup.delete()
            version
        } catch (error: Exception) {
            if (hadPrevious && backup.isFile) {
                engineDir.mkdirs()
                binary.delete()
                backup.copyTo(binary, overwrite = true)
                binary.setExecutable(true, false)
            }
            throw error
        } finally {
            backup.delete()
        }
        }
    }
}
