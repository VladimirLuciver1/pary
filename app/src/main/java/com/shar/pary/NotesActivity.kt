package com.shar.pary

import android.app.Activity
import android.os.Bundle
import android.widget.EditText

class NotesActivity : Activity() {
    private lateinit var store: Store
    private val fields = LinkedHashMap<String, EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        render()
    }

    override fun onPause() {
        super.onPause()
        save()
        Alarms.refresh(this)
    }

    private fun save() {
        for ((s, f) in fields) store.setNote(s, f.text.toString())
    }

    private fun render() {
        fields.clear()
        val col = Ui.screen(this, "Домашка")
        val subjects = store.allSubjects()
        if (subjects.isEmpty()) {
            col.addView(Ui.text(this, "Сначала забей расписание — тут появятся предметы.", 15f, Ui.DIM))
            return
        }
        col.addView(Ui.text(this, "Сохраняется само. Предмет с заметкой помечается 📝 на виджете.", 13f, Ui.DIM))
        val withNotes = subjects.sortedBy { store.note(it).isBlank() }
        for (s in withNotes) {
            val card = Ui.card(this, col)
            card.addView(Ui.text(this, s, 17f, Ui.TEXT, true))
            val f = Ui.field(this, store.note(s), "Ничего не задали 🙌", true)
            card.addView(f)
            fields[s] = f
            if (store.note(s).isNotBlank()) {
                Ui.addButton(this, card, "Сделал ✓", false) {
                    f.setText("")
                    save()
                    render()
                }
            }
        }
    }
}
