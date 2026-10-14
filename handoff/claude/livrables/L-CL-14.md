# L-CL-14 — Outdoor : coque à carte dominante (redressement après la bêta 0.46) ; kit v2.0

- Identifiant : L-CL-14
- Date : 2026-10-14
- Agent : Claude
- Famille : 07 Outdoor (parcours, carte, couches), 11 Experience (kit)
- Fonctionnalité ou anomalie : bêta 0.46, Outdoor jugé trop chargé (19 boutons, 2 interrupteurs, ~40 textes permanents autour de la carte dans `RoutePlannerScreen`). Coque : carte plein écran, panneau à trois crans (aperçu, moitié, déplié), recherche « Où allez-vous ? », modes Boucle · A → B · Étapes, résumé du parcours, actions Télécharger · Commencer (empilées à grand texte), couches à onglets (fond exclusif, calques, hors ligne, indisponible dit). Chaque contrôle existant est rangé (contrat §2), aucun n'est retiré.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 40d4f8aeef0176a4c33541b50679991939e39ad9
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-13 `b688db15` (ancêtre) ; PR #60 de Cursor (départ et rendu de carte) pour l'hôte réel

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `app-ui/…/adaptive/OutdoorShell2027.kt` (nouveau) | coque, poignée, boutons de carte, recherche, modes, résumé, actions, couches |
| `app-ui/…/adaptive/SportIcons.kt` | `Layers`, `Locate`, `Close`, `Back`, `Download`, `Loop`, `PointToPoint`, `Stages` |
| tests : `OutdoorShell2027JourneyTest`, `OutdoorShellDemo` (carte synthétique du banc), `ExperienceCaptures2027Test.outdoor*` | preuves |
| `docs/cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md` | contrat Cursor : où va chaque élément de `RoutePlannerScreen`, modes ↔ `RouteShape`, raccordement |
| `docs/evidence/claude-l-cl-14/README.md`, `docs/design/*` (v2.0), `HANDOFF.md` | captures (PNG non versionnés), kit, état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `OutdoorShell2027JourneyTest` (4) : arrivée, poignée (toucher, glisser, action TalkBack), 360 dp × 200 %, couches | oui | oui, Robolectric SDK 34 | 4 / 4 |
| Non-régression `*2027*`, `*Today*`, `DesignSystemJourneyTest` | déjà écrits | oui, Robolectric | 108 / 108 (23 captures ignorées sans `CAPTURES_DIR`) |
| Banc `harness.sh test` ; banc desktop `compose-check.sh journeys` | — | oui | 368 / 368 ; 60 / 60 |
| Captures `outdoor-*` | oui | oui, avec `CAPTURES_DIR` | relues |
| Carte réelle (MapLibre), gestes, caméra, TalkBack parlé, Galaxy | non | non | non exécuté : carte du banc synthétique |

Niveau : Robolectric et bancs. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : la coque et ses composants, présentation pure.
- Absentes ou partielles : l'hébergement dans `RoutePlannerScreen` (Cursor, contrat §4) ; moteurs, hors ligne, gestes et caméra inchangés.

## Limites

- Prouvée sur une carte synthétique ; la marge de caméra (`PaddingValues`) n'est vérifiée qu'au banc.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : 40d4f8aeef0176a4c33541b50679991939e39ad9
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor héberge la coque dans `RoutePlannerScreen` (contrat §4).
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md` §4.
