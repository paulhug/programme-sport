package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class OutdoorFundLargeTextTest {
    @get:Rule val compose=createComposeRule()
    @Test fun revalidationAndMissingImageStayExplicitInBothThemesAtTwoHundredPercent() {
        var dark by mutableStateOf(false)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme(colorScheme=if(dark)darkColorScheme() else lightColorScheme()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        MapFundInformation("SYNTHETIC",true,MapLoadSnapshot(revalidated=1))
                    }
                }
            }
        }
        for (theme in listOf(false,true)) {
            compose.runOnIdle {dark=theme}
            compose.onNodeWithText("Les demandes sont ordonnancées par MapLibre. Transport peut inclure son attente et le réseau. Préparation est mesurée avant cet appel ; la file de MapLibre n’est pas isolée.")
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Une réponse 304 confirme une revalidation ; elle ne contient pas d'image et ne prouve pas son affichage.")
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Aucune tuile géographique reçue. Le fond neutre n’est pas une carte chargée.")
                .performScrollTo().assertIsDisplayed()
        }
    }
}
