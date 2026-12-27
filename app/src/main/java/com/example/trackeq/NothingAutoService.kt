package com.example.trackeq

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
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
            }, 650)
        }
    }

    private fun applyTriangleGestures(preset: NothingPreset) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()

        val cx = w * 0.500f
        val cy = h * 0.488f
        val stepPx = w * 0.044f

        val gestures = listOf(
            createResetSwipe(cx, cy, -90.0, stepPx),
            createResetSwipe(cx, cy, 150.0, stepPx),
            createResetSwipe(cx, cy, 30.0, stepPx),
            createSetSwipe(cx, cy, -90.0, preset.mid, stepPx),
            createSetSwipe(cx, cy, 150.0, preset.bass, stepPx),
            createSetSwipe(cx, cy, 30.0, preset.treble, stepPx)
        )

        performChain(gestures, 0)
    }

    private fun createResetSwipe(cx: Float, cy: Float, angleDeg: Double, stepPx: Float): GestureDescription {
        val rad = Math.toRadians(angleDeg)
        val startX = cx + (cos(rad) * stepPx * 6.2f).toFloat()
        val startY = cy + (sin(rad) * stepPx * 6.2f).toFloat()
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(cx, cy)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 180))
            .build()
    }

    private fun createSetSwipe(cx: Float, cy: Float, angleDeg: Double, value: Int, stepPx: Float): GestureDescription {
        val rad = Math.toRadians(angleDeg)
        val targetDist = stepPx * value.coerceIn(-4, 6)
        val endX = cx + (cos(rad) * targetDist).toFloat()
        val endY = cy + (sin(rad) * targetDist).toFloat()
        val path = Path().apply {
            moveTo(cx, cy)
            lineTo(endX, endY)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 160))
            .build()
    }

    private fun performChain(gestures: List<GestureDescription>, index: Int) {
        if (index >= gestures.size) {
            // Автоматически возвращаем тебя обратно в Sleeping Beauty syndrome
            Handler(Looper.getMainLooper()).postDelayed({
                val backIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                if (backIntent != null) startActivity(backIntent)
            }, 300)
            return
        }
        dispatchGesture(gestures[index], object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Handler(Looper.getMainLooper()).postDelayed({
                    performChain(gestures, index + 1)
                }, 90)
            }
        }, null)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
