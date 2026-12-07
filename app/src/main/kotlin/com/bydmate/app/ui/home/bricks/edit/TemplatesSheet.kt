package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.PageTemplate
import com.bydmate.bricks.PageTemplates
import com.bydmate.bricks.Templates

/**
 * The templates (ruling 20): «EV», and «PHEV» only on a PHEV, each with «Заменить эту страницу» and
 * «Заменить всю раскладку»; under them the owner's own ([mine], [PageTemplates]), each with «Заменить эту
 * страницу» and «Удалить», and «Сохранить эту страницу» — it asks for a name («Моя страница N» by default).
 * Saving is off for an empty page ([pageHasBricks]) or with [PageTemplates.MAX] saved, with a line saying why.
 * [onPick] gets the template and whether it replaces the whole layout; the caller asks before it replaces
 * anything, and before [onDelete] deletes.
 */
@Composable
@Suppress("LongParameterList") // the car, the owner's templates and the page, four callbacks
internal fun TemplatesSheet(
    isPhev: Boolean,
    mine: List<PageTemplate>,
    pageHasBricks: Boolean,
    onPick: (template: BrickLayout, whole: Boolean) -> Unit,
    onSave: (name: String) -> Unit,
    onDelete: (PageTemplate) -> Unit,
    onClose: () -> Unit,
) {
    val p = SkinState.palette
    val context = LocalContext.current
    val rows = buildList {
        add(R.string.bricks_template_ev to false)
        if (isPhev) add(R.string.bricks_template_phev to true)
    }
    // the name being typed; null: not saving
    var naming by remember { mutableStateOf<String?>(null) }
    val full = mine.size >= PageTemplates.MAX
    // a stray tap beside the card while naming drops the name only, not the whole sheet
    EditScrim(onDismiss = { if (naming != null) naming = null else onClose() }) {
        Card(
            modifier = Modifier.align(Alignment.Center).widthIn(min = 520.dp, max = 860.dp).heightIn(max = SHEET_MAX_H)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            // the title and the save line stay put; only the templates between them scroll
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bricks_edit_templates),
                        style = brickText(p.textPrimary, FontWeight.Bold).copy(fontSize = 24.sp),
                        modifier = Modifier.weight(1f),
                    )
                    EditTextKey(stringResource(R.string.bricks_edit_cancel), onClick = onClose)
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    for ((title, phev) in rows) {
                        TemplateRow(stringResource(title)) {
                            EditTextKey(stringResource(R.string.bricks_edit_template_page)) {
                                onPick(Templates.default(phev), false)
                            }
                            EditTextKey(stringResource(R.string.bricks_edit_template_all)) {
                                onPick(Templates.default(phev), true)
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.bricks_template_mine),
                        style = brickText(p.textMuted, FontWeight.SemiBold).copy(fontSize = 18.sp),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    if (mine.isEmpty()) Note(stringResource(R.string.bricks_template_mine_empty))
                    for (t in mine) {
                        // on an EV without its PHEV-only bricks; a template of only those is not offered there
                        val forCar = PageTemplates.forCar(t, isPhev)
                        TemplateRow(t.name) {
                            EditTextKey(stringResource(R.string.bricks_edit_template_page), enabled = forCar.page.bricks.isNotEmpty()) {
                                onPick(PageTemplates.asLayout(forCar), false)
                            }
                            EditTextKey(stringResource(R.string.bricks_template_delete)) { onDelete(t) }
                        }
                    }
                }
                val name = naming
                if (name == null) {
                    EditTextKey(
                        stringResource(R.string.bricks_template_save_page), accent = true, enabled = pageHasBricks && !full,
                    ) {
                        naming = PageTemplates.defaultName(mine) { n -> context.getString(R.string.bricks_template_my_n, n) }
                    }
                    when {
                        full -> Note(stringResource(R.string.bricks_template_full, PageTemplates.MAX))
                        !pageHasBricks -> Note(stringResource(R.string.bricks_template_empty_page))
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SkinField(
                            name, Modifier.weight(1f), placeholder = stringResource(R.string.bricks_template_name),
                        ) { naming = it.take(PageTemplates.NAME_MAX) }
                        EditTextKey(stringResource(R.string.bricks_edit_cancel)) { naming = null }
                        EditTextKey(stringResource(R.string.bricks_template_save), accent = true, enabled = name.isNotBlank()) {
                            // once: a second tap before the field closes finds it closed
                            val typed = naming ?: return@EditTextKey
                            naming = null
                            onSave(typed)
                        }
                    }
                }
            }
        }
    }
}

/** One template: its name, then its keys. */
@Composable
private fun TemplateRow(title: String, keys: @Composable () -> Unit) {
    val p = SkinState.palette
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 22.sp),
            modifier = Modifier.weight(1f),
        )
        keys()
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = brickText(SkinState.palette.textMuted, FontWeight.Normal).copy(fontSize = 16.sp))
}

private val SHEET_MAX_H = 640.dp
