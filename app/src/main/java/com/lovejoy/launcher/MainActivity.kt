package com.lovejoy.launcher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var matrixRain: MatrixRainView
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var dockPanel: LinearLayout
    private lateinit var gestureDetector: GestureDetector

    private lateinit var battTelemetryText: TextView
    private lateinit var netTelemetryText: TextView
    private lateinit var integrityChipText: TextView
    private lateinit var storageTelemetryText: TextView
    private lateinit var sensorHud: SensorHudView
    private lateinit var vaultButton: TextView

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockTick = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 1000L)
        }
    }

    // Telemetry refreshes on its own slower cadence - battery/wifi/storage reads
    // are cheap but there's no reason to hammer them every second like the clock.
    private val telemetryHandler = Handler(Looper.getMainLooper())
    private val telemetryTick = object : Runnable {
        override fun run() {
            refreshTelemetry()
            telemetryHandler.postDelayed(this, 3000L)
        }
    }

    private val requestLocationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // Whatever the user chooses, refresh immediately so the HUD reflects
        // the real, current permission state rather than a stale placeholder.
        refreshTelemetry()
    }

    // Package names checked in order; first match per slot wins. Covers the common
    // stock-app names across OneUI / AOSP / most OEM skins so the dock isn't empty
    // out of the box. Long-press any dock slot in a future version to remap it.
    private val dockCandidates = listOf(
        listOf("com.android.dialer", "com.samsung.android.dialer", "com.google.android.dialer"),
        listOf("com.android.mms", "com.samsung.android.messaging", "com.google.android.apps.messaging"),
        listOf("com.sec.android.app.camera", "com.android.camera", "com.google.android.GoogleCamera"),
        listOf("com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox"),
        listOf("com.android.settings")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        matrixRain = findViewById(R.id.matrixRain)
        clockText = findViewById(R.id.clockText)
        dateText = findViewById(R.id.dateText)
        dockPanel = findViewById(R.id.dockPanel)

        battTelemetryText = findViewById(R.id.battTelemetryText)
        netTelemetryText = findViewById(R.id.netTelemetryText)
        integrityChipText = findViewById(R.id.integrityChipText)
        storageTelemetryText = findViewById(R.id.storageTelemetryText)
        sensorHud = findViewById(R.id.sensorHud)
        vaultButton = findViewById(R.id.vaultButton)

        buildDock()
        vaultButton.setOnClickListener {
            startActivity(Intent(this, VaultActivity::class.java))
        }

        // Real runtime permission dialog - the OS itself asks, nothing silent.
        // Needed for WiFi SSID/security telemetry (Android requires it since API 27).
        if (!WifiTelemetryReader.hasLocationPermission(this)) {
            requestLocationPermission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val deltaY = e1.y - e2.y
                val deltaX = Math.abs(e1.x - e2.x)
                // upward swipe, mostly vertical, decent speed -> open drawer
                if (deltaY > 120 && deltaY > deltaX && velocityY < -300) {
                    openDrawer()
                    return true
                }
                return false
            }
        })
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.onTouchEvent(event)
    }

    override fun onResume() {
        super.onResume()
        matrixRain.start()
        sensorHud.start()
        clockHandler.post(clockTick)
        telemetryHandler.post(telemetryTick)
    }

    override fun onPause() {
        super.onPause()
        matrixRain.stop()
        sensorHud.stop()
        clockHandler.removeCallbacks(clockTick)
        telemetryHandler.removeCallbacks(telemetryTick)
    }

    /** Home screens don't navigate "back" anywhere - swallow it like every other launcher does. */
    override fun onBackPressed() {
        // intentionally empty
    }

    private fun updateClock() {
        val now = java.util.Date()
        clockText.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        dateText.text = SimpleDateFormat("EEE dd MMM", Locale.getDefault()).format(now).uppercase()
    }

    private fun refreshTelemetry() {
        val battery = BatteryTelemetryReader.read(this)
        battTelemetryText.text = if (battery != null) {
            val chargeMark = if (battery.isCharging) "⚡" else ""
            "BATT ${battery.percent}% ${String.format(Locale.US, "%.1f", battery.temperatureCelsius)}°C$chargeMark"
        } else {
            "BATT n/a"
        }

        val wifi = WifiTelemetryReader.read(this)
        netTelemetryText.text = when {
            wifi.ssid != null -> "NET ${wifi.ssid} ${wifi.signalDbm}dBm ${wifi.securityLabel}"
            wifi.securityLabel == "WIFI_OFF" -> "NET wifi off"
            wifi.connected -> "NET connected (grant location for detail)"
            else -> "NET disconnected"
        }

        val integrity = IntegrityCheck.check()
        integrityChipText.text = when (integrity) {
            IntegrityStatus.NOMINAL -> "INTEGRITY OK"
            IntegrityStatus.FLAGGED -> "INTEGRITY FLAGGED"
        }

        val storage = StorageTelemetryReader.read()
        val usedGb = storage.usedBytes / (1024.0 * 1024 * 1024)
        val totalGb = storage.totalBytes / (1024.0 * 1024 * 1024)
        val pct = (storage.usedFraction * 100).toInt()
        storageTelemetryText.text = String.format(
            Locale.US,
            "STORAGE %.1fGB / %.1fGB (%d%%)",
            usedGb, totalGb, pct
        )
    }

    private fun openDrawer() {
        startActivity(Intent(this, AppDrawerActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun buildDock() {
        val pm = packageManager
        dockPanel.removeAllViews()

        for (candidates in dockCandidates) {
            val app = resolveFirstAvailable(pm, candidates) ?: continue
            val slot = LayoutInflater.from(this)
                .inflate(R.layout.item_dock_button, dockPanel, false)

            val icon = slot.findViewById<ImageView>(R.id.dockIcon)
            val label = slot.findViewById<TextView>(R.id.dockLabel)
            icon.setImageDrawable(app.icon)
            label.text = app.label

            slot.setOnClickListener { AppRepository.launch(this, app) }
            dockPanel.addView(slot)
        }
    }

    private fun resolveFirstAvailable(pm: PackageManager, packageNames: List<String>): AppInfo? {
        for (pkg in packageNames) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: continue
            val resolved = pm.resolveActivity(launchIntent, PackageManager.MATCH_DEFAULT_ONLY) ?: continue
            val activityInfo = resolved.activityInfo ?: continue
            val label = resolved.loadLabel(pm)?.toString() ?: continue
            val icon = try { resolved.loadIcon(pm) } catch (e: Exception) { null } ?: continue

            return AppInfo(
                label = label,
                packageName = activityInfo.packageName,
                activityName = activityInfo.name,
                icon = icon
            )
        }
        return null
    }
}
