package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.Templates

/**
 * The templates (ruling 20): «EV», and «PHEV» only on a PHEV, each with «Заменить эту страницу» and
 * «Заменить всю раскладку». [onPick] gets the template and whether it replaces the whole layout; the
 * caller asks before it replaces anything.
 */
@Composable
internal fun TemplatesSheet(
    isPhev: Boolean,
    onPick: (template: BrickLayout, whole: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val p = SkinState.palette
    val rows = buildList {
        add(R.string.bricks_template_ev to false)
        if (isPhev) add(R.string.bricks_template_phev to true)
    }
    EditScrim(onClose) {
        Card(
            modifier = Modifier.align(Alignment.Center).widthIn(min = 520.dp, max = 760.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bricks_edit_templates),
                        style = brickText(p.textPrimary, FontWeight.Bold).copy(fontSize = 24.sp),
                        modifier = Modifier.weight(1f),
                    )
                    EditTextKey(stringResource(R.string.bricks_edit_cancel), onClick = onClose)
                }
                for ((title, phev) in rows) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(title),
                            style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 22.sp),
                            modifier = Modifier.weight(1f),
                        )
                        EditTextKey(stringResource(R.string.bricks_edit_template_page)) {
                            onPick(Templates.default(phev), false)
                        }
                        EditTextKey(stringResource(R.string.bricks_edit_template_all)) {
                            onPick(Templates.default(phev), true)
                        }
                    }
                }
            }
        }
    }
}
