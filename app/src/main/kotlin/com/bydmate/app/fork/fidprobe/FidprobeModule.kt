package com.bydmate.app.fork.fidprobe

import android.content.Context
import android.os.Build
import com.bydmate.app.BuildConfig
import com.bydmate.app.data.dtc.CarAutoType
import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.VehicleKindMonitor
import com.bydmate.app.data.vehicle.BatchReadItem
import com.bydmate.app.data.vehicle.HelperClient
import com.bydmate.app.fork.safeScope
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Singleton

/** fork: проводка движка авто-подбора фронтирных fid. */
@Module
@InstallIn(SingletonComponent::class)
object FidprobeModule {

    @Provides
    @Singleton
    fun provideFrontierResolverManager(
        @ApplicationContext ctx: Context,
        helper: HelperClient,
        kindMonitor: VehicleKindMonitor,
    ): FrontierResolverManager {
        val cache = FrontierCache(File(ctx.filesDir, FrontierCache.CACHE_FILE))
        // Проба читает явные адреса кандидатов через авторский batch-read: status 0 → значение, иначе null.
        // readBatch уже глотает DeadObject/прочие сбои (→ null), но обернём на всякий случай, чтобы не ронять цикл.
        val probe = FidProbe { requests ->
            val reply = runCatching {
                helper.readBatch(requests.map { BatchReadItem(it.transact, it.device, it.fid) })
            }.getOrNull()
            requests.indices.map { i -> reply?.getOrNull(i)?.let { (status, value) -> if (status == 0) value else null } }
        }
        return FrontierResolverManager(
            cache = cache,
            probe = probe,
            kindFlow = kindMonitor.kind,
            autoType = { runCatching { CarAutoType.read(helper) }.getOrNull() },
            fingerprint = Build.FINGERPRINT ?: "",
            version = BuildConfig.VERSION_CODE,
            scope = safeScope("FrontierResolver", Dispatchers.IO), // сбои логируются, приложение не падает
        )
    }
}
