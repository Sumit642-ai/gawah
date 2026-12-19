package com.gawah.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.gawah.app.R
import androidx.compose.foundation.verticalScroll
import com.gawah.app.core.PaperParser
import com.gawah.app.core.WheelValues
import com.gawah.app.data.RecordEntity
import com.gawah.app.ui.Images
import com.gawah.app.ui.RecordDraft
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.NumberWheel
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.WheelBand
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.parts.wheelRowHeight
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type
import kotlinx.coroutines.delay

private val WeightItems: List<String> = (1..2000).map(WheelValues::tenths) // 0.1 g to 200.0 g

@Composable
fun rememberPhoto(path: String?): ImageBitmap? {
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = path?.let { Images.fromFile(it)?.asImageBitmap() }
    }
    return bmp
}

@Composable
fun RecordScreen(
    draft: RecordDraft,
    saved: RecordEntity?,
    recentlyDeleted: RecordEntity?,
    onDraft: (RecordDraft) -> Unit,
    onBack: () -> Unit,
    onTakePhoto: () -> Unit,
    onHallmarkPhoto: () -> Unit,
    onSave: () -> Unit,
    onSaved: () -> Unit,
    saveState: com.gawah.app.ui.GawahModel.SaveState,
    onDelete: () -> Unit,
    onUndoDelete: () -> Unit,
    lock: com.gawah.app.ui.LockUi = com.gawah.app.ui.LockUi(),
) {
    // A note about the app lock is shown while this screen is open, then forgotten.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { lock.onNoteSeen() } }
    val photo = rememberPhoto(draft.photoPath)
    val hallmark = rememberPhoto(draft.hallmarkPath)
    val justSaved = saveState == com.gawah.app.ui.GawahModel.SaveState.Saved
    val saveFailed = saveState == com.gawah.app.ui.GawahModel.SaveState.Failed
    LaunchedEffect(justSaved) { if (justSaved) { delay(900); onSaved() } }

    Room(
        background = {
            // The user's photo fades into the dark.
            Box(Modifier.fillMaxWidth().height(450.dp)) {
                if (photo != null) {
                    Image(photo, stringResource(R.string.record_photo_desc), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Image(painterResource(R.drawable.stone), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.45f)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(0f to Color.Transparent, 0.92f to Palette.Night)),
                )
            }
        },
    ) {
        // The buttons stay at the bottom, always whole; what is above them scrolls. Long words
        // (Tamil, Malayalam) and large text made the save button start below the screen.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenH = maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal = Dimens.Edge, vertical = 18.dp)) {
            Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                TopBar(onBack = onBack) {
                    // App lock: a small lock, gold when on. TalkBack reads "App lock: On/Off".
                    com.gawah.app.ui.parts.RoundGlassButton(
                        if (lock.on) com.gawah.app.ui.parts.GIcons.Lock else com.gawah.app.ui.parts.GIcons.Unlocked,
                        stringResource(if (lock.on) R.string.lock_on else R.string.lock_off),
                        onClick = lock.onToggle,
                        tint = if (lock.on) Palette.Gold else Palette.Ivory,
                    )
                    Spacer(Modifier.width(10.dp))
                    GlassPill(stringResource(if (draft.photoPath == null) R.string.record_take else R.string.record_retake), onClick = onTakePhoto)
                }
                if (photo == null) {
                    Text(
                        stringResource(R.string.record_no_photo), style = Type.Small,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = TextAlign.Center,
                    )
                }
                val share = androidx.compose.ui.res.integerResource(R.integer.record_photo_share) / 100f
                Spacer(Modifier.height((screenH * share).coerceIn(60.dp, 250.dp)))
                TwoPartTitle(
                    stringResource(R.string.record_title_a), stringResource(R.string.record_title_b),
                    Type.Title.copy(fontSize = Type.Title.fontSize * (38f / 39f)), newLine = false,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                Wheels(draft, onDraft)
                NetLine(draft)
                if (draft.hallmarkPath != null) HallmarkPurity(draft, hallmark, onDraft)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 16.dp)) {
                if (justSaved) {
                    Text(
                        stringResource(R.string.record_saved), style = Type.Body.copy(color = Palette.Match),
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center,
                    )
                }
                if (saveFailed) {
                    Text(
                        stringResource(R.string.record_save_failed), style = Type.Body.copy(color = Palette.TheirPaper),
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center,
                    )
                }
                if (saved != null && !justSaved) {
                    GlassPill(stringResource(R.string.record_delete), onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                if (lock.note != null) {
                    Text(
                        stringResource(lock.note), style = Type.Small,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        stringResource(R.string.record_hallmark), onClick = onHallmarkPhoto,
                        height = Dimens.MainButtonHeight, modifier = Modifier.weight(0.45f),
                    )
                    MainButton(
                        stringResource(R.string.record_save),
                        onClick = onSave,
                        modifier = Modifier.weight(0.55f),
                    )
                }
            }
        }
        }

        // Undo in place of an "are you sure?" box: 5 seconds.
        AnimatedVisibility(
            visible = recentlyDeleted != null,
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(Dimens.Edge),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(Dimens.CardCorner), fill = Color(0xE6142426))
                    .padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.record_deleted), style = Type.Label, modifier = Modifier.weight(1f))
                MainButton(stringResource(R.string.undo), onClick = onUndoDelete, corner = 26.dp, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
    }
}

@Composable
private fun Wheels(d: RecordDraft, onDraft: (RecordDraft) -> Unit) {
    val notSure = stringResource(R.string.record_not_sure)
    val caratItems = WheelValues.CARATS.map { it?.toString() ?: notSure }
    val maxStones = WheelValues.maxStones(d.weightTenths)
    val stoneItems = remember(maxStones) { (0..maxStones).map(WheelValues::tenths) }
    val row = wheelRowHeight()
    Column {
        Row(Modifier.fillMaxWidth()) {
            listOf(R.string.record_carat, R.string.record_weight, R.string.record_stones).forEach {
                Text(stringResource(it), style = Type.Small, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(4.dp))
        Box {
            WheelBand(Modifier.padding(top = row * 2))
            Row(Modifier.fillMaxWidth()) {
                NumberWheel(
                    caratItems, d.caratIndex, { onDraft(d.copy(caratIndex = it)) }, stringResource(R.string.record_carat),
                    Modifier.weight(1f), centerScale = { if (it == caratItems.lastIndex) 0.75f else 1f },
                )
                NumberWheel(
                    WeightItems, d.weightTenths - 1, { onDraft(d.copy(weightTenths = it + 1)) },
                    stringResource(R.string.record_weight), Modifier.weight(1f),
                )
                NumberWheel(
                    stoneItems, d.stonesTenths.coerceAtMost(maxStones), { onDraft(d.copy(stonesTenths = it)) },
                    stringResource(R.string.record_stones), Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NetLine(d: RecordDraft) {
    val net = WheelValues.net(d.weightTenths, d.stonesTenths)
    Box(Modifier.fillMaxWidth().padding(top = 14.dp, start = 4.dp, end = 4.dp).height(1.dp).background(Palette.Hairline))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.record_net), style = Type.Body, modifier = Modifier.weight(1f))
        Text(
            "${WheelValues.tenths(net)} g", style = Type.Value,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** The user types the purity from the hallmark photo; the app does not read it. */
@Composable
private fun HallmarkPurity(d: RecordDraft, photo: ImageBitmap?, onDraft: (RecordDraft) -> Unit) {
    var text by rememberSaveable { mutableStateOf(d.hallmarkCarat?.toString() ?: "") }
    val focus = LocalFocusManager.current
    val parsed = PaperParser.carat(text)
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (photo != null) {
            Image(
                photo, stringResource(R.string.hallmark_desc),
                Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.hallmark_field), style = Type.Small)
            BasicTextField(
                value = text,
                onValueChange = { v ->
                    text = v.take(12)
                    val c = PaperParser.carat(text)
                    onDraft(
                        if (c != null) d.copy(hallmarkCarat = c, caratIndex = WheelValues.CARATS.indexOf(c).coerceAtLeast(0))
                        else d.copy(hallmarkCarat = null),
                    )
                },
                singleLine = true,
                textStyle = Type.Value.copy(color = Palette.Ivory),
                cursorBrush = SolidColor(Palette.Gold),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .glass(RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (text.isNotBlank() && parsed == null) {
                Text(stringResource(R.string.hallmark_bad), style = Type.Small.copy(color = Palette.TheirPaper))
            }
        }
    }
}
