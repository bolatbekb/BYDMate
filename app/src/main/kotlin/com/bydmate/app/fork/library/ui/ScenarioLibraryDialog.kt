package com.bydmate.app.fork.library.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.bydmate.app.R
import com.bydmate.app.data.automation.RuleParseResult
import com.bydmate.app.data.automation.RuleShare
import com.bydmate.app.data.automation.SharedRule
import com.bydmate.app.fork.library.CompatFinding
import com.bydmate.app.fork.library.CompatLevel
import com.bydmate.app.fork.library.LibraryGroup
import com.bydmate.app.fork.library.LibraryItem
import com.bydmate.app.fork.library.LibraryLoad
import com.bydmate.app.fork.library.LibraryVehicle
import com.bydmate.app.fork.library.ScenarioCompat
import com.bydmate.app.fork.library.ScenarioLibraryAdded
import com.bydmate.app.fork.library.ScenarioMatch
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.fork.library.ScenarioLibrarySource
import com.bydmate.app.fork.library.liveCompatEnv
import com.bydmate.app.fork.library.localizedRuleFile
import com.bydmate.app.ui.automation.TRIGGER_PARAMS
import com.bydmate.app.ui.skin.Button
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.skin.TextButton
import com.bydmate.app.ui.theme.BydTheme
import com.bydmate.app.util.appLanguageTag
import kotlinx.coroutines.launch
import java.io.File

// fork: the scenario library window — groups on the left, ready scenarios on the right with the compatibility check.

/** One card's state: the rule read from its file (null while loading or when it cannot be read) and the findings. */
private data class CardState(val rule: SharedRule?, val findings: List<CompatFinding>, val failed: Boolean = false)

/**
 * The library window. [rules] — the rules already there: one doing the same as a scenario marks it «Уже есть». [onImport] gets the rule file (its
 * name already in the app language) and opens the usual import preview; the window closes first.
 */
@Composable
fun ScenarioLibraryDialog(rules: List<RuleEntity>, onImport: (File) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = BydTheme.colors
    val lang = remember { context.appLanguageTag() }
    val source = remember { ScenarioLibrarySource(context) }
    val scope = rememberCoroutineScope()
    var load by remember { mutableStateOf<LibraryLoad?>(null) }
    var loading by remember { mutableStateOf(true) }
    var groupId by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<LibraryItem?>(null) }
    val cards = remember { mutableStateMapOf<String, CardState>() }
    val texts = remember { mutableStateMapOf<String, String>() }

    fun reload() {
        loading = true
        scope.launch {
            load = source.loadIndex()
            loading = false
            val env = liveCompatEnv(context)
            load?.index?.groups?.flatMap { it.items }?.forEach { item ->
                launch {
                    val text = source.loadFile(item)
                    val rule = (text?.let { RuleShare.parse(it, "") } as? RuleParseResult.Ok)?.rule
                    if (text != null) texts[item.id] = text
                    cards[item.id] = CardState(rule, ScenarioCompat.check(item, rule, env), failed = rule == null)
                }
            }
        }
    }
    LaunchedEffect(Unit) { reload() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(colors.navyDark).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.fork_lib_title), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = ::reload, enabled = !loading) { Text(stringResource(R.string.fork_lib_refresh)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.fork_lib_close)) }
            }
            val l = load
            when {
                loading && l == null -> Note(stringResource(R.string.fork_lib_loading))
                l?.index == null -> Note(stringResource(if (l?.newerFormat == true) R.string.fork_lib_newer else R.string.fork_lib_offline_empty))
                else -> {
                    if (l.fromCache) Note(stringResource(if (l.newerFormat) R.string.fork_lib_newer else R.string.fork_lib_offline))
                    val groups = l.index.groups.filter { it.items.isNotEmpty() }
                    val current = groups.firstOrNull { it.id == groupId } ?: groups.firstOrNull()
                    Row(Modifier.fillMaxSize().padding(top = 12.dp)) {
                        LazyColumn(Modifier.width(260.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(groups, key = { it.id }) { g -> GroupRow(g, lang, g.id == current?.id) { groupId = g.id } }
                        }
                        Spacer(Modifier.width(16.dp))
                        LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(current?.items.orEmpty(), key = { it.id }) { item ->
                                ItemCard(
                                    item = item, lang = lang, state = cards[item.id],
                                    existing = cards[item.id]?.rule?.let { r -> ScenarioMatch.existing(r, rules)?.name },
                                    newer = ScenarioLibraryAdded.hasNewer(context, item),
                                    onOpen = { open = item },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    open?.let { item ->
        val existing = cards[item.id]?.rule?.let { r -> ScenarioMatch.existing(r, rules)?.name }
        ItemDetails(item, lang, cards[item.id], existing, onDismiss = { open = null }) {
            val text = texts[item.id] ?: return@ItemDetails
            val file = localizedRuleFile(context, item, text, lang) ?: return@ItemDetails
            ScenarioLibraryAdded.record(context, item)
            open = null
            onDismiss()
            onImport(file)
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, fontSize = 15.sp, color = BydTheme.colors.textSecondary, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun GroupRow(group: LibraryGroup, lang: String, selected: Boolean, onClick: () -> Unit) {
    val colors = BydTheme.colors
    Box(
        Modifier.fillMaxWidth()
            .background(if (selected) colors.accentGreenBg else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            "${group.title.of(lang)} · ${group.items.size}",
            fontSize = 17.sp,
            color = if (selected) colors.accentGreen else colors.textPrimary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ItemCard(item: LibraryItem, lang: String, state: CardState?, existing: String?, newer: Boolean, onOpen: () -> Unit) {
    val colors = BydTheme.colors
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title.of(lang), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, modifier = Modifier.weight(1f))
                when {
                    existing != null && newer -> Badge(stringResource(R.string.fork_lib_newer_version), colors.accentOrange)
                    existing != null -> Badge(stringResource(R.string.fork_lib_added), colors.textMuted)
                    item.builtin != null -> Badge(stringResource(R.string.fork_lib_builtin_badge), colors.textMuted)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(item.description.of(lang), fontSize = 14.sp, color = colors.textSecondary)
            Spacer(Modifier.height(6.dp))
            Verdict(state)
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(text, fontSize = 13.sp, color = color, fontWeight = FontWeight.Medium)
}

@Composable
private fun Verdict(state: CardState?) {
    val colors = BydTheme.colors
    val (text, color) = when {
        state == null -> stringResource(R.string.fork_lib_checking) to colors.textMuted
        state.failed -> stringResource(R.string.fork_lib_file_failed) to colors.socRed
        else -> when (ScenarioCompat.verdict(state.findings)) {
            CompatLevel.OK -> stringResource(R.string.fork_lib_fits) to colors.accentGreen
            CompatLevel.WARN -> stringResource(R.string.fork_lib_warn) to colors.accentOrange
            CompatLevel.BLOCK -> stringResource(R.string.fork_lib_block) to colors.socRed
            CompatLevel.UNKNOWN -> stringResource(R.string.fork_lib_unknown) to colors.textMuted
        }
    }
    Text(text, fontSize = 14.sp, color = color)
}

@Composable
@Suppress("LongMethod") // one dialog: texts, findings, the «already there» notes and the buttons
private fun ItemDetails(item: LibraryItem, lang: String, state: CardState?, existing: String?, onDismiss: () -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    val colors = BydTheme.colors
    // A rule doing the same, or a built-in feature: the first «Добавить» shows it, the second adds anyway.
    val overlaps = existing != null || item.builtin != null
    var confirming by remember(item.id) { mutableStateOf(false) }
    val blocked = state == null || state.failed || ScenarioCompat.verdict(state.findings) == CompatLevel.BLOCK
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = colors.cardSurface)) {
            Column(Modifier.padding(20.dp).width(560.dp)) {
                Text(item.title.of(lang), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(item.description.of(lang), fontSize = 15.sp, color = colors.textSecondary)
                if (item.needs.isNotEmpty() || item.vehicle != LibraryVehicle.ANY) {
                    Spacer(Modifier.height(8.dp))
                    val needs = item.needs + listOfNotNull(
                        when (item.vehicle) { LibraryVehicle.EV -> "EV"; LibraryVehicle.PHEV -> "PHEV"; else -> null },
                    )
                    Text(stringResource(R.string.fork_lib_needs, needs.joinToString(", ")), fontSize = 14.sp, color = colors.textSecondary)
                }
                Spacer(Modifier.height(10.dp))
                Verdict(state)
                state?.findings?.forEach { f ->
                    Text("• " + findingText(f, context), fontSize = 14.sp, color = levelColor(f.level))
                }
                if (existing != null || item.builtin != null) Spacer(Modifier.height(8.dp))
                val noteColor = if (confirming) colors.accentOrange else colors.textSecondary
                existing?.let { Text(stringResource(R.string.fork_lib_exists_rule, it), fontSize = 14.sp, color = noteColor) }
                item.builtin?.let { Text(it.of(lang), fontSize = 14.sp, color = noteColor) }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.fork_lib_added_off), fontSize = 13.sp, color = colors.textMuted)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.fork_lib_close)) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { if (overlaps && !confirming) confirming = true else onAdd() }, enabled = !blocked) {
                        Text(stringResource(if (confirming) R.string.fork_lib_add_anyway else R.string.fork_lib_add))
                    }
                }
            }
        }
    }
}

@Composable
private fun levelColor(level: CompatLevel): Color {
    val c = BydTheme.colors
    return when (level) {
        CompatLevel.OK -> c.accentGreen
        CompatLevel.WARN -> c.accentOrange
        CompatLevel.BLOCK -> c.socRed
        CompatLevel.UNKNOWN -> c.textMuted
    }
}

private fun findingText(f: CompatFinding, c: Context): String = when (f) {
    is CompatFinding.AppTooOld -> c.getString(R.string.fork_lib_f_app_old, f.min)
    is CompatFinding.WrongVehicle -> c.getString(R.string.fork_lib_f_vehicle, if (f.wanted == LibraryVehicle.EV) "EV" else "PHEV")
    is CompatFinding.NoSensor -> c.getString(R.string.fork_lib_f_sensor,
        TRIGGER_PARAMS.firstOrNull { it.param == f.param }?.let { c.getString(it.nameRes) } ?: f.param)
    CompatFinding.NoCarData -> c.getString(R.string.fork_lib_f_no_data)
    is CompatFinding.UnknownCommand -> c.getString(R.string.fork_lib_f_command, f.command)
    is CompatFinding.AppMissing -> c.getString(R.string.fork_lib_f_app_missing, f.app)
    is CompatFinding.AppOld -> c.getString(R.string.fork_lib_f_app_version, f.app, f.installed, f.min)
}
