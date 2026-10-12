# L-ML-08 — Progression longitudinale course

- Identifiant : L-ML-08
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 4/5 — course et endurance
- Fonctionnalité ou anomalie : frontière « objectif long » abaissée à 21 km et base de la sortie longue = plus longue sortie démontrée (la plus récente ne rabaisse jamais un fait plus long) ; simulations longitudinales prouvant que la préparation 15/21/30/42 km progresse sur plusieurs semaines.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : mistral/sport-hardening-2027
- SHA : 68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216
- PR : https://github.com/paulhug/programme-sport-lab/pull/6 (fiche en commentaire)
- Dépendances : L-ML-07 (`f6b78da`), aucun autre lot

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| engine-core/src/main/kotlin/com/programmesport/RunningPrograms.kt | frontière 21 km, base = plus longue démontrée, raison citant les deux faits datés |
| engine-core/src/test/kotlin/com/programmesport/LongitudinalRunningProgressionTest.kt | 8 simulations longitudinales |
| engine-core/src/test/kotlin/com/programmesport/LongRunProgressionTest.kt | frontière 21/15 km revue |
| docs/evidence/mistral-sport/PROGRESSION-LONGITUDINALE-COURSE.md | rapport : faits, corrections, preuves |
| HANDOFF.md | état de reprise |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `./gradlew :domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test --rerun-tasks` | oui | oui | 1 579 tests, 0 échec, 0 erreur (16 nouveaux/revus) |
| LongitudinalRunningProgressionTest | oui | oui | 8/8 |
| LongRunProgressionTest | oui | oui | 9/9 |

Niveau : JVM uniquement. Robolectric, instrumentation, émulateur, Galaxy : non exécutés (SDK Android absent de l'environnement auteur).

## Fonctionnalités

- Implémentées : sortie longue suivie dès 21 km (15 km garde le plafond 60 min) ; base = plus longue sortie facile démontrée sur 28 jours ; raison affiche les deux faits datés ; le moteur n'extrapole jamais (une prescription non réalisée ne compte jamais comme fait) ; interruption 2 semaines = reprise réduite, aucune dette ; semaine contrainte natation/club/musculation ne gonfle pas la course ; échéance ≤ 3 jours = allègement conservé ; cap dur 150 min.
- Absentes ou partielles : aucune interface (périmètre moteurs) ; validation Android/Galaxy.

## Limites

- Progression portée par les faits de l'athlète : le moteur suit le réalisé, il ne l'invente pas.
- Anomalies ouvertes : aucune connue sur ce lot.

## Trois versions

- Dernière livrée : 68316e9f1c147e9d95aaaf0fdf4f8a72c1b7f216
- Dernière auditée : aucune (L-ML-07 `f6b78da` attend aussi son verdict)
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : contre-vérification indépendante du SHA 68316e9 (commandes dans le rapport du lot).
- Responsable : Mistral Audit
