package com.shieldstream.tv.player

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

/** Fork táctil: el retardo del audio, que en la tele va con ◀ ▶, tiene botones en el móvil. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchOptionRowTest {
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

    private val steps = mutableListOf<Int?>()

    private fun show(touch: Boolean) = compose.setContent {
        CompositionLocalProvider(LocalTouchUi provides touch) {
            OptionRow(TrackOption("p", "Retardo", "0 ms", false, onShift = { steps += it }, onSelect = { steps += null }), onClick = { steps += null })
        }
    }

    @Test
    fun `los botones suman y restan y tocar la fila lo pone a cero`() {
        show(touch = true)
        compose.onNodeWithText("+").performClick()
        compose.onNodeWithText("−").performClick()
        compose.onNodeWithText("Retardo").performClick()
        assertEquals(listOf(1, -1, null), steps)
    }

    @Test
    fun `en la tele no hay botones`() {
        show(touch = false)
        compose.onAllNodesWithText("+").assertCountEquals(0)
    }
}
