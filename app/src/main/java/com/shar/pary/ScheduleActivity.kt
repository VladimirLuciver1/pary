package com.shar.pary

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import java.time.LocalDate

class ScheduleActivity : Activity() {
    private lateinit var store: Store
    private var week = 0
    private var day = 1

    private class PairViews(
        val subj1: AutoCompleteTextView,
        val room1: EditText,
        val subj2: AutoCompleteTextView,
        val room2: EditText,
        val same: CheckBox
    )

    private val views = ArrayList<PairViews>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        val today = LocalDate.now()
        day = today.dayOfWeek.value.coerceAtMost(6)
        week = store.weekType(today)
        render()
    }

    override fun onPause() {
        super.onPause()
        save()
        Alarms.refresh(this)
    }

    private fun save() {
        for ((i, v) in views.withIndex()) {
            val s1 = v.subj1.text.toString()
            val r1 = v.room1.text.toString()
            store.setSlot(week, day, i * 2, s1, r1)
            if (v.same.isChecked) store.setSlot(week, day, i * 2 + 1, s1, r1)
            else store.setSlot(week, day, i * 2 + 1, v.subj2.text.toString(), v.room2.text.toString())
        }
    }

    private fun render() {
        views.clear()
        val col = Ui.screen(this, "Расписание")
        col.addView(Ui.text(this, "Пустая пара = просто не пиши ничего", 13f, Ui.DIM))

        if (store.parityOn) {
            Ui.segmented(this, col, listOf("Числитель", "Знаменатель"), week) {
                save(); week = it; render()
            }
        }
        Ui.segmented(this, col, (1..6).map { Engine.DAY_SHORT[it] }, day - 1) {
            save(); day = it + 1; render()
        }

        val bells = Engine.bellsFor(store, day)
        val subjects = store.allSubjects()
        val pairs = minOf(bells.size / 2 + bells.size % 2, Store.MAX_PAIRS)

        for (p in 0 until pairs) {
            val s1 = 2 * p
            val s2 = 2 * p + 1
            val has2 = s2 < bells.size
            val card = Ui.card(this, col)
            val time = if (has2) "${Engine.fmt(bells[s1][0])}–${Engine.fmt(bells[s2][1])}"
            else "${Engine.fmt(bells[s1][0])}–${Engine.fmt(bells[s1][1])}"
            card.addView(Ui.text(this, "${p + 1} пара · $time", 16f, Ui.TEXT, true))

            val subj1 = subjectField(subjects, store.subject(week, day, s1))
            val room1 = Ui.field(this, store.room(week, day, s1), "каб.")
            val subj2 = subjectField(subjects, store.subject(week, day, s2))
            val room2 = Ui.field(this, store.room(week, day, s2), "каб.")

            val same = CheckBox(this)
            same.text = "Обе половины одинаковые"
            same.setTextColor(Ui.DIM)
            same.buttonTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT)
            same.isChecked = store.subject(week, day, s1) == store.subject(week, day, s2) &&
                store.room(week, day, s1) == store.room(week, day, s2)

            val half1Label = if (has2) "1 пол. ${Engine.fmt(bells[s1][0])}" else ""
            val row1 = slotRow(subj1, room1)
            val label1 = Ui.text(this, half1Label, 12f, Ui.DIM)
            val label2 = Ui.text(this, if (has2) "2 пол. ${Engine.fmt(bells[s2][0])}" else "", 12f, Ui.DIM)
            val row2 = slotRow(subj2, room2)

            card.addView(label1)
            card.addView(row1)
            if (has2) {
                card.addView(same)
                card.addView(label2)
                card.addView(row2)
                fun applySame() {
                    val v = if (same.isChecked) View.GONE else View.VISIBLE
                    label1.visibility = v
                    label2.visibility = v
                    row2.visibility = v
                    if (!same.isChecked && subj2.text.isBlank()) {
                        subj2.setText(subj1.text)
                        room2.setText(room1.text)
                    }
                }
                applySame()
                same.setOnCheckedChangeListener { _, _ -> applySame() }
            } else {
                same.isChecked = true
            }
            views.add(PairViews(subj1, room1, subj2, room2, same))
        }

        Ui.gap(this, col, 8)
        Ui.addButton(this, col, "Очистить ${Engine.DAY_SHORT[day]}", false) {
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Очистить ${Engine.DAY_FULL[day].lowercase()}?")
                .setPositiveButton("Да") { _, _ ->
                    for (i in 0 until Store.MAX_SLOTS) store.setSlot(week, day, i, "", "")
                    render()
                }
                .setNegativeButton("Нет", null)
                .show()
        }
        if (store.parityOn) {
            val other = 1 - week
            val names = listOf("числитель", "знаменатель")
            Ui.addButton(this, col, "Скопировать ${names[week]} → ${names[other]}", false) {
                AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Перезаписать весь ${names[other]}?")
                    .setMessage("Все дни (${names[other]}) заменятся днями из «${names[week]}».")
                    .setPositiveButton("Да") { _, _ ->
                        save()
                        store.copyWeek(week, other)
                    }
                    .setNegativeButton("Нет", null)
                    .show()
            }
        }
    }

    private fun subjectField(subjects: List<String>, value: String): AutoCompleteTextView {
        val f = AutoCompleteTextView(this)
        f.setText(value)
        f.hint = "Предмет"
        Ui.styleField(this, f)
        f.setSingleLine(true)
        f.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        f.threshold = 1
        f.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, subjects))
        return f
    }

    private fun slotRow(subj: EditText, room: EditText): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val lp1 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(subj, lp1)
        val lp2 = LinearLayout.LayoutParams(Ui.dp(this, 84), ViewGroup.LayoutParams.WRAP_CONTENT)
        lp2.leftMargin = Ui.dp(this, 8)
        row.addView(room, lp2)
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = Ui.dp(this, 6)
        row.layoutParams = lp
        return row
    }
}
