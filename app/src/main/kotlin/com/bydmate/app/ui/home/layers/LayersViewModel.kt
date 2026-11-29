package com.bydmate.app.ui.home.layers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.local.dao.TripDao
import com.bydmate.app.ui.home.cdrive.ChartBuckets
import com.bydmate.app.ui.home.cdrive.ChartPeriod
import com.bydmate.app.ui.home.graphite.EnergyBuckets
import com.bydmate.app.ui.home.graphite.EnergySeries
import com.bydmate.app.ui.home.graphite.build
import com.bydmate.app.ui.home.graphite.toRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** The «Слои» home's own data: today's energy in two-hour buckets (the day chart). */
@HiltViewModel
class LayersViewModel @Inject constructor(private val tripDao: TripDao) : ViewModel() {

    /** Local hour start: the chart's «now» bucket moves when it rolls over (checked once a minute). */
    private val hour = flow {
        while (true) {
            emit(LocalDateTime.now().truncatedTo(ChronoUnit.HOURS))
            delay(60_000)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val day: StateFlow<EnergySeries?> = hour
        .flatMapLatest {
            val now = ZonedDateTime.now(ZoneId.systemDefault())
            tripDao.getByDateRange(
                ChartBuckets.windowStart(ChartPeriod.DAY, now).toInstant().toEpochMilli(),
                ChartBuckets.windowEnd(now).toInstant().toEpochMilli() - 1,
            ).map { trips -> EnergyBuckets.build(trips.map { it.toRow() }, ChartPeriod.DAY, now) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
