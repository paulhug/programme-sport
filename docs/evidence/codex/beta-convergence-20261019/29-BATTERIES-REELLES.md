# Batteries Claude : composition, préparation, résultat canonique et retour

Base réellement compilée : `73eb57b611aee1824607df29291fb35912dab9fb`. SHA du raccord : commit portant ce fichier, indiqué dans #112. Source Claude `4a091c2d7e250d2687ce0ac4dd3c5fd567dbade2`, HEAD relu `f8ffce658cd8e9d283d9a83f771c6176640d1b83`. Moteur typé #133 reçu au jalon 28. Contrat : `docs/contracts/ASSESSMENT-BATTERIES-EXPERIENCE-20261018.md`.

## Parcours développé

Programmes contient la vraie section Batteries Claude : carte identifiée, composer, nom, protocoles réels, ordre, repos et cibles facultatives. Les scènes de bilan/états/préparation et la confirmation d'arrêt sont les composants livrés, sans le prototype en mémoire. `BatteryJournalBinding` copie les faits de `AssessmentBatteryEngine.explain` et du journal. Aucun nouveau moteur ni reconnaissance de phrases : blocages par codes/faits, erreurs de vérification sans exception à l'écran. Résultats supprimés/inadmissibles distincts de « pas faite », jamais zéro.

Préparer ouvre le Benchmark existant ou la première prise de repères existante ; aucune épreuve maximale ne démarre depuis la batterie. Le contexte volontaire batterie/épreuve est un champ facultatif de BenchmarkConditions, valeur par défaut null : les anciennes données restent lisibles sans nouvelle table/version/migration destructive. Il n'est ni un résultat ni une confirmation technique.

Le résultat guidé, son activité existante et le lien de batterie sont écrits dans la même transaction `actBenchmark`. L'identité du test reste canonique ; correction et restauration relisent la même mesure. Date d'effort réelle dans attemptedAt ; compléter la dernière épreuve actualise le statut sans score global. Abandon/retrait du regroupement pendant l'effort conserve le résultat canonique, sans forcer son association. Une reprise après suppression peut remplacer le lien courant, sans ressusciter la mesure supprimée ni perdre l'historique.

Retour à la même batterie après la tentative ; résultat consultable/corrigeable via le Benchmark existant et détail Progrès existant. Association d'un ancien relevé uniquement sur geste explicite. Interruptions/reprises : reçus après relecture ; Undo compare la révision de batterie et refuse d'effacer un résultat arrivé depuis. Le bloc de première évaluation est identique octet par octet, contrôle ajouté au manifeste. Aucun changement aux règles Luc Léger/Cooper ou illustrations.

## Qualification réelle et restante

Run `39273642779`, SHA `73eb57b611aee1824607df29291fb35912dab9fb` : `:app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin --dependency-verification=strict --no-daemon --console=plain` réussi, 76 tâches, 6 min 1. Ce succès compile le jalon 28, pas le présent raccord. Tests non démarrés : la tâche agrégée Android `:connectors:test` n'accepte pas `--tests`. Commande corrigée en `:connectors:testDebugUnitTest`, sans modifier un test ni un seuil.

Tests écrits, non encore exécutés à la publication : BatteryJournalBindingTest (5), BatteryCanonicalJourneyTest (6), BatteryRealHostJourneyTest (3). Ils portent sur le vrai binding, les composants Claude, le réducteur/dépôt Room, correction, suppression/reprise, restauration idempotente, contexte legacy et Undo périmé. SportConvergenceJourneyTest conserve les valeurs fonctionnelles exactes 5 puis 8 et l'épreuve manquante dans les tags de la scène Claude. Les tests existants de première évaluation restent intacts.

CI interne corrigée : compilation puis réception moteurs/Experience et parcours Robolectric du SHA exact, sans APK ni signature. Contrôles locaux disponibles : assemblage/provenance, supply chain CI, déclencheurs bornés. Le cache Gradle local reste incomplet ; aucun téléchargement Maven répété. Aucun instrumenté, Galaxy, TalkBack physique ni recette 360 dp/200 % revendiqués.

## Limites et suite

Lire et corriger le run du nouveau SHA avant de déclarer ce raccord qualifié. Vérifier la navigation à froid/chaud et les annonces d'accessibilité ; le statut « reprise » historique n'est pas inféré sans preuve de révision, resumedAt reste absent tant que le journal complet de transition n'est pas lu. Les préparations maximales restent soumises aux causes moteur et au contrôle frais du démarrage. Qualification indépendante Oki reste utile après stabilisation, pas de répétition de ses campagnes anciennes. Santé/planning/Outdoor doivent ensuite être éprouvés sur le même arbre ; défauts physiques GPS/tuiles ouverts, #138 seulement diagnostic non reçu.

Rectificatif normatif du propriétaire du 19 octobre reçu dans PROJECT-LAWS : achever toutes les capacités engagées, laboratoires et Experience compris ; pas de nouvelle idéation obligatoire ni nouveau chantier indépendant. Aucune APK utilisateur avant autorisation du jalon. Aucun secret, permission Android, clé, dépendance ou sécurité modifiés.

## Reprise après compilation et diagnostic de coût

Run `39276092651`, SHA exact `8b14a195d9892dcf789fed13e63cfc292aed8bec` : moteur, domaine et connectors compilés ; `:experience-2027:compileKotlin` refusé sur trois références à `MarkerVerdicts`. Aucun test démarré, aucun vert déduit. Correction : seul le formateur de dates `dayFr(LocalDate)` de Claude TrainingReport.kt est repris localement dans Batteries, sans réimporter l'autre verdict et son analyseur de phrases. Le retour explicite rejoint désormais Programmes, le reçu porte une région d'annonce accessible. Nouveau run nécessaire au SHA portant ces corrections.

Diagnostic notification, sans modification du test ni du seuil : sonde autonome du même corps de méthode (artefact portable du cycle 19, assertions adaptées, **pas JUnit/Gradle**) : appel isolé 7372,37 ms, échec ; CPU utilisateur 9,23 s, système 2,34 s ; trois pauses GC totalisent environ 118 ms. Deux appels dans la même JVM : premier 2122,21 ms, échec ; second 528,63 ms, réussite. Cette comparaison observe une différence entre premier et second appel ; l’initialisation/JIT est une hypothèse étayée, sans cause exclusive ni performance Galaxy démontrée. Les GC ne suffisent pas à expliquer les 7,37 s. Le code reçoit des agrégats et ne parcourt aucune trace. Le succès Oki 182,49 ms reste attaché à 6309bdf7. Les échecs locaux sont conservés ; aucune préchauffe ni borne du test n'a été modifiée.

Reproduction : `NotificationOrderProbe.java` dans `tools/beta-convergence/probes/`, à compiler avec Java 17 et exécuter avec le classpath du test moteur (ou l'artefact autonome produit par `verify-outdoor-cycle19.py`). La sonde appelle la méthode deux fois, publie les deux assertions et sort en erreur si l'une échoue. Elle ne déclare pas JUnit vert. Les premiers essais de diagnostic n'ont pas exécuté ce test (outil `/usr/bin/time` absent, puis dépendance JSON du lanceur global manquante) ; la sonde isolée évite le lanceur géométrique.

`check_compose_imports.py` local : 11 signalements, non considéré vert ; certains fichiers référencés sont absents du checkout partiel, d'autres appels sont `Math.cos`/launch déjà compilés. Aucune suppression d'import ou de garde sur cette seule base. La compilation GitHub sur un checkout complet est la contre-épreuve réelle ; les sources instrumentées restent à compiler/exécuter séparément.

## Compléments de réception et qualification bornée

Deux contre-épreuves supplémentaires portent le lot à **16 nouveaux cas écrits** (5 binding JVM, 7 Room/Robolectric, 4 parcours Compose). La carte du vrai Programmes ouvre l'identité choisie puis y revient ; Progrès réutilise sa page sans conteneur défilant imbriqué. Une association faite pendant l'effort ne remplace pas le lien concurrent et ne fait jamais perdre la nouvelle mesure canonique : elle reste dans Progrès et l'absence d'association est dite. Le test de suppression utilise une vraie tombe de journal, pas un lien orphelin illégal. L'attente du scénario 5 → 8 vise maintenant le texte effectivement rendu par la projection asynchrone ; aucune assertion de valeur, de manque ou d'unicité n'est supprimée.

Contrôles Python réellement exécutés sur l'arbre de travail issu de 6a7994da : `python3 -m unittest discover -s tools -p test_ci_supply_chain.py` (11/11), `test_check_workflow_self_trigger.py` (18/18), `test_check_workflow_refs.py` (6/6). Les trois validateurs CLI sont verts. `py_compile compile-qualification.py` vérifie la syntaxe seulement, pas son exécution CI ni Android.

Le run 39277095766 de 6a7994da est encore dans l'étape de compilation lors de ce checkpoint, au-delà de 17 minutes contre 6 min 1 au premier jalon. Aucune cause de blocage/deadlock/mémoire affirmée, aucune qualification déduite. Pour le SHA suivant : compilation strictement identique dans ses tâches, mais heap du compilateur CI porté à 4g seulement pour ce processus, budget technique de 20 minutes et traces de threads/métriques cgroup toutes les trois minutes. Ce paramétrage du banc n'est ni une correction démontrée du produit ni un relâchement de test. Les JVM de tests reprennent les réglages du dépôt ; seuil notification inchangé. XML et traces techniques internes conservés trois jours, aucun APK/AAR/SDK/clé parmi les artefacts.

Après les parcours ciblés verts, la CI reçoit la régression transversale domain-model/content/engine-core/experience-2027/data-local. Ce n'est toujours pas le gate complet de tous les parcours app-ui ni une instrumentation. SDK Samsung privé non fourni à cette CI : branche sans Samsung, aucune validation du connecteur propriétaire ou Galaxy.


La qualification obsolète de 6a7994da dépasse vingt minutes dans l'étape de compilation alors que le code a été complété et publié à `4ee668772baaa912994ce837459d9a64b39fc046`. Le workflow de **qualification seule**, sans publication d'application ni écriture du dépôt, remplace désormais les runs d'anciens SHA quand un nouveau code arrive sur la branche exclusive. Le run annulé reste non qualifié ; ses journaux sont conservés, aucun échec transformé en réussite. Cela ne modifie aucun workflow Preview/Release ni une publication d'application en cours. Reprendre le run exact du nouveau HEAD avec les diagnostics bornés, sans demander à Oki une répétition de ses anciennes campagnes.


## Rectification par les journaux terminés — 6a7994da

Les réponses d'état `jobs/steps` ont continué d'indiquer une compilation en cours après sa fin. Le journal terminé de `39277095766`, job `118144214049`, et la collection des runs contredisent ce relevé : compilation stricte **réussie le 19/10 à 15:29:59 UTC, en 8 min 45 s**, puis fin du run à 15:32 UTC. La durée de plus de vingt minutes évoquée plus haut était une interprétation erronée de métadonnées périmées, **pas un blocage de compilation démontré**. L'ancien run n'est pas déclaré annulé : il est terminé en échec de test.

Résultats réellement exécutés sur `6a7994da1dc42ec4eac0ba2610212182fd4dee96` : RouteVariantTransportTest 6/6 ; OnDemandTypedAdapterTest 9/9 ; SessionSwitchJourneyTest 10/10 ; BatteryJournalBindingTest 4/5. Total **29 réussis, 1 échec, aucun ignoré**. L'échec est `unfinishedAndDeletedScoresNeverBecomeZeroOrSuccess` : fixture créant un lien sans test/tombe, rejetée par SportJournalValidation. Correction déjà publiée à `4ee668772baaa912994ce837459d9a64b39fc046` : vraie tombe de suppression, contrôle d'intégrité conservé. Les tests engine-core n'ont pas démarré avant cet échec (leur compilation était parallèle) ; aucun parcours app-ui/Robolectric de cette campagne n'est revendiqué.

Puisque 6a7994da a effectivement compilé avec les réglages du dépôt, l'augmentation préventive à 4g du compilateur CI est retirée : aucune preuve ne l'impose. Le budget borné et les traces techniques restent un outil de diagnostic futur, pas un correctif à un deadlock allégué. La règle de remplacement concerne uniquement cette qualification interne en lecture ; aucun workflow de publication n'est modifié. Les nouveaux HEAD doivent fournir leurs propres résultats.

Les 35 tests Python de supply chain (11), déclencheurs (18), références (6), ainsi que verify-assembly, ont été réexécutés et passent au SHA `8583f11a18609c62dce69f14febba68eb026d5d1`. Ils ne valident pas Android. Les commentaires précédents sur les tests non exécutés désignent leur état au moment de chaque publication ; le présent tableau et les liens CI dans #112 donnent les exécutions ultérieures exactes.


## Première réception complète ciblée — da826ee6

Run https://github.com/paulhug/programme-sport/actions/runs/39281055451, SHA **da826ee66ad4e6f1a02279953cd40e0de3476f1b**, job 118155621284 : compilation stricte app/tests hôtes réussie **9 min 10 s**, réception moteurs/Experience **2 min 16 s**, app-ui **1 min 55 s**. **161 cas exécutés, 160 réussis, 1 échec, zéro ignoré** ; détail machine `30-RESULTATS-da826ee6.json`. Les journaux terminés montrent l'exécution réelle, malgré les réponses d'état restées « queued ».

- Moteur : **65/65** (batteries 12 + causes typées 10, Coach/Planning 8, Trail 4, variantes 6, notifications 7, export mesuré 5, unités 2, consolidation 7, attribution 4).
- Connectors **6/6** ; Experience **24/24** (binding batteries 5, pont typé 9, SessionSwitch 10).
- App-ui **65/66**, dont 19 tests hôtes purs et 47 cas Robolectric/Room. Batteries : **7/7 Room** (résultat atomique, correction, restauration idempotente, interruption sans score, abandon, concurrence et tombstones, Undo périmé, legacy), **3/4 parcours Compose**. Programmes → batterie choisie → retour, prise de repères sans résultat implicite et interruption/Undo/Progrès passent. Première évaluation existante **4/4**, Santé v2 **9/9**, restauration Santé **2/2**, SAF **2/2**, départ journal **1/1**, notifications **6/6**, enregistrement **3/3**, correction civile **1/1**, planning/reçus **3/3**, gardes séance **15/15**, hôte SessionSwitch **4/4**, parcours SessionSwitch **2/2**, convergence Sport **3/3**.

L'unique échec est le sélecteur `battery-form-name-error` (ligne 55) : le nœud est bien présent une fois dans l'arbre **non fusionné**. Correction du test selon le helper `text(tag)` de Claude Battery2027JourneyTest (source 4a091c2d) : `useUnmergedTree = true`, mêmes textes, mêmes conditions de création, mêmes assertions d'absence de score/activité. Aucune modification du texte de production, aucun test désactivé. Le reste du scénario de composition n'a pas été atteint dans ce run : il doit être exercé par le nouveau SHA.

Autre correction de raccord : un score canonique dont le protocole a disparu ne doit pas devenir « Pas faite ». Le bilan dit maintenant « Résultat enregistré et conservé ; protocole indisponible dans le catalogue. » et ne fabrique aucune unité. Contre-épreuve ajoutée, total désormais **17 nouveaux cas écrits** (6 binding, 7 Room, 4 Compose), à exécuter sur le nouveau HEAD. Le contexte facultatif est annoté EncodeDefault.NEVER : absent du JSON lorsqu'il est null, sans changer les anciens payloads hors batteries ni assouplir Codec.ignoreUnknownKeys ; contexte non nul toujours persisté/restauré.

Coût notification réel sur ce SHA : **404,005215 ms** pour 20 000 cartes, borne de 2 000 ms intacte ; les six cas du service passent. Le rouge autonome n'a pas été effacé et aucune performance Galaxy n'en est déduite.

La régression transversale complète n'a pas démarré après l'échec app-ui ; le prochain run doit la recevoir après les cas ciblés verts. Le SDK privé Samsung, l'instrumentation et la recette Galaxy restent non validés. Aucun nouveau résultat attribué au futur HEAD.
