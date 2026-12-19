package com.gawah.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gawah.app.BuildConfig
import com.gawah.app.BuildLabel
import com.gawah.app.R
import com.gawah.app.ui.gallery.GalleryActions
import com.gawah.app.ui.gallery.PartsGallery
import com.gawah.app.ui.screens.CaptureScreen
import com.gawah.app.ui.screens.ConfirmScreen
import com.gawah.app.ui.screens.HomeScreen
import com.gawah.app.ui.screens.NextScreen
import com.gawah.app.ui.screens.RecordScreen
import com.gawah.app.ui.screens.ResultScreen
import com.gawah.app.ui.screens.ScanScreen
import com.gawah.app.ui.theme.AppLanguage
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val RECORD = "record"
    const val CAPTURE = "capture/{target}"
    const val SCAN = "scan/{sample}"
    const val CONFIRM = "confirm"
    const val RESULT = "result"
    const val NEXT = "next"
    const val PARTS = "parts"
    const val READ_TEST = "readtest/{auto}"
    const val WORDS = "words"
}

private fun NavHostController.go(route: String) = navigate(route) { launchSingleTop = true }

/**
 * After Android stops the app in the background and the person comes back, the screen is
 * restored but what was read is gone (it is never written to storage). Go back to Home
 * instead of showing an empty screen.
 */
@Composable
private fun BackHomeIfLost(nav: NavHostController, lost: Boolean) {
    androidx.compose.runtime.LaunchedEffect(lost) {
        if (lost) nav.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true }; launchSingleTop = true }
    }
}

@Composable
fun GawahApp(
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    speaker: Speaker,
    blur: Pair<Boolean, Boolean>,
    onToggleBlur: () -> Unit,
    debugScreen: String? = null,
    lock: LockUi = LockUi(),
) {
    val nav = rememberNavController()
    val model: GawahModel = viewModel()
    val record by model.record.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Debug builds only: open one screen of the sample path directly, for CI screenshots.
    if (debugScreen != null) {
        androidx.compose.runtime.LaunchedEffect(debugScreen) {
            when (debugScreen) {
                "record" -> { model.openRecord(); nav.go(Routes.RECORD) }
                "scan" -> { model.startCheck(sample = true); nav.go("scan/1") }
                "scanlive" -> { model.startCheck(sample = false); nav.go("scan/0") }
                "recordsave" -> { model.openRecord(); nav.go(Routes.RECORD); model.saveRecord() }
                "parts" -> nav.go(Routes.PARTS)
                "readtest" -> nav.go("readtest/1")
                "readtest2" -> nav.go("readtest/2")
                "readtest3" -> nav.go("readtest/3")
                "next" -> nav.go(Routes.NEXT)
                "words" -> nav.go(Routes.WORDS)
                "confirm", "result", "result-how" -> {
                    model.startCheck(sample = true)
                    val bmp = Images.fromAsset(context, sampleAsset(context))
                    model.setScan(bmp, bmp?.let { com.gawah.app.ui.screens.readPaper(it) })
                    if (debugScreen == "result" || debugScreen == "result-how") { model.confirm(); nav.go(Routes.RESULT) } else nav.go(Routes.CONFIRM)
                }
                // Screenshots of the loan card (with its ₹ hint) and of the price card as for a real
                // paper, with a price typed yesterday offered.
                "confirm-loan" -> {
                    model.startCheck(sample = true)
                    val bmp = Images.fromAsset(context, sampleAsset(context))
                    model.setScan(bmp, bmp?.let { com.gawah.app.ui.screens.readPaper(it) })
                    model.selected = Slot.Loan
                    nav.go(Routes.CONFIRM)
                }
                // The loan as if the reader missed it, with a value learned from corrections offered.
                "confirm-learned" -> {
                    model.startCheck(sample = true)
                    val bmp = Images.fromAsset(context, sampleAsset(context))
                    val read = bmp?.let { com.gawah.app.ui.screens.readPaper(it) }
                    model.setScan(bmp, read?.let { it.copy(found = it.found - com.gawah.app.core.Field.Loan) })
                    model.selected = Slot.Loan
                    model.debugSuggest(Slot.Loan, 150_000)
                    nav.go(Routes.CONFIRM)
                }
                "confirm-price" -> {
                    model.debugPriceFromYesterday(9_850)
                    model.startCheck(sample = false)
                    val bmp = Images.fromAsset(context, sampleAsset(context))
                    model.setScan(bmp, bmp?.let { com.gawah.app.ui.screens.readPaper(it) })
                    model.selected = Slot.Price
                    nav.go(Routes.CONFIRM)
                }
            }
        }
    }

    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                language = language,
                onLanguage = onLanguage,
                onCheck = { model.startCheck(sample = false); nav.go("scan/0") },
                onRecord = { model.openRecord(); nav.go(Routes.RECORD) },
                onSample = { model.startCheck(sample = true); nav.go("scan/1") },
                onTitleTap = { nav.go("readtest/0") },
                onWords = { nav.go(Routes.WORDS) },
                privacyOpen = debugScreen == "home-privacy",
            )
        }
        composable(Routes.WORDS) {
            DisposableEffect(Unit) { onDispose { speaker.stop() } }
            com.gawah.app.ui.screens.WordsScreen(
                onBack = { nav.popBackStack() },
                speaking = speaker.state == Speaker.State.Speaking,
                onSay = { if (it.isEmpty()) speaker.stop() else speaker.toggle(it, context) },
                learnedCount = model.learnedCount.collectAsStateWithLifecycle().value,
                onForget = model::forgetLearned,
            )
        }
        composable(Routes.RECORD) {
            RecordScreen(
                draft = model.draft,
                saved = record,
                recentlyDeleted = model.recentlyDeleted,
                onDraft = model::updateDraft,
                onBack = { nav.popBackStack() },
                onTakePhoto = { nav.go("capture/record") },
                onHallmarkPhoto = { nav.go("capture/hallmark") },
                onSave = model::saveRecord,
                onSaved = { nav.popBackStack() },
                saveState = model.saveState,
                onDelete = model::deleteRecord,
                onUndoDelete = model::undoDelete,
                lock = lock,
            )
        }
        composable(Routes.CAPTURE) { entry ->
            val hallmark = entry.arguments?.getString("target") == "hallmark"
            CaptureScreen(
                title = stringResource(if (hallmark) R.string.capture_hallmark else R.string.capture_record),
                onBack = { nav.popBackStack() },
                onCaptured = { path ->
                    val d = model.draft
                    model.updateDraft(if (hallmark) d.copy(hallmarkPath = path) else d.copy(photoPath = path))
                    nav.popBackStack()
                },
            )
        }
        composable(Routes.SCAN) { entry ->
            val sample = entry.arguments?.getString("sample") == "1"
            // Restored after the app was stopped: start this check again.
            androidx.compose.runtime.LaunchedEffect(sample) {
                if (model.isSample != sample && model.scanBitmap == null) model.startCheck(sample)
            }
            val bmp = model.scanBitmap
            val read = model.parsed
            ScanScreen(
                sample = sample,
                alreadyRead = if (bmp != null && read != null) bmp to read else null,
                onBack = { nav.popBackStack() },
                onResult = model::setScan,
                onTypeIt = { model.typeIt(); nav.go(Routes.CONFIRM) },
                onCheck = { nav.go(Routes.CONFIRM) },
            )
        }
        composable(Routes.CONFIRM) {
            BackHomeIfLost(nav, model.slots.isEmpty())
            if (model.slots.isNotEmpty()) ConfirmScreen(
                slots = model.slots,
                selected = model.selected,
                canUndo = model.canUndo,
                bitmap = model.scanBitmap,
                firstPending = model::firstPending,
                onSelect = { model.selected = it },
                onSet = model::setSlot,
                onUndo = model::undo,
                onBack = { nav.popBackStack() },
                onConfirm = { model.confirm(); nav.go(Routes.RESULT) },
                olderPrice = if (model.isSample) null else model.olderPrice(),
                suggestions = model.suggestions,
            )
        }
        composable(Routes.RESULT) {
            val o = model.outcome
            val p = model.outcomePaper
            BackHomeIfLost(nav, o == null || p == null)
            // A record saved from this screen ("not saved yet") is compared straight away.
            androidx.compose.runtime.LaunchedEffect(record) { if (!model.isSample && model.outcomePaper != null) model.confirm() }
            if (o != null && p != null) {
                DisposableEffect(Unit) { onDispose { speaker.stop() } }
                ResultScreen(
                    outcome = o,
                    record = model.outcomeRecord,
                    paper = p,
                    language = language,
                    onLanguage = onLanguage,
                    speaking = speaker.state == Speaker.State.Speaking,
                    voiceMissing = speaker.state == Speaker.State.Missing,
                    onSay = { speaker.toggle(it, context) },
                    onOpenVoiceSettings = { Speaker.openVoiceSettings(context) },
                    onBack = { nav.popBackStack() },
                    onNext = { nav.go(Routes.NEXT) },
                    onRecord = { model.openRecord(); nav.go(Routes.RECORD) },
                    howOpen = debugScreen == "result-how",
                )
            }
        }
        composable(Routes.NEXT) {
            NextScreen(
                onBack = { nav.popBackStack() },
                onStartOver = { nav.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.READ_TEST) { entry ->
            com.gawah.app.ui.screens.ReadTestScreen(
                onBack = { nav.popBackStack() },
                onParts = { nav.go(Routes.PARTS) },
                autoRun = entry.arguments?.getString("auto") in setOf("1", "2", "3"),
                setNumber = entry.arguments?.getString("auto")?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            )
        }
        composable(Routes.PARTS) {
            PartsRoute(language, onLanguage, speaker, blur, onToggleBlur)
        }
    }
}

/** The Phase 1 parts page, kept for checking parts on a phone. Opened from the hidden reading test page. */
@Composable
private fun PartsRoute(
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    speaker: Speaker,
    blur: Pair<Boolean, Boolean>,
    onToggleBlur: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var readLine by remember { mutableStateOf<String?>(null) }
    var readText by remember { mutableStateOf("") }
    val readingLabel = stringResource(R.string.p0_reading)
    PartsGallery(
        GalleryActions(
            language = language,
            onLanguage = onLanguage,
            speaking = speaker.state == Speaker.State.Speaking,
            onSpeak = { speaker.toggle(it, context) },
            voiceLine = stringResource(
                when (speaker.state) {
                    Speaker.State.Starting -> R.string.p0_voice_starting
                    Speaker.State.Ready -> R.string.p0_voice_ready
                    Speaker.State.Speaking -> R.string.p0_voice_speaking
                    Speaker.State.Missing -> R.string.voice_missing
                    Speaker.State.Failed -> R.string.p0_voice_failed
                },
            ),
            onReadSample = {
                readLine = readingLabel
                scope.launch {
                    val bmp = Images.fromAsset(context, "sample_certificate.png")
                    val lines = bmp?.let { runCatching { Ocr.read(it) }.getOrNull() }
                    readLine = if (lines == null) "Could not read the image." else "${lines.size} lines"
                    readText = lines?.joinToString("\n") { it.text }.orEmpty()
                }
            },
            readLine = readLine,
            readText = readText,
            blurSupported = blur.first,
            blurOn = blur.second,
            onToggleBlur = onToggleBlur,
            buildLabel = "Build ${BuildLabel.shortSha(BuildConfig.GIT_SHA)}",
        ),
    )
}
