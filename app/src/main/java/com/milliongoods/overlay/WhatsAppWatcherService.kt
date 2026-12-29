package com.milliongoods.overlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Watches selected apps and asks Vivo's Recent Apps UI to expose its Small Window action.
 * It deliberately never taps the app card/name: doing so can reopen the app full-screen.
 */
class WhatsAppWatcherService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private var lastPackage = ""
    private var lastAttemptAt = 0L
    private var scanAttempt = 0
    private var targetPackage = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
        saveResult("Accessibility aktif — pemantauan berjalan.")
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
        if (busy || (!isManualTry && pkg == lastPackage && now - lastAttemptAt < 7000L)) return

        lastPackage = pkg
        lastAttemptAt = now
        targetPackage = pkg
        scanAttempt = 0
        busy = true
        saveResult((if (isManualTry) "TRY: " else "Auto: ") + pkg + " — membuka Recent Apps…")
        handler.postDelayed({ openRecentApps() }, if (isManualTry) 450 else 350)
    }

    private fun openRecentApps() {
        if (!busy) return
        if (!performGlobalAction(GLOBAL_ACTION_RECENTS)) {
            finishAttempt("Tidak dapat membuka Recent Apps. Pastikan Accessibility masih aktif.")
            return
        }
        scanAttempt = 0
        scheduleScan(450)
    }

    private fun scheduleScan(delay: Long) {
        handler.postDelayed({ scanRecentApps() }, delay)
    }

    private fun scanRecentApps() {
        if (!busy) return
        scanAttempt++
        val root = rootInActiveWindow
        if (root != null && clickMatching(root, ACTION_LABELS)) {
            handler.postDelayed({
                finishAttempt("Arahan Small Window dihantar. Periksa sama ada aplikasi kekal kecil.")
            }, 500)
            return
        }

        // Recent Apps animations and Vivo menus can take longer to become accessible.
        if (scanAttempt < 5) {
            scheduleScan(350L + (scanAttempt * 250L))
        } else {
            val label = try {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(targetPackage, 0)
                ).toString()
            } catch (_: Exception) { targetPackage }
            finishAttempt("Recent Apps dibuka, tetapi butang Small Window untuk $label tidak dipaparkan kepada Accessibility. Tiada kad aplikasi ditekan.")
        }
    }

    private fun clickMatching(root: AccessibilityNodeInfo, labels: List<String>): Boolean =
        findAndClick(root, labels.map { it.lowercase() }, 0)

    private fun findAndClick(node: AccessibilityNodeInfo, labels: List<String>, depth: Int): Boolean {
        if (depth > 20) return false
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
        targetPackage = ""
        handler.removeCallbacksAndMessages(null)
    }

    private fun saveResult(message: String) {
        getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
            .edit().putString(MainActivity.KEY_LAST_RESULT, message).apply()
    }

    override fun onInterrupt() {
        busy = false
        handler.removeCallbacksAndMessages(null)
        saveResult("Accessibility terganggu. Hidupkan semula servis jika pemantauan berhenti.")
    }

    override fun onDestroy() {
        busy = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MilliongoodsAutoMini"
        private val ACTION_LABELS = listOf(
            "small window", "floating window", "mini window",
            "tetingkap kecil", "tetingkap mini", "tetingkap terapung",
            "小窗", "小窗口", "ventana flotante"
        )
    }
}
