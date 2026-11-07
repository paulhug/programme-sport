# L-GK-10 — Revue R10 et R11 : RV-13, RV-15, RV-16

- Identifiant : L-GK-10
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : « Descendre » n'est plus coupé, le nom cité reste dans ses guillemets, un lieu n'a plus une loupe.
- Dépôt source : paulhug/programme-sport
- Branche source : grok/ui-2027-outdoor-cursor
- SHA : 5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244
- PR : https://github.com/paulhug/programme-sport/pull/10
- Dépendances : revue L-CL-08, kit v1.5 sur `claude/youthful-faraday-jfif52`. Ancêtre intégré L-GK-03 `c25aff043400d45114fa038cbccb8932fb9f67bb`. RV-14 n'est pas corrigé ici : c'est `ListRow`, SHA Claude `2dbbe2a0`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| app-ui/src/main/kotlin/com/programmesport/adaptive/LongRoutes2027.kt | RV-13, `ActionPair` déjà présent sur la branche |
| experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorPlanning.kt | RV-15, espaces insécables dans les guillemets |
| app-ui/src/main/kotlin/com/programmesport/adaptive/PlaceSearch2027.kt | RV-16, `SportIcons.Routes` |
| app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorPlanning2027JourneyTest.kt | hauteur de « Descendre » et deux rendus |
| experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorPlanningTest.kt | texte exact de la recherche |

Aucun fichier n'est recopié ici. `ListRow` n'est pas modifié.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| OutdoorPlanningTest | oui | oui, par Grok, le 12 octobre 2026 | 12/12, JVM |
| OutdoorPlanning2027JourneyTest | oui | oui, par Grok, le même jour | 12/12, Robolectric, 360 dp, police 200 %. « Descendre » n'est pas plus haut que « Monter » |
| Rendus Robolectric clair et sombre | oui | oui | deux images relues. Pas le banc desktop de Cursor. Pas un Galaxy |
| Tests instrumentés | oui, déjà écrits | non | non exécuté |
| Galaxy | non | non | non exécuté |

Niveau : JVM et Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas de Galaxy.

## Fonctionnalités

- Implémentées : les trois corrections de la revue sur les fichiers Grok.
- Absentes ou partielles : RV-14 reste le report de `ListRow` par Cursor. R13 et R26 ne sont pas commencés. Les écrans ne géocodent pas, ne tracent pas et ne téléchargent pas.

## Limites

- Ce SHA n'est pas celui assemblé. L'assemblage `b51a5998` contient encore `c25aff04`.
- Les rendus relus montrent « Descendre » entier, « Recherche de « Annecy » » sur une ligne, et une icône de tracé. Ce n'est pas une validation esthétique de Claude.
- Anomalies ouvertes : MA4-04 (instrumentés non lancés), RV-14 chez Cursor, G46-MAP-01, G46-MAP-02, G46-MAP-05.

## Trois versions

- Dernière livrée : 5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244
- Dernière auditée : c25aff043400d45114fa038cbccb8932fb9f67bb
- Intégrée : aucune pour ce SHA. L'ancêtre est dans L-CU-04.

## Statut d'audit

non audité

## Prochaine action

- Action : relire ce SHA. Ne pas l'intégrer avant le mot PRÊT À INTÉGRER. Ne pas reporter `ListRow` depuis cette fiche.
- Responsable : Mistral Audit, puis Cursor s'il y a ce mot, puis Claude pour les rendus.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Si ce mot arrive : remplacer les trois fichiers d'écran et la scène, sans toucher à `ListRow`, sans géocodeur, sans nouveau tracé, sans téléchargement.

## Extrait éventuel

aucun extrait
