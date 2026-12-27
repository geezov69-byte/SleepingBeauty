package com.example.trackeq

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.cos
import kotlin.math.min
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
                detectAndApply(preset)
            }, 450)
        }
    }

    private fun detectAndApply(preset: NothingPreset) {
        val root = rootInActiveWindow
        val winRect = Rect()
        root?.getBoundsInScreen(winRect)

        // Если окно не определилось, берём весь экран
        if (winRect.width() <= 0 || winRect.height() <= 0) {
            winRect.set(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        }

        // Ищем сам квадратный виджет круга эквалайзера внутри окна Nothing X
        val circleRect = findEqCircleBounds(root)

        val cx: Float
        val cy: Float
        val stepPx: Float

        if (circleRect != null && circleRect.width() > 150) {
            cx = circleRect.exactCenterX()
            cy = circleRect.exactCenterY()
            // Радиус рабочей зоны от центра до деления +6 составляет ~31% ширины круга
            stepPx = (circleRect.width() * 0.31f) / 6f
        } else {
            // Запасной расчёт пропорционально текущему окну (работает и в мини-окне, и в полном)
            cx = winRect.left + winRect.width() * 0.500f
            cy = winRect.top + winRect.height() * 0.495f
            stepPx = min(winRect.width(), winRect.height()) * 0.043f
        }

        val gestures = listOf(
            // Быстро стягиваем точки с края каждой оси в центр (захватывает с любого деления)
            buildSwipe(cx, cy, -90.0, 6f, 0f, stepPx, 110),
            buildSwipe(cx, cy, 150.0, 6f, 0f, stepPx, 110),
            buildSwipe(cx, cy, 30.0, 6f, 0f, stepPx, 110),
            // Сразу выставляем из центра на твои значения
            buildSwipe(cx, cy, -90.0, 0f, preset.mid.coerceIn(-4, 6).toFloat(), stepPx, 120),
            buildSwipe(cx, cy, 150.0, 0f, preset.bass.coerceIn(-4, 6).toFloat(), stepPx, 120),
            buildSwipe(cx, cy, 30.0, 0f, preset.treble.coerceIn(-4, 6).toFloat(), stepPx, 120)
        )

        runFastChain(gestures, 0)
    }

    private fun findEqCircleBounds(node: AccessibilityNodeInfo?): Rect? {
        if (node == null) return null
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val w = rect.width()
        val h = rect.height()
        // Круг эквалайзера в Nothing X — это почти квадратный элемент шириной от 45% до 85% ширины окна
        val screenW = resources.displayMetrics.widthPixels
        if (w in (screenW * 0.30).toInt()..(screenW * 0.85).toInt() && kotlin.math.abs(w - h) < 40) {
            return rect
        }
        for (i in 0 until node.childCount) {
            val found = findEqCircleBounds(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    private fun buildSwipe(
        cx: Float, cy: Float, angleDeg: Double,
        fromStep: Float, toStep: Float, stepPx: Float, durationMs: Long
    ): GestureDescription {
        val rad = Math.toRadians(angleDeg)
        val x1 = cx + (cos(rad) * stepPx * fromStep).toFloat()
        val y1 = cy + (sin(rad) * stepPx * fromStep).toFloat()
        val x2 = cx + (cos(rad) * stepPx * toStep).toFloat()
        val y2 = cy + (sin(rad) * stepPx * toStep).toFloat()

        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        return GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
    }

    private fun runFastChain(gestures: List<GestureDescription>, index: Int) {
        if (index >= gestures.size) {
            Handler(Looper.getMainLooper()).postDelayed({
                val backIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                if (backIntent != null) startActivity(backIntent)
            }, 150)
            return
        }
        dispatchGesture(gestures[index], object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                Handler(Looper.getMainLooper()).postDelayed({
                    runFastChain(gestures, index + 1)
                }, 35)
            }
        }, null)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
