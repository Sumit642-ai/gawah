package com.gawah.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.gawah.app.core.Ask
import com.gawah.app.core.CheckId
import com.gawah.app.core.Format
import com.gawah.app.core.Headline
import com.gawah.app.core.HomeRecord
import com.gawah.app.core.Outcome
import com.gawah.app.core.Paper
import com.gawah.app.core.PaperItem
import com.gawah.app.core.Verdict
import com.gawah.app.core.valueOrNull
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.FitColumn
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.PillSwitch
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.SayAloudRow
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.theme.AppLanguage
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type

/** Room colours for each result: deep, mid, title accent. */
private data class RoomColors(val deep: Color, val mid: Color, val accent: Color)

private fun roomFor(h: Headline) = when (h) {
    Headline.Differs -> RoomColors(Palette.DiffersDeep, Palette.DiffersRoom, Palette.TheirPaper)
    Headline.AllMatch -> RoomColors(Color(0xFF061A1A), Color(0xFF0F3A38), Palette.Match)
    Headline.SomeCantTell -> RoomColors(Color(0xFF14130C), Color(0xFF2E2A1A), Palette.Soft)
    Headline.NoRecord -> RoomColors(Palette.Night, Palette.HomeMid, Palette.Gold)
}

@Composable
fun itemName(i: PaperItem): String = stringResource(
    when (i) {
        PaperItem.Carat -> R.string.item_carat; PaperItem.Gross -> R.string.item_gross; PaperItem.Stones -> R.string.item_stones
        PaperItem.Net -> R.string.item_net; PaperItem.Photo -> R.string.item_photo; PaperItem.Loan -> R.string.item_loan
    },
)

/** The question to ask, in the chosen language, with the user's real numbers. */
@Composable
fun questionText(o: Outcome): String = when (val a = o.ask) {
    is Ask.Purity -> stringResource(if (a.fromHallmark) R.string.q_purity_hallmark else R.string.q_purity_record, a.recordCarat, a.paperCarat)
    is Ask.Weights -> stringResource(R.string.q_weights, Format.grams(a.expectedNetMg), Format.grams(a.writtenNetMg))
    is Ask.Stones -> stringResource(R.string.q_stones, Format.grams(a.stonesMg), Format.grams(a.grossMg))
    is Ask.Missing -> stringResource(R.string.q_missing, itemName(a.item))
    is Ask.Unclear -> stringResource(R.string.q_unclear, itemName(a.item))
    is Ask.Limit -> stringResource(R.string.q_limit)
    null -> stringResource(if (o.headline == Headline.SomeCantTell) R.string.ask_none_cant else R.string.ask_none_match)
}

private data class Big(val text: String, val label: String, val color: Color)

@Composable
private fun bigNumbers(o: Outcome, r: HomeRecord?, p: Paper): List<Big> {
    val rc = r?.carat
    val pc = p.carat.valueOrNull()
    return when (o.headline) {
        Headline.NoRecord -> emptyList()
        Headline.AllMatch -> listOf(
            Big(rc?.toString() ?: "?", stringResource(R.string.result_you), Palette.Match),
            Big(pc?.toString() ?: "?", stringResource(R.string.result_they), Palette.Match),
        )
        Headline.SomeCantTell -> listOf(
            Big(rc?.toString() ?: "?", stringResource(R.string.result_you), Palette.Gold),
            Big(pc?.toString() ?: "?", stringResource(R.string.result_they), Palette.Soft),
        )
        Headline.Differs -> when (val a = o.ask) {
            is Ask.Purity -> listOf(
                Big("${a.recordCarat}", stringResource(R.string.result_you), Palette.Gold),
                Big("${a.paperCarat}", stringResource(R.string.result_they), Palette.TheirPaper),
            )
            is Ask.Weights -> listOf(
                Big(Format.grams(a.expectedNetMg), stringResource(R.string.big_weights_you), Palette.Gold),
                Big(Format.grams(a.writtenNetMg), stringResource(R.string.big_weights_they), Palette.TheirPaper),
            )
            is Ask.Stones -> listOf(
                Big(Format.grams(a.grossMg), stringResource(R.string.big_stones_gross), Palette.Gold),
                Big(Format.grams(a.stonesMg), stringResource(R.string.big_stones_written), Palette.TheirPaper),
            )
            is Ask.Limit -> listOf(
                Big(Format.rupees(a.limitRupees), stringResource(R.string.big_limit_you), Palette.Gold),
                Big(Format.rupees(a.loanRupees), stringResource(R.string.big_limit_they), Palette.TheirPaper),
            )
            is Ask.Missing, is Ask.Unclear, null -> listOf(
                Big("${o.check(CheckId.EntriesThere).items.size}", stringResource(R.string.big_missing), Palette.TheirPaper),
            )
        }
    }
}

@Composable
fun ResultScreen(
    outcome: Outcome,
    record: HomeRecord?,
    paper: Paper,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    speaking: Boolean,
    voiceMissing: Boolean,
    onSay: (String) -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onRecord: () -> Unit,
    howOpen: Boolean = false,
) {
    val room = roomFor(outcome.headline)
    Room(
        background = {
            Box(Modifier.fillMaxSize().background(room.deep))
            Box(Modifier.fillMaxWidth().height(364.dp)) {
                Image(
                    painterResource(if (outcome.headline == Headline.NoRecord) R.drawable.ring else R.drawable.macro), null,
                    Modifier.fillMaxSize(),
                    contentScale = if (outcome.headline == Headline.NoRecord) ContentScale.Fit else ContentScale.Crop,
                    alpha = if (outcome.headline == Headline.NoRecord) 0.5f else 1f,
                )
                Box(
                    Modifier.fillMaxWidth().height(234.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.78f to room.deep)),
                )
            }
            Box(
                Modifier.fillMaxSize().padding(top = 363.dp)
                    .background(Brush.verticalGradient(0f to room.deep, 0.6f to room.mid, 1f to room.deep)),
            )
        },
    ) {
        FitColumn(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 18.dp)) { screenH ->
            Column(Modifier.padding(horizontal = 6.dp)) {
                TopBar(onBack = onBack) {
                    val regional = com.gawah.app.ui.theme.LocalRegional.current
                    GlassPill(
                        if (language == AppLanguage.English) regional.native else AppLanguage.English.native,
                        onClick = { onLanguage(if (language == AppLanguage.English) regional else AppLanguage.English) },
                    )
                }
                Spacer(Modifier.height((screenH * 0.18f).coerceIn(70.dp, 150.dp)))
                val (a, b) = when (outcome.headline) {
                    Headline.Differs -> if (outcome.differCount == 1)
                        stringResource(R.string.result_one_differs_a) to stringResource(R.string.result_one_differs_b)
                    else stringResource(R.string.result_n_differ_a, outcome.differCount) to stringResource(R.string.result_n_differ_b)
                    Headline.AllMatch -> stringResource(R.string.result_matches_a) to stringResource(R.string.result_matches_b)
                    Headline.SomeCantTell -> stringResource(R.string.result_cant_a) to stringResource(R.string.result_cant_b)
                    Headline.NoRecord -> stringResource(R.string.result_norecord_a) to stringResource(R.string.result_norecord_b)
                }
                TwoPartTitle(a, b, Type.Title, accent = room.accent, newLine = false, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(12.dp))
                BigRow(bigNumbers(outcome, record, paper))
                EffectLine(outcome, record, paper, howOpen)
                if (outcome.headline == Headline.NoRecord) {
                    Text(stringResource(R.string.result_norecord_line), style = Type.Body.copy(color = Color(0xFFD8C9C2)), modifier = Modifier.padding(4.dp))
                    Spacer(Modifier.height(8.dp))
                    GlassButton(stringResource(R.string.home_record), onClick = onRecord, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(16.dp))
            ResultCard(outcome, speaking, voiceMissing, onSay, onOpenVoiceSettings, onNext)
        }
    }
}

@Composable
private fun BigRow(items: List<Big>) {
    if (items.isEmpty()) return
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        items.forEachIndexed { i, big ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Palette.Ivory.copy(alpha = 0.22f)))
            Column(Modifier.weight(1f).padding(start = if (i > 0) 20.dp else 4.dp)) {
                val size = when {
                    big.text.length <= 3 -> 100.sp
                    big.text.length <= 5 -> 60.sp
                    else -> 38.sp
                }
                Text(big.text, style = Type.BigNumber.copy(color = big.color, fontSize = size, lineHeight = size * 1.04f), maxLines = 1)
                Text(big.label, style = Type.Label.copy(fontSize = 18.sp, lineHeight = 24.sp))
            }
        }
    }
}

@Composable
private fun EffectLine(o: Outcome, r: HomeRecord?, p: Paper, howOpen: Boolean) {
    val effect = o.effectRupees ?: return
    val price = p.pricePerGram ?: return
    val amount = Format.rupees(effect)
    val full = stringResource(R.string.effect_line, amount, Format.rupees(price.toLong()))
    val at = full.indexOf(amount)
    Text(
        buildAnnotatedString {
            append(full)
            if (at >= 0) addStyle(SpanStyle(color = Palette.Ivory, fontWeight = FontWeight.SemiBold), at, at + amount.length)
        },
        style = Type.Label.copy(color = Color(0xFFD8C9C2), lineHeight = 25.sp),
        modifier = Modifier.padding(start = 4.dp, top = 16.dp),
    )
    // The same sum as Checks.effect, in three lines, with the person's own numbers.
    val mine = r?.carat
    val theirs = p.carat.valueOrNull()
    val net = p.netMg.valueOrNull()
    val loan = p.loanRupees.valueOrNull()
    if (mine == null || theirs == null || net == null || loan == null) return
    var open by remember { mutableStateOf(howOpen) }
    com.gawah.app.ui.parts.TextLink(
        stringResource(R.string.how_open), onClick = { open = !open },
        modifier = Modifier.padding(top = 4.dp),
    )
    if (open) {
        val pct = com.gawah.app.core.RbiLimits.percentFor(loan)
        fun value(c: Int) = Format.rupees(com.gawah.app.core.RbiLimits.limitRupees(net, price, c, 100))
        fun limit(c: Int) = Format.rupees(com.gawah.app.core.RbiLimits.limitRupees(net, price, c, pct))
        val style = Type.Label.copy(color = Color(0xFFD8C9C2), lineHeight = 25.sp)
        Column(
            Modifier.padding(start = 4.dp, top = 4.dp).semantics(mergeDescendants = true) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("1.  " + stringResource(R.string.how_value, Format.grams(net), value(mine), mine, value(theirs), theirs), style = style)
            Text("2.  " + stringResource(R.string.how_rbi, "$pct%"), style = style)
            Text("3.  " + stringResource(R.string.how_diff, "$pct%", limit(mine), limit(theirs), amount), style = style)
        }
    }
}

@Composable
private fun ResultCard(
    o: Outcome,
    speaking: Boolean,
    voiceMissing: Boolean,
    onSay: (String) -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onNext: () -> Unit,
) {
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
            selected = tab, onSelect = { tab = it }, height = 52.dp, modifier = Modifier.fillMaxWidth(),
        )
        if (tab == 0) {
            val q = questionText(o)
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).heightIn(min = 170.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(q, style = Type.Question)
                if (o.ask != null) {
                    SayAloudRow(stringResource(R.string.say_aloud), stringResource(R.string.stop_speaking), speaking, onToggle = { onSay(q) })
                    if (voiceMissing) Hint(stringResource(R.string.voice_missing), onClick = onOpenVoiceSettings)
                }
            }
        } else {
            Column(Modifier.padding(horizontal = 10.dp).heightIn(min = 170.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                val names = listOf(R.string.check_1, R.string.check_2, R.string.check_3, R.string.check_4, R.string.check_5)
                o.checks.forEachIndexed { i, c ->
                    val (word, color) = when (c.verdict) {
                        Verdict.Match -> stringResource(R.string.ans_match) to Palette.Match
                        Verdict.Different -> stringResource(R.string.ans_different) to Palette.TheirPaper
                        Verdict.CantTell -> stringResource(R.string.ans_cant) to Palette.Soft
                    }
                    val name = stringResource(names[i])
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) { contentDescription = "$name: $word" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, style = Type.Label.copy(fontSize = 18.sp, lineHeight = 24.sp), modifier = Modifier.weight(1f))
                        Text(word, style = Type.Label.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = color))
                    }
                }
            }
        }
        MainButton(stringResource(R.string.what_if), onClick = onNext, corner = Dimens.InnerCorner, modifier = Modifier.fillMaxWidth())
    }
}
