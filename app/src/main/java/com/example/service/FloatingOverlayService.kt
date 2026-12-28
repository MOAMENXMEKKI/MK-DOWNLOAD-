package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.download.VideoDownloadEngine
import com.example.data.model.DownloadItem
import com.example.data.model.DownloadStatus
import com.example.data.network.LinkInspector
import com.example.data.repository.ClipGrabStore
import com.example.data.root.RootClipboardBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class FloatingOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: ClipGrabStore
    private lateinit var downloadEngine: VideoDownloadEngine
    private var clipboardManager: ClipboardManager? = null
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var rootWatchJob: Job? = null
    private var lastHandledUrl: String = ""

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val text = runCatching {
            clipboardManager?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull()
        handleDetectedText(text)
    }

    override fun onCreate() {
        super.onCreate()
        store = ClipGrabStore(applicationContext)
        downloadEngine = VideoDownloadEngine(applicationContext)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildWatcherNotification("يعمل بصمت في الخلفية عبر الروت"))
        runCatching {
            clipboardManager?.addPrimaryClipChangedListener(clipListener)
        }
        startRootClipboardLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                rootWatchJob?.cancel()
                removeOverlay()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CLIP_DETECTED -> {
                handleDetectedText(intent.getStringExtra(EXTRA_URL))
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        rootWatchJob?.cancel()
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipListener) }
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Continuously polls clipboard silently via `su` when the device is rooted,
     * bypassing Android 10–17 background clipboard restrictions without opening any UI.
     */
    private fun startRootClipboardLoop() {
        rootWatchJob?.cancel()
        rootWatchJob = scope.launch(Dispatchers.IO) {
            val initialSettings = store.settingsFlow.first()
            val probe = RootClipboardBridge.probeRoot(initialSettings.ytDlpPath)
            if (!probe.isRooted || probe.suPath.isBlank()) return@launch

            while (isActive) {
                val url = RootClipboardBridge.readClipboardViaRoot(probe.suPath)
                if (!url.isNullOrBlank() && url != lastHandledUrl) {
                    launch(Dispatchers.Main.immediate) {
                        handleDetectedText(url)
                    }
                }
                delay(1200L)
            }
        }
    }

    private fun handleDetectedText(raw: String?) {
        val url = RootClipboardBridge.extractFirstUrl(raw) ?: return
        if (url == lastHandledUrl) return
        lastHandledUrl = url

        scope.launch {
            val settings = store.settingsFlow.first()
            store.setLastProcessedUrl(url)

            val rootProbe = RootClipboardBridge.probeRoot(settings.ytDlpPath)
            val inspected = LinkInspector.inspectUrl(
                rawUrl = url,
                rootProbe = rootProbe,
                ytDlpPath = settings.ytDlpPath,
                preferredQuality = settings.defaultQuality
            )
            val bestFormat = inspected.selectedFormat

            // Silent root / background direct download — NEVER launches MainActivity
            if (inspected.isDirectMedia && bestFormat != null) {
                val created = downloadEngine.enqueueSystemDownload(inspected, bestFormat)
                val existing = store.downloadsFlow.first()
                store.saveDownloads(listOf(created) + existing)
                val msg = "جاري التحميل بأعلى جودة · ${bestFormat.label}"
                showSilentFeedback(inspected.host, msg, settings.showOverlayOnCopy)
                return@launch
            }

            // Root yt-dlp silent extraction for external video pages
            if (rootProbe.isRooted && rootProbe.ytDlpAvailable && bestFormat != null) {
                val item = DownloadItem(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    title = inspected.title,
                    host = inspected.host,
                    qualityLabel = bestFormat.label,
                    formatExt = bestFormat.extension,
                    totalBytes = bestFormat.sizeBytes,
                    status = DownloadStatus.QUEUED,
                    isRootYtDlp = true
                )
                val existing = store.downloadsFlow.first()
                store.saveDownloads(listOf(item) + existing)
                showSilentFeedback(inspected.host, "بدأ التحميل بالروت عبر yt-dlp", settings.showOverlayOnCopy)

                launch(Dispatchers.IO) {
                    downloadEngine.runRootYtDlpDownload(
                        item = item,
                        formatId = bestFormat.ytDlpFormatId,
                        rootProbe = rootProbe,
                        ytDlpPath = settings.ytDlpPath
                    ) { updatedItem ->
                        scope.launch {
                            val list = store.downloadsFlow.first()
                            store.saveDownloads(list.map { if (it.id == updatedItem.id) updatedItem else it })
                            if (updatedItem.status == DownloadStatus.COMPLETED) {
                                notifySilentStatus("اكتمل التحميل", updatedItem.title)
                            }
                        }
                    }
                }
                return@launch
            }

            // Honest silent status if external link needs yt-dlp installed
            showSilentFeedback(
                inspected.host,
                "رابط خارجي — ثبّت yt-dlp في إعدادات الروت للتحميل التلقائي",
                settings.showOverlayOnCopy
            )
        }
    }

    private fun showSilentFeedback(host: String, message: String, allowPill: Boolean) {
        notifySilentStatus(host, message)
        if (allowPill && Settings.canDrawOverlays(this)) {
            showTinyStatusPill(message)
        }
    }

    /**
     * Tiny non-intrusive status pill toast at top of screen. Never covers apps and never opens MainActivity.
     */
    private fun showTinyStatusPill(message: String) {
        removeOverlay()
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(99).toFloat()
                setColor(Color.parseColor("#EC121C18"))
                setStroke(dp(1), Color.parseColor("#38E29D"))
            }
            elevation = dp(8).toFloat()
        }

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#38E29D"))
            }
        }
        val label = TextView(this).apply {
            text = message
            setTextColor(Color.parseColor("#F0F6F3"))
            textSize = 13f
            maxLines = 1
            paint.isFakeBoldText = true
            setPadding(dp(8), 0, 0, 0)
        }

        pill.addView(dot, LinearLayout.LayoutParams(dp(8), dp(8)))
        pill.addView(label)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }

        runCatching {
            wm.addView(pill, params)
            overlayView = pill
            pill.postDelayed({ removeOverlay() }, 2800L)
        }
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager?.removeView(view) }
        overlayView = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildWatcherNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notification_watcher_title))
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.overlay_close), stopIntent)
            .build()
    }

    private fun notifySilentStatus(title: String, body: String) {
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(ALERT_NOTIFICATION_ID, notif)
    }

    companion object {
        const val CHANNEL_ID = "clipgrab_watcher_channel"
        const val NOTIFICATION_ID = 4101
        const val ALERT_NOTIFICATION_ID = 4102
        const val ACTION_STOP = "com.example.clipgrab.STOP_WATCHER"
        const val ACTION_CLIP_DETECTED = "com.example.clipgrab.CLIP_DETECTED"
        const val EXTRA_URL = "extra_url"
    }
}
