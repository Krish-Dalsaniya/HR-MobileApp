package com.company.hr_mobile_app.models

import androidx.compose.ui.graphics.Color
import com.company.hr_mobile_app.data.network.firstNonEmpty
import com.company.hr_mobile_app.utils.DateFormatCompat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class AttendanceCode {
    PRESENT,
    LATE,
    HALF_DAY,
    UNKNOWN,
    ABSENT,
    LEAVE,
    OFF,
    FUTURE,
}

data class AttendanceBadgeStyle(
    val shortCode: String,
    val fullLabel: String,
    val bgColor: Color,
    val textColor: Color,
)

fun badgeStyleFor(code: AttendanceCode): AttendanceBadgeStyle = when (code) {
    AttendanceCode.PRESENT -> AttendanceBadgeStyle(
        shortCode = "P",
        fullLabel = "PRESENT",
        bgColor = Color(0xFFDCFCE7),
        textColor = Color(0xFF15803D),
    )
    AttendanceCode.LATE -> AttendanceBadgeStyle(
        shortCode = "LT",
        fullLabel = "LATE",
        bgColor = Color(0xFFFEF3C7),
        textColor = Color(0xFFB45309),
    )
    AttendanceCode.HALF_DAY -> AttendanceBadgeStyle(
        shortCode = "HD",
        fullLabel = "HALF DAY",
        bgColor = Color(0xFFEDE9FE),
        textColor = Color(0xFF6D28D9),
    )
    AttendanceCode.UNKNOWN -> AttendanceBadgeStyle(
        shortCode = "?",
        fullLabel = "UNKNOWN",
        bgColor = Color(0xFFFFE4E6),
        textColor = Color(0xFFE11D48),
    )
    AttendanceCode.ABSENT -> AttendanceBadgeStyle(
        shortCode = "A",
        fullLabel = "ABSENT",
        bgColor = Color(0xFFFEE2E2),
        textColor = Color(0xFFDC2626),
    )
    AttendanceCode.LEAVE -> AttendanceBadgeStyle(
        shortCode = "L",
        fullLabel = "ON LEAVE",
        bgColor = Color(0xFFDBEAFE),
        textColor = Color(0xFF1D4ED8),
    )
    AttendanceCode.OFF -> AttendanceBadgeStyle(
        shortCode = "OFF",
        fullLabel = "WEEK OFF",
        bgColor = Color(0xFFF1F5F9),
        textColor = Color(0xFF475569),
    )
    AttendanceCode.FUTURE -> AttendanceBadgeStyle(
        shortCode = "-",
        fullLabel = "UPCOMING",
        bgColor = Color(0xFFF8FAFC),
        textColor = Color(0xFF94A3B8),
    )
}

fun parseAttendanceCode(rawStatus: String?, isLateFlag: Boolean = false): AttendanceCode {
    val s = (rawStatus ?: "").trim().lowercase(Locale.US)
    if (s.isEmpty() || s == "?" || s == "unknown" || s == "na" || s == "n/a") {
        return if (isLateFlag) AttendanceCode.LATE else AttendanceCode.UNKNOWN
    }
    if (s == "off" ||
        s == "wo" ||
        s == "week off" ||
        s == "weekoff" ||
        s == "weekly off" ||
        s == "holiday" ||
        s == "h"
    ) {
        return AttendanceCode.OFF
    }
    if (s.contains("half") || s == "hd") return AttendanceCode.HALF_DAY
    if (s.contains("late") || s == "lt" || isLateFlag) return AttendanceCode.LATE
    if (s.contains("leave") || s == "l" || s == "lv" || s == "cl" || s == "sl" || s == "el") {
        return AttendanceCode.LEAVE
    }
    if (s == "absent" || s == "a" || s == "ab") return AttendanceCode.ABSENT
    if (s == "present" || s == "p" || s == "pr") return AttendanceCode.PRESENT
    return AttendanceCode.UNKNOWN
}

data class AttendanceEmployee(
    val key: String,
    val code: String,
    val name: String,
    val company: String,
    val department: String,
) {
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "?"
            if (parts.size == 1) {
                return parts[0].take(2).uppercase(Locale.US)
            }
            return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
        }

    companion object {
        fun fromMap(map: Map<String, Any?>): AttendanceEmployee {
            val code = firstNonEmpty(
                listOf(
                    map["empcode"],
                    map["emp_code"],
                    map["employee_code"],
                    map["code"],
                    map["biometric_code"],
                    map["employee_id"],
                    map["id"],
                ),
            )
            val name = firstNonEmpty(
                listOf(
                    map["full_name"],
                    map["emp_name"],
                    map["employee_name"],
                    map["name"],
                ),
                fallback = "Employee",
            )
            val company = firstNonEmpty(
                listOf(
                    map["company_name"],
                    map["company"],
                    map["branch_name"],
                    map["branch"],
                ),
            )
            val department = firstNonEmpty(
                listOf(
                    map["department_name"],
                    map["department"],
                    map["dept_name"],
                    map["dept"],
                ),
            )
            val key = if (code.isNotEmpty()) "code:$code" else "name:${name.lowercase(Locale.US)}"
            return AttendanceEmployee(
                key = key,
                code = code.ifEmpty { "-" },
                name = name,
                company = company,
                department = department,
            )
        }
    }
}

data class AttendanceLogEntry(
    val employeeKey: String,
    val code: String,
    val name: String,
    val company: String,
    val department: String,
    val dateIso: String,
    val statusCode: AttendanceCode,
    val rawStatus: String,
    val clockIn: String,
    val clockOut: String,
    val workHours: String,
    val late: String,
    val early: String,
    val breakTime: String,
    val ot: String,
) {
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "?"
            if (parts.size == 1) return parts[0].take(2).uppercase(Locale.US)
            return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
        }

    val hasNonZeroLate: Boolean
        get() = late != "00:00" && late != "--:--" && late.isNotEmpty()

    companion object {
        fun fromMap(map: Map<String, Any?>): AttendanceLogEntry {
            val emp = AttendanceEmployee.fromMap(map)
            val dateIso = DateFormatCompat.normalizeIsoDate(
                map["date_str"] ?: map["att_date"] ?: map["attendance_date"] ?: map["date"],
            )
            val lateFormatted = formatDurationHHMM(
                map["late_time"] ?: map["late_in"] ?: map["late_by"] ?: map["late_minutes"] ?: map["late"],
            )
            val isLateNonZero = lateFormatted != "00:00"
            val rawStatus = firstNonEmpty(
                listOf(map["status"], map["att_status"], map["remark"]),
            )
            val statusCode = parseAttendanceCode(rawStatus, isLateFlag = isLateNonZero)

            return AttendanceLogEntry(
                employeeKey = emp.key,
                code = emp.code,
                name = emp.name,
                company = emp.company,
                department = emp.department,
                dateIso = dateIso,
                statusCode = statusCode,
                rawStatus = rawStatus,
                clockIn = formatClockTime(
                    map["in_time"] ?: map["clock_in"] ?: map["check_in"] ?: map["first_in"] ?: map["inTime"],
                ),
                clockOut = formatClockTime(
                    map["out_time"] ?: map["clock_out"] ?: map["check_out"] ?: map["last_out"] ?: map["outTime"],
                ),
                workHours = formatDurationHHMM(
                    map["work_time"] ?: map["work_hours"] ?: map["working_hours"] ?: map["total_hours"],
                ),
                late = lateFormatted,
                early = formatDurationHHMM(
                    map["early_time"] ?: map["early_out"] ?: map["early_by"] ?: map["early_minutes"] ?: map["early"],
                ),
                breakTime = formatDurationHHMM(
                    map["break_time"] ?: map["break_hours"] ?: map["break_minutes"] ?: map["break"],
                ),
                ot = formatDurationHHMM(
                    map["ot_time"] ?: map["overtime"] ?: map["ot_hours"] ?: map["ot_minutes"] ?: map["ot"],
                ),
            )
        }

        fun synthetic(
            employee: AttendanceEmployee,
            dateIso: String,
            statusCode: AttendanceCode,
        ): AttendanceLogEntry = AttendanceLogEntry(
            employeeKey = employee.key,
            code = employee.code,
            name = employee.name,
            company = employee.company,
            department = employee.department,
            dateIso = dateIso,
            statusCode = statusCode,
            rawStatus = badgeStyleFor(statusCode).fullLabel,
            clockIn = "--:--",
            clockOut = "--:--",
            workHours = "00:00",
            late = "00:00",
            early = "00:00",
            breakTime = "00:00",
            ot = "00:00",
        )
    }
}

fun formatClockTime(raw: Any?): String {
    if (raw == null) return "--:--"
    val s = raw.toString().trim()
    if (s.isEmpty() || s == "-" || s == "--:--" || s == "00:00" || s == "00:00:00" || s.equals("null", ignoreCase = true)) {
        return "--:--"
    }
    if (Regex("^\\d{1,2}:\\d{2}\\s*(AM|PM)$", RegexOption.IGNORE_CASE).matches(s)) {
        return s.uppercase(Locale.US)
    }
    val hm = Regex("^(\\d{1,2}):(\\d{2})(?::\\d{2})?$").find(s)
    if (hm != null) {
        val h = hm.groupValues[1].toIntOrNull() ?: 0
        val m = hm.groupValues[2].toIntOrNull() ?: 0
        if (h in 0..23 && m in 0..59) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
            }
            return DateFormatCompat.formatDate(cal.time, "hh:mm a")
        }
    }
    val dt = DateFormatCompat.parseIsoDateTime(s)
    if (dt != null) {
        return DateFormatCompat.formatDate(dt, "hh:mm a")
    }
    return s
}

fun formatDurationHHMM(raw: Any?): String {
    if (raw == null) return "00:00"
    if (raw is Number) {
        val totalMins = raw.toDouble().roundToInt()
        if (totalMins <= 0) return "00:00"
        val h = totalMins / 60
        val m = totalMins % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }
    val s = raw.toString().trim()
    if (s.isEmpty() || s == "-" || s == "--:--" || s.equals("null", ignoreCase = true)) {
        return "00:00"
    }
    val hm = Regex("^(\\d{1,3}):(\\d{2})(?::\\d{2})?$").find(s)
    if (hm != null) {
        val h = hm.groupValues[1].padStart(2, '0')
        val m = hm.groupValues[2]
        return "$h:$m"
    }
    val mins = s.toIntOrNull()
    if (mins != null) {
        if (mins <= 0) return "00:00"
        val h = mins / 60
        val m = mins % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }
    return s
}
