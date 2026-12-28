package com.osama.downloadvf.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.osama.downloadvf.data.DownloadCenter
import com.osama.downloadvf.data.DownloadItem
import com.osama.downloadvf.data.DownloadStatus
import com.osama.downloadvf.data.CookiesStore
import com.osama.downloadvf.data.YoutubeDLOperationLock
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID

class FacebookDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val active = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private val paused = ConcurrentHashMap.newKeySet<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val id = intent?.getStringExtra(EXTRA_ID).orEmpty()
        if (action == ACTION_PAUSE || action == ACTION_CANCEL) {
            if (action == ACTION_PAUSE) paused.add(id) else paused.remove(id)
            runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
            val old = DownloadCenter.items.value.firstOrNull { it.id == id }
            if (old != null) DownloadCenter.upsert(old.copy(status = if (action == ACTION_PAUSE) DownloadStatus.PAUSED else DownloadStatus.CANCELLED, message = null))
            if (active[id] == null) stopIfIdle(startId)
            return START_NOT_STICKY
        }

        if (action == ACTION_RESUME) paused.remove(id)
        val url = intent?.getStringExtra(EXTRA_URL).orEmpty()
        val selector = intent?.getStringExtra(EXTRA_SELECTOR).orEmpty()
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Video" }
        val quality = intent?.getStringExtra(EXTRA_QUALITY).orEmpty()
        val thumbnail = intent?.getStringExtra(EXTRA_THUMBNAIL).orEmpty().takeIf { it.isNotBlank() }
        val expectedBytes = intent?.getLongExtra(EXTRA_SIZE_BYTES, -1L)?.takeIf { it > 0 }
        val audioOnly = intent?.getBooleanExtra(EXTRA_AUDIO_ONLY, false) ?: false
        if (url.isBlank() || selector.isBlank()) { stopIfIdle(startId); return START_NOT_STICKY }
        if (active.containsKey(id)) return START_NOT_STICKY

        createChannel()
        val previous = DownloadCenter.items.value.firstOrNull { it.id == id }
        val item = DownloadItem(
            id = id,
            title = title,
            quality = quality,
            progress = previous?.progress ?: 0,
            status = DownloadStatus.RUNNING,
            outputPath = previous?.outputPath,
            sourceUrl = url,
            selector = selector,
            thumbnailUrl = thumbnail ?: previous?.thumbnailUrl,
            expectedBytes = expectedBytes ?: previous?.expectedBytes,
            audioOnly = audioOnly || previous?.audioOnly == true
        )
        DownloadCenter.upsert(item)
        startForeground(notificationId(id), makeNotification(title, 0, "Starting download…"))

        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val folderType = if (item.audioOnly) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                val folder = File(getExternalFilesDir(folderType) ?: filesDir, "Download VF/$id").apply { mkdirs() }
                val request = YoutubeDLRequest(url).apply {
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    addOption("--newline")
                    addOption("--continue")
                    addOption("--no-overwrites")
                    addOption("--socket-timeout", "20")
                    addOption("--retries", "10")
                    addOption("--fragment-retries", "10")
                    addOption("-f", selector)
                    CookiesStore.getFile(this@FacebookDownloadService)?.let {
                        addOption("--cookies", it.absolutePath)
                    }
                    if (item.audioOnly) {
                        addOption("--extract-audio")
                        addOption("--audio-format", "m4a")
                        val youtubeAudio = isYouTubeUrl(url)
                        addOption("--audio-quality", if (youtubeAudio) "128K" else "0")
                    } else {
                        addOption("--merge-output-format", "mp4")
                    }
                    addOption("-o", File(folder, "%(title).80s-%(format_id)s.%(ext)s").absolutePath)
                }
                val response = synchronized(YoutubeDLOperationLock.monitor) {
                    YoutubeDL.getInstance().execute(request, id) { progress, eta, statusLine ->
                    val percent = progress.toInt().coerceIn(0, 100)
                    val line = statusLine.orEmpty()
                    val speed = Regex("""(?i)\bat\s+([0-9.]+\s*[kmg]?i?b/s)""").find(line)?.groupValues?.getOrNull(1)
                    val etaFromLine = Regex("""(?i)\bETA\s+([0-9:]+)""").find(line)?.groupValues?.getOrNull(1)
                    val current = DownloadCenter.items.value.firstOrNull { it.id == id } ?: item
                    val bytesSoFar = folder.listFiles()?.filter { it.isFile }?.sumOf { it.length() }?.takeIf { it > 0L }
                    DownloadCenter.upsert(current.copy(
                        progress = percent,
                        status = DownloadStatus.RUNNING,
                        outputBytes = bytesSoFar ?: current.outputBytes,
                        speedText = speed,
                        etaText = etaFromLine ?: if (eta > 0) "${eta}s" else null
                    ))
                    val etaLabel = etaFromLine ?: if (eta > 0) " • ${eta}s remaining" else ""
                    getSystemService(NotificationManager::class.java).notify(
                        notificationId(id), makeNotification(title, percent, "$percent%$etaLabel")
                    )
                    }
                }
                val output = folder.listFiles()?.filter {
                    it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl")
                }?.maxByOrNull { it.lastModified() }
                    ?: error("yt-dlp انتهى دون إنشاء ملف نهائي. تحقق من الرابط أو تسجيل الدخول عبر Cookies.")
                val saved = runCatching { publishToDownloads(output, item.audioOnly) }
                    .getOrElse { output.absolutePath }
                val bytes = output.length()
                if (saved.startsWith("content://")) output.delete()
                val current = DownloadCenter.items.value.firstOrNull { it.id == id } ?: item
                DownloadCenter.upsert(current.copy(
                    progress = 100,
                    status = DownloadStatus.COMPLETED,
                    outputPath = saved,
                    outputBytes = bytes,
                    speedText = null,
                    etaText = null,
                    message = response.out.takeLast(400)
                ))
                getSystemService(NotificationManager::class.java).notify(notificationId(id), makeNotification(title, 100, "Download completed"))
            } catch (error: Exception) {
                val current = DownloadCenter.items.value.firstOrNull { it.id == id }
                if (id in paused || current?.status == DownloadStatus.PAUSED) {
                    DownloadCenter.upsert((current ?: item).copy(status = DownloadStatus.PAUSED, message = "Paused. Resume to continue."))
                } else if (current?.status != DownloadStatus.CANCELLED) {
                    DownloadCenter.upsert((current ?: item).copy(status = DownloadStatus.FAILED, message = error.message ?: "Download failed"))
                    getSystemService(NotificationManager::class.java).notify(notificationId(id), makeNotification(title, 0, "Download failed"))
                }
            } finally {
                active.remove(id)
                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            }
        }
        active[id] = job
        job.start()
        return START_NOT_STICKY
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull() ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ||
            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
    }

    private fun stopIfIdle(startId: Int) { if (active.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId) } }

    private fun publishToDownloads(source: File, audioOnly: Boolean): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return source.absolutePath
        val ext = source.extension.lowercase().ifBlank { if (audioOnly) "m4a" else "mp4" }
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: if (audioOnly) "audio/mp4" else "video/mp4"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            val folder = if (audioOnly) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_DOWNLOADS
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/Download VF")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (audioOnly) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = contentResolver.insert(collection, values) ?: error("Cannot create Downloads file")
        try {
            contentResolver.openOutputStream(uri)?.use { out -> source.inputStream().use { it.copyTo(out) } } ?: error("Cannot open output")
            contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return uri.toString()
        } catch (e: Exception) { contentResolver.delete(uri, null, null); throw e }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Download VF downloads", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun notificationId(id: String) = id.hashCode().and(0x7fffffff).coerceAtLeast(1)
    private fun makeNotification(title: String, progress: Int, status: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title).setContentText(status).setOnlyAlertOnce(true)
            .setOngoing(progress in 1..99).setProgress(100, progress, progress == 0).build()

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        const val ACTION_PAUSE = "com.osama.downloadvf.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.osama.downloadvf.RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "com.osama.downloadvf.CANCEL_DOWNLOAD"
        const val EXTRA_URL = "extra_url"; const val EXTRA_SELECTOR = "extra_selector"
        const val EXTRA_TITLE = "extra_title"; const val EXTRA_QUALITY = "extra_quality"; const val EXTRA_ID = "extra_id"
        const val EXTRA_THUMBNAIL = "extra_thumbnail"
        const val EXTRA_SIZE_BYTES = "extra_size_bytes"
        const val EXTRA_AUDIO_ONLY = "extra_audio_only"
        private const val CHANNEL_ID = "download_vf_downloads"
    }
}
