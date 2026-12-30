package com.shieldstream.tv.ui.touch

import android.app.Activity
import android.app.UiModeManager
import android.content.ContextWrapper
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs

/**
 * Modo táctil (fork para móvil): true en un aparato con pantalla táctil que no es una tele.
 * En la tele vale false y la app se comporta exactamente igual que siempre.
 */
val LocalTouchUi = staticCompositionLocalOf { false }

/**
 * Lo mismo que [LocalTouchUi] para código que no está en una composición (modificadores). MainActivity lo fija una
 * vez antes de setContent; en la tele se queda en false y esos modificadores no añaden nada.
 */
object TouchMode {
    @Volatile
    var enabled: Boolean = false
}

/** La escala que calcula [ProvideTouchUi]; null si no la cambia (ver [TouchDialogScale]). */
private val LocalTouchDensity = staticCompositionLocalOf<Density?> { null }

/**
 * Un Dialog es otra ventana y Compose le devuelve la densidad del sistema: en el móvil quedaban 369 dp de alto en vez de
 * 540 y los paneles laterales salían enormes. Dentro de esto vuelven a la escala del resto de la app.
 */
@Composable
fun TouchDialogScale(content: @Composable () -> Unit) {
    val density = LocalTouchDensity.current
    if (density == null) content() else CompositionLocalProvider(LocalDensity provides density, content = content)
}

/** Alto, en dp, para el que está diseñada la interfaz: una tele 1080p (960×540 dp). */
const val TV_DESIGN_HEIGHT_DP = 540f

/** Tele o caja Android TV (leanback o modo de interfaz TV) frente a móvil/tableta con pantalla táctil. */
fun Context.isTouchFirstDevice(): Boolean {
    val pm = packageManager
    val uiMode = (getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
    val tv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) || uiMode == Configuration.UI_MODE_TYPE_TELEVISION
    return !tv && pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
}

/**
 * Envuelve la app en el modo táctil:
 * - deja libre el hueco de la cámara (la pantalla del móvil en horizontal lo tiene en un lateral);
 * - escala la interfaz para que el alto útil equivalga a los 540 dp de una tele. Así las pantallas, pensadas para
 *   1080p, caben enteras en el móvil sin rediseñarlas una a una (un móvil en horizontal ronda los 410 dp de alto).
 *   Solo se reduce: en una tableta con más de 540 dp de alto se queda la densidad del sistema.
 */
@Composable
fun ProvideTouchUi(enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.displayCutout),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val system = LocalDensity.current
            val heightPx = constraints.maxHeight.toFloat()
            val density = remember(heightPx, system) {
                val fitted = heightPx / TV_DESIGN_HEIGHT_DP
                if (heightPx > 0f && fitted < system.density) Density(fitted, fontScale = 1f) else system
            }
            HideSystemBarsAgain()
            CompositionLocalProvider(LocalTouchUi provides true, LocalTouchDensity provides density, LocalDensity provides density) {
                // Si el sistema saca sus barras (p.ej. con el gesto de atrás), la interfaz se aparta para que el menú de
                // arriba no quede debajo de la barra de estado. La escala se calcula con el alto completo (arriba) para
                // que no cambie el tamaño de todo mientras se ven.
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                    content()
                }
            }
        }
    }
}

/**
 * Deslizar a los lados sobre algo que en la tele cambia con ◀ ▶ (el carrusel de destacados del Inicio).
 * [onSwipe] recibe true si se desliza hacia la izquierda (= siguiente). Al deslizar no salta el toque de abrir.
 */
fun Modifier.touchSwipeHorizontal(enabled: Boolean, onSwipe: (forward: Boolean) -> Unit): Modifier = if (!enabled) this else composed {
    val latest by rememberUpdatedState(onSwipe)
    val threshold = with(LocalDensity.current) { HORIZONTAL_SWIPE_THRESHOLD.toPx() }
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var horizontal = false
            var fired = false
            do {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val dx = change.position.x - down.position.x
                val dy = change.position.y - down.position.y
                if (!horizontal && abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) horizontal = true
                if (horizontal) change.consume()
                if (horizontal && !fired && abs(dx) > threshold) {
                    fired = true
                    latest(dx < 0)
                }
            } while (change.pressed)
        }
    }
}

private val HORIZONTAL_SWIPE_THRESHOLD = 48.dp

/**
 * Fila de [stars] estrellas que en la tele se cambia con ◀ ▶: se elige tocando o deslizando el dedo por ella. Solo
 * elige; guardar es siempre otro toque, para que un roce no mande una nota a Trakt.
 */
fun Modifier.touchStars(stars: Int, enabled: Boolean = true, onPick: (Int) -> Unit): Modifier =
    if (!TouchMode.enabled || !enabled) this else composed {
        val latest by rememberUpdatedState(onPick)
        pointerInput(stars) {
            awaitEachGesture {
                fun starAt(x: Float) = (x / size.width * stars).toInt().coerceIn(0, stars - 1) + 1
                val down = awaitFirstDown()
                down.consume()
                latest(starAt(down.position.x))
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                    latest(starAt(change.position.x))
                }
            }
        }.padding(vertical = STARS_TOUCH_PADDING)
    }

/** Las estrellas son bajas para un dedo: zona de toque de más, por arriba y por abajo. */
private val STARS_TOUCH_PADDING = 10.dp

/**
 * Catálogo infinito: en la tele la tanda siguiente se pide cuando el FOCO se acerca al final de la fila; con el dedo el
 * foco no se mueve, así que se mira hasta dónde se ha deslizado. Una fila que no se ha tocado no pide nada, salvo que
 * quepa entera en la pantalla: ahí no hay nada que deslizar y se quedaría corta para siempre.
 */
@Composable
fun LazyListState.touchNearEnd(enabled: Boolean, margin: Int, onNearEnd: () -> Unit): LazyListState {
    if (!enabled || !LocalTouchUi.current) return this
    val latest by rememberUpdatedState(onNearEnd)
    LaunchedEffect(this, margin) {
        snapshotFlow {
            val moved = firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0
            val fits = !canScrollForward && !canScrollBackward
            Triple(layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1, layoutInfo.totalItemsCount, moved || fits)
        }.collect { (last, total, ready) -> if (ready && total > 0 && last >= total - margin) latest() }
    }
    return this
}

/**
 * Opciones que en la tele bajan a otra parte de la página moviendo el foco («Más episodios», «Similares»): con el dedo
 * no hay foco y no hacían nada, así que se mueve la página hasta el hueco que lleva [target].
 */
class TouchJump internal constructor(private val height: Float) {
    internal val requester = BringIntoViewRequester()

    suspend fun go() {
        if (TouchMode.enabled) requester.bringIntoView(Rect(0f, 0f, 1f, height))
    }
}

/** [height]: lo que tiene que quedar a la vista por debajo del hueco. */
@Composable
fun rememberTouchJump(height: Dp): TouchJump {
    val px = with(LocalDensity.current) { height.toPx() }
    return remember(px) { TouchJump(px) }
}

fun Modifier.touchJumpTarget(jump: TouchJump): Modifier = if (TouchMode.enabled) bringIntoViewRequester(jump.requester) else this

/** Historias («Tu año»): tocar a la izquierda = ◀, a la derecha = ▶ y en el centro = OK, como las del móvil. */
fun Modifier.touchStories(onKey: (Key) -> Unit): Modifier = if (!TouchMode.enabled) this else composed {
    val latest by rememberUpdatedState(onKey)
    pointerInput(Unit) {
        detectTapGestures { at ->
            latest(
                when {
                    at.x < size.width / 3f -> Key.DirectionLeft
                    at.x > size.width * 2 / 3f -> Key.DirectionRight
                    else -> Key.DirectionCenter
                },
            )
        }
    }
}

/** Tiempo que se dejan ver las barras del sistema antes de volver a esconderlas. */
private const val SYSTEM_BARS_VISIBLE_MS = 2_000L

/**
 * HyperOS deja la barra de estado puesta tras el gesto de atrás aunque la ventana pida pantalla completa: se vuelve a
 * esconder sola a los [SYSTEM_BARS_VISIBLE_MS].
 */
@Composable
private fun HideSystemBarsAgain() {
    val view = LocalView.current
    val barsVisible = WindowInsets.systemBars.getTop(LocalDensity.current) > 0 ||
        WindowInsets.systemBars.getBottom(LocalDensity.current) > 0
    LaunchedEffect(barsVisible) {
        if (!barsVisible) return@LaunchedEffect
        delay(SYSTEM_BARS_VISIBLE_MS)
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
