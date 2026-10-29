package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.*

class HealthNumericStreamingTest {
    @Test fun requestPathSetMatchesJdkSetAcrossGrowthDuplicatesAndRecordClears() {
        val actual=HealthMetricPathSet();val expected=HashSet<String>()
        val random=java.util.Random(20261029)
        // A source larger than the compact slot table must retain every identity.
        repeat(50_000) {val path="fields.route[$it].altitude";assertEquals(expected.add(path),actual.add(path))}
        expected.forEach {assertFalse(actual.add(it))}
        actual.clear();expected.clear()
        repeat(300) {val path="fields."+"x".repeat(4096)+"[$it].altitude";assertEquals(expected.add(path),actual.add(path))}
        expected.forEach {assertFalse(actual.add(it))}
        actual.clear();expected.clear()
        repeat(8) {record->
            repeat(25_000) {
                val path="fields.samples[${random.nextInt(18_000)}].metric-$record"
                assertEquals(expected.add(path),actual.add(path))
            }
            expected.forEach {assertFalse(actual.add(it))}
            actual.clear();expected.clear()
        }
    }
    @Test fun hostileHashCollisionsKeepExactIdentityBeforeAndAfterClear() {
        val values=(0 until 4096).map {bits->
            "fields."+(0 until 12).joinToString("") {if(bits and (1 shl it)==0)"Aa" else "BB"}+".heartRate"
        }
        assertEquals(1,values.map {it.hashCode()}.distinct().size)
        val actual=HealthMetricPathSet();val expected=HashSet<String>()
        repeat(2) {
            values.forEach {assertEquals(expected.add(it),actual.add(it))}
            values.reversed().forEach {assertEquals(expected.add(it),actual.add(it))}
            actual.clear();expected.clear()
        }
    }
    @Test fun renderedPathAliasesStayDuplicatesButUnicodeAndLiteralKeysStayDistinct() {
        val paths=listOf("fields.a.b.heartRate","fields.a.b.heartRate","fields.samples[0].beatsPerMinute",
            "fields.samples[00].beatsPerMinute","fields.é.heartRate","fields.e\u0301.heartRate","","fields.\u0000.heartRate")
        val actual=HealthMetricPathSet();val expected=HashSet<String>()
        repeat(3) {paths.forEach {assertEquals(expected.add(it),actual.add(it))};actual.clear();expected.clear()}
    }
    private fun quantity(value:String,unit:String)=buildJsonObject {put("value",JsonUnquotedLiteral(value));put("unit",unit)}
    private fun records():List<VersionedHealthRecord> {
        val base=Instant.parse("2025-10-25T22:30:00.123456789Z")
        return (0..3).map {source->
            val raw=RawHealthRecord(RecordKey("health_connect",if(source==2)"SpeedRecord" else if(source==3)"SkinTemperatureRecord" else "HeartRateRecord","SYNTHETIC-$source"),
                MeasureTime(base.toString(),base.plusSeconds(90000).toString()),Provenance("synthetic.$source",sdkVersion="SYNTHETIC"),base.toString(),
                buildJsonObject {
                    putJsonArray("samples") {repeat(20) {i->add(buildJsonObject {
                        put("time",base.plusSeconds((19-i)*600L).toString())
                        put(if(source==2)"speed" else if(source==3)"delta" else "beatsPerMinute",when(i) {
                            4->quantity("-3.25",if(source==3)"degC_delta" else "bpm")
                            6->quantity("1.00","unknown")
                            else->quantity(if(source==3)"-0.125" else "60.125",if(source==2)"km/h" else if(source==3)"degC_delta" else "bpm")
                        })
                    })}}
                    // Equal textual paths from distinct JSON structures must stay deduplicated by the reader.
                    put("a.b",buildJsonObject {put("heartRate",quantity("70.000","bpm"))})
                    put("a",buildJsonObject {put("b",buildJsonObject {put("heartRate",quantity("70.000","bpm"))})})
                })
            VersionedHealthRecord("SYNTHETIC-revision-$source",raw,revisionInfo=HealthRevisionInfo(true,false))
        }
    }
    @Test fun numericStreamHasExactlyTheEvidenceStreamValuesAndProvenance() {
        records().forEach {r->
            val legacy=HealthEpisodes.points(r).mapNotNull {HealthMetricExplorer.value(it,r.raw,r.revisionInfo)}
            val identity=HealthMetricExplorer.PointSource(r.revision,r.raw.key,r.revisionInfo,HealthMetricExplorer.sourceLabel(r.raw),HealthMetricExplorer.sourceKey(r.raw))
            val numeric=buildList {HealthEpisodes.visitQuantities(r) {HealthMetricExplorer.value(it,identity)?.let(::add)}}
            assertEquals(legacy,numeric)
            assertEquals(r.raw,r.copy().raw)
        }
    }
    @Test fun deferredDayWitnessesPreserveOrderTiesNanosecondsAndExactSums() {
        val zone=ZoneId.of("Europe/Paris")
        records().forEach {r->
            val identity=HealthMetricExplorer.PointSource(r.revision,r.raw.key,r.revisionInfo,HealthMetricExplorer.sourceLabel(r.raw),HealthMetricExplorer.sourceKey(r.raw))
            val expected=HealthEpisodes.points(r).mapNotNull {HealthMetricExplorer.value(it,r.raw,r.revisionInfo)}
                .distinctBy {it.id}.groupBy {Triple(it.metric,it.unit,it.at.atZone(zone).toLocalDate())}
            val actual=linkedMapOf<Triple<String,String,LocalDate>,HealthMetricDayAccumulator>();val seen=hashSetOf<String>()
            HealthEpisodes.visitQuantities(r) {p->
                val m=HealthMetricExplorer.metricName(p.metric)
                if(HealthMetricExplorer.value(p,identity)==null || !seen.add(p.path))return@visitQuantities
                val day=p.start.atZone(zone).toLocalDate();val key=Triple(m,p.unit,day)
                actual.getOrPut(key) {HealthMetricDayAccumulator(day,day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant())}.addQuantified(p,identity)
            }
            assertEquals(expected.keys,actual.keys)
            expected.forEach {(k,rows)->
                val got=actual.getValue(k).build()!!
                assertEquals(rows.size.toLong(),got.count);assertEquals(rows.fold(BigDecimal.ZERO) {s,v->s+v.value},got.sum)
                assertEquals(rows.minBy {it.value},got.minimum);assertEquals(rows.maxBy {it.value},got.maximum);assertEquals(rows.maxBy {it.at},got.latest)
                assertTrue(got.latest.at.nano==123456789)
            }
        }
    }
    @Test fun discoveryCatalogMatchesHistoricalEvidenceSampling() {
        records().forEach {r->
            var budget=512
            fun sample(v:JsonElement):JsonElement {
                if(--budget<0)return JsonNull
                return when(v) {is JsonArray->JsonArray(v.take(16).map(::sample));is JsonObject->JsonObject(v.mapValues {sample(it.value)});else->v}
            }
            val raw=r.raw.copy(fields=sample(r.raw.fields).jsonObject)
            val expected=HealthEpisodes.points(VersionedHealthRecord("catalog",raw))
                .filter { !it.isSummary && (it.path.contains("[") || r.raw.key.type in HealthMetricExplorer.fineTypes) }
                .mapNotNull {HealthMetricExplorer.value(it,raw)}
                .groupBy {it.metric to it.unit}.values.map {rows->rows.maxBy {it.at}}
                .map {v->buildJsonObject {put("metric",v.metric);put("unit",v.unit);put("family",v.family);put("label",v.label);put("at",v.at.toString())}}
            assertEquals(JsonArray(expected),HealthMetricExplorer.catalog(r.raw))
        }
    }
    @Test fun reusableNormalizerCannotReuseAnEarlierNumberAfterInvalidInput() {
        val reader=TrustedHealthDisplay.NumericQuantityReader()
        assertTrue(reader.read(quantity("61.125","bpm")))
        for(raw in listOf(quantity("NaN","bpm"),quantity("1","unknown"),quantity("1e100","bpm"),quantity("-1","s"),buildJsonObject {put("value",JsonNull);put("unit","bpm")})) {
            assertFalse(reader.read(raw));assertNull(reader.value);assertNull(reader.unit)
            assertTrue(reader.read(quantity("61.125","bpm")))
        }
    }
    @Test fun stableSourceIdentifierMatchesHistoricalSha256Formatting() {
        repeat(300) {i->
            val key=RecordKey("health_connect","HeartRateRecord","SYNTHETIC-é漢字-$i")
            val expected=MessageDigest.getInstance("SHA-256").digest(Json.encodeToString(RecordKey.serializer(),key).toByteArray()).joinToString("") {"%02x".format(it)}
            assertEquals(expected,HealthEpisodes.stableId(key))
        }
    }
    @Test fun commonHeartSamplesMatchTheGenericWalkerIncludingMalformedAndNestedForms() {
        val base=records().first()
        fun q(unit:String="bpm")=buildJsonObject {put("value","70.125");put("unit",unit)}
        val clock="2025-10-26T00:30:00.123456789Z"
        val extras=listOf<JsonElement>(
            buildJsonObject {put("time",clock);put("beatsPerMinute",q())},
            buildJsonObject {put("time",JsonNull);put("beatsPerMinute",q())},
            buildJsonObject {put("time",true);put("beatsPerMinute",q())},
            buildJsonObject {put("timestamp",clock);put("beatsPerMinute",q())},
            buildJsonObject {put("time",clock);put("beatsPerMinute",q("unknown"))},
            buildJsonObject {put("time",clock);put("beatsPerMinute",buildJsonObject {put("heartRate",q())})},
            buildJsonObject {putJsonArray("time") {add(buildJsonObject {put("heartRate",q())})};put("beatsPerMinute",q())},
            JsonNull,JsonPrimitive(42)
        )
        extras.forEach {extra->
            val samples=base.raw.fields.getValue("samples").jsonArray+extra
            fun record(generic:Boolean):VersionedHealthRecord {
                val elements=samples.map {e->if(generic && e is JsonObject)
                    JsonObject(e+("_force_generic_walk" to JsonNull)) else e}
                return base.copy(raw=base.raw.copy(fields=JsonObject(base.raw.fields+("samples" to JsonArray(elements)))))
            }
            // An inert extra scalar defeats the exact-shape branch but cannot add
            // an observation. This exercises the separate generic traversal.
            val expected=HealthEpisodes.points(record(true))
            assertTrue(expected.isNotEmpty())
            assertEquals(expected,HealthEpisodes.points(record(false)))
        }
    }
    @Test fun identityUnitNormalizationPreservesTheDeclaredDecimalScale() {
        val reader=TrustedHealthDisplay.NumericQuantityReader()
        for(text in listOf("1E+3","-0.000","+00012.3400",".5","0E-12","9999999999999999999999999999999999999999")) {
            val expected=BigDecimal(text)
            assertTrue(reader.read(buildJsonObject {put("value",text);put("unit","bpm")}))
            assertEquals(expected,reader.value);assertEquals(expected.scale(),reader.value!!.scale())
        }
    }

}
