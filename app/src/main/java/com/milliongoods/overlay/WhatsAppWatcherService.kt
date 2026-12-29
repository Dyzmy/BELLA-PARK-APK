package com.milliongoods.overlay
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
class WhatsAppWatcherService : AccessibilityService() {
 override fun onAccessibilityEvent(event:AccessibilityEvent?) {
  val p=event?.packageName?.toString() ?: return
  if(p=="com.whatsapp") { if(android.provider.Settings.canDrawOverlays(this)) try { startService(Intent(this,FloatingOverlayService::class.java)) } catch(_:Exception){} }
  else stopService(Intent(this,FloatingOverlayService::class.java))
 }
 override fun onInterrupt() {}
}