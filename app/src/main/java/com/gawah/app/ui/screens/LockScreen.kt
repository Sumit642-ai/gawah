package com.gawah.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.runtime.Composable
import com.gawah.app.R
import com.gawah.app.ui.gallery.TwoPartTitle
import com.gawah.app.ui.parts.FitColumn
import com.gawah.app.ui.parts.MainButton
import com.gawah.app.ui.parts.Room
import com.gawah.app.ui.parts.ellipticGlow
import com.gawah.app.ui.theme.Dimens
import com.gawah.app.ui.theme.Palette
import com.gawah.app.ui.theme.Type

/**
 * Shown over everything while the app lock is closed. It takes every touch, so nothing under
 * it can be pressed, and Back sends Gawah to the background instead of going under the lock.
 */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val activity = LocalContext.current as? android.app.Activity
    BackHandler { activity?.moveTaskToBack(true) }
    Room(
        modifier = Modifier.pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
        },
        background = {
            Box(
                Modifier.fillMaxSize().ellipticGlow(
                    0.5f, 0.3f, 1.1f, 0.55f,
                    0f to Palette.HomeMid, 1f to Palette.Night,
                ),
            )
        },
    ) {
        FitColumn(Modifier.fillMaxWidth().padding(horizontal = Dimens.Edge, vertical = 18.dp)) { screenH ->
            Text(stringResource(R.string.wordmark), style = Type.Wordmark, modifier = Modifier.padding(start = 4.dp, top = 6.dp))

            BoxWithConstraints(Modifier.fillMaxWidth().height((screenH * 0.36f).coerceIn(180.dp, 340.dp))) {
                Image(
                    painterResource(R.drawable.ring),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.align(Alignment.Center).width(min(maxWidth * 0.62f, 250.dp)).alpha(0.55f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoPartTitle(
                    stringResource(R.string.lock_title_a), stringResource(R.string.lock_title_b), Type.Title,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Text(stringResource(R.string.lock_line), style = Type.Body, modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp))
                MainButton(stringResource(R.string.lock_unlock), onClick = onUnlock, modifier = Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.home_foot), style = Type.Small,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}
