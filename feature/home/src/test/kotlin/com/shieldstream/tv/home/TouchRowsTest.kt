package com.shieldstream.tv.home

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.ui.touch.LocalTouchUi
import com.shieldstream.tv.ui.touch.TouchMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Fork táctil: el Inicio con el dedo (catálogo infinito, volver de una ficha donde se estaba y Atrás). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchRowsTest {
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

    @After
    fun tearDown() {
        TouchMode.enabled = false
    }

    private fun items(range: IntRange) = range.map {
        CatalogItem("$it", null, MediaType.MOVIE, "Peli $it", "", null, null, 2026, null)
    }

    private var row by mutableStateOf(CatalogRow("popular", "Populares", items(1..30), endless = true))
    private val asked = mutableListOf<String>()
    private var shown by mutableStateOf(true)
    private var outside = 0

    private fun show(touch: Boolean, rows: () -> List<CatalogRow> = { listOf(row) }, top: HomeTop? = null) {
        TouchMode.enabled = touch
        compose.setContent {
            CompositionLocalProvider(LocalTouchUi provides touch, LocalInputModeManager provides if (touch) touchInput else LocalInputModeManager.current) {
                BackHandler { outside++ } // Lo que en la app es MainScreen: preguntar si se sale.
                val holder = rememberSaveableStateHolder()
                if (shown) {
                    holder.SaveableStateProvider("home") {
                        HomePage(rows = rows(), onItemClick = {}, onBack = {}, onNearEnd = { asked += it }, top = top)
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private val home = HomeTop(
        featured = emptyList(), categories = emptyList(), trailersEnabled = false, onPlay = {}, onOpenCategory = {},
        onSurprise = {}, onPlaySomething = {}, onWhatToWatch = {}, year = null, onYear = {}, topBar = {}, focusTopBar = {},
        preferTopBarFocus = false, onTopBarFocusConsumed = {},
    )

    private fun many() = List(8) { r -> CatalogRow("r$r", "Fila $r", items(1..6)) }

    /** Las carátulas de la primera fila empiezan a 164 dp del borde de abajo. */
    private fun swipeRowLeft() {
        compose.onRoot().performTouchInput { swipe(Offset(900f, 420f), Offset(60f, 420f), durationMillis = 120) }
        compose.waitForIdle()
    }

    private fun swipePageUp() {
        compose.onRoot().performTouchInput { swipe(Offset(480f, 500f), Offset(480f, 60f), durationMillis = 300) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `al deslizar hasta el final de la fila se pide la tanda siguiente`() {
        show(touch = true)
        assertTrue("sin tocar nada no se pide: $asked", asked.isEmpty())
        repeat(8) { swipeRowLeft() }
        assertTrue(asked.isNotEmpty())
        assertTrue(asked.all { it == "popular" })
        // Al llegar más títulos no se vuelve a pedir hasta acercarse otra vez al final.
        compose.runOnIdle { row = row.copy(items = items(1..90)) }
        compose.waitForIdle()
        val before = asked.size
        repeat(12) { swipeRowLeft() }
        assertTrue(asked.size > before)
    }

    @Test
    fun `una fila corta tambien crece, quepa entera o casi`() {
        row = row.copy(items = items(1..5))
        show(touch = true)
        assertTrue("cabe entera y no pidió", asked.isNotEmpty())
        asked.clear()
        compose.runOnIdle { row = row.copy(items = items(1..8)) } // 1274 dp de fila en 960 dp de pantalla
        compose.waitForIdle()
        swipeRowLeft()
        assertTrue("fila de 8: $asked", asked.isNotEmpty())
    }

    @Test
    fun `en la tele deslizar no pide nada, va por el foco como siempre`() {
        show(touch = false)
        val before = asked.size
        repeat(8) { swipeRowLeft() }
        assertEquals(before, asked.size)
    }

    @Test
    fun `al volver de una ficha la pagina sigue donde estaba`() {
        val rows = many()
        show(touch = true, rows = { rows }, top = home)
        swipePageUp()
        compose.onNodeWithText("Fila 0").assertIsNotDisplayed()
        val before = compose.onNodeWithText("Fila 3").fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle { shown = false }
        compose.waitForIdle()
        compose.runOnIdle { shown = true }
        compose.waitForIdle()
        assertEquals(before, compose.onNodeWithText("Fila 3").fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    @Test
    fun `atras sube al principio y, arriba del todo, lo atiende la app`() {
        val rows = many()
        show(touch = true, rows = { rows }, top = home)
        swipePageUp()
        back()
        assertEquals(0, outside)
        compose.onNodeWithText("Fila 0").assertIsDisplayed()
        back()
        assertEquals(1, outside)
    }

    @Test
    fun `una fila nueva por delante se ve`() {
        var rows by mutableStateOf(many())
        show(touch = true, rows = { rows })
        compose.runOnIdle { rows = listOf(CatalogRow("nueva", "Seguir viendo", items(1..6))) + rows }
        compose.waitForIdle()
        compose.onRoot().performTouchInput { swipe(Offset(480f, 200f), Offset(480f, 520f), durationMillis = 300) }
        compose.waitForIdle()
        compose.onNodeWithText("Seguir viendo").assertIsDisplayed()
    }
}

/** Robolectric arranca como con mando, y así lo pulsable coge el foco; en un móvil el modo es siempre táctil. */
private val touchInput = object : InputModeManager {
    override val inputMode = InputMode.Touch
    override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Touch
}
