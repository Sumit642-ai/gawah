package com.gawah.app.ui.parts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.gawah.app.R
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalRegional
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type

/**
 * English | the person's Indian language, plus a small button that lists every language.
 * Used on Home and in the parts gallery.
 */
@Composable
fun LanguageSwitch(language: AppLanguage, onLanguage: (AppLanguage) -> Unit, modifier: Modifier = Modifier) {
    val regional = LocalRegional.current
    var open by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PillSwitch(
            options = listOf(AppLanguage.English.native, regional.native),
            selected = if (language == AppLanguage.English) 0 else 1,
            onSelect = { onLanguage(if (it == 0) AppLanguage.English else regional) },
            modifier = Modifier.width(176.dp), // fits beside the wordmark on a 360 dp phone
            fitOneLine = true,
        )
        Spacer(Modifier.width(8.dp))
        val label = stringResource(R.string.lang_choose)
        Box(
            Modifier
                .size(Dimens.SmallControl)
                .glass(CircleShape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { Text("अA", style = Type.Switch.copy(color = Palette.Ivory), modifier = Modifier.clearAndSetSemantics { }) }
    }
    if (open) LanguageDialog(language, onPick = { onLanguage(it); open = false }, onDismiss = { open = false })
}

/** Every language the app speaks, each in its own script. */
@Composable
fun LanguageDialog(current: AppLanguage, onPick: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    // Read outside the Dialog: its window does not get the app's own language.
    val title = stringResource(R.string.lang_choose)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Night, RoundedCornerShape(Dimens.CardCorner))
                .glass(RoundedCornerShape(Dimens.CardCorner))
                .verticalScroll(rememberScrollState())
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title,
                style = Type.Label,
                modifier = Modifier.padding(horizontal = Dimens.TextEdge, vertical = 14.dp),
            )
            AppLanguage.entries.forEach { l ->
                val on = l == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(if (on) Palette.Ivory else Palette.GlassFill, RoundedCornerShape(Dimens.InnerCorner))
                        .clickable(role = Role.RadioButton) { onPick(l) }
                        .semantics { selected = on }
                        .padding(horizontal = Dimens.TextEdge),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(l.native, style = Type.GlassButton.copy(color = if (on) Palette.InkOnLight else Palette.Ivory))
                    if (l != AppLanguage.English) {
                        Spacer(Modifier.weight(1f))
                        Text(l.name, style = Type.Small.copy(color = if (on) Palette.InkOnLight else Palette.Muted))
                    }
                }
            }
        }
    }
}
