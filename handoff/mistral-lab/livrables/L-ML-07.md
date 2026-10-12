# L-ML-07 — Progression fonctionnelle : chaîne course et tests sportifs

- Identifiant : L-ML-07
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 02 (course et tests sportifs) + 03 (grip, correctif en cascade)
- Fonctionnalité ou anomalie : deux lacunes démontrées par sonde avant correction — (1) plafond 60 min de l'easyPlan interdisait toute sortie longue pour 30/42 km ; (2) GripPrograms refusait un test hang_max canonique valide (attempt=null), l'objectif grip n'était jamais servi par Coach.build.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `f6b78da` (suit L-ML-06-rev1 `1a3c230`)
- PR : https://github.com/paulhug/programme-sport-lab/pull/6
- Dépendances : L-ML-04 (`2e6cba8`), L-ML-06-rev1 (`1a3c230`).

## Conversions d'allure vérifiées CORRECTES (aucune correction inutile)

RUN_TIME (5–42 km) : `value×1000/distanceM` → s/km ; RUN_DISTANCE/Cooper : `seconds×1000/distanceM` ; SHUTTLE/Luc Léger : `3600/vitesse du palier` ; plafond 120–1200 s/km ; convention paceLow/paceHigh respectée. Prouvé par lecture ligne par ligne + suites existantes.

## Défaut 1 corrigé : sortie longue plafonnée à 60 min

Sonde : footing continu RÉCENT de 100 min + objectif 42 km → **48 min** de course principale proposées (plafond indépendant de l'objectif et du réalisé). Correction fondée sur le réalisé : plafond 60 min conservé < 30 km ; pour objectif RUN_TIME ≥ 30 km, plafond = RÉEL le plus long démontré, cap dur 150 min ; sans réalisé long aucune invention ; réduction d'échéance (≤ 3 j) conservée sur le nouveau plafond.

## Défaut 2 corrigé : test grip canonique ignoré

GripPrograms exigeait `attempt == r.id` alors que le validateur canonique (`BenchmarkReducer.validResult`) accepte attempt=null ; un hang_max standardisé valide était refusé et l'objectif grip jamais servi par Coach.build. Aligné : `(attempt == null || attempt == r.id)` — attempt renseigné reste tenu à == id (conditions valides exigées par le canonique, inchangé).

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `LongRunProgressionTest` — 9 scénarios : 42km suit le réalisé (100 min), cap dur 150 min, sans réalisé aucune invention, 10km plafond 60 min conservé, frontière exacte 30 km, échéance proche réduite, grip sans attempt reconnu (dose 50 % = 30 s sous-maximales), attempt incohérent refusé, parcours simultané course+force+grip tous servis | oui (9 nouveaux) | **oui** | 9/9 |
| Non-régression `:engine-core :domain-model :content` | hérités | **oui** | 1 536 total, 0 échec |

Niveau : JVM (JDK 17, Gradle 9.6.0). Android/Galaxy : non exécutés (Cursor).

## Limites

- Sorties longues plafonnées au réalisé : progression par paliers réels successifs, aucune extrapolation vers la cible.
- Natation/club : comportement existant correct (prouvé L-ML-06), sans évolution ce cycle.
- Conventions (charges, RIR/RPE, récupération, provenance) inchangées ; aucune valeur inventée.

## Instruction d'intégration

Aucun raccord nouveau : les moteurs existants (RunningPrograms, GripPrograms, Coach.build) conservent leurs API ; la sortie 30 km+ du plafond est transparente pour l'écran (les raisons de l'easyPlan disent déjà le plafond appliqué).

## Extrait éventuel

aucun extrait
