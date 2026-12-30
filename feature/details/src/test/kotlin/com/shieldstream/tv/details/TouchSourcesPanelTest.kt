package com.shieldstream.tv.details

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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.shieldstream.tv.model.AppLanguage
import com.shieldstream.tv.model.CatalogDetails
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.HdrType
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.Quality
import com.shieldstream.tv.model.StreamSource
import com.shieldstream.tv.ui.touch.TouchMode
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Fork táctil: Fuentes con el dedo (elegir buscador, poner una fuente y deslizar mientras llegan más). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchSourcesPanelTest {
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

    private var sources by mutableStateOf<SourcesState>(SourcesState.Loading)
    private var pick by mutableStateOf<StreamSource?>(null)
    private var broken by mutableStateOf(emptySet<String>())
    private val picked = mutableListOf<String>()

    private fun source(id: String, provider: String = "Torrentio", hash: String = id) = StreamSource(
        id = id,
        title = "File $id",
        infoHash = hash,
        fileIdx = null,
        magnet = "",
        quality = Quality.UHD_2160,
        hdrType = HdrType.SDR,
        sizeBytes = 0L,
        seeders = null,
        isCached = true,
        provider = provider,
    )

    private fun show() {
        val item = CatalogItem("7", "tt7", MediaType.MOVIE, "Movie", "", null, null, 2021, null)
        composeRule.setContent {
            CompositionLocalProvider(LocalInputModeManager provides touchInput) {
                Box(Modifier.size(960.dp, 540.dp)) {
                    SourcesPanel(
                        state = DetailsUiState.Content(details = CatalogDetails(item = item), sources = sources, brokenSources = broken),
                        onPick = { picked += it.id },
                        isBlocked = { false },
                        onToggleSpanishOnly = {},
                        onMarkBroken = { broken = broken + it.id },
                        autoPick = pick,
                    )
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
    fun `tocar un buscador deja solo las suyas y tocar una la pone`() {
        sources = SourcesState.Ready(listOf(source("a"), source("b", "Peerflix"), source("c", "Peerflix")))
        show()
        composeRule.onNodeWithText("Peerflix").performClick()
        settle()
        composeRule.onNodeWithText("File a").assertDoesNotExist()
        composeRule.onNodeWithText("File b").performClick()
        settle()
        assertEquals(listOf("b"), picked)
    }

    @Test
    fun `lo que llega mientras se desliza no devuelve la lista arriba`() {
        fun many(n: Int) = List(n) { source("s$it").copy(sizeBytes = (it + 1) * 1_073_741_824L) }
        sources = SourcesState.Ready(many(40), pending = setOf("Peerflix"))
        show()
        composeRule.onNodeWithText("5.0 GB").performTouchInput { swipeUp(startY = centerY, endY = centerY - 900f, durationMillis = 300) }
        settle()
        composeRule.onNodeWithText("5.0 GB").assertDoesNotExist()
        sources = SourcesState.Ready(many(45))
        settle()
        composeRule.onNodeWithText("5.0 GB").assertDoesNotExist()
    }
}

/** Robolectric arranca como con mando, y así lo pulsable coge el foco; en un móvil el modo es siempre táctil. */
private val touchInput = object : InputModeManager {
    override val inputMode = InputMode.Touch
    override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Touch
}
