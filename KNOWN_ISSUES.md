# Limites et essais ouverts

Dernière bêta utilisateur reconnue : **0.29.0/code38**. **0.29.1/code39** est un checkpoint interne de maintenance validé automatiquement, sans nouvelle recette téléphone ni déclaration de V1 complète (`release_go=false`).

- Le défaut 0.29 empêchant une sélection explicite de plusieurs objectifs dans le Coach est corrigé sur la branche du cycle après 0.29 ; il n'est pas encore distribué dans une bêta utilisateur.

- Couverture normative/périodisation encore incomplète : prochain lot après mise en place de GitHub.
- La périodisation par échéance est amorcée sur la branche du cycle après 0.29. Les conflits entre échéances, l'interférence anatomique indirecte, la reprise après interruption et les règles propres à chaque famille de tests restent à compléter avant de parler de périodisation exhaustive.
- Grammaire locale des objectifs restreinte ; durée estimée hors transitions ; limites d'affichage à 100 révisions et 20 contributions ; pagination exhaustive et mémoire sur gros historiques à compléter.
- Fatigue anatomique et asymétries non terminées. Les indices logiciels ne constituent pas des mesures physiologiques.
- Samsung direct, Strava et pack distant signé ne sont pas livrés. Google/Samsung Calendar reste reporté.
- Trois avertissements Lint historiques : EmptySuperCall et UseKtx × 2 ; zéro erreur dans le gate archivé.
- Aucun nouvel essai physique Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif ou Play Protect pour 0.29.1 ou pour l'import Git. Les tests Robolectric et fixtures fournisseurs n'en tiennent pas lieu.
- Les résultats OSV archivés correspondent à leur date de contrôle ; une nouvelle livraison exige de nouveaux contrôles, pas leur simple réutilisation.
- Les données du téléphone ne sont pas dans le dépôt. Aucune sauvegarde/restauration physique ni continuité de signature sur appareil n'est prétendue testée lors de cette mise en place.
- L'export assaini et les nouveaux outils Git changent l'empreinte des sources : les rapports 696 tests/22 contrôles APK décrivent le checkpoint original, pas un nouveau build de cet export. La fabrication/signature/package complète reste à rejouer avant toute nouvelle bêta.

Références : `docs/COUVERTURE.md`, `docs/BILAN.md`, `docs/OUTILLAGE-REPRISE-2026-09-18.md`, `docs/RECETTE.md`.
