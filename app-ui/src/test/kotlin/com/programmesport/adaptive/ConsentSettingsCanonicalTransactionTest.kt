package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Real canonical transaction; no provider, key or new permission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class ConsentSettingsCanonicalTransactionTest {
    private fun db()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
    @Test fun staleHeadMayOnlyRevokeLocalAiWithEveryOtherLatestFieldPreserved()=runBlocking {
        val db=db();val repo=Repository(db)
        try {
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=true,assistantHealthAccess=true)))
            val old=Snapshot(repo.current(),true).consentSettingsHead()
            repo.updateSettings {it.copy(assistantHealthAccess=false,theme="dark",coachMaxMinutes=30)}
            val current=Snapshot(repo.current(),true).settings
            assertTrue(repo.updateSettingsIfCurrent(old) {it.copy(localAssistantEnabled=false)})
            assertEquals(current.copy(localAssistantEnabled=false),Snapshot(repo.current(),true).settings)
            val head=Snapshot(repo.current(),true).consentSettingsHead()
            assertFalse(repo.updateSettingsIfCurrent(old) {it.copy(localAssistantEnabled=true)})
            assertFalse(repo.updateSettingsIfCurrent(old) {it.copy(assistantHealthAccess=true)})
            assertFalse(repo.updateSettingsIfCurrent(old) {it.copy(localAssistantEnabled=false,theme="light")})
            assertEquals(head,Snapshot(repo.current(),true).consentSettingsHead())
            assertTrue(repo.updateSettingsIfCurrent(head) {it.copy(localAssistantEnabled=true)})
        } finally {db.close()}
    }
    @Test fun sourceReplacementAfterAppendRollsBackTheSettingsHeadAndPayload()=runBlocking {
        val db=db();val repo=Repository(db)
        try {
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val before=Snapshot(repo.current(),true);var checks=0
            assertThrows(IllegalStateException::class.java) {runBlocking {
                repo.updateSettingsIfCurrent(before.consentSettingsHead(),verifySource={++checks==1}) {it.copy(assistantHealthAccess=true)}
            }}
            val after=Snapshot(repo.current(),true)
            assertEquals(before.consentSettingsHead(),after.consentSettingsHead())
            assertEquals(before.settings,after.settings)
            assertEquals(2,checks)
            assertFalse(repo.updateSettingsIfCurrent(after.consentSettingsHead(),verifySource={false}) {error("Retired source must not be transformed")})
        } finally {db.close()}
    }
    @Test fun queuedGrantCannotCrossTheCanonicalHeadWhileWaitingForTheRepositoryMutex()=runBlocking {
        val db=db();val repo=Repository(db)
        try {
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val retired=Snapshot(repo.current(),true).consentSettingsHead()
            repo.updateSettings {it.copy(theme="dark")}
            val gate=ReflectionHelpers.getField<Mutex>(repo,"mutex")
            gate.lock()
            val pending=async(start=CoroutineStart.UNDISPATCHED) {repo.updateSettingsIfCurrent(retired) {it.copy(assistantHealthAccess=true)}}
            assertFalse(pending.isCompleted)
            gate.unlock()
            assertFalse(withTimeout(10_000) {pending.await()})
            assertFalse(Snapshot(repo.current(),true).settings.assistantHealthAccess)
            assertEquals("dark",Snapshot(repo.current(),true).settings.theme)
        } finally {db.close()}
    }
}
