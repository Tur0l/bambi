package com.shieldstream.tv.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shieldstream.tv.strings.R as StringsR
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.component.AppIcons
import com.shieldstream.tv.ui.theme.AppColors
import com.shieldstream.tv.ui.touch.touchStars

/*
 * Fork táctil: lo que en la tele se maneja solo con teclas (◀ ▶ ▲ ▼ OK) y con el dedo necesita botones. Solo se compone
 * en el móvil; se engancha desde PlayerTouch.
 */

/**
 * «Sincronizar subtítulos»: los mismos pasos que las flechas del mando, más el ajuste automático y cerrar. Los avisos del
 * reproductor no se ven con esta barra abierta y un automático fallido parecía no hacer nada: aquí se dice debajo.
 */
@Composable
internal fun TouchSyncControls(
    onShift: (Long) -> Unit,
    onAuto: (() -> Unit)?,
    onClose: () -> Unit,
    notice: String? = null,
    working: Boolean = false,
    offsetMs: Long = 0L,
) {
    val approximate = localizedStringResource(StringsR.string.touch_sync_approximate)
    val failed = localizedStringResource(StringsR.string.touch_sync_failed)
    val failures = listOf(
        localizedStringResource(StringsR.string.player_couldn_t_sync_the_subtitles_automatically_audio),
        localizedStringResource(StringsR.string.player_subtitles_added_if_they_re_out_of),
    )
    var outcome by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) outcome = when (notice) { in failures -> failed; approximate -> approximate; else -> null }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val shift = { ms: Long -> if (outcome == failed) outcome = null; onShift(ms) }
        TouchTextButton("−1 s") { shift(-SYNC_COARSE_STEP_MS) }
        TouchTextButton("−$SYNC_FINE_STEP_MS ms") { shift(-SYNC_FINE_STEP_MS) }
        if (onAuto != null) TouchTextButton("Auto", accent = true, onClick = onAuto)
        TouchTextButton("+$SYNC_FINE_STEP_MS ms") { shift(SYNC_FINE_STEP_MS) }
        TouchTextButton("+1 s") { shift(SYNC_COARSE_STEP_MS) }
        if (offsetMs != 0L) {
            TouchTextButton(localizedStringResource(StringsR.string.touch_sync_reset)) { outcome = null; onShift(-offsetMs) }
        }
        TouchTextButton(localizedStringResource(StringsR.string.touch_sync_close), onClick = onClose)
    }
    outcome?.takeIf { !working }?.let {
        Text(
            text = it,
            color = if (it == failed) AppColors.Error else Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** Puntuar en Trakt al terminar: se elige en las estrellas y no se manda nada hasta pulsar Guardar. */
@Composable
internal fun TouchRatingCard(
    state: RatingPromptState,
    onPick: (Int) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state is RatingPromptState.Hidden) return
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
            // Un toque que no acierta en las estrellas ni en los botones se queda en la tarjeta: no busca ni pausa.
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        when (state) {
            is RatingPromptState.Showing -> {
                Text(
                    text = localizedStringResource(StringsR.string.player_rate_title, state.title),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.widthIn(max = STAR_CELL * 10),
                )
                Row(Modifier.testTag("rating-stars").touchStars(10, enabled = !state.saving, onPick = onPick)) {
                    for (star in 1..10) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = STAR_CELL, height = 30.dp)) {
                            Icon(
                                imageVector = AppIcons.Star,
                                contentDescription = null,
                                tint = if (star <= state.value) AppColors.Accent else Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
                val status = when {
                    state.saving -> StringsR.string.player_rate_saving
                    state.failed -> StringsR.string.touch_rating_failed
                    else -> null
                }
                if (status != null) {
                    Text(
                        text = localizedStringResource(status),
                        color = if (state.failed) AppColors.Error else Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TouchTextButton(localizedStringResource(StringsR.string.touch_rating_later), onClick = onDismiss)
                    TouchTextButton(
                        localizedStringResource(StringsR.string.touch_rating_save) + " ${state.value}/10",
                        accent = true,
                        onClick = onSave,
                    )
                }
            }
            is RatingPromptState.Saved -> Text(
                text = localizedStringResource(StringsR.string.player_rate_saved, state.value),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            RatingPromptState.Hidden -> Unit
        }
    }
}

@Composable
private fun TouchTextButton(text: String, accent: Boolean = false, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (accent) AppColors.Accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .widthIn(min = 84.dp)
            .padding(horizontal = 18.dp),
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    }
}

/** Los pasos del mando en la barra de sincronizar: ◀ ▶ el fino y ▲ ▼ el grande. */
private const val SYNC_FINE_STEP_MS = 50L
private const val SYNC_COARSE_STEP_MS = 1_000L

/** Ancho de cada estrella: 10 caben sin tapar el botón de +10 s del centro de la pantalla. */
private val STAR_CELL = 34.dp
