package com.programmesport

/**
 * D-30 — les fiches terrain : un savoir pratique vérifié, consultable hors ligne, sans modèle. En ligne, l'Assistant
 * les lit par l'outil `lire_fiche_terrain` et les cite ; hors ligne, la personne les ouvre (et les met en favori).
 * Contenu prudent, sourcé, au tutoiement (D-16). Une fiche ne remplace jamais les secours : 112.
 */
object FieldGuides {
    data class Section(val titleFr: String, val points: List<String>)
    data class Guide(val id: String, val titleFr: String, val themeFr: String, val summaryFr: String, val sections: List<Section>,
                     val sourcesFr: String, val keywords: List<String>)

    const val REVIEWED_FR = "Relu le 1er novembre 2026. Une fiche ne remplace ni une formation ni les secours : en cas d'urgence, appelle le 112."

    val all: List<Guide> = listOf(
        Guide("eau", "Rendre l'eau buvable", "Eau",
            "Toute eau de source, de torrent ou de lac peut contenir bactéries, parasites ou virus, même limpide.",
            listOf(
                Section("Choisir l'eau", listOf(
                    "Prends l'eau la plus claire possible, courante plutôt que stagnante, en amont des pâturages, des refuges et des villages.",
                    "Une eau trouble se décante d'abord (laisser reposer) ou se préfiltre à travers un tissu propre.")),
                Section("Faire bouillir (le plus sûr)", listOf(
                    "Porte l'eau à gros bouillons pendant 1 minute ; 3 minutes au-dessus de 2 000 m d'altitude.",
                    "Laisse refroidir à couvert. Ça neutralise bactéries, parasites et virus.")),
                Section("Filtrer", listOf(
                    "Un filtre de randonnée (0,1 à 0,2 micron) arrête bactéries et parasites, mais en général pas les virus.",
                    "Là où les virus sont probables (zones habitées, pays à l'hygiène incertaine), complète par un traitement chimique ou l'ébullition.")),
                Section("Traiter chimiquement", listOf(
                    "Pastilles de dioxyde de chlore ou de chlore : suis la notice à la lettre, temps de contact compris (de 30 minutes à 4 heures selon le produit, l'eau froide allonge le temps).",
                    "Le dioxyde de chlore agit aussi sur les parasites résistants au chlore (cryptosporidium), avec un temps de contact long.",
                    "L'iode est déconseillé en cas de grossesse ou de problème de thyroïde.")),
                Section("Combien boire", listOf(
                    "Repère courant : environ 0,5 litre par heure d'effort, davantage par forte chaleur ou en altitude.",
                    "Une urine foncée et rare signale qu'il faut boire davantage."))),
            "Recommandations sanitaires internationales pour l'eau de boisson en déplacement (OMS, CDC).",
            listOf("eau", "potable", "filtrer", "filtre", "purifier", "bouillir", "pastille", "source", "torrent", "boire", "gourde")),
        Guide("feu", "Faire un feu, et savoir ne pas en faire", "Feu",
            "En France, le feu est interdit dans la plupart des espaces naturels, surtout l'été : un réchaud est presque toujours la bonne réponse.",
            listOf(
                Section("Avant tout : est-ce permis ?", listOf(
                    "Feu interdit dans de nombreuses forêts, parcs nationaux et réserves, et partout en période de risque d'incendie (arrêtés préfectoraux).",
                    "Renseigne-toi auprès de la mairie, du parc ou de l'ONF. Dans le doute, pas de feu : un réchaud suffit pour cuisiner et chauffer de l'eau.")),
                Section("Si le feu est autorisé", listOf(
                    "Utilise un foyer existant, ou un sol minéral dégagé, loin des arbres, des racines, des herbes sèches et des tentes.",
                    "Pas de feu par vent fort. Garde de l'eau à portée de main.",
                    "Monte-le en trois étages : amadou (herbes très sèches, écorce de bouleau, coton), petit bois de la taille d'une allumette puis d'un doigt, bûches de la taille d'un poignet.",
                    "Allume l'amadou côté vent, ajoute le petit bois progressivement : un feu s'étouffe plus souvent par excès de bois que par manque.")),
                Section("Éteindre", listOf(
                    "Noie, remue les cendres, noie encore, jusqu'à ce que tout soit froid au toucher.",
                    "Ne pars jamais d'un feu qui fume encore."))),
            "Réglementation française des espaces naturels (arrêtés préfectoraux, ONF, parcs nationaux) ; pratiques de sécurité incendie.",
            listOf("feu", "allumer", "bois", "rechaud", "incendie", "cuisiner", "chauffer", "braise")),
        Guide("orientation", "Se repérer et ne pas se perdre", "Orientation",
            "On se perd surtout en partant sans plan : carte téléchargée, itinéraire connu de quelqu'un, repères choisis à l'avance.",
            listOf(
                Section("Avant de partir", listOf(
                    "Télécharge la carte de la zone dans Explorer (zones hors ligne) et charge ton téléphone ; une batterie externe aide.",
                    "Dis à quelqu'un où tu vas et quand tu rentres.",
                    "Repère sur la carte les lignes faciles à suivre (rivière, crête, chemin) et une limite à ne pas franchir (route, lac) qui te dira que tu es allé trop loin.")),
                Section("En chemin", listOf(
                    "Fais le point régulièrement aux carrefours et aux repères marquants, avant d'avoir un doute.",
                    "Oriente la carte avec la boussole ou les repères visibles, pour que le terrain et la carte « regardent » dans le même sens.",
                    "Repère approximatif : dans l'hémisphère nord, le soleil est plein sud vers le milieu de la journée (vers 13 h en hiver, 14 h en été en France).")),
                Section("Si tu es perdu", listOf(
                    "Arrête-toi, respire, réfléchis, observe, puis décide (méthode STOP).",
                    "Reviens au dernier point dont tu es sûr plutôt que de continuer au hasard.",
                    "Si tu ne le retrouves pas, reste sur place, protège-toi du froid et signale-toi : 6 coups de sifflet par minute (signal de détresse en montagne).",
                    "Appelle le 112 : il passe par n'importe quel réseau disponible. Garde ton téléphone au chaud et économise sa batterie."))),
            "Pratiques d'orientation en montagne ; signal de détresse alpin ; numéro d'urgence européen 112.",
            listOf("orientation", "perdu", "boussole", "carte", "repere", "nord", "sud", "soleil", "sifflet", "egare")),
        Guide("orage", "Orage en montagne ou en pleine nature", "Météo",
            "Dehors, aucun endroit n'est sûr pendant un orage : l'essentiel est de ne pas s'y trouver.",
            listOf(
                Section("Anticiper", listOf(
                    "Consulte la météo de montagne la veille et le matin ; en été, les orages éclatent souvent l'après-midi : pars tôt.",
                    "Gros nuages qui montent en tours, vent qui forcit, grondement : redescends sans attendre.")),
                Section("Si l'orage te surprend", listOf(
                    "Quitte les crêtes, sommets, arêtes et terrains dégagés ; éloigne-toi des arbres isolés, des pylônes, des clôtures et de l'eau.",
                    "Lâche les bâtons et objets métalliques, ne t'abrite pas sous un surplomb rocheux peu profond.",
                    "En groupe, écartez-vous de plusieurs mètres les uns des autres.",
                    "En dernier recours, accroupis-toi pieds joints sur ton sac ou ton matelas, tête baissée.",
                    "Attends 30 minutes après le dernier coup de tonnerre avant de repartir.")),
                Section("Si quelqu'un est foudroyé", listOf(
                    "Il ne garde aucune charge électrique : tu peux le toucher.",
                    "Appelle le 112 et, s'il ne respire pas, commence le massage cardiaque si tu es formé."))),
            "Recommandations de sécurité foudre (Météo-France, services de secours en montagne).",
            listOf("orage", "foudre", "eclair", "tonnerre", "meteo", "pluie", "nuage")),
        Guide("froid", "Froid et hypothermie", "Froid",
            "On se refroidit vite quand on est mouillé, à l'arrêt et exposé au vent, même sans gel.",
            listOf(
                Section("Prévenir", listOf(
                    "Habille-toi en couches, retire une couche avant de transpirer, remets-en une dès l'arrêt.",
                    "Garde toujours une couche chaude et une veste imperméable au sec dans le sac. Mange et bois régulièrement.")),
                Section("Reconnaître", listOf(
                    "Début : frissons, mains maladroites, gestes lents.",
                    "Grave : propos confus, démarche titubante, frissons qui s'arrêtent alors qu'il fait toujours froid. Appelle le 112.")),
                Section("Agir", listOf(
                    "Mets la personne à l'abri du vent, retire les vêtements mouillés, habille-la sec, isole-la du sol.",
                    "Boisson chaude et sucrée seulement si elle est consciente et avale bien. Pas d'alcool.",
                    "Pour un cas grave, manipule la personne doucement et à l'horizontale, et attends les secours en la protégeant du froid."))),
            "Recommandations de premiers secours (Croix-Rouge française, secours en montagne).",
            listOf("froid", "hypothermie", "frissons", "gel", "mouille", "couche", "vent")),
        Guide("chaleur", "Chaleur et coup de chaleur", "Chaleur",
            "Par forte chaleur, l'effort fait monter la température du corps plus vite qu'on ne le sent.",
            listOf(
                Section("Prévenir", listOf(
                    "Pars tôt, ralentis, cherche l'ombre, porte une casquette, bois avant d'avoir soif et sale un peu si l'effort est long.",
                    "Les premiers jours de chaleur sont les plus difficiles : le corps s'adapte en une à deux semaines.")),
                Section("Reconnaître", listOf(
                    "Épuisement : grande fatigue, maux de tête, nausées, sueurs abondantes. Arrête-toi à l'ombre, bois, rafraîchis-toi.",
                    "Coup de chaleur, urgence vitale : confusion, propos incohérents, malaise, peau très chaude. Appelle le 112.")),
                Section("Agir", listOf(
                    "Mets la personne à l'ombre, allongée, retire l'excès de vêtements.",
                    "Refroidis-la au maximum : eau sur la peau et ventilation, linges mouillés au cou, aux aisselles et à l'aine.",
                    "Fais-la boire seulement si elle est consciente."))),
            "Recommandations canicule et premiers secours (Santé publique France, Croix-Rouge française).",
            listOf("chaleur", "canicule", "coup de chaleur", "soleil", "deshydratation", "insolation")),
        Guide("bivouac", "Bivouaquer en France", "Bivouac",
            "Le bivouac (une nuit, du soir au matin, sans installation durable) n'est pas le camping sauvage, et ses règles changent d'un lieu à l'autre.",
            listOf(
                Section("Les règles", listOf(
                    "Elles dépendent de la commune, du propriétaire et surtout des espaces protégés : renseigne-toi avant de partir.",
                    "Exemples : dans le parc national des Écrins, le bivouac est toléré de 19 h à 9 h à plus d'une heure de marche d'un accès routier ; dans le parc national des Calanques, il est interdit.",
                    "Interdit en général sur les sites classés, en bord de route et sur les plages.")),
                Section("Choisir l'emplacement", listOf(
                    "Sol plat, à l'abri du vent dominant, hors des lits de torrent et des cuvettes où l'eau ou l'air froid s'accumulent.",
                    "Loin des arbres morts et des pentes qui peuvent lâcher des pierres. Pas au sommet ou sur une crête en cas d'orage.")),
                Section("Ne laisser aucune trace", listOf(
                    "Monte la tente tard, démonte-la tôt, repars avec tous tes déchets, y compris le papier.",
                    "Toilettes à plus de 60 m de l'eau et des chemins, dans un petit trou rebouché."))),
            "Règlements des parcs nationaux (Écrins, Calanques) ; principes « Sans trace ».",
            listOf("bivouac", "camping", "tente", "dormir", "nuit", "camping sauvage", "emplacement")),
        Guide("tiques", "Tiques", "Faune",
            "Une tique se retire vite et bien ; la surveillance des semaines suivantes compte autant.",
            listOf(
                Section("Prévenir", listOf(
                    "Vêtements longs et clairs dans les herbes hautes et les sous-bois, répulsif adapté.",
                    "Inspecte-toi le soir : plis, aisselles, aine, derrière les genoux, cuir chevelu.")),
                Section("Retirer", listOf(
                    "Avec un tire-tique : saisis-la au plus près de la peau et tourne sans tirer jusqu'à ce qu'elle se détache.",
                    "N'utilise ni éther, ni alcool, ni huile avant de la retirer. Désinfecte ensuite.")),
                Section("Surveiller", listOf(
                    "Note la date. Une plaque rouge qui s'étend autour de la piqûre dans les 3 à 30 jours, ou de la fièvre, demandent de consulter un médecin."))),
            "Recommandations sur la maladie de Lyme (Santé publique France).",
            listOf("tique", "tiques", "lyme", "piqure", "morsure", "insecte")),
        Guide("ampoules", "Ampoules et pieds", "Pieds",
            "Une ampoule se prévient au premier échauffement, pas le soir.",
            listOf(
                Section("Prévenir", listOf(
                    "Chaussures déjà faites, chaussettes adaptées sans couture gênante, pieds secs.",
                    "Arrête-toi dès qu'une zone chauffe et protège-la (bande adhésive ou pansement).")),
                Section("Soigner", listOf(
                    "Ampoule fermée : laisse-la intacte et couvre-la d'un pansement hydrocolloïde.",
                    "Ampoule percée : nettoie, garde la peau en place, couvre. Rougeur qui s'étend, chaleur ou pus : consulte."))),
            "Pratiques de premiers secours en randonnée.",
            listOf("ampoule", "ampoules", "pied", "pieds", "chaussure", "frottement")),
        Guide("urgence", "Alerter les secours", "Premiers secours",
            "Une alerte claire fait gagner les minutes qui comptent.",
            listOf(
                Section("Qui appeler", listOf(
                    "112 : numéro d'urgence européen, joignable depuis tout réseau mobile disponible, même sans le tien.",
                    "15 (SAMU), 18 (pompiers) en France ; 114 par SMS si tu ne peux pas parler.")),
                Section("Quoi dire", listOf(
                    "Où tu es (nom du lieu, sentier, altitude ; position du téléphone si tu peux la lire), ce qui s'est passé, combien de personnes, leur état.",
                    "Ne raccroche pas le premier ; garde le téléphone allumé et joignable.")),
                Section("En attendant", listOf(
                    "Protège la victime et toi-même du danger et du froid ; ne la déplace pas sans nécessité.",
                    "Hélicoptère en approche : écarte-toi, attache ce qui peut s'envoler, et lève les deux bras en Y pour dire « oui, nous avons besoin d'aide »."))),
            "Numéros d'urgence officiels ; signaux internationaux de secours en montagne.",
            listOf("urgence", "secours", "112", "15", "18", "accident", "blesse", "alerte", "helicoptere")),
    )

    private fun fold(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Mots trop courants pour désigner un sujet (« Quelle est la capitale… » ne doit appeler aucune fiche). */
    private val COMMON = setOf("est", "une", "des", "les", "pour", "avec", "dans", "sur", "par", "que", "qui", "quoi", "quel", "quelle",
        "quels", "quelles", "comment", "pourquoi", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses", "elle", "il", "nous", "vous",
        "faire", "fait", "peux", "peut", "dois", "doit", "veux", "suis", "sont", "ete", "etre", "avoir", "plus", "moins", "tres", "bien")

    private fun words(query: String) = fold(query).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in COMMON }
    private fun keywordHit(g: Guide, w: String) = g.keywords.map(::fold).any { k -> k == w || k.startsWith(w) && w.length >= 4 || w.startsWith(k) && k.length >= 4 }

    /** Les fiches les plus proches d'une question ou d'un mot, sans modèle. */
    fun search(query: String, limit: Int = 3): List<Guide> {
        val ws = words(query)
        if (ws.isEmpty()) return emptyList()
        return all.map { g ->
            val text = fold(g.titleFr + " " + g.summaryFr)
            g to ws.sumOf { w -> (if (keywordHit(g, w)) 3 else 0) + (if (text.contains(w)) 1 else 0) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    fun byId(id: String): Guide? = all.firstOrNull { it.id == id }

    /**
     * D-30 — la fiche donnée au modèle du téléphone (Gemini Nano, Gemma), sans outils : bornée pour tenir dans un petit
     * contexte (Gemini Nano : moins de 4 000 jetons d'entrée), sections entières tant qu'elles tiennent.
     */
    fun excerptFr(g: Guide, maxChars: Int = 1400): String {
        val out = StringBuilder("Fiche terrain vérifiée « ${g.titleFr} » : ${g.summaryFr}\n")
        for (s in g.sections) {
            val block = "${s.titleFr} : " + s.points.joinToString(" ") + "\n"
            if (out.length + block.length > maxChars - 60) break
            out.append(block)
        }
        return out.append("En cas d'urgence : 112.").toString()
    }

    /** La fiche à donner hors ligne pour une phrase, seulement si elle est clairement pertinente (mot-clé de la fiche). */
    fun forOfflineQuestion(text: String): Guide? = search(text, limit = 1).firstOrNull()?.takeIf { g -> words(text).any { keywordHit(g, it) } }

    /** Le texte complet, tel que l'Assistant le reçoit et le cite. */
    fun textFr(g: Guide): String = buildString {
        appendLine("Fiche terrain « ${g.titleFr} » (Programme Sport) — ${g.summaryFr}")
        g.sections.forEach { s -> appendLine("${s.titleFr} :"); s.points.forEach { appendLine("- $it") } }
        appendLine("Sources : ${g.sourcesFr}")
        append(REVIEWED_FR)
    }
}
