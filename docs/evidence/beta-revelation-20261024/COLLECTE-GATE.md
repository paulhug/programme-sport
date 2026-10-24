# Gate complet — collecte des échecs, signature toujours stricte

Mandat propriétaire « Coordination du contre-audit Claude », 24 octobre 2026. Base distante Codex vérifiée : `4d0e18f3abf7c64f9c9d6c4a999b027d32ae1bc8`. Claude conserve seul les corrections Santé et sa branche ; son lot final et son visa ne sont pas présumés.

## Modification de la chaîne existante

- `tools/ci-test-observer.gradle` : `failFast` uniquement en mode diagnostic ; `ignoreFailures = false` reste obligatoire. En mode complet, une tâche poursuit ses autres cas après un échec.
- `tools/ci_gradle_watch.py` : le délai de 30 secondes après le premier échec ne concerne plus que le diagnostic. Le gate complet conserve les bornes de test bloqué, de timeout de tâche, de commande et d'annulation ; tout échec observé refuse encore le succès, même avec un code de sortie falsément nul. Les événements et rapports JUnit de tous les échecs terminés sont conservés.
- `build-preview.yml` : `--continue` laisse Gradle terminer les tâches indépendantes. Ce drapeau ne transforme aucun échec en succès ; shell strict, commande bloquante et garde de signature restent inchangés.
- `check_preview_pipeline.py` exige cette collecte dans le gate complet. Les contrôles existants sont adaptés, sans nouveau banc ni nouveau cas de test.

Le reçu exige toujours les neuf modules, des comptes non nuls, aucun échec/erreur/test ignoré, aucun test commencé sans fin et la même source/run/tentative. Aucun filtre, exclusion, dérogation de test ignoré, reprise automatique, résultat partiel admissible ou accès anticipé à la clé n'est ajouté. Un module non exécuté ou un worker interrompu ne peut pas autoriser la signature. Les tâches dépendantes impossibles à exécuter après un échec de compilation restent signalées par un gate rouge.

## Provenance et preuves locales

Le visa Experience authentique reste attaché à `c0ddb44` et à son périmètre reçu. La nouvelle autorisation propriétaire est exclusivement technique : les cinq chemins d'outillage modifiés sont épinglés par SHA256 exact dans le workflow et `delivery_test_collection` du reçu. Aucun chemin applicatif supplémentaire n'est autorisé après le visa. Les admissions techniques précédentes, le scanner historique, la clé/certificat Preview, le SDK officiel, les permissions et le paquet/version restent inchangés.

Vérifications existantes : 61/61 contrôles CI, politique Preview, chaîne d'approvisionnement et références/déclenchements des 17 workflows réussis. Le cas de régression de l'observateur atteint deux échecs successifs au-delà de l'ancien délai de diagnostic et refuse malgré tout un processus sortant à zéro. Le garde Python réellement extrait du workflow accepte l'arbre technique exact ; il refuse des octets admis modifiés et un chemin de production supplémentaire non approuvé. Vue Git isolée sur les métadonnées authentiques ; aucun scan historique complet local n'est revendiqué.

## Réception et prochaine qualification

Aucune Preview déclenchée pendant le contre-audit. Aucune correction Santé, ressource Experience, citation ou configuration applicative modifiée dans ce lot. Le brouillon Claude `d689b5b5` est archivé localement, pas reçu comme lot final ; les fichiers locaux sont revenus à la source distante vérifiée. À sa livraison définitive : comparer les HEAD, reprendre uniquement les changements approuvés, vérifier les empreintes et le visa correspondant, puis qualifier une seule candidate finale avec le SDK officiel avant signature privée 0.48.0/58.

La variante Android/Gradle et une vraie APK ne sont pas exécutables dans cet environnement dépourvu du SDK Android/Gradle ; leur preuve sera celle de la qualification finale Actions. La vérification locale des métadonnées n'est ni une compilation ni une signature. Le proxy interdisait toujours workflow_dispatch au dernier contrôle ; aucun lancement manuel n'est demandé tant que le lot Claude est en cours.
