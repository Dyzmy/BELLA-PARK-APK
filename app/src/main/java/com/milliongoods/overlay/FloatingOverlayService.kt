package com.milliongoods.overlay
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
class FloatingOverlayService:Service() {
 private var wm:WindowManager?=null; private var bubble:TextView?=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  if(bubble!=null) return START_NOT_STICKY
  wm=getSystemService(WINDOW_SERVICE) as WindowManager
  val v=TextView(this).apply { text="WhatsApp detected · tap to open"; textSize=13f; setTextColor(-1); setBackgroundColor(0xFF128C7E.toInt()); setPadding(24,18,24,18); setOnClickListener { packageManager.getLaunchIntentForPackage("com.whatsapp")?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
  val type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
  val lp=WindowManager.LayoutParams(-2,-2,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply { gravity=Gravity.TOP or Gravity.END; x=24; y=180 }
  var sx=0f; var sy=0f; var ix=0; var iy=0
  v.setOnTouchListener { _,e -> when(e.action) { MotionEvent.ACTION_DOWN->{sx=e.rawX;sy=e.rawY;ix=lp.x;iy=lp.y;true}; MotionEvent.ACTION_MOVE->{lp.x=ix+(sx-e.rawX).toInt();lp.y=iy+(e.rawY-sy).toInt();wm?.updateViewLayout(v,lp);true};else->false } }
  bubble=v; wm?.addView(v,lp); return START_NOT_STICKY
 }
 override fun onDestroy(){ bubble?.let{try{wm?.removeView(it)}catch(_:Exception){}};bubble=null;super.onDestroy() }
 override fun onBind(intent:Intent?):IBinder?=null
}