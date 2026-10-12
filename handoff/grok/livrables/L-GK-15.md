# L-GK-15 — Fidélité de position, sans point inventé

- Identifiant : L-GK-15
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : G46-MAP-02. Un écart visuel d'environ 200 m a été relevé alors qu'Android annonçait un rayon d'environ 4 m. Cela ne démontre pas que les coordonnées sont fausses.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 04011c7ebd2c48823bca38d810e57e91447f9997
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `5510c2d6feb788c1913c9ef9a18cc3592f6ddcfb`, nommé par le SHA ci-dessus. L-GK-14 reste `2d44e95` / code `5bafb27`. Il ne crée pas de géométrie et n'est pas repris ici. Branche Cursor lue, non modifiée : `6c8f2c0be213986ae7874e54a2fa078c9313a680`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| map-v2/src/main/kotlin/com/programmesport/map/PositionFidelity.kt | compare deux points déjà connus ; ne déplace rien |
| map-v2/src/test/kotlin/com/programmesport/map/PositionFidelityTest.kt | contre-tests |
| docs/grok/G46-MAP-02-POSITION.md | hypothèses éliminées |
| docs/grok/POSITION-CURSOR.md | mesures Galaxy, sans correctif Android |

## Preuves

JVM, JDK 17.0.20.1, 12 octobre 2026, 19:16:50 UTC. `PositionFidelityTest` 8/8, 0 échec. Gradle `:map-v2:test --tests com.programmesport.map.PositionFidelityTest --offline`.

- Aller-retour Web Mercator < 1 cm.
- `+0,0018°` de latitude = 195–205 m, hors d'un rayon de 4 m (`OUTSIDE_REPORTED_RADIUS`).
- Points identiques : `SAME_COORDINATES`. L'écart visuel n'est pas dans les nombres.
- Axes inversés : plus de 1 000 km, pas 200 m.
- 8 px au zoom 12, tuile 256, latitude de la réponse IGN enregistrée : environ 200 m. Tuile 512 : moitié. Zoom 16 : moins de 20 m.
- Cap et inclinaison ne changent pas le centre géographique. Une marge basse déplace la caméra, pas un fix comparé à lui-même.

Pas de Robolectric, pas d'instrumentation, pas d'émulateur, pas de Galaxy. Aucune position physique de référence.

## Déjà acquis chez Cursor, non refait

Le diagnostic sépare fix, marqueur, caméra et aller-retour écran. Le point bleu est un cercle centré, pas l'étiquette décalée. Un fix périmé est retiré. L'inclinaison au doigt est coupée. Détail : `docs/grok/G46-MAP-02-POSITION.md`.

## Limites

Le calage des tuiles, le symbole GPU et le GNSS réel ne sont pas mesurés ici. Aucun datum NTF ou Lambert n'est appliqué dans ce calcul : l'absence de code n'est pas une preuve de calage sur le terrain.

## Trois versions

- Dernière livrée : 04011c7ebd2c48823bca38d810e57e91447f9997
- Dernière auditée qui ne couvre pas ce lot : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

## Prochaine action

- Action : sur Galaxy, suivre `docs/grok/POSITION-CURSOR.md`. Ne pas corriger les coordonnées dans le labo tant que le diagnostic n'a pas séparé marqueur, caméra et référence saisie.
- Responsable : Cursor pour la mesure. Mistral Audit pour `5510c2d`.

## Instruction d'intégration

Aucune. Ne pas modifier la branche Cursor depuis ce lot. Ne pas traiter le rayon de 4 m comme une position vraie.
