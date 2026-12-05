package ru.bereza.megakart.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CardEntity::class,
        BarcodeEntity::class,
        CardImageEntity::class,
        StoreEntity::class,
        CardLocationEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class MegaKartDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao
    abstract fun storeDao(): StoreDao
    abstract fun syncDao(): SyncDao
    abstract fun locationDao(): CardLocationDao

    companion object {
        private const val NAME = "megakart.db"

        /** Версия 2: ссылка на фирменный макет карты для карточки и магазина. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN artworkAsset TEXT")
                db.execSQL("ALTER TABLE stores ADD COLUMN artworkAsset TEXT")
            }
        }

        /** Версия 3: локальные геоточки магазинов (координаты в зашифрованном виде). */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `card_locations` (
                        `id` TEXT NOT NULL,
                        `cardId` TEXT NOT NULL,
                        `latitude` TEXT NOT NULL,
                        `longitude` TEXT NOT NULL,
                        `radiusMeters` INTEGER NOT NULL,
                        `label` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`cardId`) REFERENCES `cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_card_locations_cardId` ON `card_locations` (`cardId`)"
                )
            }
        }


        /** Версия 4: свой макет карты, загруженный из галереи. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN customArt TEXT")
            }
        }

        @Volatile
        private var instance: MegaKartDatabase? = null

        fun get(context: Context): MegaKartDatabase = instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

        private fun build(context: Context): MegaKartDatabase =
            Room.databaseBuilder(context, MegaKartDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                // Откат на старую версию НЕ удаляет данные: пользователь терял карты
        // после установки предыдущей сборки. Оставляем базу как есть.
        .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = false)
                .build()
    }
}
