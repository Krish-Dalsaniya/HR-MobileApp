package com.company.hr_mobile_app.models

import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.utils.DateFormatCompat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

val kDefaultClosurePhases = listOf(
    "Planning",
    "Development",
    "Testing",
    "Deployment",
    "Training",
    "Team Support",
    "Production",
    "Meeting",
)

data class ClosureMetrics(
    val todaysClosures: Int = 0,
    val totalClosures: Int = 0,
    val pendingReview: Int = 0,
    val approved: Int = 0,
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): ClosureMetrics {
            fun toInt(v: Any?): Int = v?.toString()?.toDoubleOrNull()?.toInt() ?: 0
            return ClosureMetrics(
                todaysClosures = toInt(map["todaysClosures"] ?: map["todays_closures"]),
                totalClosures = toInt(map["totalClosures"] ?: map["total_closures"]),
                pendingReview = toInt(map["pendingReview"] ?: map["pending_review"]),
                approved = toInt(map["approved"]),
            )
        }
    }
}

data class ClosureProjectOption(
    val value: String,
    val label: String,
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): ClosureProjectOption {
            val idStr = (map["id"] ?: map["project_id"] ?: "").asStringOrEmpty()
            val value = if (Regex("^\\d+$").matches(idStr)) "to:$idStr" else idStr
            val name = (map["project_name"] ?: map["name"] ?: "Project").asStringOrEmpty().ifEmpty { "Project" }
            val code = map["project_code"].asStringOrEmpty()
            return ClosureProjectOption(
                value = value,
                label = if (code.isNotEmpty()) "$name ($code)" else name,
            )
        }
    }
}

data class ClosureItemRecord(
    val itemId: Any? = null,
    val projectId: String,
    val projectName: String,
    val teamOfficeProjectId: Any? = null,
    val projectPhase: String,
    val taskId: String,
    val taskTitle: String,
    val taskDescription: String,
    val hoursSpent: Double,
) {
    val plainDescription: String
        get() = formatClosureTaskText(taskDescription.ifEmpty { taskTitle })

    companion object {
        fun fromMap(map: Map<String, Any?>): ClosureItemRecord {
            var pid = ""
            val topId = map["teamoffice_project_id"]
            val rawPid = map["project_id"]
            val topStr = topId.asStringOrEmpty()
            val rawStr = rawPid.asStringOrEmpty()
            if (topStr.isNotEmpty()) {
                pid = "to:$topStr"
            } else if (rawStr.isNotEmpty()) {
                pid = when {
                    rawStr.startsWith("to:") || rawStr.startsWith("pms:") -> rawStr
                    Regex("^\\d+$").matches(rawStr) -> "to:$rawStr"
                    else -> rawStr
                }
            }

            return ClosureItemRecord(
                itemId = map["item_id"] ?: map["id"],
                projectId = pid,
                projectName = map["project_name"].asStringOrEmpty(),
                teamOfficeProjectId = topId,
                projectPhase = map["project_phase"].asStringOrEmpty(),
                taskId = map["task_id"].asStringOrEmpty(),
                taskTitle = map["task_title"].asStringOrEmpty(),
                taskDescription = map["task_description"]?.toString()?.takeIf { it != "null" } ?: "",
                hoursSpent = map["hours_spent"]?.toString()?.toDoubleOrNull() ?: 0.0,
            )
        }
    }
}

data class ClosureLateStatus(
    val isInTime: Boolean,
    val isLate: Boolean,
    val isWaived: Boolean,
    val label: String,
)

data class ClosureRecord(
    val id: Any?,
    val employeeId: Any? = null,
    val employeeName: String,
    val closureDateIso: String,
    val totalHours: Double,
    val remarks: String,
    val status: String,
    val isLate: Boolean,
    val createdAtIso: String,
    val createdAtIst: String,
    val items: List<ClosureItemRecord>,
) {
    val submissionTimestamp: String
        get() = createdAtIst.ifEmpty { createdAtIso }

    val formattedClosureDate: String
        get() {
            val d = DateFormatCompat.parseIsoDate(closureDateIso)
                ?: return closureDateIso.ifEmpty { "—" }
            return DateFormatCompat.formatDate(d, "dd/MM/yyyy")
        }

    val formattedLongDate: String
        get() {
            val d = DateFormatCompat.parseIsoDate(closureDateIso)
                ?: return closureDateIso.ifEmpty { "—" }
            return DateFormatCompat.formatDate(d, "EEEE, d MMMM yyyy")
        }

    val formattedSubmittedTime: String
        get() {
            val valStr = submissionTimestamp
            if (valStr.isEmpty()) return "—"
            val istMatch = Regex("^\\d{4}-\\d{2}-\\d{2}\\s+(\\d{2}):(\\d{2})").find(valStr)
            if (istMatch != null) {
                val hh = istMatch.groupValues[1].toIntOrNull() ?: 0
                val mm = istMatch.groupValues[2]
                val ampm = if (hh >= 12) "PM" else "AM"
                val h12 = if (hh % 12 == 0) 12 else hh % 12
                return String.format(Locale.US, "%02d:%s %s", h12, mm, ampm)
            }
            val dt = DateFormatCompat.parseIsoDateTime(valStr) ?: return "—"
            return DateFormatCompat.formatDate(dt, "hh:mm a", DateFormatCompat.istTimeZone())
        }

    val formattedSubmittedDate: String
        get() {
            val valStr = submissionTimestamp
            if (valStr.isEmpty()) return "—"
            val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(valStr)
            if (match != null && !valStr.contains("T")) {
                return "${match.groupValues[3]}/${match.groupValues[2]}/${match.groupValues[1]}"
            }
            val dt = DateFormatCompat.parseIsoDateTime(valStr) ?: return "—"
            return DateFormatCompat.formatDate(dt, "dd/MM/yyyy", DateFormatCompat.istTimeZone())
        }

    val initials: String
        get() {
            val parts = employeeName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "EM"
            if (parts.size == 1) return parts[0][0].uppercaseChar().toString()
            return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
        }

    val totalHoursLabel: String
        get() = if (totalHours == totalHours.roundToLong().toDouble()) {
            "${totalHours.toInt()} hrs"
        } else {
            String.format(Locale.US, "%.1f hrs", totalHours)
        }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): ClosureRecord {
            val rawItems = map["items"] as? List<*>
            val parsedItems = rawItems?.mapNotNull { item ->
                (item as? Map<String, Any?>)?.let { ClosureItemRecord.fromMap(it) }
            } ?: emptyList()

            val empName = (map["employee_name"] ?: map["full_name"] ?: "Employee")
                .asStringOrEmpty()
                .ifEmpty { "Employee" }

            return ClosureRecord(
                id = map["closure_id"] ?: map["id"],
                employeeId = map["employee_id"],
                employeeName = empName,
                closureDateIso = DateFormatCompat.normalizeIsoDate(map["closure_date"]),
                totalHours = map["total_hours"]?.toString()?.toDoubleOrNull() ?: 0.0,
                remarks = map["remarks"].asStringOrEmpty(),
                status = map["status"].asStringOrEmpty().ifEmpty { "Submitted" },
                isLate = map["is_late"] == true || map["is_late"] == 1 || map["is_late"]?.toString() == "1",
                createdAtIso = map["created_at"].asStringOrEmpty(),
                createdAtIst = map["created_at_ist"].asStringOrEmpty(),
                items = parsedItems,
            )
        }
    }
}

fun isClosureSubmittedInTime(closureDateIso: String, submittedVal: String): Boolean {
    if (closureDateIso.isEmpty() || submittedVal.isEmpty()) return false
    val parts = closureDateIso.split("-")
    if (parts.size != 3) return false
    val y = parts[0].toIntOrNull() ?: return false
    val m = parts[1].toIntOrNull() ?: return false
    val d = parts[2].toIntOrNull() ?: return false

    val istMatch = Regex("^(\\d{4})-(\\d{2})-(\\d{2})\\s+(\\d{2}):(\\d{2})(?::(\\d{2}))?").find(submittedVal)
    if (istMatch != null) {
        val deadline = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 9, 0, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        val sub = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                istMatch.groupValues[1].toInt(),
                istMatch.groupValues[2].toInt() - 1,
                istMatch.groupValues[3].toInt(),
                istMatch.groupValues[4].toInt(),
                istMatch.groupValues[5].toInt(),
                istMatch.groupValues[6].toIntOrNull() ?: 0,
            )
        }
        return !sub.after(deadline)
    }

    val deadlineUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(y, m - 1, d, 3, 30, 0)
        add(Calendar.DAY_OF_MONTH, 1)
    }
    val dt = DateFormatCompat.parseIsoDateTime(submittedVal) ?: return false
    return !dt.after(deadlineUtc.time)
}

fun computeClosureLateStatus(
    closure: ClosureRecord,
    allClosures: List<ClosureRecord>,
): ClosureLateStatus {
    val valStr = closure.submissionTimestamp
    if (valStr.isEmpty()) {
        return ClosureLateStatus(isInTime = false, isLate = false, isWaived = false, label = "—")
    }
    if (isClosureSubmittedInTime(closure.closureDateIso, valStr)) {
        return ClosureLateStatus(isInTime = true, isLate = false, isWaived = false, label = "In Time")
    }
    val monthKey = if (closure.closureDateIso.length >= 7) closure.closureDateIso.substring(0, 7) else ""
    if (monthKey.isEmpty() || allClosures.isEmpty()) {
        return ClosureLateStatus(isInTime = false, isLate = true, isWaived = false, label = "Late")
    }

    val empMonthClosures = allClosures.filter { c ->
        if (!c.closureDateIso.startsWith(monthKey)) return@filter false
        if (closure.employeeId != null && c.employeeId != null) {
            c.employeeId.toString() == closure.employeeId.toString()
        } else {
            c.employeeName.equals(closure.employeeName, ignoreCase = true)
        }
    }.sortedWith(compareBy<ClosureRecord> { it.closureDateIso }.thenBy { it.createdAtIso })

    var lateOrder = 0
    var thisLateOrder = 0
    for (c in empMonthClosures) {
        if (!isClosureSubmittedInTime(c.closureDateIso, c.submissionTimestamp)) {
            lateOrder++
            if ((c.id != null && closure.id != null && c.id.toString() == closure.id.toString()) ||
                (c.closureDateIso == closure.closureDateIso && c.submissionTimestamp == valStr)
            ) {
                thisLateOrder = lateOrder
                break
            }
        }
    }

    if (thisLateOrder in 1..3) {
        return ClosureLateStatus(
            isInTime = false,
            isLate = true,
            isWaived = true,
            label = "Late (Waived $thisLateOrder/3)",
        )
    }
    return ClosureLateStatus(isInTime = false, isLate = true, isWaived = false, label = "Late")
}

fun formatClosureTaskText(raw: String?): String {
    if (raw.isNullOrEmpty()) return ""
    var text = raw
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</div>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</li>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "• ")
        .replace(Regex("<[^>]*>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")

    text = text.replace("\r\n", "\n").replace("\r", "\n")
    return text.split("\n")
        .map { it.trim().replace(Regex("[ \\t]+"), " ") }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}
