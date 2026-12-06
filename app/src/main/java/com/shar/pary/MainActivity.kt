package com.shar.pary

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.time.Duration
import java.time.LocalDateTime

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var status: Status? = null
    private var countdown: TextView? = null

    private val ticker = object : Runnable {
        override fun run() {
            val st = status
            val target = st?.target
            if (target != null) {
                val left = Duration.between(LocalDateTime.now(), target).seconds
                if (left < 0) {
                    render()
                } else {
                    countdown?.text = Engine.clock(left)
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notif.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        Alarms.refresh(this)
        render()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun render() {
        val store = Store(this)
        val now = LocalDateTime.now()
        val st = Engine.status(store, now)
        status = st

        val col = Ui.screen(this, "Пары")
        col.addView(Ui.text(this, st.header, 14f, Ui.DIM))

        val card = Ui.card(this, col)
        val titleRow = LinearLayout(this)
        titleRow.orientation = LinearLayout.HORIZONTAL
        val title = Ui.text(this, st.title + if (st.hasNote) " 📝" else "", 26f, Ui.TEXT, true)
        titleRow.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (st.room.isNotBlank()) titleRow.addView(Ui.text(this, st.room, 17f, Ui.ACCENT, true))
        card.addView(titleRow)

        val target = st.target
        countdown = null
        if (target != null) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.isBaselineAligned = true
            val cd = Ui.text(this, Engine.clock(Duration.between(now, target).seconds), 34f, Ui.ACCENT, true)
            countdown = cd
            row.addView(cd)
            val lbl = Ui.text(this, "  " + st.countdownLabel, 14f, Ui.DIM)
            row.addView(lbl)
            card.addView(row)
        }
        if (st.next.isNotBlank()) card.addView(Ui.text(this, st.next, 15f))
        if (st.hasNote) {
            val subj = st.title
            card.addView(Ui.text(this, "📝 " + store.note(subj), 14f, Ui.DIM).apply {
                setPadding(0, Ui.dp(this@MainActivity, 6), 0, 0)
                setOnClickListener { Ui.noteDialog(this@MainActivity, subj) { render() } }
            })
        }
        if (st.progress >= 0) {
            val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
            pb.max = 1000
            pb.progress = st.progress
            pb.progressDrawable = getDrawable(R.drawable.progress)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8))
            lp.topMargin = Ui.dp(this, 12)
            card.addView(pb, lp)
        }
        if (st.progressText.isNotBlank()) card.addView(Ui.text(this, st.progressText, 13f, Ui.DIM))

        if (st.holiday.isNotBlank()) {
            val h = Ui.card(this, col)
            h.addView(Ui.text(this, st.holiday, 15f))
        }

        val list = Ui.card(this, col)
        if (st.rows.isEmpty()) {
            list.addView(Ui.text(this, "Пар пока нет. Жми «Расписание» и забивай 👇", 15f, Ui.DIM))
        } else {
            list.addView(Ui.text(this, st.listTitle.uppercase(), 13f, Ui.DIM, true))
            for (r in st.rows) {
                val t = Ui.text(this, Engine.rowText(r), 16f, if (r.current) Ui.ACCENT else Ui.TEXT, r.current)
                t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8))
                t.setOnClickListener {
                    val subjects = r.subject.split(" / ")
                    if (subjects.size == 1) {
                        Ui.noteDialog(this, subjects[0]) { render() }
                    } else {
                        android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                            .setTitle("Заметка к какому?")
                            .setItems(subjects.toTypedArray()) { _, which ->
                                Ui.noteDialog(this, subjects[which]) { render() }
                            }
                            .show()
                    }
                }
                list.addView(t)
            }
            list.addView(Ui.text(this, "Нажми на пару, чтобы записать домашку", 12f, Ui.DIM))
        }

        Ui.addButton(this, col, "✏️  Расписание") { startActivity(Intent(this, ScheduleActivity::class.java)) }
        Ui.addButton(this, col, "📝  Домашка", false) { startActivity(Intent(this, NotesActivity::class.java)) }
        Ui.addButton(this, col, "⚙️  Настройки", false) { startActivity(Intent(this, SettingsActivity::class.java)) }
    }
}
