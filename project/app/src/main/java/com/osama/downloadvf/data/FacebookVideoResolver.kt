package com.osama.downloadvf.data

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong

class FacebookVideoResolver(private val context: Context) {
    companion object {
        private const val CACHE_TTL_MS = 3 * 60 * 1000L
        private val cache = ConcurrentHashMap<String, Pair<Long, FacebookVideo>>()
    }

    suspend fun resolve(rawUrl: String): FacebookVideo = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        val cookies = CookiesStore.getFile(context)
        val cacheKey = url + "|" + (cookies?.lastModified() ?: 0L)
        cache[cacheKey]?.takeIf { System.currentTimeMillis() - it.first < CACHE_TTL_MS }?.let {
            return@withContext it.second
        }
        require(isSupportedVideoUrl(url)) { "أدخل رابط فيديو من Facebook أو YouTube." }

        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--skip-download")
            addOption("--no-warnings")
            addOption("--no-playlist")
            addOption("--ignore-errors")
            addOption("--socket-timeout", "15")
            addOption("--extractor-retries", "2")
            addOption("--retries", "2")
            if (cookies != null) addOption("--cookies", cookies.absolutePath)
        }
        val response = synchronized(YoutubeDLOperationLock.monitor) {
            YoutubeDL.getInstance().execute(request, "resolve-${UUID.randomUUID()}") { _, _, _ -> }
        }
        val jsonText = response.out
        val start = jsonText.indexOf('{')
        val end = jsonText.lastIndexOf('}')
        require(start >= 0 && end > start) {
            "لم تصل بيانات الفيديو. قد يكون الرابط خاصاً أو غير متاح أو يتطلب تسجيل الدخول."
        }

        val root = JSONObject(jsonText.substring(start, end + 1))
        val duration = root.optLong("duration", -1L).takeIf { it > 0L }
        val isYouTube = isYouTubeUrl(url)
        val parsed = parseFormats(root, duration, isYouTube)
        require(parsed.first.isNotEmpty() || parsed.second.isNotEmpty()) {
            "تم العثور على الرابط، لكن المصدر لم يعرض صيغ فيديو أو صوت قابلة للتنزيل."
        }

        FacebookVideo(
            webpageUrl = root.optString("webpage_url", url),
            title = root.optString("title").ifBlank { "Video" },
            thumbnailUrl = root.optString("thumbnail").takeIf { it.startsWith("http") },
            durationSeconds = duration,
            uploader = root.optString("uploader").takeIf { it.isNotBlank() },
            qualities = parsed.first,
            audioQualities = parsed.second
        ).also { result ->
            cache[cacheKey] = System.currentTimeMillis() to result
            if (cache.size > 32) {
                val cutoff = System.currentTimeMillis() - CACHE_TTL_MS
                cache.entries.removeIf { it.value.first < cutoff }
            }
        }
    }

    /** One video option per actual pixel height, not one row per yt-dlp format id. */
    private fun parseFormats(root: JSONObject, durationSeconds: Long?, isYouTube: Boolean): Pair<List<QualityOption>, List<AudioOption>> {
        val formats = root.optJSONArray("formats") ?: return emptyList<QualityOption>() to emptyList()
        val videoFormats = mutableListOf<VideoFormatCandidate>()
        val audioFormats = mutableListOf<AudioFormatCandidate>()

        for (index in 0 until formats.length()) {
            val item = formats.optJSONObject(index) ?: continue
            val formatId = item.optString("format_id").takeIf { it.isNotBlank() } ?: continue
            val extension = item.optString("ext").ifBlank { "mp4" }.lowercase()
            val videoCodec = item.optString("vcodec", "none").lowercase()
            val audioCodec = item.optString("acodec", "none").lowercase()
            val hasVideo = videoCodec.isNotBlank() && videoCodec != "none"
            val hasAudio = audioCodec.isNotBlank() && audioCodec != "none"
            val abr = item.optDouble("abr", -1.0).takeIf { it > 0.0 }
            val asr = item.optInt("asr", 0).takeIf { it > 0 }
            val tbr = item.optDouble("tbr", -1.0).takeIf { it > 0.0 }

            if (hasAudio) {
                audioFormats += AudioFormatCandidate(
                    formatId = formatId,
                    hasVideo = hasVideo,
                    extension = extension,
                    abrKbps = abr,
                    sampleRate = asr,
                    size = readSize(item, durationSeconds, abr ?: tbr)
                )
            }

            if (hasVideo) {
                val height = readHeight(item) ?: continue
                val note = item.optString("format_note").ifBlank { item.optString("resolution") }
                videoFormats += VideoFormatCandidate(
                    formatId = formatId,
                    height = height,
                    extension = extension,
                    note = note,
                    hasAudio = hasAudio,
                    totalBitrateKbps = tbr,
                    size = readSize(item, durationSeconds, tbr)
                )
            }
        }

        // Prefer the smallest known audio-only stream.
        val bestAudioOnly = audioFormats
            .filterNot { it.hasVideo }
            .minWithOrNull(
                compareBy<AudioFormatCandidate> { it.size?.bytes ?: Long.MAX_VALUE }
                    .thenBy { it.abrKbps ?: Double.MAX_VALUE }
            )
        val bestAudioMetadata = bestAudioOnly ?: audioFormats
            .filterNot { it.hasVideo }
            .minByOrNull { it.abrKbps ?: Double.MAX_VALUE }
        val audioSize = bestAudioMetadata?.size ?: bestAudioMetadata?.let {
            estimateFromBitrate(it.abrKbps, durationSeconds)
        }

        // A single Audio Only action uses the best real audio-only stream when present.
        // If the source exposes audio only inside a combined stream, yt-dlp's bestaudio/best
        // selector is used and FFmpeg extracts the audio track during download.
        val youtubeAudioSize = durationSeconds?.let {
            SizeEstimate((128_000.0 / 8.0 * it).roundToLong(), approximate = true)
        }
        val audioOption = if (audioFormats.isNotEmpty()) {
            AudioOption(
                formatId = if (isYouTube) "bestaudio/best" else (bestAudioOnly?.formatId ?: "bestaudio/best"),
                extension = "m4a",
                sizeBytes = if (isYouTube) youtubeAudioSize?.bytes else audioSize?.bytes,
                note = if (isYouTube) "128 kbps" else (bestAudioMetadata?.abrKbps?.let { "${it.roundToLong()} kbps" } ?: "Best available audio"),
                formatSelector = if (isYouTube) "bestaudio/best" else (bestAudioOnly?.formatId ?: "bestaudio/best"),
                sizeIsApproximate = if (isYouTube) true else (audioSize?.approximate ?: true)
            )
        } else null

        val uniqueByHeight = videoFormats
            .groupBy { it.height }
            .mapNotNull { (height, sameResolution) ->
                // Choose the smallest available video representation at this resolution.
                val chosen = sameResolution.minWithOrNull(
                    compareBy<VideoFormatCandidate> {
                        val videoBytes = it.size?.bytes ?: return@compareBy Long.MAX_VALUE
                        if (it.hasAudio) videoBytes else videoBytes + (bestAudioOnly?.size?.bytes ?: 0L)
                    }
                        .thenBy { if (it.extension == "mp4") 0 else 1 }
                        .thenBy { it.totalBitrateKbps ?: Double.MAX_VALUE }
                ) ?: return@mapNotNull null

                // Do not offer a silent video when the source has no audio stream to attach.
                if (!chosen.hasAudio && audioFormats.isEmpty()) return@mapNotNull null

                val selector = if (chosen.hasAudio) {
                    chosen.formatId
                } else {
                    // Pair video-only with the smallest selected audio-only stream.
                    val smallestAudioId = bestAudioOnly?.formatId
                    if (smallestAudioId != null) "${chosen.formatId}+${smallestAudioId}"
                    else "${chosen.formatId}+bestaudio/best"
                }

                // For video-only streams, include an audio-size estimate when yt-dlp exposes
                // audio bitrate/size metadata. Never label a video-only stream as complete.
                val combinedSize = if (chosen.hasAudio) {
                    chosen.size
                } else {
                    val videoSize = chosen.size
                    if (videoSize != null && audioSize != null) {
                        SizeEstimate(videoSize.bytes + audioSize.bytes, approximate = true)
                    } else null
                }

                QualityOption(
                    formatId = chosen.formatId,
                    height = height,
                    extension = chosen.extension,
                    sizeBytes = combinedSize?.bytes,
                    note = chosen.note,
                    hasAudio = true,
                    formatSelector = selector,
                    sizeIsApproximate = combinedSize?.approximate ?: true
                )
            }
            .let { options ->
                if (isYouTube) options.sortedByDescending { it.height ?: 0 }
                else options.sortedBy { it.height ?: Int.MAX_VALUE }
            }

        return uniqueByHeight to listOfNotNull(audioOption)
    }

    private data class SizeEstimate(val bytes: Long, val approximate: Boolean)

    private data class VideoFormatCandidate(
        val formatId: String,
        val height: Int,
        val extension: String,
        val note: String,
        val hasAudio: Boolean,
        val totalBitrateKbps: Double?,
        val size: SizeEstimate?
    )

    private data class AudioFormatCandidate(
        val formatId: String,
        val hasVideo: Boolean,
        val extension: String,
        val abrKbps: Double?,
        val sampleRate: Int?,
        val size: SizeEstimate?
    )

    private fun readHeight(item: JSONObject): Int? {
        item.optInt("height", 0).takeIf { it > 0 }?.let { return it }
        val resolution = item.optString("resolution")
        Regex("\\d{2,5}x(\\d{2,5})", RegexOption.IGNORE_CASE)
            .find(resolution)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        val note = item.optString("format_note")
        return Regex("(\\d{3,5})p", RegexOption.IGNORE_CASE)
            .find(note)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun readSize(item: JSONObject, durationSeconds: Long?, bitrateKbps: Double?): SizeEstimate? {
        val exact = item.optLong("filesize", -1L).takeIf { it > 0L }
        if (exact != null) return SizeEstimate(exact, approximate = false)
        val approximate = item.optLong("filesize_approx", -1L).takeIf { it > 0L }
        if (approximate != null) return SizeEstimate(approximate, approximate = true)
        return estimateFromBitrate(bitrateKbps, durationSeconds)
    }

    private fun estimateFromBitrate(bitrateKbps: Double?, durationSeconds: Long?): SizeEstimate? {
        if (bitrateKbps == null || durationSeconds == null || bitrateKbps <= 0.0 || durationSeconds <= 0L) return null
        val bytes = (bitrateKbps * 1000.0 / 8.0 * durationSeconds).roundToLong()
        return bytes.takeIf { it > 0L }?.let { SizeEstimate(it, approximate = true) }
    }

    private fun audioScore(candidate: AudioFormatCandidate): Double {
        val bitrate = candidate.abrKbps ?: 0.0
        val sampleRateWeight = (candidate.sampleRate ?: 0) / 100_000.0
        val audioOnlyBonus = if (candidate.hasVideo) 0.0 else 1000.0
        return audioOnlyBonus + bitrate + sampleRateWeight
    }

    private fun containerScore(extension: String): Int = when (extension.lowercase()) {
        "mp4", "m4v" -> 5
        "mov" -> 4
        "webm" -> 3
        "mkv" -> 2
        else -> 1
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull() ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ||
            host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
    }

    private fun isSupportedVideoUrl(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return false
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        val isFacebook = host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch"
        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtu.be" || host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
        return isFacebook || isYouTube
    }
}
