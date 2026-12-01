package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import kotlinx.coroutines.delay

/** How long the hint stays on screen (ruling 18). */
private const val HINT_MS = 2500L

/**
 * A short hint inside the home, not an Android toast: a pill of the skin's card at the bottom centre,
 * gone after [HINT_MS], then [onGone]. Nothing is drawn while [text] is null. Every new [serial] (one
 * per refusal, the same text again included) starts a fresh timer.
 */
@Composable
internal fun BricksHint(text: String?, serial: Int, onGone: () -> Unit) {
    if (text == null) return
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(serial) {
        delay(HINT_MS)
        gone()
    }
    val p = SkinState.palette
    Box(Modifier.fillMaxSize().padding(bottom = 32.dp), contentAlignment = Alignment.BottomCenter) {
        Card(
            shape = LocalBrickSkin.current.key,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            Text(
                text = text,
                style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 22.sp),
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
            )
        }
    }
}
