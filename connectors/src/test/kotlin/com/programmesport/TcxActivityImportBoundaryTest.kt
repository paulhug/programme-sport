package com.programmesport

import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

/** Synthetic file contents only. Connector suite is written for CI, not run locally. */
class TcxActivityImportBoundaryTest {
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private fun activity(lap:String="<Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap>",
        id:String="2026-11-12T10:00:00Z",sport:String="Running")=
        "<Activity Sport=\"$sport\"><Id>$id</Id>$lap</Activity>"
    private fun document(body:String=activity(),encoding:String?=null):ByteArray {
        val declaration=encoding?.let {"<?xml version=\"1.0\" encoding=\"$it\"?>"}.orEmpty()
        return (declaration+"<TrainingCenterDatabase xmlns=\"http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2\"><Activities>$body</Activities></TrainingCenterDatabase>").toByteArray(Charsets.UTF_8)
    }
    private fun refusal(bytes:ByteArray,code:TcxActivityImportCode):TcxActivityImportFailure {
        val error=assertThrows(TcxActivityImportFailure::class.java) {TcxActivityImport.parse(bytes,now)}
        assertEquals(code,error.code);assertEquals("TCX_${code.name}",error.message);assertNull(error.cause)
        return error
    }

    @Test fun validatedUtf8CharactersAreNotReinterpretedFromXmlEncodingDeclaration() {
        val sport="Marche d’été à vélo"
        for(declaration in listOf(null,"UTF-8","ISO-8859-1")) {
            val parsed=TcxActivityImport.parse(document(activity(sport=sport),declaration),now).single()
            assertEquals("Sport déclaré dans le fichier : $sport. Coordonnées et flux de capteurs non importés.",parsed.activity.notes)
            assertEquals(2000.0,parsed.activity.distanceM!!,0.0);assertEquals(600L,parsed.activity.duration)
        }
    }

    @Test fun nestedDistanceCannotSilentlyDiscardPrefixAndPublishSuffixAsComplete() {
        for(child in listOf("<Ignored/>","<e:Ignored xmlns:e=\"urn:synthetic\"/>")) {
            refusal(document(activity("<Lap><DistanceMeters>900${child}2000</DistanceMeters><TotalTimeSeconds>600</TotalTimeSeconds></Lap>")),TcxActivityImportCode.XML)
        }
    }

    @Test fun nestedDurationCannotSilentlyBecomeACompleteShorterActivity() {
        refusal(document(activity("<Lap><TotalTimeSeconds>900<Extension/>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap>")),TcxActivityImportCode.XML)
    }

    @Test fun nestedDateCannotReplaceAnInvalidPrefixWithAValidSuffix() {
        refusal(document(activity(id="not-a-date<Extension/>2026-11-12T10:00:00Z")),TcxActivityImportCode.XML)
    }

    @Test fun invalidNumericDiagnosticsNeverContainImportedPrivateTextOrCause() {
        val secret="private-note_token_password_/private/path"
        for((tag,code) in listOf("DistanceMeters" to TcxActivityImportCode.DISTANCE,"TotalTimeSeconds" to TcxActivityImportCode.DURATION)) {
            val error=refusal(document(activity("<Lap><$tag>$secret</$tag></Lap>")),code)
            assertFalse(error.toString().contains(secret));assertFalse(error.stackTraceToString().contains(secret))
        }
    }

    @Test fun invalidDateAndMalformedXmlDiagnosticsNeverExposeFileContents() {
        val secret="private-record-token"
        refusal(document(activity(id=secret)),TcxActivityImportCode.TIME)
        val malformed=document().decodeToString().replace("</Activities>","<$secret></Activities>").toByteArray()
        val error=refusal(malformed,TcxActivityImportCode.XML)
        assertFalse(error.stackTraceToString().contains(secret))
    }

    @Test fun cancellationBeforeDecodePreservesTheOriginalCancellationInstance() {
        val cancelled=CancellationException("synthetic-owner-retired")
        val error=assertThrows(CancellationException::class.java) {
            TcxActivityImport.parse(byteArrayOf(0xc3.toByte(),0x28),now) {throw cancelled}
        }
        assertSame(cancelled,error)
    }

    @Test fun cancellationDuringDenseSensorTraversalNeverReturnsPartOfTheFile() {
        val track="<Track>"+"<Trackpoint><Time>2026-11-12T10:00:00Z</Time></Trackpoint>".repeat(20_000)+"</Track>"
        val bytes=document(activity()+activity("<Lap><TotalTimeSeconds>600</TotalTimeSeconds>$track</Lap>",id="2026-11-12T12:00:00Z"))
        var checks=0;val cancelled=CancellationException("synthetic-retired")
        val error=assertThrows(CancellationException::class.java) {
            TcxActivityImport.parse(bytes,now) {if(++checks==2000)throw cancelled}
        }
        assertSame(cancelled,error);assertEquals(2000,checks)
    }

    @Test fun cancellationAtFinalPublicationCheckDoesNotReturnCompletedActivities() {
        val bytes=document();var totalChecks=0
        assertEquals(1,TcxActivityImport.parse(bytes,now) {totalChecks++}.size)
        var checks=0;val cancelled=CancellationException("synthetic-final-retirement")
        val error=assertThrows(CancellationException::class.java) {
            TcxActivityImport.parse(bytes,now) {if(++checks==totalChecks)throw cancelled}
        }
        assertSame(cancelled,error);assertEquals(totalChecks,checks)
    }

    @Test fun chunkedHashPreservesFileProvenanceAndRepeatedReadIdentity() {
        val bytes=document(activity("<Lap><DistanceMeters>2000</DistanceMeters><Track>"+
            "<Trackpoint/>".repeat(10_000)+"</Track></Lap>"))
        val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {"%02x".format(it)}
        val first=TcxActivityImport.parse(bytes,now).single()
        val second=TcxActivityImport.parse(bytes,now+1).single()
        assertEquals("tcx:$digest:0",first.id);assertEquals(first.id,second.id)
        assertEquals(first.activity.id,second.activity.id)
        assertEquals(first.id,first.activity.sources.single().recordId)
        assertEquals(SourceDataDomain.USER_FILE,first.activity.sources.single().dataDomain)
        assertNull(first.activity.duration);assertEquals(2000.0,first.activity.distanceM!!,0.0)
    }

    @Test fun aValidFirstActivityDoesNotEscapeWhenALaterActivityFails() {
        refusal(document(activity()+activity(id="private-invalid-date")),TcxActivityImportCode.TIME)
    }

    @Test fun absentLapMetricStillDiffersFromExplicitZero() {
        val unknown=TcxActivityImport.parse(document(activity("<Lap><DistanceMeters>2000</DistanceMeters></Lap><Lap/>")),now).single().activity
        assertNull(unknown.distanceM);assertNull(unknown.duration)
        val zero=TcxActivityImport.parse(document(activity("<Lap><DistanceMeters>0</DistanceMeters><TotalTimeSeconds>0</TotalTimeSeconds></Lap>")),now).single().activity
        assertEquals(0.0,zero.distanceM!!,0.0);assertEquals(0L,zero.duration)
    }
}
