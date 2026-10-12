# L-ML-06 — Boucle sportive de bout en bout (SportLoop)

- Identifiant : L-ML-06
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : moteur sportif transversal (01–13) — démonstration du parcours produit complet
- Fonctionnalité : parcours objectifs → références → arbitrage → prescription → réalisation (interrompue/abandonnée/corrigée) → journal → progression → nouvelle prescription justifiée, assemblé UNIQUEMENT à partir des moteurs existants (Coach.build, SessionReducer, Engine.replay, SportHistory, Progression, SportDecisions) — aucun second moteur.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `3d87993` (suit L-ML-05 `de18852`)
- PR : https://github.com/paulhug/programme-sport-lab/pull/6
- Dépendances : L-ML-04 (`2e6cba8`, PRÊT À INTÉGRER sous conditions), L-ML-05 (`de18852`).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/SportLoop.kt` | assemblage de la boucle (entrées/paramètres d'interruption/abandon/correction/repos ; sorties prêtes pour l'interface) |
| `engine-core/src/test/kotlin/com/programmesport/SportLoopTest.kt` | 11 scénarios JVM |
| `docs/contracts/BOUCLE-SPORTIVE-RACCORD-ANDROID.md` | contrat de raccord pour Cursor (entrées, sorties champ par champ, ce que l'écran affiche, ce qui reste au raccord) |
| `docs/evidence/mistral-sport/BOUCLE-SPORTIVE-BOUT-EN-BOUT.md` | démonstration, défaut corrigé, preuves |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `SportLoopTest` — 11 scénarios (nominal 4 tours multi-objectifs, interrompu, abandonné, correction convention charges externes, repos déclaré, test ancien 40 j, import tardif 100 j, objectif archivé, natation/club hybride, digest de péremption, vue interface) | oui (11 nouveaux) | **oui** | 11/11 |
| Non-régression complète (`engine-core`, `domain-model`, `content`, `map-v2`, `route-export-v2`, `route-safety-v2`) | hérités | **oui** | 1 549/1 549 |
| **Total** | — | **oui (JVM, JDK 17 + Gradle 9.6.0, `--no-daemon`)** | **1 560, 0 échec** |

Niveau : JVM. Robolectric/instrumentés/émulateur/Galaxy : non exécutés (Cursor).

## Défaut corrigé pendant la démonstration

Boucle d'exécution vide sur un plan de tête sans étape MAIN (comptage MAIN seul) — trouvé PAR le test « séance interrompue » (rouge → vert). Corrigé dans `SportLoop` avant publication : jamais publié en état défectueux.

## Limites

- `SportLoop` est un banc/adaptateur de démonstration ET un contrat de vues ; l'exécution de production reste Training2027 + SessionReducer — documenté dans le contrat.
- Correction de charge : convention moteur (charges externes uniquement) ; écran de correction libre du poids du corps = sujet Claude/Cursor.
- Données 100 % synthétiques dans les tests.

## Instruction d'intégration

Cursor : lire `BOUCLE-SPORTIVE-RACCORD-ANDROID.md` (lab) — entrées depuis le journal réel existant, sortie `LoopReport` prête à rendre (prévu/réalisé/inconnu déjà distingués, libellés français prêts). Aucune règle sportive à écrire côté écran. Aucune fusion requise.

## Extrait éventuel

aucun extrait
