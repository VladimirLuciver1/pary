package com.shar.pary

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object Ui {
    const val BG = 0xFF111317.toInt()
    const val CARD = 0xFF1C2027.toInt()
    const val FIELD = 0xFF262B34.toInt()
    const val ACCENT = 0xFF8AA4FF.toInt()
    const val ACCENT_DARK = 0xFF2E3A5C.toInt()
    const val TEXT = 0xFFECEFF4.toInt()
    const val DIM = 0xFF98A1AE.toInt()

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun rounded(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
        }

    fun screen(a: Activity, title: String): LinearLayout {
        val scroll = ScrollView(a)
        scroll.setBackgroundColor(BG)
        scroll.isFillViewport = true
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(a, 16), dp(a, 20), dp(a, 16), dp(a, 32))
        scroll.addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        a.setContentView(scroll)
        if (title.isNotEmpty()) col.addView(text(a, title, 26f, TEXT, true))
        return col
    }

    fun text(c: Context, s: String, size: Float = 16f, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(c).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun card(c: Context, parent: LinearLayout): LinearLayout {
        val card = LinearLayout(c)
        card.orientation = LinearLayout.VERTICAL
        card.background = rounded(CARD, dp(c, 18).toFloat())
        card.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(c, 12)
        parent.addView(card, lp)
        return card
    }

    fun button(c: Context, s: String, primary: Boolean = true, onClick: () -> Unit): Button =
        Button(c).apply {
            text = s
            isAllCaps = false
            textSize = 15f
            setTextColor(if (primary) BG else TEXT)
            background = rounded(if (primary) ACCENT else FIELD, dp(c, 14).toFloat())
            stateListAnimator = null
            setPadding(dp(c, 12), 0, dp(c, 12), 0)
            setOnClickListener { onClick() }
        }

    fun addButton(c: Context, parent: LinearLayout, s: String, primary: Boolean = true, onClick: () -> Unit): Button {
        val b = button(c, s, primary, onClick)
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 50))
        lp.topMargin = dp(c, 10)
        parent.addView(b, lp)
        return b
    }

    fun styleField(c: Context, e: EditText) {
        e.setTextColor(TEXT)
        e.setHintTextColor(0xFF6B7380.toInt())
        e.textSize = 15f
        e.background = rounded(FIELD, dp(c, 10).toFloat())
        e.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8))
    }

    fun field(c: Context, value: String, hint: String, multiline: Boolean = false): EditText =
        EditText(c).apply {
            setText(value)
            this.hint = hint
            styleField(c, this)
            if (multiline) {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                minLines = 2
                gravity = Gravity.TOP or Gravity.START
            } else {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                setSingleLine(true)
            }
        }

    fun gap(c: Context, parent: LinearLayout, h: Int) {
        parent.addView(View(c), LinearLayout.LayoutParams(1, dp(c, h)))
    }

    fun segmented(c: Context, parent: LinearLayout, labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        val row = LinearLayout(c)
        row.orientation = LinearLayout.HORIZONTAL
        for ((i, s) in labels.withIndex()) {
            val b = Button(c)
            b.text = s
            b.isAllCaps = false
            b.textSize = 14f
            b.stateListAnimator = null
            b.setPadding(0, 0, 0, 0)
            b.setTextColor(if (i == selected) BG else TEXT)
            b.background = rounded(if (i == selected) ACCENT else FIELD, dp(c, 12).toFloat())
            b.setOnClickListener { onPick(i) }
            val lp = LinearLayout.LayoutParams(0, dp(c, 42), 1f)
            if (i > 0) lp.leftMargin = dp(c, 6)
            row.addView(b, lp)
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(c, 10)
        parent.addView(row, lp)
    }

    fun noteDialog(a: Activity, subject: String, onDone: () -> Unit) {
        val store = Store(a)
        val e = field(a, store.note(subject), "Что задали?", true)
        e.minLines = 4
        val box = LinearLayout(a)
        box.setPadding(dp(a, 20), dp(a, 8), dp(a, 20), 0)
        box.addView(e, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("📝 $subject")
            .setView(box)
            .setPositiveButton("Сохранить") { _, _ ->
                store.setNote(subject, e.text.toString())
                Alarms.refresh(a)
                onDone()
            }
            .setNeutralButton("Сделал ✓") { _, _ ->
                store.setNote(subject, "")
                Alarms.refresh(a)
                onDone()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
