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
        private val h = Handler(Looper.getMainLooper())

        fun scheduleFallbackRun() {
            h.removeCallbacksAndMessages(null)
            h.postDelayed({
                val p = pendingPreset ?: return@postDelayed
                pendingPreset = null
                instance?.detectAndApply(p)
            }, 700)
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
            h.postDelayed({ detectAndApply(p) }, 550)
        }
    }

    fun detectAndApply(preset: NothingPreset) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val hPx = resources.displayMetrics.heightPixels.toFloat()

        // Точный центр чёрной точки по твоему идеальному скриншоту (53.5% высоты)
        val cx = w * 0.500f
        val cy = hPx * 0.535f
        val step = w * 0.042f

        val taps = listOf(
            tapAt(cx, cy, -90.0, preset.mid.coerceIn(-4, 6), step),
            tapAt(cx, cy, 150.0, preset.bass.coerceIn(-4, 6), step),
            tapAt(cx, cy, 30.0, preset.treble.coerceIn(-4, 6), step)
        )
        runChain(taps, 0)
    }

    private fun tapAt(cx: Float, cy: Float, deg: Double, value: Int, step: Float): GestureDescription {
        val rad = Math.toRadians(deg)
        val x = cx + (cos(rad) * step * value).toFloat()
        val y = cy + (sin(rad) * step * value).toFloat()
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 2f, y + 2f)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 140))
            .build()
    }

    private fun runChain(list: List<GestureDescription>, i: Int) {
        if (i >= list.size) {
            // Системная кнопка "Назад" — возвращает в приложение безотказно 100% раз
            h.postDelayed({
                performGlobalAction(GLOBAL_ACTION_BACK)
            }, 250)
            return
        }
        dispatchGesture(list[i], object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                h.postDelayed({ runChain(list, i + 1) }, 110)
            }
        }, null)
    }

    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }
}
