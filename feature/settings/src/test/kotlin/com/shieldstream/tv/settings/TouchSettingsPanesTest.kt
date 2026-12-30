package com.shieldstream.tv.settings

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.shieldstream.tv.ui.component.SidePanel
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.shieldstream.tv.domain.ApiService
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

/** Fork táctil: en Ajustes la sección y la explicación van con el foco, que con el dedo no existe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchSettingsPanesTest {
    private val composeRule = createComposeRule()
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
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private lateinit var previousLanguage: AppLanguage

    @Before
    fun setUp() {
        previousLanguage = Lang.current
        Lang.current = AppLanguage.EN
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        TouchMode.enabled = true
    }

    @After
    fun tearDown() {
        Lang.current = previousLanguage
        TouchMode.enabled = false
    }

    private var exits = 0
    private var covered by mutableStateOf(false)
    private val toggled = mutableListOf<String>()

    private fun section(name: String) = SettingsSection(
        title = name,
        entries = listOf(SettingsEntry("g", "$name group", null)) + (1..3).map { i ->
            SettingsEntry("$i", null) {
                SwitchSetting("$name $i", help = "Help for $name $i", checked = false, onChange = { toggled += "$name $i" })
            }
        },
    )

    private fun show() {
        composeRule.setContent {
            CompositionLocalProvider(LocalInputModeManager provides touchInput) {
                Box(Modifier.size(960.dp, 540.dp).testTag("root")) {
                    SettingsPanes(listOf(section("Alpha"), section("Beta")), covered = covered, onBack = { exits++ })
                }
            }
        }
        settle()
    }

    private fun settle() {
        composeRule.runOnUiThread { Snapshot.sendApplyNotifications() }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
    }

    @Test
    fun `tocar una seccion la abre y tocar un ajuste lo cambia y lo explica`() {
        show()
        composeRule.onNodeWithText("Beta").performClick()
        settle()
        composeRule.onNodeWithText("Beta 2").performClick()
        settle()
        assertEquals(listOf("Beta 2"), toggled)
        composeRule.onNodeWithText("Help for Beta 2").assertIsDisplayed()
        assertEquals(0, exits)
    }

    @Test
    fun `un panel lateral se cierra tocando fuera, no dentro`() {
        var closed = 0
        composeRule.setContent { SidePanel(title = "Panel", onClose = { closed++ }) { Text("Dentro") } }
        settle()
        composeRule.onNodeWithText("Panel").performTouchInput { click() }
        settle()
        assertEquals(0, closed)
        composeRule.onNodeWithText("Panel").performTouchInput { click(Offset(-200f, 100f)) }
        settle()
        assertEquals(1, closed)
    }
}

/** Robolectric arranca como con mando, y así lo pulsable coge el foco; en un móvil el modo es siempre táctil. */
private val touchInput = object : InputModeManager {
    override val inputMode = InputMode.Touch
    override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Touch
}
