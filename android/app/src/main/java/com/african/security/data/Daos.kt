package com.african.security.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationDao {

    @Query("SELECT * FROM locations ORDER BY archived ASC, name COLLATE NOCASE ASC")
    fun flowAll(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE archived = 0 ORDER BY name COLLATE NOCASE ASC")
    fun flowActive(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations ORDER BY archived ASC, name COLLATE NOCASE ASC")
    suspend fun listAll(): List<LocationEntity>

    @Query("SELECT * FROM locations WHERE id = :id")
    suspend fun byId(id: Long): LocationEntity?

    @Insert
    suspend fun insert(location: LocationEntity): Long

    @Update
    suspend fun update(location: LocationEntity)

    @Query("UPDATE locations SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM locations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM persons WHERE locationId = :id")
    suspend fun personCount(id: Long): Int
}

@Dao
interface StatsDao {

    @Query(
        """
        SELECT l.id AS id, l.name AS name, l.archived AS archived,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id) AS persons,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id AND p.personType = 'OWNER') AS owners,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id AND p.personType = 'TENANT') AS tenants,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id AND p.personType IN ('OWNER_DRIVER','TENANT_DRIVER')) AS drivers,
          (SELECT COUNT(*) FROM vehicles v WHERE v.locationId = l.id) AS vehicles,
          (SELECT COUNT(*) FROM visitors vi WHERE vi.locationId = l.id) AS visitors,
          (SELECT COUNT(*) FROM access_records a WHERE a.locationId = l.id) AS access,
          (SELECT COUNT(*) FROM incidents i WHERE i.locationId = l.id) AS incidents,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id AND p.status = 'ACTIVE') AS active,
          (SELECT COUNT(*) FROM persons p WHERE p.locationId = l.id AND p.status != 'ACTIVE') AS inactive
        FROM locations l
        ORDER BY l.archived ASC, l.name COLLATE NOCASE ASC
        """
    )
    fun flowStats(): Flow<List<LocationStats>>

    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM persons) AS persons,
          (SELECT COUNT(*) FROM vehicles) AS vehicles,
          (SELECT COUNT(*) FROM visitors) AS visitors,
          (SELECT COUNT(*) FROM persons WHERE personType = 'OWNER') AS owners,
          (SELECT COUNT(*) FROM persons WHERE personType = 'TENANT') AS tenants,
          (SELECT COUNT(*) FROM persons WHERE personType IN ('OWNER_DRIVER','TENANT_DRIVER')) AS drivers,
          (SELECT COUNT(*) FROM persons WHERE status = 'ACTIVE') AS active,
          (SELECT COUNT(*) FROM persons WHERE status != 'ACTIVE') AS inactive,
          (SELECT COUNT(*) FROM access_records) AS access,
          (SELECT COUNT(*) FROM incidents) AS incidents
        """
    )
    fun flowTotals(): Flow<DashboardTotals>
}

@Dao
interface PersonDao {

    @Insert
    suspend fun insert(person: PersonEntity): Long

    @Update
    suspend fun update(person: PersonEntity)

    @Query("DELETE FROM persons WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM persons WHERE id = :id")
    suspend fun byId(id: Long): PersonEntity?

    @Query("SELECT * FROM persons WHERE serial = :serial LIMIT 1")
    suspend fun bySerial(serial: String): PersonEntity?

    @Query("SELECT * FROM persons WHERE duplicateKey = :key LIMIT 1")
    suspend fun byDuplicateKey(key: String): PersonEntity?

    @Query("SELECT * FROM persons ORDER BY updatedAt DESC")
    fun flowAll(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM persons WHERE locationId = :locationId ORDER BY updatedAt DESC")
    fun flowByLocation(locationId: Long): Flow<List<PersonEntity>>

    @Query("SELECT * FROM persons ORDER BY serial ASC")
    suspend fun listAll(): List<PersonEntity>

    @Query("SELECT * FROM persons WHERE locationId = :locationId ORDER BY serial ASC")
    suspend fun listByLocation(locationId: Long): List<PersonEntity>

    @Query("SELECT * FROM persons WHERE locationId = :locationId")
    suspend fun rawByLocation(locationId: Long): List<PersonEntity>

    @Query("UPDATE persons SET serial = :serial WHERE id = :id")
    suspend fun setSerial(id: Long, serial: String)

    @Query("UPDATE persons SET searchBlob = :blob, duplicateKey = :duplicateKey WHERE id = :id")
    suspend fun updateSearchFields(id: Long, blob: String, duplicateKey: String)

    @Query("UPDATE persons SET status = 'EXPIRED' WHERE expirationDate IS NOT NULL AND expirationDate < :today AND status = 'ACTIVE'")
    suspend fun markExpired(today: Long)
}

@Dao
interface VehicleDao {

    @Insert
    suspend fun insert(vehicle: VehicleEntity): Long

    @Update
    suspend fun update(vehicle: VehicleEntity)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun byId(id: Long): VehicleEntity?

    @Query("SELECT * FROM vehicles ORDER BY updatedAt DESC")
    fun flowAll(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE locationId = :locationId ORDER BY updatedAt DESC")
    fun flowByLocation(locationId: Long): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles ORDER BY plateFull ASC")
    suspend fun listAll(): List<VehicleEntity>

    @Query("SELECT * FROM vehicles WHERE locationId = :locationId")
    suspend fun rawByLocation(locationId: Long): List<VehicleEntity>

    @Query("UPDATE vehicles SET searchBlob = :blob WHERE id = :id")
    suspend fun updateSearchBlob(id: Long, blob: String)
}

@Dao
interface VisitorDao {

    @Insert
    suspend fun insert(visitor: VisitorEntity): Long

    @Update
    suspend fun update(visitor: VisitorEntity)

    @Query("DELETE FROM visitors WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM visitors WHERE id = :id")
    suspend fun byId(id: Long): VisitorEntity?

    @Query("SELECT * FROM visitors ORDER BY updatedAt DESC")
    fun flowAll(): Flow<List<VisitorEntity>>

    @Query("SELECT * FROM visitors WHERE locationId = :locationId ORDER BY updatedAt DESC")
    fun flowByLocation(locationId: Long): Flow<List<VisitorEntity>>

    @Query("SELECT * FROM visitors ORDER BY updatedAt DESC")
    suspend fun listAll(): List<VisitorEntity>

    @Query("SELECT * FROM visitors WHERE locationId = :locationId")
    suspend fun rawByLocation(locationId: Long): List<VisitorEntity>

    @Query("UPDATE visitors SET searchBlob = :blob WHERE id = :id")
    suspend fun updateSearchBlob(id: Long, blob: String)
}

@Dao
interface AccessDao {

    @Insert
    suspend fun insert(record: AccessEntity): Long

    @Update
    suspend fun update(record: AccessEntity)

    @Query("DELETE FROM access_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM access_records WHERE id = :id")
    suspend fun byId(id: Long): AccessEntity?

    @Query("SELECT * FROM access_records ORDER BY updatedAt DESC")
    fun flowAll(): Flow<List<AccessEntity>>

    @Query("SELECT * FROM access_records WHERE locationId = :locationId ORDER BY updatedAt DESC")
    fun flowByLocation(locationId: Long): Flow<List<AccessEntity>>

    @Query("SELECT * FROM access_records ORDER BY updatedAt DESC")
    suspend fun listAll(): List<AccessEntity>

    @Query("SELECT * FROM access_records WHERE locationId = :locationId")
    suspend fun rawByLocation(locationId: Long): List<AccessEntity>

    @Query("UPDATE access_records SET searchBlob = :blob WHERE id = :id")
    suspend fun updateSearchBlob(id: Long, blob: String)
}

@Dao
interface IncidentDao {

    @Insert
    suspend fun insert(incident: IncidentEntity): Long

    @Update
    suspend fun update(incident: IncidentEntity)

    @Query("DELETE FROM incidents WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM incidents WHERE id = :id")
    suspend fun byId(id: Long): IncidentEntity?

    @Query("SELECT * FROM incidents ORDER BY dateTime DESC")
    fun flowAll(): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM incidents WHERE locationId = :locationId ORDER BY dateTime DESC")
    fun flowByLocation(locationId: Long): Flow<List<IncidentEntity>>

    @Query("SELECT * FROM incidents ORDER BY dateTime DESC")
    suspend fun listAll(): List<IncidentEntity>

    @Query("SELECT * FROM incidents WHERE locationId = :locationId")
    suspend fun rawByLocation(locationId: Long): List<IncidentEntity>

    @Query("UPDATE incidents SET incidentNumber = :number WHERE id = :id")
    suspend fun setNumber(id: Long, number: String)

    @Query("UPDATE incidents SET searchBlob = :blob WHERE id = :id")
    suspend fun updateSearchBlob(id: Long, blob: String)
}

@Dao
interface UserDao {

    @Query("SELECT * FROM users ORDER BY username COLLATE NOCASE ASC")
    fun flowAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY username COLLATE NOCASE ASC")
    suspend fun listAll(): List<UserEntity>

    @Query("SELECT * FROM users WHERE username = :username COLLATE NOCASE LIMIT 1")
    suspend fun byUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id")
    suspend fun byId(id: Long): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun count(): Int

    @Insert
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SearchDao {

    @RawQuery
    suspend fun search(query: SupportSQLiteQuery): List<SearchRowEntity>
}
