package com.company.hr_mobile_app.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateFormatCompat {
    private val isoRegex = Regex("^\\d{4}-\\d{2}-\\d{2}")
    private val slashRegex = Regex("^(\\d{2})/(\\d{2})/(\\d{4})$")

    fun formatDate(date: Date, pattern: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
        sdf.timeZone = timeZone
        return sdf.format(date)
    }

    fun formatIso(year: Int, month1Based: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)

    fun formatDateIso(date: Date): String = formatDate(date, "yyyy-MM-dd")

    fun parseIsoDate(iso: String?): Date? {
        if (iso.isNullOrBlank()) return null
        val trimmed = iso.trim()
        val datePart = if (trimmed.length >= 10 && isoRegex.containsMatchIn(trimmed)) {
            trimmed.substring(0, 10)
        } else {
            trimmed
        }
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.isLenient = false
            sdf.parse(datePart)
        } catch (_: Exception) {
            null
        }
    }

    fun parseIsoDateTime(raw: String?): Date? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US)
                sdf.isLenient = false
                if (p.endsWith("'Z'")) {
                    sdf.timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(s)
                if (parsed != null) return parsed
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun normalizeIsoDate(raw: Any?): String {
        if (raw == null) return ""
        val s = raw.toString().trim()
        if (s.isEmpty() || s.equals("null", ignoreCase = true)) return ""
        if (isoRegex.containsMatchIn(s)) return s.substring(0, 10)
        val slash = slashRegex.find(s)
        if (slash != null) {
            return "${slash.groupValues[3]}-${slash.groupValues[2]}-${slash.groupValues[1]}"
        }
        val parsed = parseIsoDateTime(s)
        if (parsed != null) return formatDateIso(parsed)
        return if (s.length >= 10) s.substring(0, 10) else s
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1Based - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun calendarOf(year: Int, month1Based: Int, day: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun stripTime(date: Date): Date {
        val cal = Calendar.getInstance()
        cal.time = date
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.time
    }

    fun istTimeZone(): TimeZone = TimeZone.getTimeZone("GMT+05:30")
}
