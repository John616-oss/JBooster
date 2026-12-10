package com.example.overlay

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class FpsChoreographerMonitor(
  private val onFpsMeasured: (Int) -> Unit,
) {
  private var running = false
  private var frameCount = 0
  private var windowStartNanos = 0L

  private val callback = object : Choreographer.FrameCallback {
    override fun doFrame(frameTimeNanos: Long) {
      if (!running) return
      if (windowStartNanos == 0L) {
        windowStartNanos = frameTimeNanos
      }
      frameCount++
      val elapsedNanos = frameTimeNanos - windowStartNanos
      if (elapsedNanos >= TimeUnit.SECONDS.toNanos(1)) {
        val fps = ((frameCount * 1_000_000_000.0) / elapsedNanos).roundToInt().coerceAtLeast(1)
        onFpsMeasured(fps)
        frameCount = 0
        windowStartNanos = frameTimeNanos
      }
      Choreographer.getInstance().postFrameCallback(this)
    }
  }

  fun start() {
    if (running) return
    running = true
    frameCount = 0
    windowStartNanos = 0L
    Choreographer.getInstance().postFrameCallback(callback)
  }

  fun stop() {
    running = false
    Choreographer.getInstance().removeFrameCallback(callback)
  }
}

class FpsOverlayService : Service() {

  private var windowManager: WindowManager? = null
  private var overlayView: View? = null
  private var fpsTextView: TextView? = null
  private var monitor: FpsChoreographerMonitor? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    if (!Settings.canDrawOverlays(this)) {
      stopSelf()
      return
    }
    startForegroundHudNotification()
    attachOverlayHud()
  }

  override fun onDestroy() {
    monitor?.stop()
    overlayView?.let { view ->
      runCatching { windowManager?.removeView(view) }
    }
    overlayView = null
    super.onDestroy()
  }

  private fun startForegroundHudNotification() {
    val channelId = "pulseclean_fps_overlay"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        channelId,
        getString(R.string.channel_overlay_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.channel_overlay_desc)
      }
      val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      nm?.createNotificationChannel(channel)
    }

    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingOpen = PendingIntent.getActivity(
      this,
      2001,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(this, channelId)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.app_name))
      .setContentText("FPS Monitor Overlay Active")
      .setPriority(NotificationCompat.PRIORITY_LOW)
      .setContentIntent(pendingOpen)
      .setOngoing(true)
      .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(2001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    } else {
      startForeground(2001, notification)
    }
  }

  private fun attachOverlayHud() {
    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
    windowManager = wm

    val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
      @Suppress("DEPRECATION")
      WindowManager.LayoutParams.TYPE_PHONE
    }

    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      layoutType,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT,
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      x = 32
      y = 140
    }

    val container = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      setPadding(24, 14, 24, 14)
      background = GradientDrawable().apply {
        setColor(Color.argb(225, 10, 14, 18))
        cornerRadius = 36f
        setStroke(2, Color.rgb(0, 255, 135))
      }
    }

    val textView = TextView(this).apply {
      text = "FPS -- · --Hz"
      setTextColor(Color.rgb(0, 255, 135))
      textSize = 12f
      typeface = Typeface.MONOSPACE
    }
    fpsTextView = textView
    container.addView(textView)

    var initialX = 0
    var initialY = 0
    var touchStartX = 0f
    var touchStartY = 0f

    container.setOnTouchListener { _, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          initialX = params.x
          initialY = params.y
          touchStartX = event.rawX
          touchStartY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          params.x = initialX + (event.rawX - touchStartX).toInt()
          params.y = initialY + (event.rawY - touchStartY).toInt()
          runCatching { wm.updateViewLayout(container, params) }
          true
        }
        else -> false
      }
    }

    overlayView = container
    wm.addView(container, params)

    val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    monitor = FpsChoreographerMonitor { fps ->
      val hz = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.roundToInt() ?: 60
      val memInfo = ActivityManager.MemoryInfo()
      am?.getMemoryInfo(memInfo)
      val availMb = (memInfo.availMem / (1024L * 1024L)).toInt()
      fpsTextView?.text = "${fps} FPS · ${hz}Hz · ${availMb}MB FREE"
    }.also { it.start() }
  }

  companion object {
    fun start(context: Context) {
      if (!Settings.canDrawOverlays(context)) return
      val intent = Intent(context, FpsOverlayService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, FpsOverlayService::class.java))
    }
  }
}
