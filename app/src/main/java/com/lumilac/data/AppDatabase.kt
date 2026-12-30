package com.lumilac.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FaceProfileEntity::class, ScanLogEntity::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun faceDao(): FaceDao
    abstract fun scanLogDao(): ScanLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `face_profiles_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `employeeId` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `imagePath` TEXT,
                        `featureVectorJson` TEXT NOT NULL,
                        `registeredAt` INTEGER NOT NULL,
                        `timesRecognized` INTEGER NOT NULL,
                        `lastSeenAt` INTEGER NOT NULL,
                        `serverEmployeeId` INTEGER NOT NULL,
                        `branchId` INTEGER NOT NULL,
                        `active` INTEGER NOT NULL,
                        `updatedAtIso` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `face_profiles_new` (
                        `id`, `name`, `employeeId`, `department`, `category`, `notes`,
                        `imagePath`, `featureVectorJson`, `registeredAt`, `timesRecognized`,
                        `lastSeenAt`, `serverEmployeeId`, `branchId`, `active`, `updatedAtIso`
                    )
                    SELECT
                        `id`, `name`, `employeeId`, `department`, `category`, `notes`,
                        `imagePath`, `featureVectorJson`, `registeredAt`, `timesRecognized`,
                        `lastSeenAt`, `serverEmployeeId`, `branchId`, `active`, `updatedAtIso`
                    FROM `face_profiles`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `face_profiles`")
                db.execSQL("ALTER TABLE `face_profiles_new` RENAME TO `face_profiles`")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "face_recognition_db"
                ).addMigrations(MIGRATION_4_5)
                 .fallbackToDestructiveMigration()
                 .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
