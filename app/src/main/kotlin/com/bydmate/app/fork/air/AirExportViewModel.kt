package com.bydmate.app.fork.air

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.R
import com.bydmate.app.fork.air.data.AirDatabase
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings › «PM2.5 в поездках»: the switch, the sample count, save/share the track, delete it. fork-local. */
@HiltViewModel
class AirExportViewModel @Inject constructor(@ApplicationContext private val ctx: Context) : ViewModel() {
    val record: StateFlow<Boolean> = AirTrackSettings.record
    val sensorSeen: StateFlow<Boolean> = AirTrackSettings.sensorSeen

    private val countState = MutableStateFlow<Int?>(null)
    val count: StateFlow<Int?> = countState.asStateFlow()

    private val busy = MutableStateFlow(false)

    init {
        AirTrackSettings.load(ctx)
        refresh()
        // no sensor seen yet: one read now, so a car with the sensor shows the row without waiting for a home tile
        if (!AirTrackSettings.sensorSeen.value) {
            viewModelScope.launch(Dispatchers.IO) {
                val reader = EntryPointAccessors.fromApplication(ctx, AirTrackRecorder.Deps::class.java).pm25Reader()
                AirTrackSettings.onReading(ctx, runCatching { reader.read() }.getOrNull())
            }
        }
    }

    fun setRecord(on: Boolean) = AirTrackSettings.setRecord(ctx, on)

    fun refresh() {
        viewModelScope.launch { countState.value = withContext(Dispatchers.IO) { runCatching { dao().count() }.getOrNull() } }
    }

    @Suppress("TooGenericExceptionCaught") // any write/FileProvider/share failure is a toast, not a crash
    fun save() {
        if (!busy.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                val files = withContext(Dispatchers.IO) {
                    val samples = dao().all()
                    if (samples.isEmpty()) null
                    else AirExport.write(samples, File(ctx.cacheDir, "export"), System.currentTimeMillis())
                }
                if (files == null) toast(ctx.getString(R.string.fork_air_export_empty)) else shareSheet(files)
            } catch (e: Exception) {
                toast(ctx.getString(R.string.fork_trips_export_failed, e.message ?: "?"))
            } finally {
                busy.value = false
            }
        }
    }

    fun clear() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { dao().clear() } }
            refresh()
            toast(ctx.getString(R.string.fork_air_cleared))
        }
    }

    private fun dao() = AirDatabase.get(ctx).dao()

    private fun shareSheet(files: List<File>) {
        val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", it) })
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, null).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
}
