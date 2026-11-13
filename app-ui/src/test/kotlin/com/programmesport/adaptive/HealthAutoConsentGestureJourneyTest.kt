package com.programmesport.adaptive

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthAutoConsentGestureJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val access=HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT),true,false)
    private fun click()=requireNotNull(compose.onNodeWithTag("auto-enabled").fetchSemanticsNode().config[SemanticsActions.OnClick].action)

    @Test fun changingTheSourceOwnerWithTheSameGenerationDoesNotLetAnOldSwitchEnableIt() {
        var state by mutableStateOf(HealthAutoState())
        var owner by mutableStateOf(Any())
        var saves=0
        compose.setContent {MaterialTheme {HealthAutoContent(state,access,null,{},save={config->
            saves++;state=state.copy(generation="SYNTHETIC-saved-$saves",config=config)
        },authorizeBackground={},synchronize={},currentGeneration={state.generation},sourceOwner=owner)}}
        val old=click()
        compose.runOnIdle {owner=Any()}
        compose.runOnIdle {old();assertEquals(0,saves);assertFalse(state.config.enabled)}
        compose.onNodeWithTag("auto-enabled").assertIsOff().performClick()
        compose.runOnIdle {assertEquals(1,saves);assertTrue(state.config.enabled)}
    }
    @Test fun pauseWithoutStopCannotMutateTheDraftOrReenableAutoSyncThroughAnOldSwitch() {
        var state by mutableStateOf(HealthAutoState());var saves=0
        compose.setContent {MaterialTheme {HealthAutoContent(state,access,null,{},save={config->
            saves++;state=state.copy(generation="SYNTHETIC-saved-$saves",config=config)
        },authorizeBackground={},synchronize={},currentGeneration={state.generation})}}
        val old=click()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {old();assertEquals(0,saves);assertFalse(state.config.enabled)}
        compose.onNodeWithTag("auto-enabled").assertIsOff().performClick()
        compose.runOnIdle {assertEquals(1,saves);assertTrue(state.config.enabled)}
    }
    @Test fun configurationQueuedBehindEditsCannotReenableARetiredGeneration()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(context,Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        val db=Room.inMemoryDatabaseBuilder(context,LocalDatabase::class.java).build()
        val gateway=object:HealthGateway {
            override suspend fun access()=this@HealthAutoConsentGestureJourneyTest.access
            override suspend fun changesToken(category:HealthCategory)=error("No provider read is permitted")
            override suspend fun read(categories:Set<HealthCategory>,window:HealthWindow):HealthReadResult=error("No provider read is permitted")
            override suspend fun disconnect()=Unit
        }
        val store=object:HealthSyncStore {
            override suspend fun load()=HealthSyncCheckpoint("SYNTHETIC",HealthSyncState())
            override suspend fun save(expectedRevision:String,state:HealthSyncState):HealthSyncCheckpoint=error("No publication is permitted")
            override suspend fun clear()=Unit
        }
        val controller=HealthAutoController(context,gateway,Repository(db),store,Mutex())
        try {
            val old=controller.preferences.load()
            val edits=ReflectionHelpers.getField<Mutex>(controller,"edits")
            edits.lock()
            val pending=launch(start=CoroutineStart.UNDISPATCHED) {controller.configure(old.config.copy(enabled=true),old.generation)}
            val retired=old.copy(generation="SYNTHETIC-retired",config=old.config.copy(enabled=false))
            assertTrue(controller.preferences.save(old.generation,retired))
            edits.unlock();withTimeout(10_000) {pending.join()}
            assertEquals(retired,controller.preferences.load())
            controller.configure(retired.config.copy(enabled=true),retired.generation)
            assertTrue(controller.preferences.load().config.enabled)
            assertNotEquals(retired.generation,controller.preferences.load().generation)
        } finally {controller.onHidden();controller.disable();db.close()}
    }
}
