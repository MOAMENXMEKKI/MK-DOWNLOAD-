package com.example.ui.viewmodel

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.VideoDownloadEngine
import com.example.data.model.ClipGrabSettings
import com.example.data.model.DownloadItem
import com.example.data.model.DownloadStatus
import com.example.data.model.PendingClipLink
import com.example.data.model.QualityPreset
import com.example.data.model.RootProbeResult
import com.example.data.network.LinkInspector
import com.example.data.repository.ClipGrabStore
import com.example.data.root.RootClipboardBridge
import com.example.service.FloatingOverlayService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class DownloadFilter { ALL, ACTIVE, COMPLETED, FAILED }

data class ClipGrabUiState(
    val settings: ClipGrabSettings = ClipGrabSettings(),
    val rootProbe: RootProbeResult = RootProbeResult(),
    val pendingLink: PendingClipLink? = null,
    val urlInput: String = "",
    val downloads: List<DownloadItem> = emptyList(),
    val activeFilter: DownloadFilter = DownloadFilter.ALL,
    val overlayGranted: Boolean = false,
    val lastAutoCheckedClip: String = "",
    val isInstallingModule: Boolean = false,
    val isExportingModule: Boolean = false
) {
    val activeCount: Int
        get() = downloads.count {
            it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
        }

    val filteredDownloads: List<DownloadItem>
        get() = when (activeFilter) {
            DownloadFilter.ALL -> downloads
            DownloadFilter.ACTIVE -> downloads.filter {
                it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
            }
            DownloadFilter.COMPLETED -> downloads.filter { it.status == DownloadStatus.COMPLETED }
            DownloadFilter.FAILED -> downloads.filter {
                it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED
            }
        }
}

class ClipGrabViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val store = ClipGrabStore(context)
    private val downloadEngine = VideoDownloadEngine(context)

    private val _uiState = MutableStateFlow(ClipGrabUiState())
    val uiState: StateFlow<ClipGrabUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            store.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
        viewModelScope.launch {
            store.downloadsFlow.collect { list ->
                _uiState.update { it.copy(downloads = list) }
            }
        }
        viewModelScope.launch {
            val s = store.settingsFlow.first()
            if (s.watcherEnabled) {
                startWatcherServiceQuietly()
            }
        }
        refreshOverlayPermission()
        recheckRoot()
        startProgressPollingLoop()
    }

    fun refreshOverlayPermission() {
        val granted = Settings.canDrawOverlays(context)
        _uiState.update { it.copy(overlayGranted = granted) }
    }

    fun recheckRoot() {
        viewModelScope.launch {
            _uiState.update { it.copy(rootProbe = it.rootProbe.copy(isChecking = true)) }
            val path = store.settingsFlow.first().ytDlpPath
            val result = RootClipboardBridge.probeRoot(path)
            _uiState.update { it.copy(rootProbe = result) }
        }
    }

    fun installRootModuleNow() {
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.rootProbe.isRooted) {
                emitMessage("الجهاز غير مروّت حالياً — استخدم زر تصدير ملف Magisk ZIP")
                return@launch
            }
            _uiState.update { it.copy(isInstallingModule = true) }
            val ok = RootClipboardBridge.installRootModuleDirect(
                suPath = state.rootProbe.suPath,
                ytDlpPath = state.settings.ytDlpPath,
                packageName = context.packageName
            )
            _uiState.update { it.copy(isInstallingModule = false) }
            if (ok) {
                startWatcherServiceQuietly()
                emitMessage("تم تثبيت وتشغيل وحدة الروت الصامتة بنجاح!")
                recheckRoot()
            } else {
                emitMessage("تعذر التثبيت المباشر — صدّر ملف ZIP وثبّته من Magisk/KernelSU")
            }
        }
    }

    fun exportMagiskModuleZip() {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingModule = true) }
            val savedPath = RootClipboardBridge.exportMagiskModuleZip(
                context = context,
                ytDlpPath = _uiState.value.settings.ytDlpPath
            )
            _uiState.update { it.copy(isExportingModule = false) }
            emitMessage(
                if (savedPath != null) "تم تصدير وحدة الروت إلى: $savedPath"
                else "تعذر حفظ ملف الوحدة"
            )
        }
    }

    fun onUrlInputChange(text: String) {
        _uiState.update { it.copy(urlInput = text) }
    }

    fun checkClipboardOnResume() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = runCatching {
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()
        val url = RootClipboardBridge.extractFirstUrl(raw) ?: return
        if (url != _uiState.value.lastAutoCheckedClip &&
            _uiState.value.pendingLink?.url != url
        ) {
            _uiState.update { it.copy(lastAutoCheckedClip = url) }
            if (RootClipboardBridge.isDirectMediaUrl(url) || RootClipboardBridge.isHlsUrl(url)) {
                analyzeUrl(url, triggerAutoDownload = true)
            }
        }
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = runCatching {
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()
        val url = RootClipboardBridge.extractFirstUrl(raw)
        if (url == null) {
            emitMessage("لا يوجد رابط في الحافظة حالياً")
            return
        }
        _uiState.update { it.copy(urlInput = url, lastAutoCheckedClip = url) }
        analyzeUrl(url, triggerAutoDownload = true)
    }

    fun analyzeUrl(rawInput: String, triggerAutoDownload: Boolean = false) {
        val url = RootClipboardBridge.extractFirstUrl(rawInput)
        if (url == null) {
            emitMessage("أدخل رابط http أو https صحيحاً")
            return
        }

        _uiState.update {
            it.copy(
                urlInput = url,
                pendingLink = PendingClipLink(
                    url = url,
                    title = LinkInspector.deriveFileName(url, null),
                    host = LinkInspector.formatHost(url),
                    isAnalyzing = true
                )
            )
        }

        viewModelScope.launch {
            val state = _uiState.value
            val inspected = LinkInspector.inspectUrl(
                rawUrl = url,
                rootProbe = state.rootProbe,
                ytDlpPath = state.settings.ytDlpPath,
                preferredQuality = state.settings.defaultQuality
            )
            _uiState.update { it.copy(pendingLink = inspected) }
            store.setLastProcessedUrl(url)

            if (triggerAutoDownload &&
                state.settings.autoMaxEnabled &&
                !inspected.requiresExternalExtractor &&
                inspected.selectedFormat != null
            ) {
                startPendingDownload()
            }
        }
    }

    fun selectFormat(formatId: String) {
        _uiState.update { state ->
            val current = state.pendingLink ?: return@update state
            state.copy(pendingLink = current.copy(selectedFormatId = formatId))
        }
    }

    fun dismissPendingLink() {
        _uiState.update { it.copy(pendingLink = null) }
    }

    fun startPendingDownload() {
        val state = _uiState.value
        val link = state.pendingLink ?: return
        val format = link.selectedFormat ?: return

        if (!link.isDirectMedia && state.rootProbe.isRooted && state.rootProbe.ytDlpAvailable) {
            val item = DownloadItem(
                id = UUID.randomUUID().toString(),
                url = link.url,
                title = link.title,
                host = link.host,
                qualityLabel = format.label,
                formatExt = format.extension,
                totalBytes = format.sizeBytes,
                status = DownloadStatus.QUEUED,
                isRootYtDlp = true
            )
            val updated = listOf(item) + state.downloads
            _uiState.update { it.copy(downloads = updated, pendingLink = null, urlInput = "") }
            emitMessage("بدأ الاستخراج بالروت عبر yt-dlp بجودة ${format.label}")

            viewModelScope.launch {
                store.saveDownloads(updated)
                downloadEngine.runRootYtDlpDownload(
                    item = item,
                    formatId = format.ytDlpFormatId,
                    rootProbe = state.rootProbe,
                    ytDlpPath = state.settings.ytDlpPath
                ) { next ->
                    _uiState.update { st ->
                        val nextList = st.downloads.map { if (it.id == next.id) next else it }
                        st.copy(downloads = nextList)
                    }
                }
                store.saveDownloads(_uiState.value.downloads)
            }
            return
        }

        if (link.requiresExternalExtractor) {
            emitMessage(
                link.errorHint
                    ?: "أضف رابط فيديو مباشر (.mp4 / .m3u8) أو ثبّت yt-dlp بوضع الروت"
            )
            return
        }

        val created = downloadEngine.enqueueSystemDownload(link, format)
        val updated = listOf(created) + state.downloads
        _uiState.update { it.copy(downloads = updated, pendingLink = null, urlInput = "") }
        viewModelScope.launch { store.saveDownloads(updated) }
        emitMessage(
            if (created.status == DownloadStatus.FAILED) {
                created.errorMessage ?: "تعذر بدء التحميل"
            } else {
                "بدأ تحميل ${format.label} بصمت إلى Downloads/ClipGrab"
            }
        )
    }

    fun setFilter(filter: DownloadFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun toggleAutoMax(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(autoMaxEnabled = enabled) }
            emitMessage(
                if (enabled) "تم تفعيل التحميل التلقائي الصامت بأعلى جودة"
                else "ستظهر نافذة اختيار الجودة داخل التطبيق"
            )
        }
    }

    fun toggleOverlayOnCopy(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(showOverlayOnCopy = enabled) }
        }
    }

    fun setDefaultQuality(quality: QualityPreset) {
        viewModelScope.launch {
            store.updateSettings { it.copy(defaultQuality = quality) }
        }
    }

    fun updateYtDlpPath(path: String) {
        viewModelScope.launch {
            store.updateSettings { it.copy(ytDlpPath = path.trim()) }
            recheckRoot()
        }
    }

    fun toggleWatcherService(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(watcherEnabled = enabled) }
            if (enabled) {
                startWatcherServiceQuietly()
                emitMessage("تم تشغيل المراقب الصامت بالروت في الخلفية")
            } else {
                val intent = Intent(context, FloatingOverlayService::class.java).apply {
                    action = FloatingOverlayService.ACTION_STOP
                }
                runCatching { context.startService(intent) }
                emitMessage("تم إيقاف مراقب الخلفية")
            }
        }
    }

    private fun startWatcherServiceQuietly() {
        val intent = Intent(context, FloatingOverlayService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    fun openDownload(item: DownloadItem) {
        if (!downloadEngine.openDownloadedFile(item)) {
            emitMessage("الملف غير متاح للفتح أو تم نقله")
        }
    }

    fun cancelDownload(item: DownloadItem) {
        downloadEngine.cancel(item)
        val updated = _uiState.value.downloads.map {
            if (it.id == item.id) it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L)
            else it
        }
        _uiState.update { it.copy(downloads = updated) }
        viewModelScope.launch { store.saveDownloads(updated) }
    }

    fun retryDownload(item: DownloadItem) {
        analyzeUrl(item.url, triggerAutoDownload = true)
    }

    fun deleteDownload(item: DownloadItem) {
        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
            downloadEngine.cancel(item)
        }
        val updated = _uiState.value.downloads.filterNot { it.id == item.id }
        _uiState.update { it.copy(downloads = updated) }
        viewModelScope.launch { store.saveDownloads(updated) }
    }

    fun clearCompleted() {
        val updated = _uiState.value.downloads.filterNot { it.status == DownloadStatus.COMPLETED }
        _uiState.update { it.copy(downloads = updated) }
        viewModelScope.launch { store.saveDownloads(updated) }
        emitMessage("تم تنظيف العناصر المكتملة")
    }

    private fun startProgressPollingLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(850L)
                val current = _uiState.value.downloads
                val (polled, changed) = downloadEngine.pollStatuses(current)
                if (changed) {
                    _uiState.update { it.copy(downloads = polled) }
                    store.saveDownloads(polled)
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(message) }
    }
}
