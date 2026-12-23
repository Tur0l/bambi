package com.shieldstream.tv.details

import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.shieldstream.tv.domain.TraktRatingTarget
import com.shieldstream.tv.model.AppLanguage
import com.shieldstream.tv.model.CatalogDetails
import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.model.MediaType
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

/** Fork táctil: valorar en la ficha. Hasta la 1.0.8.3 tocar cualquier estrella mandaba a Trakt la nota que hubiera (8). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class TouchRatingDialogTest {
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
    private val saved = mutableListOf<Int?>()

    @Before
    fun setUp() {
        language = Lang.current
        Lang.current = AppLanguage.ES
    }

    @After
    fun tearDown() {
        Lang.current = language
        TouchMode.enabled = false
    }

    private fun show(touch: Boolean) {
        TouchMode.enabled = touch
        val item = CatalogItem("1", null, MediaType.MOVIE, "Dune", "", null, null, 2021, null)
        compose.setContent {
            RatingPickerDialog(
                state = DetailsUiState.Content(CatalogDetails(item = item, runtimeMinutes = null, seasons = emptyList())),
                target = TraktRatingTarget.Movie("1"),
                ratings = TraktRatingsState.Ready(),
                onSave = { saved += it },
                onRetry = {},
                onDismiss = {},
            )
        }
        compose.waitForIdle()
    }

    /** Toca la estrella [star]: están centradas, a 36 dp una de otra, justo encima del texto «8 / 10». */
    private fun tapStar(star: Int) = compose.onNodeWithText("8 / 10", useUnmergedTree = true).performTouchInput {
        click(Offset(width / 2f + (star - 5.5f) * 36f, -34f))
    }

    @Test
    fun `con el dedo se elige en las estrellas y guarda el boton Guardar`() {
        show(touch = true)
        tapStar(3)
        compose.onNodeWithText("3 / 10", useUnmergedTree = true).assertExists()
        assertTrue(saved.isEmpty())
        compose.onNodeWithText("Guardar").performClick()
        compose.waitForIdle()
        assertEquals(listOf<Int?>(3), saved)
    }

    @Test
    fun `un toque al lado de las estrellas no manda nada a Trakt`() {
        show(touch = true)
        compose.onNodeWithText("8 / 10", useUnmergedTree = true).performTouchInput { click() }
        compose.waitForIdle()
        assertTrue("guardó $saved", saved.isEmpty())
    }

    @Test
    fun `en la tele sigue igual, el OK sobre las estrellas guarda`() {
        show(touch = false)
        compose.onNodeWithText("8 / 10", useUnmergedTree = true).performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(listOf<Int?>(8), saved)
        compose.onNodeWithText("Guardar").assertDoesNotExist()
    }
}
