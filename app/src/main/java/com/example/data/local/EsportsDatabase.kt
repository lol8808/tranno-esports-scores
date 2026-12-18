package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TeamEntity::class,
        PlayerEntity::class,
        RegionGroupEntity::class,
        UserPreferenceEntity::class,
        MatchAlertPreferenceEntity::class,
        MatchReminderEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class EsportsDatabase : RoomDatabase() {
    abstract fun teamDao(): TeamDao
    abstract fun playerDao(): PlayerDao
    abstract fun regionDao(): RegionDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun matchAlertPreferencesDao(): MatchAlertPreferencesDao
    abstract fun matchReminderDao(): MatchReminderDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `match_alert_preferences` (
                        `matchId` TEXT NOT NULL,
                        `notifyMatchPoints` INTEGER NOT NULL,
                        `notifyClutches` INTEGER NOT NULL,
                        `notifyMapDeciders` INTEGER NOT NULL,
                        PRIMARY KEY(`matchId`)
                    )""".trimIndent()
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // An empty string is the honest default: it means "this team has no logo
                // the sources gave us", which is what the monogram badge renders.
                db.execSQL("ALTER TABLE `teams` ADD COLUMN `logoUrl` TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `match_reminders` (
                        `matchId` TEXT NOT NULL,
                        `fireAtMillis` INTEGER NOT NULL,
                        `startAtMillis` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `subText` TEXT NOT NULL,
                        PRIMARY KEY(`matchId`)
                    )""".trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: EsportsDatabase? = null

        fun getDatabase(context: Context): EsportsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    EsportsDatabase::class.java,
                    "esports_local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        // Dedicated helper for fast in-memory Robolectric & unit testing
        fun createInMemory(context: Context): EsportsDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                EsportsDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}
