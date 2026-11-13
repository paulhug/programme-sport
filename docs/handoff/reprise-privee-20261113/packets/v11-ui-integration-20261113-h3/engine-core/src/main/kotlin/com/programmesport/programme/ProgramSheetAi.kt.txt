package com.programmesport.programme

import com.programmesport.Exercise
import kotlinx.serialization.json.*

/**
 * V1.1 — l'IA lit la phrase, les règles gardent le dernier mot.
 *
 * Le modèle (Gemma ou Nano sur le téléphone, ou le fournisseur choisi) rend une liste JSON d'objectifs.
 * Chaque nombre qu'il propose doit apparaître tel quel dans la phrase de la personne : un « 255 » absent
 * de la phrase est rejeté. Le modèle ne fait que compléter ce que la lecture déterministe n'a pas trouvé.
 */
object ProgramSheetAi {
    const val SYSTEM = "Tu extrais les objectifs sportifs d'une phrase. Réponds UNIQUEMENT par un tableau JSON, sans texte autour. " +
        "Chaque élément : {\"exercice\": nom tel qu'écrit ou null, \"type\": \"charge\"|\"repetitions\"|\"duree\"|\"distance\"|\"allure\"|\"poids\"|\"cardio\"|\"grip\", " +
        "\"depart\": nombre ou null, \"pointe\": nombre ou null, \"cible\": [nombres]}. Durées en secondes, distances en mètres, allures en secondes par km, " +
        "charges et poids en kg. Chaque valeur appartient au seul exercice/axe nommé dans son passage, avec son rôle départ, record ou cible et son unité explicite. Une fenêtre de performance n’est pas une cible ni un départ. N'invente aucun nombre : recopie seulement ceux de la phrase."

    fun message(phrase: String) = "Phrase : « ${phrase.trim().take(1500)} »"

    private fun kind(type: String?) = when (type?.lowercase()) {
        "charge" -> ProgramSheet.Kind.LIFT; "repetitions" -> ProgramSheet.Kind.REPS; "duree" -> ProgramSheet.Kind.TIME
        "distance" -> ProgramSheet.Kind.DISTANCE; "allure" -> ProgramSheet.Kind.PACE; "poids" -> ProgramSheet.Kind.BODY_WEIGHT
        "cardio" -> ProgramSheet.Kind.CARDIO; "grip" -> ProgramSheet.Kind.GRIP; else -> null
    }

    /** Compatibilité historique des nombres. Ne sert jamais à autoriser une fusion : attribution typée obligatoire. */
    fun phraseNumbers(phrase: String): Set<Double> {
        val f = CatalogMatch.fold(phrase)
        val out = mutableSetOf<Double>()
        Regex("""\d+(?:[.,]\d+)?""").findAll(f).forEach { m -> m.value.replace(',', '.').toDoubleOrNull()?.let { v ->
            out += v; out += v * 60; out += v * 3600; out += v * 1000 } }
        Regex("""(\d{1,2})[:,.h'](\d{2})""").findAll(f).forEach { m -> out += m.groupValues[1].toDouble() * 60 + m.groupValues[2].toDouble() }
        return out
    }

    fun merge(phrase: String, modelText: String, base: ProgramSheet.Sheet, catalog: List<Exercise>): ProgramSheet.Sheet {
        val start = modelText.indexOf('['); val end = modelText.lastIndexOf(']')
        if (start < 0 || end <= start) return base
        val items = runCatching { Json.parseToJsonElement(modelText.substring(start, end + 1)).jsonArray }.getOrNull() ?: return base
        val evidence = ProgramSheetAiAttribution(phrase,catalog)
        fun d(e: JsonElement?) = (e as? JsonPrimitive)?.doubleOrNull
        val goals = base.goals.toMutableList()
        for (item in items.take(12)) {
            val o = item as? JsonObject ?: continue
            val k = kind((o["type"] as? JsonPrimitive)?.contentOrNull) ?: continue
            val exerciseText = (o["exercice"] as? JsonPrimitive)?.contentOrNull
            val exercise = exerciseText?.let { ProgramSheetAiAttribution.exercise(it, catalog) }
            if(exerciseText!=null&&exercise==null)continue
            if (k in setOf(ProgramSheet.Kind.LIFT, ProgramSheet.Kind.REPS, ProgramSheet.Kind.TIME, ProgramSheet.Kind.DISTANCE) && exercise == null) continue
            if(!evidence.mentioned(k,exercise?.id))continue
            val depart = d(o["depart"]).takeIf {it!=null&&evidence.permits(k,exercise?.id,ProgramSheetAiAttribution.Role.START,it)}
            val pointe = d(o["pointe"]).takeIf {it!=null&&evidence.permits(k,exercise?.id,ProgramSheetAiAttribution.Role.PEAK,it)}
            val cibles = (o["cible"] as? JsonArray)?.mapNotNull { d(it) }?.filter {
                evidence.permits(k,exercise?.id,ProgramSheetAiAttribution.Role.TARGET,it)
            }.orEmpty().distinct()
            val label = exercise?.fr ?: when (k) {
                ProgramSheet.Kind.PACE -> "Allure de course"; ProgramSheet.Kind.BODY_WEIGHT -> "Poids"; ProgramSheet.Kind.GRIP -> "Grip (préhension)"; else -> "Cardio" }
            val unit = when (k) { ProgramSheet.Kind.LIFT, ProgramSheet.Kind.BODY_WEIGHT -> "kg"; ProgramSheet.Kind.TIME -> "s"; ProgramSheet.Kind.DISTANCE -> "m"; else -> "" }
            val matching = goals.indices.filter { goals[it].kind == k && (exercise == null || goals[it].exercise == exercise.id) }
            // The extraction schema cannot choose among repeated axes with different conditions.
            if(matching.size>1)continue
            val index = matching.singleOrNull() ?: -1
            if (index < 0) goals += ProgramSheet.Goal(k, label, depart, pointe, cibles, unit, exercise?.id ?: if (k == ProgramSheet.Kind.PACE) "run" else null,
                windowSeconds=evidence.windowSeconds(k,exercise?.id))
            else {
                // Les règles gardent ce qu'elles ont lu ; le modèle ne comble que les trous.
                val g = goals[index]
                goals[index] = g.copy(start = g.start ?: depart, peak = g.peak ?: pointe, targets = g.targets.ifEmpty { cibles })
            }
        }
        return base.copy(goals = goals)
    }

    /**
     * Les objectifs trouvés par le modèle et absents de la lecture déterministe, rédigés pour que les règles
     * les relisent (« Tractions : actuellement 5, objectif 25 »). Ajoutés à la phrase seulement par la personne.
     */
    fun additions(rules: ProgramSheet.Sheet, merged: ProgramSheet.Sheet): List<String> {
        fun n(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')
        fun unit(g: ProgramSheet.Goal, v: Double) = when (g.kind) {
            ProgramSheet.Kind.LIFT, ProgramSheet.Kind.BODY_WEIGHT -> "${n(v)} kg"
            ProgramSheet.Kind.TIME -> "${n(v)} s"; ProgramSheet.Kind.DISTANCE -> "${n(v)} m"
            ProgramSheet.Kind.PACE -> "${v.toInt() / 60}:${(v.toInt() % 60).toString().padStart(2, '0')}/km"
            else -> n(v)
        }
        return merged.goals.filter { m -> rules.goals.none { it.kind == m.kind && it.exercise == m.exercise &&
                it.start == m.start && it.targets == m.targets && it.peak == m.peak } }.map { g ->
            listOfNotNull(g.labelFr + " :", g.start?.let { "actuellement ${unit(g, it)}" }, g.peak?.let { "record ${unit(g, it)}" },
                g.targets.takeIf {it.isNotEmpty()}?.joinToString(" puis ",prefix="objectif ") {unit(g,it)},
                g.windowSeconds?.let {"en $it s"}).joinToString(" ").replace(" : actuellement", " : actuellement")
        }
    }
}
