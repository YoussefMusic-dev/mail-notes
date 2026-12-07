package com.registry.mail.util

import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Dates {
    private val zone: ZoneId = ZoneId.systemDefault()
    private val months = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    fun startOfDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    fun endOfDay(millis: Long): Long = startOfDay(millis) + 86_400_000L - 1

    fun today(): Long = startOfDay(System.currentTimeMillis())

    fun fromParts(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month + 1, day).atStartOfDay(zone).toInstant().toEpochMilli()

    fun parts(millis: Long): Triple<Int, Int, Int> {
        val d = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return Triple(d.year, d.monthValue - 1, d.dayOfMonth)
    }

    fun fmtDate(millis: Long): String {
        val d = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        return "${d.dayOfMonth} ${months[d.monthValue - 1]} ${d.year}"
    }

    fun fmtDateShort(millis: Long): String =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US).format(Instant.ofEpochMilli(millis).atZone(zone))

    fun fmtTime(minutes: Int): String {
        val h = (minutes / 60) % 24
        val m = minutes % 60
        val suffix = if (h < 12) "ص" else "م"
        val h12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, suffix)
    }

    fun fmtDateTime(millis: Long): String {
        val t = Instant.ofEpochMilli(millis).atZone(zone)
        return "${fmtDate(millis)} - ${fmtTime(t.hour * 60 + t.minute)}"
    }

    fun fmtHijri(millis: Long): String {
        return try {
            val cal = IslamicCalendar(ULocale("ar-SA"))
            cal.timeInMillis = millis
            val d = cal.get(IslamicCalendar.DAY_OF_MONTH)
            val m = cal.get(IslamicCalendar.MONTH) + 1
            val y = cal.get(IslamicCalendar.YEAR)
            val hm = arrayOf(
                "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
            )
            "$d ${hm[m - 1]} $y هـ"
        } catch (t: Throwable) {
            ""
        }
    }

    fun monthLabel(key: String): String {
        val parts = key.split("-")
        if (parts.size != 2) return key
        val m = parts[1].toIntOrNull() ?: return key
        return "${months[(m - 1).coerceIn(0, 11)]} ${parts[0]}"
    }

    fun monthStart(offset: Int): Long {
        val now = LocalDateTime.now(zone)
        val d = now.toLocalDate().withDayOfMonth(1).minusMonths(offset.toLong())
        return d.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun nowMinutes(): Int {
        val t = LocalDateTime.now(zone)
        return t.hour * 60 + t.minute
    }
}
