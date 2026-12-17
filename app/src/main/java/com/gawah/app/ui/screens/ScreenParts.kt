package com.gawah.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gawah.app.R
import com.gawah.app.ui.parts.GIcons
import com.gawah.app.ui.parts.RoundGlassButton
import com.gawah.app.ui.theme.Type

/** Calls [onReached] after [times] quick taps (used for the hidden test page). */
fun Modifier.tapCounter(times: Int, onReached: () -> Unit): Modifier = composed {
    val state = remember { longArrayOf(0L, 0L) } // [count, last tap time]
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
        val now = System.currentTimeMillis()
        state[0] = if (now - state[1] < 1200) state[0] + 1 else 1
        state[1] = now
        if (state[0] >= times) { state[0] = 0; onReached() }
    }
}

/** Back button on the left, anything on the right. 48 dp tall. */
@Composable
fun TopBar(onBack: (() -> Unit)?, modifier: Modifier = Modifier, right: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) RoundGlassButton(GIcons.Back, stringResource(R.string.back), onClick = onBack)
        Spacer(Modifier.weight(1f))
        right()
    }
}

/** A plain one-line status, used for hints and errors. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Text(
        text,
        style = Type.Body,
        modifier = modifier
            .then(
                if (onClick != null) Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp)
                else Modifier.padding(vertical = 4.dp),
            ),
    )
}
