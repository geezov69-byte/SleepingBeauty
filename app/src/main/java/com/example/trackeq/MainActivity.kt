package com.example.trackeq

import android.app.*
import android.content.*
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.*
import android.view.*
import android.widget.*
import org.json.*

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
        loadPresets()
        if (allPresets.isEmpty()) {
            allPresets.add(NothingPreset("painforever — rebzyyx", 1, 2, 3))
            savePresets()
        }
        setupUI()
    }

    override fun onResume() {
        super.onResume()
        val ok = NothingAutoService.instance != null
        statusBanner.text = if (ok) "● Связь с Nothing X активна" else "⚠ Нажми сюда, чтобы включить доступ к Nothing X"
        statusBanner.setTextColor(Color.parseColor(if (ok) "#4CAF50" else "#FFB74D"))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bg(hex: String, r: Int, stroke: String? = null) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat()
        setColor(Color.parseColor(hex))
        if (stroke != null) setStroke(dp(1), Color.parseColor(stroke))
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
            background = bg("#1B1C22", 28, "#2C2E38")
            setPadding(dp(16), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(14) }
        }
        val clearBtn = TextView(this).apply {
            text = "✕"; textSize = 15f; setTextColor(Color.parseColor("#8E919F"))
            setPadding(dp(8), dp(4), dp(4), dp(4)); visibility = View.GONE
        }
        val searchInput = EditText(this).apply {
            hint = "Найти трек или пресет..."; setHintTextColor(Color.parseColor("#8E919F"))
            setTextColor(Color.WHITE); textSize = 15f; background = null; isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    val q = s?.toString() ?: ""
                    clearBtn.visibility = if (q.isEmpty()) View.GONE else View.VISIBLE
                    renderCards(q)
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        clearBtn.setOnClickListener { searchInput.text.clear() }
        searchPill.addView(TextView(this).apply { text = "🔍"; textSize = 15f; setPadding(0, 0, dp(10), 0) })
        searchPill.addView(searchInput)
        searchPill.addView(clearBtn)
        root.addView(searchPill)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(24)) }

        content.addView(TextView(this).apply {
            text = "Sleeping Beauty syndrome"; textSize = 21f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        })

        statusBanner = TextView(this).apply {
            textSize = 12f; background = bg("#15161B", 12, "#23252F"); setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(16) }
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        content.addView(statusBanner)
        val eqCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bg("#15161B", 20, "#23252F")
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) }
        }

        fun slider(title: String, initVal: Int, onChange: (Int) -> Unit): SeekBar {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(4), dp(4), dp(4), 0) }
            val vTxt = TextView(this).apply {
                text = if (initVal > 0) "+$initVal" else "$initVal"
                setTextColor(Color.parseColor("#D9383A")); textSize = 13f; typeface = Typeface.DEFAULT_BOLD
            }
            row.addView(TextView(this).apply {
                text = title; setTextColor(Color.parseColor("#C7C9D3")); textSize = 13f
                typeface = Typeface.DEFAULT_BOLD; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            row.addView(vTxt)
            eqCard.addView(row)
            return SeekBar(this).apply {
                max = 10; progress = initVal + 4
                progressTintList = ColorStateList.valueOf(Color.parseColor("#D9383A"))
                thumbTintList = ColorStateList.valueOf(Color.WHITE)
                setPadding(dp(8), dp(6), dp(8), dp(12))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                        val v = p - 4; vTxt.text = if (v > 0) "+$v" else "$v"; onChange(v)
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
                eqCard.addView(this)
            }
        }

        val sBass = slider("Низкие частоты (Bass)", bassVal) { bassVal = it }
        val sMid = slider("Средние частоты (Mid)", midVal) { midVal = it }
        val sTreb = slider("Высокие частоты (Treble)", trebleVal) { trebleVal = it }

        val trackInput = EditText(this).apply {
            hint = "Название трека (например: painforever)"; setHintTextColor(Color.parseColor("#6E7180"))
            setTextColor(Color.WHITE); textSize = 14f; isSingleLine = true
            background = bg("#1F2129", 14, "#2E313D"); setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6); bottomMargin = dp(10) }
        }
        eqCard.addView(trackInput)

        eqCard.addView(TextView(this).apply {
            text = "Сохранить конфиг для Nothing X"; gravity = Gravity.CENTER; textSize = 14f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE); background = bg("#D9383A", 14)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            setOnClickListener {
                val name = trackInput.text.toString().trim()
                if (name.isEmpty()) { Toast.makeText(this@MainActivity, "Введи название", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                allPresets.removeAll { it.name.equals(name, true) }
                allPresets.add(0, NothingPreset(name, bassVal, midVal, trebleVal))
                savePresets(); renderCards(searchInput.text.toString()); trackInput.text.clear()
                Toast.makeText(this@MainActivity, "Сохранено: $name", Toast.LENGTH_SHORT).show()
            }
        })
        content.addView(eqCard)

        content.addView(TextView(this).apply {
            text = "СОХРАНЁННЫЕ КОНФИГИ"; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f; setTextColor(Color.parseColor("#8E919F")); setPadding(dp(4), 0, 0, dp(10))
        })

        emptyStateText = TextView(this).apply { textSize = 13f; setTextColor(Color.parseColor("#6E7180")); setPadding(dp(4), dp(8), dp(4), dp(8)) }
        content.addView(emptyStateText)

        presetsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; tag = Triple(sBass, sMid, sTreb) }
        content.addView(presetsContainer)
        scroll.addView(content)
        root.addView(scroll)
        renderCards("")
        setContentView(root)
    }
    private fun renderCards(q: String) {
        presetsContainer.removeAllViews()
        val list = if (q.isBlank()) allPresets else allPresets.filter { it.name.contains(q, true) }
        emptyStateText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        emptyStateText.text = "Ничего не найдено"

        for (p in list) {
            val sel = p.name.equals(activePresetName, true)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = bg(if (sel) "#24191C" else "#15161B", 16, if (sel) "#D9383A" else "#23252F")
                setPadding(dp(16), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            col.addView(TextView(this).apply { text = p.name; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) })
            col.addView(TextView(this).apply {
                text = "Низкие: ${fmt(p.bass)}  •  Средние: ${fmt(p.mid)}  •  Высокие: ${fmt(p.treble)}"
                textSize = 12f; setTextColor(Color.parseColor("#8E919F")); setPadding(0, dp(3), 0, 0)
            })
            val del = TextView(this).apply {
                text = "✕"; textSize = 14f; setTextColor(Color.parseColor("#6E7180")); setPadding(dp(10), dp(4), dp(6), dp(4))
                setOnClickListener { allPresets.remove(p); savePresets(); renderCards(q) }
            }
            card.setOnClickListener {
                @Suppress("UNCHECKED_CAST")
                val sl = presetsContainer.tag as? Triple<SeekBar, SeekBar, SeekBar>
                sl?.first?.progress = p.bass + 4; sl?.second?.progress = p.mid + 4; sl?.third?.progress = p.treble + 4
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Изменить эквалайзер?")
                    .setMessage("Применить конфиг «${p.name}» в Nothing X?")
                    .setPositiveButton("Да") { _, _ ->
                        if (NothingAutoService.instance == null) {
                            Toast.makeText(this, "Включи службу в Спец. возможностях", Toast.LENGTH_LONG).show()
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            return@setPositiveButton
                        }
                        activePresetName = p.name; renderCards(q); NothingAutoService.pendingPreset = p; NothingAutoService.scheduleFallbackRun()
                        
                        packageManager.getLaunchIntentForPackage("com.nothing.smartcenter")?.let { startActivity(it) }
                    }
                    .setNegativeButton("Отмена", null).show()
            }
            card.addView(col); card.addView(del); presetsContainer.addView(card)
        }
    }

    private fun fmt(v: Int) = if (v > 0) "+$v" else "$v"

    private fun savePresets() {
        val arr = JSONArray()
        allPresets.forEach { arr.put(JSONObject().put("name", it.name).put("bass", it.bass).put("mid", it.mid).put("treble", it.treble)) }
        getSharedPreferences("nothing_eq_cfg", Context.MODE_PRIVATE).edit().putString("list", arr.toString()).apply()
    }

    private fun loadPresets() {
        val raw = getSharedPreferences("nothing_eq_cfg", Context.MODE_PRIVATE).getString("list", null) ?: return
        val arr = JSONArray(raw); allPresets.clear()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            allPresets.add(NothingPreset(o.getString("name"), o.getInt("bass"), o.getInt("mid"), o.getInt("treble")))
        }
    }
}
