package com.bydmate.app.fork.automation.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.fork.automation.STREAMTUBE_MIN_VERSION
import com.bydmate.app.fork.automation.STREAMTUBE_PACKAGE
import com.bydmate.app.fork.automation.youtubeTargetFor
import com.bydmate.app.fork.voicequery.MAX_QUERY
import com.bydmate.app.fork.voicequery.ui.LocalRuleHasVoiceQuery
import com.bydmate.app.fork.voicequery.ui.QueryTokenField
import com.bydmate.app.ui.automation.ChoiceChip
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.BydTheme
import org.json.JSONObject

// fork: voice query — the YouTube action in the rule editor: play or search, the query may hold the block.

fun newYoutubeAction(context: Context): ActionDef = ActionDef(
    command = "",
    displayName = context.getString(R.string.widget_button_icon_youtube),
    kind = "youtube",
    payload = """{"query":"","mode":"play"}""",
)

private fun ActionDef.youtubeJson(): JSONObject = runCatching { JSONObject(payload ?: "{}") }.getOrElse { JSONObject() }

/** The payload with [query] and [mode]; other keys (minimize and such) are kept. */
private fun ActionDef.withYoutube(query: String, mode: String): ActionDef =
    copy(payload = youtubeJson().put("query", query).put("mode", mode).toString())

@Composable
fun YoutubeActionControls(action: ActionDef, onUpdate: (ActionDef) -> Unit, modifier: Modifier = Modifier) {
    val colors = BydTheme.colors
    val context = LocalContext.current
    val json = remember(action.payload) { action.youtubeJson() }
    val query = json.optString("query")
    val mode = if (json.optString("mode") == "search") "search" else "play"
    val target = remember(context) { youtubeTargetFor(context) }
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(R.string.fork_yt_mode_play), selected = mode == "play") {
                onUpdate(action.withYoutube(query, "play"))
            }
            ChoiceChip(stringResource(R.string.fork_yt_mode_search), selected = mode == "search") {
                onUpdate(action.withYoutube(query, "search"))
            }
        }
        Spacer(Modifier.height(4.dp))
        QueryTokenField(
            value = query,
            onValueChange = { onUpdate(action.withYoutube(it.take(MAX_QUERY), mode)) },
            tokenAllowed = LocalRuleHasVoiceQuery.current,
            placeholder = stringResource(R.string.fork_yt_query_hint),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(
                if (target == STREAMTUBE_PACKAGE) R.string.fork_yt_opens_streamtube else R.string.fork_yt_opens_youtube,
            ),
            fontSize = 14.sp,
            color = colors.textSecondary,
        )
        if (target == STREAMTUBE_PACKAGE) MinVersionNote("StreamTube", STREAMTUBE_PACKAGE, STREAMTUBE_MIN_VERSION, 14.sp)
    }
}
