package com.stretchx.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var multiplier = 1.47f
    private var targetDpi = 320

    // POCO X7 Pro yatay referans değerleri
    private val baseHeight = 1220
    private val baseWidth = 2712

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(101, buildNotification())
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        showOverlay()
    }

    private fun createNotificationChannel() {
        val channelId = "stretchx_overlay_channel"
        val channel = NotificationChannel(
            channelId,
            "StretchX Overlay",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, "stretchx_overlay_channel")
            .setContentTitle("StretchX Aktif")
            .setContentText("Yüzen çözünürlük ve DPI kontrolü açık.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
    }

    private fun showOverlay() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 32
            y = 180
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#E6121318"))
            setPadding(24, 18, 24, 18)
        }

        val toggle = TextView(this).apply {
            text = "SX ▾"
            textSize = 16f
            setTextColor(Color.CYAN)
            setPadding(8, 4, 8, 4)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 12, 0, 0)
        }

        val initialWidth = (baseWidth / multiplier).toInt()
        val ratioText = TextView(this).apply {
            text = "Oran: 1.47x (${baseHeight}x${initialWidth})"
            textSize = 13f
            setTextColor(Color.WHITE)
        }

        val seekBar = SeekBar(this).apply {
            max = 100
            progress = 47
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    multiplier = 1.0f + (progress / 100f)
                    val targetWidth = (baseWidth / multiplier).toInt()
                    ratioText.text = "Oran: %.2fx (%dx%d)".format(multiplier, baseHeight, targetWidth)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }

        val dpiText = TextView(this).apply {
            text = "DPI: $targetDpi"
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(0, 10, 0, 0)
        }

        val dpiSeekBar = SeekBar(this).apply {
            max = 240 // 200 -> 440 DPI
            progress = targetDpi - 200
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    targetDpi = 200 + progress
                    dpiText.text = "DPI: $targetDpi"
                }

                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 10, 0, 0)
        }

        val btnApply = Button(this).apply {
            text = "APPLY"
            setOnClickListener {
                val targetWidth = (baseWidth / multiplier).toInt()
                val result = runShellCommand("wm size ${baseHeight}x${targetWidth} && wm density $targetDpi")
                Toast.makeText(
                    this@OverlayService,
                    if (result.startsWith("HATA:")) result else "Uygulandı: ${baseHeight}x${targetWidth} | DPI $targetDpi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val btnReset = Button(this).apply {
            text = "RESET"
            setOnClickListener {
                val result = runShellCommand("wm size reset && wm density reset")
                Toast.makeText(
                    this@OverlayService,
                    if (result.startsWith("HATA:")) result else "Varsayılana döndü (Size + DPI)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        actions.addView(btnApply)
        actions.addView(btnReset)
        panel.addView(ratioText)
        panel.addView(seekBar)
        panel.addView(dpiText)
        panel.addView(dpiSeekBar)
        panel.addView(actions)
        root.addView(toggle)
        root.addView(panel)

        toggle.setOnClickListener {
            panel.visibility = if (panel.visibility == View.GONE) View.VISIBLE else View.GONE
        }

        toggle.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                return when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (event.rawX - touchX).toInt()
                        params.y = startY + (event.rawY - touchY).toInt()
                        windowManager.updateViewLayout(overlayView, params)
                        true
                    }
                    else -> false
                }
            }
        })

        overlayView = root
        windowManager.addView(overlayView, params)
    }

    override fun onDestroy() {
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Throwable) {
            }
        }
        overlayView = null
        super.onDestroy()
    }

    companion object {
        fun runShellCommand(command: String): String {
            return try {
                if (!Shizuku.pingBinder()) {
                    return "HATA: Shizuku bağlı değil"
                }
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
                val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
                val exitCode = process.waitFor()
                if (exitCode == 0) output.ifBlank { "OK" } else "HATA: çıkış kodu $exitCode"
            } catch (e: Throwable) {
                "HATA: ${e.message ?: "komut çalıştırılamadı"}"
            }
        }
    }
}
