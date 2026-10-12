# L-GK-01 — Moteur Outdoor, jalons 1 à 4

- Identifiant : L-GK-01
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor, cartographie, GPS, itinéraires
- Fonctionnalité ou anomalie : Moteur de parcours, lieux, tuiles et magasin. Pas une interface Android.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-2027
- SHA : 0a588e9df14ab3cabaedb0c4d843ce137796f4f9
- PR : https://github.com/paulhug/programme-sport-lab/pull/3
- Dépendances : aucune adoption. L-GK-02 est construit au-dessus de ce SHA. GEO-S-01 et la campagne de localisation restent ouverts.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| HANDOFF.md | Transmission du moteur |
| docs/grok/CONTRACT-WORK-OUTDOOR.md | Contrat avec l'hôte |
| docs/grok/QUALIFICATION-FAMILY6.md | Matrice de qualification |
| docs/grok/FAMILY6-MATRIX.md | Couverture annoncée |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/StoreLock.kt | Verrou de magasin, encore concerné par GEO-S-01 |

L'arbre complet est le SHA. Aucun fichier source n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Banc JVM du laboratoire, cité au cycle 2 | oui | oui, par l'audit sur cet ancêtre | conforme sous réserve |
| Localisation instrumentée | oui | oui, campagne citée par l'assemblage | rouge, 0 position reçue |
| Galaxy | non | non | non exécuté |

Niveau : JVM pour le banc. Instrumentation pour la localisation. Pas d'émulateur qualifié. Pas de Galaxy.

## Fonctionnalités

- Implémentées : moteur de parcours, lieux, tuiles et magasin, sur ce SHA. Pas d'écran.
- Absentes ou partielles : pas dans l'application. Localisation instrumentée rouge. Le refus d'un verrou lien n'est pas dans ce SHA. Il est L-GK-08.

## Limites

- Le moteur n'est pas dans l'application.
- GEO-S-01 : un `.lock` qui est un lien crée sa cible extérieure. Le verrou n'est pas remplacé par un fichier neuf. Texte : `docs/evidence/resume-2027-20261011/S-CI-RESULTS.md` sur la branche Cursor.
- G46-MAP-01, G46-MAP-02 et G46-MAP-05 restent des mesures physiques non faites.
- R13 guidage et R26 corpus ne sont pas dans ce SHA.
- Anomalies ouvertes : GEO-S-01 sur ce SHA, localisation instrumentée, G46-MAP-01, G46-MAP-02, G46-MAP-05.

## Trois versions

- Dernière livrée : 0a588e9df14ab3cabaedb0c4d843ce137796f4f9
- Dernière auditée : 0a588e9df14ab3cabaedb0c4d843ce137796f4f9
- Intégrée : aucune

## Statut d'audit

BLOQUÉ

La validation dit « conforme sous réserve ». Le registre retient BLOQUÉ à cause de GEO-S-01 et de la localisation. Ce n'est pas PRÊT À INTÉGRER.

## Prochaine action

- Action : ne pas intégrer ce SHA. Le correctif du verrou est L-GK-08, non audité. La localisation rouge n'est pas rejouée.
- Responsable : Mistral Audit pour L-GK-08. Grok ne déclare pas la localisation fermée.

## Instruction d'intégration

Ne pas intégrer. Le statut du registre est Bloqué. Cursor ne retire pas GEO-S-01 et ne réécrit pas le verrou dans l'assemblage.

## Extrait éventuel

aucun extrait
