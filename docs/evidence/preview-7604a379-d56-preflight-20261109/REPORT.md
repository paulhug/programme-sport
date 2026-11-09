# Prévol AVD D56 — 7604a379 — 9 novembre 2026

**PASS dans le périmètre du GO Root #347/6732973957.** Appareil virtuel existant `D56_PREVIEW_TRANSFER_API35`, Android 15/API 35, x86_64, port 5572. Aucun essai sur téléphone.

Source exécutée : `7604a37988b16d715c2140afe635384e70d563c3`. APK SHA-256 `3c1d0be313e9f0ae03d12eae6faead44b3775e595215f87a9d68279d21a86899`, certificat historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Package `com.programmesport.adaptive.preview`, version 0.48.1-cw029/code 59, SOURCE_REVISION vérifiée dans le DEX, RECIPE_RUN 140. L'empreinte de l'APK réellement installée correspond à l'artefact vérifié.

## Mise à niveau et conservation

Une installation `adb install -r` depuis CI110/source `833e8abfc64538bfcb9b0b994363854d2faf6dc9`, APK `0456714def72fd9aa8c459a4fd425a5a4565ad7464c2b20ee16d3683ea643070`. Aucun clear, uninstall, downgrade, restauration ou nouvelle sauvegarde.

| Repère | Avant / après |
|---|---|
| UID | 10210 conservé |
| Première installation | 2026-11-07 09:52:39 conservée |
| Journal sportif | 2 entrées, contrôlées dans Gestion des données |
| Musculation | Visible sur Jour avant et après |
| Objectif | `D56 Objectif synthetique` visible avant et après |
| Verrouillage Android | PIN conservé ; profil déverrouillé avec le seul credential D56 préexistant, accord propriétaire et GO ciblé |
| Verrouillage applicatif | Désactivé avant et après, aucun réglage changé |
| Export préexistant | `programme-sport-2026-11-06.psbackup`, 4 127 octets, empreinte inchangée |

SHA-256 de l'export : `0603776275f0967c634c18d9b41004571c1dedd9b95634c3c5c27058a52cf9dd`. Le fichier de sauvegarde et les secrets ne sont pas inclus dans ces preuves.

## Parcours réellement exécuté

- **Jour : PASS.** Vue rendue ; Musculation toujours présente.
- **Corps → Santé : PASS d'ouverture.** Hiérarchie affichant une vue vide terminée, l'absence de données et les accès à autoriser. Aucun import, synchronisation ou droit Santé ajouté. La capture ADB est noire : la vue utilise `HealthWindowPrivacy.acquire` (`Health2027.kt:113`). Aucune protection contournée. Cette preuve établit l'ouverture et l'état par sémantique, sans preuve visuelle exploitable de Santé.
- **Carte : PASS.** Vue MapLibre native identifiée dans l'arbre et fond OpenFreeMap vectoriel réellement rendu dans les captures.
- **Lyon : PASS.** Recherche de Lyon, sélection du premier résultat Lyon/France, fiche compacte `Lyon — France` et repère natif visibles.

| Fermeture de la fiche | Fiche fermée | Réouverture par le repère natif conservé |
|---|---|---|
| Retour Android | PASS | PASS |
| Toucher de la carte hors fiche | PASS | PASS |
| Croix | PASS | PASS |
| Glissement latéral sur la fiche | PASS | PASS |

Chaque méthode a été exécutée une fois. Les captures et reçus `gesture-*` montrent fermeture/réouverture. Les réouvertures utilisent le point natif observé dans l'image ; aucune nouvelle recherche et aucun marqueur Compose de repli. Aucun bouton Itinéraire/Partir d'ici activé, aucune sortie ni parcours créé. Ces observations ne constituent pas une mesure de latence.

## Limites et état final

Le PASS concerne le prévol AVD demandé : pas une recette d'import Health Connect, pas une qualification d'historique annuel, pas une campagne instrumentée ou de performance. L'archive Santé vide existante et ses autorisations restent inchangées. Aucun APK reconstruit, aucune CI relancée par le banc, aucune production modifiée.

D53 reste arrêté avec ses données, son PIN et ses snapshots conservés. S21+/S25+ intouchés. Copie nue de l'APK vérifiée conservée dans Téléchargements du PC : `Programme-Sport-7604a379.apk` ; anciens APK et sauvegardes conservés. Réception Root attendue pour la remise au propriétaire, sans installation S25 par le banc.
