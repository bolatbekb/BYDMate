package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.components.AppLaunchPickerDialog
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.bricks.buttonKeys
import com.bydmate.app.ui.home.bricks.rememberAppKeys
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.ButtonRef
import com.bydmate.bricks.Buttons

/** «Кнопки» of a buttons brick: one item, the list and its add keys. */
internal fun LazyListScope.buttonsItems(
    instance: BrickInstance,
    deps: BrickDeps,
    size: BrickSize,
    onChange: (BrickSettings) -> Unit,
) {
    item(key = "buttons") { ButtonsRows(instance, deps, size, onChange) }
}

/**
 * The keys of a buttons brick (ruling 16), each with ▲▼✕; «＋ Вкладка» opens the tabs not in the list,
 * «＋ Приложение» the fork's app picker. Every change is written to `extra["buttons"]`. When the list
 * holds more than the size shows, «Видно: N» says how many the brick shows.
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun ButtonsRows(
    instance: BrickInstance,
    deps: BrickDeps,
    size: BrickSize,
    onChange: (BrickSettings) -> Unit,
) {
    val s = instance.settings
    val routes = remember(deps.tabs) { deps.tabs.map { it.route } }
    val list = remember(s.extra, routes) { Buttons.parse(s.extra, routes).distinct() }
    val pkgs = remember(list) { list.filterIsInstance<ButtonRef.App>().map { it.pkg } }
    val apps = rememberAppKeys(pkgs)
    var tabsOpen by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    fun write(next: List<ButtonRef>) {
        onChange(s.copy(extra = s.extra + (Buttons.EXTRA_KEY to Buttons.encode(next))))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_buttons))
        list.forEachIndexed { i, ref ->
            val label = when (ref) {
                is ButtonRef.Tab -> deps.tabs.firstOrNull { it.route == ref.route }?.label ?: ref.route
                is ButtonRef.App -> apps[ref.pkg]?.label ?: ref.pkg
            }
            // An app known not to be installed stays in the list (it may come back) but is drawn muted.
            val missing = ref is ButtonRef.App && ref.pkg in apps && apps[ref.pkg] == null
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RowLabel(label, Modifier.weight(1f), muted = missing)
                RowKey(Icons.Filled.KeyboardArrowUp, "▲", enabled = i > 0) { write(Buttons.move(list, i, -1)) }
                RowKey(Icons.Filled.KeyboardArrowDown, "▼", enabled = i < list.lastIndex) {
                    write(Buttons.move(list, i, 1))
                }
                RowKey(Icons.Filled.Close, stringResource(R.string.bricks_edit_delete)) {
                    write(list.filterIndexed { j, _ -> j != i })
                }
            }
        }
        val capacity = Buttons.capacity(size)
        if (list.size > capacity) {
            val visible = buttonKeys(list, routes, apps.mapValues { it.value != null }, capacity).size
            RowNote(stringResource(R.string.bricks_set_visible_n, visible))
        }
        val freeTabs = deps.tabs.filter { t -> list.none { it is ButtonRef.Tab && it.route == t.route } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditTextKey(
                stringResource(R.string.bricks_set_add_tab),
                accent = tabsOpen,
                enabled = freeTabs.isNotEmpty(),
            ) { tabsOpen = !tabsOpen }
            EditTextKey(stringResource(R.string.bricks_set_add_app)) { picking = true }
        }
        if (tabsOpen && freeTabs.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (t in freeTabs) {
                    EditTextKey(t.label) { write(list + ButtonRef.Tab(t.route)) }
                }
            }
        }
    }
    if (picking) {
        AppLaunchPickerDialog(
            currentPackage = "",
            onDismiss = { picking = false },
            onSelect = { pkg, _ ->
                picking = false
                if (list.none { it is ButtonRef.App && it.pkg == pkg }) write(list + ButtonRef.App(pkg))
            },
            excludedPackages = pkgs.toSet(),
        )
    }
}
