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
        private val h = Handler(Looper.getMainLooper())

        fun scheduleFallbackRun() {
            h.removeCallbacksAndMessages(null)
            h.postDelayed({
                val p = pendingPreset ?: return@postDelayed
                pendingPreset = null
                instance?.detectAndApply(p)
            }, 600)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val p = pendingPreset ?: return
        if (event?.packageName?.toString() == "com.nothing.smartcenter") {
            pendingPreset = null
            h.removeCallbacksAndMessages(null)
            h.postDelayed({ detectAndApply(p) }, 450)
        }
    }

    fun detectAndApply(preset: NothingPreset) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val hPx = resources.displayMetrics.heightPixels.toFloat()

        // 1. Сначала свайпаем страницу вверх (пальцем сверху вниз), чтобы сбросить любой случайный скролл!
        val scrollReset = swipeScrollTop(w * 0.5f, hPx * 0.25f, hPx * 0.75f)

        // 2. Когда страница гарантированно в самом верху, центр круга всегда ровно на 45.4% высоты!
        val cx = w * 0.500f
        val cy = hPx * 0.454f
        val step = w * 0.039f

        val actions = listOf(
            scrollReset,
            tapAt(cx, cy, -90.0, preset.mid.coerceIn(-4, 6), step),
            tapAt(cx, cy, 150.0, preset.bass.coerceIn(-4, 6), step),
            tapAt(cx, cy, 30.0, preset.treble.coerceIn(-4, 6), step)
        )
        runChain(actions, 0)
    }

    private fun swipeScrollTop(x: Float, yStart: Float, yEnd: Float): GestureDescription {
        val path = Path().apply {
            moveTo(x, yStart)
            lineTo(x, yEnd)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 120))
            .build()
    }

    private fun tapAt(cx: Float, cy: Float, deg: Double, value: Int, step: Float): GestureDescription {
        val rad = Math.toRadians(deg)
        val x = cx + (cos(rad) * step * value).toFloat()
        val y = cy + (sin(rad) * step * value).toFloat()
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
    }

    private fun runChain(list: List<GestureDescription>, i: Int) {
        if (i >= list.size) {
            h.postDelayed({
                packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }?.let { startActivity(it) }
            }, 150)
            return
        }
        dispatchGesture(list[i], object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                // После свайпа скролла ждём 200 мс, пока экран остановится
                val pause = if (i == 0) 200L else 70L
                h.postDelayed({ runChain(list, i + 1) }, pause)
            }
        }, null)
    }

    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }
}
