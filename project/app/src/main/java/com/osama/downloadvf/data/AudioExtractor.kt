package com.osama.downloadvf.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Extracts an audio stream and always writes an M4A container. */
class AudioExtractor(private val context: Context) {
    suspend fun convertVideoToM4a(uri: Uri): String = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val sourceExtension = android.webkit.MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mime)?.lowercase()?.takeIf { it.matches(Regex("[a-z0-9]{2,5}")) } ?: "mp4"
        val source = File(context.cacheDir, "downloadvf_source_${System.currentTimeMillis()}.$sourceExtension")
        val outputDir = File(context.cacheDir, "downloadvf_convert_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                source.outputStream().use { output -> input.copyTo(output) }
            } ?: error("تعذر قراءة ملف الفيديو المحدد.")

            val extracted = runCatching { extractExistingAac(source, outputDir) }.getOrNull()
                ?: transcodeWithYtDlpFfmpeg(source, outputDir)

            require(extracted.exists() && extracted.length() > 0) { "لم يتم إنشاء ملف الصوت." }
            publishAudio(extracted, "DownloadVF_${System.currentTimeMillis()}.m4a")
        } finally {
            source.delete()
            outputDir.deleteRecursively()
        }
    }

    /** Fast, lossless path for videos that already contain an AAC audio track. */
    private fun extractExistingAac(source: File, outputDir: File): File {
        val extractor = MediaExtractor()
        val output = File(outputDir, "audio_passthrough.m4a")
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(source.absolutePath)
            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                if (format.getString(MediaFormat.KEY_MIME) == "audio/mp4a-latm") {
                    audioTrack = index
                    audioFormat = format
                    break
                }
            }
            require(audioTrack >= 0 && audioFormat != null) { "Source audio needs transcoding" }
            extractor.selectTrack(audioTrack)
            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outputTrack = muxer.addTrack(audioFormat)
            muxer.start()
            started = true
            val bufferSize = runCatching {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
            }.getOrDefault(1024 * 1024)
            val buffer = java.nio.ByteBuffer.allocateDirect(bufferSize)
            val info = MediaCodec.BufferInfo()
            while (true) {
                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(outputTrack, buffer, info)
                extractor.advance()
            }
            return output
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /** FFmpeg fallback converts non-AAC source tracks (e.g. Opus/MP3) to AAC in M4A. */
    private fun transcodeWithYtDlpFfmpeg(source: File, outputDir: File): File {
        val template = File(outputDir, "converted.%(ext)s").absolutePath
        val request = YoutubeDLRequest(source.toURI().toString()).apply {
            addOption("--no-playlist")
            addOption("--enable-file-urls")
            addOption("--no-warnings")
            addOption("--force-overwrites")
            addOption("--extract-audio")
            addOption("--audio-format", "m4a")
            addOption("--audio-quality", "0")
            addOption("-o", template)
        }
        YoutubeDL.getInstance().execute(request, "convert-${UUID.randomUUID()}") { _, _, _ -> }
        return outputDir.listFiles()?.firstOrNull { it.isFile && it.extension.equals("m4a", true) }
            ?: error("تعذر تحويل مسار الصوت إلى M4A. جرّب فيديو يحتوي على مسار صوت مدعوم.")
    }

    private fun publishAudio(source: File, name: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Download VF")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create the audio file in Music/Download VF")
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    source.inputStream().use { it.copyTo(stream) }
                } ?: error("Could not open the output audio file")
                context.contentResolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                return "Music/Download VF/$name"
            } catch (error: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw error
            }
        }

        val folder = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir,
            "Download VF"
        ).apply { mkdirs() }
        val output = File(folder, name)
        source.copyTo(output, overwrite = true)
        return output.absolutePath
    }
}
