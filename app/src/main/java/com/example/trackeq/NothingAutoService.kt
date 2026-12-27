package com.example.trackeq

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlin.math.cos
import kotlin.math.sin

class NothingAutoService : AccessibilityService() {

    companion object {
        var instance: NothingAutoService? = null
        var pendingPreset: NothingPreset? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val preset = pendingPreset ?: return
        if (event?.packageName?.toString() == "com.nothing.smartcenter") {
            pendingPreset = null
            Handler(Looper.getMainLooper()).postDelayed({
                applyTriangleGestures(preset)
            }, 700)
        }
    }

    private fun applyTriangleGestures(preset: NothingPreset) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()

        val cx = w * 0.500f
        val cy = h * 0.454f
        val stepPx = w * 0.056f

        val gestures = listOf(
            createSwipe(cx, cy, -90.0, preset.mid, stepPx),
            createSwipe(cx, cy, 150.0, preset.bass, stepPx),
            createSwipe(cx, cy, 30.0, preset.treble, stepPx)
        )

        performChain(gestures, 0)
    }

    private fun createSwipe(cx: Float, cy: Float, angleDeg: Double, value: Int, stepPx: Float): GestureDescription {
        val rad = Math.toRadians(angleDeg)
        val startX = cx + (cos(rad) * stepPx * 0.5f).toFloat()
        val startY = cy + (sin(rad) * stepPx * 0.5f).toFloat()

        val targetDist = stepPx * value.coerceIn(-4, 6)
        val endX = cx + (cos(rad) * targetDist).toFloat()
        val endY = cy + (sin(rad) * targetDist).toFloat()

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 220)
        return GestureDescription.Builder().addStroke(stroke).build()
    }

    private fun performChain(gestures: List<GestureDescription>, index: Int) {
        if (index >= gestures.size) return
        dispatchGesture(gestures[index], object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Handler(Looper.getMainLooper()).postDelayed({
                    performChain(gestures, index + 1)
                }, 150)
            }
        }, null)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
