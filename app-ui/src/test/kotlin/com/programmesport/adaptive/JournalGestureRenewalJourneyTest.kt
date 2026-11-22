package com.programmesport.adaptive

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Independent Compose roots share a real authority/lifecycle, never a mutable old callback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class JournalGestureRenewalJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val serial=AtomicLong(1)
    private val locked=AtomicBoolean(false)
    private val accepted=AtomicInteger()
    private val callback=AtomicReference<()->Unit>()
    private val renderedLease=AtomicReference<JournalGestureAuthority.Lease?>()
    private val authority by lazy {JournalGestureAuthority({serial.get()},{!locked.get() &&
        compose.activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)})}
    private var sibling:ComposeView?=null
    private fun content() {
        compose.setContent {CompositionLocalProvider(LocalJournalGestureAuthority provides authority) {
            val lease=journalGestureLease()
            val click:()->Unit={if(authority.accepts(lease))accepted.incrementAndGet();Unit}
            SideEffect {callback.set(click);renderedLease.set(lease)}
            TextButton(click,enabled=lease!=null,modifier=Modifier.testTag("persistent-gesture")) {Text("Confirmer")}
        }}
        compose.waitUntil(5_000) {renderedLease.get()!=null}
    }
    private fun addSibling() {
        val ready=AtomicBoolean()
        compose.runOnIdle {
            val leaf=ComposeView(compose.activity)
            leaf.setContent {CompositionLocalProvider(LocalJournalGestureAuthority provides authority) {
                journalGestureLease()
                SideEffect {ready.set(true)}
            }}
            (compose.activity.window.decorView as ViewGroup).addView(leaf,ViewGroup.LayoutParams(1,1))
            sibling=leaf
        }
        compose.waitUntil(5_000) {ready.get()}
    }
    private fun removeSibling()=compose.runOnIdle {
        sibling?.let {leaf->leaf.disposeComposition();(leaf.parent as? ViewGroup)?.removeView(leaf)}
        sibling=null
    }
    @After fun cleanup() {if(sibling!=null)removeSibling()}

    @Test fun disposingAnotherComposeRootRetiresItsOldPeersAndRenewsTheStillResumedRoot() {
        content();addSibling()
        val old=callback.get();val oldLease=requireNotNull(renderedLease.get());val before=serial.get()
        removeSibling()
        compose.runOnIdle {old();assertFalse(authority.accepts(oldLease));assertEquals(before,serial.get())}
        assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsEnabled().performClick()
        assertEquals(1,accepted.get())
        compose.runOnIdle {old()};assertEquals(1,accepted.get())
        assertTrue(authority.accepts(renderedLease.get()))
    }

    @Test fun authorityInvalidationAlonePublishesANewEpochWithoutAnUnrelatedStateWrite() {
        content();val old=callback.get();val previous=requireNotNull(renderedLease.get())
        compose.runOnIdle {authority.invalidate()}
        compose.runOnIdle {old()};assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsEnabled().performClick()
        assertEquals(1,accepted.get())
        assertTrue(requireNotNull(renderedLease.get()).lifecycleEpoch>previous.lifecycleEpoch)
        assertEquals(requireNotNull(renderedLease.get()).lifecycleEpoch,authority.revision.value)
    }

    @Test fun aPauseWithoutStopFollowedByResumeRenewsEvenWhenTheVisibleStateConflates() {
        content();addSibling();val old=callback.get();val before=serial.get()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {old();assertEquals(before,serial.get())}
        assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsEnabled().performClick()
        assertEquals(1,accepted.get())
    }

    @Test fun lockUnlockAbaDuringPauseNeverRevivesTheCapturedCallbackButAllowsANewGesture() {
        content();val old=callback.get()
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            locked.set(true);serial.incrementAndGet();old()
            locked.set(false);serial.incrementAndGet();old()
        }
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.runOnIdle {old()};assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsEnabled().performClick()
        assertEquals(1,accepted.get());assertEquals(3L,serial.get())
    }

    @Test fun closingTheAuthorityNotifiesTheHostAndNeverOffersAFreshLease() {
        content();val old=callback.get()
        compose.runOnIdle {authority.close()}
        compose.runOnIdle {old()};assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsNotEnabled()
        assertNull(renderedLease.get());assertNull(authority.capture())
    }
    @Test fun concurrentInvalidationsPublishTheLatestEpochAndLeaveAFreshVisibleGestureUsable() {
        content();val old=callback.get();val executor=Executors.newFixedThreadPool(4)
        try {
            val workers=(0 until 32).map {executor.submit {repeat(32) {authority.invalidate()}}}
            workers.forEach {it.get(5,TimeUnit.SECONDS)}
        } finally {executor.shutdownNow()}
        compose.waitUntil(5_000) {renderedLease.get()?.lifecycleEpoch==1024L}
        assertEquals(1024L,authority.revision.value)
        compose.runOnIdle {old()};assertEquals(0,accepted.get())
        compose.onNodeWithTag("persistent-gesture").assertIsEnabled().performClick()
        assertEquals(1,accepted.get())
    }

}
