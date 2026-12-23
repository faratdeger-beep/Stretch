package com.stretchx.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private val shizukuRequestCode = 1001
    private lateinit var statusView: TextView

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == shizukuRequestCode) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            Toast.makeText(
                this,
                if (granted) "Shizuku izni verildi." else "Shizuku izni reddedildi.",
                Toast.LENGTH_SHORT
            ).show()
            refreshStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        val title = TextView(this).apply {
            text = "StretchX Control"
            textSize = 24f
            setPadding(0, 0, 0, 24)
        }

        statusView = TextView(this).apply {
            textSize = 15f
            setPadding(0, 0, 0, 36)
        }

        val btnShizuku = Button(this).apply {
            text = "1. Shizuku İzni İste"
            setOnClickListener { requestShizuku() }
        }

        val btnOverlay = Button(this).apply {
            text = "2. Yüzen Pencere İzni Aç"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Overlay izni zaten aktif.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnStart = Button(this).apply {
            text = "3. Yüzen Menüyü Başlat"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Önce Overlay iznini aç.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
                Toast.makeText(this@MainActivity, "Menü başlatıldı.", Toast.LENGTH_SHORT).show()
            }
        }

        val btnResetAndStop = Button(this).apply {
            text = "Sıfırla ve Menüyü Kapat"
            setOnClickListener {
                OverlayService.runShellCommand("wm size reset")
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                Toast.makeText(this@MainActivity, "Ekran sıfırlandı.", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(title)
        root.addView(statusView)
        root.addView(btnShizuku)
        root.addView(btnOverlay)
        root.addView(btnStart)
        root.addView(btnResetAndStop)
        setContentView(root)

        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }

    private fun refreshStatus() {
        val binderReady = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        val permGranted = binderReady &&
            !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        val overlayReady = Settings.canDrawOverlays(this)

        statusView.text = buildString {
            append("Shizuku Servisi: ")
            append(if (binderReady) "Bağlı" else "Kapalı")
            append("\nShizuku İzni: ")
            append(if (permGranted) "Verildi" else "Eksik")
            append("\nOverlay İzni: ")
            append(if (overlayReady) "Verildi" else "Eksik")
        }
    }

    private fun requestShizuku() {
        val binderReady = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        if (!binderReady) {
            Toast.makeText(this, "Önce Shizuku uygulamasını başlat.", Toast.LENGTH_LONG).show()
            return
        }
        if (Shizuku.isPreV11()) {
            Toast.makeText(this, "Shizuku sürümünü güncelle.", Toast.LENGTH_LONG).show()
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku izni zaten var.", Toast.LENGTH_SHORT).show()
            refreshStatus()
        } else {
            Shizuku.requestPermission(shizukuRequestCode)
        }
    }
}
