package com.ciflix.app.di

import android.content.Context
import androidx.room.Room
import com.ciflix.app.data.local.CifliXDao
import com.ciflix.app.data.local.CifliXDatabase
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
    fun provideCifliXDatabase(
        @ApplicationContext context: Context
    ): CifliXDatabase = Room.databaseBuilder(
        context,
        CifliXDatabase::class.java,
        "ciflix_native.db"
    )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    @Provides
    @Singleton
    fun provideCifliXDao(database: CifliXDatabase): CifliXDao = database.ciflixDao()
}
