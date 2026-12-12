package br.com.fpagency.fpedit.di

import android.content.Context
import androidx.room.Room
import br.com.fpagency.fpedit.data.database.FPEditDatabase
import br.com.fpagency.fpedit.data.database.ProjectDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FPEditDatabase {
        return Room.databaseBuilder(
            context,
            FPEditDatabase::class.java,
            "fpedit_db"
        ).build()
    }

    @Provides
    @Singleton
    fun provideProjectDao(database: FPEditDatabase): ProjectDao {
        return database.projectDao()
    }
}