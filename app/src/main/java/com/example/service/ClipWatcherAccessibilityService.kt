package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import com.example.data.root.RootClipboardBridge

class ClipWatcherAccessibilityService : AccessibilityService() {

    private var lastUrl: String = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val textBlob = event.text.joinToString(" ")
        val directUrl = RootClipboardBridge.extractFirstUrl(textBlob)
        if (directUrl != null &&
            (RootClipboardBridge.isDirectMediaUrl(directUrl) || RootClipboardBridge.isHlsUrl(directUrl)) &&
            directUrl != lastUrl
        ) {
            dispatchDetectedUrl(directUrl)
            return
        }

        // Also check clipboard only on copy/selection interaction events
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
        ) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = runCatching {
                cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
            }.getOrNull()
            val clipUrl = RootClipboardBridge.extractFirstUrl(clipText)
            if (clipUrl != null && clipUrl != lastUrl) {
                dispatchDetectedUrl(clipUrl)
            }
        }
    }

    override fun onInterrupt() = Unit

    private fun dispatchDetectedUrl(url: String) {
        lastUrl = url
        val intent = Intent(this, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_CLIP_DETECTED
            putExtra(FloatingOverlayService.EXTRA_URL, url)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }
}
