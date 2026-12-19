package com.gawah.app.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gawah.app.R
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.SpeakingBars
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Type

/** One word found on gold loan papers, and what it means, in plain words. */
private data class Word(val key: String, @StringRes val term: Int, @StringRes val meaning: Int)

private val Words = listOf(
    Word("gross", R.string.w_gross, R.string.w_gross_d),
    Word("stones", R.string.w_stones, R.string.w_stones_d),
    Word("net", R.string.w_net, R.string.w_net_d),
    Word("purity", R.string.w_purity, R.string.w_purity_d),
    Word("hallmark", R.string.w_hallmark, R.string.w_hallmark_d),
    Word("loan", R.string.w_loan, R.string.w_loan_d),
    Word("value", R.string.w_value, R.string.w_value_d),
    Word("ltv", R.string.w_ltv, R.string.w_ltv_d),
    Word("eligible", R.string.w_eligible, R.string.w_eligible_d),
    Word("interest", R.string.w_interest, R.string.w_interest_d),
    Word("fee", R.string.w_fee, R.string.w_fee_d),
    Word("tenure", R.string.w_tenure, R.string.w_tenure_d),
    Word("receipt", R.string.w_receipt, R.string.w_receipt_d),
    Word("auction", R.string.w_auction, R.string.w_auction_d),
)

/**
 * "Words on your paper": what each word on a gold loan paper means, in the chosen language,
 * with each one read aloud on request. Works with no internet, like the rest of the app.
 */
@Composable
fun WordsScreen(
    onBack: () -> Unit,
    speaking: Boolean,
    onSay: (String) -> Unit,
    learnedCount: Int = 0,
    onForget: () -> Unit = {},
) {
    var forgotten by rememberSaveable { mutableStateOf(false) }
    // Which word is being read, so only its button says "Stop".
    var saying by rememberSaveable { mutableStateOf<String?>(null) }
    // Forget the word when the voice has stopped. The voice starts a moment after a tap (and when
    // switching words it stops first), so wait briefly: if it starts again, this is cancelled.
    androidx.compose.runtime.LaunchedEffect(speaking) {
        if (!speaking) { kotlinx.coroutines.delay(800); saying = null }
    }
    Room(background = {}) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Edge, vertical = 12.dp),
        ) {
            TopBar(onBack = onBack)
            Spacer(Modifier.height(18.dp))
            TwoPartTitle(
                stringResource(R.string.words_title_a), stringResource(R.string.words_title_b), Type.Title,
                modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.words_line), style = Type.Body, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(18.dp))
            // What Gawah learned from this person's corrections, kept on this phone only.
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(Dimens.InnerCorner))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(stringResource(R.string.learned_title), style = Type.Label, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        forgotten && learnedCount == 0 -> stringResource(R.string.learned_forgot)
                        learnedCount > 0 -> stringResource(R.string.learned_count, learnedCount)
                        else -> stringResource(R.string.learned_none)
                    },
                    style = Type.Body,
                )
                if (learnedCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    GlassPill(stringResource(R.string.learned_forget), onClick = { onForget(); forgotten = true })
                }
            }
            Spacer(Modifier.height(Dimens.CardGap))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.CardGap)) {
                for (w in Words) {
                    val term = stringResource(w.term)
                    val meaning = stringResource(w.meaning)
                    val mine = saying == w.key && speaking
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .glass(RoundedCornerShape(Dimens.InnerCorner))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        Text(term, style = Type.Label, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(6.dp))
                        Text(meaning, style = Type.Body)
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassPill(
                                stringResource(if (mine) R.string.words_stop else R.string.words_listen),
                                onClick = {
                                    // Another word is being read: stop it, then read this one.
                                    if (speaking && !mine) onSay("")
                                    saying = if (mine) null else w.key
                                    onSay("$term. $meaning")
                                },
                            )
                            if (mine) SpeakingBars(moving = true, modifier = Modifier.padding(start = 14.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.words_foot), style = Type.Small, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}
