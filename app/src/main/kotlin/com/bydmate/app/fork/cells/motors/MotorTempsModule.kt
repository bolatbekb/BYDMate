package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.nativestack.MotorPresence
import com.bydmate.app.fork.fidprobe.FrontierRegistry
import com.bydmate.app.fork.fidprobe.FrontierResolverManager
import com.bydmate.app.fork.fidprobe.Resolution
import com.bydmate.app.fork.safeScope
import com.bydmate.app.service.TrackingService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

/** fork: the one source of motor and inverter °C (the reader itself comes from CellsModule). */
@Module
@InstallIn(SingletonComponent::class)
object MotorTempsModule {
    /** One per process, shared by every theme. The _DM40 frame is used when the frontier resolver found it. */
    @Provides @Singleton
    fun provideMotorTempsSource(
        reader: MotorTempsReader,
        presence: MotorPresence,
        manager: FrontierResolverManager,
    ): MotorTempsSource =
        MotorTempsSource(
            dm40Available = manager.resolved.map { r ->
                FrontierRegistry.MOTOR_SIGNALS.any { r[it] is Resolution.Accepted }
            },
            live = TrackingService.lastData,
            reader = reader,
            frontAbsent = { presence.frontAbsent },
            rearAbsent = { presence.rearAbsent },
            scope = safeScope("MotorTempsSource"), // collected 24/7 by the alert watcher: failures logged, never crash
        )
}
