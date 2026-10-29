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
    @Test fun oneInstantConstructionKeepsTheJdkClockAtEverySupportedFractionAndEpoch() {
        val minutes=listOf("0000-01-01T00:00:","1969-12-31T23:59:","1970-01-01T00:00:",
            "2024-02-29T12:34:","2026-10-25T00:59:","9999-12-31T23:59:")
        val stamps=buildList {
            minutes.forEach {minute->listOf("00","01","59").forEach {second->
                add(minute+second+"Z")
                for(digits in 1..9)add(minute+second+"."+"123456789".take(digits)+"Z")
            }}
            // These forms deliberately retain the full JDK parser fallback.
            addAll(listOf("2016-12-31T23:59:60Z","2026-10-25T24:00:00Z",
                "2026-10-25T10:00:00.123456789+02:00","+10000-01-01T00:00:00Z"))
        }
        val source=records().first()
        val raw=source.raw.copy(fields=buildJsonObject {putJsonArray("samples") {stamps.forEach {stamp->
            add(buildJsonObject {put("time",stamp);put("beatsPerMinute",quantity("70.125","bpm"))})
        }}})
        val actual=HealthEpisodes.points(source.copy(raw=raw))
        assertEquals(stamps.size,actual.size)
        stamps.zip(actual).forEach {(stamp,point)->
            assertEquals(Instant.parse(stamp),point.start)
            assertEquals(point.start,point.end)
        }
    }
    @Test fun acceptedIdentityKeepsEveryEvidenceGateForAliasesSignsAndSummaries() {
        val source=records().first();val raw=source.raw;val at=Instant.parse(raw.time.start)
        val identity=HealthMetricExplorer.PointSource(source.revision,raw.key,source.revisionInfo,
            HealthMetricExplorer.sourceLabel(raw),HealthMetricExplorer.sourceKey(raw))
        val metrics=mapOf("heart_rate" to "bpm","resting_heart_rate" to "bpm","spo2" to "%",
            "oxygen" to "%","hrv_rmssd" to "ms","body_temperature" to "degC","temperature" to "degC",
            "skin_temperature" to "degC","skin_temperature_delta" to "degC_delta","respiratory_rate" to "breaths/min",
            "respiration" to "breaths/min","speed" to "m/s","cadence" to "movement/min","power" to "W",
            "altitude" to "m","unknown_metric" to "bpm")
        metrics.forEach {(metric,unit)->listOf("-1.25","0.000","9.125","1e20").forEach {text->
            listOf(false,true).forEach {summary->
                val q=quantity(text,unit)
                val evidence=requireNotNull(TrustedHealthDisplay.quantity(raw,"fields.value",q,at.toString(),false))
                val old=EpisodeMetricPoint(source.revision,raw.key,"fields.value",metric,at,at,evidence,summary)
                val expected=HealthMetricExplorer.value(old,raw,source.revisionInfo)
                val numeric=HealthEpisodes.QuantifiedPoint("fields.value",metric,at,at,evidence.normalizedValue!!,evidence.normalizedUnit!!,summary)
                assertEquals(expected?.metric,HealthMetricExplorer.acceptedMetric(numeric))
                assertEquals(expected!=null,HealthMetricExplorer.acceptsPoint(numeric))
                assertEquals(expected,HealthMetricExplorer.value(numeric,identity))
            }
        }}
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
