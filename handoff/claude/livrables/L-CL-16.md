# L-CL-16 — Entraînement : « Changer ma séance » sans assistant ; kit v2.2

- Identifiant : L-CL-16
- Date : 2026-10-14
- Agent : Claude
- Famille : 03 Musculation / séance (Entraînement), 11 Experience (Aujourd'hui, kit)
- Fonctionnalité ou anomalie : bêta 0.46, changer la séance du jour ne passait que par l'Assistant (Gemma). Parcours direct : Aujourd'hui → Changer ma séance → sport → type → durée → proposition prête, trois touchers au plus ; étape à un seul choix passée et dite ; « Garder … » à chaque étape ; indisponible dit et inerte ; états de proposition (préparation, prête, aucune).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 353ceab7cadd672639138c91b5000411277d7d35
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-15 `edaed814` (ancêtre) ; capacité moteur `switchCatalog` / `switchProposal` demandée à Mistral Sport

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/training/SessionSwitch.kt` (nouveau) | scène : questions ordonnées, réponses gardées, retour, états de proposition |
| `app-ui/…/adaptive/SessionSwitch2027.kt` (nouveau) | écran : une question par écran, tuiles, fil, progression, proposition |
| tests : `SessionSwitchTest`, `SessionSwitch2027JourneyTest`, `SessionSwitchDemo` (démonstration), `ExperienceCaptures2027Test.switch*` | preuves |
| `docs/cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md` | demande de capacité (Mistral Sport), raccordement (Cursor) |
| `docs/evidence/claude-l-cl-16/README.md`, `docs/design/*` (v2.2), `HANDOFF.md` | captures, kit, état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `SessionSwitchTest` (4) | oui | oui, JVM | 4 / 4 |
| `SessionSwitch2027JourneyTest` (3) : trois touchers jusqu'à la proposition ; retour et fermeture ; indisponibles inertes, 360 dp × 200 %, clair et sombre, rien de coupé | oui | oui, Robolectric SDK 34 | 3 / 3 |
| Banc `harness.sh test` ; banc desktop | — | oui | 374 / 374 ; 60 / 60 |
| Moteur réel, Aujourd'hui raccordé, TalkBack parlé, Galaxy | non | non | non exécuté (capacité Mistral, raccord Cursor) |

Niveau : JVM, Robolectric et bancs. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : scène et écran, présentation pure.
- Absentes ou partielles : catalogue et proposition réels (Mistral Sport) ; action « Changer ma séance » d'Aujourd'hui et lancement (Cursor).

## Limites

- Catalogue et proposition des tests : démonstration.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : 353ceab7cadd672639138c91b5000411277d7d35
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Mistral Sport fournit `switchCatalog` / `switchProposal` ; Cursor raccorde Aujourd'hui.
- Responsable : Mistral Audit, Mistral Sport, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-CHANGER-SEANCE.md` §3 et §4.
