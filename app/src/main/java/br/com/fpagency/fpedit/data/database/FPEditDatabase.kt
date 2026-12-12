package br.com.fpagency.fpedit.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class FPEditDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}