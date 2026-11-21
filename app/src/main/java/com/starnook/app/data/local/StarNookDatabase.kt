package com.starnook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.starnook.app.data.local.dao.CollectionDao
import com.starnook.app.data.local.dao.PlaceDao
import com.starnook.app.data.local.dao.SavedPlaceDao
import com.starnook.app.data.local.dao.VisitDao
import com.starnook.app.data.local.entity.CollectionEntity
import com.starnook.app.data.local.entity.CollectionMembershipEntity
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
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(StarNookConverters::class)
abstract class StarNookDatabase : RoomDatabase() {
    abstract fun placeDao(): PlaceDao
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun visitDao(): VisitDao
    abstract fun collectionDao(): CollectionDao

    companion object {
        fun build(context: Context): StarNookDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                StarNookDatabase::class.java,
                "starnook.db",
            ).build()
    }
}
