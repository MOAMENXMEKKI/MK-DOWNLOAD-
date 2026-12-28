package com.example.data.root

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.FormatOption
import com.example.data.model.RootProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object RootClipboardBridge {

    const val MODULE_ID = "clipgrab_autodl"
    const val MODULE_DIR = "/data/adb/modules/$MODULE_ID"

    private val URL_PATTERN = Pattern.compile(
        "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
        Pattern.CASE_INSENSITIVE
    )

    private val DIRECT_VIDEO_EXT = setOf("mp4", "webm", "mkv", "mov", "m4v", "avi", "flv", "3gp")
    private val DIRECT_AUDIO_EXT = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav")
    private val KNOWN_SU_PATHS = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su",
        "/data/adb/magisk/su"
    )

    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val matcher = URL_PATTERN.matcher(text.trim())
        return if (matcher.find()) {
            matcher.group(1)?.trimEnd('.', ',', ')', ']', '"', '\'')
        } else {
            null
        }
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        val ext = clean.substringAfterLast('.', "")
        return ext in DIRECT_VIDEO_EXT || ext in DIRECT_AUDIO_EXT
    }

    fun isAudioUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return clean.substringAfterLast('.', "") in DIRECT_AUDIO_EXT
    }

    fun isHlsUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return clean.endsWith(".m3u8")
    }

    fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }

    suspend fun probeRoot(ytDlpPath: String = "/data/local/tmp/yt-dlp"): RootProbeResult =
        withContext(Dispatchers.IO) {
            val deviceModel = listOf(Build.MANUFACTURER, Build.MODEL)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .trim()
            val androidRelease = Build.VERSION.RELEASE ?: ""
            val sdkInt = Build.VERSION.SDK_INT

            val foundSu = KNOWN_SU_PATHS.firstOrNull { path ->
                runCatching { File(path).exists() }.getOrDefault(false)
            }

            val suExecOutput = runShellCommand(
                command = listOf(foundSu ?: "su", "-c", "id"),
                timeoutSeconds = 4
            )
            val isRooted = suExecOutput != null && suExecOutput.contains("uid=0")

            val method = when {
                !isRooted -> ""
                foundSu?.contains("ksu") == true -> "KernelSU"
                foundSu?.contains("/ap/") == true -> "APatch"
                foundSu?.contains("magisk") == true -> "Magisk"
                else -> "su (Root)"
            }

            val cleanYtDlp = ytDlpPath.trim()
            val ytDlpAvailable = if (cleanYtDlp.isNotEmpty()) {
                val localCheck = runCatching {
                    val f = File(cleanYtDlp)
                    f.exists() && f.canExecute()
                }.getOrDefault(false)
                if (localCheck) {
                    true
                } else if (isRooted) {
                    val check = runShellCommand(
                        listOf(foundSu ?: "su", "-c", "[ -x ${shellQuote(cleanYtDlp)} ] && echo OK"),
                        timeoutSeconds = 3
                    )
                    check?.contains("OK") == true
                } else {
                    false
                }
            } else {
                false
            }

            val moduleInstalled = if (isRooted) {
                val check = runShellCommand(
                    listOf(foundSu ?: "su", "-c", "[ -f $MODULE_DIR/service.sh ] && echo OK"),
                    timeoutSeconds = 3
                )
                check?.contains("OK") == true
            } else {
                false
            }

            val details = when {
                isRooted && moduleInstalled && ytDlpAvailable ->
                    "وحدة الروت نشطة مع yt-dlp — التحميل الصامت يعمل تلقائياً في الخلفية"
                isRooted && moduleInstalled ->
                    "وحدة الروت مثبتة وتعمل في الخلفية — أضف yt-dlp لروابط الصفحات الخارجية"
                isRooted && ytDlpAvailable ->
                    "الروت وyt-dlp جاهزان — فعّل الإضافة بالأسفل للعمل التلقائي الكامل"
                isRooted ->
                    "صلاحية su مفعّلة — جاهز للتحميل الصامت وتثبيت وحدة المراقبة"
                else ->
                    "الجهاز غير مروّت — صدّر ملف Magisk ZIP أو استخدم وضع المشاركة الصامتة"
            }

            RootProbeResult(
                isChecking = false,
                isRooted = isRooted,
                rootMethod = method,
                suPath = if (isRooted) (foundSu ?: "su") else "",
                ytDlpAvailable = ytDlpAvailable,
                moduleInstalled = moduleInstalled,
                deviceModel = deviceModel,
                androidRelease = androidRelease,
                sdkInt = sdkInt,
                details = details
            )
        }

    /**
     * Reads primary clipboard text silently in the background via root (`su`) on Android 10–17
     * without requiring app foreground focus. Returns null when unavailable or empty.
     */
    suspend fun readClipboardViaRoot(suPath: String): String? = withContext(Dispatchers.IO) {
        if (suPath.isBlank()) return@withContext null
        // Try `cmd clipboard` first (supported on modern Android / OxygenOS forks)
        val cmdOut = runShellCommand(
            listOf(suPath, "-c", "cmd clipboard get-primary-clip 2>/dev/null || service call clipboard 2 s16 com.android.shell i32 0 2>/dev/null"),
            timeoutSeconds = 2
        ) ?: return@withContext null

        extractFirstUrl(cmdOut)
    }

    /**
     * Installs and starts the silent background root module directly inside
     * /data/adb/modules/clipgrab_autodl when the device has root (`su`).
     */
    suspend fun installRootModuleDirect(
        suPath: String,
        ytDlpPath: String,
        packageName: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (suPath.isBlank()) return@withContext false
        val moduleProp = buildModuleProp()
        val serviceSh = buildServiceScript(ytDlpPath, packageName)

        val cmd = buildString {
            append("mkdir -p $MODULE_DIR && ")
            append("cat << 'CLIPGRAB_PROP' > $MODULE_DIR/module.prop\n")
            append(moduleProp)
            append("\nCLIPGRAB_PROP\n")
            append("cat << 'CLIPGRAB_SVC' > $MODULE_DIR/service.sh\n")
            append(serviceSh)
            append("\nCLIPGRAB_SVC\n")
            append("chmod 0755 $MODULE_DIR/service.sh && ")
            append("pkill -f clipgrab_root_watch 2>/dev/null || true; ")
            append("nohup sh $MODULE_DIR/service.sh >/dev/null 2>&1 & echo OK")
        }
        val out = runShellCommand(listOf(suPath, "-c", cmd), timeoutSeconds = 8)
        out?.contains("OK") == true
    }

    /**
     * Exports a real flashable Magisk / KernelSU / APatch module ZIP into Downloads/ClipGrab.
     */
    suspend fun exportMagiskModuleZip(
        context: Context,
        ytDlpPath: String
    ): String? = withContext(Dispatchers.IO) {
        val fileName = "ClipGrab-Root-AutoDL.zip"
        val moduleBytes = createModuleZipBytes(ytDlpPath, context.packageName)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DOWNLOADS}/ClipGrab"
                    )
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching null
                resolver.openOutputStream(uri)?.use { it.write(moduleBytes) }
                "Downloads/ClipGrab/$fileName"
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "ClipGrab"
                ).apply { mkdirs() }
                val target = File(dir, fileName)
                FileOutputStream(target).use { it.write(moduleBytes) }
                target.absolutePath
            }
        }.getOrNull()
    }

    private fun createModuleZipBytes(ytDlpPath: String, packageName: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addText(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            addText(
                "META-INF/com/google/android/update-binary",
                """#!/sbin/sh
umask 022
ui_print() { echo "${'$'}1"; }
require_new_magisk() { exit 1; }
OUTFD=${'$'}2
ZIPFILE=${'$'}3
MODPATH=/data/adb/modules/$MODULE_ID
mkdir -p "${'$'}MODPATH"
unzip -o "${'$'}ZIPFILE" module.prop service.sh customize.sh -d "${'$'}MODPATH" >&2
chmod 0755 "${'$'}MODPATH/service.sh"
echo "- Installed ClipGrab Silent Root Auto-DL module"
"""
            )
            addText("META-INF/com/google/android/updater-script", "#MAGISK\n")
            addText("module.prop", buildModuleProp())
            addText(
                "customize.sh",
                """ui_print "****************************************"
ui_print "  ClipGrab Silent Root Auto-DL Module   "
ui_print "  OnePlus 12 / Android 17 Ready         "
ui_print "****************************************"
mkdir -p /sdcard/Download/ClipGrab
set_perm "${'$'}MODPATH/service.sh" 0 0 0755
"""
            )
            addText("service.sh", buildServiceScript(ytDlpPath, packageName))
        }
        return baos.toByteArray()
    }

    private fun buildModuleProp(): String = """id=$MODULE_ID
name=ClipGrab Silent Auto-DL
version=v1.0
versionCode=1
author=ClipGrab
description=Silent root clipboard watcher for OnePlus 12 (Android 17). Auto-downloads copied video links in highest quality to Downloads/ClipGrab without opening the app UI.
"""

    fun buildServiceScript(ytDlpPath: String, packageName: String): String {
        val safeYt = ytDlpPath.ifBlank { "/data/local/tmp/yt-dlp" }
        return """#!/system/bin/sh
# clipgrab_root_watch — Silent background clipboard auto-downloader
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 3; done
sleep 6

OUTDIR="/sdcard/Download/ClipGrab"
YTDLP="$safeYt"
PKG="$packageName"
LAST=""
mkdir -p "${'$'}OUTDIR"

while true; do
  RAW="$(cmd clipboard get-primary-clip 2>/dev/null)"
  if [ -z "${'$'}RAW" ]; then
    RAW="$(service call clipboard 2 s16 com.android.shell i32 0 2>/dev/null)"
  fi
  URL="$(echo "${'$'}RAW" | grep -oE 'https?://[^ "'"'"'<>]+' | head -n 1)"
  if [ -n "${'$'}URL" ] && [ "${'$'}URL" != "${'$'}LAST" ]; then
    LAST="${'$'}URL"
    # Forward silently to background service (never launches MainActivity)
    am start-foreground-service \
      -n "${'$'}PKG/com.example.service.FloatingOverlayService" \
      -a "com.example.clipgrab.CLIP_DETECTED" \
      --es "extra_url" "${'$'}URL" >/dev/null 2>&1 || true

    # Fallback direct yt-dlp background download if available
    if [ -x "${'$'}YTDLP" ]; then
      case "${'$'}URL" in
        *.mp4*|*.webm*|*.mkv*|*.m3u8*|*.mp3*|*.m4a*) ;;
        *)
          "${'$'}YTDLP" --no-playlist -f "bv*+ba/b" \
            -o "${'$'}OUTDIR/%(title).80s.%(ext)s" "${'$'}URL" >/dev/null 2>&1 &
          ;;
      esac
    fi
  fi
  sleep 1.2
done
"""
    }

    suspend fun inspectWithYtDlp(
        url: String,
        ytDlpPath: String,
        suPath: String
    ): Pair<String, List<FormatOption>>? = withContext(Dispatchers.IO) {
        if (ytDlpPath.isBlank() || suPath.isBlank()) return@withContext null
        val cmd = "${shellQuote(ytDlpPath)} -J --no-playlist ${shellQuote(url)}"
        val rawJson = runShellCommand(listOf(suPath, "-c", cmd), timeoutSeconds = 25)
            ?: return@withContext null
        runCatching {
            val obj = JSONObject(rawJson)
            val title = obj.optString("title", "").ifBlank { url }
            val formatsArray = obj.optJSONArray("formats") ?: return@withContext null
            val picked = mutableListOf<FormatOption>()
            val seenHeights = mutableSetOf<Int>()

            for (i in 0 until formatsArray.length()) {
                val f = formatsArray.optJSONObject(i) ?: continue
                val ext = f.optString("ext", "mp4")
                val vcodec = f.optString("vcodec", "none")
                val acodec = f.optString("acodec", "none")
                val height = f.optInt("height", 0)
                val size = f.optLong("filesize", f.optLong("filesize_approx", -1L))
                val formatId = f.optString("format_id", "")
                val tbr = f.optDouble("tbr", 0.0)

                if (vcodec != "none" && height >= 480 && height !in seenHeights) {
                    val label = when {
                        height >= 2160 -> "4K UHD"
                        height >= 1440 -> "2K QHD"
                        height >= 1080 -> "1080p HD"
                        else -> "${height}p"
                    }
                    seenHeights.add(height)
                    picked.add(
                        FormatOption(
                            id = "yt_${formatId.ifBlank { height.toString() }}",
                            label = label,
                            extension = ext.uppercase(),
                            resolution = "${height}p",
                            sizeBytes = size,
                            streamUrl = url,
                            isAudioOnly = false,
                            bandwidthBps = (tbr * 1000).toLong(),
                            ytDlpFormatId = if (acodec == "none") "$formatId+bestaudio/best" else formatId
                        )
                    )
                }
            }

            picked.sortByDescending { it.resolution.removeSuffix("p").toIntOrNull() ?: 0 }
            picked.add(
                FormatOption(
                    id = "yt_best_audio",
                    label = "صوت فقط",
                    extension = "M4A",
                    resolution = "Audio",
                    sizeBytes = -1L,
                    streamUrl = url,
                    isAudioOnly = true,
                    ytDlpFormatId = "bestaudio/best"
                )
            )
            title to picked.take(4)
        }.getOrNull()
    }

    suspend fun downloadWithYtDlp(
        url: String,
        formatId: String?,
        outputDir: String,
        ytDlpPath: String,
        suPath: String,
        isAudioOnly: Boolean,
        onLine: (String) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val fmtArg = if (!formatId.isNullOrBlank()) "-f ${shellQuote(formatId)}" else {
            if (isAudioOnly) "-f bestaudio/best" else "-f bv*+ba/b"
        }
        val outputTemplate = "$outputDir/%(title).80s.%(ext)s"
        val cmd = "mkdir -p ${shellQuote(outputDir)} && ${shellQuote(ytDlpPath)} --newline --no-playlist $fmtArg -o ${shellQuote(outputTemplate)} ${shellQuote(url)}"
        runCatching {
            val process = ProcessBuilder(suPath, "-c", cmd)
                .redirectErrorStream(true)
                .start()
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { onLine(it) }
            }
            process.waitFor() == 0
        }.getOrDefault(false)
    }

    private fun runShellCommand(command: List<String>, timeoutSeconds: Long): String? {
        return runCatching {
            val process = ProcessBuilder(command)
                .redirectErrorStream(false)
                .start()
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return null
            }
            if (process.exitValue() == 0) {
                process.inputStream.bufferedReader().readText()
            } else {
                null
            }
        }.getOrNull()
    }
}
