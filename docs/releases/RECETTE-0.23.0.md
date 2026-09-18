# Vérification et recette — bêta 0.23.0

**608 tests applicatifs réussis : 258 moteur, 69 connecteurs, 281 Android locaux ; zéro échec, erreur ou test ignoré.** Quatorze tests d’outils et 22 contrôles du véritable APK réussis ; lint zéro erreur et 3 avertissements. Cinq tâches complètes, dépendances strictes sans filtres, signature essai 2 conservée. Détail de l’interruption et de la reprise dans BILAN.md.

| Suite | Risque vérifié |
| --- | --- |
| EquipmentRangeTest | Bornes pour charges libres, unités, tare, limite supérieure, ancienne liste conservée |
| RouteMathTest | Noms et communes IGN sous forme de chaînes/listes, coordonnées invalides rejetées |
| NearbyVenuesTest | Origine sans nom de terrain, dédoublonnage, tri, rayon, erreur partielle et réessai |
| FeatureDiscoveryJourneyTest · API 34/36 | Ouverture des huit tests, corps sans donnée inventée, recherche course sans Squat, charges 2/50 et restauration |
| NearbyVenueJourneyTest · API 34/36 | Découverte/sélection depuis un départ connu sans saisir le nom du terrain ; aucune activité écrite |
| Suites antérieures complètes | Journal, corrections, séances, cartes, Health, sauvegardes/restauration, verrou, progression et audio |

Sources compilées : `4d166a7f144bcb222a15d55be86416b1b0593cf298921a5ad162d73fb6185cba`.

APK 0.23.0 : `0ef579a8215d0bb84570b6bbed72fd8139e85beb7f43bdfd2337dccadc5a5603`.

Preuve native historique 0.21 conservée, non réexécutée : huit sources/configurations inchangées. Quatre bibliothèques SQLCipher du nouvel APK comparées à l’AAR épinglé et alignements 16 Kio contrôlés.

Retour physique 0.22 : sauvegarde/restauration chiffrées, verrouillage/déverrouillage et protection des captures confirmés **par l’utilisateur**. Play Protect reste inconclusif. Ces faits n’étendent pas la preuve au journal personnel complet, au Keystore matériel sous perte de clé, à Doze ou à Health Connect réel.

Prochain essai : **RECETTE-BETA-0.23.md**, après sauvegarde, mise à jour sans désinstallation. Programmes progressifs pour les huit cibles, anatomie fine et autres écarts demeurent dans COUVERTURE.md. `release_go=false`.
