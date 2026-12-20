package com.bydmate.app.ui.home.bricks.custom.disus

import com.bydmate.app.data.vehicle.HelperClient
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hilt access to the helper client for the DiSus tile's own poll (no ViewModel). fork-owned. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DisusDeps {
    fun helperClient(): HelperClient
}
