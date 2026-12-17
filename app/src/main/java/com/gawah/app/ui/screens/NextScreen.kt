package com.gawah.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.gawah.app.R
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.GlassButton
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.LocalReduceMotion
import com.gawah.app.ui.theme.Motion
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class StepCard(val title: Int, val body: Int, val quote: Int, val image: Int, val crop: Boolean)

private val Steps = listOf(
    StepCard(R.string.next1_title, R.string.next1_body, R.string.next1_quote, R.drawable.macro, true),
    StepCard(R.string.next2_title, R.string.next2_body, R.string.next2_quote, R.drawable.ring, false),
    StepCard(R.string.next3_title, R.string.next3_body, R.string.next3_quote, R.drawable.stone, true),
)
private val Ambient = listOf(Color(0xFF5A4A22), Color(0xFF1F5552), Color(0xFF54323A))
private val CardBg = listOf(Color(0xFF0A1517), Color(0xFF1C2B2B), Color(0xFF2C3A38))

@Composable
fun NextScreen(onBack: () -> Unit, onStartOver: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val reduce = LocalReduceMotion.current
    val ambient by animateColorAsState(Ambient[step], if (reduce) snap() else tween(600), label = "room")
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val density = LocalDensity.current
    fun advance() { step = (step + 1) % Steps.size }

    Room(
        background = {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to ambient, 0.78f to Palette.Night)))
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = Dimens.Edge, vertical = 18.dp)) {
            TopBar(onBack = onBack) {
                Text(
                    stringResource(R.string.next_step, step + 1), style = Type.Label,
                    modifier = Modifier.padding(end = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            TwoPartTitle(
                stringResource(R.string.next_title_a), stringResource(R.string.next_title_b), Type.Title,
                modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 24.dp),
            )
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = 40.dp)) {
                val cardH = maxHeight
                Steps.forEachIndexed { k, card ->
                    // Cards behind the front one; d < 0 means it has dropped away.
                    val d = k - step
                    val front = d == 0
                    val ty by animateFloatAsState(if (d < 0) 560f else -20f * d, if (reduce) snap() else tween(550, easing = Motion.SpringEase), label = "ty$k")
                    val sc by animateFloatAsState(if (d < 0) 1f else 1f - 0.08f * d, if (reduce) snap() else tween(550, easing = Motion.SpringEase), label = "sc$k")
                    val rot by animateFloatAsState(if (d < 0) 4f else 0f, if (reduce) snap() else tween(550), label = "r$k")
                    val cardAlpha by animateFloatAsState(if (d < 0) 0f else 1f, if (reduce) snap() else tween(400), label = "a$k")
                    val contentAlpha by animateFloatAsState(if (front) 1f else 0f, if (reduce) snap() else tween(350), label = "c$k")
                    Box(
                        Modifier
                            .zIndex(5f - d)
                            .fillMaxWidth()
                            .height(cardH)
                            .graphicsLayer {
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                                translationY = ty.dp.toPx() + if (front) drag.value else 0f
                                translationX = if (front) drag.value * 0.3f else 0f
                                scaleX = sc; scaleY = sc
                                rotationZ = rot + if (front) drag.value / 60f else 0f
                                this.alpha = cardAlpha
                            }
                            .then(
                                if (front) Modifier.pointerInput(step) {
                                    // Swiping the front card does the same as "Still not settled".
                                    detectDragGestures(
                                        onDragEnd = {
                                            scope.launch {
                                                if (abs(drag.value) > with(density) { 110.dp.toPx() }) {
                                                    drag.snapTo(0f); advance()
                                                } else drag.animateTo(0f)
                                            }
                                        },
                                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                                    ) { change, amount ->
                                        change.consume()
                                        scope.launch { drag.snapTo(drag.value + amount.y + amount.x) }
                                    }
                                } else Modifier.clearAndSetSemantics { },
                            )
                            .clip(RoundedCornerShape(Dimens.CardCorner))
                            .background(CardBg[d.coerceIn(0, 2)])
                            .border(1.dp, Palette.Ivory.copy(alpha = 0.16f), RoundedCornerShape(Dimens.CardCorner))
                            .padding(Dimens.CardGap),
                    ) {
                        Column(Modifier.fillMaxSize().graphicsLayer { this.alpha = contentAlpha }) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(cardH * 0.46f)
                                    .clip(RoundedCornerShape(Dimens.InnerCorner))
                                    .background(Brush.radialGradient(listOf(Color(0xFF2A4A48), Color(0xFF0A1517)))),
                            ) {
                                Image(
                                    painterResource(card.image), null, Modifier.fillMaxSize(),
                                    contentScale = if (card.crop) ContentScale.Crop else ContentScale.Fit,
                                )
                            }
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = 20.dp)) {
                                Text(stringResource(card.title), style = Type.CardTitle)
                                Text(stringResource(card.body), style = Type.Body.copy(color = Palette.Soft), modifier = Modifier.padding(top = 10.dp))
                                Text(
                                    stringResource(card.quote),
                                    style = Type.Question.copy(fontSize = 21.sp, lineHeight = 30.sp, color = Palette.Gold),
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(stringResource(R.string.next_start_over), onClick = onStartOver, height = Dimens.MainButtonHeight, modifier = Modifier.weight(0.38f))
                MainButton(
                    stringResource(if (step < 2) R.string.next_not_settled else R.string.next_back_to_1),
                    onClick = ::advance,
                    modifier = Modifier.weight(0.62f),
                )
            }
        }
    }
}

