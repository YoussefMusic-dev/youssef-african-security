package com.african.security.core

/** الأدوار والصلاحيات المحلية. */
enum class Role {
    ADMIN, SUPERVISOR, GUARD;

    val labelAr: String
        get() = when (this) {
            ADMIN -> "مدير النظام"
            SUPERVISOR -> "مشرف أمن"
            GUARD -> "حارس أمن"
        }
}

object Permissions {

    fun canManageLocations(role: Role): Boolean = role == Role.ADMIN
    fun canDeleteRecords(role: Role): Boolean = role == Role.ADMIN || role == Role.SUPERVISOR
    fun canEditPersons(role: Role): Boolean = role == Role.ADMIN || role == Role.SUPERVISOR
    fun canRegisterVisitors(role: Role): Boolean = true
    fun canRecordAccess(role: Role): Boolean = true
    fun canManageUsers(role: Role): Boolean = role == Role.ADMIN
    fun canExport(role: Role): Boolean = role == Role.ADMIN || role == Role.SUPERVISOR
    fun canManageIncidents(role: Role): Boolean = role == Role.ADMIN || role == Role.SUPERVISOR
    fun canViewIncidents(role: Role): Boolean = true
    fun canViewSensitive(role: Role): Boolean = role != Role.GUARD

    /** أقسام القائمة الجانبية المتاحة للدور. */
    fun sections(role: Role): List<String> = when (role) {
        Role.ADMIN -> listOf(
            "dashboard", "locations", "persons", "import", "vehicles", "visitors",
            "access", "incidents", "reports", "users", "settings"
        )
        Role.SUPERVISOR -> listOf(
            "dashboard", "locations", "persons", "import", "vehicles", "visitors",
            "access", "incidents", "reports", "settings"
        )
        Role.GUARD -> listOf("dashboard", "persons", "vehicles", "visitors", "access", "settings")
    }

    fun canOpen(role: Role, section: String): Boolean = sections(role).contains(section)
}
