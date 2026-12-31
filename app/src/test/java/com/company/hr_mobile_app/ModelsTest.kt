package com.company.hr_mobile_app

import com.company.hr_mobile_app.models.AttendanceCode
import com.company.hr_mobile_app.models.AttendanceLogEntry
import com.company.hr_mobile_app.models.ClosureProjectOption
import com.company.hr_mobile_app.models.ClosureRecord
import com.company.hr_mobile_app.models.HolidayRecord
import com.company.hr_mobile_app.models.HolidayType
import com.company.hr_mobile_app.models.LeaveRecord
import com.company.hr_mobile_app.models.LeaveStatus
import com.company.hr_mobile_app.models.RegularizationRecord
import com.company.hr_mobile_app.models.RegularizationType
import com.company.hr_mobile_app.models.computeClosureLateStatus
import com.company.hr_mobile_app.models.formatClockTime
import com.company.hr_mobile_app.models.formatClosureTaskText
import com.company.hr_mobile_app.models.formatDurationHHMM
import com.company.hr_mobile_app.models.parseAttendanceCode
import com.company.hr_mobile_app.utils.DateFormatCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    @Test
    fun `attendance parsing and formatting match expected formats`() {
        assertEquals(AttendanceCode.LATE, parseAttendanceCode("Late"))
        assertEquals(AttendanceCode.HALF_DAY, parseAttendanceCode("Half Day"))
        assertEquals(AttendanceCode.PRESENT, parseAttendanceCode("P"))
        assertEquals("10:44 AM", formatClockTime("10:44"))
        assertEquals("01:59", formatDurationHHMM("01:59"))
        assertEquals("01:30", formatDurationHHMM(90))

        val entry = AttendanceLogEntry.fromMap(
            mapOf(
                "empcode" to "716",
                "full_name" to "Om Dhokane",
                "department_name" to "Hardware",
                "date_str" to "2026-12-26",
                "status" to "Late",
                "in_time" to "10:44",
                "late_time" to "01:59",
            ),
        )
        assertEquals("OD", entry.initials)
        assertEquals(AttendanceCode.LATE, entry.statusCode)
        assertEquals("10:44 AM", entry.clockIn)
        assertTrue(entry.hasNonZeroLate)
    }

    @Test
    fun `closure late status enforces D+1 9am IST and 3 waivers per month`() {
        val c1 = ClosureRecord.fromMap(
            mapOf(
                "closure_id" to 10,
                "employee_id" to 5,
                "employee_name" to "Aditya Gohil",
                "closure_date" to "2026-12-28",
                "total_hours" to 8,
                "status" to "Submitted",
                "created_at_ist" to "2026-12-28 19:15:00",
            ),
        )
        val c2 = ClosureRecord.fromMap(
            mapOf(
                "closure_id" to 11,
                "employee_id" to 6,
                "employee_name" to "Shalini",
                "closure_date" to "2026-12-27",
                "total_hours" to 6.5,
                "status" to "Approved",
                "created_at_ist" to "2026-12-28 11:30:00",
            ),
        )
        val all = listOf(c1, c2)

        val s1 = computeClosureLateStatus(c1, all)
        assertTrue(s1.isInTime)
        assertEquals("In Time", s1.label)

        val s2 = computeClosureLateStatus(c2, all)
        assertTrue(s2.isLate)
        assertTrue(s2.isWaived)
        assertEquals("Late (Waived 1/3)", s2.label)

        assertEquals("Built mobile attendance module", formatClosureTaskText("<p>Built mobile attendance module</p>"))
        val opt = ClosureProjectOption.fromMap(mapOf("id" to 12, "project_name" to "Crudex HRMS", "project_code" to "HR-01"))
        assertEquals("to:12", opt.value)
        assertEquals("Crudex HRMS (HR-01)", opt.label)
    }

    @Test
    fun `holiday and leave models parse dates and ranges`() {
        val hol = HolidayRecord.fromMap(
            mapOf(
                "holiday_id" to 1,
                "name" to "Republic Day",
                "date" to "2026-01-26",
                "type" to "NATIONAL",
            ),
        )
        assertEquals(HolidayType.NATIONAL, hol.type)
        assertEquals("26", hol.dayPadded)
        assertEquals("JANUARY 2026", hol.monthYearUpper)

        val leave = LeaveRecord.fromMap(
            mapOf(
                "id" to 1,
                "employee_code" to "652",
                "employee_name" to "Aditya Gohil",
                "department_name" to "Software",
                "leave_type" to "Sick Leave",
                "start_date" to "2026-11-18",
                "end_date" to "2026-11-21",
                "days_count" to 4,
                "reason" to "Medical test",
                "status" to "Approved",
            ),
        )
        assertEquals(LeaveStatus.APPROVED, leave.status)
        assertEquals("4 Days", leave.durationLabel)
        assertTrue(leave.coversDate(DateFormatCompat.parseIsoDate("2026-11-19")!!))
        assertFalse(leave.coversDate(DateFormatCompat.parseIsoDate("2026-11-22")!!))
    }

    @Test
    fun `regularization model computes duration and GPS route presence`() {
        val onDuty = RegularizationRecord.fromMap(
            mapOf(
                "id" to 1,
                "employee_name" to "Aditya Gohil",
                "request_type" to "On Duty",
                "request_date" to "2026-11-05",
                "end_date" to "2026-11-06",
                "time_from" to "13:00",
                "time_to" to "19:40",
                "reason" to "Production",
                "status" to "Pending",
            ),
        )
        assertEquals(RegularizationType.ON_DUTY, onDuty.type)
        assertEquals("6h 40m", onDuty.totalHoursLabel)
        assertTrue(onDuty.isPending)

        val ooo = RegularizationRecord.fromMap(
            mapOf(
                "id" to 3,
                "employee_name" to "Shalini",
                "request_type" to "Out of Office",
                "journey_status" to "Planned",
                "start_lat" to 22.3072,
                "start_lng" to 73.1812,
                "vehicle_type" to "diesel_4w",
                "rate_per_km" to 2.5,
                "distance_km" to 10.0,
                "reimbursement_amount" to 25.0,
                "reason" to "Client visit",
            ),
        )
        assertTrue(ooo.isOutOfOffice)
        assertTrue(ooo.isPlannedJourney)
        assertTrue(ooo.hasGpsCoordinates)
        assertEquals("Diesel 4 Wheeler", ooo.vehicleTypeLabel)
        assertEquals(2.5, ooo.ratePerKm!!, 0.001)
        assertEquals(25.0, ooo.reimbursementAmount!!, 0.001)
    }
}
