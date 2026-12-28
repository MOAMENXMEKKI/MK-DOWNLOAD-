package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class QualityPreset(
    val shortLabel: String,
    val badge: String,
    val targetHeight: Int,
    val isAudioOnly: Boolean = false
) {
    UHD_4K("4K UHD", "2160p", 2160),
    HD_1080("1080p HD", "1080p", 1080),
    HD_720("720p", "720p", 720),
    AUDIO_ONLY("صوت فقط", "MP3", 0, isAudioOnly = true)
}

@Serializable
data class FormatOption(
    val id: String,
    val label: String,
    val extension: String,
    val resolution: String,
    val sizeBytes: Long = -1L,
    val streamUrl: String,
    val isAudioOnly: Boolean = false,
    val bandwidthBps: Long = 0L,
    val ytDlpFormatId: String? = null
)

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Serializable
data class DownloadItem(
    val id: String,
    val systemDownloadId: Long = -1L,
    val url: String,
    val title: String,
    val host: String,
    val qualityLabel: String,
    val formatExt: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val localUriString: String? = null,
    val mimeType: String = "video/mp4",
    val errorMessage: String? = null,
    val isRootYtDlp: Boolean = false
) {
    val progressFraction: Float
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

data class PendingClipLink(
    val url: String,
    val title: String,
    val host: String,
    val isDirectMedia: Boolean = false,
    val isHls: Boolean = false,
    val detectedFormats: List<FormatOption> = emptyList(),
    val selectedFormatId: String? = null,
    val isAnalyzing: Boolean = true,
    val requiresExternalExtractor: Boolean = false,
    val errorHint: String? = null
) {
    val selectedFormat: FormatOption?
        get() = detectedFormats.firstOrNull { it.id == selectedFormatId }
            ?: detectedFormats.firstOrNull()
}

data class RootProbeResult(
    val isChecking: Boolean = true,
    val isRooted: Boolean = false,
    val rootMethod: String = "",
    val suPath: String = "",
    val ytDlpAvailable: Boolean = false,
    val moduleInstalled: Boolean = false,
    val deviceModel: String = "",
    val androidRelease: String = "",
    val sdkInt: Int = 0,
    val details: String = ""
)

@Serializable
data class ClipGrabSettings(
    val autoMaxEnabled: Boolean = true,
    val watcherEnabled: Boolean = true,
    val silentBackgroundMode: Boolean = true,
    val showOverlayOnCopy: Boolean = true,
    val defaultQuality: QualityPreset = QualityPreset.UHD_4K,
    val ytDlpPath: String = "/data/local/tmp/yt-dlp"
)
