package com.african.security.data

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.african.security.core.ArabicText
import com.african.security.core.Dates
import com.african.security.core.Passwords
import com.african.security.core.Role
import com.african.security.core.SearchEngine
import com.african.security.core.SearchKind
import com.african.security.core.SearchRowData
import com.african.security.core.SearchSql
import com.african.security.core.Serials
import kotlinx.coroutines.flow.Flow

/**
 * كل عمليات قاعدة البيانات المحلية. لا يوجد أي اتصال بالشبكة في هذا الملف ولا في أي مكان آخر.
 */
class Repository(private val db: AppDatabase) {

    private val locations = db.locationDao()
    private val stats = db.statsDao()
    private val people = db.personDao()
    private val cars = db.vehicleDao()
    private val guests = db.visitorDao()
    private val access = db.accessDao()
    private val incidents = db.incidentDao()
    private val users = db.userDao()

    // ------------------------------------------------------------ الموقعـات

    fun locationStats(): Flow<List<LocationStats>> = stats.flowStats()
    fun totals(): Flow<DashboardTotals> = stats.flowTotals()
    fun allLocations(): Flow<List<LocationEntity>> = locations.flowAll()
    fun activeLocations(): Flow<List<LocationEntity>> = locations.flowActive()

    suspend fun locationsOnce(): List<LocationEntity> = locations.listAll()
    suspend fun location(id: Long): LocationEntity? = locations.byId(id)

    suspend fun saveLocation(existing: LocationEntity?, name: String, code: String, notes: String): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "اسم الموقع مطلوب" }
        val id = if (existing == null) {
            locations.insert(LocationEntity(name = cleanName, code = code.trim(), notes = notes.trim()))
        } else {
            locations.update(existing.copy(name = cleanName, code = code.trim(), notes = notes.trim()))
            existing.id
        }
        refreshLocationBlobs(id, cleanName)
        return id
    }

    suspend fun setLocationArchived(id: Long, archived: Boolean) = locations.setArchived(id, archived)

    /** حذف موقع مع كل سجلاته (لا يمكن التراجع). */
    suspend fun deleteLocation(id: Long) = db.withTransaction {
        people.rawByLocation(id).forEach { people.deleteById(it.id) }
        cars.rawByLocation(id).forEach { cars.deleteById(it.id) }
        guests.rawByLocation(id).forEach { guests.deleteById(it.id) }
        access.rawByLocation(id).forEach { access.deleteById(it.id) }
        incidents.rawByLocation(id).forEach { incidents.deleteById(it.id) }
        locations.deleteById(id)
    }

    /** بعد تغيير اسم موقع: إعادة بناء حقل البحث لكل سجلاته حتى يظل البحث بالاسم صحيحًا. */
    suspend fun refreshLocationBlobs(locationId: Long, locationName: String) = db.withTransaction {
        people.rawByLocation(locationId).forEach { p ->
            people.updateSearchFields(p.id, personBlob(p, locationName), duplicateKeyOf(p))
        }
        cars.rawByLocation(locationId).forEach { v ->
            cars.updateSearchBlob(v.id, vehicleBlob(v, locationName))
        }
        guests.rawByLocation(locationId).forEach { vi ->
            guests.updateSearchBlob(vi.id, visitorBlob(vi, locationName))
        }
        access.rawByLocation(locationId).forEach { a ->
            access.updateSearchBlob(a.id, accessBlob(a, locationName))
        }
        incidents.rawByLocation(locationId).forEach { i ->
            incidents.updateSearchBlob(i.id, incidentBlob(i, locationName))
        }
    }

    // ------------------------------------------------------------ الأشخاص

    fun persons(): Flow<List<PersonEntity>> = people.flowAll()
    fun personsIn(locationId: Long): Flow<List<PersonEntity>> = people.flowByLocation(locationId)

    suspend fun person(id: Long): PersonEntity? = people.byId(id)
    suspend fun personBySerial(serial: String): PersonEntity? = people.bySerial(serial.trim())
    suspend fun allPersons(): List<PersonEntity> = people.listAll()
    suspend fun personsInOnce(locationId: Long): List<PersonEntity> = people.listByLocation(locationId)

    suspend fun findDuplicate(fullName: String, phone: String, villa: String): PersonEntity? =
        people.byDuplicateKey(Serials.duplicateKey(fullName, phone, villa))

    suspend fun savePerson(person: PersonEntity, locationName: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val key = duplicateKeyOf(person)
        val registration = if (person.registrationDate == 0L) Dates.todayEpochDay() else person.registrationDate
        if (person.id == 0L) {
            val prepared = person.copy(
                registrationDate = registration,
                duplicateKey = key,
                searchBlob = personBlob(person.copy(registrationDate = registration), locationName),
                createdAt = now,
                updatedAt = now
            )
            val id = people.insert(prepared)
            val serial = Serials.personSerial(id)
            people.setSerial(id, serial)
            people.updateSearchFields(id, personBlob(prepared.copy(id = id, serial = serial), locationName), key)
            id
        } else {
            val prepared = person.copy(
                registrationDate = registration,
                duplicateKey = key,
                searchBlob = personBlob(person.copy(registrationDate = registration), locationName),
                updatedAt = now
            )
            people.update(prepared)
            person.id
        }
    }

    suspend fun deletePerson(id: Long) = people.deleteById(id)

    suspend fun markExpiredPersons() = people.markExpired(Dates.todayEpochDay())

    // ------------------------------------------------------------ المركبات

    fun vehicles(): Flow<List<VehicleEntity>> = cars.flowAll()
    fun vehiclesIn(locationId: Long): Flow<List<VehicleEntity>> = cars.flowByLocation(locationId)
    suspend fun vehicle(id: Long): VehicleEntity? = cars.byId(id)
    suspend fun allVehicles(): List<VehicleEntity> = cars.listAll()

    suspend fun saveVehicle(vehicle: VehicleEntity, locationName: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val prepared = vehicle.copy(
            plateFull = vehicle.plateFull.ifBlank { (vehicle.plateLetters + " " + vehicle.plateNumbers).trim() },
            searchBlob = vehicleBlob(vehicle, locationName),
            updatedAt = now
        )
        if (vehicle.id == 0L) cars.insert(prepared.copy(createdAt = now)) else {
            cars.update(prepared); vehicle.id
        }
    }

    suspend fun deleteVehicle(id: Long) = cars.deleteById(id)

    // ------------------------------------------------------------ الزوار

    fun visitors(): Flow<List<VisitorEntity>> = guests.flowAll()
    fun visitorsIn(locationId: Long): Flow<List<VisitorEntity>> = guests.flowByLocation(locationId)
    suspend fun visitor(id: Long): VisitorEntity? = guests.byId(id)
    suspend fun allVisitors(): List<VisitorEntity> = guests.listAll()

    suspend fun saveVisitor(visitor: VisitorEntity, locationName: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val visitDate = if (visitor.visitDate == 0L) Dates.todayEpochDay() else visitor.visitDate
        val prepared = visitor.copy(
            visitDate = visitDate,
            searchBlob = visitorBlob(visitor.copy(visitDate = visitDate), locationName),
            updatedAt = now
        )
        if (visitor.id == 0L) guests.insert(prepared.copy(createdAt = now)) else {
            guests.update(prepared); visitor.id
        }
    }

    suspend fun deleteVisitor(id: Long) = guests.deleteById(id)

    // ------------------------------------------------------------ سجلات الدخول

    fun accessRecords(): Flow<List<AccessEntity>> = access.flowAll()
    fun accessIn(locationId: Long): Flow<List<AccessEntity>> = access.flowByLocation(locationId)
    suspend fun accessRecord(id: Long): AccessEntity? = access.byId(id)
    suspend fun allAccess(): List<AccessEntity> = access.listAll()

    suspend fun saveAccess(record: AccessEntity, locationName: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val entryDate = if (record.entryDate == 0L) Dates.todayEpochDay() else record.entryDate
        val prepared = record.copy(
            entryDate = entryDate,
            searchBlob = accessBlob(record.copy(entryDate = entryDate), locationName),
            updatedAt = now
        )
        if (record.id == 0L) access.insert(prepared.copy(createdAt = now)) else {
            access.update(prepared); record.id
        }
    }

    suspend fun deleteAccess(id: Long) = access.deleteById(id)

    // ------------------------------------------------------------ البلاغات

    fun incidents(): Flow<List<IncidentEntity>> = incidents.flowAll()
    fun incidentsIn(locationId: Long): Flow<List<IncidentEntity>> = incidents.flowByLocation(locationId)
    suspend fun incident(id: Long): IncidentEntity? = incidents.byId(id)
    suspend fun allIncidents(): List<IncidentEntity> = incidents.listAll()

    suspend fun saveIncident(incident: IncidentEntity, locationName: String): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        if (incident.id == 0L) {
            val id = incidents.insert(
                incident.copy(searchBlob = incidentBlob(incident, locationName), createdAt = now, updatedAt = now)
            )
            val number = Serials.incidentNumber(id)
            incidents.setNumber(id, number)
            incidents.updateSearchBlob(id, incidentBlob(incident.copy(id = id, incidentNumber = number), locationName))
            id
        } else {
            incidents.update(
                incident.copy(searchBlob = incidentBlob(incident, locationName), updatedAt = now)
            )
            incident.id
        }
    }

    suspend fun deleteIncident(id: Long) = incidents.deleteById(id)

    // ------------------------------------------------------------ البحث

    suspend fun search(query: String, locationIds: List<Long>?): List<SearchRowData> {
        val terms = ArabicText.terms(query)
        if (terms.isEmpty()) return emptyList()
        val built = SearchSql.build(terms, locationIds)
        val rows = db.searchDao().search(SimpleSQLiteQuery(built.sql, built.args.toTypedArray()))
        return SearchEngine.rank(rows.map { it.toSearchRowData() }, terms)
    }

    private fun SearchRowEntity.toSearchRowData(): SearchRowData = SearchRowData(
        kind = SearchKind.from(kind ?: "PERSON"),
        id = id ?: 0L,
        serial = serial.orEmpty(),
        title = title.orEmpty(),
        phone = phone.orEmpty(),
        phoneAlt = phoneAlt.orEmpty(),
        villa = villa.orEmpty(),
        plate = plate.orEmpty(),
        status = status.orEmpty(),
        notes = notes.orEmpty(),
        locationName = locationName.orEmpty(),
        blob = blob.orEmpty(),
        updatedAt = updatedAt ?: 0L
    )

    // ------------------------------------------------------------ المستخدمون

    fun users(): Flow<List<UserEntity>> = users.flowAll()
    suspend fun usersOnce(): List<UserEntity> = users.listAll()
    suspend fun user(id: Long): UserEntity? = users.byId(id)

    suspend fun authenticate(username: String, password: String): UserEntity? {
        val user = users.byUsername(username.trim()) ?: return null
        if (!user.active) return null
        return if (Passwords.verify(password, user.salt, user.passwordHash)) user else null
    }

    suspend fun createUser(
        username: String,
        displayName: String,
        password: String,
        role: Role,
        allowedLocationIds: List<Long>
    ): Long {
        val salt = Passwords.newSalt()
        return users.insert(
            UserEntity(
                username = username.trim(),
                displayName = displayName.trim().ifEmpty { username.trim() },
                role = role,
                passwordHash = Passwords.hash(password, salt),
                salt = salt,
                allowedLocationIds = UserEntity.encodeIds(allowedLocationIds)
            )
        )
    }

    suspend fun updateUser(
        user: UserEntity,
        displayName: String,
        role: Role,
        allowedLocationIds: List<Long>,
        active: Boolean,
        newPassword: String?
    ): Unit = db.withTransaction {
        var updated = user.copy(
            displayName = displayName.trim().ifEmpty { user.username },
            role = role,
            allowedLocationIds = UserEntity.encodeIds(allowedLocationIds),
            active = active
        )
        if (!newPassword.isNullOrBlank()) {
            val salt = Passwords.newSalt()
            updated = updated.copy(salt = salt, passwordHash = Passwords.hash(newPassword, salt))
        }
        users.update(updated)
    }

    suspend fun changePassword(user: UserEntity, newPassword: String) = db.withTransaction {
        val salt = Passwords.newSalt()
        users.update(user.copy(salt = salt, passwordHash = Passwords.hash(newPassword, salt)))
    }

    suspend fun deleteUser(id: Long) = users.deleteById(id)

    suspend fun adminUser(): UserEntity? {
        val all = users.listAll()
        return all.firstOrNull { it.role == Role.ADMIN && it.active } ?: all.firstOrNull()
    }

    /** موقع افتراضي عند أول تشغيل حتى يمكن تسجيل الأشخاص فورًا. */
    suspend fun ensureSeedLocation() {
        if (locations.listAll().isEmpty()) {
            saveLocation(null, "الموقع الرئيسي", "MAIN", "أُنشئ تلقائيًا عند أول تشغيل")
        }
    }

    suspend fun ensureSeedUser() {
        if (users.count() == 0) {
            createUser(
                username = "admin",
                displayName = "مدير النظام",
                password = "admin123",
                role = Role.ADMIN,
                allowedLocationIds = emptyList()
            )
        }
    }

    // ------------------------------------------------------------ بناء حقول البحث

    private fun duplicateKeyOf(p: PersonEntity): String =
        Serials.duplicateKey(p.fullName, p.phone, p.villaNumber)

    private fun personBlob(p: PersonEntity, locationName: String): String = SearchSql.blob(
        listOf(
            p.serial, p.fullName, p.personType.labelAr, p.personType.name, p.villaNumber,
            p.plateLetters, p.plateNumbers, p.plateFull, p.phone, p.phoneAlt, p.nationalId,
            locationName, p.status.labelAr, p.notes, Serials.qrPayload(p.serial)
        )
    )

    private fun vehicleBlob(v: VehicleEntity, locationName: String): String = SearchSql.blob(
        listOf(
            v.plateLetters, v.plateNumbers, v.plateFull, v.make, v.model, v.color,
            v.ownerName, v.personSerial, v.villaNumber, v.phone, locationName,
            v.authorization.labelAr, v.notes
        )
    )

    private fun visitorBlob(v: VisitorEntity, locationName: String): String = SearchSql.blob(
        listOf(
            v.fullName, v.phone, v.nationalId, v.plateFull, v.destinationVilla, v.hostName,
            v.guardName, v.status.labelAr, v.notes, locationName
        )
    )

    private fun accessBlob(a: AccessEntity, locationName: String): String = SearchSql.blob(
        listOf(
            a.personName, a.serial, a.personType.labelAr, a.plateFull, a.villaNumber,
            a.guardName, a.accessStatus.labelAr, a.notes, locationName
        )
    )

    private fun incidentBlob(i: IncidentEntity, locationName: String): String = SearchSql.blob(
        listOf(
            i.incidentNumber, i.type, i.description, i.personsInvolved, i.guardName,
            i.actionsTaken, i.status.labelAr, i.notes, locationName
        )
    )
}
