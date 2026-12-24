package com.example.phonerepair.di

import com.example.phonerepair.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class NetworkTestAvailable

@Module
@InstallIn(SingletonComponent::class)
object TestModeModule {
    @Provides
    @NetworkTestAvailable
    fun networkTestAvailable(): Boolean = BuildConfig.DEBUG
}
