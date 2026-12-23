package com.shieldstream.tv.home

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

/** Fork táctil: las filas del Inicio con el dedo (catálogo infinito y volver a la portada tirando hacia abajo). */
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
    private var exits = 0

    private fun show(touch: Boolean) {
        TouchMode.enabled = touch
        compose.setContent {
            CompositionLocalProvider(LocalTouchUi provides touch) {
                RowsBrowser(
                    rows = listOf(row), onItemClick = {}, onRemoveContinue = {}, onRemoveMyList = {},
                    onExitTop = { exits++ }, onBack = {},
                    onNearEnd = { asked += it },
                )
            }
        }
        compose.waitForIdle()
    }

    /** La fila está bajo la cabecera (236 dp). */
    private fun swipeRowLeft() {
        compose.onRoot().performTouchInput { swipe(Offset(900f, 380f), Offset(60f, 380f), durationMillis = 120) }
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
        compose.runOnIdle { row = row.copy(items = items(1..8)) } // 1172 dp de fila en 960 dp de pantalla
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
    fun `tirar hacia abajo con las filas arriba vuelve a la portada`() {
        show(touch = true)
        compose.onRoot().performTouchInput { swipe(Offset(480f, 260f), Offset(480f, 520f), durationMillis = 400) }
        compose.waitForIdle()
        assertTrue(exits >= 1)
    }
}
