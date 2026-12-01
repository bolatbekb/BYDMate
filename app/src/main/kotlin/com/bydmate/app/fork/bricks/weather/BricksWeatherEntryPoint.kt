package com.bydmate.app.fork.bricks.weather

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient

/** The author's Hilt singleton the weather brick reads: the shared OkHttp client (forecast and city search). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface BricksWeatherEntryPoint {
    fun http(): OkHttpClient
}
