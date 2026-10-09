package demo2027

import com.programmesport.healtharchive.*
import java.time.*
import kotlin.random.Random
import kotlinx.serialization.json.*

/**
 * Archive SYNTHÉTIQUE (démonstration) au format des enregistrements Health Connect / Samsung que Work
 * archive : rien n'est réel, chaque appareil porte « DÉMO » ou « SYNTHETIC ». Elle exerce les cas
 * difficiles : lacunes, jours absents, nuit sans phases, nuit vue par deux sources, journée en cours,
 * séance d'aujourd'hui, mesures fines denses, sources distinctes pour une même métrique.
 */
object DemoArchive {
    val zone: ZoneId = ZoneId.of("Europe/Paris")
    val now: Instant = ZonedDateTime.of(2026, 10, 9, 9, 30, 0, 0, zone).toInstant()
    val today: LocalDate = now.atZone(zone).toLocalDate()
    private fun prov(app: String, device: String, model: String) =
        Provenance(app, deviceId = device, manufacturer = "Démo", model = model, sdkVersion = "SYNTHETIC", modifiedAt = now.toString())
    private val watch = prov("com.sec.android.app.shealth", "SYNTHETIC-WATCH", "Montre (DÉMO)")
    private val phone = prov("com.sec.android.app.shealth", "SYNTHETIC-PHONE", "Téléphone (DÉMO)")
    private val scale = prov("synthetic.scale", "SYNTHETIC-SCALE", "Balance (DÉMO)")
    private var n = 0
    private val out = ArrayList<VersionedHealthRecord>()
    private fun rec(type: String, start: Instant, end: Instant?, p: Provenance, fields: JsonObject, provider: String = "health_connect") {
        n++
        out += VersionedHealthRecord("rev-demo-$n", RawHealthRecord(RecordKey(provider, type, "DEMO-$n"), MeasureTime(start.toString(), end?.toString()), p, now.toString(), fields))
    }
    private fun q(v: Number, unit: String) = buildJsonObject { put("value", v); put("unit", unit) }
    private fun at(d: LocalDate, h: Int, m: Int) = d.atTime(h, m).atZone(zone).toInstant()

    fun build(days: Int = 150): List<VersionedHealthRecord> {
        out.clear(); n = 0
        val r = Random(7)
        for (i in 0 until days) {
            val d = today.minusDays(i.toLong())
            if (i !in 16..18) rec("RestingHeartRateRecord", at(d, 6, 20 + r.nextInt(0, 30)), null, watch, buildJsonObject { put("beatsPerMinute", q(if (i == 0) 58 else r.nextInt(52, 58), "bpm")) })
            rec("HeartRateVariabilityRmssdRecord", at(d, 6, 31), null, watch, buildJsonObject { put("heartRateVariabilityMillis", q(if (i == 0) 61 else r.nextInt(38, 56), "ms")) })
            if (i > 0) rec("OxygenSaturationRecord", at(d, 3, 10), null, watch, buildJsonObject { put("percentage", q(r.nextInt(94, 99), "%")) })
            if (i != 3 && i != 9) for (h in 8..21) {
                if (i == 0 && h >= 9) break
                rec("StepsRecord", at(d, h, 0), at(d, h + 1, 0), phone, buildJsonObject { put("count", q(r.nextInt(150, 1400), "count")) })
            }
            if (i % 3 == 0) rec("WeightRecord", at(d, 7, 5), null, scale, buildJsonObject { put("weight", q(java.math.BigDecimal(74.2 + r.nextInt(0, 13) / 10.0).setScale(1, java.math.RoundingMode.HALF_UP), "kg")) })
            if (i in setOf(1, 6, 12)) rec("BloodPressureRecord", at(d, 8, 15), null, watch, buildJsonObject {
                put("systolic", q(r.nextInt(116, 125), "mmHg")); put("diastolic", q(r.nextInt(72, 80), "mmHg")) })
            // Nuit terminée le jour d (datée par le réveil) ; deux nuits jamais reçues.
            if (i !in setOf(4, 17)) {
                val bed = d.minusDays(1).atTime(22, 50).atZone(zone).plusMinutes(r.nextLong(0, 95)).toInstant()
                val wake = d.atTime(6, 40).atZone(zone).plusMinutes(r.nextLong(0, 60)).toInstant()
                val stages = buildJsonArray {
                    if (i != 2) {
                        var t = bed
                        val cycle = listOf("4" to 25L, "5" to 35L, "4" to 20L, "6" to 18L, "1" to 4L)
                        var k = 0
                        while (t < wake) {
                            val (code, minutes) = cycle[k % cycle.size]
                            val e = minOf(wake, t.plusSeconds(minutes * 60 + r.nextLong(-180, 180)))
                            if (e > t) add(buildJsonObject { put("startTime", t.toString()); put("endTime", e.toString()); put("stage", code) })
                            t = e; k++
                        }
                    }
                }
                rec("SleepSessionRecord", bed, wake, watch, buildJsonObject { put("stages", stages) })
                if (i == 1) rec("SleepType", bed.plusSeconds(120), wake.minusSeconds(60), phone, buildJsonObject {
                    put("DURATION", q(Duration.between(bed, wake).toMinutes() - 34, "min")); put("SLEEP_SCORE", q(82, "score Samsung")) }, provider = "samsung_direct")
            }
            // Fréquence cardiaque fine : trois journées, une lacune cette nuit, une course ce matin après le réveil.
            if (i <= 2) {
                val start = d.atStartOfDay(zone).toInstant()
                val end = if (i == 0) now else d.plusDays(1).atStartOfDay(zone).toInstant()
                val samples = buildJsonArray {
                    var t = start
                    while (t < end) {
                        val local = t.atZone(zone).toLocalTime()
                        val gap = i == 0 && local >= LocalTime.of(3, 10) && local < LocalTime.of(4, 40)
                        val run = i == 0 && local >= LocalTime.of(7, 45) && local < LocalTime.of(8, 25)
                        if (!gap) add(buildJsonObject {
                            put("time", t.toString())
                            put("beatsPerMinute", q(if (run) r.nextInt(138, 168) else if (local.hour < 7) r.nextInt(50, 62) else r.nextInt(62, 92), "bpm"))
                        })
                        t = t.plusSeconds(if (run) 60 else 300)
                    }
                }
                rec("HeartRateRecord", start, end, watch, buildJsonObject { put("samples", samples) })
            }
            if (i % 3 == 0) {
                val run = i % 6 == 0
                val s = at(d, 7, 45); val e = s.plusSeconds(if (run) 2410 else 3300)
                rec("ExerciseSessionRecord", s, e, watch, buildJsonObject {
                    put("exerciseType", if (run) "56" else "8")
                    put("distance", q(if (run) 7820 + r.nextInt(-400, 400) else 21400 + r.nextInt(-900, 900), "m"))
                    put("energy", q(if (run) 510 else 640, "kcal"))
                })
            }
        }
        return out.toList()
    }
}
