package com.bydmate.app.fork.bricks.weather

import com.bydmate.app.agent.WeatherClient
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient

/** The author's Hilt singletons the weather brick reads: the shared OkHttp client and the geocoding client. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BricksWeatherEntryPoint {
    fun http(): OkHttpClient
    fun weatherClient(): WeatherClient
}
