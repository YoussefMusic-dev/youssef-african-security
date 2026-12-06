package com.african.security.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.african.security.core.Role

class Converters {

    @TypeConverter
    fun personTypeToString(value: PersonType?): String = value?.name ?: PersonType.OTHER.name

    @TypeConverter
    fun stringToPersonType(value: String?): PersonType =
        value?.let { runCatching { PersonType.valueOf(it) }.getOrNull() } ?: PersonType.OTHER

    @TypeConverter
    fun recordStatusToString(value: RecordStatus?): String = value?.name ?: RecordStatus.ACTIVE.name

    @TypeConverter
    fun stringToRecordStatus(value: String?): RecordStatus =
        value?.let { runCatching { RecordStatus.valueOf(it) }.getOrNull() } ?: RecordStatus.ACTIVE

    @TypeConverter
    fun authStatusToString(value: AuthStatus?): String = value?.name ?: AuthStatus.AUTHORIZED.name

    @TypeConverter
    fun stringToAuthStatus(value: String?): AuthStatus =
        value?.let { runCatching { AuthStatus.valueOf(it) }.getOrNull() } ?: AuthStatus.AUTHORIZED

    @TypeConverter
    fun visitStatusToString(value: VisitStatus?): String = value?.name ?: VisitStatus.INSIDE.name

    @TypeConverter
    fun stringToVisitStatus(value: String?): VisitStatus =
        value?.let { runCatching { VisitStatus.valueOf(it) }.getOrNull() } ?: VisitStatus.INSIDE

    @TypeConverter
    fun accessStatusToString(value: AccessStatus?): String = value?.name ?: AccessStatus.ENTERED.name

    @TypeConverter
    fun stringToAccessStatus(value: String?): AccessStatus =
        value?.let { runCatching { AccessStatus.valueOf(it) }.getOrNull() } ?: AccessStatus.ENTERED

    @TypeConverter
    fun incidentStatusToString(value: IncidentStatus?): String = value?.name ?: IncidentStatus.OPEN.name

    @TypeConverter
    fun stringToIncidentStatus(value: String?): IncidentStatus =
        value?.let { runCatching { IncidentStatus.valueOf(it) }.getOrNull() } ?: IncidentStatus.OPEN

    @TypeConverter
    fun roleToString(value: Role?): String = value?.name ?: Role.GUARD.name

    @TypeConverter
    fun stringToRole(value: String?): Role =
        value?.let { runCatching { Role.valueOf(it) }.getOrNull() } ?: Role.GUARD
}

@Database(
    entities = [
        LocationEntity::class,
        PersonEntity::class,
        VehicleEntity::class,
        VisitorEntity::class,
        AccessEntity::class,
        IncidentEntity::class,
        UserEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun locationDao(): LocationDao
    abstract fun statsDao(): StatsDao
    abstract fun personDao(): PersonDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun visitorDao(): VisitorDao
    abstract fun accessDao(): AccessDao
    abstract fun incidentDao(): IncidentDao
    abstract fun userDao(): UserDao
    abstract fun searchDao(): SearchDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "african_security.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
