package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
fun PerformanceReferences(review: PerformanceReview, metric: PerformanceMetric, key: ExerciseLoad) {
    val unit = metric.unit + if (key.perSide) " par côté" else ""
    fun formatted(p: PerformancePoint?) =
        p?.value?.let { "${number(it)} $unit · ${date(p.at)}" } ?: "Inconnu"
    Panel("Repères datés · ${metric.label}") {
        Text("Dernier résultat brut", style = MaterialTheme.typography.titleSmall)
        Text(formatted(review.latest), Modifier.testTag("reference-latest"))
        review.latest
            ?.takeIf { it.value == null }
            ?.let {
                Empty("${date(it.at)} · résultat incomplet pour cet indicateur.")
            }
        Text("Meilleur historique", style = MaterialTheme.typography.titleSmall)
        Text(formatted(review.bestHistorical), Modifier.testTag("reference-historical"))
        Text("Meilleur des 28 derniers jours", style = MaterialTheme.typography.titleSmall)
        Text(formatted(review.bestRecent), Modifier.testTag("reference-recent"))
        Empty(
            "Records de cet indicateur en contexte habituel avec technique confirmée, à la charge choisie. Le nombre de séries et les repos peuvent différer. Un record historique ne mesure pas votre niveau actuel."
        )
        Empty(
            "Ces repères couvrent l’historique et les 28 derniers jours, indépendamment du filtre de la courbe."
        )
    }
    Panel("Comparaison récente") {
        val comparable = review.comparable
        if (comparable == null) {
            Text("Comparaison indisponible", Modifier.testTag("reference-comparable"))
            Empty(
                "Il faut au moins trois séances distinctes de même prescription dans les 28 derniers jours : même matériel, charge, nombre de séries, cible, tempo, repos et côté, en contexte habituel avec technique confirmée. Le dernier résultat doit être connu et comparable."
            )
        } else {
            Text(
                "Médiane : ${number(comparable.median)} $unit",
                Modifier.testTag("reference-comparable"),
                style = MaterialTheme.typography.titleMedium,
            )
            Empty(
                "${comparable.points.size} séances · du ${date(comparable.points.first().at)} au ${date(comparable.points.last().at)}"
            )
            Text(
                "Écart du premier au dernier repère : ${if (comparable.change > 0) "+" else ""}${number(comparable.change)} $unit"
            )
            TrendChart(comparable.points.map { Point(it.at, it.value!!) })
            if (!comparable.restsKnown)
                Empty(
                    "Repos réels partiellement inconnus : seuls les repos prescrits et les repos déclarés disponibles sont comparés."
                )
            Empty(
                "Description des résultats observés ; cet écart ne prédit pas votre prochaine performance."
            )
        }
    }
    Panel("Référence de travail") {
        val ref = review.workingReference
        if (ref == null)
            Empty("Aucune séance avec dose complète, technique et marge confirmées à cette charge.")
        else {
            Text("${date(ref.at)} · ${ref.key.load.label()}")
            ref.target?.let { t ->
                Text(
                    "${t.sets} séries · " +
                        listOfNotNull(
                                t.reps?.let { "$it rép." },
                                t.seconds?.let { "$it s" },
                                t.distanceM?.let { "${number(it)} m" },
                            )
                            .joinToString(" · ") +
                        if (t.perSide) " par côté" else ""
                )
                Empty("Repos prescrit : ${t.rest} s · tempo : ${t.tempo}")
            }
            Empty(
                "Référence datée, y compris lors d’une prise de repères ou d’une reprise. Son ancienneté et les contraintes du jour restent à vérifier avant de la réutiliser."
            )
        }
        review.e1rm?.let { estimate ->
            HorizontalDivider()
            Text("Estimation historique e1RM", style = MaterialTheme.typography.titleSmall)
            Text(
                "${number(estimate.value)} ${if (key.load.kind == LoadKind.PAIR) "kg/main" else "kg"} · ${date(estimate.set.at)}",
                Modifier.testTag("reference-e1rm"),
            )
            Empty(
                "Calcul d’Epley à partir de ${estimate.set.reps} répétitions à ${estimate.set.load.label()}, avec ${estimate.set.rir} répétition(s) en réserve déclarée(s). Ce n’est ni un maximum testé ni une charge à utiliser aujourd’hui."
            )
        }
        Empty("Capacité maximale actuelle : non établie par ces seules données.")
    }
}

@Composable
fun QualityProgressScreen(
    state: Snapshot,
    pack: Pack,
    history: () -> Unit,
    openExercise: (String) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(pack.qualities.first().id) }
    val quality = pack.qualities.firstOrNull { it.id == selected } ?: pack.qualities.first()
    val now = System.currentTimeMillis()
    val review = QualityReview.build(pack, state.input(pack), quality.id, now)
    Page("Suivi par qualité", "Contributions des activités et repères du moteur.") {
        Choose("Qualité suivie", quality.id, pack.qualities.associate { it.id to it.name }) {
            selected = it
        }
        Panel("Stimulus et fatigue") {
            if (review.events.isEmpty()) {
                Empty(
                    "Aucune contribution enregistrée pour cette qualité. Votre capacité et votre fatigue réelle restent inconnues."
                )
            } else {
                Text(
                    "Couverture du stimulus · ${number(review.state.coverage)} / ${number(pack.policy.capCoverage)}",
                    Modifier.testTag("quality-coverage"),
                )
                LinearProgressIndicator(
                    progress = {
                        (review.state.coverage / pack.policy.capCoverage).toFloat().coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Fatigue du modèle · ${number(review.state.fatigue)} / ${number(pack.policy.capFatigue)}",
                    Modifier.testTag("quality-fatigue"),
                )
                LinearProgressIndicator(
                    progress = {
                        (review.state.fatigue / pack.policy.capFatigue).toFloat().coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            Empty(
                "Deux indices calculés, sans unité physiologique. Ils évoluent avec le temps et les activités déclarées. Ils ne sont ni des pourcentages de capacité ni des mesures de récupération."
            )
            Text(
                "Dernier stimulus direct retenu : ${review.state.directAt?.let(::date) ?: "non établi"}"
            )
        }
        Panel("Place dans les prochaines propositions") {
            Text("Indice de priorité du moteur · ${number(review.state.urgency)}")
            Empty(
                "Il combine la couverture du stimulus, les objectifs actifs, leur échéance et le temps depuis les stimuli retenus. Les douleurs, la fatigue, le matériel et les références peuvent ensuite écarter une séance."
            )
            if (review.goals.isEmpty())
                Empty("Aucun objectif actif ou d’entretien pour cette qualité.")
            review.goals.forEach { goal ->
                Text("${goal.name} · ${goalLabel(goal.status)} · priorité ${number(goal.priority)}")
                goal.deadline?.let { Empty("Échéance : ${date(it)}") }
            }
            Empty(
                "Cet indice sert au choix d’une séance ; il ne crée aucun rattrapage obligatoire."
            )
        }
        Panel("Résultats par mouvement") {
            if (review.exercises.isEmpty())
                Empty("Aucune série de travail disponible pour une comparaison par mouvement.")
            review.exercises.forEach { id ->
                val e = pack.exercises.first { it.id == id }
                Secondary("Suivre ${e.fr}") { openExercise(id) }
            }
            Empty("Les résultats de mouvements, charges et matériels différents restent séparés.")
        }
        Panel("Activités contributrices") {
            review.events.takeLast(20).asReversed().forEach { event ->
                Text(
                    "${date(event.activity.at)} · ${event.activity.sport}",
                    style = MaterialTheme.typography.titleSmall,
                )
                Empty(
                    "Contexte : ${contextLabel(event.activity.context)} · ${if (event.direct) "stimulus direct retenu" else "contribution partielle ou indirecte"}"
                )
                Text(
                    "Stimulus à cette date : ${number(event.stimulus)} · fatigue : ${number(event.fatigue)}"
                )
                if (event.activity.rpe == null && event.activity.sets.isEmpty())
                    Empty("Effort non renseigné : contribution prudente du modèle.")
                HorizontalDivider()
            }
            if (review.events.isEmpty()) Empty("Aucune activité contributrice enregistrée.")
            if (review.events.size > 20)
                Empty(
                    "Les 20 dernières activités sont affichées ; le calcul utilise tout l’historique."
                )
            Secondary("Consulter et corriger le journal", history)
        }
    }
}
