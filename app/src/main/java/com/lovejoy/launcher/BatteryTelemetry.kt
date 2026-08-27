package com.lovejoy.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * Reads live battery hardware telemetry - not estimated, these values come
 * straight from the battery fuel gauge IC via the sticky ACTION_BATTERY_CHANGED
 * broadcast. Temperature is a real thermistor reading, not derived.
 */
data class BatteryTelemetry(
    val percent: Int,
    val temperatureCelsius: Float,
    val voltageMilliVolts: Int,
    val isCharging: Boolean,
    val chargeCurrentMicroAmps: Int?
)

object BatteryTelemetryReader {

    fun read(context: Context): BatteryTelemetry? {
        val intent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return null

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1

        // EXTRA_TEMPERATURE is reported in tenths of a degree Celsius by the
        // battery thermistor - this is a genuine hardware sensor reading.
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperature = if (tempTenths != Int.MIN_VALUE) tempTenths / 10f else Float.NaN

        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = plugged != 0

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentNow = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val current = if (currentNow != null && currentNow != Int.MIN_VALUE) currentNow else null

        return BatteryTelemetry(
            percent = percent,
            temperatureCelsius = temperature,
            voltageMilliVolts = voltage,
            isCharging = isCharging,
            chargeCurrentMicroAmps = current
        )
    }
}
