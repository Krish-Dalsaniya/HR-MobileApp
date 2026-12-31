package com.company.hr_mobile_app.config

import com.company.hr_mobile_app.BuildConfig

object ApiConfig {
    /**
     * Default base URL:
     * - Debug builds: local backend (`http://10.0.2.2:3000/api` on Android emulator)
     * - Release builds: hosted server (`https://internal.crudexcontrols.com/api`)
     */
    val defaultBaseUrl: String
        get() = if (BuildConfig.DEBUG) {
            "https://internal.crudexcontrols.com/api"
        } else {
            "https://internal.crudexcontrols.com/api"
        }

    // Auth
    const val LOGIN = "/auth/login"
    const val LOGOUT = "/auth/logout"
    const val ME = "/auth/me"
    const val REFRESH = "/auth/refresh"

    // HR Dashboard & TeamOffice (mounted under /api/hr in backend hrRoutes.js)
    const val HR_DASHBOARD_METRICS = "/hr/dashboard/metrics"
    const val TEAM_OFFICE_MONTHLY_ATTENDANCE = "/hr/teamoffice/attendance/monthly"
    const val MY_TEAM_OFFICE_MONTHLY_ATTENDANCE = "/hr/teamoffice/attendance/my-monthly"
    const val TEAM_OFFICE_LIVE_PUNCHES = "/hr/teamoffice/attendance/live"
    const val TEAM_OFFICE_EMPLOYEES = "/hr/teamoffice/masters/employees"

    // Attendance
    const val ATTENDANCE = "/hr/attendance"
    const val ATTENDANCE_METRICS = "/hr/attendance/metrics"
    const val ATTENDANCE_MUSTER = "/hr/attendance/muster"
    const val CLOCK_IN = "/hr/attendance/clock-in"
    const val CLOCK_OUT = "/hr/attendance/clock-out"
    const val HOLIDAYS = "/hr/holidays"
    fun holidayById(id: Any?): String = "/hr/holidays/$id"

    // Leaves
    const val LEAVE_SUMMARY = "/leaves/summary"
    const val LEAVE_BALANCES = "/leaves/balances"
    const val MY_LEAVE_HISTORY = "/leaves/my-history"
    const val APPLY_LEAVE = "/leaves/apply"
    const val ALL_LEAVE_REQUESTS = "/leaves/requests/all"
    fun updateLeaveStatus(id: Any?): String = "/leaves/requests/$id/status"
    fun cancelLeave(id: Any?): String = "/leaves/requests/$id/cancel"

    // Regularizations & Permissions
    const val REGULARIZATIONS = "/hr/regularizations"
    const val MY_REGULARIZATIONS = "/hr/regularizations/my"
    fun startJourney(id: Any?): String = "/hr/regularizations/$id/start-journey"
    fun addJourneyBreadcrumb(id: Any?): String = "/hr/regularizations/$id/breadcrumb"
    fun endJourney(id: Any?): String = "/hr/regularizations/$id/end-journey"
    fun updateRegularizationStatus(id: Any?): String = "/hr/regularizations/$id/status"
    fun deleteRegularization(id: Any?): String = "/hr/regularizations/$id"

    // Employees
    const val EMPLOYEES = "/hr/employees"
    const val HR_METADATA = "/hr/metadata"

    // Payroll
    const val PAYROLLS = "/hr/payrolls"

    // Closures (PMS Closures inside Attendance section)
    const val PMS_CLOSURES = "/pms/closures"
    const val PMS_CLOSURE_METRICS = "/pms/closures/metrics"
    fun pmsClosureById(id: Any?): String = "/pms/closures/$id"
    const val PMS_PROJECTS = "/pms/projects"
    const val PMS_TASKS = "/pms/tasks"
}
