package com.milliongoods.overlay

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
    private lateinit var appList: LinearLayout
    private lateinit var selectedCount: TextView
    private lateinit var serviceStatus: TextView
    private val selectedPackages = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedPackages.addAll(prefs.getStringSet(KEY_SELECTED, emptySet()).orEmpty())

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(26), dp(20), dp(18))
            setBackgroundColor(0xFF10141D.toInt())
        }

        root.addView(TextView(this).apply {
            text = "MILLIONGOODS"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
        })
        root.addView(TextView(this).apply {
            text = "UNIVERSAL MINI WINDOW"
            textSize = 13f
            setTextColor(0xFF80CBC4.toInt())
            setPadding(0, dp(3), 0, dp(12))
        })
        root.addView(TextView(this).apply {
            text = "Pilih aplikasi yang mahu dipantau. Milliongoods akan mengesan aplikasi tersebut walaupun dibuka melalui Home, folder, carian atau launcher lain."
            textSize = 14f
            setTextColor(0xFFE0E5EC.toInt())
            setPadding(0, 0, 0, dp(12))
        })

        serviceStatus = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFFFFD180.toInt())
            setPadding(0, dp(4), 0, dp(12))
        }
        root.addView(serviceStatus)

        root.addView(Button(this).apply {
            text = "AKTIFKAN PEMANTAUAN"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "MUAT SEMULA SENARAI APLIKASI"
            setOnClickListener { buildAppList() }
        })

        selectedCount = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, dp(14), 0, dp(8))
        }
        root.addView(selectedCount)

        val scroll = ScrollView(this)
        appList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(appList, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        root.addView(TextView(this).apply {
            text = "Nota: pemantauan aplikasi boleh berjalan melalui Accessibility. Mini-window sebenar hanya berfungsi jika Android/telefon menyokong Freeform atau fungsi Small Window untuk aplikasi itu."
            textSize = 12f
            setTextColor(0xFFB0BEC5.toInt())
            setPadding(0, dp(10), 0, 0)
        })

        setContentView(root)
        buildAppList()
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::serviceStatus.isInitialized) refreshStatus()
    }

    private fun buildAppList() {
        if (!::appList.isInitialized) return
        appList.removeAllViews()

        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved: List<ResolveInfo> = packageManager.queryIntentActivities(query, 0)
        val apps = resolved
            .mapNotNull { it.activityInfo?.let { info -> info.packageName to it } }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { item ->
                try {
                    item.second.loadLabel(packageManager).toString().lowercase()
                } catch (_: Exception) {
                    item.first.lowercase()
                }
            }

        for ((pkg, resolveInfo) in apps) {
            val label = try {
                resolveInfo.loadLabel(packageManager).toString()
            } catch (_: Exception) {
                pkg
            }
            val check = CheckBox(this).apply {
                text = label
                textSize = 15f
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(dp(4), dp(7), dp(4), dp(7))
                isChecked = selectedPackages.contains(pkg)
                try {
                    setCompoundDrawablesWithIntrinsicBounds(resolveInfo.loadIcon(packageManager), null, null, null)
                    compoundDrawablePadding = dp(14)
                } catch (_: Exception) {
                }
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedPackages.add(pkg) else selectedPackages.remove(pkg)
                    saveSelection()
                }
            }
            appList.addView(check, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }

        updateSelectedCount()
    }

    private fun saveSelection() {
        prefs.edit().putStringSet(KEY_SELECTED, selectedPackages.toSet()).apply()
        updateSelectedCount()
    }

    private fun updateSelectedCount() {
        if (::selectedCount.isInitialized) {
            selectedCount.text = "APLIKASI DIPILIH: ${selectedPackages.size}"
        }
    }

    private fun refreshStatus() {
        val component = ComponentName(this, WhatsAppWatcherService::class.java)
        val enabledList = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val serviceEnabled = enabledList.split(':').any {
            ComponentName.unflattenFromString(it)?.let { name ->
                name.packageName == component.packageName && name.className == component.className
            } == true
        }
        val freeform = packageManager.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)

        serviceStatus.text = buildString {
            append(if (serviceEnabled) "PEMANTAU: AKTIF" else "PEMANTAU: BELUM DIAKTIFKAN")
            append("\\n")
            append(if (freeform) {
                "Sokongan Android Freeform dikesan. Auto mini-window boleh dicuba."
            } else {
                "Android tidak mengiklankan sokongan Freeform. Telefon mungkin hanya mengecilkan aplikasi tertentu melalui fungsi Small Window terbina dalam."
            })
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val PREFS_NAME = "milliongoods_settings"
        const val KEY_SELECTED = "selected_packages"
    }
}
