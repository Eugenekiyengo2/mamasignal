package org.mamasignal.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.mamasignal.app.security.KeyVault
import org.mamasignal.core.Facility
import org.mamasignal.core.Protein
import org.mamasignal.core.Reading
import org.mamasignal.core.ReadingSource
import org.mamasignal.core.RiskFactor
import org.mamasignal.core.Symptom
import java.util.UUID

fun newUuid(): String = UUID.randomUUID().toString()

@Entity(tableName = "mothers", indices = [Index(value = ["uuid"], unique = true)])
data class MotherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = newUuid(),
    /** Display name, first name then surname. Kept for lists, sorting and older servers. */
    val name: String,
    val firstName: String = "",
    val surname: String = "",
    val ageYears: Int,
    /** Date of birth as UTC midnight (what the date picker gives). Null when she does not know it: then [ageYears] was entered. */
    val dob: Long? = null,
    /** Her full profile as JSON (core MotherProfile, see ProfileJson). Null until "Complete her profile" is used. */
    val profile: String? = null,
    /** When she agreed to her details being recorded, and which health worker explained it. */
    val consentAt: Long? = null,
    val consentBy: String? = null,
    /** Separate agreement for a photo. The photo itself is an encrypted file on this phone only and is never synced. */
    val photoConsent: Boolean = false,
    val photoFile: String? = null,
    val parish: String,
    val phone: String?,
    val gestationalWeeksAtRegistration: Int,
    val registeredAt: Long,
    val riskFactors: String,
    val highRisk: Boolean,
    val deliveredAt: Long? = null,
    val preventionReferred: Boolean = false,
    val aspirinStarted: Boolean = false,
    val calciumStarted: Boolean = false,
    val echisId: String? = null,
    /** core IdType name: NATIONAL_ID, PASSPORT, REFUGEE or NONE. Null for mothers registered before build 0.4. */
    val idType: String? = null,
    /** Upper case, no spaces; null when she has no ID. */
    val idNumber: String? = null,
    /** Sample mother for demonstrations: never synced, never sends SMS, removed with "Remove sample mothers". */
    val demo: Boolean = false,
    /** Comma-separated core Outcome names. */
    val outcomes: String? = null,
    val outcomeRecordedAt: Long? = null,
    val updatedAt: Long = registeredAt,
    val dirty: Boolean = true,
) {
    @get:Ignore
    val factors: Set<RiskFactor>
        get() = riskFactors.split(',').filter { it.isNotBlank() }.mapNotNull { n -> RiskFactor.entries.find { it.name == n } }.toSet()

    fun gestationalWeeksAt(timeMillis: Long): Int =
        gestationalWeeksAtRegistration + ((timeMillis - registeredAt) / (7L * 24 * 60 * 60 * 1000)).toInt()
}

@Entity(
    tableName = "readings",
    foreignKeys = [ForeignKey(entity = MotherEntity::class, parentColumns = ["id"], childColumns = ["motherId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("motherId"), Index(value = ["uuid"], unique = true)],
)
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = newUuid(),
    val motherId: Long,
    val timestamp: Long,
    val gestationalWeeks: Int?,
    val systolic: Int,
    val diastolic: Int,
    val protein: String,
    val symptoms: String,
    val postpartum: Boolean,
    val source: String,
    val level: String,
    val reasons: String,
    /** Her weight at this check, when the health worker has a scale. */
    val weightKg: Double? = null,
    val dirty: Boolean = true,
) {
    fun toCore() = Reading(
        timestampMillis = timestamp,
        gestationalWeeks = gestationalWeeks,
        systolic = systolic,
        diastolic = diastolic,
        protein = Protein.valueOf(protein),
        symptoms = symptoms.split(',').filter { it.isNotBlank() }.map { Symptom.valueOf(it) }.toSet(),
        postpartum = postpartum,
        source = ReadingSource.valueOf(source),
    )
    @get:Ignore
    val reasonList: List<String> get() = reasons.split('\n').filter { it.isNotBlank() }
}

@Entity(tableName = "facilities")
data class FacilityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val distanceKm: Double,
    val hasMagnesiumSulfate: Boolean,
    val hasAntihypertensives: Boolean,
    val midwifeOnDuty: Boolean,
) {
    fun toCore() = Facility(id, name, distanceKm, hasMagnesiumSulfate, hasAntihypertensives, midwifeOnDuty)
}

object ReferralStatus {
    const val CREATED = "CREATED"
    const val ALERTED = "ALERTED"
    const val ARRIVED = "ARRIVED"
    const val TREATED = "TREATED"
    const val ESCALATED = "ESCALATED"

    fun of(r: ReferralEntity) = when {
        r.treatedAt != null -> TREATED
        r.arrivedAt != null -> ARRIVED
        r.escalatedAt != null -> ESCALATED
        r.alertSentAt != null -> ALERTED
        else -> CREATED
    }
}

@Entity(tableName = "referrals", indices = [Index("motherId"), Index(value = ["uuid"], unique = true)])
data class ReferralEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = newUuid(),
    val motherId: Long,
    val readingId: Long,
    val facilityId: String?,
    val createdAt: Long,
    val alertSentAt: Long? = null,
    val transportBookedAt: Long? = null,
    val arrivedAt: Long? = null,
    val treatedAt: Long? = null,
    val escalatedAt: Long? = null,
    val treatment: String? = null,
    val status: String = ReferralStatus.CREATED,
    /** "vht" when the health worker recorded it, "facility" when the facility confirmed it in its app. */
    val confirmedBy: String? = null,
    val updatedAt: Long = createdAt,
    val dirty: Boolean = true,
) {
    @get:Ignore
    val isOpen: Boolean get() = status != ReferralStatus.TREATED
}

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipient: String,
    val body: String,
    val createdAt: Long,
    val sentAt: Long? = null,
    val status: String = "QUEUED",
)

@Dao
interface MamaDao {
    @Query("SELECT * FROM mothers ORDER BY name") fun mothers(): Flow<List<MotherEntity>>
    @Query("SELECT * FROM mothers WHERE id = :id") fun mother(id: Long): Flow<MotherEntity?>
    @Query("SELECT * FROM mothers WHERE id = :id") suspend fun motherOnce(id: Long): MotherEntity?
    @Insert suspend fun insertMother(m: MotherEntity): Long
    @Query("SELECT * FROM mothers WHERE idType = :type AND idNumber = :number LIMIT 1") suspend fun motherByIdNumber(type: String, number: String): MotherEntity?
    @Update suspend fun updateMother(m: MotherEntity)

    @Query("SELECT * FROM readings ORDER BY timestamp") fun readings(): Flow<List<ReadingEntity>>
    @Query("SELECT * FROM readings WHERE motherId = :motherId ORDER BY timestamp") fun readingsFor(motherId: Long): Flow<List<ReadingEntity>>
    @Query("SELECT * FROM readings WHERE motherId = :motherId ORDER BY timestamp") suspend fun readingsForOnce(motherId: Long): List<ReadingEntity>
    @Query("SELECT * FROM readings WHERE id = :id") suspend fun readingOnce(id: Long): ReadingEntity?
    @Insert suspend fun insertReading(r: ReadingEntity): Long

    @Query("SELECT * FROM facilities ORDER BY distanceKm") fun facilities(): Flow<List<FacilityEntity>>
    @Query("SELECT * FROM facilities") suspend fun facilitiesOnce(): List<FacilityEntity>
    @Query("SELECT * FROM facilities WHERE id = :id") suspend fun facilityOnce(id: String): FacilityEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertFacilities(f: List<FacilityEntity>)

    @Query("SELECT * FROM referrals ORDER BY createdAt DESC") fun referrals(): Flow<List<ReferralEntity>>
    @Query("SELECT * FROM referrals WHERE id = :id") fun referral(id: Long): Flow<ReferralEntity?>
    @Query("SELECT * FROM referrals WHERE id = :id") suspend fun referralOnce(id: Long): ReferralEntity?
    @Query("SELECT * FROM referrals WHERE uuid = :uuid") suspend fun referralByUuid(uuid: String): ReferralEntity?
    @Insert suspend fun insertReferral(r: ReferralEntity): Long
    @Update suspend fun updateReferral(r: ReferralEntity)

    @Insert suspend fun insertOutbox(o: OutboxEntity): Long
    @Update suspend fun updateOutbox(o: OutboxEntity)
    @Query("SELECT * FROM outbox ORDER BY createdAt DESC LIMIT 50") fun outbox(): Flow<List<OutboxEntity>>

    // ----- sync -----
    @Query("SELECT * FROM mothers WHERE dirty = 1 AND demo = 0") suspend fun dirtyMothers(): List<MotherEntity>
    @Query("SELECT * FROM readings WHERE dirty = 1 AND motherId NOT IN (SELECT id FROM mothers WHERE demo = 1)") suspend fun dirtyReadings(): List<ReadingEntity>
    @Query("SELECT * FROM referrals WHERE dirty = 1 AND motherId NOT IN (SELECT id FROM mothers WHERE demo = 1)") suspend fun dirtyReferrals(): List<ReferralEntity>

    // ----- sample mothers for demonstrations -----
    @Query("SELECT COUNT(*) FROM mothers WHERE demo = 1") fun demoCount(): Flow<Int>
    @Query("DELETE FROM referrals WHERE motherId IN (SELECT id FROM mothers WHERE demo = 1)") suspend fun deleteDemoReferrals()
    @Query("DELETE FROM readings WHERE motherId IN (SELECT id FROM mothers WHERE demo = 1)") suspend fun deleteDemoReadings()
    @Query("DELETE FROM mothers WHERE demo = 1") suspend fun deleteDemoMothers()
    @Query("SELECT * FROM mothers") suspend fun allMothers(): List<MotherEntity>
    @Query("SELECT id, uuid FROM readings") suspend fun readingUuids(): List<IdUuid>
    @Query("UPDATE mothers SET dirty = 0 WHERE uuid = :uuid AND updatedAt <= :sentUpdatedAt") suspend fun markMotherClean(uuid: String, sentUpdatedAt: Long)
    @Query("UPDATE readings SET dirty = 0 WHERE uuid = :uuid") suspend fun markReadingClean(uuid: String)
    @Query("UPDATE referrals SET dirty = 0 WHERE uuid = :uuid AND updatedAt <= :sentUpdatedAt") suspend fun markReferralClean(uuid: String, sentUpdatedAt: Long)
}

data class IdUuid(val id: Long, val uuid: String)

@Database(
    entities = [MotherEntity::class, ReadingEntity::class, FacilityEntity::class, ReferralEntity::class, OutboxEntity::class],
    version = 7,
    exportSchema = true,
)
abstract class MamaDatabase : RoomDatabase() {
    abstract fun dao(): MamaDao

    companion object {
        @Volatile private var instance: MamaDatabase? = null
        private const val NAME = "mamasignal-secure.db"

        fun get(context: Context): MamaDatabase = instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

        private fun build(context: Context): MamaDatabase {
            System.loadLibrary("sqlcipher")
            // Build 0.1 kept an unencrypted test database. It held no field data, so it is removed rather than migrated.
            context.deleteDatabase("mamasignal.db")
            val factory = SupportOpenHelperFactory(KeyVault(context).databasePassphrase())
            return Room.databaseBuilder(context, MamaDatabase::class.java, NAME)
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // SAMPLE facilities so the app works before the first sync. The server's list replaces them.
                        SAMPLE_FACILITIES.forEach { f ->
                            db.execSQL(
                                "INSERT INTO facilities (id, name, phone, distanceKm, hasMagnesiumSulfate, hasAntihypertensives, midwifeOnDuty) VALUES (?, ?, ?, ?, ?, ?, ?)",
                                arrayOf<Any>(f.id, f.name, f.phone, f.distanceKm, if (f.hasMagnesiumSulfate) 1 else 0, if (f.hasAntihypertensives) 1 else 0, if (f.midwifeOnDuty) 1 else 0),
                            )
                        }
                    }
                })
                .build()
        }

        /** Build 0.3: eCHIS client ID and pregnancy outcome. */
        /** Build 0.7: full profile, consent, photo, weight at checks. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mothers ADD COLUMN profile TEXT")
                db.execSQL("ALTER TABLE mothers ADD COLUMN consentAt INTEGER")
                db.execSQL("ALTER TABLE mothers ADD COLUMN consentBy TEXT")
                db.execSQL("ALTER TABLE mothers ADD COLUMN photoConsent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE mothers ADD COLUMN photoFile TEXT")
                db.execSQL("ALTER TABLE readings ADD COLUMN weightKg REAL")
            }
        }

        /** Build 0.6: date of birth. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mothers ADD COLUMN dob INTEGER")
            }
        }

        /** Build 0.5: sample mothers for demonstrations. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mothers ADD COLUMN demo INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Build 0.4: first name and surname, identity document. Existing names are split at the first space. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mothers ADD COLUMN firstName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mothers ADD COLUMN surname TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE mothers ADD COLUMN idType TEXT")
                db.execSQL("ALTER TABLE mothers ADD COLUMN idNumber TEXT")
                db.execSQL(
                    "UPDATE mothers SET " +
                        "firstName = CASE WHEN instr(trim(name), ' ') > 0 THEN substr(trim(name), 1, instr(trim(name), ' ') - 1) ELSE trim(name) END, " +
                        "surname = CASE WHEN instr(trim(name), ' ') > 0 THEN trim(substr(trim(name), instr(trim(name), ' ') + 1)) ELSE '' END"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE mothers ADD COLUMN echisId TEXT")
                db.execSQL("ALTER TABLE mothers ADD COLUMN outcomes TEXT")
                db.execSQL("ALTER TABLE mothers ADD COLUMN outcomeRecordedAt INTEGER")
            }
        }

        val SAMPLE_FACILITIES = listOf(
            FacilityEntity("f1", "Hillside Health Centre III (sample)", "0700000001", 6.0, true, true, true),
            FacilityEntity("f2", "Lakeview Health Centre IV (sample)", "0700000002", 14.0, true, true, true),
            FacilityEntity("f3", "Ridge Health Centre II (sample)", "0700000003", 3.0, false, false, true),
            FacilityEntity("f4", "District Referral Hospital (sample)", "0700000004", 38.0, true, true, true),
        )
    }
}
