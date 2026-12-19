package com.gawah.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import com.gawah.app.ui.parts.glass
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.FitColumn
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.LanguageSwitch
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.ellipticGlow
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Tiro
import com.gawah.app.ui.theme.Type

@Composable
fun HomeScreen(
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onCheck: () -> Unit,
    onRecord: () -> Unit,
    onSample: () -> Unit,
    onTitleTap: () -> Unit,
    onWords: () -> Unit = {},
    privacyOpen: Boolean = false,
) {
    val reduce = LocalReduceMotion.current
    var cantDo by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(privacyOpen) }
    Room(
        background = {
            Box(
                Modifier.fillMaxSize().ellipticGlow(
                    0.5f, 0.24f, 1.2f, 0.62f,
                    0f to Palette.HomeLight, 0.48f to Palette.HomeMid, 1f to Palette.Night,
                ),
            )
        },
    ) {
        FitColumn(Modifier.fillMaxWidth().padding(horizontal = Dimens.Edge, vertical = 18.dp)) { screenH ->
            // Top: wordmark + language switch
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.wordmark), style = Type.Wordmark)
                Spacer(Modifier.weight(1f))
                LanguageSwitch(language, onLanguage)
            }

            // The bangle drifts in front of the large, faint word गवाह. Tamil and Malayalam titles
            // take four lines, so the bangle gives them some of its room.
            val longTitle = language == AppLanguage.Tamil || language == AppLanguage.Malayalam
            val ringShare = if (longTitle) 0.30f else 0.40f
            BoxWithConstraints(Modifier.fillMaxWidth().height((screenH * ringShare).coerceIn(180.dp, 400.dp))) {
                val ringW = min(maxWidth * (if (longTitle) 0.66f else 0.82f), 330.dp)
                Text(
                    stringResource(R.string.wordmark_hi),
                    style = TextStyle(
                        fontFamily = Tiro, fontSize = 150.sp, lineHeight = 190.sp, letterSpacing = (-0.02).em,
                        brush = Brush.verticalGradient(listOf(Palette.Ivory.copy(alpha = 0.34f), Palette.Ivory.copy(alpha = 0.03f))),
                    ),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 20.dp)
                        .clearAndSetSemantics { },
                )
                val drift = rememberInfiniteTransition(label = "drift")
                val phase by drift.animateFloat(
                    0f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "phase",
                )
                val p = if (reduce) 0f else phase
                Image(
                    painterResource(R.drawable.ring),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(ringW)
                        .graphicsLayer {
                            translationY = -9.dp.toPx() * p
                            rotationZ = 1.6f * p
                        },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoPartTitle(
                    stringResource(R.string.home_title_a), stringResource(R.string.home_title_b), Type.HomeTitle,
                    modifier = Modifier.padding(horizontal = 4.dp).tapCounter(7, onTitleTap),
                )
                Text(stringResource(R.string.home_line), style = Type.Body, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp))
                MainButton(stringResource(R.string.home_check), onClick = onCheck, trailingArrow = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(stringResource(R.string.home_record), onClick = onRecord, modifier = Modifier.weight(1f))
                    GlassButton(stringResource(R.string.home_sample), onClick = onSample, modifier = Modifier.weight(1f))
                }
                com.gawah.app.ui.parts.GlassPill(
                    stringResource(R.string.words_open), onClick = onWords,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    stringResource(R.string.home_foot), style = Type.Small, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
                com.gawah.app.ui.parts.TextLink(
                    stringResource(R.string.cant_do_open), onClick = { cantDo = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
    if (cantDo) CantDoDialog(onDismiss = { cantDo = false })
}

/** What the app cannot do, in plain words. Each line is true of the build: see AndroidManifest.xml. */
@Composable
private fun CantDoDialog(onDismiss: () -> Unit) {
    // Read here, not inside the Dialog: a dialog is a new window that does not get the app's
    // own language, so text looked up inside it came out in English.
    val title = stringResource(R.string.cant_do_title)
    val lines = listOf(R.string.cant_internet, R.string.cant_contacts, R.string.cant_location, R.string.cant_account, R.string.cant_photos)
        .map { stringResource(it) }
    val done = stringResource(R.string.done)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val shape = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.CardCorner)
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Night, shape)
                .glass(shape)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(Dimens.CardGap),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = Type.Label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
            lines.forEach { Text("•  $it", style = Type.Body, modifier = Modifier.padding(horizontal = 10.dp)) }
            Spacer(Modifier.height(4.dp))
            MainButton(done, onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}
