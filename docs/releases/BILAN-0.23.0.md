# Programme Sport — bêta 0.23.0

17 septembre 2026. **0.23.0/code 31**, moteur 0.23.0, Room 16, pack 1.6.0. Même identifiant et même certificat essai 2. Les défauts d’accès, de charges et de recherche décrits dans le retour 0.22 sont corrigés ; APK construit pour recette, sans installation à distance.

## Ce qui change

- Accès Course et tests, Carte corporelle et Matériel et charges en tête d’accueil ; recherche globale par mots usuels, accès course dans Exercices et accès corps dans Profil.
- Huit tests course recherchables : Cooper, Luc Léger, 5/10/15/21/30/42 km. Une recherche « course » dans le compositeur ouvre leur accès dédié et n’affiche plus Squat comme résultat.
- Minimum et maximum dans deux champs pour les haltères et autres charges numériques. Une ancienne liste reste une liste tant qu’elle n’est pas volontairement remplacée ; unités, tare et anciennes performances sont conservées. Pas de palier automatique déduit d’une plage.
- Découverte de stades/salles autour du départ sans nom connu, filtrage à 5 km, sélection et accès ; premiers résultats conservés sur erreur partielle. Noms/communes IGN en listes correctement lus.
- Palette claire/sombre cohérente, cartes d’accès descriptives et champs allégés en l’absence de résultat dans le compositeur.

La carte corporelle montre les signalements de huit zones larges ; elle ne calcule pas la fatigue musculaire. **Les tests guidés ne remplacent pas les programmes progressifs sur plusieurs semaines demandés pour les huit cibles : ces programmes restent à développer.**

## Contrôles exécutés

| Contrôle | Résultat |
| --- | --- |
| Moteur | 258 tests réussis |
| Connecteurs | 69 tests réussis |
| Android local/Robolectric | 281 tests réussis ; nouveaux parcours API 34/36 |
| Total applicatif | **608**, zéro échec, erreur ou test ignoré |
| Outils | 14 tests réussis, séparés du total applicatif |
| Construction finale | Cinq tâches, vérification stricte, aucun filtre, aucun cache de build ; succès en 220.9 s |
| Lint | Zéro erreur ; 3 avertissements |
| Véritable APK | 22 contrôles réussis, version/identifiant/signature vérifiés au conditionnement |
| SQLCipher | Quatre bibliothèques identiques à l’AAR épinglé, licence présente, alignements ELF/ZIP 16 Kio conformes |
| Dépendances | OSV, 124 coordonnées, aucun avis connu renvoyé le 2026-09-17T15:43:49.391099+00:00 |
| IGN réel | Deux réponses de dix résultats au centre public de Lille ; seize candidats dans les 5 km après filtrage |
| Captures | Accueil clair/sombre, corps, charges et recherche course inspectés ; carte de découverte testée avec réponse simulée |

La première exécution complète forcée a terminé les suites de tests, puis la session d’exécution a été interrompue pendant les tâches de conditionnement/lint. Son journal incomplet est conservé. La reprise finale relance les cinq tâches sans filtres ni réécriture des sommes : les trois suites de tests sont réexécutées, les compilations inchangées sont conservées à jour. Cette interruption n’est pas présentée comme un succès. Les premières erreurs de parcours ciblés provenaient de sélecteurs de tests ambigus et d’une fixture géographique sans type Point ; elles ont été corrigées avant la passe complète.

Sources compilées : `4d166a7f144bcb222a15d55be86416b1b0593cf298921a5ad162d73fb6185cba`.

APK 0.23.0 : `0ef579a8215d0bb84570b6bbed72fd8139e85beb7f43bdfd2337dccadc5a5603`.

## Sécurité et retour téléphone

Les huit fichiers de chiffrement/configuration sont identiques aux sources validées nativement en 0.21 : 11/11 scénarios séparés puis 11/11 groupés sur Android 15/API 35. Cette suite native n’a pas été réexécutée pour 0.23 et n’entre pas dans le total applicatif. Les parcours sauvegarde/restauration locaux sont rejoués, y compris un matériel à bornes libres. Aucun changement de schéma ni de format de sauvegarde.

Le diagnostic utilisateur confirme l’installation **0.22.0/code 30 sur Android 16**, avec l’empreinte de l’APK livré. L’utilisateur confirme exportation/récupération chiffrées, verrouillage/déverrouillage et protection des captures avec verrou activé. Ces essais physiques rapportés sont consignés ; ils ne valent pas recette complète du Galaxy.

**Play Protect : analyse incomplète.** La capture dit « Impossible de terminer l’analyse » puis demande de vérifier Internet. L’ouverture ultérieure ne prouve pas une analyse réussie. Ni verdict malveillant ni verdict favorable n’est établi ; aucune protection n’est contournée.

## Installation et limites

Exporter une sauvegarde récupérable, puis installer par-dessus l’essai 2 **sans désinstaller ni effacer les données**. Guide : `RECETTE-BETA-0.23.md`.

`release_go=false` : pas de V1 certifiée ni publication publique. Restent les programmes progressifs par cible, anatomie/fatigue fines, recette physique avancée, gros historiques, santé réelle/Doze, Samsung direct, Strava OAuth/backend et les autres écarts de COUVERTURE.md. Les lieux IGN sont des candidats non exhaustifs ; vérifier accès, sol et mesure de 20 m sur place. CSV/GPX restent en clair.

Preuves : `evidence/current-build/`, `evidence/verification.json`, `evidence/ergonomie-0.23.0/` et `evidence/encryption-0.21.0/`. Historique 0.22 conservé dans `releases/`.
