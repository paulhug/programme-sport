# Sport 52–54 — contrat de raccord au journal produit

Candidat technique, sans interface Android raccordée dans ce lot. Source métier : laboratoire #22, `4244cb15b109b0a95ba6b8c057306daa0bf1ed32` (moteur `9e6cd3e251eca0aef041715dbb5a6edd2c38390e`). Contrats amont : `docs/contracts/SPORT52-CONTRIBUTION-MISTRAL.md`, `SPORT53-PLANNING-MISTRAL.md`, `SPORT54-BATTERIE-MISTRAL.md`, `SPORT-INTEGRATION-GUIDE.md`, dans ce dépôt laboratoire au SHA de réception.

## Persistance et compatibilité

Trois nouveaux types utilisent les tables d'événements et de têtes existantes, leurs transactions, leur chiffrement et leur sauvegarde ; aucune table, migration destructrice ou version DB ajoutée.

| Type | Identité | Donnée canonique |
|---|---|---|
| `sport_engagement` | `SportEngagement.id` | modèle du laboratoire, exceptions datées et fuseau compris |
| `assessment_battery` | `AssessmentBattery.id` | définition, ordre, repos, cibles et statut |
| `battery_result_link` | `batteryId:itemId` | identifiants de batterie, d'épreuve, de `TestResult` et date de tentative |

`Settings.timeZoneId` est optionnel, ajouté en fin de constructeur : anciennes sauvegardes lisibles, repli UTC explicite du moteur. Les champs produit existants, notamment les corrections et les provenances d'activité, restent présents. Les anciennes versions de l'application ne sont pas promises capables de lire les nouveaux types du journal.

## Opérations du dépôt

- `saveSportEngagement` : validation du fuseau, des jours locaux et exceptions ; réenregistrement identique sans nouvel événement. `changeSportEngagement` vérifie la version attendue avant modification pour refuser une édition périmée. Aucun de ces appels ne produit d'activité.
- `saveAssessmentBattery` : protocoles du pack existant uniquement, date de création et épreuves déjà liées conservées. Une batterie abandonnée ne se réactive pas. Une batterie incomplète ne se déclare pas terminée.
- `recordBatteryResult` : résultat standard canonique plus association, dans une transaction unique. Une tentative guidée doit déjà avoir été enregistrée par le mécanisme Benchmark existant (score et activité ensemble). Les anciens résultats sans tentative restent compatibles. Répéter la même association est idempotent ; un autre résultat pour une épreuve déjà liée est refusé ; une même mesure ne remplit pas deux épreuves d'une batterie.
- `setAssessmentBatteryStatus` : interruption `PARTIAL`, reprise `IN_PROGRESS`, abandon conservé ; pas de résultat créé pour terminer une batterie.
- La correction canonique existante se lit au prochain instantané. Changer le protocole d'une mesure associée est refusé. Les nouvelles entités Sport passent par leurs opérations dédiées, pas par `put` générique.
- Supprimer une batterie retire ses associations, conserve les mesures standard. Supprimer une mesure conserve une association explicitement manquante : aucun zéro ni échec. L'instantané expose `PARTIAL` si une batterie auparavant terminée a perdu un résultat, y compris après effacement par catégorie. Le statut historique conservé reste consultable dans les événements.
- La restauration valide les types et leurs références avant écriture ; une référence à un résultat inexistant est refusée, un résultat explicitement supprimé reste lisible. Les protections existantes contre résurrection et conflits d'identité sont conservées.

Les catégories d’effacement existantes sont étendues : les engagements disposent d’une catégorie annoncée ; les batteries et leurs associations appartiennent à « Tests et repères ». Les nouveaux types ne sont donc pas invisibles à l’inventaire ni oubliés lors d’un effacement sélectif.

## Lecture et contribution

`Repository.sportSnapshot(pack)` lit les têtes, tombstones compris, dans une transaction Room sous le verrou du dépôt. `SportJournalSnapshot` décode une vue immuable, construit l'`Input` produit et joint les associations aux résultats actuels. Sa révision inclut les tombstones. `resultsFor` ne stocke aucune copie de résultat ; `overview` délègue au `SportDirector` du laboratoire, qui délègue au Coach et aux moteurs existants. Le rapport détaillé de batterie reste `AssessmentBatteryEngine.build`.

La formule Sport 52 est portée dans `Engine.contribution` avec les filtres produit de provenance, validation et état conservés. Un effort rejeté avec temps écoulé et RPE documentés reçoit au plus une dose prudente de 0,25 ; sans informations, zéro contribution, sans en déduire une absence d'effort. Aucune admissibilité de performance n'est créée. Les séries de musculation gardent leur sémantique existante.

Fermeture de dépendances du Coach du laboratoire : `BrickPrograms`, `BikeReferences`, `LongDistanceCalibration`. Pour ce dernier, adaptation produit explicite : durée active admissible, activités terminées et vérifiées uniquement, fenêtre récente vide traitée sans `maxOf` sur liste vide. Les autres modèles métier sont portés sélectivement, pas par remplacement du `Model.kt` produit.

## Réception attendue

Voir `CHECKPOINT.md` pour les commandes et le niveau de preuve. Raccord AppModel/écrans, finition L-CL-25 et convergence Outdoor sont volontairement séparés jusqu'à la réception du lot #102. Ni nouveau Coach, ni calendrier indépendant, ni nouvelle chaîne d'enregistrement.
