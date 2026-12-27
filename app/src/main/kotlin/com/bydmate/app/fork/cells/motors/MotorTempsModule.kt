package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.dtc.CarAutoType
import com.bydmate.app.data.nativestack.MotorPresence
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
    /** Author's fids first; the 0x4DA frame only on a Leopard 5 / 8 whose author values do not work. */
    @Provides @Singleton
    fun provideMotorFrameChoice(presence: MotorPresence): MotorFrameChoice =
        MotorFrameChoice(
            leopard = CarAutoType.detected.map(::isLeopardMotorFrameCar),
            live = TrackingService.lastData,
            frontAbsent = { presence.frontAbsent },
            rearAbsent = { presence.rearAbsent },
            scope = safeScope("MotorFrameChoice"),
        )

    /** One per process, shared by every theme. */
    @Provides @Singleton
    fun provideMotorTempsSource(
        reader: MotorTempsReader,
        presence: MotorPresence,
        choice: MotorFrameChoice,
    ): MotorTempsSource =
        MotorTempsSource(
            dm40Available = choice.dm40,
            live = TrackingService.lastData,
            reader = reader,
            frontAbsent = { presence.frontAbsent },
            rearAbsent = { presence.rearAbsent },
            scope = safeScope("MotorTempsSource"), // collected 24/7 by the alert watcher: failures logged, never crash
        )
}
