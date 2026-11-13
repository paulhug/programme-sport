package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionAdoption
import java.time.*

internal object AssistantDurableRequests {
    private fun flat(text: String) = AssistantSignals.flatten(text)
    fun rest(world: AssistantWorld): AssistantIntentResolution {
        val day = Instant.ofEpochMilli(world.now).atZone(world.zone).toLocalDate()
        return AssistantIntentResolution(AssistantExecutableIntent.RestToday(day.toString(), world.zone.id),
            "Je peux prévoir du repos pour aujourd’hui. Vérifie cette décision avant de confirmer.",
            listOf("Journée concernée : $day (${world.zone.id}).", "Tes objectifs et tes activités réalisées sont conservés."),
            "Vérifier le repos d’aujourd’hui")
    }
    private fun unit(value: String): Pair<String, Double> = when (flat(value).trim().removeSuffix(".")) {
        "kg", "kilo", "kilos", "kilogramme", "kilogrammes" -> "mass" to 1.0
        "g", "gramme", "grammes" -> "mass" to 0.001
        "m", "metre", "metres" -> "distance" to 1.0
        "km", "kilometre", "kilometres" -> "distance" to 1000.0
        "s", "seconde", "secondes" -> "time" to 1.0
        "min", "minute", "minutes" -> "time" to 60.0
        "h", "heure", "heures" -> "time" to 3600.0
        "rep", "reps", "repetition", "repetitions" -> "repetitions" to 1.0
        else -> flat(value).trim() to 1.0
    }

    fun targetFromEvidence(goal: Goal, raw: Double, evidence: String): Double? {
        val quantities = Regex("\\b(\\d+(?:[.,]\\d+)?)\\s*([a-zA-ZÀ-ÿ%/]+)?").findAll(evidence)
            .filter { it.groupValues[1].replace(',', '.').toDoubleOrNull() == raw &&
                evidence.substring(0, it.range.first).trimEnd().lastOrNull() !in setOf('-', '−') }
            .filter { match ->
                val prefix = flat(evidence.substring(0, match.range.first)).takeLast(120)
                !Regex("\\b(?:perdre|prendre|gagner|perte de|gain de)\\s*$").containsMatchIn(prefix) &&
                    !Regex("\\b(?:baisse|baisser|reduis|reduire|augmente|augmenter|enleve|enlever)\\b[^.!?;\\d]{0,70}\\bde\\s*$").containsMatchIn(prefix)
            }.toList()
        if (quantities.isEmpty()) return null
        val units = quantities.map { it.groupValues[2] }.map { supplied ->
            if (flat(supplied) in setOf("", "pour", "de", "d", "et", "en", "sur")) unit(goal.unit) else unit(supplied)
        }.distinct()
        val source = units.singleOrNull() ?: return null
        val destination = unit(goal.unit)
        if (source.first != destination.first) return null
        return (raw * source.second / destination.second).takeIf { it.isFinite() && it > 0 }
    }
    fun goal(original: String, world: AssistantWorld, selected: AssistantContextSelection?, requestedId: String? = null): Goal? {
        val clean = " " + flat(original).replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        val names = world.goals.filter { goal ->
            val name = flat(goal.name).replace(Regex("[^a-z0-9]+"), " ").trim()
            name.length >= 3 && clean.contains(" $name ") || original.split(Regex("\\s+")).contains(goal.id)
        }
        val attached = selected?.takeIf { it.kind == "goal" }?.id
        return (names + world.goals.filter { it.id == attached }).distinctBy { it.id }.singleOrNull()
            ?.takeIf { requestedId == null || requestedId == it.id }
    }

    fun target(expected: Goal, value: Double, world: AssistantWorld): AssistantIntentResolution {
        if (!value.isFinite() || value <= 0 || value == expected.target) return AssistantIntentResolution(null,
            "Choisis une nouvelle cible positive. Rien n’est modifié.")
        if (!Coach.active(expected)) return AssistantIntentResolution(null, "Cet objectif n’est plus actif. Relis-le avant de changer sa cible.")
        if (expected.metric == "free" || expected.heldPath != null || AmbitionAdoption.isAmbition(expected))
            return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("goal", expected.id)),
                "Cette ambition contient un programme à relire avant de changer sa phrase et ses cibles. Rien n’est modifié.", label = "Revoir le programme")
        val checked = try { GoalTargetChange.validate(world.pack, expected, value, world.now, world.zone) }
            catch (rejected: IllegalArgumentException) {
                return AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation("goal", expected.id)),
                    rejected.message ?: "La mesure de cet objectif doit être relue dans son programme.", label = "Relire cet objectif")
            }
        val body = expected.metric in BODY_METRICS
        val facts = if (body) checked.map { "Objectif corporel — $it" } else checked
        return AssistantIntentResolution(AssistantExecutableIntent.GoalTarget(expected, value),
            "Je peux vérifier ce changement de cible. La mesure et son unité restent les mêmes ; rien n’est encore enregistré.",
            facts, "Vérifier la nouvelle cible")
    }

    fun activity(original: String, world: AssistantWorld, selected: AssistantContextSelection?, requestedId: String? = null): Activity? {
        return AssistantPlannedActivities.select(original, world, selected, requestedId)
    }

    /** Relative dates are civil dates; the phone never silently chooses an offset in a DST overlap. */
    fun move(expected: Activity, original: String, world: AssistantWorld): AssistantIntentResolution {
        if (expected.state != ActivityState.PLANNED || expected.sets.isNotEmpty()) return AssistantIntentResolution(null,
            "Seule une séance prévue sans résultat peut être déplacée. Une activité réalisée conserve sa date.")
        if (expected.course != null) return AssistantIntentResolution(
            AssistantExecutableIntent.Destination(AssistantNavigation("planning")),
            "Cette activité est liée à une occurrence de cours. Son déplacement doit être préparé sur l’engagement dans le planning ; aucune activité ni occurrence n’est déplacée ici.",
            label="Ouvrir le planning")
        val declaredZones=Regex("\\b(?:UTC|GMT)(?:[+-]\\d{1,2}(?::\\d{2})?)?\\b|\\b[A-Za-z_]+/[A-Za-z_]+(?:/[A-Za-z_]+)?\\b").findAll(original).map {it.value}.toList()
        if (declaredZones.any {it!=world.zone.id} || Regex("\\b(?:heure de|heure d|fuseau)\\b").containsMatchIn(flat(original)))
            return AssistantIntentResolution(null,"Le planning est lu dans le fuseau ${world.zone.id}. Précise l’horaire dans ce fuseau ou ouvre le planning pour le vérifier ; aucun autre fuseau n’est choisi implicitement.")
        val date = AssistantPlannedActivities.day(original,world.now,world.zone).value
        if (date == null) return AssistantIntentResolution(null,
            "Indique le jour de destination, par exemple « demain à 18 h » ou une date complète. Rien n’est déplacé.")
        val times = Regex("\\b(\\d+)\\s*(?:h|heures?)(?:\\s*(\\d+))?\\b|\\b(\\d+):(\\d+)\\b", RegexOption.IGNORE_CASE)
            .findAll(original).toList()
        val namedTimes=Regex("\\b(?:midi|minuit)\\b").findAll(flat(original)).toList()
        if (times.size + namedTimes.size > 1) return AssistantIntentResolution(null, "Indique une seule heure de destination. Rien n’est déplacé.")
        if (Regex("\\b(?:demi|demie|quart|moins)\\b").containsMatchIn(flat(original)) ||
            times.isEmpty() && Regex("\\b(?:matin|soir|apres midi)\\b").containsMatchIn(flat(original)))
            return AssistantIntentResolution(null,"Précise une heure exacte de destination, par exemple 18 h 30. Rien n’est déplacé.")
        val time = if (namedTimes.isNotEmpty()) LocalTime.of(if(namedTimes.single().value=="midi") 12 else 0,0)
        else if (times.isEmpty()) Instant.ofEpochMilli(expected.at).atZone(world.zone).toLocalTime()
        else times.single().let { match -> runCatching {
            if (match.groupValues[1].isNotBlank()) LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].ifEmpty { "0" }.toInt())
            else LocalTime.of(match.groupValues[3].toInt(), match.groupValues[4].toInt())
        }.getOrNull() }
        if (time == null) return AssistantIntentResolution(null, "Vérifie l’heure de destination. Rien n’est déplacé.")
        val local = date.atTime(time)
        val offsets = world.zone.rules.getValidOffsets(local)
        if (offsets.size != 1) return AssistantIntentResolution(null,
            "Cette heure est ambiguë ou inexistante lors du changement d’heure. Choisis un autre horaire dans le planning.")
        val at = local.toInstant(offsets.single()).toEpochMilli()
        if (at <= world.now) return AssistantIntentResolution(null, "Choisis un horaire à venir. Rien n’est déplacé.")
        return AssistantIntentResolution(AssistantExecutableIntent.ActivityMove(expected, at, world.zone.id),
            "Je peux vérifier ce déplacement dans ton planning. Les disponibilités, engagements et récupérations seront relus avant confirmation.",
            listOf("Date demandée : $date (${world.zone.id}).",
                if (times.isEmpty()) "Horaire de la séance conservé : $time." else "Heure demandée : $time.",
                "La prescription et les séries réalisées ne sont pas réécrites."),
            "Vérifier le déplacement")
    }

    fun resolve(original: String, world: AssistantWorld, selected: AssistantContextSelection?): AssistantIntentResolution? {
        val clean = flat(original)
        if (Regex("\\b(?:annule|annuler|deplace|deplacer|decale|decaler|reporte|reporter)\\b").containsMatchIn(clean) &&
            Regex("\\bcours\\b").containsMatchIn(clean)) return AssistantIntentResolution(
                AssistantExecutableIntent.Destination(AssistantNavigation("planning")),
                "Un cours appartient à un engagement du planning. Choisis-y son occurrence et vérifie sa modification ; cette demande n’annule ni le cours ni une activité associée.",
                label="Ouvrir le planning")
        if (Regex("\\b(?:deplace|deplacer|decale|decaler|reporte|reporter)\\b").containsMatchIn(clean) &&
            (Regex("\\b(?:seance|activite|entrainement|cours)\\b").containsMatchIn(clean) || selected?.kind == "activity")) {
            val moveText = AssistantPlannedActivities.moveText(original)
            val expected = activity(moveText.source, world, selected) ?:  return AssistantIntentResolution(null,
                "Choisis la séance prévue avec « + Contexte » pour que je déplace la bonne séance.")
            return move(expected, moveText.destination, world)
        }
        if (Regex("\\b(?:annule|annuler)\\b").containsMatchIn(clean) &&
            (Regex("\\b(?:seance|activite|entrainement|cours)\\b").containsMatchIn(clean) || selected?.kind=="activity")) {
            val expected=activity(original,world,selected) ?: return AssistantIntentResolution(null,
                "Choisis une seule activité prévue avec son jour et son contexte exacts. Rien n’est annulé.")
            val request=CapabilityRequest.CancelPlannedActivity(expected.id)
            val result=CapabilityCatalog.execute(request,CapabilityContext(world,CapabilityCaller.INTERFACE,original))
            return AssistantIntentResolution(if(result.succeeded) AssistantExecutableIntent.Capability(request, Codec.json.encodeToString(Activity.serializer(), expected)) else null,
                result.message,result.plan(original).facts,"Vérifier l’annulation".takeIf {result.succeeded})
        }
        val attachedComposite = world.goals.any { it.id == selected?.takeIf { it.kind == "goal" }?.id &&
            (it.metric == "free" || it.heldPath != null) }
        if (!Regex("\\b(?:ajuste|ajuster|modifie|modifier|change|changer|mets|mettre|passe|passer)\\b").containsMatchIn(clean) ||
            !attachedComposite && !Regex("\\b(?:cible|objectif|ambition)\\b").containsMatchIn(clean)) return null
        val value = Regex("(?:\\b(?:a|à|vers|pour)\\s+|=\\s*)(\\d+(?:[.,]\\d+)?)\\s*([^.,;!?]*)$", RegexOption.IGNORE_CASE)
            .find(original)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val expected = goal(original, world, selected) ?: return AssistantIntentResolution(null,
            "Choisis l’objectif avec « + Contexte » ou donne son nom exact pour vérifier sa nouvelle cible.")
        AssistantCompositeTarget.resolve(original, expected, value, world)?.let { return it }
        val canonical = targetFromEvidence(expected, value, original) ?: return AssistantIntentResolution(null,
            "La valeur et l’unité doivent correspondre à la mesure de cet objectif. Rien n’est modifié.")
        return target(expected, canonical, world)
    }

    val BODY_METRICS = setOf("weight", "fat", "fat_pct", "body_fat", "muscle", "muscle_pct", "water", "water_pct", "waist")
}
