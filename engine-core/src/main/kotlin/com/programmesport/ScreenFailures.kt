package com.programmesport

/**
 * Ce qu'une action d'écran dit quand elle échoue — et pourquoi aucune ne doit fermer
 * l'application.
 *
 * ## Le défaut corrigé
 *
 * Sur la bêta 0.38 physique, `Centre de synchronisation → Vérifier maintenant` fermait
 * l'application. La cause racine était ailleurs (« sync_run » n'était pas déclaré dans
 * [Journal.kinds], donc l'écriture du compte rendu jetait), mais **le crash lui-même n'était
 * pas une fatalité** : l'action était lancée par un `scope.launch` de composition, dont le
 * corps n'était protégé par rien. Une exception y remonte jusqu'au gestionnaire du fil
 * principal, et Android ferme le processus.
 *
 * Autrement dit, deux défauts se superposaient : une écriture invalide, et une frontière
 * d'action absente. Corriger le premier fait disparaître ce symptôme-là ; corriger le second
 * fait disparaître la famille entière. Les deux sont corrigés.
 *
 * ## Ce que cet objet décide, et ce qu'il refuse de décider
 *
 * Il rédige la phrase lue par la personne, et rend une trace bornée pour le mode développeur.
 * Il ne « récupère » rien : une action qui a échoué a échoué, et l'écran doit le dire. Une
 * phrase rassurante posée sur un échec est exactement ce que la règle de provenance du projet
 * interdit — affirmer plus que ce qui a été mesuré.
 *
 * [VirtualMachineError] fait exception et n'est jamais absorbée : après une
 * `OutOfMemoryError`, prétendre que l'application continue est un mensonge de plus, et le
 * diagnostic de mémoire en serait faussé.
 */
object ScreenFailures {

    /** Au-delà, une trace cesse d'être lisible et commence à ressembler à une fuite. */
    const val MAX_TRACE_FRAMES = 8

    /** Vrai si l'erreur doit continuer sa route plutôt que d'être présentée à la personne. */
    fun fatal(error: Throwable): Boolean = error is VirtualMachineError

    /**
     * La phrase affichée. `action` est écrite du point de vue de la personne — « la
     * vérification », « l'import » — jamais un nom de fonction.
     */
    fun sentence(action: String, error: Throwable): String =
        "Échec de $action. Rien n'a été modifié dans votre journal. " +
            "Vous pouvez réessayer ; les autres écrans restent utilisables. (${label(error)})"

    /** Le type de l'erreur, sans son message : un message peut porter une donnée. */
    fun label(error: Throwable): String =
        (error::class.simpleName ?: "erreur inconnue").take(60)

    /**
     * Trace bornée pour le mode développeur : type et les premières trames
     * du projet. Les trames des bibliothèques n'apprennent rien et noient les autres.
     */
    fun trace(error: Throwable): String {
        // Messages can contain source values, private paths, prompts or network credentials.
        val head = label(error)
        val frames = error.stackTrace
            .filter { it.className.startsWith("com.programmesport") }
            .take(MAX_TRACE_FRAMES)
            .joinToString("\n") { "  à ${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        val cause = error.cause?.takeIf { it !== error }?.let { "\n  causée par ${label(it)}" }.orEmpty()
        return (head + "\n" + frames + cause).trim()
    }
}
