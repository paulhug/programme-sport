# Recette de la version 0.5.0

## Construction et conservation

**146 tests réussis**, sans échec ni test ignoré : 90 tests moteur, 19 tests des services et du contrôleur cartographique, 37 tests Android locaux. Android Lint ne signale aucune anomalie. La signature de l’APK est identique à celle de l’essai 2 (0.4.2/0.4.3). La construction complète a réussi en 155,35 secondes.

Tâches de livraison : `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview`, `:app-ui:lintPreview`. Variante `preview`, application `com.programmesport.adaptive.preview`, version 0.5.0, code 8. Signature contrôlée contre `preview-signing.json`, identique à 0.4.2 et 0.4.3. Le schéma du journal reste 6 ; les migrations et restaurations existantes sont réexécutées.

Les résultats JUnit, Lint, l’empreinte des sources et le journal de build sont joints dans `docs/evidence`. Les anciens bilans et recettes sont archivés dans `docs/releases`.

## Contrôles des risques modifiés

| Risque | Contrôle |
| --- | --- |
| Relancer efface des boucles ou change la sélection | `searchingAgainAddsMissingLoopsWithoutLosingTheSelectionOrDuplicatingKnownGeometry` : recherche, autres orientations, répétition, panne complète, changement réel de distance |
| Deux branches distinctes sont supprimées par recouvrement | `aSharedCorridorDoesNotEraseADistinctBranchAndAnIdenticalReversePathIsMerged` |
| Boucles absentes sans explication | `everyOrientationHasAnOutcomeWhenRoutesAreRejectedRepeatedOrInterrupted`, contrôle d’écran `anIncompleteSearchOffersRetryWithoutDiscardingTheAvailableLoop` |
| Une couche disparaît au-delà de son zoom maximal | `overlaysUseThePublishedMatricesAndRemainAvailableAboveTheirNativeZoom` |
| Le bouton Topo 25 utilise le mauvais lieu ou un accès non prévu | `topo25OpensTheOfficialViewerAtTheCurrentViewportOnlyAfterAnExplicitClick` : hôte officiel, centre, zoom, absence de clé privée |
| Les couches sont déclarées mais pas rendues | `realIgnTilesCanBeOverlaidAndToggledWithoutTouchingTheSelectedRoute` : tuiles réelles enregistrées, activation indépendante, pixels de carte effectivement rendus |
| Le canvas cache les autres alternatives | `allAlternativesAreVisibleAndCanBeFramedWhileTheSelectedRouteStaysHighlighted` : cinq géométries synthétiques, sélection seule, affichage global et cadrage |
| Déplacer le matériel perd les anciennes charges | `equipmentCanBeFoundAndEditedInItsOwnSectionWithEarlierValuesPreserved` : charges antérieures, affichage, édition et retour au même onglet |

Les tests de séance, minuteurs, corrections traçables, exports/restaurations, migrations, GPX multi-segments, allures et gestes à deux doigts restent dans la vérification complète. Les tests graphiques tournent avec Robolectric Android 16 ; ils ne remplacent pas un appareil réel.

## Inspection visuelle

- `18-materiel.png` : onglet visible, recherche, matériel confirmé issu du journal existant.
- `19-couches-ign.png` : fond Plan IGN, pentes, traces hivernales, contrôles indépendants et mentions de provenance. Vraies tuiles d’une zone publique, affichées depuis le cache du test.
- `20-boucles-simultanees.png` : cinq tracés synthétiques pour vérifier contraste et cadrage. Le parcours sélectionné reste distingué.
- `16-recherche-incomplete.png` : tentative trouvée, interruption puis orientations non terminées, bouton de relance, résultat conservé.

Les deux premiers passages ont révélé des problèmes de préparation/assertions dans les nouveaux tests : attendre l’écran plutôt qu’une émission Room sans faire avancer l’interface, comparer le contenu complet du champ des charges et inclure le préfixe « Tentative » des libellés. Les corrections de ces assertions ne modifient pas les règles métier.

## Réseau réel et limites

Les vérifications réseau portent sur le catalogue WMTS et 27 tuiles réelles d’un viewport public près du Mont-Blanc ; voir `evidence/ign-layers-050/layers.json` et `viewport.json`. Les tests courants utilisent ces réponses en fixture, sans requêtes externes en CI.

La Topo 25 est accessible par le visualiseur officiel, pas par un flux intégré sans accès autorisé. Les métadonnées et liens figurent dans `CARTES-0.5.0.md`.

La cible vélo 200 km et le lecteur de trajets longs sont testés avec la réponse réelle de 210 354 m reçue précédemment. Le dernier appel réseau de 0.4.3, interrompu par le service, reste archivé comme preuve historique ; il n’est pas présenté comme un essai actuel. Aucun nouvel appel de 200 km n’a été nécessaire pour reproduire les pertes de boucles, qui provenaient de la gestion locale des résultats.

## À confirmer sur le Galaxy S25+

1. Sauvegarder le JSON puis mettre à jour l’essai 2 sans désinstaller. Vérifier les dernières séances et les charges dans Exercices → Matériel.
2. Calculer des boucles, en sélectionner une, chercher d’autres boucles avec les mêmes paramètres. Contrôler que la sélection et les anciens résultats restent présents. Enregistrer un parcours pour le retrouver après fermeture complète.
3. Afficher tous les parcours, cadrer l’ensemble et pincer pour zoomer. Consulter le détail des tentatives si moins de cinq nouvelles boucles sont obtenues.
4. Activer les pentes puis les traces hivernales sur une zone couverte. Vérifier le bouton Topo 25 et le retour depuis le navigateur.

Aucune validation physique de cette version ni conformité complète de la V1 n’est revendiquée.
