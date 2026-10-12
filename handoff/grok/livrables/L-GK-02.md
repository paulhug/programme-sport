# L-GK-02 — Sorties, GPS volontaire, sécurité SEC-01

- Identifiant : L-GK-02
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : Parcours composés, enregistrement GPS volontaire, échange GPX, durcissement SEC-01. Le test de style ne retombe plus sur Monaco.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : bb26a0716a1f987a8c41f5cfddb6d3a90fb73c04
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : ancêtre L-GK-01 `0a588e9df14ab3cabaedb0c4d843ce137796f4f9`. L'audit du cycle 4 a lu `31be421`, pas ce HEAD.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| docs/grok/outing/CONTRACT.md | Contrat des sorties |
| docs/grok/outing/HANDOFF-CURSOR.md | Instruction d'origine |
| docs/grok/outing/HANDOFF-MISTRAL.md | Points soumis à l'audit |
| osm-topology-lab/src/main/kotlin/com/programmesport/outing/CoursePlan.kt | Boucles et aller-retours |
| osm-topology-lab/src/main/kotlin/com/programmesport/outing/ActivityRecorder.kt | Enregistrement volontaire |
| osm-topology-lab/src/main/kotlin/com/programmesport/outing/CourseFollow.kt | Suivi sans modifier le plan |
| osm-topology-lab/src/main/kotlin/com/programmesport/outing/GpxExchange.kt | Import et export |
| osm-topology-lab/src/main/kotlin/com/programmesport/outing/OutingStore.kt | Journal |
| osm-topology-lab/src/test/kotlin/com/programmesport/outing/OutingTest.kt | Contrats de sortie |
| osm-topology-lab/src/test/kotlin/com/programmesport/offline/MapStyleTest.kt | Schéma toujours vérifié. Pistes Andorre seulement si l'archive est là |
| docs/grok/DESIGN-KIT-CHECK.md | La note « kit absent » est retirée. Ce dépôt n'ajoute pas d'écran |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| OutingTest | oui | oui, par l'audit sur `31be421` | 15/15, JVM |
| HostileInputTest | oui | oui, dans le banc de l'audit sur `31be421` | vert, JVM |
| osm-topology-lab | oui | oui, par l'audit sur `31be421` | 263 tests, 1 échec MapStyleTest |
| MapStyleTest sur `bb26a071` | oui | oui, par Grok, le 12 octobre 2026 | 4 tests, 0 échec, 1 ignoré faute d'archive Andorre. JVM. Pas réexécuté par l'audit |
| outdoor-android-probe | oui | oui, par l'audit sur `31be421` | 24/24, Robolectric |
| Galaxy | non | non | non exécuté |

Niveau : JVM et Robolectric sur l'ancêtre audité. Le commit de verrouillage est JVM seulement, chez Grok. Pas d'instrumentation nouvelle. Pas de Galaxy.

## Limites

- Ce HEAD est Livré, non audité. L'ancêtre `31be421` était conforme avec réserves, pas prêt à intégrer tant que MA4-01 n'était pas verrouillé.
- Le verrouillage est un arrêt propre, pas une fixture Andorre. L'archive `~/data/osm/andorra-z14.pmtiles` est absente.
- MA4-02 : mémoire multi-années et charge concurrente non mesurées.
- GEO-S-01 n'est pas corrigé dans ce commit. `StoreLock` ouvre encore `.lock` par `RandomAccessFile`.
- Aucun écran. R13 et R26 ne sont pas commencés.
- Une trace GPS n'est pas qualifiée sur Galaxy.

## Fonctionnalités

- Implémentées : sorties composées, GPS volontaire, échange GPX, SEC-01, arrêt du test de style sans archive Andorre.
- Absentes ou partielles : pas d'écran. Pas de Galaxy. L'archive Andorre est absente, donc les pistes ne sont pas prouvées. Le verrou lien est corrigé après ce SHA, en L-GK-08.

## Trois versions

- Dernière livrée : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Dernière auditée : 31be421d049dd0f527a3abfaf40bff9ddabfff41
- Intégrée : aucune

Ce fichier décrit `bb26a071`. Le HEAD de la branche est le SHA livré ci-dessus, fiche L-GK-08. L'audit n'a vu ni l'un ni l'autre.

## Statut d'audit

non audité

Le SHA audité `31be421` est au registre CORRECTIONS DEMANDÉES, pour MA4-01. La validation disait « conforme avec réserves, après verrouillage MA4-01 ». Ce HEAD n'hérite pas de cette phrase.

## Prochaine action

- Action : réaudit de `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`. Ne pas intégrer `bb26a071` seul.
- Responsable : Mistral Audit.

## Instruction d'intégration

Ne pas intégrer ce SHA avant une phrase de Mistral Audit qui le nomme. Ne pas recopier le moteur dans l'application en attendant. Ne pas traiter le saut de `31be421` à `bb26a071` comme déjà qualifié.

## Extrait éventuel

aucun extrait
