# Candidate ponctuelle de convergence Outdoor

> Reçu initial à `e9547a831`. L’état courant des réceptions, de l’IA et du premier relevé C2 est dans [l’actualisation](finalisation/RECEPTION.md).

Base conservée : `main@69292b2abf855d94b018e322a4419f9a8e41793b` ; #261 `759c9646e2701935d97ce91a66edc895da0b824b` est ancêtre de la candidate. Aucune fusion dans main.
Branche : `codex/convergence-outdoor-20261101`.

## Lots sélectionnés

- Claude : delta réel `3d21c8bf..cae1fd1e53d9bda19496eb97bb7e00c4151cd095`, sans écraser #261 ni le parcours sportif de main. #259 reçu uniquement par ce lot. C2 et D-24/D-25 conservés ; le transport cloud reste un chantier annoncé par Claude, pas une fonctionnalité développée ici. Outils ai-bench : syntaxe vérifiée, aucun modèle ou fournisseur exécuté.
- GLM #262 : douze fichiers au HEAD final `21f61ff6852b50ecea2f13eacd55aa435fd595c8`. Deux recoupements de textes avec Claude résolus sans perte ; les douze fichiers correspondent exactement à la source GLM finale. Aucune politique, condition métier ni valeur de protocole modifiée.
- MiniMax #260 : quatre fichiers du delta `4b64594099f0f0de037d590ba0074724335ba96e`. Clôture avec étapes différées et présence en cours de séance ; le différé reste non réalisé dans le bilan. Aucun historique de récupération fusionné.
- Sources conservées ; ni SportLoopJourneyTest ni AssistantScreen modifiés par cette convergence.

## Développement et acquis réutilisés

| Élément | Développement reçu ici | Capacités préexistantes réutilisées |
| --- | --- | --- |
| L1 | Cible logique stable malgré une nouvelle lambda ; aperçu privé ; toucher et appui long exigent confirmation ; annulation/changement de cible/propriétaire/pause sans écriture. | Hôte gestuel #261, projection MapLibre, confirmation existante. |
| L2 | Déplacement direct d'un marqueur identifié par son étape ; conservation de l'ID et du libellé ; annulation ; invalidation après confirmation ; restauration du tracé par undo seulement si encore qualifié. Marqueurs superposés : pas de choix arbitraire. | RouteWaypointEdits, RouteFreshness, planificateur et cache des tronçons. Le test démontre trois demandes initiales puis une seule pour le dernier tronçon déplacé. |
| L6 | Distinction ancien/en cours/partiel/complet/absent ; identité affichée près des actions ; pas de sauvegarde, export ou départ du tronçon comme parcours complet ; aucun mélange des tronçons de remplacement avec l'ancien tracé. | Dépôt chiffré, liste des parcours, chargement canonique et sortie existants. Réouverture du parcours effectivement enregistré puis suivi de ce même objet démontrés. |
| L3–L5 | Aucun développement revendiqué. | Hors ligne, enregistrement, journal et export existants préservés. |

## Preuves D-18

185 tests ciblés distincts réussis, zéro échec final, zéro ignoré : détail et empreintes des XML dans [TESTS.csv](TESTS.csv).
103 engine-core (dont les six tests C2 et les garde-fous Assistant), 24 experience/training, 25 connectors, 33 app-ui.
Les méthodes et fichiers inchangés réutilisent leurs résultats ; aucune suite générale ni campagne native lancée.
Code de production final vérifié : `d849a64228cc0f44f75cbcd58e6a6ae8bdc2b759`. Seule la synchronisation du test intégrateur et ce reçu sont ajoutés ensuite.
Les échecs intermédiaires ont établi : sélecteur de première arrivée incorrect ; panneau réduit après calcul ; ancien conteneur Canvas après changement de cible (corrigé) ; comparaison du mode normalisé Atlas lors d'undo (corrigée) ; attente de publication de liste et reprise du Looper principal pour la lecture Room sous Robolectric (test synchronisé selon OutdoorUserJourneyTest).
Le parcours intégrateur utilise les vrais écrans, le dépôt et le contrôleur, avec fournisseur synthétique et commande accessible de la carte Canvas. Aucun réseau cartographique réel ni GPS prouvé par ce test.
C2 : invariants et corpus de régression de Claude ; aucune revendication de corpus aveugle indépendant.
Preuves GLM réutilisées dans leur périmètre ; les six dernières retouches sont exclusivement textuelles, sans changement d'assertion ou de logique.

## Réserve Android D-20

> État historique du reçu initial ci-dessous. La preuve Windows / GLM_API34 (2 gestes + 1 recalcul) est désormais reçue : voir [le statut D-20 actualisé](finalisation/RECEPTION.md#android-d-20--preuve-native-reçue-via-267). Réseau réel et Galaxy restent hors preuve.

`NativeMapPointSelectionDeviceTest` : deux scénarios compilés, non exécutés (choix de point et déplacement direct de marqueur ; recomposition pendant le geste ; annulation puis une confirmation canonique).
Les six tests Robolectric de NativeMapGestureHost couvrent séparément pan/pince, capture du déplacement, second doigt et retrait du geste. Ils ne qualifient pas MapLibre sur appareil.
À exécuter par Codex test local sur le SHA final publié, clone Windows isolé et émulateur `GLM_API34`, avec le sélecteur de périphérique du banc :

```powershell
.\gradlew.bat :app-ui:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.programmesport.adaptive.NativeMapPointSelectionDeviceTest" "-Pandroid.testInstrumentationRunnerArguments.nativePlatformFixture=true"
```

La fixture refuse une base utilisateur existante sans marqueur de banc jetable. Aucun résultat d'émulateur local ou de Galaxy n'est annoncé. Pas de Release ni d'APK utilisateur. Candidate conservée en brouillon jusqu'à la preuve native.
