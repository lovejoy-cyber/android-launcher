package com.lovejoy.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * Classic falling-glyph "matrix rain" effect drawn straight onto a Canvas.
 * No gif/video asset needed - this is real-time procedural animation, kept
 * deliberately cheap (single paint object, low frame rate) since a launcher
 * background runs continuously behind everything else on the phone.
 */
class MatrixRainView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val glyphPool = "アイウエオカキクケコサシスセソ0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toCharArray()
    private val fontSize = 34f
    private val frameDelayMs = 90L

    private var columnCount = 0
    private lateinit var dropY: IntArray
    private lateinit var dropSpeed: IntArray

    private val glyphPaint = Paint().apply {
        color = Color.parseColor("#FF00FF41")
        textSize = fontSize
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
    }

    private val leadPaint = Paint().apply {
        color = Color.parseColor("#FFE8FFE8")
        textSize = fontSize
        typeface = Typeface.MONOSPACE
        isAntiAlias = true
    }

    private val fadePaint = Paint().apply {
        color = Color.parseColor("#22000000")
    }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            invalidate()
            if (running) handler.postDelayed(this, frameDelayMs)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        columnCount = (w / fontSize).toInt().coerceAtLeast(1)
        dropY = IntArray(columnCount) { Random.nextInt(-40, 0) }
        dropSpeed = IntArray(columnCount) { Random.nextInt(1, 3) }
    }

    override fun onDraw(canvas: Canvas) {
        // translucent black wash creates the fading-trail look instead of clearing to black
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fadePaint)

        for (col in 0 until columnCount) {
            val x = col * fontSize
            val y = dropY[col] * fontSize

            val glyph = glyphPool[Random.nextInt(glyphPool.size)]
            canvas.drawText(glyph.toString(), x, y, leadPaint)

            // trailing dimmer glyph behind the lead character
            val trailGlyph = glyphPool[Random.nextInt(glyphPool.size)]
            canvas.drawText(trailGlyph.toString(), x, y - fontSize, glyphPaint)

            dropY[col] += dropSpeed[col]
            if (y > height + fontSize && Random.nextFloat() > 0.95f) {
                dropY[col] = Random.nextInt(-20, 0)
            }
        }
    }

    fun start() {
        if (running) return
        running = true
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }
}
