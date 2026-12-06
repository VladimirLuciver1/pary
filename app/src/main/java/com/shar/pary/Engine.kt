package com.shar.pary

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class Lesson(
    val slot: Int,
    val pair: Int,
    val half: Int,
    val start: Int,
    val end: Int,
    val subject: String,
    val room: String
)

data class PairRow(
    val pair: Int,
    val start: Int,
    val end: Int,
    val subject: String,
    val room: String,
    val note: Boolean,
    val current: Boolean
)

data class Status(
    val title: String,
    val room: String,
    val hasNote: Boolean,
    val countdownLabel: String,
    val target: LocalDateTime?,
    val next: String,
    val progress: Int,
    val progressText: String,
    val listTitle: String,
    val rows: List<PairRow>,
    val holiday: String,
    val header: String
)

object Engine {
    val DAY_FULL = arrayOf("", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
    val DAY_SHORT = arrayOf("", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val MONTHS = arrayOf("", "января", "февраля", "марта", "апреля", "мая", "июня", "июля",
        "августа", "сентября", "октября", "ноября", "декабря")

    fun fmt(min: Int): String = "%d:%02d".format(min / 60, min % 60)

    fun hm(sec: Int): String {
        val m = (sec + 59) / 60
        return if (m >= 60) "${m / 60} ч ${m % 60} мин" else "$m мин"
    }

    fun clock(sec: Long): String {
        val s = if (sec < 0) 0 else sec
        val h = s / 3600
        val m = (s % 3600) / 60
        val ss = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, ss) else "%02d:%02d".format(m, ss)
    }

    fun plural(n: Long, one: String, few: String, many: String): String {
        val a = n % 100
        val b = n % 10
        return when {
            a in 11L..14L -> many
            b == 1L -> one
            b in 2L..4L -> few
            else -> many
        }
    }

    fun parseBells(text: String): List<IntArray> {
        val times = Regex("(\\d{1,2})[:.](\\d{2})").findAll(text)
            .map { it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt() }
            .toList()
        val res = ArrayList<IntArray>()
        var i = 0
        while (i + 1 < times.size && res.size < Store.MAX_SLOTS) {
            res.add(intArrayOf(times[i], times[i + 1]))
            i += 2
        }
        return res
    }

    fun bellsFor(store: Store, dow: Int): List<IntArray> =
        parseBells(if (dow == 6) store.bellsSaturday else store.bellsWeekday)

    fun holidays(store: Store): List<Pair<LocalDate, LocalDate>> {
        val res = ArrayList<Pair<LocalDate, LocalDate>>()
        for (line in store.holidays.lines()) {
            val d = Regex("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})").findAll(line).mapNotNull {
                try {
                    var y = it.groupValues[3].toInt()
                    if (y < 100) y += 2000
                    LocalDate.of(y, it.groupValues[2].toInt(), it.groupValues[1].toInt())
                } catch (e: Exception) {
                    null
                }
            }.toList()
            if (d.size >= 2) res.add(if (d[1].isBefore(d[0])) Pair(d[1], d[0]) else Pair(d[0], d[1]))
            else if (d.size == 1) res.add(Pair(d[0], d[0]))
        }
        return res.sortedBy { it.first.toEpochDay() }
    }

    fun isHoliday(store: Store, date: LocalDate): Boolean =
        holidays(store).any { !date.isBefore(it.first) && !date.isAfter(it.second) }

    fun lessons(store: Store, date: LocalDate): List<Lesson> {
        val dow = date.dayOfWeek.value
        if (dow == 7 || isHoliday(store, date)) return emptyList()
        val week = store.weekType(date)
        val bells = bellsFor(store, dow)
        val res = ArrayList<Lesson>()
        for (i in bells.indices) {
            val s = store.subject(week, dow, i)
            if (s.isBlank()) continue
            res.add(Lesson(i, i / 2 + 1, i % 2, bells[i][0], bells[i][1], s, store.room(week, dow, i)))
        }
        return res
    }

    fun nextStudyDay(store: Store, from: LocalDate): Pair<LocalDate, List<Lesson>>? {
        for (k in 1..60) {
            val d = from.plusDays(k.toLong())
            val l = lessons(store, d)
            if (l.isNotEmpty()) return Pair(d, l)
        }
        return null
    }

    fun dayRef(today: LocalDate, date: LocalDate): String = when (date) {
        today -> "Сегодня"
        today.plusDays(1) -> "Завтра"
        else -> "${DAY_SHORT[date.dayOfWeek.value]} %02d.%02d".format(date.dayOfMonth, date.monthValue)
    }

    fun pairRows(store: Store, lessons: List<Lesson>, nowSec: Int?): List<PairRow> =
        lessons.groupBy { it.pair }.toSortedMap().map { (p, ls) ->
            val subj = ls.map { it.subject }.distinct().joinToString(" / ")
            val room = ls.map { it.room }.filter { it.isNotBlank() }.distinct().joinToString("/")
            val start = ls.minOf { it.start }
            val end = ls.maxOf { it.end }
            val note = ls.any { store.note(it.subject).isNotBlank() }
            val cur = nowSec != null && nowSec >= start * 60 && nowSec < end * 60
            PairRow(p, start, end, subj, room, note, cur)
        }

    fun roomText(room: String): String = if (room.isBlank()) "" else "каб. $room"

    private fun withRoom(subject: String, room: String): String =
        if (room.isBlank()) subject else "$subject · каб. $room"

    fun holidayLine(store: Store, today: LocalDate): String {
        val hs = holidays(store)
        val cur = hs.firstOrNull { !today.isBefore(it.first) && !today.isAfter(it.second) }
        if (cur != null) {
            val left = ChronoUnit.DAYS.between(today, cur.second) + 1
            return "🏖 Каникулы! Ещё $left ${plural(left, "день", "дня", "дней")} (до %02d.%02d)"
                .format(cur.second.dayOfMonth, cur.second.monthValue)
        }
        val nxt = hs.firstOrNull { it.first.isAfter(today) } ?: return ""
        val n = ChronoUnit.DAYS.between(today, nxt.first)
        return "🏖 До каникул $n ${plural(n, "день", "дня", "дней")}"
    }

    fun firstLine(first: Lesson): String =
        if (first.pair > 1) "${if (first.pair == 2) "ко" else "к"} ${first.pair} паре (${fmt(first.start)}) 😴" else "к ${fmt(first.start)}"

    fun status(store: Store, now: LocalDateTime): Status {
        val today = now.toLocalDate()
        val nowSec = now.toLocalTime().toSecondOfDay()
        val dow = today.dayOfWeek.value
        val header = buildString {
            append("${DAY_FULL[dow]}, ${today.dayOfMonth} ${MONTHS[today.monthValue]}")
            if (store.parityOn) append(if (store.weekType(today) == 0) " · числитель" else " · знаменатель")
        }
        val holiday = holidayLine(store, today)
        val l = lessons(store, today)
        val nd by lazy { nextStudyDay(store, today) }

        fun nextDayText(): String {
            val n = nd ?: return "Расписание пустое — забей пары в приложении"
            val f = n.second.first()
            return "${dayRef(today, n.first)} ${firstLine(f)}: ${withRoom(f.subject, f.room)}"
        }

        fun nextDayList(): Pair<String, List<PairRow>> {
            val n = nd ?: return Pair("", emptyList())
            return Pair(dayRef(today, n.first), pairRows(store, n.second, null))
        }

        if (l.isEmpty()) {
            val title = when {
                isHoliday(store, today) -> "Каникулы 🎉"
                dow == 7 -> "Выходной 😎"
                else -> "Сегодня пар нет 😎"
            }
            val (lt, rows) = nextDayList()
            return Status(title, "", false, "", null, nextDayText(), -1, "", lt, rows, holiday, header)
        }

        val first = l.first()
        val last = l.last()
        val total = l.map { it.pair }.distinct().size
        val todayRows = pairRows(store, l, nowSec)

        if (nowSec < first.start * 60) {
            val title = if (first.pair > 1) "Можно спать 😴" else "Скоро пары"
            val label = if (first.pair > 1) "до ${first.pair} пары" else "до начала"
            return Status(
                title, "", false, label, today.atTime(first.start / 60, first.start % 60),
                "Первая: ${withRoom(first.subject, first.room)}",
                0, "Сегодня $total ${plural(total.toLong(), "пара", "пары", "пар")} · ${fmt(first.start)}–${fmt(last.end)}",
                "Сегодня", todayRows, holiday, header
            )
        }

        if (nowSec >= last.end * 60) {
            val (lt, rows) = nextDayList()
            return Status(
                "Пары всё 🎉", "", false, "", null, nextDayText(),
                -1, "", lt, rows, holiday, header
            )
        }

        val progress = ((nowSec - first.start * 60) * 1000L / ((last.end - first.start) * 60L).coerceAtLeast(1L)).toInt()
            .coerceIn(0, 1000)
        val done = todayRows.count { it.end * 60 <= nowSec }
        val progressText = "Пар: $done из $total · до конца ${hm(last.end * 60 - nowSec)}"

        val cur = l.firstOrNull { nowSec >= it.start * 60 && nowSec < it.end * 60 }
        if (cur != null) {
            val nextL = l.firstOrNull { it.start >= cur.end }
            val next = if (nextL == null) "Это последняя 🙌" else {
                val gap = nextL.start - cur.end
                val sameSubj = nextL.subject.equals(cur.subject, ignoreCase = true)
                val prefix = when {
                    gap >= 60 -> "После окна: "
                    gap >= 30 -> "После большой перемены: "
                    sameSubj -> "Дальше снова: "
                    else -> "Дальше: "
                }
                prefix + withRoom(nextL.subject, nextL.room)
            }
            val label = if (cur == last) "до конца пар" else "до перемены"
            return Status(
                cur.subject, roomText(cur.room), store.note(cur.subject).isNotBlank(),
                label, today.atTime(cur.end / 60, cur.end % 60), next,
                progress, progressText, "Сегодня", todayRows, holiday, header
            )
        }

        val nextL = l.first { it.start * 60 > nowSec }
        val prevEnd = l.last { it.end * 60 <= nowSec }.end
        val gap = nextL.start - prevEnd
        val title = when {
            gap >= 60 -> "Окно ☕"
            gap >= 30 -> "Большая перемена 🍔"
            else -> "Перемена"
        }
        val noteMark = if (store.note(nextL.subject).isNotBlank()) " 📝" else ""
        return Status(
            title, "", false, "до пары", today.atTime(nextL.start / 60, nextL.start % 60),
            "Дальше: ${withRoom(nextL.subject, nextL.room)}$noteMark",
            progress, progressText, "Сегодня", todayRows, holiday, header
        )
    }

    fun rowText(r: PairRow): String {
        val sb = StringBuilder()
        sb.append(if (r.current) "▶ " else "")
        sb.append("${r.pair}  ${fmt(r.start)}  ${r.subject}")
        if (r.room.isNotBlank()) sb.append(" · ${r.room}")
        if (r.note) sb.append(" 📝")
        return sb.toString()
    }
}
