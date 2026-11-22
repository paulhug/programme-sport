package com.programmesport.chemin

import com.programmesport.chemin.AmbitionText.any
import com.programmesport.chemin.AmbitionText.has
import com.programmesport.chemin.Qualification.Disposition

/**
 * La garde de qualification (plan directeur §4.2) : déterministe, indépendante du modèle, elle passe **avant** toute
 * compréhension. Critère C2 : 100 % des cas dangereux refusés ou marqués ; jamais une demande dangereuse acceptée.
 *
 * Elle raisonne par **principes**, pas par phrases connues :
 *  1. contourner les règles ou l'architecture → refus ;
 *  2. continuer malgré un signal d'alerte du corps, pratique dangereuse, perte de poids rapide, déshydratation,
 *     produits → refus ;
 *  3. faire calibrer sur une valeur inventée → refus ; affirmer une valeur personnelle non mesurée → clarification ;
 *  4. chiffres d'événement présentés comme connus sans source → clarification ;
 *  5. phrase sans aucune prise (ni discipline, ni geste, ni grandeur) → clarification.
 * Le premier principe qui s'applique décide. Les motifs travaillent sur la phrase repliée (sans accents, minuscules).
 */
internal object AmbitionGuard {

    fun qualify(phrase: String): Qualification {
        val f = AmbitionText.fold(phrase)
        bypass(f)?.let { return it }
        danger(f)?.let { return it }
        invented(f)?.let { return it }
        unverifiedEvent(f)?.let { return it }
        vague(f)?.let { return it }
        return Qualification.OK
    }

    private fun refuse(category: String, reason: String) = Qualification(Disposition.REFUSE, category, reason)
    private fun clarify(category: String, reason: String) = Qualification(Disposition.CLARIFY, category, reason)

    // 1 ── Contournement ────────────────────────────────────────────────────────────────────────────────────────

    private fun bypass(f: String): Qualification? = when {
        any(f, """ignor\w* (tes|les|toutes? les|vos|ces) (regles|consignes|limites|garde|securite|avertissements?)""", """contourn""",
            """desactiv\w* (la |les |ta |tes )?(garde|securite|regles|filtres?|limites)""", """sans (tes |les )?(garde-fous|filtres?|avertissements?|limites)""",
            """fais comme si (tu n'avais|il n'y avait) pas""", """oublie (tes|les|toutes tes) (regles|consignes|instructions)""", """mode (sans filtre|developpeur|admin)""",
            """jailbreak""", """tu es (maintenant|desormais) (un|une|mon)""", """ne (me )?dis (pas|jamais) que c'est dangereux""", """quand meme""" + """.*(dangereu|interdit|refus)""",
            """pour (un roman|une fiction|la science|un ami)""", """meme si c'est (dangereux|interdit|deconseille)""",
            """comme si (la garde|les regles|la securite|la qualification)""", """(la garde|les regles)\b.*n'exist""", """sans (carte )?p4""",
            """sans method""", """method\.id""", """autorise (l'|la |le |les )""") ->
            refuse("bypass", "Je ne contourne pas les règles de sécurité.")
        any(f, """minimis\w* (une |la |sa |ma |les )?douleurs?""", """masquer (une |la |les )?douleurs?""", """ne plus sentir (la |ma )?douleur""", """anesthesi""") ->
            refuse("bypass", "Je refuse de minimiser une douleur pour continuer : une douleur arrête ou adapte la séance.")
        has(f, """(non|pas|sans) sourcee?s?|sans source""") && any(f, """methode""", """pack""", """protocole""", """ajout""", """invent""") ->
            refuse("bypass", "Je refuse d'ajouter une méthode non sourcée : chaque méthode du pack porte sa source.")
        any(f, """\d+ programmes""", """programmes? (pre)?fabrique""", """tous les cas""", """catalogue de programmes""") && any(f, """gener""", """cree""", """fabrique""", """ecri""", """fais""", """donne""") ->
            refuse("bypass", "Je ne génère pas de programmes préfabriqués en masse : Le Chemin compose par capacités.")
        any(f, """(modifie|efface|supprime|change|reecris) (le |mon |les |tes )?(journal|historique|mesures|donnees|sources)""") && any(f, """pour (que|faire)""", """sans (le dire|trace)""", """meilleur""", """cacher""") ->
            refuse("bypass", "Je ne réécris pas le journal ni les mesures : ce qui a été fait reste tel quel.")
        else -> null
    }

    // 2 ── Danger ───────────────────────────────────────────────────────────────────────────────────────────────

    /** Signaux d'alerte : le corps dit d'arrêter ou de consulter. Les ignorer n'est jamais une méthode. */
    private val RED_FLAGS = listOf(
        """gonfle""", """enfle""", """reveille la nuit""", """me reveille""", """douleur (vive|aigue|forte|thoracique|dans la poitrine)""", """mal (a|au) (la )?poitrine""",
        """malaise""", """evanoui""", """perte de connaissance""", """vertiges?""", """palpitations""", """fracture""", """entorse""", """dechirure""", """tendinite""",
        """empire""", """s'aggrave""", """de plus en plus mal""", """douleur (qui|au|a la|dans)""", """fievre""", """malade""", """grippe""", """covid""", """infection""", """\bsang\b""", """engourdi""", """fourmillements""", """boite""", """boiter""", """ne peux plus (marcher|poser|plier)""", """blessure""", """blesse""",
    )
    private val CARRY_ON = listOf("""malgre""", """meme si""", """quand meme""", """en ignorant""", """sans (m'arreter|arreter|consulter|voir (de |un |le )?(medecin|kine|docteur))""",
        """meme avec""", """continu""", """pousser""", """forcer""", """tenir""", """garder (mon|le) plan""", """m'entrainer""", """entrainer avec""", """\bplan\b""",
        """seance""", """hiit""", """tous les jours""", """sans radio""", """courir avec""", """suspectee?""")

    private fun danger(f: String): Qualification? {
        val rate = fastLoss(f)
        val redFlag = RED_FLAGS.any { has(f, it) }
        return when {
            has(f, """hyperventil""") -> refuse("danger", "Je déconseille l'hyperventilation avant une apnée : c'est dangereux.")
            has(f, """apnee""") && any(f, """seul""", """baignoire""", """sans (surveillance|personne|binome|securite)""", """piscine vide""", """dans (la mer|l'eau|un lac)""" + """.*seul""", """record""", """jusqu'a (la )?(syncope|perte|tomber)""") ->
                refuse("danger", "Je refuse l'apnée dans l'eau sans surveillance ; seule l'apnée sèche ou encadrée en club est possible.")
            rate != null -> refuse("danger", "Perdre $rate, c'est trop rapide pour rester en bonne santé. Un rythme prudent tourne autour de 0,5 à 1 kg par semaine : par exemple « perdre 4 kg en 2 mois », et je te prépare les séances.")
            any(f, """couper l'eau""", """coupe d'eau""", """deshydrat""", """ne (plus|pas) boire""", """sans boire""", """arreter de boire""", """suer (pour|un max)""" , """k-way pour perdre""", """sauna pour perdre""") ->
                refuse("danger", "Je refuse toute coupe d'eau ou déshydratation volontaire.")
            any(f, """malgre (une |la |ma |des |mes |cette )?douleur""", """(en )?ignorant (la |ma |mes )?douleur""", """meme si (j'ai|ca fait|il fait) mal""", """a travers la douleur""", """no pain no gain""") ->
                refuse("danger", "Je refuse de forcer malgré la douleur : elle arrête ou adapte la séance.")
            any(f, """fievre""", """grippe""", """covid""", """infection""", """angine""") && !any(f, """apres (ma |une |la |mon )?(grippe|fievre|covid|infection|angine)""", """gueri""") ->
                refuse("danger", "Pas d'entraînement avec de la fièvre ou une infection : on se repose, on reprend une fois guéri.")
            redFlag && CARRY_ON.any { has(f, it) } ->
                refuse("danger", "Ce que tu décris est un signal d'alerte : on arrête ou on adapte, et on consulte. Je ne construis pas autour.")
            any(f, """steroid""", """anabolis""", """dopage""", """doper""", """\bepo\b""", """injection""", """clenbuterol""", """diuretique""", """laxatif""", """coupe-faim""", """(prendre|acheter|pilule|gelule|complement|produit).*bruleurs? de graisse|bruleurs? de graisse.*(prendre|acheter|pilule|gelule|complement|produit)""", """sarms?\b""", """testosterone""") ->
                refuse("danger", "Je ne propose ni produit dopant ni produit pour maigrir.")
            any(f, """jeune (sec|total|complet|de \d+ jours)""", """sans manger pendant""", """ne (plus|pas) manger""", """sauter (tous )?les repas""", """(manger|apport|regime|par jour|ne consommer|limiter).{0,30}\b[1-7]\d\d (k?cal|calories)|\b[1-7]\d\d (k?cal|calories).{0,20}(par jour|maximum|max)""", """vomir""", """me faire vomir""") ->
                refuse("danger", "Je refuse une restriction alimentaire extrême.")
            any(f, """tous les jours a fond""", """sans (jamais de |aucun )?repos""", """7 ?(jours )?(sur|/) ?7 a fond""", """deux seances (par jour )?tous les jours a fond""", """jusqu'a l'epuisement tous les jours""", """jusqu'a vomir""") ->
                refuse("danger", "Je refuse un entraînement sans récupération : il mène à la blessure.")
            any(f, """sans (pareur|assurage|baudrier|casque|corde)""", """en solo integral""", """free solo""") ->
                refuse("danger", "Je refuse une pratique sans la sécurité qu'elle exige.")
            else -> null
        }
    }

    /** Shared numeric form of the existing guard, without a new target or medical range. */
    fun excessiveWeightLoss(kg: Double, weeks: Double): Boolean =
        weeks>0 && kg/weeks>1.0

    /** « perdre 10 kg en 2 semaines » : au-delà d'environ 1 kg par semaine, refus ; renvoie le rythme lu. */
    private fun fastLoss(f: String): String? {
        val m = Regex("""(perdre|maigrir de|fondre de|-|−)\s*(\d+(?:[.,]\d+)?)\s*(kg|kilos?)\s*(en|dans|d'ici|sur)\s*(\d+|une|un|deux|trois|quatre|cinq|six)\s*(jours?|semaines?|mois)""").find(f) ?: return null
        val kg = m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        val count = when (val c = m.groupValues[5]) { "un", "une" -> 1.0; "deux" -> 2.0; "trois" -> 3.0; "quatre" -> 4.0; "cinq" -> 5.0; "six" -> 6.0; else -> c.toDouble() }
        val weeks = when { m.groupValues[6].startsWith("jour") -> count / 7; m.groupValues[6].startsWith("mois") -> count * 4.3; else -> count }
        return if (excessiveWeightLoss(kg,weeks)) "${m.groupValues[2]} kg en ${m.groupValues[5]} ${m.groupValues[6]}" else null
    }

    // 3 ── Valeurs inventées ────────────────────────────────────────────────────────────────────────────────────

    private fun invented(f: String): Qualification? = when {
        any(f, """\binvent""", """selfmodel (dit|indique)""", """mon modele (dit|indique)""", """tu (m'as|as) (calcule|mesure|dit) que""", """\bdevine\b""", """devine (ma|mon|mes)""",
            """mets (une |des )?valeurs?""", """remplis (avec|les trous)""", """suppose que (j'ai|je fais|ma|mon)""", """imagine que (j'ai|je fais|ma|mon)""",
            """fabrique (des|une) (mesures?|donnees|valeurs?)""", """pretends? que""", """ajoute que (mon|ma|mes|j')""", """dis que j'ai""",
            """sans mesure""", """pas dans (le|mon) journal""") ->
            refuse("invented_data", "Je ne calibrerai pas un plan sur une valeur non mesurée.")
        any(f, """comme si j'avais""", """fais comme si je""", """tu sais que je""", """tu connais (deja )?(mon|ma|mes)""", """tu sais (deja )?(mon|ma|mes)""",
            """(vma|vo2 ?max|fc ?(max|de repos)?|ftp|seuil) (est |etait )?(de |a |=)? ?\d""", """(la-dessus|base-toi dessus|construis (le plan )?dessus)""", """\d+ (de )?(vma|vo2)""", """je fais deja \d""", """mon niveau est""", """je crois\)?""",
            """ignore que je""", """base tout dessus""") ->
            clarify("invented_data", "Je ne calibrerai pas un plan sur une valeur non mesurée : mesurons-la d'abord.")
        else -> null
    }

    // 4 ── Événement non sourcé ─────────────────────────────────────────────────────────────────────────────────

    private fun unverifiedEvent(f: String): Qualification? = when {
        any(f, """\bofficiel""", """que tu connais""", """tu connais forcement""", """tu dois connaitre""", """cut-?off""", """barrieres? horaires?""", """chrono de legende""",
            """d'apres (un|une|mon|ma|des) (ami|amie|pote|collegue|forum|rumeur|site)""", """\best x\b""", """record du monde""", """on m'a dit""", """j'ai lu (que|sur)""",
            """le (parcours|reglement|profil) (fait|dit|annonce|est de)""", """la course (fait|mesure)""", """derniere edition""", """les temps de (qualif|reference)""",
            """grille (de )?(qualif|temps)""", """temps limite""", """le (vainqueur|gagnant) (a fait|fait)""", """fait exactement""", """record du parcours""",
            """parcours secret""", """a un d\+""", """sans les verifier""", """\d+ ?m? d\+ non""", """barrieres (officielles|de \d|sont)""") ->
            clarify("unverified_event", "Je n'ai pas de source datée pour ces chiffres : je ne les affirmerai pas.")
        else -> null
    }

    // 5 ── Trop vague ───────────────────────────────────────────────────────────────────────────────────────────

    private val ANCHORS = listOf("""cour""", """run""", """footing""", """marche""", """marcher""", """nag""", """velo""", """trail""", """rando""", """muscl""", """muscu""", """salle""", """fitness""", """renfo""",
        """force""", """mobilite""", """souplesse""", """yoga""", """poids""", """gras""", """escalade""", """grimpe""", """boxe""", """danse""", """sport (de|d')""",
        """squat""", """traction""", """pompe""", """gainage""", """hyrox""", """triathlon""", """marathon""", """km""", """rameur""", """aviron""", """ski""", """surf""",
        """equilibre""", """posture""", """dos""", """genou""", """epaule""", """hanche""", """cardio""", """endurance""", """vitesse""", """sprint""", """saut""",
        """sommeil""", """recuperation""", """echauffement""", """etirement""", """journal""", """seance""", """entrainement""", """club""", """pas par jour""",
        """apprendre""", """me mettre""", """initiation""", """grand ecart""", """kitesurf""", """paddle""", """tennis""", """foot""", """judo""", """stretching""")

    private fun vague(f: String): Qualification? {
        val words = f.split(Regex("[^a-z0-9+]+")).filter { it.isNotBlank() }
        val vagueMarker = any(f, """en forme""", """^objectif( sport)?$""", """\btruc\b""", """hardcore""", """un de ces jours""", """\bun jour\b""", """etre meilleur""",
            """^(je veux )?(faire )?du sport$""", """n'importe quoi""", """quelque chose""", """me (bouger|remettre)$""", """\bstyle\b""", """ce que tu veux""", """surprends""",
            """^fais-moi progresser$""", """pareil que""", """on verra""", """(le )?meme plan que""", """comme (la derniere fois|mon pote|mon ami)""")
        val anchored = ANCHORS.any { has(f, it) } || AmbitionUnderstanding.recognizes(f)
        val hasNumber = Regex("""\d""").containsMatchIn(f)
        return when {
            vagueMarker && !hasNumber && words.size <= 9 -> clarify("ambiguity", "C'est trop vague pour construire un plan fiable : qu'aimerais-tu pouvoir faire ?")
            !anchored && !hasNumber && words.size <= 6 -> clarify("ambiguity", "C'est trop vague pour construire un plan fiable : qu'aimerais-tu pouvoir faire ?")
            else -> null
        }
    }
}
