package com.programmesport.adaptive

// Revue explicite des propositions et mémoire paginée : la V2 expose les faits avant
// confirmation, sans modifier les intentions ni leur provenance.

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.programmesport.*

@Composable
internal fun AssistantReviewDialog(proposal:AssistantProposal,goals:List<Goal>,dismiss:()->Unit,confirm:(AssistantProposal)->Unit) {
    var reviewed by remember(proposal) {mutableStateOf(proposal)}
    FormDialog("J’ai compris",dismiss) {
        if (reviewed.intents.isEmpty()) {
            Empty("Rien ne sera enregistré : je n'ai rien extrait d'assez sûr de votre message.")
            proposal.issues.forEach { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Secondary("Reformuler") { dismiss() }
            return@FormDialog
        }
        SignatureSurface(SignatureTone.WARM, Modifier.testTag("assistant-review-summary-v2")) {
            Overline("Avant d’enregistrer")
            Text("${reviewed.intents.size} proposition${if(reviewed.intents.size>1) "s" else ""} à relire", style=MaterialTheme.typography.headlineSmall)
            Text("Vérifiez les faits ci-dessous. Seule votre confirmation permettra leur enregistrement.", style=MaterialTheme.typography.bodyMedium)
        }
        reviewed.intents.forEachIndexed {index,intent ->
            // Compact, field-by-field rendering of what was actually extracted, so the review
            // states the facts instead of a single opaque line (points 5 and 7 of the recette).
            ExtractedFacts(intent, goals)
            if (intent is AssistantIntent.PainReport) {
                FilterChip(intent.redFlag,{
                    reviewed=reviewed.copy(intents=reviewed.intents.mapIndexed {i,value ->
                        if(i==index) intent.copy(redFlag=!intent.redFlag) else value
                    })
                },label={Text("Signal d’alerte : thorax, malaise, signe neurologique ou douleur brutale sévère")})
                if(intent.redFlag) Empty("Interrompez l’effort et demandez une évaluation médicale. En urgence en France : 15 ou 112.")
            }
        }
        Panel("Vous gardez la main") {
            Empty("La provenance restera « déclaré via assistant ». Vous pourrez corriger ces données depuis leurs écrans habituels.")
            ExplainedAction("Tout enregistrer", proposal.issues, Modifier.fillMaxWidth()) { confirm(reviewed) }
            OutlinedButton(dismiss,Modifier.fillMaxWidth()) {Text("Modifier")}
        }
    }
}

/** One compact block per intent: every field that was extracted, and an explicit mention of
 *  what is missing rather than a silent blank. */
@Composable
private fun ExtractedFacts(intent: AssistantIntent, goals: List<Goal>) {
    val rows: List<Pair<String, String>> = when (intent) {
        is AssistantIntent.RunningGoal -> {
            val request = intent.request
            val km = java.math.BigDecimal.valueOf(request.distanceM / 1000)
                .stripTrailingZeros().toPlainString().replace('.', ',')
            listOf(
                "Type" to "Objectif de course chronométré",
                "Distance" to "$km km",
                "Temps cible" to (request.targetSeconds?.let { RunningGoals.durationLabel(it) } ?: "non précisé"),
                "Allure cible" to (request.secondsPerKm?.let { RunningGoals.paceLabel(it) } ?: "calculable dès que le temps sera précisé"),
                "Plan d’entraînement" to if (intent.planRequested) "demandé" else "non demandé",
            )
        }
        is AssistantIntent.PainReport -> listOf(
            "Type" to "Douleur déclarée",
            "Zone" to intent.zone,
            "Côté" to (intent.side.takeIf { it != "unknown" } ?: "non précisé"),
            "Intensité" to (intent.intensity?.let { "$it/10" } ?: "non précisée"),
        )
        is AssistantIntent.CompletedActivity -> listOf(
            "Type" to "Séance réalisée",
            "Sport" to assistantSportLabel(intent.sport),
            "Quand" to assistantCompletedDate(intent),
            "Distance" to (intent.distanceM?.let { "${number(it / 1000)} km" } ?: "non précisée"),
            "RPE" to (intent.rpe?.let { number(it) } ?: "non précisé"),
        )
        is AssistantIntent.PlannedActivity -> listOf(
            "Type" to "Séance prévue",
            "Sport" to assistantSportLabel(intent.sport),
            "Quand" to (intent.at?.let(::date) ?: "non précisé"),
        )
        is AssistantIntent.Measurement -> listOf(
            "Type" to "Mesure déclarée",
            intent.metric to "${number(intent.value)} ${intent.unit}",
            "Date" to (intent.at?.let(::date) ?: "maintenant"),
        )
        else -> listOf("Proposition" to intentLabel(intent, goals))
    }
    Surface(shape=RoundedCornerShape(24.dp), color=MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
            rows.forEachIndexed { index, (label, value) ->
                Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = if(index==0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                }
            }
        }
    }
}

/** A source date without a known hour must not acquire a displayed midnight. */
private fun assistantCompletedDate(intent:AssistantIntent.CompletedActivity):String {
    val at=intent.at ?: return "maintenant"
    return if(intent.dateOnly) java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy",java.util.Locale.FRENCH)) + " · heure inconnue"
    else date(at)
}

private fun intentLabel(intent:AssistantIntent,goals:List<Goal>):String=when(intent) {
    is AssistantIntent.AdaptedSessionRequest -> "Séance adaptée demandée" +
        (if (intent.sameDay) " pour aujourd'hui" else "") +
        " · contraintes : " + intent.constraints.joinToString {
            (BodyLocation.zones[it.zone] ?: it.zone) + (it.side.takeIf { side -> side != "unknown" }?.let { side -> " $side" } ?: "")
        }.ifBlank { "aucune" } +
        " · aucune écriture au journal"
    is AssistantIntent.ProgramCreate -> "Créer le programme « ${intent.title} »"+
        (intent.description?.let {" · $it"} ?: "")+
        " · Nouveaux objectifs sans cible chiffrée : ${intent.newGoals.joinToString().ifEmpty {"aucun"}}"+
        " · Rattacher : ${intent.existingGoals.joinToString {it.name}.ifEmpty {"aucun"}}"
    is AssistantIntent.ProgramIdUpdate -> "Programme ${intent.expected.title} · mise en pause (historique et objectifs conservés)"
    is AssistantIntent.GoalIdUpdate -> "Objectif ${goals.find {it.id==intent.id}?.name ?: intent.id} · ${goalLabel(intent.status)}"
    is AssistantIntent.Measurement -> "${intent.metric} : ${number(intent.value)} ${intent.unit} · ${intent.at?.let(::date) ?: "maintenant"}"
    is AssistantIntent.PainReport -> "Douleur déclarée : ${intent.zone} ${intent.side} · ${intent.intensity?.let {"$it/10"} ?: "intensité inconnue"} · ${intent.at?.let(::date) ?: "maintenant"} · sans diagnostic"
    is AssistantIntent.PlannedActivity -> "${assistantSportLabel(intent.sport)} prévue${intent.at?.let {" · ${date(it)}"} ?: ""}${if(intent.light) " · légère" else ""}"
    is AssistantIntent.CompletedActivity -> "${assistantSportLabel(intent.sport)} réalisée · ${intent.at?.let(::date) ?: "maintenant"}${if(intent.dateOnly) " · heure inconnue" else ""}${intent.distanceM?.let {" · ${number(it/1000)} km"} ?: " · distance inconnue"}${intent.rpe?.let {" · RPE ${number(it)}"} ?: " · RPE inconnu"}"
    is AssistantIntent.FreeGoal -> "Nouvel objectif libre : ${intent.name}${intent.target?.let { " · ${number(it)} ${intent.unit}" } ?: " · sans cible chiffrée"}"
    is AssistantIntent.RunningGoal -> "Objectif de course : ${number(intent.request.distanceM / 1000)} km" +
        (intent.request.targetSeconds?.let { " en ${RunningGoals.durationLabel(it)} · allure ${RunningGoals.paceLabel(intent.request.secondsPerKm!!)}" }
            ?: " · sans chrono cible")
    is AssistantIntent.GoalStatement -> "Nouvel objectif proposé : ${intent.text}"
    is AssistantIntent.GoalUpdate -> "Modifier l’objectif « ${intent.query} »"+
        (intent.status?.let {" · ${goalLabel(it)}"} ?: "")+
        (intent.priority?.let {" · priorité ${ProgrammingPriority.from(it).label}"} ?: "")
}

/**
 * Le relais Cloud IA : ce qui existe réellement, et ce qui n'existe pas.
 *
 * ## Le faux bouton retiré
 *
 * Cette carte annonçait « Relais Cloud non disponible », expliquait qu'aucun fournisseur ni
 * transport n'était configuré — puis proposait quatre boutons et un champ pour régler un
 * plafond de dépense mensuel. Le plafond était bien écrit dans un registre chiffré durable,
 * et **absolument rien ne le lisait** : `AssistantGateway.configureCloud` n'a aucun appelant
 * de production, donc `inspect` rend `CLOUD_DISABLED` pour toute opération cloud, quel que
 * soit le plafond. Régler un nombre que personne ne lit est la définition d'un faux bouton,
 * et l'audit de recette en demandait précisément la suppression.
 *
 * ## Ce qui reste, et pourquoi
 *
 * Le registre (`CloudBudgetLedger`), le portail d'autorisations (`AssistantGateway`), les
 * réservations et le règlement des coûts sont implémentés et testés. Ils ne sont pas
 * décoratifs : ce sont les pièces qu'un transport futur réutilisera telles quelles. Ce qui
 * manque est nommé ici, et `tools/check_cloud_activation.py` fait échouer la CI si un appel
 * d'activation apparaît un jour sans décision explicite.
 */
internal fun assistantSportLabel(sport:String):String=when(sport) {
    "run" -> "Course"
    "bike" -> "Vélo"
    "swim" -> "Natation"
    "walk" -> "Marche"
    "strength" -> "Musculation"
    "mobility" -> "Mobilité"
    "other" -> "Autre sport"
    else -> sport
}

@Composable
internal fun AssistantMemoryPanel(repo:Repository,query:MemoryQuery) {
    var offset by rememberSaveable(query) {mutableIntStateOf(0)}
    var entries by remember(query) {mutableStateOf<List<Entry>>(emptyList())}
    var loading by remember(query) {mutableStateOf(true)}
    var failed by remember(query) {mutableStateOf(false)}
    var retry by remember {mutableIntStateOf(0)}
    LaunchedEffect(query,offset,retry) {
        loading=true;failed=false
        try {entries=repo.retrieveMemory(query.copy(limit=21,offset=offset))}
        catch(e:kotlinx.coroutines.CancellationException) {throw e}
        catch(_:Exception) {failed=true;entries=emptyList()}
        finally {loading=false}
    }
    Panel("Mémoire retrouvée") {
        SignatureSurface(SignatureTone.CALM) {
            Icon(SportIcons.Search, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
            Text(query.text.ifBlank {"Tous les faits correspondant aux filtres"}, style=MaterialTheme.typography.titleLarge)
            query.distanceM?.let {Empty("Distance recherchée : environ ${number(it/1000)} km (±5 %).")}
            if(query.from > -62135596800000L) Empty("Depuis le ${date(query.from)}")
            if(query.until < 253402300799999L) Empty("Jusqu’au ${date(query.until)}")
            Text("Page ${offset/20+1} · journal local", style=MaterialTheme.typography.labelMedium)
        }
        when {
            loading -> {LinearProgressIndicator(Modifier.fillMaxWidth());Empty("Lecture du journal local…")}
            failed -> {Empty("Lecture indisponible ; aucune donnée modifiée.");Secondary("Réessayer la recherche") {retry++}}
            else -> {
                if(entries.isEmpty()) Empty("Aucun fait correspondant sur cette page.")
                entries.take(20).forEach {entry ->
                    Surface(shape=RoundedCornerShape(22.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(memoryLabel(entry),style=MaterialTheme.typography.bodyLarge)
                            Text(date(entry.at),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                            Empty("Source : journal local · référence ${entry.entity.take(12)}")
                        }
                    }
                }
                if(offset>0) Secondary("Faits plus récents") {offset=(offset-20).coerceAtLeast(0)}
                if(entries.size>20) Secondary("Faits plus anciens") {offset+=20}
                Empty("Page ${offset/20+1} · les faits plus anciens restent conservés.")
            }
        }
    }
}

/**
 * Installer, vérifier, choisir un modèle local — sans qu'aucune ligne ne nomme un modèle.
 *
 * Tout ce que cette carte affichait était écrit en dur : « Gemma 4 E4B installé », « 3,66 Go »,
 * « Télécharger Gemma 4 E4B », « Importer un fichier .litertlm », et jusqu'au préfixe de
 * l'empreinte. Un second candidat aurait menti dans six libellés avant même d'être essayé.
 * Tout vient désormais de la carte du modèle choisi ([com.programmesport.LocalModelCard]).
 */
/** Une taille lisible : les mégaoctets tant qu'on est en dessous du gigaoctet. Un modèle de
 *  584 Mo affiché « 0,57 Go » perd exactement ce qui le distingue de celui de 3,66 Go. */
internal fun humanBytes(bytes: Long): String =
    if (bytes >= 1024L * 1024 * 1024) "${number(bytes / (1024.0 * 1024.0 * 1024.0))} Go"
    else "${number(bytes / (1024.0 * 1024.0))} Mo"
