package com.shar.pary

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Alarms.refresh(context)
    }

    override fun onEnabled(context: Context) {
        Alarms.refresh(context)
    }

    companion object {
        private val ROWS = intArrayOf(
            R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6, R.id.w_row7
        )

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = build(context)
            for (id in ids) manager.updateAppWidget(id, views)
        }

        private fun build(context: Context): RemoteViews {
            val store = Store(context)
            val now = LocalDateTime.now()
            val st = Engine.status(store, now)
            val v = RemoteViews(context.packageName, R.layout.widget)
            val accent = context.getColor(R.color.accent)
            val text = context.getColor(R.color.text)
            val dim = context.getColor(R.color.dim)

            v.setTextViewText(R.id.w_title, st.title + if (st.hasNote) " 📝" else "")
            v.setTextViewText(R.id.w_room, st.room)

            val target = st.target
            if (target != null) {
                val targetMs = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val base = SystemClock.elapsedRealtime() + (targetMs - System.currentTimeMillis())
                v.setViewVisibility(R.id.w_cd_box, View.VISIBLE)
                v.setChronometer(R.id.w_cd, base, null, true)
                v.setChronometerCountDown(R.id.w_cd, true)
                v.setTextViewText(R.id.w_cd_label, st.countdownLabel)
            } else {
                v.setChronometer(R.id.w_cd, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.w_cd_box, View.GONE)
            }

            v.setTextViewText(R.id.w_next, st.next)
            v.setViewVisibility(R.id.w_next, if (st.next.isBlank()) View.GONE else View.VISIBLE)

            if (st.progress >= 0) {
                v.setViewVisibility(R.id.w_progress, View.VISIBLE)
                v.setProgressBar(R.id.w_progress, 1000, st.progress, false)
            } else {
                v.setViewVisibility(R.id.w_progress, View.GONE)
            }
            v.setTextViewText(R.id.w_progress_text, st.progressText)
            v.setViewVisibility(R.id.w_progress_text, if (st.progressText.isBlank()) View.GONE else View.VISIBLE)

            v.setTextViewText(R.id.w_list_header, st.listTitle.uppercase())
            v.setViewVisibility(R.id.w_list_header, if (st.rows.isEmpty()) View.GONE else View.VISIBLE)
            for (i in ROWS.indices) {
                val id = ROWS[i]
                if (i < st.rows.size) {
                    val r = st.rows[i]
                    v.setViewVisibility(id, View.VISIBLE)
                    v.setTextViewText(id, Engine.rowText(r))
                    v.setTextColor(id, if (r.current) accent else text)
                } else {
                    v.setViewVisibility(id, View.GONE)
                }
            }

            v.setTextViewText(R.id.w_holiday, st.holiday)
            v.setTextColor(R.id.w_holiday, dim)
            v.setViewVisibility(R.id.w_holiday, if (st.holiday.isBlank()) View.GONE else View.VISIBLE)

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.w_root, open)
            return v
        }
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Alarms.ACTION_NOTIFY) {
            Notif.show(
                context,
                intent.getStringExtra("title") ?: "",
                intent.getStringExtra("text") ?: ""
            )
        }
        Alarms.refresh(context)
    }
}

object Notif {
    const val CHANNEL = "pairs"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, "Скоро пара", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "Напоминание перед началом пары"
        nm.createNotificationChannel(ch)
    }

    fun show(context: Context, title: String, text: String) {
        if (title.isBlank()) return
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text.lineSequence().firstOrNull() ?: "")
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java).notify(100, n)
        } catch (e: SecurityException) {
        }
    }
}

object Alarms {
    const val ACTION_TICK = "com.shar.pary.TICK"
    const val ACTION_NOTIFY = "com.shar.pary.NOTIFY"

    fun refresh(context: Context) {
        WidgetProvider.updateAll(context)
        scheduleTick(context)
        scheduleNotify(context)
    }

    private fun millis(t: LocalDateTime): Long = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun scheduleTick(context: Context) {
        val store = Store(context)
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val candidates = ArrayList<LocalDateTime>()
        candidates.add(today.plusDays(1).atStartOfDay().plusSeconds(5))
        val l = Engine.lessons(store, today)
        for (x in l) {
            candidates.add(today.atTime(x.start / 60, x.start % 60))
            candidates.add(today.atTime(x.end / 60, x.end % 60))
        }
        if (l.isNotEmpty()) {
            val dayStart = today.atTime(l.first().start / 60, l.first().start % 60)
            val dayEnd = today.atTime(l.last().end / 60, l.last().end % 60)
            if (now.isAfter(dayStart) && now.isBefore(dayEnd)) candidates.add(now.plusMinutes(3))
        }
        val next = candidates.filter { it.isAfter(now) }.minByOrNull { millis(it) } ?: return
        set(context, ACTION_TICK, 10, millis(next), null, null)
    }

    private fun scheduleNotify(context: Context) {
        val store = Store(context)
        if (!store.notifyOn) {
            cancel(context, ACTION_NOTIFY, 11)
            return
        }
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val before = store.notifyMinutes.toLong().coerceIn(0L, 120L)
        for (k in 0..14) {
            val date = today.plusDays(k.toLong())
            val l = Engine.lessons(store, date)
            for (x in l) {
                val prev = l.firstOrNull { it.slot == x.slot - 1 && it.pair == x.pair }
                if (prev != null && prev.subject.equals(x.subject, ignoreCase = true)) continue
                val startAt = date.atTime(x.start / 60, x.start % 60)
                val fireAt = startAt.minusMinutes(before)
                if (!fireAt.isAfter(now)) continue
                val title = if (before > 0) "Через $before мин: ${x.subject}" else "Начинается: ${x.subject}"
                val sb = StringBuilder()
                sb.append("${x.pair} пара · ${Engine.fmt(x.start)}")
                if (x.room.isNotBlank()) sb.append(" · каб. ${x.room}")
                val note = store.note(x.subject)
                if (note.isNotBlank()) sb.append("\n📝 ").append(note)
                set(context, ACTION_NOTIFY, 11, millis(fireAt), title, sb.toString())
                return
            }
        }
    }

    private fun intent(context: Context, action: String, code: Int, title: String?, text: String?): PendingIntent {
        val i = Intent(context, TickReceiver::class.java).setAction(action)
        if (title != null) i.putExtra("title", title)
        if (text != null) i.putExtra("text", text)
        return PendingIntent.getBroadcast(
            context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancel(context: Context, action: String, code: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(intent(context, action, code, null, null))
    }

    fun canExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun set(context: Context, action: String, code: Int, at: Long, title: String?, text: String?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = intent(context, action, code, title, text)
        try {
            if (canExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
