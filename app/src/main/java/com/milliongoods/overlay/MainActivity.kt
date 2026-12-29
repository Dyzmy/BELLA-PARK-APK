package com.milliongoods.overlay

import android.app.Activity
import android.content.Intent
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var appList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF10141D.toInt())
        }
        fun label(value: String, size: Float = 16f) = TextView(this).apply {
            text = value; textSize = size; setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 9, 0, 9)
        }
        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply { text = value; minHeight = 48; setOnClickListener { action() } })
        }
        root.addView(label("MILLIONGOODS", 25f))
        root.addView(label("AUTO VIVO MINI WINDOW", 17f))
        root.addView(label("Tandakan aplikasi untuk auto-mini-window. Tekan TRY untuk menguji aplikasi itu sekarang."))
        button("AKTIFKAN ACCESSIBILITY") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        accessibilityStatus = label("", 15f)
        root.addView(accessibilityStatus)
        status = label("", 13f)
        root.addView(status)
        button("SEMAK STATUS") { refreshStatus() }
        appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(appList)
        setContentView(ScrollView(this).apply { addView(root) })
        renderApps()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun isWatcherAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, WhatsAppWatcherService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { entry ->
            ComponentName.unflattenFromString(entry.trim()) == expected
        }
    }

    private fun refreshStatus() {
        val enabled = isWatcherAccessibilityEnabled()
        accessibilityStatus.text = if (enabled) {
            "● ACCESSIBILITY AKTIF"
        } else {
            "● ACCESSIBILITY TIDAK AKTIF"
        }
        accessibilityStatus.setTextColor(
            if (enabled) 0xFF32D583.toInt() else 0xFFFF5C5C.toInt()
        )
        status.text = "Status: " + (prefs.getString(KEY_LAST_RESULT, "Belum ada percubaan") ?: "Belum ada percubaan")
    }

    private fun renderApps() {
        appList.removeAllViews()
        appList.addView(TextView(this).apply {
            text = "APLIKASI DIPANTAU"; textSize = 15f
            setTextColor(0xFFFFB74D.toInt()); setPadding(0, 14, 0, 8)
        })
        val selected = prefs.getStringSet(KEY_SELECTED, setOf("com.whatsapp"))?.toMutableSet() ?: mutableSetOf()
        val apps = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            PackageManager.MATCH_ALL
        ).map { it.activityInfo }.distinctBy { it.packageName }
            .sortedBy { packageManager.getApplicationLabel(it.applicationInfo).toString().lowercase() }

        apps.forEach { info ->
            val pkg = info.packageName
            val appName = packageManager.getApplicationLabel(info.applicationInfo).toString()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 3, 0, 3)
            }
            row.addView(CheckBox(this).apply {
                text = appName
                setTextColor(0xFFFFFFFF.toInt())
                isChecked = selected.contains(pkg)
                setPadding(0, 4, 4, 4)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(pkg) else selected.remove(pkg)
                    prefs.edit().putStringSet(KEY_SELECTED, selected.toSet()).apply()
                }
            })
            row.addView(Button(this).apply {
                text = "TRY"
                isAllCaps = false
                minWidth = 76
                minHeight = 44
                setOnClickListener { tryApp(pkg, appName) }
            })
            appList.addView(row)
        }
    }

    private fun isWatcherAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, WhatsAppWatcherService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { entry ->
            ComponentName.unflattenFromString(entry.trim()) == expected
        }
    }

    // TRY tidak membuka aplikasi secara full-screen.
    // Ia hanya meminta AccessibilityService membuka app melalui Vivo Smart Sidebar.
    private fun tryApp(pkg: String, appName: String) {
        if (!isWatcherAccessibilityEnabled()) {
            prefs.edit()
                .putString(KEY_LAST_RESULT, "TRY dibatalkan: Accessibility Milliongoods belum aktif. Hidupkan servis dahulu.")
                .apply()
            refreshStatus()
            Toast.makeText(this, "Aktifkan Accessibility Milliongoods dahulu", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }

        prefs.edit()
            .putString(KEY_LAST_RESULT, "TRY dihantar: meminta Smart Sidebar membuka $appName…")
            .apply()
        refreshStatus()

        val request = Intent(WhatsAppWatcherService.ACTION_TRY_FROM_SIDEBAR)
            .setPackage(packageName)
            .putExtra(WhatsAppWatcherService.EXTRA_TRY_PACKAGE, pkg)

        try {
            sendBroadcast(request)
        } catch (e: Exception) {
            prefs.edit()
                .putString(KEY_LAST_RESULT, "TRY gagal: " + (e.message ?: "ralat tidak diketahui"))
                .apply()
            refreshStatus()
            Toast.makeText(this, "TRY gagal dihantar", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val PREFS_NAME = "milliongoods_settings"
        const val KEY_SELECTED = "selected_packages"
        const val KEY_LAST_RESULT = "last_auto_result"
        const val KEY_TRY_PACKAGE = "manual_try_package"
    }
}