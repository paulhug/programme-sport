package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathSeal
import com.programmesport.chemin.c7.*
import com.programmesport.experience.ambition.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Pure projection of a consistent canonical read. No note is interpreted and no document is retimed. */
internal object AmbitionRevisionBinding {
    fun scene(read: HeldPathRead, proposed: PathProject?, assessment: PathRevisionEngine.Assessment?): AmbitionRevisionScene {
        val zone = zone(read)
        val protocolNames = read.facts.pack.tests.associate { it.id to it.name }
        val proposal = assessment?.proposal
        val held = read.current
        val reconfirmation = if (held != null && proposed != null && assessment?.kind == PathRevisionKind.STABLE)
            HeldPathReconfirmation.review(held, requireNotNull(read.before), proposed, read.facts,
                requireNotNull(read.goal.heldPath).packFingerprint) else null
        val canReconfirm = reconfirmation?.admissible == true
        require(held == null || assessment != null) { "L'état du chemin adopté doit être évalué depuis les faits actuels." }
        val stage = when {
            held == null && proposed?.seal != PathSeal.REFUSED -> AmbitionRevisionStage.NO_HELD_PATH
            held == null -> AmbitionRevisionStage.UNAVAILABLE
            assessment?.kind == PathRevisionKind.SAFETY_HOLD -> AmbitionRevisionStage.SAFETY_HOLD
            assessment?.kind == PathRevisionKind.UNAVAILABLE || assessment?.criticFindings?.isNotEmpty() == true -> AmbitionRevisionStage.UNAVAILABLE
            proposal != null -> AmbitionRevisionStage.PROPOSAL
            else -> AmbitionRevisionStage.CURRENT
        }
        val canAdopt = if (held == null) proposed != null && proposed.seal != PathSeal.REFUSED
            else proposal?.recomposed != null && proposal.criticFindings.isEmpty()
        val changes = buildList {
            proposal?.changedSessions?.forEach { diff -> add(when (diff.kind) {
                DiffKind.ADDED -> "Une séance candidate est proposée en plus, sans placement automatique."
                DiffKind.REMOVED -> "Une séance candidate est retirée de la proposition actuelle."
                DiffKind.CHANGED -> "La prescription ou les conditions d'une séance candidate ont changé."
            }) }
            proposal?.changedChapters?.forEach { diff -> add(when (diff.kind) {
                DiffKind.ADDED -> "Chapitre proposé en plus : ${diff.titleFr}."
                DiffKind.REMOVED -> "Chapitre retiré de la proposition : ${diff.titleFr}."
                DiffKind.CHANGED -> "Critères du chapitre actualisés : ${diff.titleFr}."
            }) }
            if (proposal?.changedMilestones?.isNotEmpty() == true)
                add("Les jalons conditionnels diffèrent ; aucun jalon n'est déclaré atteint par cette lecture.")
            if (held != null && proposed != null && held.seal != proposed.seal)
                add("Couverture du chemin : ${CoverageSeal.valueOf(held.seal.name).labelFr} → ${CoverageSeal.valueOf(proposed.seal.name).labelFr}.")
        }.distinct()
        val history = read.history.map { entry ->
            AmbitionRevisionHistoryScene(entry.recordedAt, date(entry.recordedAt, zone),
                displayText(entry.decision.whyFr), when (entry.decision.decision) {
                    PathDecision.ADOPT -> "Chemin adopté après validation."
                    PathDecision.KEEP_CURRENT -> "Chemin adopté conservé ; proposition refusée."
                    PathDecision.RECONFIRM_CURRENT -> "Même contenu de chemin relu et confirmé avec les faits actuels."
                }, entry.decision.refs.map { sourceLabel(it.kind, it.id, it.at, read, zone) }.distinct())
        }
        return AmbitionRevisionScene(read.goal.id, read.goal.name, stage, when (stage) {
            AmbitionRevisionStage.NO_HELD_PATH -> "L'ambition est enregistrée ; aucun document de chemin n'a encore été adopté."
            AmbitionRevisionStage.CURRENT -> if (canReconfirm) "Le contenu du chemin reste inchangé ; une reconfirmation volontaire avec les faits relus est possible."
                else "Le chemin adopté est conservé ; aucune nouvelle décision n'est proposée depuis les faits relus."
            AmbitionRevisionStage.PROPOSAL -> "De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle."
            AmbitionRevisionStage.SAFETY_HOLD -> "Une douleur ou restriction active suspend immédiatement les candidates incompatibles."
            AmbitionRevisionStage.UNAVAILABLE -> "Le moteur ne fournit pas de révision admissible depuis les références actuelles."
        }, held?.let { version(historicalGoal(read, it), it, "Chemin adopté · document conservé", zone, protocolNames) },
            proposed?.takeIf { held == null || proposal != null || canReconfirm }?.let {
                version(read.goal, it, if (canReconfirm) "Même contenu · contexte actuel à confirmer" else "Proposition calculée avec les faits actuels", zone, protocolNames)
            },
            proposal?.causes.orEmpty().map { cause -> AmbitionRevisionCauseScene(displayText(cause.natureFr),
                if (cause.kind == RevisionChangeKind.METHOD_QUALIFIED) "Qualification observée le ${date(cause.at, zone)} ; date initiale non fournie" else "Fait daté du ${date(cause.at, zone)}", cause.references.map { sourceLabel(it.kind, it.id, it.at, read, zone) }.distinct()) },
            changes.map(::displayText), history, canAdopt, held != null && proposal != null && proposal.criticFindings.isEmpty(),
            if (stage == AmbitionRevisionStage.SAFETY_HOLD)
                "Garder le document adopté ne lève pas les restrictions. Les activités déjà planifiées ne sont ni supprimées ni remplacées ; elles repassent les gardes au lancement."
            else assessment?.reasonsFr?.takeIf { stage == AmbitionRevisionStage.UNAVAILABLE }?.joinToString(" ")?.let(::displayText),
            listOf("Le chemin adopté garde sa date et ses références. Ses anciennes candidates sont documentaires ; elles ne sont pas lancées depuis cette comparaison.",
                "Aucune activité existante n'est ajoutée, remplacée ou supprimée par cette révision.",
                "Position dans le chapitre, trajectoire et écart à la cible non calculés.") +
                assessment?.criticFindings.orEmpty().map(::displayText) + reconfirmation?.reasonsFr.orEmpty().map(::displayText),
            canPrepareReconfirmation = canReconfirm)
    }

    /** Current evidence and the held document are different things. Only fresh authenticated candidates may be placed. */
    fun page(read: HeldPathRead, fresh: PathProject, currentPage: AmbitionPageScene, exact: PathProject = fresh): AmbitionPageScene {
        com.programmesport.chemin.c6.AmbitionProtocols.selections(read.goal, read.facts)
        val held = read.current
        val zone = java.time.ZoneId.of(read.facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id)
        val canonical = com.programmesport.programme.CanonicalProgramContext.read(read.goal.id, read.facts, zone)
        val assessment = held?.let { com.programmesport.programme.CanonicalProgramContext.assess(canonical,
            it, requireNotNull(read.before), read.facts, read.refusedProposalIds) }
        val comparison = scene(read, fresh, assessment)
        val history = comparison.history.map { RevisionEntry(it.at, it.causeFr, it.decisionFr) }
        val historyNotice = if (history.isEmpty()) "Aucune décision de chemin n'est enregistrée. Les anciennes notes ne constituent pas un historique de révision."
            else "Décisions lues depuis les événements canoniques du journal ; la date de modification de l'objectif ne sert pas de preuve de révision."
        if (held == null) return currentPage.copy(revision = comparison, revisions = history,
            revisionsNoticeFr = historyNotice)
        val documentGoal = historicalGoal(read, held)
        val document = AmbitionPageScenes.read(documentGoal, held.canonicalRevision, held.at,
            AmbitionPageProjection(documentGoal, held), zone(read), protocolNames = read.facts.pack.tests.associate { it.id to it.name })
        require(document.isCurrent) { "Le document adopté ne peut pas être relu exactement pour cette ambition." }
        val placement = HeldPathPlacement.review(held, requireNotNull(read.before), exact, read.facts,
            requireNotNull(read.goal.heldPath).packFingerprint,
            canonicalHeld = read.goal.heldPath, canonicalReferenceEntries = read.canonicalReferenceEntries)
        val candidates = if (comparison.stage == AmbitionRevisionStage.UNAVAILABLE) emptyList() else
            currentPage.path.sessions.filter { session -> placement.candidates.any { it == session.candidate } }
        val waiting = if (candidates.isEmpty() && document.path.sessions.isNotEmpty())
            "Les candidates du document adopté ne sont pas proposées au placement avec ces faits. Relis la comparaison ; aucune ancienne séance n'est déplacée implicitement."
            else document.path.waitingFr
        val path = document.path.copy(sessions = candidates, waitingFr = waiting, canRequestAdoption = false,
            sealExplanationFr = "Couverture du document de chemin adopté, pas une mesure du niveau personnel ni une levée des restrictions actuelles.",
            sealProvenanceFr = "Document adopté · calcul du ${date(held.at, zone(read))}",
            limitsFr = (document.path.limitsFr + placement.reasonsFr + comparison.limitsFr).map(::displayText).distinct())
        return currentPage.copy(seal = document.seal, sealExplanationFr = path.sealExplanationFr,
            sealProvenanceFr = path.sealProvenanceFr, sharedProjectSeal = document.sharedProjectSeal,
            path = path, cap = document.cap.copy(nextSession = candidates.firstOrNull(),
                chapterPositionFr = "Chapitre du document adopté ; position et passage de critère non mesurés."),
            revisions = history, revisionsNoticeFr = historyNotice, revision = comparison,
            limitsFr = (currentPage.limitsFr + comparison.limitsFr + placement.reasonsFr).map(::displayText).distinct())
    }

    private fun historicalGoal(read: HeldPathRead, project: PathProject): Goal {
        val goal = requireNotNull(read.before?.input?.goals?.singleOrNull { it.id == read.goal.id }) {
            "L'ambition de référence du document adopté n'est pas disponible."
        }
        require(project.ambitions.size == 1 && project.ambitions.single().phrase == goal.name) {
            "Le document adopté ne correspond pas exactement à l'ambition de référence."
        }
        return goal
    }

    private fun version(goal: Goal, project: PathProject, label: String, zone: ZoneId,
        protocolNames: Map<String, String>): AmbitionPathVersionScene {
        val page = AmbitionPageScenes.read(goal, project.canonicalRevision, project.at,
            AmbitionPageProjection(goal, project), zone, protocolNames = protocolNames)
        require(page.isCurrent) { "Le document de chemin ne correspond pas exactement à cette ambition." }
        return AmbitionPathVersionScene(label, "Calculé le ${date(project.at, zone)}",
            page.seal?.let { "Couverture du chemin · ${it.labelFr}" } ?: "Couverture propre à cette ambition non fournie.",
            page.path.chapters, page.path.sessions, page.path.limitsFr.map(::displayText))
    }

    private fun sourceLabel(kind: String, id: String, at: Long?, read: HeldPathRead, zone: ZoneId): String {
        val label = when (kind) {
            "test" -> {
                val test = read.facts.journal.tests.firstOrNull { it.id == id } ?: read.before?.tests?.firstOrNull { it.id == id }
                val protocol = test?.let { result -> read.facts.pack.tests.firstOrNull { it.id == result.protocol && it.version == result.version } }
                protocol?.let { "Test enregistré · ${it.name}" } ?: "Résultat de test enregistré"
            }
            "pain" -> "Déclaration de douleur"
            "settings", "preferences" -> "Disponibilité ou préférences déclarées"
            "equipment" -> "Matériel déclaré"
            "sport_engagement", "engagement" -> "Engagement de planning déclaré"
            "goal" -> "Ambition canonique"
            "goal_program" -> "Programme parent · échéance ou priorité héritée"
            "pack", "method" -> "Catalogue et méthode versionnés"
            "activity", "session" -> "Séance du journal"
            else -> "Fait du journal"
        }
        return label + (at?.let { " · ${date(it, zone)}" } ?: " · date source non fournie")
    }

    private fun zone(read: HeldPathRead) = runCatching { ZoneId.of(read.facts.journal.input.settings.timeZoneId ?: java.time.ZoneId.systemDefault().id) }
        .getOrDefault(ZoneId.of("UTC"))
    private fun date(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).format(DateTimeFormatter.ofPattern("uuuu-MM-dd 'à' HH:mm"))
    /** Display vocabulary only, never a parser or a decision rule. */
    private fun displayText(text: String): String = if (text.contains(
        " : prescription, méthode, exigences ou sources différentes des offres recalculées des solveurs autorisés."))
        "Cette séance a changé : relis la proposition."
    else AmbitionDisplayText.text(text.replace("no_heavy", "pas d'effort intense")
        .replace("no_run", "pas de course").replace("no_impact", "sans impact")
        .replace("no_overhead", "pas d'effort au-dessus de la tête").replace("no_deep_squat", "pas de squat profond")
        .replace("guérison déclarée", "levée déclarée de la douleur"))
}
