package com.bydmate.app.fork.range

import android.content.Context
import com.bydmate.app.data.vehicle.HelperClient
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.fidprobe.FrontierResolverManager
import com.bydmate.app.fork.fidprobe.FrontierSignal
import com.bydmate.app.fork.safeScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers

/** fork: проводка недавнего расхода машины (recent AEC) — читатель по адресам фронтир-резолвера и общий опрос. */
@Module
@InstallIn(SingletonComponent::class)
object RecentConsumptionModule {

    @Provides
    @Singleton
    fun provideRecentConsumptionReader(
        @ApplicationContext ctx: Context,
        helper: HelperClient,
        manager: FrontierResolverManager,
    ): RecentConsumptionReader =
        if (DemoMode.isOn(ctx)) {
            DemoRecentConsumption()
        } else {
            HelperRecentConsumptionReader(
                readBatch = helper::readBatch,
                elec = { manager.resolution(FrontierSignal.ELEC_AEC_50KM) },
                fuel = { manager.resolution(FrontierSignal.FUEL_AEC_50KM) },
            )
        }

    @Provides
    @Singleton
    fun provideRecentConsumptionSource(reader: RecentConsumptionReader): RecentConsumptionSource =
        RecentConsumptionSource(reader, safeScope("RecentConsumption", Dispatchers.IO))
}
