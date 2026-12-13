package com.example.phonerepair.di

import android.content.Context
import androidx.room3.Room
import com.example.phonerepair.data.db.MIGRATION_1_2
import com.example.phonerepair.data.db.RepairDao
import com.example.phonerepair.data.db.RepairDatabase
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
    fun database(@ApplicationContext context: Context): RepairDatabase =
        Room.databaseBuilder<RepairDatabase>(context, "repair.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun repairDao(database: RepairDatabase): RepairDao = database.repairDao()
}
