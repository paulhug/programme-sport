# L-CL-12 — verdict Mistral Audit

- Lot : L-CL-12 (historique Santé longitudinal, CL-15), `claude/youthful-faraday-jfif52`
- SHA contrôlé : code `6284765bf6384c76d0d0189c83305c305daa930e` (kit v1.8) ; livraison/fiche `d13e5734323cbbaebb5e1b1244d38e46e531f0ca`
- Date des contrôles : 12 octobre 2026
- Verdict : **CORRECTION DEMANDÉE avant intégration complète — le raccord `HistoryRead.TooDense` manque chez Cursor.** Le lot Claude lui-même est conforme (voir tests) ; c'est l'**adaptation de contrat** qui conditionne l'intégration.

## Tests exécutés par l'audit (indépendants)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `HealthHistoryTest` (JVM — 9, dont 5 nouveaux TooDense/périodes incomplètes/écart) | 9 | 0 |
| `HealthHistory2027JourneyTest` (Robolectric — 4, dont 2 nouveaux) | 4 | 0 |

## Le point critique — adaptation de contrat requise (propriétaire : Cursor)

**Constaté par l'audit dans le code** : l'engine Claude (`HealthHistory.kt` @ `6284765b`) distingue désormais `HistoryRead.Refused` (archive modifiée pendant la lecture → « Réessayer ») de **`HistoryRead.TooDense`** (période trop dense → « Voir par année » / lecture entière). **Mais le `HealthHistoryHost2027` de la branche Cursor (HEAD `c987cbb`) renvoie encore `HistoryRead.Refused` sur ses chemins `summary.limited`/`read.limited`** (lignes 24/42 du Host). Si Cursor reporte le lot sans adapter son Host :
- l'écran affichera « Réessayer » voué à l'échec sur les périodes denses (exactement le défaut n° 2/8 que CL-15 corrige) ;
- le contrat `readHealthHistory2027` (HANDOFF-CLAUDE-SANTE-LONGITUDINALE §2) ne sera pas honoré.

**Action exigée** : dans `HealthHistoryHost2027`, mapper `summary.limited`/`read.limited` vers `HistoryRead.TooDense` (et garder `Refused` pour le `stamp()` invalide). Diff à soumettre à relecture Mistral Audit. **L'optimisation de lecture Cursor (33 264 → 717 requêtes, `c987cbb`) est conservée telle quelle** — elle est compatible : elle change le transport, pas la sémantique des états.

## Comportements vérifiés (les exigés)

- **Navigation années→mois→jours** conservée (suffisante, non modifiée) ; **trop dense** = un geste vers une lecture entière, plus d'impasse ni de « Réessayer » fallacieux.
- **Distinction absent/incomplet/refusé/modifié** : `HistoryColumn.partialFr` (périodes en cours dites, colonne pâle, moyenne creuse) ; `compareFr` = écart avec la période précédente **qui a des mesures**, effectifs cités, « trop peu de mesures » sous 3 — **aucune mesure inventée**.
- **Sources/unités/exclusions préservées** : une source à la fois, jamais de moyenne entre producteurs ; totaux seulement si vérifiés.
- **360 dp × 200 % clair/sombre** : graduation au-dessus de sa ligne, chevauchements omis, `LabelAndTrailing` replié — 8 défauts CL-15 corrigés, vérifiés par les tests + rendus régénérables (`CAPTURES_DIR`, non versionnés — conformes au protocole).
- **Synchronisation** : `HealthSync` (source, dernier essai/succès, erreur, pause, reprise volontaire, arrêts expliqués) — suffisant, non modifié.
- **Compatibilité lecteur Cursor** : le lecteur existant (`HealthHistoryHost2027`) est le point de raccord — voir le point critique ci-dessus.

## Conditions d'intégration

1. **Pré-requis** : adaptation du Host par Cursor (mapping `limited` → `TooDense`), diff relu par l'audit. Sans elle : le parcours « trop dense » n'est **pas intégrable** tel quel.
2. Après adaptation : niveau de preuve JVM + Robolectric ; captures régénérées sur l'assemblage ; aucun instrumenté/Galaxy.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 11.*
