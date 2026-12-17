package com.gawah.app.ui.gallery

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import com.gawah.app.core.Corners
import com.gawah.app.core.WheelValues
import com.gawah.app.ui.parts.GIcons
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.NumberWheel
import com.gawah.app.ui.parts.PillSwitch
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.RoundGlassButton
import com.gawah.app.ui.parts.SayAloudRow
import com.gawah.app.ui.parts.WheelBand
import com.gawah.app.ui.parts.ellipticGlow
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.parts.wheelRowHeight
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Tiro
import com.gawah.app.ui.theme.Type

/** Title with the second half in italic and an accent colour, e.g. "Keep a witness / for your gold." */
@Composable
fun TwoPartTitle(first: String, second: String, style: TextStyle, accent: Color = Palette.Gold, newLine: Boolean = true, modifier: Modifier = Modifier) {
    Text(
        buildAnnotatedString {
            append(first)
            append(if (newLine) "\n" else " ")
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = accent)) { append(second) }
        },
        style = style,
        modifier = modifier.semantics { heading() },
    )
}

data class GalleryActions(
    val language: AppLanguage,
    val onLanguage: (AppLanguage) -> Unit,
    val speaking: Boolean,
    val onSpeak: (String) -> Unit,
    val voiceLine: String,
    val onReadSample: () -> Unit,
    val readLine: String?,
    val readText: String,
    val blurSupported: Boolean,
    val blurOn: Boolean,
    val onToggleBlur: () -> Unit,
    val buildLabel: String,
)

/** Phase 1: every shared part on one page, so each can be tried on the phone. */
@Composable
fun PartsGallery(a: GalleryActions) {
    val reduce = LocalReduceMotion.current
    Room(
        background = {
            Box(
                Modifier
                    .fillMaxSize()
                    .ellipticGlow(0.5f, 0.12f, 1.2f, 0.32f, 0f to Palette.HomeLight, 0.48f to Palette.HomeMid, 1f to Palette.Night),
            )
            // The bangle sits behind the glass so the blur has something to blur.
            val drift = rememberInfiniteTransition(label = "drift")
            val phase by drift.animateFloat(0f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "phase")
            val p = if (reduce) 0f else phase
            Image(
                painterResource(R.drawable.ring),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(top = 70.dp)
                    .align(Alignment.TopCenter)
                    .width(296.dp)
                    .graphicsLayer { translationY = -9.dp.toPx() * p; rotationZ = 1.6f * p },
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Edge, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: back + language switch
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundGlassButton(GIcons.Back, stringResource(R.string.back), onClick = {})
                Spacer(Modifier.weight(1f))
                PillSwitch(
                    options = listOf(stringResource(R.string.lang_english), stringResource(R.string.lang_hindi)),
                    selected = if (a.language == AppLanguage.Hindi) 1 else 0,
                    onSelect = { a.onLanguage(if (it == 1) AppLanguage.Hindi else AppLanguage.English) },
                    modifier = Modifier.width(184.dp),
                )
            }
            Spacer(Modifier.height(220.dp))
            TwoPartTitle(stringResource(R.string.home_title_a), stringResource(R.string.home_title_b), Type.HomeTitle, modifier = Modifier.padding(horizontal = 4.dp))
            Text(stringResource(R.string.home_line), style = Type.Body, modifier = Modifier.padding(horizontal = 4.dp))

            // Buttons
            MainButton(stringResource(R.string.home_check), onClick = {}, trailingArrow = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(stringResource(R.string.home_record), onClick = {}, modifier = Modifier.weight(1f))
                GlassButton(stringResource(R.string.home_sample), onClick = {}, modifier = Modifier.weight(1f))
            }

            // Wheels
            SectionTitle(stringResource(R.string.p1_wheels))
            WheelsDemo()

            // Switch + question card (corner rule: card 36, gap 10, inside 26)
            SectionTitle(stringResource(R.string.p1_switch))
            AskCard(a)

            // Colours
            SectionTitle(stringResource(R.string.p1_colours))
            Swatches()

            // Type
            SectionTitle(stringResource(R.string.p1_type))
            Text(
                buildAnnotatedString {
                    append("सोने का ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Palette.Gold)) { append("गवाह") }
                    append(" 22.0")
                },
                style = TextStyle(fontFamily = Tiro, fontSize = 48.sp, lineHeight = 58.sp, color = Palette.Ivory),
            )
            Text("लोन का काग़ज़ जाँचें", style = Type.Label.copy(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium))

            // Corners
            SectionTitle(stringResource(R.string.p1_corners))
            Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(Dimens.CardCorner)).padding(Dimens.CardGap)) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 62.dp).background(Palette.Ivory, RoundedCornerShape(Dimens.InnerCorner)),
                    contentAlignment = Alignment.Center,
                ) { Text("${Corners.CARD} − ${Corners.GAP} = ${Corners.INNER}", style = Type.Button) }
            }
            Text(stringResource(R.string.p1_corner_rule), style = Type.Body)

            // Phase 0 tools stay available
            SectionTitle("Test")
            Text(a.voiceLine, style = Type.Small)
            GlassButton(stringResource(R.string.p0_read), onClick = a.onReadSample, modifier = Modifier.fillMaxWidth())
            a.readLine?.let { Text(it, style = Type.Small) }
            if (a.readText.isNotEmpty()) {
                Text(
                    a.readText,
                    style = Type.Label,
                    modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(Dimens.InnerCorner)).padding(18.dp),
                )
            }
            Text(
                stringResource(
                    when {
                        !a.blurSupported -> R.string.p1_blur_none
                        a.blurOn -> R.string.p1_blur_on
                        else -> R.string.p1_blur_off
                    },
                ),
                style = Type.Small.copy(color = Palette.Ivory),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = a.blurSupported, onClick = a.onToggleBlur)
                    .padding(vertical = 12.dp),
            )
            Text(stringResource(if (reduce) R.string.p1_motion_off else R.string.p1_motion_on), style = Type.Small)
            Text(a.buildLabel, style = Type.Small.copy(color = Palette.Gold, fontWeight = FontWeight.SemiBold))
            Text(stringResource(R.string.home_foot), style = Type.Small, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = Type.CardTitle,
        modifier = Modifier.padding(top = 18.dp, start = 4.dp).semantics { heading() },
    )
}

@Composable
private fun WheelsDemo() {
    val notSure = stringResource(R.string.record_not_sure)
    val caratItems = WheelValues.CARATS.map { it?.toString() ?: notSure }
    var carat by rememberSaveable { mutableIntStateOf(3) } // 22
    var weight by rememberSaveable { mutableIntStateOf(212) } // tenths
    var stones by rememberSaveable { mutableIntStateOf(12) }

    // Weight 0.1 g to 200.0 g; stones 0.0 g up to one step below the weight.
    val weightItems = remember200
    val maxStones = WheelValues.maxStones(weight)
    val stoneItems = (0..maxStones).map(WheelValues::tenths)
    val stonesShown = stones.coerceAtMost(maxStones)

    val row = wheelRowHeight()
    Column {
        Row(Modifier.fillMaxWidth()) {
            listOf(R.string.record_carat, R.string.record_weight, R.string.record_stones).forEach {
                Text(stringResource(it), style = Type.Small, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(6.dp))
        Box {
            WheelBand(Modifier.padding(top = row * 2))
            Row(Modifier.fillMaxWidth()) {
                NumberWheel(
                    caratItems, carat, { carat = it }, stringResource(R.string.record_carat), Modifier.weight(1f),
                    centerScale = { if (it == caratItems.lastIndex) 0.75f else 1f },
                )
                NumberWheel(weightItems, weight - 1, { weight = it + 1 }, stringResource(R.string.record_weight), Modifier.weight(1f))
                NumberWheel(stoneItems, stonesShown, { stones = it }, stringResource(R.string.record_stones), Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.record_net), style = Type.Body, modifier = Modifier.weight(1f))
            Text("${WheelValues.tenths(WheelValues.net(weight, stonesShown))} g", style = Type.Value)
        }
    }
}

private val remember200: List<String> = (1..2000).map(WheelValues::tenths)

@Composable
private fun AskCard(a: GalleryActions) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(Dimens.CardCorner))
            .padding(Dimens.CardGap),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PillSwitch(
            options = listOf(stringResource(R.string.tab_ask), stringResource(R.string.tab_all)),
            selected = tab,
            onSelect = { tab = it },
            height = 52.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        if (tab == 0) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                val question = stringResource(R.string.q_purity_hallmark, 22, 20)
                Text(question, style = Type.Question)
                SayAloudRow(
                    label = stringResource(R.string.say_aloud),
                    stopLabel = stringResource(R.string.stop_speaking),
                    playing = a.speaking,
                    onToggle = { a.onSpeak(question) },
                )
            }
        } else {
            val match = stringResource(R.string.ans_match)
            val diff = stringResource(R.string.ans_different)
            Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                listOf(R.string.check_1, R.string.check_2, R.string.check_3, R.string.check_4, R.string.check_5).forEachIndexed { i, id ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(id), style = Type.Label, modifier = Modifier.weight(1f))
                        Text(
                            if (i == 2) diff else match,
                            style = Type.Label.copy(fontWeight = FontWeight.SemiBold, color = if (i == 2) Palette.TheirPaper else Palette.Match),
                        )
                    }
                }
            }
        }
        MainButton(stringResource(R.string.what_if), onClick = {}, corner = Dimens.InnerCorner, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Swatches() {
    val list = listOf(
        Triple(R.string.c_night, R.string.c_night_use, Palette.Night to "#061317"),
        Triple(R.string.c_home, R.string.c_home_use, Palette.HomeLight to "#1B4A4B"),
        Triple(R.string.c_differs, R.string.c_differs_use, Palette.DiffersRoom to "#2C1016"),
        Triple(R.string.c_ivory, R.string.c_ivory_use, Palette.Ivory to "#F4EEE1"),
        Triple(R.string.c_gold, R.string.c_gold_use, Palette.Gold to "#F2C873"),
        Triple(R.string.c_paper, R.string.c_paper_use, Palette.TheirPaper to "#FFB59A"),
        Triple(R.string.c_match, R.string.c_match_use, Palette.Match to "#A9DDBD"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { (name, use, c) ->
                    val (color, hex) = c
                    val ink = if (color.luminanceIsLight()) Palette.InkOnLight else Palette.Ivory
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 120.dp)
                            .background(color, RoundedCornerShape(24.dp))
                            .border(1.dp, Palette.Ivory.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(name), style = Type.Question.copy(fontSize = 24.sp, lineHeight = 30.sp, color = ink))
                        Text("${stringResource(use)}\n$hex", style = Type.Small.copy(color = ink))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f).widthIn(min = 0.dp))
            }
        }
    }
}

private fun Color.luminanceIsLight(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) > 0.6f
