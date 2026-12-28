package com.example.data.download

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.example.data.model.DownloadItem
import com.example.data.model.DownloadStatus
import com.example.data.model.FormatOption
import com.example.data.model.PendingClipLink
import com.example.data.model.RootProbeResult
import com.example.data.root.RootClipboardBridge
import java.util.UUID

class VideoDownloadEngine(private val context: Context) {

    private val downloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val lastBytesSample = mutableMapOf<Long, Pair<Long, Long>>()

    fun enqueueSystemDownload(
        link: PendingClipLink,
        format: FormatOption
    ): DownloadItem {
        val safeBase = sanitizeFilename(link.title.substringBeforeLast('.'))
        val ext = format.extension.lowercase().ifBlank { if (format.isAudioOnly) "mp3" else "mp4" }
        val fileName = "${safeBase}_${format.resolution}.$ext".replace(" ", "_")
        val mime = when (ext) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            else -> "video/mp4"
        }

        return try {
            val request = DownloadManager.Request(Uri.parse(format.streamUrl)).apply {
                setTitle(link.title)
                setDescription("كليب جراب · ${format.label}")
                setMimeType(mime)
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "ClipGrab/$fileName"
                )
            }
            val sysId = downloadManager.enqueue(request)
            DownloadItem(
                id = UUID.randomUUID().toString(),
                systemDownloadId = sysId,
                url = format.streamUrl,
                title = link.title,
                host = link.host,
                qualityLabel = format.label,
                formatExt = ext.uppercase(),
                totalBytes = format.sizeBytes,
                status = DownloadStatus.QUEUED,
                mimeType = mime
            )
        } catch (e: Exception) {
            DownloadItem(
                id = UUID.randomUUID().toString(),
                systemDownloadId = -1L,
                url = format.streamUrl,
                title = link.title,
                host = link.host,
                qualityLabel = format.label,
                formatExt = ext.uppercase(),
                totalBytes = format.sizeBytes,
                status = DownloadStatus.FAILED,
                mimeType = mime,
                errorMessage = e.localizedMessage ?: "تعذر بدء التحميل"
            )
        }
    }

    suspend fun runRootYtDlpDownload(
        item: DownloadItem,
        formatId: String?,
        rootProbe: RootProbeResult,
        ytDlpPath: String,
        onProgress: (DownloadItem) -> Unit
    ) {
        val outputDir = Environment.getExternalStoragePublicDirectory(
            Environment.DIRECTORY_DOWNLOADS
        ).absolutePath + "/ClipGrab"

        var lastProgress = item.copy(status = DownloadStatus.DOWNLOADING)
        onProgress(lastProgress)

        val percentRegex = Regex("(\\d+(?:\\.\\d+)?)%")
        val ok = RootClipboardBridge.downloadWithYtDlp(
            url = item.url,
            formatId = formatId,
            outputDir = outputDir,
            ytDlpPath = ytDlpPath,
            suPath = rootProbe.suPath,
            isAudioOnly = item.formatExt in setOf("MP3", "M4A", "FLAC", "OPUS")
        ) { line ->
            val match = percentRegex.find(line)
            if (match != null) {
                val pct = match.groupValues[1].toFloatOrNull() ?: 0f
                val fakeTotal = if (lastProgress.totalBytes > 0) lastProgress.totalBytes else 100_000L
                val done = (fakeTotal * (pct / 100f)).toLong()
                lastProgress = lastProgress.copy(
                    status = DownloadStatus.DOWNLOADING,
                    totalBytes = fakeTotal,
                    downloadedBytes = done
                )
                onProgress(lastProgress)
            }
        }

        onProgress(
            if (ok) {
                lastProgress.copy(
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = lastProgress.totalBytes.coerceAtLeast(1L),
                    speedBytesPerSec = 0L
                )
            } else {
                lastProgress.copy(
                    status = DownloadStatus.FAILED,
                    speedBytesPerSec = 0L,
                    errorMessage = "فشل الاستخراج عبر yt-dlp — تأكد من تحديث الأداة وصلاحية الرابط"
                )
            }
        )
    }

    fun pollStatuses(items: List<DownloadItem>): Pair<List<DownloadItem>, Boolean> {
        val activeIds = items
            .filter {
                !it.isRootYtDlp && it.systemDownloadId > 0L &&
                    (it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING)
            }
            .map { it.systemDownloadId }

        if (activeIds.isEmpty()) return items to false

        val query = DownloadManager.Query().setFilterById(*activeIds.toLongArray())
        val statusMap = mutableMapOf<Long, DownloadStatus>()
        val bytesMap = mutableMapOf<Long, Long>()
        val totalMap = mutableMapOf<Long, Long>()
        val uriMap = mutableMapOf<Long, String?>()
        val reasonMap = mutableMapOf<Long, String?>()

        runCatching {
            downloadManager.query(query)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val soFarIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val localUriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val sysStatus = cursor.getInt(statusIdx)
                    bytesMap[id] = cursor.getLong(soFarIdx)
                    totalMap[id] = cursor.getLong(totalIdx)
                    uriMap[id] = if (localUriIdx >= 0) cursor.getString(localUriIdx) else null
                    val reason = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else 0

                    statusMap[id] = when (sysStatus) {
                        DownloadManager.STATUS_PENDING -> DownloadStatus.QUEUED
                        DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED -> DownloadStatus.DOWNLOADING
                        DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.COMPLETED
                        DownloadManager.STATUS_FAILED -> {
                            reasonMap[id] = "رمز الخطأ: $reason"
                            DownloadStatus.FAILED
                        }
                        else -> DownloadStatus.QUEUED
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        var changed = false
        val updated = items.map { item ->
            val sysId = item.systemDownloadId
            val newStatus = statusMap[sysId] ?: return@map item
            val newBytes = bytesMap[sysId] ?: item.downloadedBytes
            val newTotal = totalMap[sysId]?.takeIf { it > 0L } ?: item.totalBytes
            val prev = lastBytesSample[sysId]
            val speed = if (prev != null && newStatus == DownloadStatus.DOWNLOADING) {
                val dt = (now - prev.second).coerceAtLeast(1L)
                val db = (newBytes - prev.first).coerceAtLeast(0L)
                (db * 1000L) / dt
            } else {
                0L
            }
            lastBytesSample[sysId] = newBytes to now

            val next = item.copy(
                status = newStatus,
                downloadedBytes = newBytes,
                totalBytes = newTotal,
                speedBytesPerSec = speed,
                localUriString = uriMap[sysId] ?: item.localUriString,
                errorMessage = reasonMap[sysId] ?: item.errorMessage
            )
            if (next != item) changed = true
            next
        }
        return updated to changed
    }

    fun cancel(item: DownloadItem) {
        if (item.systemDownloadId > 0L) {
            runCatching { downloadManager.remove(item.systemDownloadId) }
            lastBytesSample.remove(item.systemDownloadId)
        }
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        val uri = when {
            !item.localUriString.isNullOrBlank() -> Uri.parse(item.localUriString)
            item.systemDownloadId > 0L -> runCatching {
                downloadManager.getUriForDownloadedFile(item.systemDownloadId)
            }.getOrNull()
            else -> null
        } ?: return false

        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_")
            .trim()
            .take(48)
        return cleaned.ifBlank { "ClipGrab_Video" }
    }
}
