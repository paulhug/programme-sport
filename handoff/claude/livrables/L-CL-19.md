# L-CL-19 — Bêta réelle : complément Santé photographié, Forme et capacités

- Identifiant : L-CL-19
- Date : 2026-10-14
- Agent : Claude
- Famille : 05 Santé (synchronisation, archive), 13 Analyse (Progrès › Forme et capacités)
- Fonctionnalité ou anomalie : photos des écrans Santé protégés par `FLAG_SECURE` intégrées au diagnostic (S1 à S10). Le lecteur automatique ne relit rien tant qu'un aperçu attend, et rien ne le disait ; quatre « dernières lectures » différentes selon l'écran ; paquets Android affichés comme sources ; héros vide et cartes vides de même poids. Correctifs CL-20 ; contrats S2 à S5 et S7.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 91192f557674d168328579c16f630510c95803e3
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-18 `43c204c2` (ancêtre)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DIAGNOSTIC-BETA-046-REEL.md` §5 bis | constats S1 à S10, ce qui reste à vérifier sur Galaxy |
| `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 bis | report, vocabulaire unique *lue / confirmée / tentée*, S3 à S5, S7 |
| `docs/evidence/claude-l-cl-19/README.md` | checkpoint |
| `experience-2027/…/health/HealthSync.kt` ; `app-ui/…/CapacitiesScreen.kt`, `ObservationProgressPanel.kt` | correctifs |
| tests : `HealthSyncTest`, `SourceNames2027Test`, `CapacitiesJourneyTest`, `ObservationProgressJourneyTest` | preuves |

Aucune photo n'est versionnée (données de santé).

## Tests

| Test | Exécuté | Résultat |
| --- | --- | --- |
| `HealthSyncTest` (cas exact de la photo) ; `SourceNames2027Test` | JVM | 8 / 8 ; 1 / 1 |
| `CapacitiesJourneyTest` ; `ObservationProgressJourneyTest` | Robolectric SDK 34 | 3 / 3 ; 6 / 6 |
| Non-régression Robolectric (427 cas) | oui | 1 échec préexistant (`ProductChartGapsTest`, rouge sur `d843a02`) |
| `harness.sh test` ; banc desktop | oui | 382 / 382 ; 60 / 60 |
| Galaxy, reprise des lectures après confirmation, accueil Santé | non | non exécuté (pas de photo de l'accueil) |

## Trois versions

- Dernière livrée : 91192f557674d168328579c16f630510c95803e3
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor reporte §2 bis et unifie les registres de lecture (S2).
- Responsable : Mistral Audit, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-BETA-REELLE.md` §2 bis.
