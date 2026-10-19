package com.programmesport

import java.nio.file.*
import java.time.*
import kotlinx.serialization.json.*
import com.programmesport.experience.progress.ActivityWhen

fun main(args: Array<String>) {
    var n=ActivityCivilTimeChecks.run()
    fun verify(value:Boolean) { check(value);n++ }
    println("Dates civiles : $n contre-épreuves réussies")
    val fixture=Json.parseToJsonElement(Files.readString(Path.of(args.single()))).jsonObject
    val m=fixture.getValue("metadata").jsonObject
    val samples=fixture.getValue("samples").toString();val marks=fixture.getValue("marks").toString()
    val expected=fixture.getValue("fingerprint").jsonPrimitive.content
    verify(OutdoorSourceIdentity.fingerprint(m,samples,marks)==expected)
    verify(HistoricalFingerprint.sourceFingerprint(m.toString(),samples,marks)==expected)
    val nullable=JsonObject(m+("departureZone" to JsonNull))
    verify(OutdoorSourceIdentity.fingerprint(nullable,samples,marks)==expected)
    verify(HistoricalFingerprint.sourceFingerprint(nullable.toString(),samples,marks)!=expected)
    val known=JsonObject(m+("departureZone" to JsonPrimitive("Europe/Paris")))
    val knownHash=OutdoorSourceIdentity.fingerprint(known,samples,marks)
    verify(knownHash!=expected)
    verify(OutdoorSourceIdentity.fingerprint(JsonObject(m+("departureZone" to JsonPrimitive("UTC"))),samples,marks)!=expected)
    verify(OutdoorSourceIdentity.fingerprint(JsonObject(known+("departureZone" to JsonPrimitive("Asia/Tokyo"))),samples,marks)!=knownHash)
    verify(OutdoorSourceIdentity.fingerprint(JsonObject(m+("title" to JsonPrimitive("Autre titre synthétique"))),samples,marks)!=expected)
    // Le vrai chiffrement existant, sans réduire son coût ni son authentification.
    val password="SYNTHETIC long timezone phrase".toCharArray()
    try {
        for(metadata in listOf(m,known)) {
            val plain=metadata.toString().toByteArray()
            val archive=EncryptedBackup.encrypt(plain,password)
            val restored=EncryptedBackup.decrypt(archive,password)
            verify(restored.contentEquals(plain))
            verify(OutdoorSourceIdentity.fingerprint(Json.parseToJsonElement(restored.decodeToString()).jsonObject,samples,marks)==OutdoorSourceIdentity.fingerprint(metadata,samples,marks))
            val damaged=archive.clone();damaged[damaged.lastIndex]=(damaged.last().toInt() xor 1).toByte()
            verify(runCatching {EncryptedBackup.decrypt(damaged,password)}.isFailure)
        }
    } finally {password.fill('\u0000')}
    val paris=ZoneId.of("Europe/Paris");val tokyo=ZoneId.of("Asia/Tokyo")
    val a=Activity("outdoor-s","run",Instant.parse("2026-10-19T21:30:00Z").toEpochMilli(),"Europe/Paris",sources=emptyList())
    verify(ActivityWhen.label(a,tokyo).contains("19 oct. 2026 · 23:30"))
    verify(ActivityWhen.label(a,tokyo).contains("heure de Paris"))
    verify(!ActivityWhen.label(a,paris).contains("Europe/Paris"))
    val ordinary=a.copy(id="health",zone="UTC")
    verify(ActivityWhen.label(ordinary,paris)=="19 oct. 2026 · 21:30")
    verify(ActivityWhen.label(ordinary.copy(context=ActivityWhen.DATE_ONLY),paris)=="19 oct. 2026 · heure inconnue")
    val legacy=a.copy(zone="UTC",rawObservationIds=setOf("outdoor:s"))
    verify(ActivityWhen.label(legacy,paris).contains("23:30") && ActivityWhen.label(legacy,paris).contains("inconnu"))
    val measured=Source(Origin.MEASURED,"Outdoor GPS","outdoor:s",a.at)
    val original=a.copy(duration=90,activeDuration=60,distanceM=123.45,effortContinuity=EffortContinuity.DATA_GAPS,
        state=ActivityState.PARTIAL,reviewState=ReviewState.TO_REVIEW,sources=listOf(measured),rawObservationIds=setOf("outdoor:s"))
    val manual=Source(Origin.MANUAL,"correction manuelle",at=a.at+1)
    val correction=ActivityFormCorrection.apply(original,original.copy(notes="Note synthétique",sources=original.sources+manual),setOf("notes"))
    verify(correction==original.copy(notes="Note synthétique",sources=original.sources+manual,fieldSources=mapOf("notes" to manual),corrected=true))
    val utc=original.copy(zone="UTC",fieldSources=mapOf("zone" to Source(Origin.IMPORTED,"Fuseau déclaré par l’appareil au départ","outdoor:s",a.at)))
    val fused=ActivityFusion.merge(listOf(RawActivityObservation("outdoor:s",utc,receivedAt=a.at)))
    verify(fused.fieldSources["zone"]==utc.fieldSources["zone"])
    verify(!ActivityCivilTime.historicalOutdoor(fused))
    val adjusted=utc.copy(fieldSources=mapOf("at" to manual))
    val fusedManual=ActivityFusion.merge(listOf(RawActivityObservation("outdoor:s",adjusted,receivedAt=a.at)))
    verify(fusedManual.fieldSources["at"]==manual)
    verify(!ActivityCivilTime.historicalOutdoor(fusedManual))
    println("TOTAL : $n contre-épreuves réussies ; Kotlin autonome, pas JUnit ni Android")
    println("Restauration réellement exécutée : enveloppe EncryptedBackup de métadonnées synthétiques ; pas OutdoorTraceBackup/SQLite")
}
