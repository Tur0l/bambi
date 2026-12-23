package com.shieldstream.tv.player

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.model.AppLanguage
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.ui.touch.TouchMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Fork táctil: puntuar y sincronizar subtítulos con el dedo, encima de los gestos del reproductor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class PlayerTouchCardsTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private val registerActivity = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<Context>()
                shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, ComponentActivity::class.java))
                base.evaluate()
            }
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(compose)

    private lateinit var language: AppLanguage
    private var rating by mutableStateOf<RatingPromptState>(RatingPromptState.Showing("Dune", value = 8))
    private val saved = mutableListOf<Int>()
    private var dismissed = 0
    private val behind = mutableListOf<String>()

    @Before
    fun setUp() {
        language = Lang.current
        Lang.current = AppLanguage.ES
        TouchMode.enabled = true
    }

    @After
    fun tearDown() {
        Lang.current = language
        TouchMode.enabled = false
    }

    private fun showRating() = compose.setContent {
        Box(Modifier.fillMaxSize()) {
            PlayerTouchGestures(
                onTap = { behind += "toque" }, onDoubleTap = { behind += "doble" }, onScrubStart = { behind += "buscar" },
                onScrub = {}, onScrubEnd = {}, onBrightness = { behind += "brillo" }, onVolume = { behind += "volumen" },
                onAdjustEnd = {}, onPinch = {},
            )
            TouchRatingCard(
                state = rating,
                onPick = { star -> (rating as? RatingPromptState.Showing)?.let { rating = it.copy(value = star) } },
                onSave = { saved += (rating as RatingPromptState.Showing).value },
                onDismiss = { dismissed++ },
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }

    private val value get() = (rating as RatingPromptState.Showing).value

    @Test
    fun `tocar una estrella elige la nota y no guarda hasta pulsar Guardar`() {
        showRating()
        compose.onNodeWithTag("rating-stars").performTouchInput { click(Offset(width * 0.25f, height / 2f)) }
        compose.runOnIdle { assertEquals(3, value) }
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Guardar 3/10").performClick()
        assertEquals(listOf(3), saved)
    }

    @Test
    fun `deslizar por las estrellas cambia la nota y no busca en el video`() {
        showRating()
        compose.onNodeWithTag("rating-stars").performTouchInput {
            swipe(Offset(width * 0.05f, height / 2f), Offset(width * 0.98f, height / 2f), durationMillis = 300)
        }
        compose.runOnIdle { assertEquals(10, value) }
        assertTrue("se coló al vídeo: $behind", behind.isEmpty())
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `Ahora no cierra sin guardar y el titulo no deja pasar el toque`() {
        showRating()
        compose.onNodeWithText("¿Qué te ha parecido Dune?").performTouchInput { click() }
        compose.onNodeWithText("Ahora no").performClick()
        compose.waitForIdle()
        assertEquals(1, dismissed)
        assertTrue(saved.isEmpty())
        assertTrue("se coló al vídeo: $behind", behind.isEmpty())
    }

    @Test
    fun `si el automatico no encuentra el ajuste lo dice en la barra`() {
        val mensaje = "No he encontrado un ajuste fiable. Prueba con los botones o con otros subtítulos."
        var notice by mutableStateOf<String?>("Subtítulos puestos; ajustando la sincronía…")
        var working by mutableStateOf(true)
        compose.setContent {
            TouchSyncControls(onShift = {}, onAuto = {}, onClose = {}, notice = notice, working = working)
        }
        compose.onNodeWithText(mensaje).assertDoesNotExist()
        compose.runOnIdle {
            working = false
            notice = "No he podido sincronizarlos solo. Si no van a tiempo: Audio y subtítulos › Sincronizar"
        }
        compose.onNodeWithText(mensaje).assertExists()
        compose.runOnIdle { notice = null } // el aviso se borra solo a los 3,5 s; el de la barra se queda
        compose.onNodeWithText(mensaje).assertExists()
        compose.onNodeWithText("+1 s").performClick()
        compose.onNodeWithText(mensaje).assertDoesNotExist()
    }

    @Test
    fun `un ajuste aproximado se avisa y se quita de un toque`() {
        val aviso = "Ajuste aproximado: puede irse un par de segundos. Afínalo con los botones o pulsa Auto en otra escena."
        var offset by mutableStateOf(0L)
        var notice by mutableStateOf<String?>(null)
        compose.setContent {
            TouchSyncControls(onShift = { offset += it }, onAuto = {}, onClose = {}, notice = notice, offsetMs = offset)
        }
        compose.onNodeWithText("Quitar ajuste").assertDoesNotExist()
        compose.runOnIdle { offset = 46_900L; notice = aviso }
        compose.onNodeWithText(aviso).assertExists()
        compose.onNodeWithText("+1 s").performClick()
        compose.onNodeWithText(aviso).assertExists()
        compose.onNodeWithText("Quitar ajuste").performClick()
        compose.runOnIdle { assertEquals(0L, offset) }
        compose.onNodeWithText(aviso).assertDoesNotExist()
    }

    @Test
    fun `con la sincronia automatica apagada en Ajustes no sale el boton Auto`() {
        compose.setContent { TouchSyncControls(onShift = {}, onAuto = null, onClose = {}) }
        compose.onNodeWithText("Auto").assertDoesNotExist()
        compose.onNodeWithText("+1 s").assertExists()
    }

    @Test
    fun `los botones de sincronizar mueven lo mismo que el mando`() {
        val shifts = mutableListOf<Long>()
        var auto = 0
        var closed = 0
        compose.setContent { TouchSyncControls(onShift = { shifts += it }, onAuto = { auto++ }, onClose = { closed++ }) }
        listOf("−1 s", "−50 ms", "+50 ms", "+1 s", "Auto", "Cerrar").forEach { compose.onNodeWithText(it).performClick() }
        compose.waitForIdle()
        assertEquals(listOf(-1_000L, -50L, 50L, 1_000L), shifts)
        assertEquals(1, auto)
        assertEquals(1, closed)
    }
}
