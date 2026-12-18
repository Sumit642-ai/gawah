package com.gawah.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import com.gawah.app.core.ParsedPaper
import com.gawah.app.data.Files
import com.gawah.app.ui.Images
import com.gawah.app.ui.Ocr
import com.gawah.app.ui.parts.FitColumn
import com.gawah.app.ui.parts.GIcons
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.RoundGlassButton
import com.gawah.app.ui.parts.ellipticGlow
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Motion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Tiro
import com.gawah.app.ui.theme.Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ScanPhase { Live, Reading, Done, Failed }

/** Reads a bitmap with the on-phone recogniser and parses the five entries. */
suspend fun readPaper(bitmap: Bitmap): ParsedPaper? {
    val t0 = android.os.SystemClock.elapsedRealtime()
    return runCatching { Ocr.readPaper(bitmap) }
        .onSuccess { android.util.Log.i("Gawah", "read ${it.count} of 5 in ${android.os.SystemClock.elapsedRealtime() - t0} ms") }
        .onFailure { android.util.Log.w("Gawah", "reading failed", it) }
        .getOrNull()
}

@Composable
fun ScanScreen(
    sample: Boolean,
    alreadyRead: Pair<Bitmap, ParsedPaper>?,
    onBack: () -> Unit,
    onResult: (Bitmap?, ParsedPaper?) -> Unit,
    onTypeIt: () -> Unit,
    onCheck: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val camera = remember { CameraHolder() }
    val permission = rememberCameraPermission()
    // Coming back from Confirm keeps what was read (and the user's corrections).
    var phase by remember { mutableStateOf(if (alreadyRead != null) ScanPhase.Done else if (sample) ScanPhase.Reading else ScanPhase.Live) }
    var bitmap by remember { mutableStateOf(alreadyRead?.first) }
    var parsed by remember { mutableStateOf(alreadyRead?.second) }
    var lit by remember { mutableIntStateOf(alreadyRead?.second?.count ?: 0) }
    var torch by remember { mutableStateOf(false) }

    fun process(b: Bitmap?) {
        if (b == null) { phase = ScanPhase.Failed; return }
        bitmap = b
        phase = ScanPhase.Reading
        lit = 0
        scope.launch {
            val r = readPaper(b)
            parsed = r
            onResult(b, r)
            phase = if (r == null) ScanPhase.Failed else ScanPhase.Done
        }
    }

    // Sample: the bundled made-up certificate, read for real by the on-phone recogniser.
    LaunchedEffect(sample) {
        if (alreadyRead != null) return@LaunchedEffect
        if (sample) process(Images.fromAsset(context, com.gawah.app.ui.sampleAsset(context)))
        else if (!permission.granted && !permission.asked) permission.request()
    }

    // Each found entry lights up one by one; the count is the true number found.
    LaunchedEffect(phase, parsed) {
        if (phase == ScanPhase.Done) {
            val n = parsed?.count ?: 0
            if (reduce) lit = n else while (lit < n) { delay(650); lit++ }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { process(Images.fromUri(context, uri)) }
    }

    fun capture() {
        if (phase != ScanPhase.Live) return
        val file = Files.newCapture(context, "scan")
        camera.take(context, file) { f ->
            if (f == null) phase = ScanPhase.Failed
            else scope.launch { process(Images.fromFile(f.path)) }
        }
        phase = ScanPhase.Reading
    }

    Room(
        background = {
            Box(
                Modifier.fillMaxSize().ellipticGlow(
                    0.5f, 0.32f, 0.9f, 0.5f,
                    0f to Color(0xFF3A3323), 0.58f to Color(0xFF15201D), 1f to Palette.Night,
                ),
            )
        },
    ) {
        FitColumn(Modifier.fillMaxWidth().padding(horizontal = Dimens.Edge, vertical = 18.dp)) { screenH ->
            Column {
                TopBar(onBack = onBack) {
                    if (!sample && (phase == ScanPhase.Done || phase == ScanPhase.Failed) && permission.granted) {
                        GlassPill(stringResource(R.string.record_retake), onClick = {
                            bitmap = null; parsed = null; lit = 0; phase = ScanPhase.Live
                        })
                        Spacer(Modifier.width(10.dp))
                    }
                    if (!sample) {
                        GlassPill(stringResource(R.string.scan_pick), onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                    }
                    if (!sample && phase == ScanPhase.Live && camera.hasTorch) {
                        Spacer(Modifier.width(10.dp))
                        RoundGlassButton(GIcons.Torch, stringResource(R.string.torch), onClick = {
                            torch = !torch; camera.torch(torch)
                        })
                    }
                }
                Spacer(Modifier.height(16.dp))
                val areaH = (screenH * 0.52f).coerceIn(280.dp, 470.dp)
                Box(Modifier.fillMaxWidth().height(areaH), contentAlignment = Alignment.Center) {
                    val b = bitmap
                    when {
                        b != null -> PaperView(b, parsed, lit, sweeping = phase == ScanPhase.Reading)
                        !sample && phase == ScanPhase.Live && permission.granted -> LiveFrame(camera, onTap = ::capture)
                        !sample && !permission.granted -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Hint(stringResource(R.string.scan_no_camera))
                            Spacer(Modifier.height(12.dp))
                            GlassPill(stringResource(R.string.scan_allow), onClick = { permission.request() })
                        }
                    }
                }
            }

            CountLine(phase, parsed?.count ?: 0, lit, reduce)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 16.dp)) {
                GlassButton(
                    stringResource(R.string.scan_type), onClick = onTypeIt,
                    height = Dimens.MainButtonHeight, modifier = Modifier.weight(0.34f),
                )
                val ready = phase == ScanPhase.Done
                MainButton(
                    stringResource(if (phase == ScanPhase.Reading) R.string.scan_reading else R.string.scan_check),
                    onClick = onCheck,
                    enabled = ready,
                    modifier = Modifier.weight(0.66f),
                )
            }
        }
    }
}

@Composable
private fun LiveFrame(camera: CameraHolder, onTap: () -> Unit) {
    val tapLabel = stringResource(R.string.scan_tap)
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(Dimens.InnerCorner))
            .border(1.dp, Palette.GlassEdge, RoundedCornerShape(Dimens.InnerCorner))
            .clickable(role = Role.Button, onClickLabel = tapLabel, onClick = onTap)
            .semantics { contentDescription = tapLabel },
    ) {
        CameraPreview(camera, Modifier.fillMaxSize())
        Text(
            tapLabel, style = Type.Label,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .glass(RoundedCornerShape(20.dp), fill = Color(0x99061317))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** The captured paper, slightly tilted, with each found entry lit as it is counted. */
@Composable
private fun PaperView(bitmap: Bitmap, parsed: ParsedPaper?, lit: Int, sweeping: Boolean) {
    val reduce = LocalReduceMotion.current
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val boxes = remember(parsed) { parsed?.found?.values?.sortedBy { it.box.top }?.map { it.box }.orEmpty() }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = bitmap.width.toFloat() / bitmap.height
        val maxW = maxWidth * 0.86f
        val w = if (maxW / ratio <= maxHeight * 0.92f) maxW else maxHeight * 0.92f * ratio
        val h = w / ratio
        val sweep = rememberInfiniteTransition(label = "sweep")
        val sweepY by sweep.animateFloat(0.04f, 0.94f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "y")
        Box(
            Modifier
                .size(w, h)
                .graphicsLayer {
                    rotationX = if (reduce) 0f else 10f
                    rotationZ = -2.5f
                    cameraDistance = 14f * density.density
                }
                .shadow(28.dp, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp)),
        ) {
            Image(image, stringResource(R.string.scan_paper_desc), Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            val scale = with(density) { w.toPx() } / bitmap.width
            boxes.forEachIndexed { i, b ->
                val on = i < lit
                val a by animateFloatAsState(if (on) 1f else 0f, if (reduce) snap() else tween(250), label = "a$i")
                val s by animateFloatAsState(if (on) 1f else 1.06f, if (reduce) snap() else tween(400, easing = Motion.SpringEase), label = "s$i")
                Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
                    val pad = 10f * scale + 6f
                    val l = b.left * scale - pad
                    val t = b.top * scale - pad / 2
                    val r = b.right * scale + pad
                    val btm = b.bottom * scale + pad / 2
                    val cx = (l + r) / 2
                    val cy = (t + btm) / 2
                    val hw = (r - l) / 2 * s
                    val hh = (btm - t) / 2 * s
                    val corner = CornerRadius(10.dp.toPx())
                    drawRoundRect(Palette.Gold.copy(alpha = 0.42f * a), Offset(cx - hw, cy - hh), Size(hw * 2, hh * 2), corner)
                    drawRoundRect(Color(0xFFA06A0C).copy(alpha = a), Offset(cx - hw, cy - hh), Size(hw * 2, hh * 2), corner, style = Stroke(2.dp.toPx()))
                }
            }
            if (sweeping && !reduce) {
                Canvas(Modifier.fillMaxSize()) {
                    val y = size.height * sweepY
                    drawRect(Palette.Gold.copy(alpha = 0.25f), Offset(0f, y - 18.dp.toPx()), Size(size.width, 36.dp.toPx()))
                    drawRect(Palette.Gold, Offset(0f, y - 1.dp.toPx()), Size(size.width, 2.dp.toPx()))
                }
            }
        }
    }
}

/** Big gold digit that rolls up to the true count, with the words beside it. */
@Composable
private fun CountLine(phase: ScanPhase, count: Int, lit: Int, reduce: Boolean) {
    val digitH = 132.dp
    val roll = remember { Animatable(0f) }
    LaunchedEffect(lit) {
        if (reduce) roll.snapTo(lit.toFloat()) else roll.animateTo(lit.toFloat(), tween(550, easing = Motion.SpringEase))
    }
    val done = phase == ScanPhase.Done && lit >= count
    val head = when {
        phase == ScanPhase.Failed -> null
        done && count == 5 -> stringResource(R.string.scan_all)
        done -> stringResource(R.string.scan_some)
        else -> stringResource(R.string.scan_hold)
    }
    val sub = when {
        phase == ScanPhase.Failed -> stringResource(R.string.scan_failed)
        done && count == 5 -> stringResource(R.string.scan_now_check)
        phase == ScanPhase.Live -> stringResource(R.string.scan_tap)
        else -> stringResource(R.string.scan_count, lit)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, start = 4.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (phase != ScanPhase.Live && phase != ScanPhase.Failed) {
            Box(Modifier.height(digitH).clip(RoundedCornerShape(0.dp)).clearAndSetSemantics { }) {
                Column(Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true).offset(y = -digitH * roll.value)) {
                    (0..5).forEach {
                        Text(
                            "$it",
                            style = TextStyle(fontFamily = Tiro, fontSize = 148.sp, lineHeight = 132.sp, letterSpacing = (-0.04).em, color = Palette.Gold),
                            modifier = Modifier.height(digitH),
                        )
                    }
                }
            }
        }
        Column(Modifier.weight(1f).padding(bottom = 14.dp)) {
            if (head != null) Text(head, style = Type.CardTitle.copy(fontSize = 29.sp, lineHeight = 35.sp))
            Text(sub, style = Type.Body)
        }
    }
}

/** Full-screen camera for the Record photos (the gold, or its hallmark). */
@Composable
fun CaptureScreen(title: String, onBack: () -> Unit, onCaptured: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val camera = remember { CameraHolder() }
    val permission = rememberCameraPermission()
    var torch by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!permission.granted && !permission.asked) permission.request() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val f = Images.copyToPrivate(context, uri, Files.newCapture(context, "pick"))
            if (f != null) onCaptured(f.path) else failed = true
        }
    }
    Room(background = { Box(Modifier.fillMaxSize().background(Color.Black)) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = Dimens.Edge, vertical = 18.dp)) {
            TopBar(onBack = onBack) {
                GlassPill(stringResource(R.string.scan_pick), onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
                if (camera.hasTorch) {
                    Spacer(Modifier.width(10.dp))
                    RoundGlassButton(GIcons.Torch, stringResource(R.string.torch), onClick = { torch = !torch; camera.torch(torch) })
                }
            }
            Text(title, style = Type.CardTitle, modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp))
            if (failed) Hint(stringResource(R.string.photo_failed), Modifier.padding(horizontal = 4.dp))
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (permission.granted) {
                    LiveFrame(camera, onTap = {
                        if (!busy) {
                            busy = true
                            failed = false
                            camera.take(context, Files.newCapture(context, "photo")) { f ->
                                busy = false
                                if (f != null) onCaptured(f.path) else failed = true
                            }
                        }
                    })
                } else {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Hint(stringResource(R.string.scan_no_camera))
                        Spacer(Modifier.height(12.dp))
                        GlassPill(stringResource(R.string.scan_allow), onClick = { permission.request() })
                    }
                }
            }
        }
    }
}

