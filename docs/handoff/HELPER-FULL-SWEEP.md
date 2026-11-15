# HELPER-FULL-SWEEP — relance complète de la suite unitaire avant APK

Branche : `helper/full-sweep`, créée depuis `origin/claude/sharp-knuth-ox64hf` @ `384978f84`.
Règles : code produit seulement, aucun test modifié ; une exécution Gradle à la fois (< 40 min) ;
pas de stockage chiffré / schéma d'archive / sauvegardes / permissions / signature ; pas de fichier épinglé
par `tools/v2/quality` ; données SYNTHETIC uniquement. Hors périmètre : P4 (HealthFactsReadingTest), P6 (HealthMeasuresCaptureTest).

## Plan
1. `:domain-model:test :engine-core:test :data-local:test`
2. `:app-ui:testDebugUnitTest` par lots (chaque classe affectée au premier préfixe qui la contient) :
   Health (91 classes), Outdoor (122), Planning (19), Training (14), Ambition (54), Assistant (94), Goal (35), Program (24), Reste (565, découpé en sous-lots).
3. Chaque échec relancé seul une fois → stable / instable.
4. Échecs stables : correctif produit (budget ~25 min/cas) ou cause documentée.

## Avancement
| Lot | Statut | Tests | Échecs |
|---|---|---|---|
| domain/engine/data-local | à faire | | |
| Health | à faire | | |
| Outdoor | à faire | | |
| Planning | à faire | | |
| Training | à faire | | |
| Ambition | à faire | | |
| Assistant | à faire | | |
| Goal | à faire | | |
| Program | à faire | | |
| Reste | à faire | | |

## Tableau final
_(en cours)_
