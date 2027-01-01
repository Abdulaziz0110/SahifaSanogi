package uz.abdulaziz.quronsanoq.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import java.time.DateTimeException
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import uz.abdulaziz.quronsanoq.R

/** 1250000 -> "1 250 000" (raqamlar bo'shliq bilan). */
fun groupDigits(n: Long): String {
    val s = kotlin.math.abs(n).toString()
    val sb = StringBuilder()
    for ((i, ch) in s.withIndex()) {
        if (i > 0 && (s.length - i) % 3 == 0) sb.append('\u00A0')
        sb.append(ch)
    }
    return if (n < 0) "-$sb" else sb.toString()
}

fun groupDigits(n: Int): String = groupDigits(n.toLong())

/** "1-yanvar, juma". */
@Composable
fun uzDate(day: LocalDate, withWeekday: Boolean = true): String {
    val months = stringArrayResource(R.array.months)
    val days = stringArrayResource(R.array.weekdays)
    val base = "${day.dayOfMonth}-${months[day.monthValue - 1]}"
    return if (withWeekday) "$base, ${days[day.dayOfWeek.value - 1]}" else base
}

/** Hijriy sana (Umm al-Quro jadvali; mahalliy e'londan bir kun farq qilishi mumkin). */
@Composable
fun hijriDate(day: LocalDate): String? {
    val months = stringArrayResource(R.array.hijri_months)
    return try {
        val h = HijrahDate.from(day)
        "${h.get(ChronoField.DAY_OF_MONTH)} ${months[h.get(ChronoField.MONTH_OF_YEAR) - 1]} ${h.get(ChronoField.YEAR)}"
    } catch (e: DateTimeException) {
        null
    }
}

/** Daqiqalarni o'qiladigan ko'rinishda: "45 daq", "1 soat 5 daq". */
@Composable
fun minutesText(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0L -> stringResource(R.string.fmt_min, m.toInt())
        m == 0L -> stringResource(R.string.fmt_hours, h.toInt())
        else -> stringResource(R.string.fmt_hours_min, h.toInt(), m.toInt())
    }
}
