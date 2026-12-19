package com.gawah.app.ui.parts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Motion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type

// ---------------- Icons (drawn from the design's 24-unit SVG paths) ----------------

object GIcons {
    private fun stroke(name: String, d: String, width: Float = 1.8f) = ImageVector.Builder(
        name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(d),
        stroke = SolidColor(Color.White),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

    val Back = stroke("back", "M15 5l-7 7 7 7")
    val Lock = stroke("lock", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3")
    val Unlocked = stroke("unlocked", "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 6.8-1.2")
    val Arrow = stroke("arrow", "M5 12h14M13 6l6 6-6 6", 2f)
    val Minus = stroke("minus", "M6 12h12")
    val Plus = stroke("plus", "M6 12h12M12 6v12")
    val Torch = stroke("torch", "M13 3L5 13.5h6L10 21l8-10.5h-6z")
}

@Composable
fun GIcon(icon: ImageVector, tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size),
    )
}

// ---------------- Buttons ----------------

/** Main button: solid ivory, 62 high. One per screen. Grows with font scale. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    corner: Dp = Dimens.MainButtonHeight / 2,
    trailingArrow: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(corner)
    Row(
        modifier
            .heightIn(min = Dimens.MainButtonHeight)
            .clip(shape)
            .background(if (enabled) Palette.Ivory else Palette.Ivory.copy(alpha = 0.45f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.Button, textAlign = TextAlign.Center)
        if (trailingArrow) {
            Spacer(Modifier.width(12.dp))
            GIcon(GIcons.Arrow, Palette.InkOnLight)
        }
    }
}

/** Glass button: same shape family, ivory glass. */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dimens.GlassButtonHeight,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier
            .heightIn(min = height)
            .glass(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = Type.GlassButton.copy(color = if (enabled) Palette.Ivory else Palette.Ivory.copy(alpha = 0.45f)),
            textAlign = TextAlign.Center,
        )
    }
}

/** Small 48 dp glass pill with a word, e.g. Retake, Undo, the language toggle. */
@Composable
fun GlassPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    GlassButton(text, onClick, modifier.widthIn(min = 48.dp), height = Dimens.SmallControl, enabled = enabled)
}

/** Round 48 dp glass button with an icon, e.g. Back, Torch. [label] is read by TalkBack. */
@Composable
fun RoundGlassButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp, tint: Color = Palette.Ivory) {
    Box(
        modifier
            .size(size)
            .glass(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GIcon(icon, tint, if (size > 48.dp) 26.dp else 22.dp) }
}

// ---------------- Switch with a moving highlight ----------------

/**
 * Two (or more) options with an ivory highlight that springs across in 420 ms with a slight overshoot.
 * Used for English/Hindi and for "Ask this / All 5 checks".
 */
@Composable
fun PillSwitch(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dimens.SmallControl,
    inset: Dp = 3.dp,
    fitOneLine: Boolean = false,
) {
    val reduce = LocalReduceMotion.current
    val outer = RoundedCornerShape(height / 2)
    val thumbShape = RoundedCornerShape(height / 2 - inset) // corner rule
    val pos by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = if (reduce) snap() else tween(Motion.SWITCH_MS, easing = Motion.SpringEase),
        label = "switch",
    )
    BoxWithConstraints(
        modifier
            .heightIn(min = height)
            .glass(outer)
            .selectableGroup(),
    ) {
        val n = options.size.coerceAtLeast(1)
        val thumbW = (maxWidth - inset * 2) / n
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier
                    .offset(x = inset + thumbW * pos)
                    .padding(vertical = inset)
                    .width(thumbW)
                    .fillMaxHeight()
                    .background(Palette.Ivory, thumbShape),
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = inset)) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(
                    if (i == selected) Palette.InkOnLight else Palette.Ivory,
                    animationSpec = if (reduce) snap() else tween(250),
                    label = "switchText",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = height)
                        .clip(thumbShape)
                        .selectable(selected = i == selected, role = Role.Tab, onClick = { onSelect(i) })
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (fitOneLine) {
                        // Long names (e.g. Malayalam) shrink a little instead of breaking onto two lines.
                        androidx.compose.foundation.text.BasicText(
                            label,
                            style = Type.Switch.copy(color = color, textAlign = TextAlign.Center),
                            maxLines = 1,
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                                minFontSize = 10.sp, maxFontSize = Type.Switch.fontSize, stepSize = 0.5.sp,
                            ),
                        )
                    } else {
                        Text(label, style = Type.Switch.copy(color = color), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

// ---------------- Play button and speaking bars ----------------

/**
 * Gold play button, 60 dp. The triangle is shifted 1.5 dp right so it looks centred.
 * Shows pause bars while [playing].
 */
@Composable
fun PlayButton(playing: Boolean, modifier: Modifier = Modifier, size: Dp = 60.dp) {
    Box(modifier.size(size).background(Palette.Gold, CircleShape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(26.dp)) {
            val u = this.size.width / 24f
            if (playing) {
                drawRect(Palette.InkOnLight, Offset(6 * u, 5 * u), Size(4 * u, 14 * u))
                drawRect(Palette.InkOnLight, Offset(14 * u, 5 * u), Size(4 * u, 14 * u))
            } else {
                translate(left = 1.5.dp.toPx()) {
                    val p = Path().apply {
                        moveTo(7 * u, 4 * u); lineTo(7 * u, 20 * u); lineTo(20 * u, 12 * u); close()
                    }
                    drawPath(p, Palette.InkOnLight)
                }
            }
        }
    }
}

private val BarHeights = listOf(10, 18, 30, 22, 34, 16, 26, 12, 20)

/** Nine gold bars. They move only while [moving] (i.e. while the voice is actually speaking). */
@Composable
fun SpeakingBars(moving: Boolean, modifier: Modifier = Modifier) {
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "bars")
    Row(modifier.height(36.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        BarHeights.forEachIndexed { i, h ->
            val scale = if (moving && !reduce) {
                val s by t.animateFloat(
                    initialValue = 0.4f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        tween(450, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(i * 90),
                    ),
                    label = "bar$i",
                )
                s
            } else 1f
            Box(
                Modifier
                    .width(3.dp)
                    .height(h.dp * scale)
                    .background(Palette.Gold, RoundedCornerShape(2.dp)),
            )
        }
    }
}

/** "Say it aloud" row: play button, label, bars. One touch target for the whole row. */
@Composable
fun SayAloudRow(label: String, stopLabel: String, playing: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(30.dp))
            .clickable(role = Role.Button, onClickLabel = if (playing) stopLabel else label, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PlayButton(playing)
        Text(label, style = Type.Label.copy(fontWeight = Type.GlassButton.fontWeight, fontSize = Type.Body.fontSize), modifier = Modifier.weight(1f))
        SpeakingBars(moving = playing)
    }
}

/** Plain text line with a style, for places where a [TextStyle] is all that changes. */
@Composable
fun Line(text: String, style: TextStyle, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, style = style, modifier = modifier, textAlign = align)
}

/** A small underlined text that does something when tapped, at least 48 dp tall. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Type.Small.copy(color = Palette.Gold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .wrapContentHeight()
            .padding(horizontal = 16.dp),
    )
}
