# Reprise — Studio et coach vocal 2027

Branche `codex/studio-coach-20261020`, [PR brouillon #146](https://github.com/paulhug/programme-sport/pull/146) vers #112. Socle : `3011d900face23e233b144ac6d8334563cd377b4`. Code du lot : **`5f1fcaf82cbd59798cafc23b2ab140909ee6717b`** ; vérifier le HEAD réel avant écriture. Aucun merge. [Reçu détaillé et historique des corrections](docs/evidence/studio-coach-20261020/RECEPTION.md).

## Capacité vérifiée

Le parcours Robolectric réussit : créer/enregistrer un modèle, fermer l’éditeur, recréer l’Activity, retrouver le modèle, modifier à six répétitions, lancer la séance, valider une série personnelle puis retrouver exactement le réalisé au bilan/journal. Le brouillon garde les champs partiels ; copie indépendante et contrôle de révision. La persistance est vérifiée après fermeture/réouverture de DB et restauration idempotente d’une sauvegarde. Modèle/brouillon dans le journal chiffré canonique ; aucun second système de séances.

Première tranche N4 renforcement/mobilité ; course guidée séparée. Crawl/vélo, classés « cardio » dans le pack, sont explicitement exclus pour conserver leurs confirmations ponctuelles. L’éditeur multisport complet reste ouvert.

N3 : activation volontaire d’une voix française installée et locale, prescriptions/repos, prochaine étape admissible, échéance monotone, arrêt des annonces périmées sur pause/correction/fin. Les règles pures passent ; voix audible sur appareil/veille restent à qualifier. Aucun microphone, aucune validation d’effort par la voix, nouvelle activation après mort du processus.

## Preuves exactes et réserves

- **`5f1fcaf8`, run39457612447** : compilation principale/tests hôtes et réception des corrections Studio/itinéraires réussies : 216 tests sans échec/erreur/ignoré (ciblés Studio/voix/runtime/fraîcheur + tout connectors) ; les sources/tests/workflows locaux correspondent par hash aux blobs publiés (2 022 fichiers).

- **`bbef6619`, run39452987223** : compilation principale/tests hôtes et ciblés Studio/voix réussis ; consolidé terminé avec trois échecs sur 3 746 tests. Attente de disponibilité d’un champ Studio, assertion obsolète sur l’ordre des sondes, et rejet des tronçons valides partiels par la barrière de publication du trajet complet. Corrections reçues sur `5f1fcaf8` ; le consolidé rouge reste conservé.
- **`2c49c900`, run39449064535** : recette native officielle `journal-order` réussie : cas seul **1/1**, puis classes précédentes et journal **17/17**, aucun échec/ignoré. SQLiteDatabaseLockedException non reproduite ; cause historique non démontrée, réserve globale conservée. Ne pas assimiler ce diagnostic à une qualification ART complète ni Galaxy.
- Local : contrôles CI/genres du journal et tests Python du banc réussis. Dépendances Gradle épinglées absentes du cache, aucun verdict Kotlin local.
- PHANTOM-02 conservée : reçu78, `d02e6d0b`, run39431832673. Ne pas refaire ce lot ni transférer ses résultats au nouveau code.

Outdoor #145 à `a13937fa891f9d94061b378480ed904d563dc994` : [pré-réception](docs/evidence/studio-coach-20261020/OUTDOOR-RECEPTION.md). Deux défauts statiques à corriger avant incorporation : suppression avant publication d’une version et empreinte d’altitude ignorant les points intermédiaires/coupures. Aucun fichier de sa branche modifié. Réutiliser `RunningRoute.id`, jamais les notes comme géométrie ; aucun second GPS/journal sportif.

## Prochaine action autonome

Le lot est publié et sa réception ciblée réussie. Ne pas relancer une suite complète pour ce reçu documentaire. Poursuivre N4 multisport, N7/N8 sur Studio/chronomètres/voix, N1 sur batteries/tests/liens transactionnels, N2 sur course/parcours/chronométrage admissibles. N5/N6/N9 restent chez GrokBot. Mandat adopté dans PROJECT-LAWS ; N10–N17 et F9 réservées à 2028.

Claude conserve esthétique et illustrations ; dernier relais L-CL-29 vérifié déjà reçu dans le socle. Aucun besoin de son retour pour les corrections fonctionnelles. Aucune APK utilisateur, signature, Release ni fusion Samsung/main autorisée. Samsung officiel, Gemma réelle, GPS/GPU, mode avion, voix physique et Galaxy restent séparés.
