package com.cafesmart.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.cafesmart.app.data.session.DestinoInicial
import androidx.compose.material3.Text
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StartupScreenTest {
    @get:Rule val compose = createComposeRule()

    private val progress = SemanticsMatcher.expectValue(
        SemanticsProperties.ProgressBarRangeInfo,
        ProgressBarRangeInfo.Indeterminate,
    )

    @Test fun splashResolvesOnceAndNavigatesDirectlyWithoutLoading() {
        compose.mainClock.autoAdvance = false
        val destination = mutableStateOf<DestinoInicial?>(null)
        var resolutions = 0
        var navigations = 0
        compose.setContent {
            if (destination.value == null) {
                SplashRoute(
                    resolverDestino = { resolutions++; DestinoInicial.LOGIN },
                    onDestino = { navigations++; destination.value = it },
                    motion= true,
                )
            } else {
                Text("Destino: ${destination.value}")
            }
        }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Café Smart").assertIsDisplayed()
        compose.onNode(progress).assertDoesNotExist()
        compose.onNodeWithText("Cargando Café Smart").assertDoesNotExist()
        compose.runOnIdle { assertEquals(null, destination.value) }

        compose.mainClock.advanceTimeBy(1200)
        compose.onNodeWithText("Destino: LOGIN").assertIsDisplayed()
        compose.onNodeWithText("Café Smart").assertDoesNotExist()
        compose.onNode(progress).assertDoesNotExist()
        compose.onNodeWithText("Cargando Café Smart").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(1, resolutions)
            assertEquals(1, navigations)
        }
    }

    @Test fun loadingDisplaysCustomCopyWithIndeterminateProgress() {
        compose.setContent {
            LoadingScreen(title = "Sincronizando", message = "Consultando el inventario", motion = false)
        }
        compose.onNodeWithText("Sincronizando").assertIsDisplayed()
        compose.onNodeWithText("Consultando el inventario").assertIsDisplayed()
        compose.onNodeWithText("Cargando Café Smart").assertDoesNotExist()
        compose.onNode(progress).assertIsDisplayed()
    }

    @Test fun loadingHasExactCopyAndIndeterminateProgressWithMotionDisabled() {
        compose.setContent { LoadingScreen(motion = false) }
        compose.onNodeWithText("Cargando Café Smart").assertIsDisplayed()
        compose.onNodeWithText("Preparando tu experiencia…").assertIsDisplayed()
        compose.onNode(progress).assertIsDisplayed()
    }

    @Test fun bothScreensFitRequestedViewportsAt130PercentFontScale() {
        val viewport = mutableStateOf(320 to 580)
        val loading = mutableStateOf(false)
        compose.setContent {
            BoxWithConstraints {
                val (width, height) = viewport.value
                val density = LocalDensity.current.density
                val scale = minOf(maxWidth.value / width, maxHeight.value / height, 1f)
                CompositionLocalProvider(LocalDensity provides Density(density * scale, fontScale = 1.3f)) {
                    Box(Modifier.size(width.dp, height.dp)) {
                        if (loading.value) LoadingScreen(motion = false)
                        else StartupArtwork("Café Smart", "Compra, almacena y vende con claridad", motion = false)
                    }
                }
            }
        }
        for (size in listOf(320 to 580, 360 to 800, 390 to 844, 430 to 920)) {
            compose.runOnIdle {
                viewport.value = size
                loading.value = false
            }
            compose.onNodeWithText("Café Smart").assertIsDisplayed()
            compose.onNodeWithText("Compra, almacena y vende con claridad").assertIsDisplayed()
            compose.onNode(progress).assertDoesNotExist()

            compose.runOnIdle { loading.value = true }
            compose.onNodeWithText("Cargando Café Smart").assertIsDisplayed()
            compose.onNodeWithText("Preparando tu experiencia…").assertIsDisplayed()
            compose.onNode(progress).assertIsDisplayed()
        }
    }
    @Test fun splashWithMotionDisabledFinishesImmediately() {
        var finished = false
        compose.setContent {
            SplashScreen(onSplashFinished = { finished = true }, motion = false)
        }
        compose.onNodeWithText("Café Smart").assertIsDisplayed()
        compose.onNodeWithText("Compra, almacena y vende con claridad").assertIsDisplayed()
        compose.runOnIdle { assertEquals(true, finished) }
    }
}
