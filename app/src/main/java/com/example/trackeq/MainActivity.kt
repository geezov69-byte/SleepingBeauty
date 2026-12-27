package com.example.trackeq

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

data class NothingPreset(val name: String, val bass: Int, val mid: Int, val treble: Int)

class MainActivity : Activity() {

    private val allPresets = mutableListOf<NothingPreset>()
    private lateinit var presetsContainer: LinearLayout
    private lateinit var emptyStateText: TextView
    private lateinit var statusBanner: TextView
    private var activePresetName: String? = null

    private var bassVal = 1
    private var midVal = 2
    private var trebleVal = 3

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#0B0B0E")
        window.navigationBarColor = Color.parseColor("#0B0B0E")

        loadPresetsFromStorage()
        if (allPresets.isEmpty()) {
            allPresets.add(NothingPreset("painforever — rebzyyx", 1, 2, 3))
            savePresetsToStorage()
        }
        setupUI()
    }

    override fun onResume() {
        super.onResume()
        updateServiceStatus()
    }

    private fun updateServiceStatus() {
        val enabled = NothingAutoService.instance != null
        statusBanner.text = if (enabled) {
            "● Связь с Nothing X активна"
        } else {
            "⚠ Нажми сюда, чтобы разрешить автонастройку в Nothing X"
        }
        statusBanner.setTextColor(
            Color.parseColor(if (enabled) "#4CAF50" else "#FFB74D")
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun roundedBg(colorHex: String, radiusDp: Int, strokeColorHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(colorHex))
            if (strokeColorHex != null) {
                setStroke(dp(1), Color.parseColor(strokeColorHex))
            }
        }
    }

    private fun setupUI() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0B0E"))
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }

        val searchPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg("#1B1C22", 28, "#2C2E38")
            setPadding(dp(16), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                bottomMargin = dp(14)
            }
        }

        val searchIcon = TextView(this).apply {
            text = "🔍"
            textSize = 15f
            setPadding(0, 0, dp(10), 0)
        }

        val clearBtn = TextView(this).apply {
            text = "✕"
            textSize = 15f
            setTextColor(Color.parseColor("#8E919F"))
            setPadding(dp(8), dp(4), dp(4), dp(4))
            visibility = View.GONE
        }

        val searchInput = EditText(this).apply {
            hint = "Найти трек или пресет..."
            setHintTextColor(Color.parseColor("#8E919F"))
            setTextColor(Color.parseColor("#F2F3F7"))
            textSize = 15f
            background = null
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    val q = s?.toString() ?: ""
                    clearBtn.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
                    renderPresetCards(q)
                }
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            })
        }

        clearBtn.setOnClickListener { searchInput.text.clear() }
        searchPill.addView(searchIcon)
        searchPill.addView(searchInput)
        searchPill.addView(clearBtn)
        root.addView(searchPill)

        val scrollView = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }

        val appTitle = TextView(this).apply {
            text = "Sleeping Beauty syndrome"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        content.addView(appTitle)

        statusBanner = TextView(this).apply {
            textSize = 12f
            background = roundedBg("#15161B", 12, "#23252F")
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(16)
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        content.addView(statusBanner)

        val eqCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg("#15161B", 20, "#23252F")
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(20)
            }
        }

        fun addAxisSlider(title: String, initial: Int, onChange: (Int) -> Unit): SeekBar {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(4), dp(4), dp(4), 0)
            }
            val label = TextView(this).apply {
                text = title
                setTextColor(Color.parseColor("#C7C9D3"))
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val valText = TextView(this).apply {
                text = if (initial > 0) "+$initial" else "$initial"
                setTextColor(Color.parseColor("#D9383A"))
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
            }
            row.addView(label)
            row.addView(valText)
            eqCard.addView(row)

            val sb = SeekBar(this).apply {
                max = 10
                progress = initial + 4
                progressTintList = ColorStateList.valueOf(Color.parseColor("#D9383A"))
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                setPadding(dp(8), dp(6), dp(8), dp(12))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = p - 4
                        valText.text = if (v > 0) "+$v" else "$v"
                        onChange(v)
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }
            eqCard.addView(sb)
            return sb
        }

        val bassSeek = addAxisSlider("Низкие частоты (Bass)", bassVal) { bassVal = it }
        val midSeek = addAxisSlider("Средние частоты (Mid)", midVal) { midVal = it }
        val trebleSeek = addAxisSlider("Высокие частоты (Treble)", trebleVal) { trebleVal = it }

        val trackInput = EditText(this).apply {
            hint = "Название трека (например: painforever)"
            setHintTextColor(Color.parseColor("#6E7180"))
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            background = roundedBg("#1F2129", 14, "#2E313D")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(10)
            }
        }
        eqCard.addView(trackInput)

        val saveBtn = TextView(this).apply {
            text = "Сохранить конфиг для Nothing X"
            gravity = Gravity.CENTER
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = roundedBg("#D9383A", 14)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener {
                val name = trackInput.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Введи название трека", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
