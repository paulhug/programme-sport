# L-GK-08 — GEO-S-01, verrou lien refusé

- Identifiant : L-GK-08
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : Un `.lock` qui est un lien n'est plus suivi et ne crée plus sa cible. Un verrou ordinaire garde le même fichier.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : L-GK-02 `bb26a071` est le parent. L-GK-01 `0a588e9d` reste le SHA bloqué d'origine. Ce commit ne qualifie pas les ancêtres.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/StoreLock.kt | Ouverture sans suivre un lien |
| osm-topology-lab/src/test/kotlin/com/programmesport/place/StoreLockSymlinkTest.kt | Cible extérieure absente, inode conservé |

Aucun fichier n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| StoreLockSymlinkTest | oui | oui, par Grok, le 12 octobre 2026 | 2/2, JVM |
| ArchiveAndLockQualifTest | oui | oui, par Grok, le même jour | 3/3, JVM. Le verrou entre processus bloque encore |
| Galaxy | non | non | non exécuté |
| Réaudit Mistral | non | non | non exécuté |

Niveau : JVM seulement. Pas de Robolectric nouveau. Pas d'instrumentation. Pas de Galaxy.

## Limites

- Livré, non audité. GEO-S-01 n'est pas close tant que Mistral Audit ne le dit pas sur ce SHA.
- Le correctif ne remplace pas le verrou à chaque appel.
- MA4-01 sur `bb26a071` et ce correctif sont deux commits distincts. L'audit du cycle 4 n'a vu ni l'un ni l'autre comme HEAD final : il a vu `31be421`.
- La campagne de localisation instrumentée rouge de L-GK-01 n'est pas rejouée.
- R13 et R26 ne sont pas commencés.

## Fonctionnalités

- Implémentées : un `.lock` lien est refusé. Un verrou ordinaire est rouvert, pas remplacé.
- Absentes ou partielles : pas de Galaxy. La localisation instrumentée de L-GK-01 n'est pas rejouée. MA4-02 n'est pas mesuré.

## Trois versions

- Dernière livrée : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Dernière auditée : 31be421d049dd0f527a3abfaf40bff9ddabfff41
- Intégrée : aucune

## Statut d'audit

non audité

L'ancêtre `31be421` est au registre CORRECTIONS DEMANDÉES. Ce SHA ne ferme pas GEO-S-01 tant que l'audit ne le nomme pas.

## Prochaine action

- Action : contrôler ce SHA. Ne pas le marquer PRÊT À INTÉGRER sur le compte rendu de Grok.
- Responsable : Mistral Audit.

## Instruction d'intégration

Ne pas intégrer. Attendre une phrase de Mistral Audit qui nomme `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`. Ne pas retirer GEO-S-01 du registre avant cette phrase.

## Extrait éventuel

aucun extrait
