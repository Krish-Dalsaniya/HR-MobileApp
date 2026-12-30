package com.company.hr_mobile_app.models

import androidx.compose.ui.graphics.Color
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.utils.DateFormatCompat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HolidayType(
    val apiValue: String,
    val displayLabel: String,
    val bgColor: Color,
    val accentColor: Color,
) {
    NATIONAL("NATIONAL", "National", Color(0xFFFEF2F2), Color(0xFFEF4444)),
    FESTIVAL("FESTIVAL", "Festival", Color(0xFFEEF2FF), Color(0xFF6366F1)),
    COMPANY("COMPANY", "Company", Color(0xFFFFFBEB), Color(0xFFF59E0B)),
}

fun parseHolidayType(raw: String?): HolidayType = when ((raw ?: "").trim().uppercase(Locale.US)) {
    "FESTIVAL" -> HolidayType.FESTIVAL
    "COMPANY" -> HolidayType.COMPANY
    else -> HolidayType.NATIONAL
}

data class HolidayRecord(
    val id: Any?,
    val name: String,
    val dateIso: String,
    val type: HolidayType,
) {
    val date: Date?
        get() = DateFormatCompat.parseIsoDate(dateIso)

    val weekdayShort: String
        get() = date?.let { DateFormatCompat.formatDate(it, "EEE") } ?: ""

    val dayPadded: String
        get() {
            val d = date ?: return "--"
            val cal = Calendar.getInstance().apply { time = d }
            return cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        }

    val monthYearUpper: String
        get() = date?.let { DateFormatCompat.formatDate(it, "MMMM yyyy").uppercase(Locale.US) } ?: "HOLIDAYS"

    companion object {
        fun fromMap(map: Map<String, Any?>): HolidayRecord {
            val rawDate = map["date"] ?: map["holiday_date"] ?: map["date_str"]
            val dateIso = parseHolidayDateIso(rawDate)
            val rawName = (map["name"] ?: map["holiday_name"] ?: map["title"] ?: "Holiday")
                .asStringOrEmpty()
                .ifEmpty { "Holiday" }
            return HolidayRecord(
                id = map["holiday_id"] ?: map["id"],
                name = rawName,
                dateIso = dateIso,
                type = parseHolidayType(map["type"]?.toString()),
            )
        }
    }
}

private fun parseHolidayDateIso(raw: Any?): String {
    if (raw == null) return ""
    val s = raw.toString().trim()
    if (s.isEmpty() || s.equals("null", ignoreCase = true)) return ""
    if (s.contains("T")) {
        val parsed = DateFormatCompat.parseIsoDateTime(s)
        if (parsed != null) return DateFormatCompat.formatDateIso(parsed)
    }
    if (Regex("^\\d{4}-\\d{2}-\\d{2}").containsMatchIn(s)) {
        return s.substring(0, 10)
    }
    val parsed = DateFormatCompat.parseIsoDateTime(s)
    if (parsed != null) return DateFormatCompat.formatDateIso(parsed)
    return if (s.length >= 10) s.substring(0, 10) else s
}
