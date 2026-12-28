package com.example.data.network

import android.net.Uri
import com.example.data.model.FormatOption
import com.example.data.model.PendingClipLink
import com.example.data.model.QualityPreset
import com.example.data.model.RootProbeResult
import com.example.data.root.RootClipboardBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.regex.Pattern

object LinkInspector {

    private val TITLE_PATTERN = Pattern.compile(
        "<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val HTML_TITLE_PATTERN = Pattern.compile(
        "<title[^>]*>([^<]+)</title>",
        Pattern.CASE_INSENSITIVE
    )
    private val OG_VIDEO_PATTERN = Pattern.compile(
        "<meta[^>]+property=[\"']og:video(?::url)?[\"'][^>]+content=[\"']([^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val RESOLUTION_PATTERN = Pattern.compile("RESOLUTION=(\\d+)x(\\d+)")
    private val BANDWIDTH_PATTERN = Pattern.compile("BANDWIDTH=(\\d+)")

    suspend fun inspectUrl(
        rawUrl: String,
        rootProbe: RootProbeResult,
        ytDlpPath: String,
        preferredQuality: QualityPreset
    ): PendingClipLink = withContext(Dispatchers.IO) {
        val url = RootClipboardBridge.extractFirstUrl(rawUrl) ?: rawUrl.trim()
        val host = formatHost(url)
        val fallbackTitle = deriveFileName(url, null)

        // 1. Direct media URL (.mp4, .webm, .mkv, .mp3, ...)
        if (RootClipboardBridge.isDirectMediaUrl(url)) {
            val probe = probeHttpHeaders(url)
            val isAudio = RootClipboardBridge.isAudioUrl(url) ||
                probe.contentType.startsWith("audio/")
            val ext = resolveExtension(url, probe.contentType, isAudio)
            val title = probe.fileName ?: fallbackTitle

            val formats = if (isAudio) {
                listOf(
                    FormatOption(
                        id = "direct_audio",
                        label = "صوت أصلي",
                        extension = ext.uppercase(),
                        resolution = "Audio",
                        sizeBytes = probe.contentLength,
                        streamUrl = url,
                        isAudioOnly = true
                    )
                )
            } else {
                listOf(
                    FormatOption(
                        id = "direct_max",
                        label = "4K / الأصلية",
                        extension = ext.uppercase(),
                        resolution = "Original",
                        sizeBytes = probe.contentLength,
                        streamUrl = url
                    ),
                    FormatOption(
                        id = "direct_mp4",
                        label = "MP4 مباشر",
                        extension = "MP4",
                        resolution = "Direct",
                        sizeBytes = probe.contentLength,
                        streamUrl = url
                    )
                )
            }

            return@withContext PendingClipLink(
                url = url,
                title = title,
                host = host,
                isDirectMedia = true,
                detectedFormats = formats,
                selectedFormatId = formats.first().id,
                isAnalyzing = false
            )
        }

        // 2. HLS master playlist (.m3u8)
        if (RootClipboardBridge.isHlsUrl(url)) {
            val variants = parseHlsVariants(url)
            val picked = variants.ifEmpty {
                listOf(
                    FormatOption(
                        id = "hls_auto",
                        label = "أعلى جودة",
                        extension = "M3U8",
                        resolution = "Auto",
                        streamUrl = url
                    )
                )
            }
            val selectedId = selectBestFormat(picked, preferredQuality)?.id
            return@withContext PendingClipLink(
                url = url,
                title = fallbackTitle,
                host = host,
                isDirectMedia = true,
                isHls = true,
                detectedFormats = picked,
                selectedFormatId = selectedId,
                isAnalyzing = false
            )
        }

        // 3. Root + yt-dlp inspection for non-direct web video pages
        if (rootProbe.isRooted && rootProbe.ytDlpAvailable) {
            val ytResult = RootClipboardBridge.inspectWithYtDlp(url, ytDlpPath, rootProbe.suPath)
            if (ytResult != null && ytResult.second.isNotEmpty()) {
                val (title, formats) = ytResult
                val selectedId = selectBestFormat(formats, preferredQuality)?.id
                return@withContext PendingClipLink(
                    url = url,
                    title = title,
                    host = host,
                    isDirectMedia = false,
                    detectedFormats = formats,
                    selectedFormatId = selectedId,
                    isAnalyzing = false
                )
            }
        }

        // 4. Lightweight HTML metadata / og:video probe
        val htmlInfo = probeHtmlMeta(url)
        if (!htmlInfo.ogVideoUrl.isNullOrBlank()) {
            val videoProbe = probeHttpHeaders(htmlInfo.ogVideoUrl)
            val ext = resolveExtension(htmlInfo.ogVideoUrl, videoProbe.contentType, false)
            val formats = listOf(
                FormatOption(
                    id = "og_max",
                    label = "أعلى جودة متاحة",
                    extension = ext.uppercase(),
                    resolution = "HD",
                    sizeBytes = videoProbe.contentLength,
                    streamUrl = htmlInfo.ogVideoUrl
                )
            )
            return@withContext PendingClipLink(
                url = url,
                title = htmlInfo.title ?: fallbackTitle,
                host = host,
                isDirectMedia = true,
                detectedFormats = formats,
                selectedFormatId = formats.first().id,
                isAnalyzing = false
            )
        }

        // 5. General web link requiring direct URL or yt-dlp in root mode
        val placeholderFormats = listOf(
            FormatOption(
                id = "preset_4k",
                label = "4K UHD",
                extension = "MP4",
                resolution = "2160p",
                streamUrl = url
            ),
            FormatOption(
                id = "preset_1080",
                label = "1080p HD",
                extension = "MP4",
                resolution = "1080p",
                streamUrl = url
            ),
            FormatOption(
                id = "preset_720",
                label = "720p",
                extension = "MP4",
                resolution = "720p",
                streamUrl = url
            ),
            FormatOption(
                id = "preset_audio",
                label = "صوت فقط",
                extension = "MP3",
                resolution = "Audio",
                streamUrl = url,
                isAudioOnly = true
            )
        )
        val selectedId = selectBestFormat(placeholderFormats, preferredQuality)?.id

        PendingClipLink(
            url = url,
            title = htmlInfo.title ?: fallbackTitle,
            host = host,
            isDirectMedia = false,
            detectedFormats = placeholderFormats,
            selectedFormatId = selectedId,
            isAnalyzing = false,
            requiresExternalExtractor = true,
            errorHint = if (rootProbe.isRooted) {
                "فعّل yt-dlp في الإعدادات لاستخراج صيغ هذا الرابط الخارجي، أو استخدم رابط فيديو مباشر (.mp4 / .m3u8)."
            } else {
                "هذا رابط صفحة خارجية. يعمل التحميل المباشر فوراً مع روابط الفيديو المباشرة (.mp4 / .m3u8) أو مع yt-dlp بوضع الروت."
            }
        )
    }

    private fun selectBestFormat(
        formats: List<FormatOption>,
        preferred: QualityPreset
    ): FormatOption? {
        if (formats.isEmpty()) return null
        if (preferred.isAudioOnly) {
            return formats.firstOrNull { it.isAudioOnly } ?: formats.first()
        }
        val videoFormats = formats.filterNot { it.isAudioOnly }
        if (videoFormats.isEmpty()) return formats.first()
        return videoFormats.minByOrNull { f ->
            val h = f.resolution.removeSuffix("p").toIntOrNull() ?: 1080
            kotlin.math.abs(h - preferred.targetHeight)
        } ?: videoFormats.first()
    }

    private data class HttpProbe(
        val contentType: String = "",
        val contentLength: Long = -1L,
        val fileName: String? = null
    )

    private fun probeHttpHeaders(urlString: String): HttpProbe {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ClipGrab/1.0 (Android)")
            }
            conn.connect()
            val cType = conn.contentType.orEmpty().substringBefore(';').lowercase()
            val cLen = conn.contentLengthLong
            val disp = conn.getHeaderField("Content-Disposition")
            val name = parseDispositionFilename(disp)
            conn.disconnect()
            HttpProbe(cType, cLen, name)
        }.getOrDefault(HttpProbe())
    }

    private data class HtmlMeta(
        val title: String? = null,
        val ogVideoUrl: String? = null
    )

    private fun probeHtmlMeta(urlString: String): HtmlMeta {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 16) ClipGrab/1.0")
            }
            val type = conn.contentType.orEmpty().lowercase()
            if (!type.contains("text/html")) {
                conn.disconnect()
                return HtmlMeta()
            }
            val body = conn.inputStream.bufferedReader().use { reader ->
                val buf = CharArray(32_768)
                val read = reader.read(buf)
                if (read > 0) String(buf, 0, read) else ""
            }
            conn.disconnect()
            val ogTitle = TITLE_PATTERN.matcher(body).let { if (it.find()) it.group(1) else null }
            val htmlTitle = HTML_TITLE_PATTERN.matcher(body).let { if (it.find()) it.group(1) else null }
            val ogVideo = OG_VIDEO_PATTERN.matcher(body).let { if (it.find()) it.group(1) else null }
            HtmlMeta(
                title = (ogTitle ?: htmlTitle)?.trim()?.take(90),
                ogVideoUrl = ogVideo?.takeIf { it.startsWith("http") }
            )
        }.getOrDefault(HtmlMeta())
    }

    private fun parseHlsVariants(masterUrl: String): List<FormatOption> {
        return runCatching {
            val conn = (URL(masterUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 6000
                instanceFollowRedirects = true
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val lines = text.lines()
            val variants = mutableListOf<FormatOption>()
            val seenRes = mutableSetOf<Int>()
            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val resMatcher = RESOLUTION_PATTERN.matcher(line)
                    val bwMatcher = BANDWIDTH_PATTERN.matcher(line)
                    val height = if (resMatcher.find()) resMatcher.group(2)?.toIntOrNull() ?: 0 else 0
                    val bw = if (bwMatcher.find()) bwMatcher.group(1)?.toLongOrNull() ?: 0L else 0L
                    val nextUrlLine = lines.getOrNull(i + 1)?.trim().orEmpty()
                    if (nextUrlLine.isNotEmpty() && !nextUrlLine.startsWith("#") && height !in seenRes) {
                        val resolvedUrl = runCatching {
                            URL(URL(masterUrl), nextUrlLine).toString()
                        }.getOrDefault(masterUrl)
                        seenRes.add(height)
                        val label = when {
                            height >= 2160 -> "4K UHD"
                            height >= 1440 -> "2K QHD"
                            height >= 1080 -> "1080p HD"
                            height > 0 -> "${height}p"
                            else -> "Auto"
                        }
                        variants.add(
                            FormatOption(
                                id = "hls_${height}_${bw}",
                                label = label,
                                extension = "M3U8",
                                resolution = if (height > 0) "${height}p" else "Auto",
                                streamUrl = resolvedUrl,
                                bandwidthBps = bw
                            )
                        )
                    }
                }
            }
            variants.sortedByDescending { it.resolution.removeSuffix("p").toIntOrNull() ?: 0 }.take(4)
        }.getOrDefault(emptyList())
    }

    private fun parseDispositionFilename(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val matcher = Pattern.compile("filename\\*?=(?:UTF-8'')?\"?([^\";]+)\"?")
            .matcher(header)
        return if (matcher.find()) matcher.group(1)?.trim() else null
    }

    private fun resolveExtension(url: String, contentType: String, isAudio: Boolean): String {
        val urlExt = url.substringBefore('?').substringBefore('#')
            .substringAfterLast('.', "").lowercase()
        if (urlExt.length in 2..4 && urlExt.all { it.isLetterOrDigit() }) return urlExt
        return when {
            contentType.contains("webm") -> "webm"
            contentType.contains("matroska") -> "mkv"
            contentType.contains("mpeg") && isAudio -> "mp3"
            contentType.contains("mp4") && isAudio -> "m4a"
            isAudio -> "mp3"
            else -> "mp4"
        }
    }

    fun formatHost(url: String): String {
        return runCatching {
            Uri.parse(url).host?.removePrefix("www.").orEmpty().ifBlank { "رابط ويب" }
        }.getOrDefault("رابط ويب")
    }

    fun deriveFileName(url: String, preferredExt: String?): String {
        val segment = runCatching {
            Uri.parse(url).lastPathSegment
        }.getOrNull().orEmpty()
        val cleaned = segment
            .substringBefore('?')
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
        return when {
            cleaned.length >= 4 -> cleaned.take(64)
            !preferredExt.isNullOrBlank() -> "ClipGrab_${System.currentTimeMillis() / 1000}.${preferredExt.lowercase()}"
            else -> "فيديو جديد"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "غير معروف"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return "${formatBytes(bytesPerSec)}/s"
    }
}
