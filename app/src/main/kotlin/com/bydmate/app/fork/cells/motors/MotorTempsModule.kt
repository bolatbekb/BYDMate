package com.bydmate.app.fork.cells.motors

import com.bydmate.app.data.nativestack.MotorPresence
import com.bydmate.app.fork.cells.data.CellsSettings
import com.bydmate.app.service.TrackingService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

/** fork: the one source of motor and inverter °C (the reader itself comes from CellsModule). */
@Module
@InstallIn(SingletonComponent::class)
object MotorTempsModule {
    /** One per process, shared by every theme; by the chosen car, see [MotorTempsSource]. */
    @Provides @Singleton
    fun provideMotorTempsSource(settings: CellsSettings, reader: MotorTempsReader, presence: MotorPresence): MotorTempsSource =
        MotorTempsSource(
            profile = settings.config.map { it.profile },
            live = TrackingService.lastData,
            reader = reader,
            frontAbsent = { presence.frontAbsent },
            rearAbsent = { presence.rearAbsent },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
}
