package com.milliongoods.overlay

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 28)
            setBackgroundColor(0xFF10141D.toInt())
        }
        fun label(value: String, size: Float = 16f) = TextView(this).apply {
            text = value; textSize = size; setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 10, 0, 10)
        }
        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply { text = value; setOnClickListener { action() } })
        }
        root.addView(label("MILLIONGOODS", 25f))
        root.addView(label("AUTO VIVO MINI WINDOW", 17f))
        root.addView(label("Pilih aplikasi yang mahu dikecilkan secara automatik. Apabila aplikasi dibuka, Milliongoods akan cuba membuka Recent Apps dan memilih pilihan Small Window Vivo."))
        button("AKTIFKAN ACCESSIBILITY") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("PILIH APLIKASI") { renderApps(root) }
        status = label("Status: " + (prefs.getString(KEY_LAST_RESULT, "Belum ada percubaan") ?: "Belum ada percubaan"), 13f)
        root.addView(status)
        button("SEMAK STATUS") { status.text = "Status: " + (prefs.getString(KEY_LAST_RESULT, "Belum ada percubaan") ?: "Belum ada percubaan") }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        renderApps(root)
    }

    private fun renderApps(root: LinearLayout) {
        val old = root.findViewWithTag<LinearLayout>("app_list")
        if (old != null) root.removeView(old)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = "app_list" }
        list.addView(TextView(this).apply {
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
            list.addView(CheckBox(this).apply {
                text = packageManager.getApplicationLabel(info.applicationInfo)
                setTextColor(0xFFFFFFFF.toInt())
                isChecked = selected.contains(pkg)
                setPadding(0, 5, 0, 5)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(pkg) else selected.remove(pkg)
                    prefs.edit().putStringSet(KEY_SELECTED, selected.toSet()).apply()
                }
            })
        }
        root.addView(list)
    }

    companion object {
        const val PREFS_NAME = "milliongoods_settings"
        const val KEY_SELECTED = "selected_packages"
        const val KEY_LAST_RESULT = "last_auto_result"
    }
}