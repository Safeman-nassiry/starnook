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
import com.starnook.app.data.local.dao.PostInteractionDao
import com.starnook.app.data.local.dao.SavedPlaceDao
import com.starnook.app.data.local.dao.SyncOutboxDao
import com.starnook.app.data.local.dao.VisitDao
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
import com.starnook.app.data.local.entity.PlaceCommentEntity
import com.starnook.app.data.local.entity.PlaceEntity
import com.starnook.app.data.local.entity.PostInteractionEntity
import com.starnook.app.data.local.entity.SavedPlaceEntity
import com.starnook.app.data.local.entity.SyncOutboxEntity
import com.starnook.app.data.local.entity.VisitEntity
import java.util.concurrent.Executors

@Database(
    entities = [
        PlaceEntity::class,
        SavedPlaceEntity::class,
        VisitEntity::class,
        CollectionEntity::class,
        CollectionMembershipEntity::class,
        PlaceCommentEntity::class,
        PostInteractionEntity::class,
        SyncOutboxEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(StarNookConverters::class)
abstract class StarNookDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun visitDao(): VisitDao
    abstract fun collectionDao(): CollectionDao
    abstract fun placeCommentDao(): PlaceCommentDao
    abstract fun postInteractionDao(): PostInteractionDao
    abstract fun syncOutboxDao(): SyncOutboxDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `post_interactions` (
                        `placeId` TEXT NOT NULL,
                        `isFavorited` INTEGER NOT NULL,
                        `reactionEmoji` TEXT,
                        `starRating` INTEGER,
                        `isSuperstar` INTEGER NOT NULL,
                        `isReposted` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`placeId`),
                        FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE places ADD COLUMN categories TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE places ADD COLUMN communityRating REAL")
                db.execSQL("ALTER TABLE places ADD COLUMN communityReviewCount INTEGER")
                db.execSQL("ALTER TABLE places ADD COLUMN ratingSource TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE place_comments ADD COLUMN parentCommentId TEXT")
                db.execSQL("ALTER TABLE place_comments ADD COLUMN likeCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE place_comments ADD COLUMN isLikedByMe INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_city` ON `places` (`city`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_category` ON `places` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_name` ON `places` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_source` ON `places` (`source`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_communityRating` ON `places` (`communityRating`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_createdAtEpochMs` ON `places` (`createdAtEpochMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_places_city_category` ON `places` (`city`, `category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_place_comments_parentCommentId` ON `place_comments` (`parentCommentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_place_comments_authorHandle` ON `place_comments` (`authorHandle`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_interactions_updatedAtEpochMs` ON `post_interactions` (`updatedAtEpochMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_interactions_isReposted` ON `post_interactions` (`isReposted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_post_interactions_isFavorited` ON `post_interactions` (`isFavorited`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `id` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `attemptCount` INTEGER NOT NULL,
                        `lastError` TEXT,
                        `nextRetryAtEpochMs` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_status_nextRetryAtEpochMs` ON `sync_outbox` (`status`, `nextRetryAtEpochMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_entityType_entityId` ON `sync_outbox` (`entityType`, `entityId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_outbox_idempotencyKey` ON `sync_outbox` (`idempotencyKey`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
        )

        fun build(
            context: Context,
            queryObserver: ((sqlQuery: String) -> Unit)? = null,
        ): StarNookDatabase {
            val builder = Room.databaseBuilder(
                context.applicationContext,
                StarNookDatabase::class.java,
                "starnook.db",
            )
                .addMigrations(*ALL_MIGRATIONS)
            if (queryObserver != null) {
                builder.setQueryCallback(
                    { sqlQuery, _ -> queryObserver(sqlQuery) },
                    Executors.newSingleThreadExecutor(),
                )
            }
            return builder.build()
        }
    }
}
