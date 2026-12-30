package com.company.hr_mobile_app.models

import androidx.compose.ui.graphics.Color
import com.company.hr_mobile_app.data.network.firstNonEmpty
import com.company.hr_mobile_app.utils.DateFormatCompat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

enum class LeaveStatus {
    APPROVED,
    PENDING,
    REJECTED,
    CANCELLED,
}

data class LeaveStatusStyle(
    val label: String,
    val bgColor: Color,
    val textColor: Color,
    val dotColor: Color,
)

fun parseLeaveStatus(raw: String?): LeaveStatus {
    val s = (raw ?: "").trim().lowercase(Locale.US)
    return when {
        s == "approved" || s == "approve" -> LeaveStatus.APPROVED
        s == "rejected" || s == "reject" || s == "declined" -> LeaveStatus.REJECTED
        s == "cancelled" || s == "canceled" -> LeaveStatus.CANCELLED
        else -> LeaveStatus.PENDING
    }
}

fun leaveStatusStyle(status: LeaveStatus): LeaveStatusStyle = when (status) {
    LeaveStatus.APPROVED -> LeaveStatusStyle(
        label = "APPROVED",
        bgColor = Color(0xFFDCFCE7),
        textColor = Color(0xFF15803D),
        dotColor = Color(0xFF34D399),
    )
    LeaveStatus.PENDING -> LeaveStatusStyle(
        label = "PENDING",
        bgColor = Color(0xFFFEF3C7),
        textColor = Color(0xFFB45309),
        dotColor = Color(0xFFFBBF24),
    )
    LeaveStatus.REJECTED -> LeaveStatusStyle(
        label = "REJECTED",
        bgColor = Color(0xFFFFE4E6),
        textColor = Color(0xFFE11D48),
        dotColor = Color(0xFFF472B6),
    )
    LeaveStatus.CANCELLED -> LeaveStatusStyle(
        label = "CANCELLED",
        bgColor = Color(0xFFF1F5F9),
        textColor = Color(0xFF475569),
        dotColor = Color(0xFFCBD5E1),
    )
}

data class LeaveTypeMeta(
    val code: String,
    val displayName: String,
    val bgColor: Color,
    val accentColor: Color,
)

fun metaForLeaveType(rawType: String): LeaveTypeMeta {
    val t = rawType.trim().lowercase(Locale.US)
    return when {
        t.contains("sick") || t == "sl" -> LeaveTypeMeta(
            code = "SL",
            displayName = "Sick Leave",
            bgColor = Color(0xFFFCE7F3),
            accentColor = Color(0xFFDB2777),
        )
        t.contains("lop") || t.contains("loss of pay") -> LeaveTypeMeta(
            code = "LOP",
            displayName = "LOP (Loss Of Pay)",
            bgColor = Color(0xFFFEF3C7),
            accentColor = Color(0xFFD97706),
        )
        t.contains("emerg") || t == "eml" -> LeaveTypeMeta(
            code = "EML",
            displayName = "Emergency Leave",
            bgColor = Color(0xFFFFEDD5),
            accentColor = Color(0xFFEA580C),
        )
        t.contains("comp") || t == "cl" -> LeaveTypeMeta(
            code = "CL",
            displayName = "Compensatory Leave",
            bgColor = Color(0xFFDBEAFE),
            accentColor = Color(0xFF2563EB),
        )
        t.contains("waiver") || t == "wvr" || t.contains("regular") -> LeaveTypeMeta(
            code = "WVR",
            displayName = "Waiver",
            bgColor = Color(0xFFEDE9FE),
            accentColor = Color(0xFF7C3AED),
        )
        else -> LeaveTypeMeta(
            code = "PL",
            displayName = "Paid Leave",
            bgColor = Color(0xFFDCFCE7),
            accentColor = Color(0xFF059669),
        )
    }
}

data class LeaveRecord(
    val id: Any?,
    val employeeKey: String,
    val employeeCode: String,
    val employeeName: String,
    val department: String,
    val leaveType: String,
    val leaveTypeCode: String,
    val startDateIso: String,
    val endDateIso: String,
    val durationDays: Int,
    val reason: String,
    val status: LeaveStatus,
    val submittedIso: String,
    val isRegularization: Boolean = false,
) {
    val isWaiver: Boolean
        get() = leaveTypeCode == "WVR" ||
            leaveType.lowercase(Locale.US).contains("waiver") ||
            isRegularization

    val initials: String
        get() {
            val parts = employeeName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "?"
            if (parts.size == 1) return parts[0][0].uppercaseChar().toString()
            return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
        }

    val durationLabel: String
        get() = if (durationDays == 1) "1 Day" else "$durationDays Days"

    val shortCalendarName: String
        get() {
            val parts = employeeName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "Emp"
            val base = if (parts.size == 1) parts[0] else "${parts[0]} ${parts[1][0]}."
            return if (isWaiver) "$base (Waiver)" else base
        }

    fun coversDate(day: Date): Boolean {
        val start = DateFormatCompat.parseIsoDate(startDateIso) ?: return false
        val end = DateFormatCompat.parseIsoDate(endDateIso) ?: start
        val target = DateFormatCompat.stripTime(day)
        val s = DateFormatCompat.stripTime(start)
        val e = DateFormatCompat.stripTime(end)
        return !target.before(s) && !target.after(e)
    }

    companion object {
        fun fromMap(map: Map<String, Any?>, isRegularization: Boolean = false): LeaveRecord {
            val code = firstNonEmpty(
                listOf(
                    map["employee_code"],
                    map["empcode"],
                    map["emp_code"],
                    map["code"],
                    map["employee_id"],
                ),
            )
            val name = firstNonEmpty(
                listOf(
                    map["employee_name"],
                    map["full_name"],
                    map["emp_name"],
                    map["name"],
                ),
                fallback = "Employee",
            )
            val dept = firstNonEmpty(
                listOf(
                    map["department_name"],
                    map["department"],
                    map["dept_name"],
                    map["dept"],
                ),
            )
            val rawType = firstNonEmpty(
                listOf(map["leave_type"], map["request_type"], map["type"]),
                fallback = if (isRegularization) "Waiver" else "Paid Leave",
            )
            val meta = metaForLeaveType(rawType)
            val startIso = DateFormatCompat.normalizeIsoDate(
                map["start_date"] ?: map["from_date"] ?: map["attendance_date"] ?: map["date"],
            )
            val endIso = DateFormatCompat.normalizeIsoDate(
                map["end_date"] ?: map["to_date"] ?: map["start_date"] ?: map["attendance_date"] ?: map["date"],
            )
            val rawDays = map["days_count"] ?: map["total_days"] ?: map["duration"] ?: map["days"]
            var days = 1
            if (rawDays is Number) {
                days = rawDays.toDouble().roundToInt().coerceIn(1, 365)
            } else if (rawDays != null && rawDays.toString().toIntOrNull() != null) {
                days = rawDays.toString().toInt().coerceIn(1, 365)
            } else {
                val s = DateFormatCompat.parseIsoDate(startIso)
                val e = DateFormatCompat.parseIsoDate(endIso)
                if (s != null && e != null && !e.before(s)) {
                    val diffDays = TimeUnit.MILLISECONDS.toDays(e.time - s.time).toInt()
                    days = (diffDays + 1).coerceIn(1, 365)
                }
            }
            val submittedIso = DateFormatCompat.normalizeIsoDate(
                map["created_at"] ?: map["submitted_at"] ?: map["applied_at"] ?: startIso,
            )
            val empKey = if (code.isNotEmpty()) "code:$code" else "name:${name.lowercase(Locale.US)}"

            return LeaveRecord(
                id = map["id"] ?: map["leave_id"] ?: map["request_id"],
                employeeKey = empKey,
                employeeCode = code.ifEmpty { "-" },
                employeeName = name,
                department = dept,
                leaveType = rawType,
                leaveTypeCode = meta.code,
                startDateIso = startIso,
                endDateIso = endIso.ifEmpty { startIso },
                durationDays = days,
                reason = firstNonEmpty(listOf(map["reason"], map["remarks"], map["description"]), fallback = "-"),
                status = parseLeaveStatus(map["status"]?.toString()),
                submittedIso = submittedIso.ifEmpty { startIso },
                isRegularization = isRegularization,
            )
        }
    }
}

data class LeaveBalanceRow(
    val code: String,
    val leaveType: String,
    val granted: Int,
    val available: Int,
    val applied: Int,
    val balance: Int,
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): LeaveBalanceRow {
            val typeName = firstNonEmpty(
                listOf(map["leave_type"], map["name"], map["type"]),
                fallback = "Paid Leave",
            )
            val meta = metaForLeaveType(typeName)
            val code = firstNonEmpty(
                listOf(map["code"], map["leave_code"], map["short_code"]),
                fallback = meta.code,
            ).uppercase(Locale.US)
            val granted = toIntSafe(map["granted"] ?: map["total"] ?: map["allocated"])
            val applied = toIntSafe(map["applied"] ?: map["used"] ?: map["taken"])
            val available = toIntSafe(map["available"] ?: map["remaining"] ?: (granted - applied))
            val balance = toIntSafe(map["balance"] ?: map["closing_balance"] ?: (granted - applied))
            return LeaveBalanceRow(
                code = code,
                leaveType = typeName,
                granted = granted,
                available = available.coerceAtLeast(0),
                applied = applied.coerceAtLeast(0),
                balance = balance.coerceAtLeast(0),
            )
        }
    }
}

fun formatDisplayDate(iso: String): String {
    val dt = DateFormatCompat.parseIsoDate(iso) ?: return iso.ifEmpty { "-" }
    return DateFormatCompat.formatDate(dt, "dd MMM yyyy")
}

fun formatDateRange(startIso: String, endIso: String): String {
    return "${formatDisplayDate(startIso)} - ${formatDisplayDate(endIso)}"
}

private fun toIntSafe(raw: Any?): Int {
    if (raw == null) return 0
    if (raw is Number) return raw.toDouble().roundToInt()
    return raw.toString().trim().toIntOrNull() ?: 0
}
