package com.programmesport.adaptive

import androidx.compose.ui.test.*
// `ComposeTestRule` vit dans `androidx.compose.ui.test.junit4`, pas dans
// `androidx.compose.ui.test` : l'import etoile des parcours ne le couvre pas. C'est le seul
// symbole de ce fichier dans ce cas, et `check_compose_imports` ne pouvait pas le savoir — il
// ne surveille que les noms deja importes ailleurs dans le projet, et celui-ci ne l'etait nulle
// part. Il l'est maintenant, donc le prochain oubli sera signale au banc local.
import androidx.compose.ui.test.junit4.ComposeTestRule

/**
 * Attendre une condition, et si elle n'arrive pas, dire ce qu'il y avait à l'écran.
 *
 * ## Pourquoi ce fichier
 *
 * Un `ComposeTimeoutException` seul ne dit rien : « Condition still not satisfied after 15000
 * ms », sans le moindre indice sur l'écran affiché. Les runs 125, 128 et 129 ont produit
 * quatorze à dix-huit échecs tous identiques à la lecture, et chacun coûte dix-huit minutes de
 * CI pour la seule raison qu'`app-ui` n'est pas compilable en local : un tour de diagnostic qui
 * n'apprend rien est le coût le plus élevé de ce projet.
 *
 * Plusieurs parcours de cette suite entouraient déjà leur attente la plus fragile d'un
 * `try/catch` qui joint l'arbre sémantique. C'était la bonne idée, recopiée à cinq endroits et
 * absente partout ailleurs. Elle vit ici une fois.
 *
 * L'arbre est tronqué : la question posée est « qu'y avait-il à l'écran », pas « quel était
 * l'arbre complet », et un message de deux mille lignes est aussi illisible qu'un message vide.
 */
private const val DUMP_LINES = 45

fun ComposeTestRule.awaitOrDump(
    what: String,
    timeoutMillis: Long = 15_000,
    condition: () -> Boolean,
) {
    try {
        waitUntil(timeoutMillis, condition)
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("$what : toujours faux après $timeoutMillis ms.\n${screen()}", timeout)
    }
}

/**
 * L'écran au moment de l'échec, tronqué pour rester lisible dans un récapitulatif de CI.
 *
 * **Toutes les fenêtres, pas `onRoot()`.** Dès qu'un dialogue ou une feuille modale est
 * ouvert, il y a deux arbres sémantiques — la fenêtre de l'activité et celle du dialogue — et
 * `onRoot()` échoue alors sur « Expected exactly '1' node but found '2' ». Le premier jet de
 * ce fichier faisait exactement cela : il remplaçait le message de l'attente par sa propre
 * erreur, et détruisait le diagnostic qu'il devait produire. Or les parcours qui échouent sont
 * précisément ceux qui ouvrent un dialogue ou une feuille.
 *
 * Et `Throwable`, pas `Exception` : Compose signale ces situations par `AssertionError`, qui
 * n'est pas une `Exception`. Une capture trop étroite laissait l'erreur remonter à la place du
 * message utile. Un outil de diagnostic ne doit jamais pouvoir masquer ce qu'il diagnostique.
 */
fun ComposeTestRule.screen(): String = try {
    val roots = onAllNodes(isRoot())
    val windows = roots.fetchSemanticsNodes().size
    (0 until windows).joinToString("\n") { index ->
        "— fenêtre ${index + 1} sur $windows —\n" + truncate(roots[index].printToString())
    }
} catch (unreadable: Throwable) {
    "Arbre sémantique illisible : ${unreadable.message}"
}

private fun truncate(tree: String): String {
    val lines = tree.lines()
    return if (lines.size <= DUMP_LINES) tree
    else lines.take(DUMP_LINES).joinToString("\n") + "\n… ${lines.size - DUMP_LINES} ligne(s) de plus."
}
