package com.bydmate.app.fork.trips

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.R
import com.bydmate.app.data.local.dao.TripDao
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * fork: «Выгрузить поездки» — пишет обезличенный CSV ([TripCsv], без GPS и id машины) и открывает системный
 * лист «сохранить / поделиться» (ACTION_SEND), чтобы сохранить на диск или отправить в приложение.
 */
@HiltViewModel
class TripExportViewModel @Inject constructor(
    private val tripDao: TripDao,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    private val busyState = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = busyState.asStateFlow()

    @Suppress("TooGenericExceptionCaught") // любой сбой записи/FileProvider/шаринга — тост, без краша
    fun save() {
        if (!busyState.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val trips = tripDao.getAll().first()
                    if (trips.isEmpty()) null
                    else TripCsv.write(trips, File(ctx.cacheDir, "export"), System.currentTimeMillis())
                }
                if (file == null) toast(ctx.getString(R.string.fork_trips_export_empty)) else shareSheet(file)
            } catch (e: Exception) { // любой сбой выгрузки/шаринга — тост, без краша
                toast(ctx.getString(R.string.fork_trips_export_failed, e.message ?: "?"))
            } finally {
                busyState.value = false
            }
        }
    }

    private fun shareSheet(file: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, null).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
}
