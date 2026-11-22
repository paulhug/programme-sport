package com.programmesport.adaptive

import com.programmesport.*

/** Navigation into owner flows only. No password, SDK permission, file URI or setting is an argument. */
internal object AssistantManualHandoffs {
    private fun flat(text: String) = AssistantSignals.flatten(text)
    private fun word(text: String, alternatives: String) = Regex("\\b(?:$alternatives)\\b").containsMatchIn(text)
    private val credential = Regex("(?i)mot\\s+de\\s+passe|\\b(?:mdp|password|passphrase|secret|token|jeton|cle|clé)\\b|api\\s*key")
    private val location = Regex("(?i)(?:content|file)://\\S+|[A-Za-z]:[\\\\/]\\S+|(?:^|\\s)/[^\\s]+|(?:\\.\\.?/|~/)\\S+|\\b(?:[\\w.-]+/){2,}[\\w.-]+|\\S+/\\S+\\.(?:psbackup|pshealth|gpx|tcx|fit|csv|json|zip|db|sqlite|key|pem|p12)\\b|\\b(?:dans|vers|chemin|dossier|fichier)\\s*[:=]?\\s+\\S+/\\S+")
    // A bare d/m/yyyy after a civil-date preposition is not a relative file path.
    // Explicit destinations, URI schemes, suffixes and credentials keep their existing protection.
    private fun civilDate(text:String, match:MatchResult):Boolean {
        if(!Regex("[0-9]{1,2}/[0-9]{1,2}/[0-9]{4}").matches(match.value))return false
        if(text.getOrNull(match.range.last+1)?.isWhitespace()==false)return false
        val prefix=flat(text.take(match.range.first))
        if(!Regex("\\b(?:au|le)\\s*$").containsMatchIn(prefix))return false
        if(!word(prefix,"seance|entrainement|objectif|ambition|cible|echeance|repos"))return false
        if(word(prefix,"ouvre|ouvrir|copie|copier|fichier|dossier|chemin|destination|sauvegarde|sauvegarder|backup|export|exporte|exporter"))return false
        val parts=match.value.split('/').map(String::toInt)
        return runCatching {java.time.LocalDate.of(parts[2],parts[1],parts[0])}.isSuccess
    }
    private fun privateLocation(text:String)=location.findAll(text).any {!civilDate(text,it)}
    fun sensitive(text: String): Boolean =
        credential.containsMatchIn(text) || privateLocation(text) ||
            Regex("(?i)\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|bpm|kcal|mmhg|pas|steps|ms|km)\\b|[-+]?\\d{1,2}[.,]\\d{3,}\\s*[,; ]\\s*[-+]?\\d{1,3}[.,]\\d{3,}").containsMatchIn(text)

    private fun destination(kind: String, explanation: String, label: String, location: String,
        id: String? = null) = AssistantIntentResolution(AssistantExecutableIntent.Destination(AssistantNavigation(kind, id)),
        explanation + " Aucun export, import, accord ou changement de réglage n’est exécuté par cette réponse.",
        listOf("Flux propriétaire : $location.", "Tu choisis et confirmes dans cet écran ; le retour peut être annulé sans appliquer cette demande."), label)

    fun resolve(text: String, selected: AssistantContextSelection? = null): AssistantIntentResolution? {
        // Secret contents and a file extension inside a destination cannot choose the operation.
        val beforeSecret = credential.find(text)?.let { text.take(it.range.first) } ?: text
        val settingsLabel = Regex("(?i)\\bassistant\\s*/\\s*ia\\b")
        val namedAssistantSettings = settingsLabel.containsMatchIn(beforeSecret)
        val prefix = settingsLabel.replace(beforeSecret, "Assistant IA")
        val clean = flat(location.replace(prefix) {if(civilDate(prefix,it))it.value else " destination privée "})
        if(Regex("^pourquoi\\b").containsMatchIn(clean) &&
            !credential.containsMatchIn(text) && !privateLocation(text))return null
        val export = word(clean, "sauvegarde|sauvegarder|backup|export|exporte|exporter|restaure|restaurer|restauration") ||
            word(clean, "copie") && word(clean, "journal|donnees|application")
        val health = word(clean, "sante|health|healthconnect")
        val settings = word(clean, "parametres|reglages|confidentialite|permissions?|autorisations?|consentement|acces")
        val command = word(clean, "ouvre|ouvrir|affiche|afficher|veux|voudrais|souhaite|aide|comment|autorise|autoriser|active|activer|desactive|desactiver|revoque|revoquer|retire|retirer|coupe|arrete|arret|empeche|partage|partager|bloque|interdis|refuse|permission|autorisations?|reglages|parametres")
        val ai = word(clean, "assistant|ia|modele|modeles|gemma|nano")
        val privacy = command && (health && (settings || word(clean, "autorise|active|desactive|revoque|retire|partage|partager")) ||
            ai && (settings || namedAssistantSettings || word(clean, "locale|local|ligne|active|activer|desactive|desactiver|coupe|arrete")))
        if (!export && !privacy) return if (credential.containsMatchIn(text) || privateLocation(text))
            AssistantIntentResolution(null, "Saisis les mots de passe, clés et destinations privées uniquement dans leur formulaire propriétaire. Aucun contenu sensible n’est envoyé au modèle ni repris dans ce fil.") else null
        if (Regex("\\b(?:ne|n)\\b.*\\b(?:ouvre|ouvrir|exporte|exporter|sauvegarde|sauvegarder|lance)\\b.*\\b(?:pas|jamais)\\b").containsMatchIn(clean))
            return AssistantIntentResolution(null, "Aucun flux n’est ouvert et aucune opération n’est lancée.")
        if (Regex(";|\\b(?:puis|ensuite)\\b|\\bet\\s+(?:deplace|reporte|modifie|remplace|raccourcis|supprime|efface|cree|demarre|sauvegarde|exporte|ouvre|active|autorise|prevois|mets)\\b").containsMatchIn(clean))
            return AssistantIntentResolution(null, "Cette demande mélange un flux manuel de confidentialité/export et une autre action. Prépare-les séparément ; rien n’est appliqué.")
        if (export) {
            if (word(clean, "gpx|parcours|itineraire|traces?")) {
                if (word(clean, "trace|traces") && !word(clean, "gpx|parcours|itineraire"))
                    return AssistantIntentResolution(null, "Une trace Outdoor et une sauvegarde globale suivent des flux différents. La sauvegarde unifiée n’inclut pas les points des traces. Précise le parcours ou ouvre Outdoor pour choisir sa trace.",
                        followUps = listOf(AssistantActions.ask("Choisir dans Outdoor", "Ouvre l’export d’un parcours GPX")))
                val source = selected?.takeIf { it.kind == "route" && !it.id.isNullOrBlank() }
                return destination(if (source == null) "routes" else "route",
                    "Ouvre le parcours dans Outdoor, puis utilise son export GPX manuel. Les coordonnées restent dans ce flux propriétaire ; aucun fichier n’est créé ici.",
                    if (source == null) "Choisir le parcours à exporter" else "Ouvrir ce parcours pour l’export", "Outdoor → parcours → export GPX", source?.id)
            }
            if (word(clean, "tcx|fit|strava|garmin")) return AssistantIntentResolution(null,
                "Précise le format et la source. L’export de sauvegarde chiffrée n’est pas un export TCX/FIT ; aucun format ou transfert n’est choisi à ta place.")
            if (word(clean, "csv")) return destination("data-management",
                "Ouvre Gestion des données, puis choisis toi-même « Exporter un CSV non chiffré ». Le format et la destination restent à confirmer dans ce flux.",
                "Ouvrir l’export CSV manuel", "Paramètres → gestion des données → export CSV")
            val healthOnly = health && !word(clean, "journal|ensemble|tout|toutes")
            return destination("backup",
                if (healthOnly) "Ouvre Sauvegarde et restauration, puis « Plus d’options » → « Santé uniquement » si c’est ton choix. Le périmètre, le mot de passe et le fichier se choisissent dans cet écran."
                else "Ouvre Sauvegarde et restauration. Choisis le périmètre, saisis le mot de passe dans le formulaire privé puis choisis le fichier avec le sélecteur Android. Le reçu n’apparaît qu’après l’opération propriétaire.",
                "Ouvrir la sauvegarde manuelle", "Paramètres → sauvegarde et restauration")
        }
        if (ai || word(clean, "pour toi|pour l assistant|pour le modele")) return destination("assistant-settings",
            "Ouvre Assistant / IA. Tu peux y choisir l’IA locale et l’accès aux archives Santé avec les interrupteurs manuels. Un accord Santé local ne vaut pas consentement à un service en ligne.",
            "Ouvrir les réglages de l’Assistant", "Paramètres → Assistant / IA")
        if (word(clean, "health connect|healthconnect")) return destination("health-connect-permissions",
            "Ouvre la connexion Health Connect. Lis les familles proposées et demande toi-même les autorisations dans son écran. Aucune permission Android ni lecture/import n’est lancé par l’Assistant.",
            "Ouvrir Health Connect", "Sources → Health Connect")
        if (word(clean, "samsung")) return destination("samsung-permissions",
            "Ouvre la connexion Samsung Health. Les autorisations et le choix d’import restent des gestes manuels dans cet écran.",
            "Ouvrir Samsung Health", "Sources → Samsung Health")
        if (word(clean, "sources?|connexions?|connecteurs?")) return destination("sync",
            "Ouvre les connexions Santé pour choisir la source. Les demandes d’autorisations et les imports restent des gestes manuels dans l’écran choisi.",
            "Choisir la source Santé", "Sources et connexions")
        return AssistantIntentResolution(null,
            "Veux-tu régler l’accès de l’Assistant aux archives déjà présentes, ou les autorisations de la source Santé ? Aucun accord n’a été donné.",
            followUps = listOf(AssistantActions.ask("Accès Santé de l’Assistant", "Ouvre les réglages d’accès Santé de l’Assistant"),
                AssistantActions.ask("Autorisations des sources", "Ouvre les autorisations des sources Santé")))
    }

    /** The transcript retains the navigation intention only; the draft is untouched before admission. */
    fun canonicalText(original: String, resolution: AssistantIntentResolution): String {
        return when ((resolution.intent as? AssistantExecutableIntent.Destination)?.navigation?.kind) {
            "backup" -> "Ouvre le flux manuel de sauvegarde et restauration."
            "data-management" -> "Ouvre la gestion des données pour exporter un CSV."
            "assistant-settings" -> "Ouvre les paramètres de confidentialité de l’Assistant."
            "health-connect-permissions" -> "Ouvre les autorisations Health Connect."
            "samsung-permissions" -> "Ouvre les autorisations Samsung Health."
            "sync" -> "Ouvre les autorisations des sources Santé."
            "route", "routes" -> "Ouvre l’export manuel d’un parcours GPX."
            else -> when {
                resolution.followUps.isNotEmpty() && word(flat(original), "sante|health|acces") -> "Je veux gérer l’accès Santé."
                word(flat(original), "pas|jamais") -> "Ne lance pas de sauvegarde automatiquement."
                else -> "Demande de flux manuel à préciser ; informations sensibles réservées au formulaire propriétaire."
            }
        }
    }
}
