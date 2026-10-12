# L-CU-04 — Assemblage R10, R11, R12

- Identifiant : L-CU-04
- Date : 2026-10-12
- Agent : Cursor. Source : Grok.
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : lieux, itinéraire composé, zones hors ligne, branchés sur les faits de l'hôte
- Dépôt source : paulhug/programme-sport
- Branche source : grok/ui-2027-outdoor-cursor, puis raccord sur cursor/android-convergence-2027
- SHA : c25aff043400d45114fa038cbccb8932fb9f67bb pour les écrans. Raccord : b51a5998db864155b4aab536bdaf74df1363c4d8
- PR : https://github.com/paulhug/programme-sport/pull/10 , contenue dans la branche Cursor, pas dans main. PR #6 pour l'assemblage
- Dépendances : kit v1.1 `637c6d55`. Pas le laboratoire Outdoor

## Fichiers sources

Écrans `PlaceSearch2027`, `LongRoutes2027`, `OfflineZones2027`. Raccord : `RoutePlanner.kt`, `experience-2027/.../OutdoorPlanningBinding.kt`. Revue : `docs/cursor/REVUE-POUR-CLAUDE-OUTDOOR.md`. Rendus : `docs/cursor/revue-outdoor-r10-r12/`. Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| OutdoorPlanningTest | oui | oui, JVM | 12/12 |
| OutdoorPlanningBindingTest | oui | oui, JVM | 5/5. 4 200 m + 1 800 m affichent 6 km |
| compileDebugAndroidTestKotlin | oui | oui | succès |
| OutdoorPlanning2027InstrumentedTest (9) et OutdoorPositionDiagnosticInstrumentedTest (1) | oui | non | compilés. Émulateur emulator-5554 hors ligne |
| Rendus 360 dp × 200 %, clair et sombre | oui | oui, banc desktop | 10 + 10 PNG |
| Galaxy | — | non | non exécuté |

L'audit, sur `c25aff04`, a rejoué 37 scènes et 110 Robolectric. Cursor ne les a pas rejoués.

## Fonctionnalités

- Implémentées : les trois écrans lisent des faits déjà calculés. La distance affichée n'est pas multipliée par les répétitions. Le diagnostic de position ne s'affiche que si la position et le mode développeur sont actifs. Cible 48 dp.
- Absentes ou partielles : pas de géocodage, de tracé ni de téléchargement nouveaux. Distance à vol d'oiseau de l'ancienne tuile non reprise. Déplacement ignoré si le nombre de tronçons diffère du nombre d'étapes. Nouvel essai des zones = relecture locale. Second panneau hors ligne sans second écran. R13 et R26 non commencés.

## Limites

- Anomalies ouvertes : MA4-04 (instrumentés non lancés), GEO-S-01 (non corrigée, non retirée). Écarts de rendu signalés à Claude : « Descendre » coupé, sous-titres de lieux ellipsés. Pas encore tranchés.

## Trois versions

- Dernière livrée : `b51a5998` pour le raccord, `c25aff04` pour les écrans
- Dernière auditée : `c25aff04`
- Intégrée : `b51a5998`

## Statut d'audit

PRÊT À INTÉGRER sur `c25aff04` (cycle 4, « conforme, intégrable »). L'assemblage a eu lieu. Le résultat n'est pas Validé Android : les 10 instrumentés n'ont pas été lancés. La revue esthétique de l'écran assemblé n'est pas faite.

## Prochaine action

- Action : revue des rendus, puis lancer les 10 instrumentés quand un émulateur démarre
- Responsable : Claude pour la revue. Cursor pour les instrumentés

## Instruction d'intégration

Déjà faite. Ne pas réécrire les écrans. Ne pas produire d'APK.

## Extrait éventuel

Aucun extrait.
