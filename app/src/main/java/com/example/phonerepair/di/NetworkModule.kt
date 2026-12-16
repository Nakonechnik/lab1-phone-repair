package com.example.phonerepair.di

import android.util.Log
import com.example.phonerepair.data.DeviceApi
import com.example.phonerepair.data.NetworkTestInterceptor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun okHttpClient(testInterceptor: NetworkTestInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .callTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(
                HttpLoggingInterceptor { message -> Log.d("PhoneRepairHttp", message) }.apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
            .addInterceptor(testInterceptor)
            .build()

    @Provides
    @Singleton
    fun deviceApi(client: OkHttpClient, json: Json): DeviceApi =
        Retrofit.Builder()
            .baseUrl("https://api.restful-api.dev/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(DeviceApi::class.java)
}
