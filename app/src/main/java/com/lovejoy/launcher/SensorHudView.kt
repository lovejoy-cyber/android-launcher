package com.lovejoy.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.AttributeSet
import android.view.View
import kotlin.math.sqrt

/**
 * Live oscilloscope-style trace of the device's real accelerometer magnitude.
 * This is genuine motion sensor hardware data (the same silicon MEMS sensor
 * used for auto-rotate and step counting), not a simulated waveform - pick the
 * phone up and the trace visibly responds in real time.
 */
class SensorHudView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs), SensorEventListener {

    private val maxSamples = 120
    private val samples = ArrayDeque<Float>().apply { repeat(maxSamples) { addLast(9.8f) } }

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private val linePaint = Paint().apply {
        color = Color.parseColor("#FF00FF41")
        strokeWidth = 3f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val gridPaint = Paint().apply {
        color = Color.parseColor("#2200FF41")
        strokeWidth = 1f
    }

    init {
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    fun start() {
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()

        if (samples.size >= maxSamples) samples.removeFirst()
        samples.addLast(magnitude)
        invalidate()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        // faint horizontal centerline, like an oscilloscope grid
        canvas.drawLine(0f, h / 2, w, h / 2, gridPaint)

        val stepX = w / (maxSamples - 1)
        // typical accelerometer magnitude at rest is ~9.8 m/s^2 (gravity);
        // scale the visible window around that so motion reads clearly
        val minG = 4f
        val maxG = 20f

        var prevX = 0f
        var prevY = h - ((samples.first() - minG) / (maxG - minG)).coerceIn(0f, 1f) * h

        samples.forEachIndexed { index, value ->
            val x = index * stepX
            val normalized = ((value - minG) / (maxG - minG)).coerceIn(0f, 1f)
            val y = h - normalized * h
            canvas.drawLine(prevX, prevY, x, y, linePaint)
            prevX = x
            prevY = y
        }
    }
}
