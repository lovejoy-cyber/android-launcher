package com.lovejoy.launcher

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat

data class WifiTelemetry(
    val connected: Boolean,
    val ssid: String?,
    val signalDbm: Int?,
    val linkSpeedMbps: Int?,
    val securityLabel: String
)

/**
 * Reads live WiFi radio telemetry from the device's actual network hardware.
 * SSID and full detail require ACCESS_FINE_LOCATION at runtime on Android 8+ -
 * this is a real permission the OS enforces, not decorative.
 */
object WifiTelemetryReader {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun read(context: Context): WifiTelemetry {
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return WifiTelemetry(false, null, null, null, "UNKNOWN")

        if (!wifiManager.isWifiEnabled) {
            return WifiTelemetry(false, null, null, null, "WIFI_OFF")
        }

        val info = wifiManager.connectionInfo
        val rssi = info?.rssi
        val linkSpeed = info?.linkSpeed

        val ssid = if (hasLocationPermission(context)) {
            info?.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        } else {
            null // OS itself withholds SSID without the permission - this isn't our choice
        }

        val security = classifySecurity(wifiManager)

        return WifiTelemetry(
            connected = ssid != null || (rssi != null && rssi != Int.MIN_VALUE),
            ssid = ssid,
            signalDbm = rssi,
            linkSpeedMbps = linkSpeed,
            securityLabel = security
        )
    }

    /** Coarse security classification from the currently configured network's capabilities. */
    private fun classifySecurity(wifiManager: WifiManager): String {
        return try {
            val scanResults = wifiManager.scanResults
            val current = wifiManager.connectionInfo
            val match = scanResults.firstOrNull { result ->
                current?.ssid != null && result.SSID == current.ssid.trim('"')
            }
            val caps = match?.capabilities ?: return "UNKNOWN"
            when {
                caps.contains("WPA3") -> "WPA3"
                caps.contains("WPA2") -> "WPA2"
                caps.contains("WPA") -> "WPA"
                caps.contains("WEP") -> "WEP (WEAK)"
                caps.isBlank() -> "OPEN (UNSECURED)"
                else -> "UNKNOWN"
            }
        } catch (e: SecurityException) {
            "UNKNOWN"
        }
    }
}
