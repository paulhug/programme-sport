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

Diagnostic notification, sans modification du test ni du seuil : sonde autonome du même corps de méthode (artefact portable du cycle 19, assertions adaptées, **pas JUnit/Gradle**) : appel isolé 7372,37 ms, échec ; CPU utilisateur 9,23 s, système 2,34 s ; trois pauses GC totalisent environ 118 ms. Deux appels dans la même JVM : premier 2122,21 ms, échec ; second 528,63 ms, réussite. Cette comparaison démontre un effet d'initialisation/ordre dans ce banc ; elle ne démontre ni sa cause exclusive ni une performance Galaxy. Les GC ne suffisent pas à expliquer les 7,37 s. Le code reçoit des agrégats et ne parcourt aucune trace. Le succès Oki 182,49 ms reste attaché à 6309bdf7. Les échecs locaux sont conservés ; aucune préchauffe ni borne du test n'a été modifiée.

Reproduction : `NotificationOrderProbe.java` dans `tools/beta-convergence/probes/`, à compiler avec Java 17 et exécuter avec le classpath du test moteur (ou l'artefact autonome produit par `verify-outdoor-cycle19.py`). La sonde appelle la méthode deux fois, publie les deux assertions et sort en erreur si l'une échoue. Elle ne déclare pas JUnit vert. Les premiers essais de diagnostic n'ont pas exécuté ce test (outil `/usr/bin/time` absent, puis dépendance JSON du lanceur global manquante) ; la sonde isolée évite le lanceur géométrique.

`check_compose_imports.py` local : 11 signalements, non considéré vert ; certains fichiers référencés sont absents du checkout partiel, d'autres appels sont `Math.cos`/launch déjà compilés. Aucune suppression d'import ou de garde sur cette seule base. La compilation GitHub sur un checkout complet est la contre-épreuve réelle ; les sources instrumentées restent à compiler/exécuter séparément.
