package com.shar.pary

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate

class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("data", Context.MODE_PRIVATE)

    companion object {
        const val MAX_PAIRS = 7
        const val MAX_SLOTS = MAX_PAIRS * 2

        const val DEFAULT_BELLS_WEEKDAY = "8.30-9.15 9.25-10.10\n" +
            "10.20-11.05 11.15-12.00\n" +
            "12.55-13.40 13.50-14.35\n" +
            "14.45-15.30 15.40-16.25\n" +
            "16.35-17.20 17.30-18.15"

        const val DEFAULT_BELLS_SATURDAY = "8.30-9.15 9.25-10.10\n" +
            "10.20-11.05 11.15-12.00\n" +
            "12.10-12.55 13.05-13.50\n" +
            "14.00-14.45 14.55-15.40\n" +
            "15.50-16.35 16.45-17.30"

        const val DEFAULT_HOLIDAYS = "29.12.2026-11.01.2027\n23.03.2027-29.03.2027"
    }

    fun subject(week: Int, day: Int, slot: Int): String = p.getString("s_${week}_${day}_$slot", "") ?: ""
    fun room(week: Int, day: Int, slot: Int): String = p.getString("r_${week}_${day}_$slot", "") ?: ""

    fun setSlot(week: Int, day: Int, slot: Int, subject: String, room: String) {
        p.edit()
            .putString("s_${week}_${day}_$slot", subject.trim())
            .putString("r_${week}_${day}_$slot", room.trim())
            .apply()
    }

    fun copyWeek(from: Int, to: Int) {
        val e = p.edit()
        for (d in 1..6) for (i in 0 until MAX_SLOTS) {
            e.putString("s_${to}_${d}_$i", subject(from, d, i))
            e.putString("r_${to}_${d}_$i", room(from, d, i))
        }
        e.apply()
    }

    fun allSubjects(): List<String> {
        val set = sortedSetOf<String>(String.CASE_INSENSITIVE_ORDER)
        for (w in 0..1) for (d in 1..6) for (i in 0 until MAX_SLOTS) {
            val s = subject(w, d, i)
            if (s.isNotBlank()) set.add(s)
        }
        return set.toList()
    }

    fun note(subject: String): String = p.getString("note_" + subject.trim().lowercase(), "") ?: ""
    fun setNote(subject: String, text: String) {
        p.edit().putString("note_" + subject.trim().lowercase(), text.trim()).apply()
    }

    var parityOn: Boolean
        get() = p.getBoolean("parity_on", false)
        set(v) { p.edit().putBoolean("parity_on", v).apply() }

    private var anchor: Long
        get() {
            var a = p.getLong("anchor", Long.MIN_VALUE)
            if (a == Long.MIN_VALUE) {
                a = LocalDate.now().with(DayOfWeek.MONDAY).toEpochDay()
                p.edit().putLong("anchor", a).apply()
            }
            return a
        }
        set(v) { p.edit().putLong("anchor", v).apply() }

    fun weekType(date: LocalDate): Int {
        if (!parityOn) return 0
        val monday = date.with(DayOfWeek.MONDAY).toEpochDay()
        return Math.floorMod(Math.floorDiv(monday - anchor, 7L), 2L).toInt()
    }

    fun setThisWeekType(type: Int) {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY).toEpochDay()
        anchor = if (type == 0) monday else monday - 7
    }

    var bellsWeekday: String
        get() = p.getString("bells_wd", DEFAULT_BELLS_WEEKDAY) ?: DEFAULT_BELLS_WEEKDAY
        set(v) { p.edit().putString("bells_wd", v).apply() }

    var bellsSaturday: String
        get() = p.getString("bells_sat", DEFAULT_BELLS_SATURDAY) ?: DEFAULT_BELLS_SATURDAY
        set(v) { p.edit().putString("bells_sat", v).apply() }

    var holidays: String
        get() = p.getString("holidays", DEFAULT_HOLIDAYS) ?: DEFAULT_HOLIDAYS
        set(v) { p.edit().putString("holidays", v).apply() }

    var notifyOn: Boolean
        get() = p.getBoolean("notify_on", true)
        set(v) { p.edit().putBoolean("notify_on", v).apply() }

    var notifyMinutes: Int
        get() = p.getInt("notify_min", 5)
        set(v) { p.edit().putInt("notify_min", v).apply() }
}
