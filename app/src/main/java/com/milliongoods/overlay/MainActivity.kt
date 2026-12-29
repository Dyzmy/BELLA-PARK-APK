package com.milliongoods.overlay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
            setBackgroundColor(0xFF10141D.toInt())
        }

        fun label(value: String, size: Float = 16f) {
            root.addView(TextView(this).apply {
                text = value
                textSize = size
                setTextColor(0xFFFFFFFF.toInt())
                setPadding(0, 12, 0, 12)
            })
        }

        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = value
                setOnClickListener { action() }
            })
        }

        label("MILLIONGOODS", 26f)
        label("WhatsApp floating shortcut")
        label(
            "1. Allow display over other apps.\n" +
                "2. Enable Milliongoods Accessibility Service.\n" +
                "3. Open WhatsApp.\n\n" +
                "Android does not allow ordinary apps to embed WhatsApp's real screen inside a custom overlay. " +
                "This app provides a movable shortcut; native pop-up support depends on Vivo/Android.",
            15f
        )

        button("Allow overlay permission") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        button("Enable accessibility service") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        button("Open WhatsApp") {
            packageManager.getLaunchIntentForPackage("com.whatsapp")?.let {
                startActivity(it)
            }
        }

        setContentView(root)
    }

    companion object {
        const val PREFS_NAME = "milliongoods_settings"
        const val KEY_SELECTED = "selected_packages"
    }
}
