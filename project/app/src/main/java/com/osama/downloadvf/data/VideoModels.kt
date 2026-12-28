package com.osama.downloadvf.data

data class QualityOption(
    val formatId: String,
    val height: Int?,
    val extension: String,
    val sizeBytes: Long?,
    val note: String,
    val hasAudio: Boolean,
    val formatSelector: String,
    val sizeIsApproximate: Boolean = false
) {
    val label: String
        get() = height?.let { "${it}p" } ?: note.ifBlank { extension.uppercase() }
}

data class AudioOption(
    val formatId: String,
    val extension: String,
    val sizeBytes: Long?,
    val note: String,
    val formatSelector: String,
    val sizeIsApproximate: Boolean = false
) {
    val label: String get() = note.ifBlank { extension.uppercase() }
}

data class FacebookVideo(
    val webpageUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val uploader: String?,
    val qualities: List<QualityOption>,
    val audioQualities: List<AudioOption>
)

enum class DownloadStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

data class DownloadItem(
    val id: String,
    val title: String,
    val quality: String,
    val progress: Int = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val outputPath: String? = null,
    val message: String? = null,
    val sourceUrl: String? = null,
    val selector: String? = null,
    val thumbnailUrl: String? = null,
    val expectedBytes: Long? = null,
    val outputBytes: Long? = null,
    val speedText: String? = null,
    val etaText: String? = null,
    val audioOnly: Boolean = false
)
