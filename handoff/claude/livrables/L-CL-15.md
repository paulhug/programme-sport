# L-CL-15 — Santé : état de synchronisation d'un coup d'œil, jamais « à jour » sur une lecture ancienne ; kit v2.1

- Identifiant : L-CL-15
- Date : 2026-10-14
- Agent : Claude
- Famille : 05 Santé (synchronisation, accueil), 11 Experience (kit)
- Fonctionnalité ou anomalie : bêta 0.46, « À jour · dernière lecture complète lundi 5 octobre » lu un 14 octobre (CL-17). État `STALE` (aucune lecture complète depuis plus de 36 h, ou jamais) ; `SyncScene.glance` : titre court et quatre faits fixes (dernière réussite, dernière tentative et son résultat, ce qui vous attend, lectures automatiques ; l'erreur si elle existe) ; `HealthSyncGlance2027` sur l'accueil Santé (une ligne si tout va bien, carte sinon). La cause des lectures qui n'aboutissent pas (S1) reste à Cursor.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : edaed814117e8e25f9a12b1aa802de577ebdb394
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-14 `40d4f8ae` (ancêtre)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/health/HealthSync.kt` | `SyncStage.STALE`, `SyncGlance`, `GlanceFact`, `SyncTone`, `agoFr` |
| `app-ui/…/adaptive/HealthSync2027.kt` | `HealthSyncGlance2027`, faits en tête de la page de synchronisation |
| `app-ui/…/adaptive/Health2027.kt` | paramètre `syncGlance` (défaut `null`) |
| `app-ui/…/adaptive/SyncHubScreen.kt` | `rememberHealthSyncScene(vm, now)` extrait, inchangé |
| tests : `HealthSyncTest` (+2), `HealthSyncGlance2027JourneyTest`, `ExperienceCaptures2027Test.sync*` | preuves |
| `docs/cursor/HANDOFF-CLAUDE-SANTE-SYNC.md` | défaut, correction, raccordement |
| `docs/evidence/claude-l-cl-15/README.md`, `docs/design/*` (v2.1), `HANDOFF.md` | captures, kit, état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `HealthSyncTest` (6, dont 2 nouveaux) | oui | oui, JVM | 6 / 6 |
| `HealthSyncGlance2027JourneyTest` (3) : cas de la bêta à 360 dp × 200 %, clair et sombre ; une ligne si à jour ; la page ne dit jamais « À jour » | oui | oui, Robolectric SDK 34 | 3 / 3 |
| `HealthSync2027JourneyTest`, `HealthSyncIntegrationTest` ; non-régression `*2027*`, `*Today*`, `*Sync*` | déjà écrits | oui, Robolectric | 3 / 3, 6 / 6 ; 131 sans échec |
| Banc `harness.sh test` ; banc desktop | — | oui | 374 / 374 ; 60 / 60 |
| Accueil Santé réel avec `syncGlance` branché, TalkBack parlé, Galaxy | non | non | non exécuté (raccord Cursor) |

Niveau : JVM, Robolectric et bancs. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : état ancien dit, faits fixes, carte et ligne d'accueil.
- Absentes ou partielles : passage de `syncGlance` par `MainActivity` (Cursor) ; cause des lectures non abouties (S1, Cursor).

## Limites

- Seuil de 36 h fixé côté présentation ; à revoir si la planification change de rythme.
- Anomalies ouvertes : S1 (Cursor).

## Trois versions

- Dernière livrée : edaed814117e8e25f9a12b1aa802de577ebdb394
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor branche `syncGlance` et diagnostique S1 sur Galaxy.
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-SANTE-SYNC.md` §3.
