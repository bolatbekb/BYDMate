package com.bydmate.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bydmate.app.R
import com.bydmate.app.fork.trips.TripExportViewModel
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.theme.CardSurfaceElevated

/** Settings › App: export the trips as an anonymized CSV (no GPS) via the save/share sheet. fork-local. */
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
        }
    }
}
