package com.programmesport.adaptive

import androidx.compose.ui.test.*
// `ComposeTestRule` vit dans `androidx.compose.ui.test.junit4`, pas dans
// `androidx.compose.ui.test` : l'import etoile des parcours ne le couvre pas.
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ApplicationProvider

/**
 * Attendre une condition, et si elle n'arrive pas, dire ce qu'il y avait à l'écran.
 *
 * ## Pourquoi ce fichier
 *
 * Un `ComposeTimeoutException` seul ne dit rien : « Condition still not satisfied after 15000
 * ms », sans le moindre indice sur l'écran affiché. Les runs 125 à 131 ont produit treize à
 * dix-huit échecs tous identiques à la lecture, et chaque tour coûte dix-huit minutes de CI
 * parce qu'`app-ui` n'est pas compilable en local : un tour de diagnostic qui n'apprend rien
 * est le coût le plus élevé de ce projet.
 *
 * Plusieurs parcours entouraient déjà leur attente la plus fragile d'un `try/catch` joignant
 * l'arbre sémantique. C'était la bonne idée, recopiée à cinq endroits et absente partout
 * ailleurs. Elle vit ici une fois.
 */
private const val DUMP_LINES = 26

/**
 * Attend `condition`, en synchronisant l'arbre sémantique à chaque tour.
 *
 * La synchronisation n'est pas un détail : sous Robolectric, avancer l'horloge de Compose ne
 * vide pas la boucle de messages Android, donc une condition qui n'observe qu'un `StateFlow`
 * peut rester fausse indéfiniment pendant que l'émission attend son tour. Lire l'arbre force
 * cette synchronisation. Tous les parcours de cette suite l'écrivaient déjà à la main, dans
 * chaque prédicat ; c'est écrit ici une fois, et plus possible de l'oublier.
 */
fun ComposeTestRule.awaitOrDump(
    what: String,
    timeoutMillis: Long = 15_000,
    condition: () -> Boolean,
) {
    try {
        waitUntil(timeoutMillis) {
            // Before any setContent there is no hierarchy yet: the repository condition still decides.
            runCatching { onAllNodes(isRoot()).fetchSemanticsNodes() }
            condition()
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("$what : toujours faux après $timeoutMillis ms.\n${runCatching { screen() }.getOrDefault("(aucun écran composé)")}", timeout)
    }
}

/**
 * Ce que la personne aurait lu à l'écran : les textes et les repères de test, pas l'arbre brut.
 *
 * **Toutes les fenêtres, pas `onRoot()`.** Dès qu'un dialogue ou une feuille modale est ouvert
 * il y a deux arbres sémantiques, et `onRoot()` échoue alors sur « Expected exactly '1' node
 * but found '2' ». Le premier jet de ce fichier faisait exactement cela : il remplaçait le
 * message de l'attente par sa propre erreur, sur les parcours mêmes qu'il devait diagnostiquer.
 *
 * **`Throwable`, pas `Exception`** : Compose signale ces situations par `AssertionError`, qui
 * n'est pas une `Exception`. Un outil de diagnostic ne doit jamais masquer ce qu'il diagnostique.
 *
 * **Filtré** : un arbre complet fait quatre cents lignes de coordonnées et de formes, dont la
 * question posée — « qu'y avait-il à l'écran » — n'a que faire.
 */
fun ComposeTestRule.screen(): String = try {
    val roots = onAllNodes(isRoot())
    val windows = roots.fetchSemanticsNodes().size
    (0 until windows).joinToString("\n") { index ->
        "— fenêtre ${index + 1} sur $windows —\n" + readable(roots[index].printToString())
    }
} catch (unreadable: Throwable) {
    "Arbre sémantique illisible : ${unreadable.message}"
}

private fun readable(tree: String): String {
    // `trimStart(chars)`, pas deux `removePrefix` : `printToString` dessine l'arbre avec un
    // « | » par niveau de profondeur, donc `| | Text = …` survivait au filtre en gardant son
    // second « | » et n'était pas retenu. Seuls les nœuds de premier niveau apparaissaient :
    // les vidages des runs 139 et 140 montraient six lignes d'un écran qui en portait
    // quarante, et c'est ce qui a rendu leur lecture si coûteuse.
    val kept = tree.lines()
        .map { it.trimStart(' ', '|', '-') }
        .filter { it.startsWith("Text =") || it.startsWith("TestTag =") }
    if (kept.isEmpty()) return "aucun texte ni repère de test dans cette fenêtre."
    return if (kept.size <= DUMP_LINES) kept.joinToString("\n")
    else kept.take(DUMP_LINES).joinToString("\n") + "\n… ${kept.size - DUMP_LINES} autre(s)."
}

/**
 * Ouvrir la feuille d'actions d'un objectif et y déclencher une action, depuis n'importe quel
 * écran qui liste « Gérer : <nom> » — la vue du Coach comme l'écran Objectifs de course.
 *
 * **Attendre que le message précédent se soit refermé est la raison d'être de ce helper.** La
 * pause, la reprise et l'archivage affichent chacun un message en bas d'écran, exactement là
 * où `performScrollTo` amène le bouton suivant. Enchaîner deux actions sans attendre fait
 * cliquer sur le message : le clic ne lève rien, la feuille ne s'ouvre pas, et l'attente
 * suivante expire quinze secondes plus tard sur un écran d'apparence normale. C'est
 * précisément le défaut que le run 132 a montré, dump à l'appui, sur la seconde action de
 * `GoalLifecycleJourneyTest`. `vm.message` redevient nul quand le message est refermé : c'est
 * la source de vérité, plus fiable que la liste des libellés possibles.
 */
fun ComposeTestRule.openGoalSheet(vm: AppModel, name: String, actionTag: String) {
    awaitOrDump("le message précédent refermé avant d'ouvrir « Gérer : $name »") {
        vm.message.value == null
    }
    awaitOrDump("« Gérer : $name » affiché") {
        onAllNodesWithText("Gérer : $name").fetchSemanticsNodes().isNotEmpty()
    }
    onAllNodesWithText("Gérer : $name").onLast().performScrollTo().performClick()
    awaitOrDump("la feuille d'actions ouverte sur « $name », avec $actionTag") {
        onAllNodesWithTag(actionTag).fetchSemanticsNodes().isNotEmpty()
    }
}

/**
 * Ouvre la feuille et déclenche l'action, pour les actions qui referment la feuille.
 *
 * La suppression ne passe pas par ici : elle ouvre un dialogue de confirmation au lieu de
 * refermer, donc elle utilise [openGoalSheet] puis conduit son dialogue elle-même.
 */
fun ComposeTestRule.manageGoal(vm: AppModel, name: String, actionTag: String) {
    openGoalSheet(vm, name, actionTag)
    onNodeWithTag(actionTag).performScrollTo().performClick()
    awaitOrDump("la feuille refermée après $actionTag") {
        onAllNodesWithTag(actionTag).fetchSemanticsNodes().isEmpty()
    }
    confirmGoalActionReview(vm, name, actionTag)
}

fun ComposeTestRule.confirmGoalActionReview(vm: AppModel, name: String, actionTag: String) {
    if (actionTag in setOf("goal-action-pause", "goal-action-complete")) {
        awaitOrDump("aperçu P4 avant écriture") {
            onAllNodesWithTag("action-card-prepared").fetchSemanticsNodes().isNotEmpty()
        }
        val before = repositoryFixture { Snapshot(vm.repo.current(), true).goals.single { it.name == name } }
        org.junit.Assert.assertNotEquals(
            "La préparation ne change pas le statut",
            if (actionTag == "goal-action-pause") com.programmesport.GoalStatus.PAUSED else com.programmesport.GoalStatus.COMPLETE,
            before.status,
        )
        onNodeWithTag("action-confirm").performScrollTo().performClick()
        awaitOrDump("reçu P4 après confirmation") {
            onAllNodesWithTag("action-card-done").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithTag("action-close").performScrollTo().performClick()
        awaitOrDump("reçu fermé sans annuler la modification") {
            onAllNodesWithTag("action-card-done").fetchSemanticsNodes().isEmpty()
        }
    }
}

/**
 * Remet la préférence de verrouillage de l'appareil à son état d'origine : déverrouillé.
 *
 * ## Le défaut que ceci corrige
 *
 * `AppLockJourneyTest` active le verrou — c'est son sujet — et le laissait actif. Cette
 * préférence (`device-lock`, écrite avec `commit()`) survit d'un test à l'autre dans une même
 * JVM. Tout ce qui tournait ensuite dans le même fork démarrait donc sur l'écran
 * « Programme Sport verrouillé », et attendait quinze secondes une barre de navigation qui
 * n'existait pas. `AppLockController` est volontairement défensif — au moindre doute il
 * verrouille — ce qui est la bonne politique pour un verrou et la pire pour un test voisin.
 *
 * Cela explique une apparence de fragilité aléatoire qui a occupé plusieurs tours de CI :
 * `forkEvery = 40` fait repartir une JVM neuve toutes les quarante classes, donc seules les
 * classes tombant dans le même fork que celle-ci étaient touchées, et lesquelles dépendait du
 * nombre de classes — c'est-à-dire de ce qu'on venait d'ajouter.
 *
 * **La règle** : un test qui modifie un réglage d'appareil le remet comme il l'a trouvé.
 */
fun releaseDeviceLock() {
    ApplicationProvider.getApplicationContext<android.app.Application>()
        .getSharedPreferences("device-lock", 0)
        .edit()
        .clear()
        .commit()
}

/**
 * `FileProvider` garde ses racines dans un cache statique par autorité. Robolectric donne à chaque test un `cacheDir`
 * différent dans le même JVM : sans remise à zéro, le deuxième test refuse son propre fichier. En production, un
 * processus n'a qu'un `cacheDir` ; ceci ne corrige qu'un artefact de l'environnement de test.
 */
fun resetFileProviderRoots() {
    val cache = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
    @Suppress("UNCHECKED_CAST")
    val map = cache.get(null) as MutableMap<String, Any>
    synchronized(map) {
        map.clear()
        if (java.io.File.separatorChar == '\\') {
            val app = ApplicationProvider.getApplicationContext<android.app.Application>()
            val authority = "${app.packageName}.partage"
            val iface = Class.forName("androidx.core.content.FileProvider\$PathStrategy")
            val proxy = java.lang.reflect.Proxy.newProxyInstance(iface.classLoader, arrayOf(iface)) { _, method, args ->
                val dir = java.io.File(app.cacheDir, ChapterShareImage.DIR).canonicalFile
                when (method.name) {
                    "getUriForFile" -> {
                        val file = (args[0] as java.io.File).canonicalFile
                        require(file.parentFile == dir) { "Failed to find configured root that contains $file" }
                        android.net.Uri.Builder().scheme("content").authority(authority)
                            .encodedPath("chapitres/${android.net.Uri.encode(file.name)}").build()
                    }
                    "getFileForUri" -> {
                        val uri = args[0] as android.net.Uri
                        val segs = uri.pathSegments
                        require(segs.size == 2 && segs[0] == "chapitres") { "Unable to find configured root for $uri" }
                        val file = java.io.File(dir, segs[1]).canonicalFile
                        require(file.parentFile == dir) { "Resolved path jumped beyond configured root" }
                        file
                    }
                    else -> null
                }
            }
            map[authority] = proxy
        }
    }
}
