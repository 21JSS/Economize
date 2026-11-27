package com.economize.pos.di

import android.content.Context
import androidx.room.Room
import com.economize.pos.data.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): StoreDatabase =
        Room.databaseBuilder(context, StoreDatabase::class.java, "economize.db")
            .addMigrations(StoreDatabase.FROM_1)
            .build()

    @Provides fun repository(local: LocalBusiness): BusinessRepository = local
}
