package com.programmesport.adaptive

import android.content.Context
import android.util.Xml
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.xmlpull.v1.XmlPullParser

/** Cancellation + file-backed reopen and independent XML parsing; never labelled OS process death. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class PlatformDurableRecoveryTest {
    @get:org.junit.Rule val restoreOwner=RestoreBackupOwnerRule()
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun open(name:String)=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
    private fun shown(id:String,day:String="2026-10-09")=EditorialShown(id,day,EditorialSlot.DAILY,EditorialUserData.week(java.time.LocalDate.parse(day)))
    @Test fun cancelledTransactionCannotPromoteAssistantOutdoorOrEditorialFactsAfterReopen()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        try {
            val repo=Repository(db);val original=shown("synthetic-original")
            repo.recordEditorialShown(original);repo.setEditorialFavorite(original.entryId,true,original.day)
            val before=repo.backup();val entered=CompletableDeferred<Unit>()
            val task=launch(Dispatchers.Default) {db.withTransaction {
                repo.recordEditorialShown(shown("synthetic-uncommitted","2026-10-10"))
                repo.setEditorialFavorite(original.entryId,false,"2026-10-10")
                val turn=AssistantTurn("SYNTHETIC-partial","SYNTHETIC-thread",1000,"SYNTHETIC Santé question","SYNTHETIC partial chunk","fixture")
                repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),turn.at)
                val route=GpxImport.parse("""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>SYNTHETIC</name><trkseg><trkpt lat="44.66" lon="6.77"/><trkpt lat="44.67" lon="6.78"/></trkseg></trk></gpx>""".toByteArray(),1000).single()
                repo.put("route",route.id,Codec.json.encodeToString(route),1000)
                entered.complete(Unit);awaitCancellation()
            }}
            withTimeout(10000){entered.await()};task.cancelAndJoin()
            db.close();db=open(name);val fresh=Repository(db)
            assertEquals(before.entries,fresh.backup().entries)
            assertEquals(listOf(original),fresh.editorialHistory());assertEquals(1,fresh.editorialFavorites().size)
            assertTrue(fresh.conversation("SYNTHETIC-thread").isEmpty())
            assertTrue(fresh.current().none {it.kind=="route"})
            assertEquals(original,fresh.recordEditorialShown(shown("synthetic-new-cold-choice")))
        } finally {db.close();context.deleteDatabase(name)}
    }

    @Test fun encryptedJournalRestoresIntoIndependentDatabaseAndEffectiveEraseSurvivesReopen()=runBlocking {
        val a=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());val b=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val source=open(a);var target=open(b);val password="SYNTHETIC password for local test only".toCharArray()
        try {
            val repo=Repository(source);val first=shown("synthetic-quote")
            repo.recordEditorialShown(first);repo.setEditorialFavorite(first.entryId,true,first.day)
            val turn=AssistantTurn("SYNTHETIC-turn","SYNTHETIC-conversation",1000,"SYNTHETIC HEALTH INPUT","SYNTHETIC HEALTH ANSWER","fixture")
            repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),1000)
            repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn.copy(answer="SYNTHETIC revised answer")),1001)
            val backup=repo.backup();val encrypted=EncryptedBackup.encrypt(Codec.json.encodeToString(backup).toByteArray(),password)
            val empty=Repository(target).backup()
            val damaged=encrypted.copyOf().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()}
            assertThrows(Exception::class.java) {EncryptedBackup.decrypt(damaged,password)}
            assertEquals(empty.entries,Repository(target).backup().entries)
            val inspected=Journal.inspect(EncryptedBackup.decrypt(encrypted,password).toString(Charsets.UTF_8))
            assertEquals(empty.entries,Repository(target).backup().entries) // preview is not consent
            restoreOwner.attach(target)
            val receipt=Repository(target).restore(inspected)
            assertEquals(0,receipt.automaticBackup.entryCount)
            restoreOwner.assertPrivateArchive(target,receipt.automaticBackup)
            assertEquals(listOf(receipt.automaticBackup),Repository(target).automaticJournalBackups())
            target.close();target=open(b)
            val fresh=Repository(target)
            assertEquals(backup.entries,fresh.backup().entries)
            assertEquals(first,fresh.recordEditorialShown(shown("synthetic-different-after-restore")))
            assertEquals(1,fresh.editorialFavorites().size)
            fresh.deleteConversation(turn.conversation)
            assertTrue(fresh.backup().entries.none {it.kind=="assistant_turn" || it.kind=="conversation_meta"})
            // Editorial category deletion has journal tombstones; global reset is the effective purge.
            fresh.deleteCategory("editorial");assertTrue(fresh.editorialState().history.isEmpty());assertTrue(fresh.editorialFavorites().isEmpty())
            fresh.reset();target.close();target=open(b)
            assertTrue(Repository(target).backup().entries.isEmpty())
        } finally {password.fill('\u0000');source.close();target.close();context.deleteDatabase(a);context.deleteDatabase(b)}
    }

    @Test fun committedViewportXmlCanBeDecodedWithoutTheSharedPreferencesObjectCache() {
        val prefs=context.getSharedPreferences("assistant-viewport",Context.MODE_PRIVATE)
        assertTrue(prefs.edit().clear().commit())
        val marker=AssistantViewport("SYNTHETIC-anchor",23,40,false,1000)
        val store=AssistantViewportStore(context);store.save("SYNTHETIC-conversation-Santé",marker)
        assertTrue(prefs.edit().commit())
        val file=File(context.applicationInfo.dataDir,"shared_prefs/assistant-viewport.xml")
        val text=file.readText();assertFalse(text.contains("SYNTHETIC-conversation-Santé"))
        assertFalse(text.contains("SYNTHETIC HEALTH INPUT"));assertFalse(text.contains("SYNTHETIC HEALTH ANSWER"))
        val entries=mutableMapOf<String,String>()
        file.inputStream().use {input->
            val parser=Xml.newPullParser();parser.setInput(input,"UTF-8")
            while(parser.next()!=XmlPullParser.END_DOCUMENT)if(parser.eventType==XmlPullParser.START_TAG && parser.name=="string") {
                val key=parser.getAttributeValue(null,"name");entries[key]=parser.nextText()
            }
        }
        assertEquals(1,entries.size);assertTrue(entries.keys.single().matches(Regex("[a-f0-9]{64}")))
        val decoded=Codec.json.decodeFromString<AssistantViewport>(entries.values.single())
        assertEquals(marker.anchor,AssistantViewportPolicy.restore(decoded,1001)!!.anchor)
        assertNull(AssistantViewportPolicy.restore(decoded,1000+3*24*60*60*1000L))
        assertEquals(marker.anchor,decoded.historical!!.anchor)
        assertTrue(prefs.edit().putString(entries.keys.single(),"{corrupt SYNTHETIC marker").commit())
        assertNull(AssistantViewportStore(context).load("SYNTHETIC-conversation-Santé"))
        assertTrue(prefs.edit().clear().commit())
    }
}
