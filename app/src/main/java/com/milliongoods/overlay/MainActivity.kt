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
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply { orientation=1; setPadding(32,48,32,32); setBackgroundColor(0xFF10141D.toInt()) }
  fun label(s:String, size:Float=16f) { root.addView(TextView(this).apply { text=s; textSize=size; setTextColor(-1); setPadding(0,12,0,12) }) }
  fun btn(s:String, f:()->Unit) { root.addView(Button(this).apply { text=s; setOnClickListener { f() } }) }
  label("MILLIONGOODS",26f); label("WhatsApp floating shortcut")
  label("1. Allow display over other apps.\n2. Enable Milliongoods Accessibility Service.\n3. Open WhatsApp.\n\nAndroid does not allow ordinary apps to embed WhatsApp's real screen inside a custom overlay. This app provides a movable shortcut; native pop-up support depends on Vivo/Android.",15f)
  btn("Allow overlay permission") { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName"))) }
  btn("Enable accessibility service") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
  btn("Open WhatsApp") { packageManager.getLaunchIntentForPackage("com.whatsapp")?.let { startActivity(it) } }
  setContentView(root)
 }
}