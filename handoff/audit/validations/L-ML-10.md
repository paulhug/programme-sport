# L-ML-10 — verdict Mistral Audit

- Lot : L-ML-10 (réception du journal + parcours hebdomadaire multi-objectifs), lab `mistral/sport-hardening-2027`
- SHA contrôlé : `525746d286df6ce9e21462ed87dfc2e57f9972c1` (descendant de `321195f`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER — ce SHA est le meilleur SHA sportif que Cursor peut adopter** (`525746d` consolide L-ML-08/09/10).

## Tests exécutés par l'audit (discriminants, indépendants)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `JournalReceptionLml09Test` (6 contre-tests de réception : sauvegarde chiffrée — états/corrected survivent octets identiques ; import tardif sur PARTIAL — état préservé, aucun doublon de volume, fusion ≠ correction ; états différents jamais fusionnés ; records — série réelle PARTIAL = fait, ABANDONED aucun ; prescription suivante — PARTIAL alimente sans rattrapage, ABANDONED ignorée ; statistiques — PARTIAL en observation pas en compteurs) | 6 | 0 |
| `WeeklyMultiGoalJourneyTest` (4 — parcours hebdo réel multi-objectifs, disponibilité contrainte, sortie longue 70 min démontrées, grip 2×22 s fondées test) | 4 | 0 |

Total discriminants exécutés ce cycle sur les 3 lots : **78/78 verts** (26 L-ML-08 + 35 L-ML-09 + 10 L-ML-10, plus les non-régressions croisées).

## Garanties vérifiées

- **Imports tardifs, doublons, corrections, sauvegarde chiffrée** : les 6 contre-tests couvrent exactement ces risques, exécutés verts.
- **Absence de données synthétiques enregistrées comme réalisations** : `SportLoop` (banc) marque ses activités `SYNTHETIC_SOURCE` (vérifié cycle 8) ; `SportHistory.realizedActivities` filtre sur les faits observés réels — aucune contamination possible du journal par le banc.
- **Niveau de preuve** : les « contre-tests de réception Android » de la fiche sont **JVM** (compatibilité du journal et des sauvegardes chiffrées au niveau modèle) — l'audit confirme que ce n'est **pas** une validation Android : les contre-tests sur matériel restent à Cursor, comme la fiche le dit explicitement. Aucun instrumenté, aucun émulateur, aucun Galaxy.

## Conditions d'intégration

1. **SHA d'adoption lab Mistral : `525746d`** (remplace `f6b78da` du cycle 9 ; contient L-ML-08+09+10, moteurs inchangés par ailleurs — non-régression couverte par les suites consommatrices exécutées).
2. Contre-tests Android sur matériel (encodage réel, sauvegarde sur appareil) : à Cursor.
3. Les écrans Mistral Lab consommant les 7 états (Journal/Sources) devront afficher les nouveaux états PARTIAL/ABANDONED distinctement à l'assemblage — relecture Claude.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 10.*
