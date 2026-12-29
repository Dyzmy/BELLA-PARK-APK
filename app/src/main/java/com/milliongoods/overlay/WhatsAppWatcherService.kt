package com.milliongoods.overlay

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Launches selected apps through Vivo Smart Sidebar, whose app icons open in Small Window. */
class WhatsAppWatcherService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var busy = false
    private var lastPackage = ""
    private var lastAttemptAt = 0L
    private var targetPackage = ""
    private var targetLabel = ""
    private var edgeAttempt = 0
    private var scanCount = 0
    private var tryReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or AccessibilityEvent.TYPE_VIEW_FOCUSED
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
        if (tryReceiver == null) {
            tryReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    val pkg = intent?.getStringExtra(EXTRA_TRY_PACKAGE).orEmpty()
                    if (pkg.isBlank()) return
                    // Permintaan TRY baharu menggantikan cubaan lama yang mungkin tersangkut.
                    handler.removeCallbacksAndMessages(null)
                    busy = false
                    targetPackage = pkg
                    targetLabel = try {
                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
                    } catch (_: Exception) { pkg.substringAfterLast('.') }
                    edgeAttempt = 0
                    scanCount = 0
                    busy = true
                    lastPackage = pkg
                    lastAttemptAt = System.currentTimeMillis()
                    saveResult("TRY: $targetLabel — buka Smart Sidebar dahulu…")
                    handler.postDelayed({ openSidebarFromRight() }, 250)
                }
            }
            val filter = IntentFilter(ACTION_TRY_FROM_SIDEBAR)
            if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(tryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            else @Suppress("DEPRECATION") registerReceiver(tryReceiver, filter)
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
        if (isManualTry) prefs.edit().remove(MainActivity.KEY_TRY_PACKAGE).apply()
        else {
            val selected = prefs.getStringSet(MainActivity.KEY_SELECTED, setOf("com.whatsapp")) ?: emptySet()
            if (!selected.contains(pkg)) return
        }

        val now = System.currentTimeMillis()
        if (busy || (!isManualTry && pkg == lastPackage && now - lastAttemptAt < 7000L)) return

        lastPackage = pkg
        lastAttemptAt = now
        targetPackage = pkg
        targetLabel = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Exception) { pkg.substringAfterLast('.') }
        edgeAttempt = 0
        busy = true
        saveResult((if (isManualTry) "TRY: " else "Auto: ") + targetLabel + " — membuka Vivo Smart Sidebar…")
        handler.postDelayed({ openSidebarFromRight() }, 450)
    }

    private fun openSidebarFromRight() {
        if (!busy) return
        edgeAttempt = 1
        scanCount = 0
        swipeFromEdge(true)
        handler.postDelayed({ scanSidebar() }, 650)
    }

    private fun openSidebarFromLeft() {
        if (!busy) return
        edgeAttempt = 2
        scanCount = 0
        swipeFromEdge(false)
        handler.postDelayed({ scanSidebar() }, 650)
    }

    private fun swipeFromEdge(fromRight: Boolean) {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels.toFloat()
        val height = metrics.heightPixels.toFloat()
        val y = (height * 0.48f).coerceIn(160f, height - 160f)
        val startX = if (fromRight) width - 2f else 2f
        val endX = if (fromRight) width * 0.68f else width * 0.32f
        val path = Path().apply { moveTo(startX, y); lineTo(endX, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 520)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val accepted = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Log.i(TAG, "Sidebar edge swipe completed; right=$fromRight")
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                Log.w(TAG, "Sidebar edge swipe cancelled; right=$fromRight")
            }
        }, handler)
        if (!accepted) Log.w(TAG, "Sidebar edge swipe was not accepted")
    }

    private fun scanSidebar() {
        if (!busy) return

        // Smart Sidebar kadangkala muncul sebagai accessibility window berasingan,
        // jadi semak semua tetingkap interaktif dan bukan root aktif sahaja.
        val roots = mutableListOf<AccessibilityNodeInfo>()
        val seenWindows = mutableSetOf<Int>()
        rootInActiveWindow?.let { root ->
            roots.add(root)
            seenWindows.add(root.windowId)
        }
        try {
            for (window in windows) {
                val root = window.root ?: continue
                if (seenWindows.add(root.windowId)) roots.add(root)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Tidak dapat membaca semua accessibility windows", e)
        }

        for (root in roots) {
            Log.i(TAG, "Sidebar scan attempt=$edgeAttempt root=" + root.packageName)
            if (findExactAppAndClick(root, targetLabel, targetPackage, 0)) {
                saveResult("Ikon $targetLabel ditekan dalam Smart Sidebar. Menunggu Small Window Vivo…")
                handler.postDelayed({
                    finishAttempt("Arahan klik ikon $targetLabel dihantar. Semak sama ada Vivo memaparkannya sebagai tetingkap kecil.")
                }, 900)
                return
            }
        }

        scanCount++
        if (scanCount < 6) {
            handler.postDelayed({ scanSidebar() }, 300)
            return
        }

        if (edgeAttempt == 1) {
            saveResult("Sidebar kanan belum mengesan ikon $targetLabel; mencuba tepi kiri…")
            openSidebarFromLeft()
        } else {
            finishAttempt("Sidebar telah dicuba tetapi ikon $targetLabel tidak dapat dikesan. Pastikan app ditambah ke Smart Sidebar Vivo.")
        }
    }

    private fun findExactAppAndClick(node: AccessibilityNodeInfo, label: String, pkg: String, depth: Int): Boolean {
        if (depth > 22) return false
        val nodeText = node.text?.toString()?.trim().orEmpty()
        val nodeDesc = node.contentDescription?.toString()?.trim().orEmpty()
        val matches = nodeText.equals(label, true) || nodeDesc.equals(label, true) ||
            nodeText.contains(label, true) || nodeDesc.contains(label, true) ||
            nodeText.equals(pkg, true) || nodeDesc.equals(pkg, true)
        if (matches) {
            var clickable: AccessibilityNodeInfo? = node
            var climb = 0
            while (clickable != null && climb++ < 5) {
                if (clickable.isClickable && clickable.isEnabled) {
                    return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                clickable = clickable.parent
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findExactAppAndClick(child, label, pkg, depth + 1)) return true
        }
        return false
    }

    private fun finishAttempt(message: String) {
        saveResult(message)
        Log.i(TAG, message)
        busy = false
        targetPackage = ""
        targetLabel = ""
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
        tryReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        tryReceiver = null
        busy = false
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MilliongoodsAutoMini"
        const val ACTION_TRY_FROM_SIDEBAR = "com.milliongoods.overlay.TRY_FROM_SIDEBAR"
        const val EXTRA_TRY_PACKAGE = "target_package"
    }
}
