package com.gawah.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gawah.app.R
import com.gawah.app.core.Deskew
import com.gawah.app.core.Expected
import com.gawah.app.core.OcrDump
import com.gawah.app.core.PaperScore
import com.gawah.app.core.ReadTest
import com.gawah.app.core.Score
import com.gawah.app.core.Tally
import com.gawah.app.core.TestItem
import com.gawah.app.ui.Images
import com.gawah.app.ui.Ocr
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

private const val TAG = "Gawah"

/**
 * Reads the answers for the made-up certificates in assets/[set]: "testset" (20 papers, in
 * every build) or "testset2" (the big set, in debug builds only).
 */
private suspend fun loadExpected(context: Context, set: String): List<Expected> = withContext(Dispatchers.IO) {
    val json = context.assets.open("$set/expected.json").bufferedReader().use { it.readText() }
    val arr = JSONArray(json)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        fun int(k: String) = if (o.isNull(k)) null else o.getInt(k)
        Expected(
            file = o.getString("file"),
            carat = int("carat"),
            grossMg = int("grossMg"),
            stonesMg = int("stonesMg"),
            netMg = int("netMg"),
            loanRupees = if (o.isNull("loanRupees")) null else o.getLong("loanRupees"),
            photo = if (o.isNull("photo")) null else o.getBoolean("photo"),
            note = o.optString("note"),
        )
    }
}

/**
 * Hidden page (tap the Home title 7 times): reads every test certificate with the same
 * code the camera path uses and counts correct, wrong and not read for each entry.
 */
@Composable
fun ReadTestScreen(onBack: () -> Unit, onParts: () -> Unit, autoRun: Boolean = false, setNumber: Int = 1) {
    val context = LocalContext.current
    // 1: the 20 papers in every build; 2: the big English set; 3: Hindi and Marathi papers (debug builds).
    val set = when (setNumber) { 2 -> "testset2"; 3 -> "testset3"; else -> "testset" }
    val tag = when (setNumber) { 2 -> "readtest2"; 3 -> "readtest3"; else -> "readtest" }
    val hindiSet = setNumber == 3
    var runId by remember { mutableIntStateOf(if (autoRun) 1 else 0) }
    var total by remember { mutableIntStateOf(0) }
    var done by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<PaperScore>>(emptyList()) }
    var notes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var failed by remember { mutableStateOf(false) }
    // The most memory the app used during the run, in MB (proportional set size), for real-phone numbers.
    var peakMb by remember { mutableIntStateOf(0) }
    val running = runId > 0 && total > 0 && done < total

    LaunchedEffect(runId) {
        if (runId == 0) return@LaunchedEffect
        failed = false
        results = emptyList()
        done = 0
        peakMb = 0
        // Each result also goes to a file in the app's private folder, so CI can read it with
        // "run-as" even when the system log drops lines.
        val file = java.io.File(context.filesDir, "$tag.txt")
        fun record(line: String) {
            android.util.Log.i(TAG, line)
            runCatching { file.appendText(line + "\n") }
        }
        val ocrFile = java.io.File(context.filesDir, "$tag-ocr.txt")
        val devFile = java.io.File(context.filesDir, "$tag-dev-ocr.txt")
        runCatching { file.delete(); ocrFile.delete(); devFile.delete() }
        val loaded = runCatching { loadExpected(context, set) }
        val expected = loaded.getOrNull()
        if (expected == null) {
            record("$tag FAILED could not load $set/expected.json: ${loaded.exceptionOrNull()}")
            failed = true
            return@LaunchedEffect
        }
        record("$tag START ${expected.size} papers")
        notes = expected.associate { it.file to it.note }
        total = expected.size
        val out = mutableListOf<PaperScore>()
        for (e in expected) {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val bmp = Images.fromAsset(context, "$set/${e.file}")
            val raw = bmp?.let { runCatching { Ocr.read(it) }.getOrNull() }
            // The Hindi set reads every paper with both readers and keeps both, so the choice
            // between them (TwoReaders) can be tested on a computer too.
            val dev = if (hindiSet && bmp != null) runCatching { Ocr.read(bmp, devanagari = true) }.getOrNull() else null
            val parsed = if (bmp != null && raw != null) runCatching {
                val latin = Deskew.parse(raw, bmp.width, bmp.height)
                if (hindiSet) com.gawah.app.core.TwoReaders.pick(latin, dev, bmp.width, bmp.height) else latin
            }.getOrNull() else null
            // Debug builds keep what the recogniser saw, so the parser can be tested on it without a phone.
            if (com.gawah.app.BuildConfig.DEBUG && bmp != null && raw != null) runCatching {
                ocrFile.appendText(OcrDump.write(e.file, bmp.width, bmp.height, raw))
                if (dev != null) devFile.appendText(OcrDump.write(e.file, bmp.width, bmp.height, dev))
            }
            val ms = android.os.SystemClock.elapsedRealtime() - t0
            val s = if (parsed == null) {
                PaperScore(e.file, TestItem.entries.associateWith { Score.NotRead }, emptyMap(), ms)
            } else ReadTest.score(e, parsed, ms)
            record("$tag ${e.file} ${ms}ms " + TestItem.entries.joinToString(" ") {
                "${it.name.lowercase()}=${s.scores[it]}(${s.read[it]})"
            })
            peakMb = maxOf(peakMb, runCatching { (android.os.Debug.getPss() / 1024).toInt() }.getOrDefault(0))
            out += s
            results = out.toList()
            done = out.size
        }
        val t = ReadTest.tally(out)
        record("$tag PHONE ${phoneName()} android=${android.os.Build.VERSION.RELEASE} slowest=${out.maxOf { it.ms }}ms memory=${peakMb}MB")
        record("$tag DONE " + TestItem.entries.joinToString(" ") {
            val x = t.getValue(it); "${it.name.lowercase()}=${x.correct}/${x.wrong}/${x.notRead}"
        } + " (correct/wrong/not read)")
    }

    Room(background = {}) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.Edge, vertical = 12.dp),
        ) {
            TopBar(onBack = onBack) { GlassPill(stringResource(R.string.rt_parts), onParts) }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.rt_title), style = Type.Title, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.rt_sub), style = Type.Body, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(20.dp))

            when {
                failed -> Hint(stringResource(R.string.rt_failed))
                running -> Hint(stringResource(R.string.rt_running, done + 1, total))
            }

            if (results.isNotEmpty()) {
                val tally = ReadTest.tally(results)
                ScoreCard(tally)
                Spacer(Modifier.height(10.dp))
                val avg = results.map { it.ms }.average() / 1000.0
                Text(
                    stringResource(R.string.rt_time, String.format(java.util.Locale.US, "%.1f", avg)),
                    style = Type.Body, modifier = Modifier.padding(horizontal = 4.dp),
                )
                // Which phone, the slowest paper and the most memory used: proof for a real-phone test.
                Text(
                    stringResource(
                        R.string.rt_phone, phoneName(), android.os.Build.VERSION.RELEASE ?: "?",
                        String.format(java.util.Locale.US, "%.1f", results.maxOf { it.ms } / 1000.0), peakMb,
                    ),
                    style = Type.Small, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                val wrong = results.flatMap { r ->
                    r.scores.filter { it.value == Score.Wrong }.map { (item, _) -> Triple(r.file, item, r.read[item]) }
                }
                if (wrong.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Text(stringResource(R.string.rt_wrong_list), style = Type.Label, modifier = Modifier.padding(horizontal = 4.dp))
                    wrong.forEach { (file, item, read) ->
                        Text(
                            "$file · ${itemLabel(item)}: $read  (${notes[file].orEmpty()})",
                            style = Type.Small, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            MainButton(
                text = stringResource(R.string.rt_run),
                onClick = { runId += 1 },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** The phone's maker and model, as Android reports them. */
private fun phoneName(): String =
    "${android.os.Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL.orEmpty()}".trim()

@Composable
private fun itemLabel(item: TestItem): String = stringResource(
    when (item) {
        TestItem.Carat -> R.string.n_carat
        TestItem.Gross -> R.string.n_gross
        TestItem.Stones -> R.string.n_stones
        TestItem.Net -> R.string.n_net
        TestItem.Loan -> R.string.n_loan
        TestItem.Photo -> R.string.n_photo
    },
)

@Composable
private fun ScoreCard(tally: Map<TestItem, Tally>) {
    val shape = RoundedCornerShape(Dimens.InnerCorner)
    Column(Modifier.fillMaxWidth().glass(shape).padding(18.dp)) {
        ScoreRow(
            "", stringResource(R.string.rt_correct), stringResource(R.string.rt_wrong), stringResource(R.string.rt_notread),
            header = true,
        )
        TestItem.entries.forEach { item ->
            val t = tally.getValue(item)
            ScoreRow(itemLabel(item), "${t.correct}", "${t.wrong}", "${t.notRead}")
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Palette.Hairline))
        val all = tally.values.fold(Tally()) { a, b -> a + b }
        ScoreRow(stringResource(R.string.rt_total), "${all.correct}", "${all.wrong}", "${all.notRead}", header = true)
    }
}

@Composable
private fun ScoreRow(name: String, a: String, b: String, c: String, header: Boolean = false) {
    val weight = if (header) FontWeight.SemiBold else FontWeight.Normal
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = Type.Label.copy(fontWeight = weight), modifier = Modifier.weight(1.4f))
        Cell(a, Palette.Match, header)
        Cell(b, Palette.TheirPaper, header)
        Cell(c, Palette.Soft, header)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Cell(text: String, color: Color, header: Boolean) {
    Text(
        text,
        style = (if (header) Type.Small else Type.Label).copy(color = color, fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal),
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f).padding(start = 4.dp),
    )
}
