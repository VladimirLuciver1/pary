package com.shar.pary

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import java.time.LocalDate

class SettingsActivity : Activity() {
    private lateinit var store: Store
    private var bellsWd: EditText? = null
    private var bellsSat: EditText? = null
    private var holidays: EditText? = null
    private var minutes: EditText? = null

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
        bellsWd?.let { if (Engine.parseBells(it.text.toString()).isNotEmpty()) store.bellsWeekday = it.text.toString() }
        bellsSat?.let { if (Engine.parseBells(it.text.toString()).isNotEmpty()) store.bellsSaturday = it.text.toString() }
        holidays?.let { store.holidays = it.text.toString() }
        minutes?.let { m -> m.text.toString().trim().toIntOrNull()?.let { store.notifyMinutes = it.coerceIn(0, 120) } }
    }

    private fun sw(text: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch {
        val s = Switch(this)
        s.text = text
        s.textSize = 16f
        s.setTextColor(Ui.TEXT)
        s.isChecked = checked
        s.thumbTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT)
        s.setOnCheckedChangeListener { _, v -> onChange(v) }
        return s
    }

    private fun render() {
        val col = Ui.screen(this, "Настройки")

        val parity = Ui.card(this, col)
        parity.addView(sw("Числитель / знаменатель", store.parityOn) {
            save(); store.parityOn = it; render()
        })
        if (store.parityOn) {
            parity.addView(Ui.text(this, "Эта неделя:", 14f, Ui.DIM).apply { setPadding(0, Ui.dp(context, 8), 0, 0) })
            Ui.segmented(this, parity, listOf("Числитель", "Знаменатель"), store.weekType(LocalDate.now())) {
                save(); store.setThisWeekType(it); render()
            }
        } else {
            parity.addView(Ui.text(this, "Выключено — одно расписание на все недели", 13f, Ui.DIM))
        }

        val notif = Ui.card(this, col)
        notif.addView(sw("Уведомлять перед парой", store.notifyOn) { store.notifyOn = it })
        notif.addView(Ui.text(this, "За сколько минут:", 14f, Ui.DIM).apply { setPadding(0, Ui.dp(context, 8), 0, Ui.dp(context, 4)) })
        val m = Ui.field(this, store.notifyMinutes.toString(), "5")
        m.inputType = InputType.TYPE_CLASS_NUMBER
        notif.addView(m)
        minutes = m

        val bells = Ui.card(this, col)
        bells.addView(Ui.text(this, "Звонки Пн–Пт", 17f, Ui.TEXT, true))
        bells.addView(Ui.text(this, "Одна пара на строку: начало-конец 1 половины, начало-конец 2-й", 12f, Ui.DIM))
        val wd = Ui.field(this, store.bellsWeekday, "8.30-9.15 9.25-10.10", true)
        wd.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        bells.addView(wd)
        bellsWd = wd
        bells.addView(Ui.text(this, "Звонки в субботу", 17f, Ui.TEXT, true).apply { setPadding(0, Ui.dp(context, 12), 0, 0) })
        bells.addView(Ui.text(this, "Пока поставил без большой перемены — поправь, когда узнаешь", 12f, Ui.DIM))
        val sat = Ui.field(this, store.bellsSaturday, "8.30-9.15 9.25-10.10", true)
        sat.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        bells.addView(sat)
        bellsSat = sat
        Ui.addButton(this, bells, "Вернуть звонки по умолчанию", false) {
            wd.setText(Store.DEFAULT_BELLS_WEEKDAY)
            sat.setText(Store.DEFAULT_BELLS_SATURDAY)
        }

        val hol = Ui.card(this, col)
        hol.addView(Ui.text(this, "Каникулы", 17f, Ui.TEXT, true))
        hol.addView(Ui.text(this, "По одной на строку: 29.12.2026-11.01.2027", 12f, Ui.DIM))
        val h = Ui.field(this, store.holidays, "дд.мм.гггг-дд.мм.гггг", true)
        h.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        hol.addView(h)
        holidays = h

        val fix = Ui.card(this, col)
        fix.addView(Ui.text(this, "Чтобы виджет не засыпал (Poco / MIUI)", 17f, Ui.TEXT, true))
        fix.addView(Ui.text(this, "Сделай все три пункта один раз после установки", 12f, Ui.DIM))
        Ui.addButton(this, fix, "1. Автозапуск → включить «Пары»") { openAutostart() }
        val pm = getSystemService(PowerManager::class.java)
        val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)
        Ui.addButton(this, fix, if (batteryOk) "2. Батарея: уже без ограничений ✓" else "2. Батарея → без ограничений", !batteryOk) {
            openBattery()
        }
        Ui.addButton(this, fix, "3. Настройки приложения (уведомления, «Нет ограничений»)", false) { openAppDetails() }
        if (!Alarms.canExact(this) && Build.VERSION.SDK_INT >= 31) {
            Ui.addButton(this, fix, "Разрешить точные будильники") {
                tryStart(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun tryStart(i: Intent): Boolean = try {
        startActivity(i)
        true
    } catch (e: Exception) {
        false
    }

    private fun openAutostart() {
        val variants = listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            ComponentName("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity")
        )
        for (c in variants) {
            val i = Intent().setComponent(c).putExtra("package_name", packageName)
                .putExtra("package_label", getString(R.string.app_name))
            if (tryStart(i)) return
        }
        Toast.makeText(this, "Найди «Автозапуск» в настройках приложения", Toast.LENGTH_LONG).show()
        openAppDetails()
    }

    private fun openBattery() {
        if (!tryStart(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))) {
            openAppDetails()
        }
    }

    private fun openAppDetails() {
        tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }
}
