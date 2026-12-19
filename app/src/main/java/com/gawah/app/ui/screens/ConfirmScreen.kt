package com.gawah.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gawah.app.R
import com.gawah.app.core.Box as PaperBox
import com.gawah.app.core.Entry
import com.gawah.app.core.Format
import com.gawah.app.core.PaperParser
import com.gawah.app.core.SavedPrice
import com.gawah.app.ui.Slot
import com.gawah.app.ui.SlotState
import com.gawah.app.ui.parts.GIcon
import com.gawah.app.ui.parts.GIcons
import com.gawah.app.ui.parts.GlassPill
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.ellipticGlow
import com.gawah.app.ui.parts.glass
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Tiro
import com.gawah.app.ui.theme.Type

private val SentenceStyle = Type.Title.copy(fontFamily = Tiro, fontSize = 31.sp, lineHeight = 48.sp, letterSpacing = (-0.01).sp)

/** How a slot's value reads inside the sentence. */
@Composable
fun slotText(slot: Slot, e: Entry<Long>): String = when (e) {
    Entry.NotRead -> stringResource(if (slot == Slot.Price) R.string.v_not_typed else R.string.v_not_read)
    Entry.CantRead -> stringResource(R.string.v_cant_read)
    Entry.NotOnPaper -> stringResource(if (slot == Slot.Photo) R.string.v_photo_no else R.string.v_not_on_paper)
    is Entry.Value -> when (slot) {
        Slot.Carat -> stringResource(R.string.v_carat, e.value.toInt())
        Slot.Gross, Slot.Stones, Slot.Net -> stringResource(R.string.v_grams, Format.grams(e.value.toInt()))
        Slot.Loan, Slot.Price -> Format.rupees(e.value)
        Slot.Photo -> stringResource(if (e.value == 1L) R.string.v_photo_yes else R.string.v_photo_no)
    }
}

@Composable
private fun slotName(slot: Slot): String = stringResource(
    when (slot) {
        Slot.Carat -> R.string.n_carat; Slot.Gross -> R.string.n_gross; Slot.Stones -> R.string.n_stones
        Slot.Net -> R.string.n_net; Slot.Loan -> R.string.n_loan; Slot.Photo -> R.string.n_photo; Slot.Price -> R.string.price_label
    },
)

/** Steps for minus and plus. */
private fun step(slot: Slot, v: Long, dir: Int): Long = when (slot) {
    Slot.Carat -> (v + dir).coerceIn(1, 24)
    Slot.Gross, Slot.Stones, Slot.Net -> (v + 100L * dir).coerceAtLeast(0)
    Slot.Loan -> (v + 1000L * dir).coerceAtLeast(0)
    Slot.Price -> (v + 100L * dir).coerceAtLeast(0)
    Slot.Photo -> if (v == 1L) 0L else 1L
}

private fun parseTyped(slot: Slot, text: String): Long? = when (slot) {
    Slot.Carat -> PaperParser.carat(text)?.toLong() ?: text.trim().toLongOrNull()?.takeIf { it in 1..24 }
    Slot.Gross, Slot.Stones, Slot.Net -> PaperParser.milligrams(text)?.toLong()
    Slot.Loan, Slot.Price -> text.filter { it.isDigit() }.toLongOrNull()?.takeIf { it > 0 }
    Slot.Photo -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfirmScreen(
    slots: List<SlotState>,
    selected: Slot,
    canUndo: Boolean,
    bitmap: Bitmap?,
    firstPending: () -> Slot?,
    onSelect: (Slot) -> Unit,
    onSet: (Slot, Entry<Long>) -> Unit,
    onUndo: () -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    olderPrice: SavedPrice? = null,
    suggestions: Map<Slot, Long> = emptyMap(),
) {
    var showPending by remember { mutableStateOf(false) }
    if (slots.size < Slot.entries.size) return
    Room(
        background = {
            Box(
                Modifier.fillMaxSize().ellipticGlow(
                    0.8f, 0f, 1.1f, 0.46f,
                    0f to Color(0xFF17403F), 0.55f to Color(0xFF0B2328), 1f to Palette.Night,
                ),
            )
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 18.dp)) {
            TopBar(onBack = onBack, modifier = Modifier.padding(horizontal = 6.dp)) {
                GlassPill(stringResource(R.string.undo), onClick = onUndo, enabled = canUndo, modifier = Modifier.alpha(if (canUndo) 1f else 0.45f))
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 6.dp, top = 18.dp),
            ) {
                Text(stringResource(R.string.confirm_hint), style = Type.Body)
                Spacer(Modifier.height(10.dp))
                Sentence(slots, selected, onSelect = { onSelect(it); showPending = false })
            }
            BottomCard(
                slot = selected,
                state = slots[selected.ordinal],
                bitmap = bitmap,
                olderPrice = olderPrice,
                learned = suggestions[selected],
                showPending = showPending,
                onSet = { onSet(selected, it) },
                onConfirm = {
                    val p = firstPending()
                    if (p == null) onConfirm() else { onSelect(p); showPending = true }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sentence(slots: List<SlotState>, selected: Slot, onSelect: (Slot) -> Unit) {
    val template = stringResource(R.string.confirm_sentence)
    val tokens = remember(template) { template.split(' ').filter { it.isNotEmpty() } }
    val holder = Regex("""\{(\d)\}""")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tokens.forEach { tok ->
            val m = holder.find(tok)
            if (m == null) {
                Text(tok, style = SentenceStyle, modifier = Modifier.heightIn(min = 48.dp).padding(top = 4.dp))
            } else {
                val slot = Slot.entries[m.groupValues[1].toInt()]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pre = tok.substring(0, m.range.first)
                    val post = tok.substring(m.range.last + 1)
                    if (pre.isNotEmpty()) Text(pre, style = SentenceStyle)
                    ValueChip(slot, slots[slot.ordinal].entry, slot == selected) { onSelect(slot) }
                    if (post.isNotEmpty()) Text(post, style = SentenceStyle)
                }
            }
        }
    }
}

@Composable
private fun ValueChip(slot: Slot, e: Entry<Long>, on: Boolean, onClick: () -> Unit) {
    val reduce = LocalReduceMotion.current
    val unresolved = e !is Entry.Value
    val bg by animateColorAsState(if (on) Palette.Gold else Color.Transparent, if (reduce) snap() else tween(250), label = "bg")
    val fg = when {
        on -> Palette.InkOnLight
        unresolved && slot != Slot.Price -> Palette.TheirPaper
        else -> Palette.Gold
    }
    val text = slotText(slot, e)
    val name = slotName(slot)
    Text(
        text,
        style = SentenceStyle.copy(color = fg),
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(if (on) 12.dp else 0.dp))
            .background(bg)
            .drawBehind {
                if (!on) drawRect(Palette.Gold, Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on; contentDescription = "$name: $text" }
            .padding(horizontal = if (on) 10.dp else 2.dp, vertical = 2.dp),
    )
}

@Composable
private fun BottomCard(
    slot: Slot,
    state: SlotState,
    bitmap: Bitmap?,
    olderPrice: SavedPrice?,
    learned: Long?,
    showPending: Boolean,
    onSet: (Entry<Long>) -> Unit,
    onConfirm: () -> Unit,
) {
    var typing by remember(slot) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(Dimens.CardCorner), fill = Color(0xB8243A3C))
            .padding(Dimens.CardGap),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // What the paper says: the cropped strip of the real photo it came from, or the reading.
        // The strip gets the card's whole width on its own line: it is what the person compares.
        val strip = rememberStrip(bitmap, state.box)
        val showStrip = strip != null && slot != Slot.Price
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .background(Brush.linearGradient(listOf(Color(0xFFF3EBD9), Color(0xFFDCCFB6))), RoundedCornerShape(Dimens.InnerCorner))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (showStrip) 0.dp else 46.dp), verticalAlignment = Alignment.CenterVertically) {
                val label = if (slot == Slot.Price) slotName(slot) else stringResource(R.string.on_paper, slotName(slot))
                Text(label, style = Type.Label.copy(color = Color(0xFF1D241F), fontSize = 18.sp, lineHeight = 24.sp), modifier = Modifier.weight(1f))
                when {
                    // Kept narrow, so a long label in Tamil or Malayalam still has room beside it.
                    slot == Slot.Price -> Text(
                        stringResource(R.string.price_you_type),
                        style = Type.Label.copy(color = Color(0xFF1D241F), fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.End,
                        modifier = Modifier.padding(start = 8.dp).widthIn(max = 130.dp),
                    )
                    showStrip -> Unit
                    else -> Text(
                        slotText(slot, state.original),
                        style = Type.Label.copy(color = Color(0xFF1D241F), fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
                    )
                }
            }
            if (showStrip && strip != null) Image(
                strip, stringResource(R.string.scan_paper_desc),
                Modifier
                    .fillMaxWidth()
                    // As wide as the card; a short, wide strip is not made taller than a fifth of its width.
                    .aspectRatio((strip.width.toFloat() / strip.height).coerceIn(5f, 40f))
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit,
            )
        }

        // Minus, the value (tap to type), plus.
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val v = (state.entry as? Entry.Value)?.value
            StepButton(GIcons.Minus, stringResource(R.string.lower)) {
                if (v != null) onSet(Entry.Value(step(slot, v, -1))) else if (slot == Slot.Photo) onSet(Entry.Value(0)) else typing = true
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (typing && slot != Slot.Photo) {
                    TypeField(slot, onDone = { r -> if (r != null) onSet(Entry.Value(r)); typing = false })
                } else {
                    val big = if (slot == Slot.Photo && v != null) stringResource(if (v == 1L) R.string.yes else R.string.no) else slotText(slot, state.entry)
                    Text(
                        big,
                        // "Not read" or "not typed" can be long words in some languages: smaller than a number.
                        style = Type.Title.copy(
                            fontSize = when {
                                state.entry !is Entry.Value && slot != Slot.Photo -> 26.sp
                                slot == Slot.Loan || slot == Slot.Price -> 34.sp
                                else -> 40.sp
                            },
                            lineHeight = if (state.entry !is Entry.Value && slot != Slot.Photo) 34.sp else 48.sp,
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable(enabled = slot != Slot.Photo, onClickLabel = stringResource(R.string.type_number)) { typing = true }
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .padding(horizontal = 6.dp),
                    )
                }
            }
            StepButton(GIcons.Plus, stringResource(R.string.higher)) {
                if (v != null) onSet(Entry.Value(step(slot, v, 1))) else if (slot == Slot.Photo) onSet(Entry.Value(1)) else typing = true
            }
        }
        // Said in words too: people did not guess that the number itself can be tapped to type.
        // A value that could not be read says so plainly: people took "not read" for a failed scan.
        if (slot != Slot.Photo && !typing) {
            val unread = slot != Slot.Price && (state.entry == Entry.NotRead || state.entry == Entry.CantRead)
            Text(
                stringResource(if (unread) R.string.confirm_unread_type else R.string.type_number),
                style = (if (unread) Type.Label.copy(fontSize = 18.sp, lineHeight = 24.sp) else Type.Small)
                    .copy(color = Palette.Gold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { typing = true }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 16.dp),
            )
        }

        // Learned from this person's earlier corrections: offered, never filled in.
        if (learned != null && state.entry != Entry.Value(learned)) {
            GlassPill(
                stringResource(R.string.learned_use, slotText(slot, Entry.Value(learned))),
                onClick = { onSet(Entry.Value(learned)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // A loan read from the photo: the recogniser has no ₹ sign and may read it as a 7 or a 1.
        if (slot == Slot.Loan && state.box != null && state.entry is Entry.Value) {
            Text(stringResource(R.string.loan_check_hint), style = Type.Small, modifier = Modifier.padding(horizontal = 10.dp))
        }
        if (slot == Slot.Price) {
            Text(stringResource(R.string.price_help), style = Type.Small, modifier = Modifier.padding(horizontal = 10.dp))
            // An older price is never used by itself: the person sees its date and chooses it.
            if (olderPrice != null && state.entry == Entry.NotRead) {
                val locale = LocalConfiguration.current.locales[0]
                val day = remember(olderPrice.day, locale) {
                    runCatching {
                        java.time.LocalDate.ofEpochDay(olderPrice.day)
                            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM", locale))
                    }.getOrDefault("")
                }
                GlassPill(
                    stringResource(R.string.price_use_mine, Format.rupees(olderPrice.rupees), day),
                    onClick = { onSet(Entry.Value(olderPrice.rupees)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (slot != Slot.Price) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPill(stringResource(R.string.mark_cant_read), onClick = { onSet(Entry.CantRead) }, modifier = Modifier.weight(1f))
                if (slot != Slot.Photo) {
                    GlassPill(stringResource(R.string.mark_not_on_paper), onClick = { onSet(Entry.NotOnPaper) }, modifier = Modifier.weight(1f))
                }
            }
        }
        if (showPending && state.entry == Entry.NotRead) {
            Text(
                stringResource(R.string.confirm_pending), style = Type.Body.copy(color = Palette.TheirPaper),
                modifier = Modifier.padding(horizontal = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        MainButton(stringResource(if (slot == Slot.Price) R.string.confirm_price_yes else R.string.confirm_yes), onClick = onConfirm, corner = Dimens.InnerCorner, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 60.dp)
            .widthIn(min = 60.dp)
            .glass(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GIcon(icon, Palette.Ivory, 26.dp) }
}

@Composable
private fun TypeField(slot: Slot, onDone: (Long?) -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val decimal = slot == Slot.Gross || slot == Slot.Stones || slot == Slot.Net
    BasicTextField(
        value = text,
        onValueChange = { text = it.take(12) },
        singleLine = true,
        textStyle = Type.Title.copy(fontSize = 36.sp, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(Palette.Gold),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone(parseTyped(slot, text)) }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .glass(RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) Text(stringResource(R.string.type_number), style = Type.Body, textAlign = TextAlign.Center)
                inner()
            }
        },
    )
}

/** Crops the strip of the photo the value came from, with a little margin. */
@Composable
private fun rememberStrip(bitmap: Bitmap?, box: PaperBox?): ImageBitmap? = remember(bitmap, box) {
    if (bitmap == null || box == null) return@remember null
    runCatching {
        val padY = (box.bottom - box.top) / 3
        val l = (box.left - padY).coerceAtLeast(0)
        val t = (box.top - padY).coerceAtLeast(0)
        val r = (box.right + padY).coerceAtMost(bitmap.width)
        val b = (box.bottom + padY).coerceAtMost(bitmap.height)
        if (r - l < 4 || b - t < 4) null else Bitmap.createBitmap(bitmap, l, t, r - l, b - t).asImageBitmap()
    }.getOrNull()
}
