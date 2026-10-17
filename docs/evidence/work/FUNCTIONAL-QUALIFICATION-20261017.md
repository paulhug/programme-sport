# Work — qualification fonctionnelle indépendante — 17 octobre 2026

## Verdict
**Préqualification JVM partielle acquise ; parcours utilisateur complets non qualifiés. Ne pas conclure à une bêta utilisable à partir de ces tests verts.**
89 tests JVM distincts : 88 réussis, 1 contre-épreuve rouge (consigne de prise en centimètres). 3 contre-épreuves Android supplémentaires écrites, non compilées et non exécutées.
Aucun correctif de production appliqué. Branche de qualification : work/functional-qualification-20261017, dérivée exactement de Samsung vérifié.

## Références réellement examinées
- Samsung vérifié au début et avant publication : `4ea29a54d0c8e1d97bb1565d6cbb7b9a6e5c328f`.
- APK 0.47 indiquée comme essayée par le propriétaire : `a54f85745a0cc31a20a7e96987516532bdfcf8ed`. Pas d'APK exécutée par Work.
- Entre ces deux SHA : un commit Santé, 11 fichiers Santé uniquement. Les sources métier et parcours sportifs examinés sont donc identiques. Les reproductions JVM ci-dessous valent pour ces sources de la 0.47 ; pas pour une interaction physique rejouée.
- PR Cursor #66 : `ec57eea695ca401d1ee2154b6876fb75e4898c5a`, stable à la dernière lecture. Malgré son titre « pas encore sur Samsung », SessionOnDemand.kt, SessionOnDemandBridge.kt et SessionOnDemandQualificationTest.kt ont les mêmes blobs que Samsung. Ne pas demander de réimporter ces trois fichiers ni présenter cette ancienne PR comme correction future des défauts relevés ici.
- SHA de livraison Work : voir la PR dédiée, dont le corps référence ce checkpoint. Aucun déplacement de Samsung, Cursor ou main.

## Banc et limites
Banc JVM existant réutilisé : JDK 17.0.20.1+1, Gradle 9.6.0, Kotlin 2.4.20, vérification stricte des dépendances, verrouillages des modules conservés.
328 blobs des modules domain-model/content/engine-core contrôlés exactement contre l'arbre Samsung avant et après exécution ; manifeste source joint. Catalogue Samsung exact, pas celui du Lab précédent.
Adaptations uniquement dans le snapshot temporaire : racine JVM à trois modules et lanceur Gradle du banc précédent. Aucun de ces changements de build n'est proposé au produit.
Environnement : ANDROID_HOME et ANDROID_SDK_ROOT absents, aucun SDK Android configuré dans le banc, JDK17 disponible. Pas de reconstruction de l'environnement Android ni d'installation longue. Aucun essai Robolectric, compilation Android ou test instrumenté revendiqué.
Les allers-retours fichier/Codec des nouveaux tests JVM portent sur des objets synthétiques : ils ne prouvent ni Room, ni SQLCipher, ni mort de processus, ni restauration de l'application.
Les documents opérationnels historiques attribuant encore l'intégration à Work sont supersédés par le mandat présent : qualification seule.

## Tableau des parcours
| Parcours | Action / effet contrôlé | Résultat réel | Limite et responsable |
| --- | --- | --- | --- |
| A1 — Première utilisation | Aucun objectif, historique ou charge : proposer puis accepter, sérialiser/relire la Session | Nouveau test JVM vert ; prescription possible, départ vide, aucun réalisé inventé | Démarrage UI et saisie complète à exécuter par Cursor |
| A2 — Consultation | Proposition sans mutation des activités/objectifs ; refus sans réalisé | Tests existants et nouveau contrôle verts | Coach.noteProposal peut écrire de la traçabilité ; pas de conclusion « zéro écriture de tout type » sur toute UI |
| B1 — Équipement / durée | Aucun matériel, tout confirmé, barre seule ; 20/30/60/90 min | 12 combinaisons dans un test JVM vert : disponibilité respectée, doses non inventées | Ce vert ne prouve pas la possibilité de demander explicitement une machine |
| B2 — Musculation avec matériel | Comparer les MAIN pour ces trois inventaires | Tous donnent wall_pushup/squat/bridge/calf sans historique ; durées 20/23/26/26 min | Besoin de sélection d'équipement ou d'exercice et amorçage de charge non satisfait par ce parcours ; Mistral + Cursor |
| C1 — Objectif précis | Choisir z-tractions après a-21km ; pause/archive/suppression changent Coach.focusedGoals | Nouveau test JVM vert | Navigation UI non exécutée |
| C2 — Feuille de route | Après sélection d'un seul objectif, ouvrir sa feuille | Revue : CoachScreen lie le bouton à activeGoals.first(), pas à focusedGoalIds | Incohérence de raccord à contre-éprouver ; nouveau test UI non exécuté ; Cursor |
| C3 — Gestion | Supprimer programme, conserver enfant détaché et autre objectif ; nettoyer sélection | 13 tests existants + contrôle JVM ciblé verts | Transactions, geste utilisateur et relecture non prouvés ici ; 2 tests UI + 1 dépôt préparés |
| D1 — Annulation avant réalisé | Accepter puis ABORT, relire Session, projeter activité | ABANDONED, zéro série, exclu des activités observées : JVM vert | Visibilité de l'action d'annulation sur téléphone ouverte |
| D2 — Arrêt partiel | Saisir réellement 5 squats puis arrêter, relire et projeter | PARTIAL, seule série saisie conservée : JVM vert | Ne constitue pas une saisie dans le formulaire Android |
| D3 — Réalisation confirmée / correction | Suites existantes SportJournalJourneyTest identifiées | Non exécutées dans ce lot | À exécuter avec les nouveaux tests de persistance ; Cursor |
| D4 — Supprimer essai fictif | Effacement ciblé, réouverture et absence dans Coach | Nouveau test Room préparé, non exécuté | Pas de clôture sur la base de Repository.delete seul |
| E1 — Premier test tractions | Aucun historique, barre confirmée, aucune douleur | Blocage JVM reproduit : repère facile complet <7 jours requis ; dose null | Protection maximale existante ; amorçage sûr et accessible à démontrer, sans retirer le garde-fou ; Mistral + Cursor |
| E2 — Prise relative aux épaules | Instruction sans demande de mesure en cm | Contre-test rouge : « Décrire la barre et la largeur de prise en cm » | Défaut de consigne/capacité, Mistral ; affichage Cursor/Claude |
| E3 — Sécurité | Tests Benchmark existants (12) | Tous verts | Aucune prescription maximale sans préparation recommandée par Work |
| F1 — Sauvegarde synthétique | Chiffrer/restaurer une Session, mauvais mot de passe rejeté | Nouveau test + 6 EncryptedBackupTest verts | Chiffrement JVM seulement |
| F2 — Conservation données | Supprimer objectif/programme/activité d'essai, restaurer ancien journal deux fois, rouvrir, vérifier réel et Coach | Nouveau test Room écrit, non compilé/non exécuté | Tombstones/restauration et SQLCipher réels non qualifiés |

## Défauts et contrats à traiter ensemble
### WF-01 — Consigne tractions en centimètres (reproduit rouge)
Source content/src/main/resources/base-fr.json, protocole guidé pullup : conditionsHint demande « largeur de prise en cm ».
Test : WorkFunctionalQualificationTest.pullupInstructionsMustNotRequireCentimetresForOrdinaryGripDescription.
Le champ Android est du texte libre : la revue de BenchmarkPlanning.create ne montre PAS un parseur imposant une valeur numérique en cm. Le défaut prouvé est la consigne trompeuse/contraignante, pas un refus technique de texte « plus large que les épaules ».
Responsable : Mistral pour contrat/catalogue, Cursor pour raccord, Claude pour formulation accessible. Conserver barre, prise reproductible et restrictions, sans exiger une mesure métrique.

### WF-02 — Premier test sans référence : chemin d'amorçage non démontré
BenchmarkPlanning.errors produit « Un repère facile complet de moins de 7 jours est nécessaire… » et suggestedDose est null ; BenchmarkHub désactive le départ si errors non vide.
La caractérisation JVM passe parce qu'elle constate ce garde-fou, PAS parce que le parcours est utilisable.
Besoin : point d'entrée clair vers une première évaluation sûre avec matériel déclaré, sans résultat historique fictif. La suppression générale des protections de test maximal n'est pas une solution. Aucun verdict d'absence de toute calibration dans l'app : son accessibilité pour ce scénario reste à prouver.

### WF-03 — Choix suivi et feuille de route divergent (revue, pas UI exécutée)
CoachScreen.kt:106–118 : les puces changent coachGoalIds ; le bouton appelle activeGoals.first().id.
Scénario : a-21km et z-tractions actifs, sélectionner uniquement tractions ; Coach.focusedGoals devient tractions mais le bouton reste celui du premier actif.
WorkGoalChoiceJourneyTest.selectingOnlyTractionsMustNotLeaveRoadmapBoundToFirstRunningGoal prépare l'action, vérifie le choix persisté puis le bouton attendu. Non exécuté.
Ne pas confondre ce chemin avec les liens par ID de Progrès, recherche et liste complète, qui sont correctement câblés à la revue et restent à tester réellement.

### WF-04 — Matériel présent ≠ séance avec matériel sélectionnable (observation JVM + revue)
Les 12 scénarios sans historique produisent les mêmes exercices principaux au poids du corps, même tout l'équipement confirmé. SessionChangeSheet reçoit bodyweightOnly depuis son appelant ; la feuille examinée ne fournit pas de choix d'équipement spécifique.
Cela protège contre la charge inventée mais ne remplit pas le besoin « choisir ma séance de musculation avec matériel ».
Mistral définit le contrat d'amorçage/choix et les doses sûres ; Cursor rend ce choix accessible et persistant ; Claude explique les champs. Ne pas simplement forcer un poids arbitraire.

### WF-05 — Contrats de persistance encore sans preuve exécutée
Le dépôt expose deleteGoal/deleteGoalProgram/delete et les écrans ont des actions, mais cela ne suffit pas à qualifier suppression ciblée, restauration ancienne et conservation du vrai réalisé.
Les contre-épreuves Room et navigation sont candidates. Aucun bouton n'est déclaré « corrigé » ici. Compréhension novice, découverte de l'annulation et saisie physique restent ouvertes.

## Tests réellement exécutés et commandes
Dans le banc isolé, sport43-launch.py fixe JDK17, cache et TLS système ; borne 600 s par commande, --dependency-verification=strict, --no-daemon.
```sh
python3 sport43-launch.py functional-run SessionOnDemandTest SessionOnDemandQualificationTest SessionOnDemandVolumeTest SessionOnDemandBridgeTest GoalLifecycleCleanupTest GoalLifecycleTest
python3 sport43-launch.py functional-run WorkFunctionalQualificationTest BenchmarkTest EncryptedBackupTest
python3 sport43-launch.py functional-run WorkFunctionalQualificationTest
python3 sport43-launch.py functional-run BenchmarkTest EncryptedBackupTest
```
- Premier groupe : 62/62, exit0, 1m08.
- Premier essai de compilation du nouveau test : paramètre at oublié dans la fixture Source ; corrigé uniquement dans le test Work, zéro test exécuté dans cet essai. Journal conservé.
- Deuxième groupe exécuté : 27 cas, 26 verts, un rouge ; 32 s.
- Dernier rejeu ciblé : unité de la fixture course corrigée de reps à s, mêmes assertions ; 9 exécutés, 8 verts, même échec de consigne ; exit1, 28 s. Résultat final dans le journal et XML joints. Ne pas compter ce rejeu comme de nouveaux cas distincts.
- Conservation des preuves : Gradle remplace les XML à chaque sélection. Les 18 cas Benchmark/EncryptedBackup ont été rejoués seuls pour conserver leurs rapports complets avec les six XML du premier groupe et celui de Work : 18/18, exit0, 8 s. Ce rejeu ne compte pas comme nouveaux cas.
- Total distinct retenu : 89, dont 9 nouveaux JVM (116 exécutions de méthodes avec les rejeux). Aucun ignoré. Les XML de chaque classe comportent les horodatages ; les fichiers du premier groupe sont conservés par Gradle mais ne sont pas présentés comme relancés dans le second.
- 3 nouveaux tests Android (deux Compose, un Room) : écrits uniquement. Les suites Android existantes ne sont pas ajoutées au total.

## Reprise ciblée proposée à Cursor (non exécutée)
Depuis un checkout complet de la branche de qualification, environnement Android déjà opérationnel, sans signature :
```sh
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.WorkGoalChoiceJourneyTest --tests com.programmesport.adaptive.WorkFunctionalPersistenceTest --tests com.programmesport.adaptive.SportJournalJourneyTest --tests com.programmesport.adaptive.OnDemandJournalStartTest --tests com.programmesport.adaptive.ProgressGoalLifecycleJourneyTest --console=plain
```
Borner cette campagne ciblée à 15 minutes et conserver XML/dernier test démarré si interrompue ; ne pas lancer le gate neuf modules. Debug sans SDK Samsung ne qualifie pas les raccords Samsung.
1. Cursor/Mistral traitent ensemble WF-01 à WF-04, chacun dans son périmètre ; aucun changement de règles par Work.
2. Cursor compile et exécute les trois nouveaux tests Android puis les suites de journal/correction existantes. Ajuster une fixture incorrecte avec preuve, pas une assertion pour masquer un défaut.
3. Requalifier le nouveau SHA exact ; ne pas réutiliser ce verdict pour un HEAD qui a avancé.
4. Avant bêta : geste réel de choix matériel, premier test sûr, second objectif, annulation, suppression ciblée et relecture. La recette doit être compréhensible sans lexique préalable ; propriétaire/Claude + Cursor.

## Livraison
Seuls trois fichiers de test et docs/evidence/work/functional-20261017 sont ajoutés, avec ce checkpoint docs/evidence/work/FUNCTIONAL-QUALIFICATION-20261017.md. Aucun contrat métier créé : les attentes de parcours sont candidates à vérification, les garanties existantes conservées.
Prêt pour prochaine préqualification : banc JVM et reproductions, tests Android candidats. Non prêt : déclaration « parcours A–F validés » ou bêta qualifiée.
Aucune nouvelle infrastructure, workflow, clé, secret, Release, fusion ou APK. Retrait possible par abandon de la branche/PR de qualification ; aucune incidence production.
