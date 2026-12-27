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
            }, 750)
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
            h.postDelayed({ detectAndApply(p) }, 600)
        }
    }

    fun detectAndApply(preset: NothingPreset) {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val hPx = resources.displayMetrics.heightPixels.toFloat()

        // Точный центр и шаг делений по твоему верхнему скриншоту OnePlus 9R
        val cx = w * 0.500f
        val cy = hPx * 0.535f
        val step = w * 0.046f

        val gestures = mutableListOf<GestureDescription>()
        // Для каждой оси делаем 3 коротких перетягивания (сверху, из центра и снизу в целевую точку),
        // чтобы гарантированно зацепить белый кружочек, где бы он ни стоял
        gestures.addAll(sweepAxis(cx, cy, -90.0, preset.mid.coerceIn(-4, 6).toFloat(), step))
        gestures.addAll(sweepAxis(cx, cy, 150.0, preset.bass.coerceIn(-4, 6).toFloat(), step))
        gestures.addAll(sweepAxis(cx, cy, 30.0, preset.treble.coerceIn(-4, 6).toFloat(), step))

        runChain(gestures, 0)
    }

    private fun sweepAxis(
        cx: Float, cy: Float, deg: Double, target: Float, step: Float
    ): List<GestureDescription> {
        val starts = listOf(4.5f, 1.0f, -2.5f)
        return starts.map { startStep ->
            drag(cx, cy, deg, startStep, target, step, 130)
        }
    }

    private fun drag(
        cx: Float, cy: Float, deg: Double,
        fromStep: Float, toStep: Float, step: Float, ms: Long
    ): GestureDescription {
        val rad = Math.toRadians(deg)
        val x1 = cx + (cos(rad) * step * fromStep).toFloat()
        val y1 = cy + (sin(rad) * step * fromStep).toFloat()
        val x2 = cx + (cos(rad) * step * toStep).toFloat()
        val y2 = cy + (sin(rad) * step * toStep).toFloat()
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, ms))
            .build()
    }

    private fun runChain(list: List<GestureDescription>, i: Int) {
        if (i >= list.size) {
            // Двойной вызов "Недавние" — переключает обратно в Sleeping Beauty syndrome,
            // оставляя Nothing X открытым прямо на экране эквалайзера
            h.postDelayed({
                performGlobalAction(GLOBAL_ACTION_RECENTS)
                h.postDelayed({
                    performGlobalAction(GLOBAL_ACTION_RECENTS)
                }, 260)
            }, 200)
            return
        }
        dispatchGesture(list[i], object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) {
                h.postDelayed({ runChain(list, i + 1) }, 35)
            }
        }, null)
    }

    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }
}
