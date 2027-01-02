package com.example.phonerepair.di

import android.content.Context
import androidx.room3.Room
import com.example.phonerepair.data.db.MIGRATION_1_2
import com.example.phonerepair.data.db.MIGRATION_2_3
import com.example.phonerepair.data.db.MIGRATION_3_4
import com.example.phonerepair.data.db.RepairDao
import com.example.phonerepair.data.db.RepairDatabase
import com.example.phonerepair.data.db.StarterDataCallback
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
    fun database(
        @ApplicationContext context: Context,
        starterData: StarterDataCallback
    ): RepairDatabase =
        Room.databaseBuilder<RepairDatabase>(context, "repair.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .addCallback(starterData)
            .build()

    @Provides
    fun repairDao(database: RepairDatabase): RepairDao = database.repairDao()
}
