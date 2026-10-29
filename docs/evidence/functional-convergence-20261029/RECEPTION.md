# Convergence fonctionnelle — réception en qualification, 29 octobre 2026

Base vérifiée : `95cfb4d37dc90b779d91297971fcefbfca2d8d2e`, branche `codex/integration-experience-190-20261027`, PR #209. Ce reçu sera complété par les résultats du SHA de code publié. Aucune qualification native n’est revendiquée avant son exécution.

## Corrections de production

1. **État périmé après correction de séance clôturée.** Une commande RESET_STEP fait passer le réducteur à ABORTED et retire les résultats de l’exercice. Repository republiait les nouvelles séries mais conservait l’ancien état COMPLETED de l’activité. La contre-épreuve obtient `expected PARTIAL but was COMPLETED` sur la production de référence. La projection reprend maintenant l’état du réducteur pour RESET_STEP : PARTIAL s’il reste des séries, ABANDONED sinon. Identité, instant, sources et métadonnées personnelles sont conservés. Une EDIT_RESULT ou RESET_STEP ne ressuscite pas une activité explicitement annulée. La contre-épreuve additionnelle a échoué sur le premier correctif (`expected CANCELLED but was PARTIAL`) ; la correction finale préserve explicitement CANCELLED. Le rouge est conservé dans `cancelled-reset-red`.
2. **Retour Santé perdu après longue conversation.** Le test existant `HealthAssistantJourney152Test.historyTransfersItsSourceAndPeriodAndReturnsToTheSameCursor`, non modifié, échoue après l’explication et « Voir pourquoi » : `assistant-return-health` est dans l’en-tête paresseux qui n’est plus composé. La même action et le même libellé sont rattachés à la navigation existante, au lieu du contenu du fil. Aucun texte de réponse n’est réduit et aucune nouvelle interaction n’est créée. Le parcours hôte existant repasse sans modifier ses assertions ; la recette clavier/rotation/P4 sera rejouée sur le nouveau code.

Fichiers de production : `data-local/.../LocalStore.kt`, `app-ui/.../AssistantScreen.kt`. Pas de règle de prescription, format, schéma, KDF, permission ou signature modifié.

## Histoire synthétique et contrats

La fixture partagée hôte/instrumentation contient 26 semaines de course et musculation, deux objectifs simultanés, disponibilités, restriction déclarée résolue, suspension déclarée sous protocole, activités partielles/abandonnées et sortie Outdoor TO_REVIEW. Elle utilise les écritures du Repository existant ; les antécédents sont des déclarations SYNTHETIC, pas des observations de matériel. La correction est exécutée par SessionCommand. Aucune fabrication de projection dérivée.

Contrôles intégrés : même identité séance/activité, suppression des séries, état corrigé, commande rejouée sans nouvelle révision, aperçu P4 périmé refusé sans écriture, sortie non vérifiée exclue puis revue explicitement, sauvegarde/restauration Sport répétée et relecture de la même revue. Le test Santé utilise le consentement du même journal avec le vrai AssistantHealthArchive et un magasin Santé distinct : absence d’autorisation, accord, correction et révocation. Aucun dépôt parallèle ni modèle de réponse fictif.

Les suites existantes complètent ces raccords : transactions P4 et annulation, invalidations UI, sessions/reprises, SelfModel/P8, semaine civile/DST, sauvegardes Santé/Sport/Outdoor et confidentialité. Les archives restent indépendantes ; aucune transaction globale revendiquée.

## SQLite et PHANTOM-02

La contention contrôlée utilise deux connexions natives Framework SQLite au même fichier et une transaction externe retenue par barrières. Le second écrivain doit échouer sans publication partielle ; après rollback, retry et réouverture réussissent, avec `integrity_check=ok`. C’est une épreuve de contention connue, **pas la reproduction de la cause historique de PHANTOM-02**.

PHANTOM-02 reste ouvert. Pour le diagnostiquer sur appareil : conserver SHA et phases de commande, relever la catégorie SQLite et les durées d’acquisition/transaction sans payload, reproduire avec les mêmes connexions et interruptions, puis comparer à une contre-épreuve causale. Un vert hôte ne ferme pas la réserve. SEC-O2 reste inchangée.

## Mesures Santé actuelles

`health-dense.json` : 60 enregistrements de série totalisant **1 095 600 points fins** sur cinq ans, vraies lectures et corrections. Trois lectures froides de projections donnent 3 036,95 / 2 541,67 / 2 343,86 ms ; cinq lectures chaudes 0,79–2,30 ms. Nouveau magasin avec projection persistante : 67,93 ms ; changement de période : 6,01 ms ; exclusion d’un point : 219,70 ms ; restauration : 179,04 ms ; ajout : 93,11 ms. Les décomptes attendus sont respectivement 1 095 600, 1 095 599 puis 1 095 601 ; l’original source reste identique.

« Froid » signifie caches mensuels dérivés effacés et nouveau HealthDataStore, sans purge du cache OS ni du JIT. Ces valeurs sont **Robolectric API34 / Framework SQLite / JVM**, pas ART, SQLCipher ou Galaxy. La série synthétique contient 60 fenêtres observées ; les autres jours restent inconnus, jamais remplis à zéro. Les codes de lecture Santé sont identiques à la base : aucune optimisation ni accélération causale revendiquée. Les anciennes mesures d’émulateur restent historiques ; elles ne sont pas comparables à ce runner. La dette de première lecture native reste ouverte jusqu’à mesure actuelle ; aucune perte de données achetée pour améliorer le temps.

## Échecs conservés

- Première fixture refusée : unité d’objectif incorrecte, remplacée par `GoalMeasure.REPS.unit`, sans changement des assertions ni du validateur.
- Contre-épreuve valide : état PARTIAL attendu, COMPLETED reçu, corrigé dans la production.
- Première passe ciblée : nom de setting de diagnostic refusé (corrigé selon le contrat existant) et vérification finale d’original trop grande pour un détail borné (contrôle exact effectué via l’historique source, pas par élargissement des limites). Les lectures denses elles-mêmes avaient réussi.
- Compilation du nouveau test de confidentialité : import SeriesKey manquant, corrigé.
- Campagne intégrée initiale : retour Santé existant rouge ; nouveau test de confidentialité attendait à tort zéro métadonnée explicative sur refus. Il contrôle maintenant le refus exact, l’absence d’ouverture et l’absence de valeur sensible ; la production de consentement reste inchangée.

Une commande multi-tâches dont les filtres ne portaient que sur la dernière tâche a été interrompue dès la détection de la sélection élargie ; aucun résultat partiel n’est crédité. La sélection explicite d’une tâche a été rejouée.

Les JUnit et journaux de ces échecs sont conservés distinctement des résultats finaux. Aucun échec n’est renommé succès, aucune assertion métier existante supprimée.

## Résultats hôte effectivement exécutés

- 56 cas Robolectric de la sélection intégrée, quatre cas de contexte supplémentaires distincts (60 au total), huit cas data-local, 52 cas JVM moteur, plus quatre contrats JVM C1/M6 rejoués : zéro échec, erreur ou ignoré dans les résultats finaux.
- Mesure dense distincte : un test réussi ; six cas ciblés réussis avant la campagne finale (dont quatre Repository et une contention), sans les additionner une seconde fois au total intégré.
- C0 : 74 tests ; C1 : huit contrats et revue reproductible des 35 scénarios/sept divergences ; C5 : 24 tests avec ses 74 fixtures négatives ; banc natif Python : 102 tests **simulés**, sans qualification matérielle.
- Compilation AndroidTest réussie ; instrumentation non encore exécutée au moment du commit de code. Les autres tests compilés ne sont pas déclarés exécutés.
- SHA-256, cas exacts, JUnit et deux deltas de production dans `VALIDATION-HOST.json` et les répertoires `final-*`.

## Fondations et livraison

C0/C1/C5 déjà reçus ne sont pas réintégrés ; données et corpus inchangés. M4 PROPOSED, cinq soutiens M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. #237 reste séparée ; #238 observée à `613e3c25a8381641bd2d6b1ab91173dfb33c83cf` mais non reçue.

La garde historique de C5 reste attachée à son SHA. Le nouveau contexte de convergence autorise uniquement les chemins examinés et leur SHA-256 exact ; les modifications de production sont déclarées, pas masquées sous « runtime inchangé ». Les autres fichiers sont toujours refusés. Aucun seuil de preuve M4/M6 abaissé.

Recette native prévue : deux parcours existants clavier/P4 et retour contextuel, nouvelle correction du journal avec recréation, retour à la vraie source Santé après plusieurs tours et boîte de preuves, mesure SQLCipher dense existante. API34/KVM requis ; aucun KVM ou émulateur local disponible. Le workflow existant de la convergence reste à permissions de lecture, déclenché seulement par le marqueur de qualification. Debug interne de banc, aucune livraison d’APK utilisateur. Galaxy/TalkBack réel/Samsung officiel/Gemma réel restent distincts et ne sont pas déduits de l’émulateur ou de l’arbre de sémantique.

## Traçabilité du candidat final

Premier code publié : `8a22955b5cb8d5b678f4ab423bd3bf82b70c48a6`. Contre-épreuve CANCELLED ajoutée ensuite et rouge conservé ; code final `6c69ef7cf87ab7d4c56c25585e9157770225ff63`. Le run 40870205962 a été annulé explicitement par le remplacement existant de recette, avant instrumentation ; il ne qualifie pas le code final. Le run 40871541299 reçoit le code final. Les reçus ultérieurs seuls ne changent pas ces entrées de compilation.

[Parcours et niveaux de preuve](PARCOURS.md), [commandes de reproduction](REPRODUCTION.md), [recette Galaxy](RECETTE-GALAXY.md), [inventaire des changements du candidat](CHANGED-FILES.json). Les preuves runtime ne sont pas renommées au SHA d’un commit documentaire ultérieur.

Questions maintenues pour Claude : revue des 47 périmètres M4 et de la relation candidate ; décision séparée sur les archétypes #237 et la réception future du dossier #238 ; accord consigné avant toute ouverture C2. Aucun de ces points n’est tranché ici.

Le reçu CI avait conservé le décompte historique 33 après ajout des quatre cas Repository. Le garde est corrigé à 37 avant exécution de la sélection CI ; aucune assertion métier ne change. Le run 40871541299 est remplacé avant instrumentation. Code produit et instrumentation restent identiques à 6c69ef7c ; seul le décompte du reçu et les documents évoluent.

## Résultat natif reçu et reprise ciblée

Source `421316409bb287369fdb38256b2980ebf08e2496`, run 40872780220 : **37 cas hôte CI réussis**, puis **trois passages natifs réussis et deux échecs de fixture**, aucun ignoré. Le run reste rouge. Les résultats originaux, empreintes APK et diagnostics sont conservés dans `native-42131640`, avec explication dans NATIVE-42131640.md.

Clavier/P4, retour contextuel et journal corrigé/recréé sont reçus à leur vrai SHA. La reprise corrige seulement la question du scénario Santé et l’ordre des fixtures : le banc conserve base/Keystore, donc le test dense exigeant une archive vide précède l’alimentation Santé. Aucun effacement ajouté, garde ou assertion métier affaiblie. Seules les deux invocations échouées sont rejouées. La production et le reste de la classe native sont identiques (REUSED-NATIVE-INPUTS.json). Aucun passage ancien n’est renommé au SHA de reprise.

Le contrôle distant conserve #209 à 42131640 et trouve les six documents d’autorité identiques à leur ancêtre Claude ab208a6a. #238 est observée à 2bfdcee8a0522ccd9ccb3bf8516f326178372eaa, sans réception. Voir AUTHORITY-CHECK.json.
