package com.example.grindbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import kotlin.math.abs

class BotService : AccessibilityService() {

    // ===================== КАЛИБРОВКА =====================
    private val JOY_X = 0.12f
    private val JOY_Y = 0.75f
    private val JOY_PUSH = 0.18f
    private val CAM_X = 0.70f
    private val CAM_Y = 0.45f
    private val CAM_GAIN = 0.9f
    private val CAM_DIR = 1f         // если камера крутится не туда: -1f
    private val SEARCH_TURN = 0.12f
    private val STEP_MS = 600L
    private val DEAD_ZONE = 0.04f
    private val WALK_ZONE = 0.22f

    private val MIN_R = 150
    private val MAX_GB_RATIO = 0.25f
    private val MIN_PIXELS = 20
    private val SCAN_STEP = 6
    private val ROI_TOP = 0.33f
    private val ROI_BOTTOM = 0.90f
    private val ROI_LEFT = 0.08f
    // ======================================================

    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    private val screenW get() = resources.displayMetrics.widthPixels
    private val screenH get() = resources.displayMetrics.heightPixels

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> { start(); true }
            KeyEvent.KEYCODE_VOLUME_DOWN -> { stop(); true }
            else -> false
        }
    }

    private fun start() {
        if (running) return
        running = true
        tick()
    }

    private fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun tick() {
        if (!running) return
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                    val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    result.hardwareBuffer.close()
                    if (bmp == null) {
                        handler.postDelayed({ tick() }, 700)
                        return
                    }
                    decide(bmp)
                    bmp.recycle()
                }

                override fun onFailure(errorCode: Int) {
                    handler.postDelayed({ tick() }, 700)
                }
            }
        )
    }

    private fun decide(bmp: Bitmap) {
        val marker = findRedMarker(bmp)
        if (marker == null) {
            act(turn = SEARCH_TURN, walk = false)
            return
        }
        val offset = marker.first / bmp.width - 0.5f
        val turn = if (abs(offset) > DEAD_ZONE) offset * 2f else 0f
        val walk = abs(offset) < WALK_ZONE
        act(turn = turn, walk = walk)
    }

    private fun findRedMarker(bmp: Bitmap): Pair<Float, Float>? {
        val w = bmp.width
        val h = bmp.height
        var sx = 0L
        var sy = 0L
        var n = 0
        val y0 = (h * ROI_TOP).toInt()
        val y1 = (h * ROI_BOTTOM).toInt()
        val x0 = (w * ROI_LEFT).toInt()
        var y = y0
        while (y < y1) {
            var x = x0
            while (x < w) {
                val c = bmp.getPixel(x, y)
                val r = Color.red(c)
                if (r > MIN_R &&
                    Color.green(c) < r * MAX_GB_RATIO &&
                    Color.blue(c) < r * MAX_GB_RATIO
                ) {
                    sx += x; sy += y; n++
                }
                x += SCAN_STEP
            }
            y += SCAN_STEP
        }
        return if (n >= MIN_PIXELS) Pair(sx.toFloat() / n, sy.toFloat() / n) else null
    }

    private fun act(turn: Float, walk: Boolean) {
        val w = screenW.toFloat()
        val h = screenH.toFloat()
        val builder = GestureDescription.Builder()
        var strokes = 0

        if (walk) {
            val joy = Path().apply {
                moveTo(w * JOY_X, h * JOY_Y)
                lineTo(w * JOY_X, h * (JOY_Y - JOY_PUSH))
            }
            builder.addStroke(GestureDescription.StrokeDescription(joy, 0, STEP_MS))
            strokes++
        }
        if (turn != 0f) {
            val cam = Path().apply {
                moveTo(w * CAM_X, h * CAM_Y)
                lineTo(w * CAM_X + turn * w * 0.25f * CAM_GAIN * CAM_DIR, h * CAM_Y)
            }
            builder.addStroke(GestureDescription.StrokeDescription(cam, 0, STEP_MS))
            strokes++
        }

        if (strokes == 0) {
            handler.postDelayed({ tick() }, 200)
            return
        }

        dispatchGesture(
            builder.build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) {
                    if (running) handler.postDelayed({ tick() }, 80)
                }

                override fun onCancelled(g: GestureDescription?) {
                    if (running) handler.postDelayed({ tick() }, 200)
                }
            },
            null
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stop() }
    override fun onDestroy() { stop(); super.onDestroy() }
}
