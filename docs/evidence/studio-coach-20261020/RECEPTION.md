# Studio et coach vocal — réception du premier lot

## Capacité utilisable vérifiée

Sur `bbef66196ff23d17c20ddf3d7854e07273d7d7dd`, le ciblé du [run39452987223](https://github.com/paulhug/programme-sport/actions/runs/39452987223) réussit le parcours Android sous Robolectric : créer un modèle, le sauvegarder, fermer l’éditeur, recréer l’Activity, retrouver le modèle, modifier sa dose à six répétitions, vérifier la séance, démarrer, valider les échauffements et une série personnelle, terminer puis retrouver exactement le réalisé dans l’activité canonique. Les étapes non effectuées ne deviennent pas des résultats.

Le brouillon garde ses champs partiellement saisis et son exercice en cours de modification. Une copie est indépendante ; une révision périmée ne peut pas écraser le modèle courant. Modèle et brouillon sont enregistrés ensemble dans la transaction Room. Les tests ferment et rouvrent la base sur disque, puis restaurent deux fois la sauvegarde sans doublon ni activité inventée. Les refus actuels (séance déjà ouverte, discipline indisponible, matériel absent) restent appliqués.

La première tranche du Studio couvre les mouvements de renforcement/mobilité et les blocs compatibles du catalogue. La course conserve son accès guidé. Crawl et vélo restent hors de cette tranche pour conserver leurs confirmations ponctuelles ; le pack les classe « cardio », ce que le contrôle commun UI/moteur prend explicitement en compte. Ce lot n’achève pas l’éditeur multisport N4 complet.

Le coach vocal est raccordé à la séance canonique : activation volontaire pour la séance, sélection d’une voix française installée ne nécessitant pas le réseau, lecture des doses et repos, échéance monotone, arrêt des annonces périmées après pause/correction/fin. La transition nomme l’exercice suivant admissible, pas celui qui vient d’être achevé. Aucun microphone, aucun résultat créé par une annonce, aucune reprise automatique de la voix après mort du processus. Les règles pures sont vérifiées ; la synthèse effectivement audible sur un appareil reste une preuve séparée.

## Preuves et limites

- A, données et calculs : ciblés de persistance, sauvegarde, révisions, sécurité et politique vocale réussis sur `bbef6619`.
- B, parcours utilisateur : ciblé ci-dessus réussi sur le même SHA avec le vrai AppModel, le dépôt et le moteur, sous Robolectric. Recréation d’Activity et réouverture de base sont testées séparément ; aucune mort de processus Android physique déduite de ces tests.
- Gate consolidé : run39452987223 terminé en échec, 3 746 tests, trois échecs, aucune erreur ni test ignoré. [Reçu XML transcrit](host-receipt.json). Le parcours Studio passé isolément manque une attente de disponibilité du champ sous charge de suite. Deux échecs concernent le code d’itinéraire hérité du socle : ancien ordre attendu des sondes et rejet d’un tronçon valide contre l’empreinte du trajet complet. Le verdict rouge est conservé ; les corrections sont reçues séparément.
- C, Android natif : [run39449064535](https://github.com/paulhug/programme-sport/actions/runs/39449064535) sur `2c49c900dca741e0a7286ace60f9fc39de0bc97a`, recette officielle `journal-order`. Préparation SDK/émulateur et boot KVM réussis ; les trois fixtures strictes compilent. Le cas du journal passe seul (1/1), puis les deux classes NativeDatabaseDurabilityTest et NativeJournalRecoveryTest passent (17/17), sans échec ni test ignoré. Le cas ciblé est exécuté deux fois, ce ne sont pas 18 tests distincts. [Reçu JSON vérifié contre les hashes des fixtures](native-receipt.json). La SQLiteDatabaseLockedException historique n’est pas reproduite ; sa cause reste inconnue et la réserve globale est conservée, sans nouvelle campagne identique. Aucun test Galaxy, voix physique, GPS/GPU réel, mode avion ou SDK Samsung déduit de ce run.

Les contrôles locaux de chaîne CI, de références, d’auto-déclenchement, de genres du journal, les six tests de leur contrôleur et les 81 tests Python du banc natif réussissent. Ces derniers vérifient le banc, pas Android. Le cache Gradle local ne contient pas toutes les dépendances épinglées ; aucune compilation Kotlin locale revendiquée.

## Corrections nécessaires à la réception

| SHA / run | Résultat et correction |
| --- | --- |
| `6929b60d` / 39445741983 | Compilation principale/tests hôtes et persistance Studio réussies. Parcours interrompu avant ses gestes : accès Activity depuis fixture IO. ViewModel obtenu avant la fixture. |
| `76633f93` / 39447931923 | Compilation réussie. Le parcours demandait un défilement à la recherche globale fixe ; les helpers vérifient désormais la visibilité. Le test de ressources prenait son compteur avant le diagnostic de la première observation : synchronisation de ce point de départ, assertions sur écritures/snapshots/ressources conservées. |
| `05d3c0d8` / 39450810682 | Compilation et trois tests de persistance/sécurité réussis. Le parcours atteint la séance et valide un effort, mais ne voit pas la commande de fin dans la feuille partiellement ouverte. Ouverture complète de la feuille d’outils ; parcours renforcé avec la série personnelle et le bilan. |
| `bbef6619` / 39452987223 | Compilation et ciblés Studio/voix réussis ; consolidé terminé avec les trois échecs explicités ci-dessus. |

Les runs hôtes intermédiaires `39449064485` et `39450515405` (`fdfba952`) ont été remplacés explicitement par des correctifs dont la nécessité était déjà démontrée ; aucun verdict n’en est repris. Le diagnostic natif indépendant a été conservé.

## Convergence et suite

Base #112 revérifiée : `3011d900face23e233b144ac6d8334563cd377b4`. PHANTOM-02 est conservée, pas refaite. Derniers HEAD Claude lus : `dabe4ec655cea975d9e5e496c67b638244375ab7` (L-CL-29) et `7e57f393d3c58d058dc361ec47dffd9f1826463c` (L-CL-28) ; les trois corrections de SessionSwitch du dernier relais sont déjà présentes dans le socle.

Outdoor #145 reste à `a13937fa891f9d94061b378480ed904d563dc994` au relevé. [Revue précise](OUTDOOR-RECEPTION.md) : remplacement de document avant publication durable et empreinte de corridor ignorant la géométrie intermédiaire, à corriger avant intégration. Aucune modification de la branche GrokBot.

Poursuivre N4 multisport puis N7/N8 sur ces composants, N1 sur les batteries canoniques et N2 sur course/parcours/chronométrage existants. N5/N6/N9 restent chez GrokBot ; Claude conserve esthétique et illustrations. Aucun merge, APK utilisateur, signature ou livraison Samsung/main.

## Corrections de réception du consolidé

Le champ Studio attend désormais sa présence dans l’arbre sémantique fusionné et sa visibilité avant saisie ; aucune assertion métier retirée. La vérification des requêtes impose exactement deux sondes de routage, ordinaire puis `prefer importance=6`, conformément au moteur de variantes déjà intégré.

Le contrôleur conserve un tronçon partiel uniquement s’il appartient aux segments READY de la génération courante et correspond à ses propres extrémités, forme point-à-point et mode. Il conserve son origine et son nom de tronçon ; il n’est jamais déguisé en trajet complet. L’échec réseau, la reprise sans recalcul du bon tronçon, l’invalidation et le cas où seul le second tronçon réussit sont vérifiés. La correction est sur la branche de convergence Studio, sans écriture sur la branche Outdoor.

La réception du [run39457612447](https://github.com/paulhug/programme-sport/actions/runs/39457612447) sur **`5f1fcaf82cbd59798cafc23b2ab140909ee6717b`** réussit : compilation de toutes les sources hôtes, ciblés Studio/voix/runtime/fraîcheur et tout le module connectors, **216 tests, zéro échec/erreur/ignoré**. [Reçu vérifié depuis l’archive et son source-sha](corrections-receipt.json). Le parcours avec recréation, dose de six répétitions et bilan réel repasse ; les deux cas de tronçons partiels et la reprise passent. Ce ciblé ne remplace pas rétroactivement le verdict du consolidé ; les autres modules inchangés ne sont pas relancés.

## Points de reprise dans le code existant

- N4/N7 : `WorkoutStudio` et le Builder portent désormais la persistance. Raccorder les disciplines à `MultisportOnDemand`, `MultisportContract` et `MultisportJournal`, en conservant les confirmations de piscine/matériel et les restrictions ; ne pas élargir simplement le filtre d’exercices. La pédagogie aquatique de N7 reste à développer.
- N1 : `AssessmentBatteryScreen`, `Battery2027`, `AssessmentBatteryEngine`, `BatteryResultLink` et le dépôt transactionnel existent. Le parcours de simulation doit conserver les protocoles/résultats canoniques et leurs liens, sans second chronomètre ni barème inventé.
- N2 : `RunningBenchmark`, `RunningBenchmarkSetup`, `RaceFeasibility`, les traces de course et `RunningRoute.id` sont les points de raccord. La comparaison à une performance antérieure doit qualifier ses données et le parcours avant d’annoncer une avance/un retard.
- N8 : réutiliser les `Step`/`Session`, le runtime des chronomètres et `SessionVoicePolicy` ; rounds et résultats réels doivent rester dans le journal existant. Aucun environnement combat autonome livré dans ce lot.
