package com.milliongoods.overlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppWatcherService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private var lastPackage = ""
    private var lastAttemptAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 120
        }
        Log.i(TAG, "Accessibility connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
        val manualTarget = prefs.getString(MainActivity.KEY_TRY_PACKAGE, null)
        val isManualTry = manualTarget == pkg
        if (isManualTry) {
            prefs.edit().remove(MainActivity.KEY_TRY_PACKAGE).apply()
        } else {
            val selected = prefs.getStringSet(MainActivity.KEY_SELECTED, setOf("com.whatsapp")) ?: emptySet()
            if (!selected.contains(pkg)) return
        }

        val now = System.currentTimeMillis()
        if (busy || (!isManualTry && pkg == lastPackage && now - lastAttemptAt < 5000L)) return
        lastPackage = pkg
        lastAttemptAt = now
        busy = true
        saveResult((if (isManualTry) "TRY: " else "Auto: ") + pkg + " — membuka Recent Apps…")
        handler.postDelayed({ beginMiniWindowAttempt(pkg) }, if (isManualTry) 500 else 350)
    }

    private fun beginMiniWindowAttempt(pkg: String) {
        if (!performGlobalAction(GLOBAL_ACTION_RECENTS)) {
            finishAttempt("Gagal membuka Recent Apps. Semak Accessibility.")
            return
        }
        handler.postDelayed({ locateAppCard(pkg) }, 900)
    }

    private fun locateAppCard(pkg: String) {
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg.substringAfterLast('.') }
        val root = rootInActiveWindow
        if (root == null) {
            finishAttempt("Recent Apps dibuka tetapi paparan tidak dapat dibaca.")
            return
        }
        if (clickMatching(root, ACTION_LABELS)) {
            handler.postDelayed({ finishAttempt("Arahan Small Window dihantar. Semak sama ada aplikasi benar-benar menjadi kecil.") }, 700)
            return
        }
        if (clickMatching(root, listOf(label, pkg))) {
            handler.postDelayed({
                val menuRoot = rootInActiveWindow
                if (menuRoot != null && clickMatching(menuRoot, ACTION_LABELS)) {
                    handler.postDelayed({ finishAttempt("Arahan Small Window dihantar. Semak hasil pada skrin.") }, 700)
                } else {
                    finishAttempt("Kad aplikasi ditemui, tetapi pilihan Small Window tidak dikenal pasti.")
                }
            }, 650)
        } else {
            finishAttempt("Recent Apps terbuka tetapi kad " + label + " tidak dapat dikenal pasti. Susun atur Vivo mungkin berbeza.")
        }
    }

    private fun clickMatching(root: AccessibilityNodeInfo, labels: List<String>): Boolean =
        findAndClick(root, labels.map { it.lowercase() }, 0)

    private fun findAndClick(node: AccessibilityNodeInfo, labels: List<String>, depth: Int): Boolean {
        if (depth > 18) return false
        val text = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
        if (text.isNotBlank() && labels.any { text.contains(it, ignoreCase = true) }) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.isClickable) return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                target = target.parent
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClick(child, labels, depth + 1)) return true
        }
        return false
    }

    private fun finishAttempt(message: String) {
        saveResult(message)
        Log.i(TAG, message)
        busy = false
    }

    private fun saveResult(message: String) {
        getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
            .edit().putString(MainActivity.KEY_LAST_RESULT, message).apply()
    }

    override fun onInterrupt() { busy = false }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }

    companion object {
        private const val TAG = "MilliongoodsAutoMini"
        private val ACTION_LABELS = listOf(
            "small window", "floating window", "mini window",
            "tetingkap kecil", "tetingkap mini", "tetingkap terapung",
            "小窗", "小窗口", "ventana flotante"
        )
    }
}