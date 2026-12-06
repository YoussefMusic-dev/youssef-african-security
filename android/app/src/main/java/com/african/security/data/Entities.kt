package com.african.security.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.african.security.core.Role

// ---------------------------------------------------------------- الأنواع

enum class PersonType(val labelAr: String) {
    OWNER("مالك"),
    TENANT("مستأجر"),
    OWNER_DRIVER("سائق مالك"),
    TENANT_DRIVER("سائق مستأجر"),
    VISITOR("زائر"),
    OTHER("أخرى");

    companion object {
        fun labels(): List<PersonType> = entries
    }
}

enum class RecordStatus(val labelAr: String) {
    ACTIVE("نشط"),
    INACTIVE("غير نشط"),
    EXPIRED("منتهي")
}

enum class AuthStatus(val labelAr: String) {
    AUTHORIZED("مصرّح"),
    PENDING("قيد المراجعة"),
    SUSPENDED("موقوف")
}

enum class VisitStatus(val labelAr: String) {
    INSIDE("بالداخل"),
    EXITED("خرج"),
    CANCELLED("ملغي")
}

enum class AccessStatus(val labelAr: String) {
    ENTERED("دخول"),
    EXITED("خروج"),
    DENIED("مرفوض")
}

enum class IncidentStatus(val labelAr: String) {
    OPEN("مفتوح"),
    UNDER_REVIEW("قيد المراجعة"),
    CLOSED("مغلق")
}

// ---------------------------------------------------------------- الجداول

@Entity(tableName = "locations", indices = [Index("name")])
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String = "",
    val notes: String = "",
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "persons",
    indices = [
        Index(value = ["serial"], unique = true),
        Index("locationId"),
        Index("status"),
        Index("duplicateKey")
    ]
)
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serial: String = "",
    val fullName: String,
    val personType: PersonType = PersonType.OWNER,
    val villaNumber: String = "",
    val plateLetters: String = "",
    val plateNumbers: String = "",
    val plateFull: String = "",
    val phone: String = "",
    val phoneAlt: String = "",
    val nationalId: String = "",
    val registrationDate: Long = 0L,
    val expirationDate: Long? = null,
    val notes: String = "",
    val status: RecordStatus = RecordStatus.ACTIVE,
    val locationId: Long,
    val duplicateKey: String = "",
    val searchBlob: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vehicles", indices = [Index("locationId"), Index("plateFull")])
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plateLetters: String = "",
    val plateNumbers: String = "",
    val plateFull: String = "",
    val make: String = "",
    val model: String = "",
    val color: String = "",
    val ownerName: String = "",
    val personSerial: String = "",
    val villaNumber: String = "",
    val phone: String = "",
    val locationId: Long,
    val authorization: AuthStatus = AuthStatus.AUTHORIZED,
    val notes: String = "",
    val searchBlob: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "visitors", indices = [Index("locationId")])
data class VisitorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phone: String = "",
    val nationalId: String = "",
    val plateFull: String = "",
    val destinationVilla: String = "",
    val hostName: String = "",
    val visitDate: Long = 0L,
    val entryTime: String = "",
    val exitTime: String = "",
    val guardName: String = "",
    val status: VisitStatus = VisitStatus.INSIDE,
    val notes: String = "",
    val locationId: Long,
    val searchBlob: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "access_records", indices = [Index("locationId"), Index("entryDate")])
data class AccessEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val serial: String = "",
    val personType: PersonType = PersonType.VISITOR,
    val plateFull: String = "",
    val villaNumber: String = "",
    val entryDate: Long = 0L,
    val entryTime: String = "",
    val exitDate: Long? = null,
    val exitTime: String = "",
    val guardName: String = "",
    val accessStatus: AccessStatus = AccessStatus.ENTERED,
    val notes: String = "",
    val locationId: Long,
    val searchBlob: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "incidents", indices = [Index("locationId"), Index("incidentNumber")])
data class IncidentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val incidentNumber: String = "",
    val type: String,
    val locationId: Long,
    val dateTime: Long = System.currentTimeMillis(),
    val description: String = "",
    val personsInvolved: String = "",
    val guardName: String = "",
    val actionsTaken: String = "",
    val status: IncidentStatus = IncidentStatus.OPEN,
    val notes: String = "",
    val searchBlob: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "users", indices = [Index(value = ["username"], unique = true)])
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String,
    val role: Role = Role.ADMIN,
    val passwordHash: String,
    val salt: String,
    val allowedLocationIds: String = "",
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun allowedIds(): List<Long> =
        allowedLocationIds.split(',').mapNotNull { it.trim().toLongOrNull() }

    companion object {
        fun encodeIds(ids: List<Long>): String = ids.joinToString(",")
    }
}

// ---------------------------------------------------------------- نتائج الاستعلامات

data class LocationStats(
    val id: Long,
    val name: String,
    val archived: Boolean,
    val persons: Int,
    val owners: Int,
    val tenants: Int,
    val drivers: Int,
    val vehicles: Int,
    val visitors: Int,
    val access: Int,
    val incidents: Int,
    val active: Int,
    val inactive: Int
) {
    val total: Int get() = persons
}

data class DashboardTotals(
    val persons: Int,
    val vehicles: Int,
    val visitors: Int,
    val owners: Int,
    val tenants: Int,
    val drivers: Int,
    val active: Int,
    val inactive: Int,
    val access: Int,
    val incidents: Int
)

data class SearchRowEntity(
    val kind: String?,
    val id: Long?,
    val serial: String?,
    val title: String?,
    val phone: String?,
    val phoneAlt: String?,
    val villa: String?,
    val plate: String?,
    val status: String?,
    val notes: String?,
    val locationName: String?,
    val blob: String?,
    val updatedAt: Long?
)
