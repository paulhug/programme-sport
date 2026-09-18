# Limites et essais ouverts

Candidate bêta : **0.30.0/code40**. Dernière bêta utilisateur publiée avant son gate final : **0.29.0/code38**. **0.29.1/code39** reste un checkpoint interne. La 0.30 demeure une bêta personnelle sans déclaration de V1 complète (`release_go=false`).

- Le défaut 0.29 empêchant une sélection explicite de plusieurs objectifs dans le Coach est corrigé dans le candidat 0.30 ; la recette téléphone reste nécessaire.

- La périodisation par échéance, les arbitrages, la charge anatomique conservatrice et la reprise par expositions réelles sont intégrés, mais ne constituent pas une modélisation physiologique exhaustive ni une garantie propre à chaque protocole sportif.
- Grammaire locale des objectifs restreinte ; durée estimée hors transitions. La pagination est intégrée mais les très gros historiques restent à éprouver sur appareil.
- Les séries enregistrées sous une dose commune « par côté » ne permettent pas de calculer une asymétrie gauche/droite ; cette incertitude est affichée.
- Samsung direct, Strava et pack distant signé ne sont pas livrés. Google/Samsung Calendar reste reporté.
- Trois avertissements Lint historiques : EmptySuperCall et UseKtx × 2 ; zéro erreur dans le gate actuel.
- Aucun nouvel essai physique Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif ou Play Protect pour 0.29.1 ou pour l'import Git. Les tests Robolectric et fixtures fournisseurs n'en tiennent pas lieu.
- Les résultats OSV archivés correspondent à leur date de contrôle ; une nouvelle livraison exige de nouveaux contrôles, pas leur simple réutilisation.
- Les données du téléphone ne sont pas dans le dépôt. Aucune sauvegarde/restauration physique ni continuité de signature sur appareil n'est prétendue testée lors de cette mise en place.
- L'export assaini et les nouveaux outils Git changent l'empreinte des sources : les rapports 696 tests/22 contrôles APK décrivent le checkpoint original, pas un nouveau build de cet export. La fabrication/signature/package complète reste à rejouer avant toute nouvelle bêta.

Références : `docs/COUVERTURE.md`, `docs/BILAN.md`, `docs/OUTILLAGE-REPRISE-2026-09-18.md`, `docs/RECETTE.md`.
