package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WalletEntity::class,
        TransactionEntity::class,
        PeopleEntryEntity::class,
        PeopleRepaymentEntity::class,
        CommuteLogEntity::class,
        VaultActivityEntity::class,
        ImportBatchEntity::class,
        AiChatMessageEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PocketDatabase : RoomDatabase() {
    abstract fun pocketDao(): PocketDao

    companion object {
        @Volatile
        private var REAL_INSTANCE: PocketDatabase? = null

        @Volatile
        private var DEMO_INSTANCE: PocketDatabase? = null

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN fingerprint TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN importBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people_ledger ADD COLUMN fingerprint TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people_ledger ADD COLUMN importBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE commute_logs ADD COLUMN fingerprint TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE commute_logs ADD COLUMN importBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vault_activity ADD COLUMN fingerprint TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vault_activity ADD COLUMN importBatchId TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS import_batches (
                        batchId TEXT NOT NULL PRIMARY KEY,
                        fileName TEXT NOT NULL,
                        format TEXT NOT NULL,
                        importedAt INTEGER NOT NULL,
                        insertedCount INTEGER NOT NULL,
                        skippedDuplicates INTEGER NOT NULL,
                        transportCount INTEGER NOT NULL,
                        totalIncomePaisa INTEGER NOT NULL,
                        totalExpensePaisa INTEGER NOT NULL,
                        transferCount INTEGER NOT NULL,
                        peopleCount INTEGER NOT NULL,
                        isUndone INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PocketDatabase {
            return REAL_INSTANCE ?: synchronized(this) {
                REAL_INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PocketDatabase::class.java,
                    "pocket_ledger.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { REAL_INSTANCE = it }
            }
        }

        /**
         * Completely isolated local Room database used ONLY for Debug/Preview Demo Mode
         * so real user data in pocket_ledger.db is never modified or mixed.
         */
        fun getDemoInstance(context: Context): PocketDatabase {
            return DEMO_INSTANCE ?: synchronized(this) {
                DEMO_INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PocketDatabase::class.java,
                    "pocket_demo.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { DEMO_INSTANCE = it }
            }
        }
    }
}
