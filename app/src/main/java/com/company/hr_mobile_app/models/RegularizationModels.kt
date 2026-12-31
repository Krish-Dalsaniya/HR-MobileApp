package com.company.hr_mobile_app.models

import androidx.compose.ui.graphics.Color
import com.company.hr_mobile_app.data.network.asStringOrEmpty
import com.company.hr_mobile_app.utils.DateFormatCompat
import java.util.Date
import java.util.Locale

enum class RegularizationType(
    val apiValue: String,
    val bgColor: Color,
    val textColor: Color,
) {
    ON_DUTY("On Duty", Color(0xFFDBEAFE), Color(0xFF1D4ED8)),
    WAIVER("Waiver", Color(0xFFEDE9FE), Color(0xFF6D28D9)),
    REGULARIZATION("Regularization", Color(0xFFE0E7FF), Color(0xFF4338CA)),
    OUT_OF_OFFICE("Out of Office", Color(0xFFCCFBF1), Color(0xFF0F766E)),
}

fun parseRegularizationType(raw: String?): RegularizationType {
    val t = (raw ?: "").trim().lowercase(Locale.US)
    return when {
        t.contains("duty") -> RegularizationType.ON_DUTY
        t.contains("waiver") || t.contains("short break") -> RegularizationType.WAIVER
        t.contains("out of office") || t.contains("out_of_office") -> RegularizationType.OUT_OF_OFFICE
        else -> RegularizationType.REGULARIZATION
    }
}

enum class OooVehicleType(
    val apiValue: String,
    val label: String,
    val defaultRatePerKm: Double,
) {
    PETROL_4W("petrol_4w", "Petrol 4 Wheeler", 3.0),
    DIESEL_4W("diesel_4w", "Diesel 4 Wheeler", 2.5),
    PETROL_2W("petrol_2w", "Petrol 2 Wheeler", 3.0),
    EV_4W("ev_4w", "EV 4 Wheeler", 2.5),
    EV_2W("ev_2w", "EV 2 Wheeler", 2.0),
    ;

    val pickerLabel: String
        get() = "$label (₹${if (defaultRatePerKm % 1.0 == 0.0) defaultRatePerKm.toInt() else defaultRatePerKm}/km)"
}

fun parseVehicleType(raw: String?): OooVehicleType? {
    val key = (raw ?: "").trim().lowercase(Locale.US)
    return OooVehicleType.entries.firstOrNull { it.apiValue == key }
}

data class LatLngPoint(
    val lat: Double,
    val lng: Double,
)

data class RegularizationRecord(
    val id: Any?,
    val employeeName: String,
    val employeeEmail: String,
    val type: RegularizationType,
    val requestDateIso: String,
    val endDateIso: String? = null,
    val timeFrom: String,
    val timeTo: String,
    val reason: String,
    val assignedBy: String,
    val status: String,
    val rejectionReason: String,
    val reviewedByName: String,
    val submittedIso: String,
    val startDestination: String = "",
    val finalDestination: String = "",
    val journeyStatus: String = "Completed",
    val journeyStartedAt: String = "",
    val journeyEndedAt: String = "",
    val startAddress: String = "",
    val endAddress: String = "",
    val startLat: Double? = null,
    val startLng: Double? = null,
    val endLat: Double? = null,
    val endLng: Double? = null,
    val journeyBreadcrumbs: List<LatLngPoint> = emptyList(),
    val vehicleType: String = "",
    val ratePerKm: Double? = null,
    val distanceKm: Double? = null,
    val reimbursementAmount: Double? = null,
) {
    val vehicleTypeLabel: String
        get() = parseVehicleType(vehicleType)?.label ?: vehicleType
    val hasGpsCoordinates: Boolean
        get() = (startLat != null && startLng != null) ||
            (endLat != null && endLng != null) ||
            journeyBreadcrumbs.isNotEmpty()

    val isPending: Boolean get() = status.equals("pending", ignoreCase = true)
    val isApproved: Boolean get() = status.equals("approved", ignoreCase = true)
    val isRejected: Boolean get() = status.equals("rejected", ignoreCase = true)
    val isOutOfOffice: Boolean get() = type == RegularizationType.OUT_OF_OFFICE
    val isOnDuty: Boolean get() = type == RegularizationType.ON_DUTY
    val isPlannedJourney: Boolean
        get() = isOutOfOffice && journeyStatus.equals("planned", ignoreCase = true)
    val isInProgressJourney: Boolean
        get() = isOutOfOffice && journeyStatus.equals("in progress", ignoreCase = true)

    val initials: String
        get() {
            val parts = employeeName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "?"
            if (parts.size == 1) return parts[0][0].uppercaseChar().toString()
            return "${parts[0][0]}${parts[1][0]}".uppercase(Locale.US)
        }

    val timeRangeLabel: String
        get() {
            if (isOutOfOffice && timeFrom == "--:--") return "Not Started"
            if (isOutOfOffice && timeTo == "--:--") return "$timeFrom - In Progress"
            return "$timeFrom - $timeTo"
        }

    val totalHoursLabel: String
        get() {
            val fParts = timeFrom.split(":")
            val tParts = timeTo.split(":")
            if (fParts.size < 2 || tParts.size < 2) return "-"
            val fh = fParts[0].toIntOrNull() ?: return "-"
            val fm = fParts[1].toIntOrNull() ?: return "-"
            val th = tParts[0].toIntOrNull() ?: return "-"
            val tm = tParts[1].toIntOrNull() ?: return "-"
            val diff = (th * 60 + tm) - (fh * 60 + fm)
            if (diff <= 0) return "-"
            val hrs = diff / 60
            val mins = diff % 60
            return "${hrs}h ${mins}m"
        }

    val formattedDate: String
        get() {
            val d1 = DateFormatCompat.parseIsoDate(requestDateIso)
            val s1 = d1?.let { DateFormatCompat.formatDate(it, "d MMM yyyy") } ?: requestDateIso
            if (isOnDuty && !endDateIso.isNullOrEmpty() && endDateIso != requestDateIso) {
                val d2 = DateFormatCompat.parseIsoDate(endDateIso)
                val s2 = d2?.let { DateFormatCompat.formatDate(it, "d MMM yyyy") } ?: endDateIso
                return "$s1 - $s2"
            }
            return s1
        }

    val formattedSubmittedDate: String
        get() {
            val d = DateFormatCompat.parseIsoDate(submittedIso)
                ?: return submittedIso.ifEmpty { "-" }
            return DateFormatCompat.formatDate(d, "dd/MM/yyyy")
        }

    fun coversDate(day: Date): Boolean {
        val s = DateFormatCompat.parseIsoDate(requestDateIso) ?: return false
        val e = if (!endDateIso.isNullOrEmpty()) {
            DateFormatCompat.parseIsoDate(endDateIso) ?: s
        } else {
            s
        }
        val target = DateFormatCompat.stripTime(day)
        val start = DateFormatCompat.stripTime(s)
        val end = DateFormatCompat.stripTime(e)
        return !target.before(start) && !target.after(end)
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): RegularizationRecord {
            fun cleanDate(raw: Any?): String = DateFormatCompat.normalizeIsoDate(raw)

            fun cleanTime(raw: Any?): String {
                val s = raw.asStringOrEmpty()
                if (s.isEmpty()) return "--:--"
                return if (s.length >= 5) s.substring(0, 5) else s
            }

            val rawBreadcrumbs = map["journey_breadcrumbs"] as? List<*>
            val breadcrumbs = rawBreadcrumbs?.mapNotNull { item ->
                val p = item as? Map<*, *> ?: return@mapNotNull null
                val lat = p["lat"]?.toString()?.toDoubleOrNull() ?: return@mapNotNull null
                val lng = p["lng"]?.toString()?.toDoubleOrNull() ?: return@mapNotNull null
                LatLngPoint(lat, lng)
            } ?: emptyList()

            return RegularizationRecord(
                id = map["id"],
                employeeName = (map["employee_name"] ?: map["full_name"] ?: "Employee")
                    .asStringOrEmpty()
                    .ifEmpty { "Employee" },
                employeeEmail = map["employee_email"].asStringOrEmpty(),
                type = parseRegularizationType(map["request_type"]?.toString()),
                requestDateIso = cleanDate(map["request_date"] ?: map["date"]),
                endDateIso = cleanDate(map["end_date"]),
                timeFrom = cleanTime(map["time_from"]),
                timeTo = cleanTime(map["time_to"]),
                reason = map["reason"].asStringOrEmpty().ifEmpty { "-" },
                assignedBy = map["assigned_by"].asStringOrEmpty(),
                status = map["status"].asStringOrEmpty().ifEmpty { "Pending" },
                rejectionReason = map["rejection_reason"].asStringOrEmpty(),
                reviewedByName = map["reviewed_by_name"].asStringOrEmpty(),
                submittedIso = cleanDate(map["created_at"] ?: map["submitted_at"]),
                startDestination = map["start_destination"].asStringOrEmpty(),
                finalDestination = map["final_destination"].asStringOrEmpty(),
                journeyStatus = map["journey_status"].asStringOrEmpty().ifEmpty { "Completed" },
                journeyStartedAt = map["journey_started_at"].asStringOrEmpty(),
                journeyEndedAt = map["journey_ended_at"].asStringOrEmpty(),
                startAddress = map["start_address"].asStringOrEmpty(),
                endAddress = map["end_address"].asStringOrEmpty(),
                startLat = map["start_lat"]?.toString()?.toDoubleOrNull(),
                startLng = map["start_lng"]?.toString()?.toDoubleOrNull(),
                endLat = map["end_lat"]?.toString()?.toDoubleOrNull(),
                endLng = map["end_lng"]?.toString()?.toDoubleOrNull(),
                journeyBreadcrumbs = breadcrumbs,
                vehicleType = map["vehicle_type"].asStringOrEmpty(),
                ratePerKm = map["rate_per_km"]?.toString()?.toDoubleOrNull(),
                distanceKm = map["distance_km"]?.toString()?.toDoubleOrNull(),
                reimbursementAmount = map["reimbursement_amount"]?.toString()?.toDoubleOrNull(),
            )
        }
    }
}
