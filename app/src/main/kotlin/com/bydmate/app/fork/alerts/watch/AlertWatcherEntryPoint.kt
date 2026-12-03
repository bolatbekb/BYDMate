package com.bydmate.app.fork.alerts.watch

import com.bydmate.app.fork.alerts.center.AlertCenter
import com.bydmate.app.fork.alerts.center.AlertSettings
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Lets the service-owned [AlertWatcher] reach the Hilt singletons without injection. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface AlertWatcherEntryPoint {
    fun alertCenter(): AlertCenter
    fun alertSettings(): AlertSettings
}
