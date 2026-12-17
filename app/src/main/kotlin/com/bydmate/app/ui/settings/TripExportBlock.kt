package com.bydmate.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.air.AirExportViewModel
import com.bydmate.app.fork.trips.TripExportViewModel
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.theme.CardSurfaceElevated

/** Settings › App: export the trips as an anonymized CSV (no GPS) via the save/share sheet; the PM2.5 track. fork-local. */
@Composable
internal fun TripExportBlock(vm: TripExportViewModel = hiltViewModel()) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            SettingActionRow(
                title = stringResource(R.string.fork_trips_export_title),
                description = stringResource(R.string.fork_trips_export_desc),
                buttonLabel = stringResource(R.string.fork_trips_export_button),
                onClick = { vm.save() },
            )
            AirTrackRows()
        }
    }
}

/**
 * «PM2.5 в поездках»: the switch (off by default — the samples carry GPS), then save / delete the track. Only on a
 * car whose outside PM2.5 sensor has answered. fork-local.
 */
@Composable
private fun AirTrackRows(vm: AirExportViewModel = hiltViewModel()) {
    val seen by vm.sensorSeen.collectAsStateWithLifecycle()
    if (!seen) return
    val record by vm.record.collectAsStateWithLifecycle()
    val count by vm.count.collectAsStateWithLifecycle()
    SettingDivider()
    SettingToggleRow(
        title = stringResource(R.string.fork_air_record_title),
        description = stringResource(R.string.fork_air_record_desc),
        checked = record,
        onCheckedChange = vm::setRecord,
        traceId = "air_record",
    )
    SettingActionRow(
        title = stringResource(R.string.fork_air_export_title),
        description = stringResource(R.string.fork_air_export_desc, count ?: 0),
        buttonLabel = stringResource(R.string.fork_trips_export_button),
        onClick = { vm.save() },
    )
    if ((count ?: 0) > 0) {
        SettingActionRow(
            title = stringResource(R.string.fork_air_clear_title),
            description = stringResource(R.string.fork_air_clear_desc),
            buttonLabel = stringResource(R.string.fork_air_clear_button),
            onClick = { vm.clear() },
        )
    }
}
