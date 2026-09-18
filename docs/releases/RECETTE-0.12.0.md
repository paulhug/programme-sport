# Vérification 0.12.0

**352 tests réussis** : 159 moteur, 47 connecteurs, 146 Android locaux. Aucun échec ni test ignoré. **Lint : 0 anomalie**. Les cinq tâches requises ont réussi en vérification stricte en 289,41 s. **17 contrôles sur l’APK réel réussis** : identité essai 2, version 0.12.0/code 18, minimum API 34, signature, permissions, composants, débogage, réseau et sauvegardes.

Les cinq tâches requises restent moteur JVM, connecteurs, Android local, assemblage preview et Lint. Le conditionnement vérifie l’empreinte exacte des sources testées et l’identité/signature de l’APK. Les scénarios journal/séance/Health sont exécutés sous Robolectric API 34/35/36 ; les autres tests Android utilisent API 36. Les données et captures des tests sont fictives.

| Contrôle | Risque vérifié |
| --- | --- |
| HealthSourcePriorityTest | Ordre indépendant, Samsung arrivant avant/après, apports uniques, poids exclu de la préférence, instants cardiaques, source exacte, faux libellés, corrections protégées, plusieurs Samsung, dates mises à jour |
| PreferredHealthAggregateTest | Union des chevauchements, complément dans les trous, zéro réel, inconnue, erreur/révocation, minuit et journées 23/25 h, plage Samsung manquante, fragments excessifs et valeurs invalides |
| HealthIntegrationTest | Une copie active avec faits bruts et révision de remplacement conservés ; relecture et export/restauration idempotents ; mise à jour, choix séparé, transaction rejetée pour choix contradictoires/statut fabriqué |
| HealthJourneyTest | Choix Samsung présélectionné, comparaison des origines, choix « donnée distincte » qui annule le retrait ; cas ambigus antérieurs toujours décochés ; API 34/35/36 |
| ObservationProgressJourneyTest | Six formes avec statistiques cohérentes, parts fondées sur les effectifs et non les sommes, filtre de source et cas à une part, toucher/legend/recréation, taux en % et valeurs brutes |
| Suites antérieures | Moteur, journal, migrations, calibrations, séances/timers/corrections, fiches et lexique, carte/boucles/200 km, GPX et entrées malformées |

## Recette physique restante

1. Sauvegarder JSON, installer par-dessus l’essai 2 sur Android 14 ou ultérieur sans désinstaller ; vérifier séances, mesures, matériel et parcours. Priorité au Galaxy S25+ Android 16.
2. Confirmer une séance déjà transmise par Samsung et Strava via Health Connect : une seule copie active après confirmation, aucune réapparition au prochain import. Contrôler un cas où l’autre source était arrivée en premier. Ne pas inventer une activité réelle pour ce test.
3. Lire le poids de la balance et des données sans copie Samsung ; vérifier leur conservation et leur provenance. Une donnée corrigée localement ou choisie distincte ne doit pas être retirée par une priorité Samsung.
4. Comparer pas et sommeil, notamment après minuit, pendant une journée en cours, avec et sans données Samsung. Contrôler la durée réelle de la lecture et les erreurs du fournisseur. La priorité ne change pas l’ordre global des applications dans les réglages Health Connect.
5. Vérifier le camembert, ses filtres, sa légende, un cas à une seule part et une période vide. Fermer puis revenir, tester thème sombre et grandes polices.
6. Révoquer une permission, reprendre l’aperçu, exporter puis vérifier/restaurer un journal. La connexion utilisateur est confirmée, mais ces nouveaux scénarios et le Keystore matériel ne sont pas attestés par les tests locaux.
7. Conserver les vérifications carte/GPX/boucles/200 km, reprise de séance après fermeture et usage hors ligne.

Aucune donnée Health Connect n’est envoyée aux services cartographiques. Les détails de sécurité restent dans `SECURITE-0.10.1.md` et `evidence/security-0.12.0/scope-review.json`.
