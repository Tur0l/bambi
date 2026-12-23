package com.shieldstream.tv.settings

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.ui.touch.LocalTouchUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Fork táctil: ordenar las filas de Inicio, que en la tele va con ◀ ▶, tiene botones en el móvil. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchHomeRowsTest {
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

    private val done = mutableListOf<String>()

    private fun show(touch: Boolean) = compose.setContent {
        CompositionLocalProvider(LocalTouchUi provides touch) {
            HomeRowItem(HomeRowSetting("a", "Mi lista", hidden = false), onToggle = { done += "ver" }, onMove = { done += "mover $it" })
        }
    }

    @Test
    fun `las flechas mueven la fila y tocar el nombre la oculta`() {
        show(touch = true)
        compose.onNodeWithText("▲").performClick()
        compose.onNodeWithText("▼").performClick()
        compose.onNodeWithText("Mi lista").performClick()
        assertEquals(listOf("mover -1", "mover 1", "ver"), done)
    }

    @Test
    fun `en la tele no hay flechas`() {
        show(touch = false)
        compose.onAllNodesWithText("▲").assertCountEquals(0)
    }
}
