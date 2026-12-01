package com.bydmate.app.ui.home.bricks.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.photos.FolderListing
import com.bydmate.app.fork.bricks.photos.PhotoFolder
import com.bydmate.app.fork.bricks.photos.PhotoPick
import com.bydmate.app.ui.home.bricks.DirListing
import com.bydmate.app.ui.home.bricks.listingFor
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.PhotoExtra

/**
 * The settings of a «Слайдер фото» brick (Ruling 15): the interval, the folder (its name, «Выбрать папку»,
 * «Встроенные») and what the folder holds. [others] are the other bricks of the session and the saved
 * layout: a folder grant is given back only when none of them shows that folder.
 */
internal fun LazyListScope.photoItems(
    instance: BrickInstance,
    others: () -> List<BrickInstance>,
    onChange: (BrickSettings) -> Unit,
) {
    item(key = "photoInterval") { PhotoIntervalRow(instance, onChange) }
    item(key = "photoFolder") { PhotoFolderRow(instance, others, onChange) }
}

/** «Смена фото, секунд»: a number, stored clamped to 5…3600; the field keeps what was typed. */
@Composable
private fun PhotoIntervalRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val stored = PhotoExtra.read(instance.settings.extra).intervalS
    var text by remember(instance.id) { mutableStateOf(stored.toString()) }
    val typed = text.toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_photo_interval))
        SkinField(
            text,
            placeholder = PhotoExtra.DEFAULT_INTERVAL_S.toString(),
            error = text.isNotEmpty() && (typed == null || typed !in PhotoExtra.MIN_S..PhotoExtra.MAX_S),
            number = true,
        ) { t ->
            text = t.filter(Char::isDigit).take(INTERVAL_DIGITS)
            val n = text.toIntOrNull() ?: return@SkinField
            val s = instance.settings
            onChange(s.copy(extra = PhotoExtra.withInterval(s.extra, n)))
        }
    }
}

/** «Папка с фото»: the folder's name or the built-ins, the two keys, and the folder's state. */
@Composable
private fun PhotoFolderRow(
    instance: BrickInstance,
    others: () -> List<BrickInstance>,
    onChange: (BrickSettings) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val latest by rememberUpdatedState(instance)
    val change by rememberUpdatedState(onChange)
    val rest by rememberUpdatedState(others)
    val dir = PhotoExtra.read(instance.settings.extra).dirUri

    /** Points the brick at [next] (null: the built-ins) and gives back the old folder's grant if nothing else shows it. */
    fun setDir(next: String?) {
        val s = latest.settings
        val old = PhotoExtra.read(s.extra).dirUri
        change(s.copy(extra = PhotoExtra.withDir(s.extra, next)))
        if (old != null && old != next && rest().none { PhotoExtra.read(it.settings.extra).dirUri == old }) {
            PhotoFolder.release(context, old)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        PhotoPick.open = false
        if (uri != null && PhotoFolder.take(context, uri)) setDir(uri.toString())
    }
    DisposableEffect(Unit) { onDispose { PhotoPick.open = false } }

    var named by remember { mutableStateOf<Pair<String, String?>?>(null) }
    LaunchedEffect(dir) { named = dir?.let { it to PhotoFolder.name(context, it) } }
    val name = named?.takeIf { it.first == dir }?.second
    // Tagged with its folder: while a new folder is listed, the old folder's count is not shown for it.
    var tagged by remember { mutableStateOf<DirListing?>(null) }
    LaunchedEffect(dir) { tagged = dir?.let { DirListing(it, PhotoFolder.list(context, it)) } }
    val listing = listingFor(dir, tagged)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_photo_folder))
        RowLabel(if (dir == null) stringResource(R.string.bricks_set_photo_builtin) else name ?: dirTail(dir))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditTextKey(stringResource(R.string.bricks_set_photo_pick), accent = true) {
                PhotoPick.open = true
                try {
                    picker.launch(null)
                } catch (@Suppress("SwallowedException") e: android.content.ActivityNotFoundException) { // no picker on the device: just not open
                    PhotoPick.open = false
                }
            }
            if (dir != null) EditTextKey(stringResource(R.string.bricks_set_photo_reset)) { setDir(null) }
        }
        if (dir != null) {
            when (val l = listing) {
                is FolderListing.Ok -> RowNote(stringResource(R.string.bricks_set_photo_count, l.docs.size))
                FolderListing.Empty -> RowNote(stringResource(R.string.bricks_set_photo_empty))
                FolderListing.NoAccess -> RowNote(stringResource(R.string.bricks_set_photo_no_access))
                null -> Unit
            }
        }
    }
}

/** A folder's name when its provider does not tell it: the last part of the tree's path. */
private fun dirTail(uri: String): String =
    android.net.Uri.decode(uri).substringAfterLast('/').substringAfterLast(':').ifEmpty { uri }

/** An interval has at most this many digits (3600). */
private const val INTERVAL_DIGITS = 4
