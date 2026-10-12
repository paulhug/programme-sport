# L-ML-11 — verdict Mistral Audit

- Lot : L-ML-11 (fidélité statistique du journal — défauts M1/M2), lab `mistral/sport-hardening-2027`
- SHA contrôlé : `870104923ea0dd592419d0613a537cbcd957c19a` (référence antérieure qualifiée : `525746d`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER — correctif différentiel minimal, rouges reproduits puis verts.**

## Reproduction du défaut sur le SHA antérieur (rouge d'abord)

Contre-épreuve indépendante de l'audit (`AuditM1ReproTest`, écrite par l'audit, scénario COMPLETED + PARTIAL avec séries réelles + ABANDONED) :

- **@`525746d` : ROUGE** — `assertEquals("une PARTIAL ne doit pas compter comme terminée", 1, global.sessions)` → **`expected: 1 but was: 2`** : le défaut M1 est reproduit indépendamment dans `SportHistory.report` (les deux autres tests du trio : ABANDONED sans volume ✅, faits PARTIAL conservés dans les volumes ✅ — le défaut était précisément le compteur de séances, la conservation des faits était déjà correcte à `525746d`).
- **@`8701049` : VERT** — le même test passe à l'identique : la correction est prouvée rouge→vert sur le compteur exact.

## Tests exécutés par l'audit (discriminants, indépendants)

| Suite | @525746d | @8701049 |
| --- | --- | --- |
| `AuditM1ReproTest` (contre-épreuve de l'audit) | 2/3 (rouge ciblé M1) | **3/3** |
| `JournalFidelityPartialSessionsTest` (7 contre-tests du lot : global/par sport, faits conservés, weekly, comparaisons, JournalScenes, records, pont assistant) | n/a (absent) | **7/7** |
| Non-régressions ciblées : SportHistoryTest, JournalScenesTest, ActivityTraceabilityTest, JournalReceptionLml09Test | — | **38/38** |

## Contrôles prioritaires — tous vérifiés

1. **Volume, WeekVolume, comparePeriods, agrégats par sport, titres JournalScenes** : les 4 compteurs de séances passent au prédicat `ActivityFacts.isCompleted` (`SportHistory.kt` l. 187-197 volume, l. 301-302 semaine, l. 330-331 comparaisons) ; `JournalScenes` distingue « N réalisées · M partielles » (l. 130-133) ; `AssistantSportBridges` dit « terminée(s) » + partielles à part (l. 35).
2. **Conservation des séries, volumes et records réels d'une PARTIAL** : les volumes (durées, distances, séries, tonnages) restent calculés sur COMPLETED ∪ PARTIAL — commentaire in situ « les faits réellement effectués d'une séance partielle ne sont jamais perdus » + test `M1 - les faits réels de la PARTIAL restent dans les volumes` vert + mon test `partialRealizedFactsMustRemainInVolumes` vert (2 séries, 5 km conservés) + test records vert (squat PARTIAL = fait, ABANDONED aucun record).
3. **ABANDONED sans réalisation n'ajoute rien** : test dédié vert (`anAbandonedSessionWithoutRealizedSetsAddsNothing` — 0 séance, aucun volume).
4. **`partialSessions` et compatibilité consommateurs** : `Volume.partialSessions = 0` et `WeekVolume.partialSessions = 0` avec **valeurs par défaut Kotlin** — aucune signature publique cassée ; `domain-model/**` (dont `ActivityFacts`, modèle sérializable), `SessionReducer`, `EncryptedBackup`, `ActivityFusion`, `SportLoop` **inchangés** (diff de fichiers vide) — rétro-compatible avec les consommateurs existants et l'assemblage `7568295`.
5. **Candidat R23 `ActivityJournal2027.kt`** : M3 (signatures kit v1.9 réelles : `ListRow(glyph,title,subtitle,icon,onClick)`, `EmptyState(icon,title,body,actionLabel,onAction)`, `SportIcons.Archive`) ✅ ; M4 (aucun `LazyColumn` dans `Page` — `forEach`) ✅ ; M5 (badges R25 toujours visibles sous la ligne, une correction jamais invisible) ✅ ; M6 (état vide avec action réelle « Enregistrer une activité ») ✅. **Statut : candidat d'interface** — non qualifié Android ici (patch isolé), à raccorder par Cursor avec captures 360 dp × 200 % et relecture Claude.
6. **Dépendances avec L-CL-13** : le candidat R23 est aligné sur les signatures du kit v1.9 (`b688db1` = L-CL-13, déjà qualifié cycle 15) — **aucun écran non qualifié importé** ; le lot moteur est indépendant des écrans.

## Portée du verdict (précisions)

- **Ce verdict qualifie le correctif lab `8701049`** : il **ne révoque pas** le constat du cycle 15 (le défaut n'était pas exposé dans `7568295` — les compteurs du produit sont fidèles via `ActivityFacts` direct) et **ne transforme rien en blocage produit rétroactif**. Il prépare le raccordement futur propre des moteurs `SportHistory`/`JournalScenes` du lab.
- Niveau de preuve : JVM uniquement. Aucune compilation Android du candidat R23 ici (patch isolé), aucun instrumenté, aucun Galaxy.

## Fichiers nécessaires au raccordement (différentiel exact depuis `525746d`)

`SportHistory.kt` (+22/-2), `JournalScenes.kt` (+6), `AssistantSportBridges.kt` (+2), `JournalFidelityPartialSessionsTest.kt` (nouveau, 147 l.), `ActivityJournal2027.kt` (candidat R23, 81 l.) — le contrat `docs/cursor/CONTRAT-REPRISE-L-ML-11.md` du lab est complet et exact (vérifié ligne à ligne par l'audit).

## Conditions de compatibilité avec la branche Cursor

1. Le correctif est **totalement compatible avec `7568295`** : nouveaux champs à défaut 0, aucune signature cassée, modèle inchangé.
2. Ordre : appliquer le différentiel moteur (3 fichiers + test) à tout moment ; le candidat R23 attend la décision de raccord d'écran (captures + revue Claude d'abord, conformément au kit §15).
3. Rejeu recommandé par Cursor après application : `JournalFidelityPartialSessionsTest` 7/7 + les 4 suites de non-régression (38 tests) — commandes dans le contrat du lab.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 16. L'audit reste disponible pour la contre-épreuve de l'assemblage Android suivant.*
