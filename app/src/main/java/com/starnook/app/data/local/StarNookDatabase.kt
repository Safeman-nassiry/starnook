package com.starnook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.starnook.app.data.local.dao.CollectionDao
import com.starnook.app.data.local.dao.PlaceCommentDao
import com.starnook.app.data.local.dao.PlaceDao
import com.starnook.app.data.local.dao.SavedPlaceDao
import com.starnook.app.data.local.dao.VisitDao
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.VisitEntity

@Database(
    entities = [
        PlaceEntity::class,
        SavedPlaceEntity::class,
        VisitEntity::class,
        CollectionEntity::class,
        CollectionMembershipEntity::class,
        PlaceCommentEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(StarNookConverters::class)
abstract class StarNookDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun visitDao(): VisitDao
    abstract fun collectionDao(): CollectionDao
    abstract fun placeCommentDao(): PlaceCommentDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN photoPaths TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `place_comments` (
                        `id` TEXT NOT NULL,
                        `placeId` TEXT NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `authorHandle` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_place_comments_placeId_createdAtEpochMs` ON `place_comments` (`placeId`, `createdAtEpochMs`)",
                )
            }
        }

        fun build(context: Context): StarNookDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                StarNookDatabase::class.java,
                "starnook.db",
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
