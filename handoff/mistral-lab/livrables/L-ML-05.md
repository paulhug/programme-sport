# L-ML-05 — MA-08 : dépendance run52-public-trek rendue reproductible

- Identifiant : L-ML-05
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : moteur sportif (modules map-v2, route-export-v2, route-safety-v2 — le trek public réel alimente carte, export et sécurité)
- Fonctionnalité ou anomalie : MA-08 — les suites concernées lisaient `connectors/src/test/resources/run52-public-trek` par remontée de `user.dir` ; la fixture ne vivait ni sur ma branche ni dans mes modules : 9 tests MapEngineTest rouges (`NoSuchElementException`).
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `de18852` (complet : voir `git rev-parse de18852` — suit L-ML-04 `2e6cba8` et le merge de gouvernance `c7371bf`)
- PR : https://github.com/paulhug/programme-sport-lab/pull/6
- Dépendances : L-ML-04 (`2e6cba8`) ; fixture `run52-public-trek` (Grok, lab `grok/outdoor-2027` @ `a588f00`).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `connectors/src/test/resources/run52-public-trek/` (7 fichiers + `PROVENANCE.md`) | fixture importée à l'identique depuis `origin/grok/outdoor-2027` (lecture seule) ; droits (IGN Géoportail, Licence Ouverte 2.0 Etalab) et sources de vérité alternatives documentés |
| `docs/evidence/mistral-sport/MA-08-FIXTURE-REPRODUCTIBLE.md` | compte rendu, contrôle d'intégrité, reproduction |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `:map-v2:test` (dont les 9 MapEngineTest auparavant rouges) | oui | **oui** | verts — « le trek public réel — cinq tronçons, distances de RouteMath et d'IGN », « relief absent », « style V2 », etc. |
| `:route-export-v2:test`, `:route-safety-v2:test` | oui | **oui** | verts |
| Non-régression `:engine-core:test :domain-model:test :content:test` | oui | **oui** | 1 514/1 514 |
| **Total (JVM, JDK 17 + Gradle 9.6.0, `--no-daemon`, aucune ressource réseau)** | — | **oui** | **1 549 exécutés, 0 échec** |

Intégrité de la fixture : les 5 `leg-*.json` recalculés SHA-256 **identiques** au manifest `downloads.json` (492c6a95…, 92c56d30…, e7d7c301…, 7849417b…, 430086d9…).

Niveau : JVM. Robolectric/instrumentés/Galaxy : non exécutés.

## Limites

- La lecture par remontée de `user.dir` (code des test-helpers PublicTrek/SafetyReport, hérité) n'est pas modifiée : la fixture étant désormais dans l'arbre de la branche, elle est trouvée sans ressource locale implicite ; toute réorganisation des chemins de test reste une décision Grok/Work (leurs modules).
- Sans cette copie, la donnée reste disponible via `git show origin/grok/outdoor-2027:…` et `cursor/android-convergence-2027` (dépôt principal).

## Anomalies ouvertes sur ce SHA

- MA-08 : corrigée ici ; clôture formelle à Mistral Audit sur ce SHA nommé.

## Instruction d'intégration

Aucune fusion entre branches n'est requise pour retrouver la donnée. Cursor vérifie l'intégrité par la reproduction du contrôle Python citée dans la PROVENANCE ; les tests se rejouent : `./gradlew :map-v2:test :route-export-v2:test :route-safety-v2:test` → verts.

## Extrait éventuel

aucun extrait
