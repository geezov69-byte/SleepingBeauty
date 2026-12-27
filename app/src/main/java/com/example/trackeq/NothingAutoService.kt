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
import kotlin.math.*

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
            }, 650)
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
            h.postDelayed({ detectAndApply(p) }, 400)
        }
    }

    fun detectAndApply(preset: NothingPreset) {
        val root = rootInActiveWindow
        val win = Rect()
        root?.getBoundsInScreen(win)
        if (win.width() <= 0 || win.height() <= 0) {
            win.set(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        }
        val circle = findCircle(root)
        val cx = circle?.exactCenterX() ?: (win.left + win.width() * 0.500f)
        val cy = circle?.exactCenterY() ?: (win.top + win.height() * 0.495f)
        val step = if (circle != null && circle.width() > 150) (circle.width() * 0.31f) / 6f
                   else min(win.width(), win.height()) * 0.043f

        val list = listOf(
            swipe(cx, cy, -90.0, 6f, 0f, step, 170),
            swipe(cx, cy, 150.0, 6f, 0f, step, 170),
            swipe(cx, cy, 30.0, 6f, 0f, step, 170),
            swipe(cx, cy, -90.0, 0f, preset.mid.coerceIn(-4, 6).toFloat(), step, 180),
            swipe(cx, cy, 150.0, 0f, preset.bass.coerceIn(-4, 6).toFloat(), step, 180),
            swipe(cx, cy, 30.0, 0f, preset.treble.coerceIn(-4, 6).toFloat(), step, 180)
        )
        runChain(list, 0)
    }

    private fun findCircle(n: AccessibilityNodeInfo?): Rect? {
        if (n == null) return null
        val r = Rect()
        n.getBoundsInScreen(r)
        val sw = resources.displayMetrics.widthPixels
        if (r.width() in (sw * 0.30).toInt()..(sw * 0.85).toInt() && abs(r.width() - r.height()) < 45) return r
        for (i in 0 until n.childCount) findCircle(n.getChild(i))?.let { return it }
        return null
    }

    private fun swipe(cx: Float, cy: Float, deg: Double, from: Float, to: Float, step: Float, ms: Long): GestureDescription {
        val rad = Math.toRadians(deg)
        val p = Path().apply {
            moveTo(cx + (cos(rad) * step * from).toFloat(), cy + (sin(rad) * step * from).toFloat())
            lineTo(cx + (cos(rad) * step * to).toFloat(), cy + (sin(rad) * step * to).toFloat())
        }
        return GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build()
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
                h.postDelayed({ runChain(list, i + 1) }, 40)
            }
        }, null)
    }

    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }
}
