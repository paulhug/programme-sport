package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld

/** Same production worker/Job; the scoped port allows a test to hold that actual UI boundary. */
internal val LocalBodySceneReader=staticCompositionLocalOf<suspend (SelfWorld,BodyLayer,BodyWindow,Boolean)->BodyLayerScene> {
    ::readBodyScene
}

/** An already decoded journal's record count is known independently from anatomical inference.
 * This is not a window total, completion count, observation/health value or fatigue measure. */
@Composable internal fun BodyKnownFacts2027(world:SelfWorld,color:Color=Color.Unspecified) {
    val count=world.sessions.size
    Text(if(count==1)"Journal disponible · 1 séance enregistrée" else "Journal disponible · $count séances enregistrées",
        color=color,modifier=Modifier.testTag("body-known-facts"))
}
