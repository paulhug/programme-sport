# L-CL-01 — Experience 2027, base sélective

- Identifiant : L-CL-01
- Date : 2026-10-12
- Agent : Claude
- Famille : 11 Experience (et socle des familles 01, 02, 03, 06, 08, 09, 13, 14)
- Fonctionnalité ou anomalie : couche Experience 2027 (scènes pures, écrans Compose, navigation, Aujourd'hui, Santé, Entraînement, Progrès, Outdoor, Assistant), reprise sélectivement par Work.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/v2-specialized-systems
- SHA : 023b59080614570f4e13e55ec57191ec62b5cd80
- PR : aucune
- Dépendances : base Work `66f0d047` (L-WK-01), qui a repris ce code de façon sélective

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/` | scènes pures, contrats d'affichage, formateurs (`Prescriptions`, `HumanDuration`) |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/*2027*.kt` | écrans Compose 2027 |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/*2027JourneyTest.kt` | parcours Compose |
| `tools/v2/` | banc JVM et banc Compose desktop |
| `docs/EXPERIENCE-2027.md`, `docs/VISUAL-DIRECTION-2027.md`, `docs/contracts/` | contrats et direction visuelle |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `tools/v2/harness.sh test` (JVM, modules V2) | oui | oui, à l'époque du SHA, par Claude | vert selon les messages de commit de la série ; **non rejoué pour cette fiche** |
| `compose-check.sh journeys` (banc Compose desktop) | oui | oui, à l'époque, par Claude | vert selon les messages de commit ; non rejoué pour cette fiche |
| Robolectric, instrumentation, émulateur | en partie (tests Robolectric du même code) | non par Claude | non exécuté par Claude |
| Galaxy | non | non | non exécuté |

Niveau atteint par Claude : JVM et banc Compose desktop (Compose Multiplatform). Ce n'est pas Android.

## Fonctionnalités

- Implémentées : scènes et écrans 2027 des univers, navigation à cinq destinations, barre de reprise de séance, recherche globale, grand texte (360 dp × 200 %) au banc.
- Absentes ou partielles : ce que Work n'a pas repris reste hors produit ; écrans des tâches R1 à R28 délégués (kit §14) ; aucune mesure Galaxy.

## Limites

- Reprise sélective par Work : la branche Cursor contient la version adaptée par Work, pas toujours ce SHA à l'identique (écart CL-10 du dossier d'audit Claude).
- Anomalies ouvertes : P46-02, P46-09, P46-10 (retours bêta, `KNOWN_ISSUES.md`) touchent des écrans Experience ; non déclarées fermées.

## Trois versions

- Dernière livrée : 023b59080614570f4e13e55ec57191ec62b5cd80
- Dernière auditée : aucune sur ce protocole
- Intégrée : via la base Work `66f0d047` (L-WK-01), sur `cursor/android-convergence-2027`

## Statut d'audit

non audité

## Prochaine action

- Action : aucune livraison nouvelle sur ce SHA ; les évolutions passent par L-CL-04 et suivants.
- Responsable : Claude (suivi), Cursor (tests Android de la base).

## Instruction d'intégration

aucune (déjà dans la base Cursor via Work)

## Extrait éventuel

aucun extrait
