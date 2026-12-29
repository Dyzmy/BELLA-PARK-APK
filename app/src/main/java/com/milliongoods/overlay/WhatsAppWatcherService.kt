package com.milliongoods.overlay

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

class WhatsAppWatcherService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastAttemptedPackage: String? = null
    private var lastAttemptAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val foregroundPackage = event.packageName?.toString() ?: return
        val now = SystemClock.uptimeMillis()

        if (foregroundPackage == packageName) {
            clearAttemptAfterCooldown(now)
            return
        }

        val targets = getSharedPreferences(
            MainActivity.PREFS_NAME,
            MODE_PRIVATE
        ).getStringSet(MainActivity.KEY_SELECTED, emptySet()).orEmpty()

        if (foregroundPackage !in targets) {
            clearAttemptAfterCooldown(now)
            return
        }

        if (foregroundPackage == lastAttemptedPackage && now - lastAttemptAt < COOLDOWN_MS) {
            return
        }

        // Android ignores launch bounds on devices that do not expose Freeform support.
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)) {
            return
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(foregroundPackage) ?: return
        val metrics = resources.displayMetrics
        val windowWidth = (metrics.widthPixels * 0.84f).toInt()
        val windowHeight = (metrics.heightPixels * 0.68f).toInt()
        val left = (metrics.widthPixels - windowWidth) / 2
        val top = (metrics.heightPixels - windowHeight) / 5
        val bounds = Rect(left, top, left + windowWidth, top + windowHeight)

        lastAttemptedPackage = foregroundPackage
        lastAttemptAt = now

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = ActivityOptions.makeBasic().setLaunchBounds(bounds)

        handler.postDelayed({
            try {
                startActivity(launchIntent, options.toBundle())
            } catch (_: Exception) {
                // Some apps or system builds reject external freeform launches.
            }
        }, LAUNCH_DELAY_MS)
    }

    private fun clearAttemptAfterCooldown(now: Long) {
        if (now - lastAttemptAt >= COOLDOWN_MS) {
            lastAttemptedPackage = null
        }
    }

    override fun onInterrupt() {
        // The service will be rebound by Android when accessibility resumes.
    }

    companion object {
        private const val COOLDOWN_MS = 2500L
        private const val LAUNCH_DELAY_MS = 250L
    }
}
