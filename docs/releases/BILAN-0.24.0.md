# Programme Sport — lot interne 0.24.0

17 septembre 2026. **Version 0.24.0/code 32**, moteur 0.24.0, Room 16, pack 1.6.0. Même applicationId et certificat essai 2. **Aucun nouvel APK envoyé** : l’utilisateur souhaite regrouper plusieurs versions internes avant la prochaine bêta.

## Travail terminé

Carte corporelle : onze localisations nouvelles dont cuisse et adducteurs, cibles tactiles séparées, côtés conservés et rattachement explicite aux restrictions du catalogue.

Voir LOT-0.24.0.md pour les règles, les tests et les limites. La bêta utilisée reste 0.23.0.

## Vérifications exécutées

615 tests applicatifs réussis : 263 moteur, 69 connecteurs, 283 Android locaux ; zéro échec, erreur ou test ignoré.

- 14 tests d’outils ; 22 contrôles du véritable APK.
- Cinq tâches complètes réussies en 277.14 s, vérification stricte, aucun filtre de tests ni réécriture des sommes. Les compilations inchangées peuvent rester à jour ; les trois suites de tests sont exécutées.
- Lint : zéro erreur, 3 avertissements.
- OSV : 124 coordonnées runtime, aucun avis connu renvoyé le 2026-09-17T16:23:49.261397+00:00.
- SQLCipher : quatre bibliothèques identiques à l’AAR épinglé, licence présente et alignements ELF/ZIP 16 Kio contrôlés.
- Captures du nouveau parcours inspectées ; données d’essai uniquement. Les nouveaux parcours Android locaux sont exécutés sur API 34/36.

Sources compilées : `bd39a3676bcc28c4ef2b33bec2d7f899e9b425bfe3663ffc86df0d90d75f5686`.

APK 0.24.0 : `952fb6ba63883261b2e98c1bf507b927cc17a1728dbca373d4cb6d6bd1a79409`.

Le SHA des sources compilées exclut la documentation ; il diffère du SHA du ZIP.

## Retours téléphone

L’utilisateur indique que **Play Protect réussit son analyse** sur la bêta après 0.23, et que le son du Cooper fonctionne. Recherche et ergonomie sont validées selon son essai. C’est un retour utilisateur, sans nouveau diagnostic APK joint ; il ne prouve pas l’analyse des versions internes suivantes.

Les validations précédentes de sauvegarde/restauration chiffrées, verrou/déverrou et protection des captures sont conservées. La recette physique complète reste distincte. Détail : RETOUR-BETA-0.23-2026-09-17.md.

## Sécurité, sauvegarde et suite

Les huit fichiers de chiffrement/configuration restent identiques aux sources de la preuve native 0.21 (11/11 scénarios séparés et 11/11 groupés). Cette instrumentation n’est pas rejouée pour ce lot ; ses résultats ne sont pas ajoutés au total applicatif. Sauvegarde/restauration locales et restrictions du nouveau modèle sont vérifiées dans les suites courantes. Aucun changement du schéma Room.

Les programmes adaptatifs de course ne sont pas terminés. Le cahier exige un fonctionnement sans fin de programme, sans semaine imposée ni dette de séance. La granularité du catalogue reste large ; pas de diagnostic ni fatigue musculaire calculée ni garantie automatique sur le côté opposé. Santé réelle/Doze, gros historiques, accessibilité complète, Samsung direct, Strava OAuth/backend, KnowledgePack signé et les autres écarts de COUVERTURE.md restent ouverts.

Reprendre le lot objectifs de course reliés aux résultats, puis les programmes adaptatifs. Sauvegarder chaque étape validée ; préparer une prochaine bêta groupée, sans demander une installation à chaque lot. `release_go=false` : aucune publication publique ni V1 certifiée.
