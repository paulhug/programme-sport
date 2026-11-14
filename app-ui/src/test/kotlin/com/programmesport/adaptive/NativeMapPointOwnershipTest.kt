package com.programmesport.adaptive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.programmesport.GeoPoint
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="fr-rFR-w360dp-h740dp", application=TestSportApplication::class)
class NativeMapPointOwnershipTest {
    @get:Rule val compose=createComposeRule()
    @Test fun aPreviewSurvivesCallbackRecompositionButNotAnotherTargetOwnerRemovalOrPause() {
        var target by mutableStateOf("arrival")
        var epoch by mutableIntStateOf(0)
        var enabled by mutableStateOf(true)
        var calls=0;var receivedEpoch=-1
        val owner=object:LifecycleOwner {
            val registry=LifecycleRegistry.createUnsafe(this)
            override val lifecycle:Lifecycle get()=registry
        }
        compose.runOnIdle { owner.registry.currentState=Lifecycle.State.RESUMED }
        compose.setContent { MaterialTheme {
            val currentEpoch=epoch
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NativeRouteMap(GeoPoint(45.0,6.0),null,null,false,
                    onPick=if(enabled) { _ -> calls++;receivedEpoch=currentEpoch } else null,
                    pickTarget=target,bare=true,modifier=Modifier.fillMaxSize())
            }
        } }
        fun preview() {
            compose.onNodeWithTag("map-gestures").performTouchInput { click(center) }
            compose.onNodeWithText("Confirmer").performScrollTo().assertIsDisplayed()
            assertEquals(0,calls)
        }
        preview()
        compose.runOnIdle { epoch++ }
        compose.onNodeWithText("Confirmer").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1,calls);assertEquals(1,receivedEpoch);calls=0 }
        preview();compose.runOnIdle { target="other-arrival" }
        compose.onNodeWithText("Confirmer").assertDoesNotExist();assertEquals(0,calls)
        preview();compose.runOnIdle { enabled=false }
        compose.onNodeWithText("Confirmer").assertDoesNotExist();assertEquals(0,calls)
        compose.runOnIdle { enabled=true }
        preview();compose.runOnIdle { owner.registry.currentState=Lifecycle.State.CREATED }
        compose.onNodeWithText("Confirmer").assertDoesNotExist();assertEquals(0,calls)
    }
}
