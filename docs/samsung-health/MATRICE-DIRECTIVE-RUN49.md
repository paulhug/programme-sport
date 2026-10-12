# Matrice unique de la directive Run49

## État actif après retour physique Run50

Le propriétaire a testé Run50 sur Galaxy : crash possible lors de la consultation volumineuse
et dates de nombreuses activités incohérentes. Point tactile et pause/reprise fonctionnent.
Ces constats priment sur les gates historiques ci-dessous. Le mandat Run51 lève le gel Assistant
pour les seules fonctions santé locales et objets enregistrés. Voir DIRECTIVE-RUN51,
CONSOLIDATION-RUN51, la recette RECETTE-RUN51 et HANDOFF pour le gate/livraison courant.

| Sections actualisées | Implantation Run51 | Limites maintenues |
| --- | --- | --- |
| 7–10, 13, 23 | Index SQLCipher compact, fenêtres jusqu’à 15 min, détail à la demande, audit source/import/update ; trois ans Samsung/HC synthétiques et sonde 256 Mio | Cause exacte du crash et des dates privées non prouvée sans observation Galaxy ; aucune date devinée |
| 13, 16, 24 | Assistant santé via requêtes locales typées, calculs déterministes, provenance, accès désactivable ; reçus ouvrant les objets et hub Programmes | Pas de base brute au modèle, pas d’export santé implicite, comparaisons incomplètes nommées |
| 16–17 | Santé locale multi-sources, Outdoor séparé de l’entraînement, liens vers sources et Assistant, destinations enregistrées conservées | Pas de grande refonte graphique ni de sept onglets imposés |
| 18–19 | Étapes ordonnées/ouvertes/circuit/aller-retour, glisser-déposer et boutons, recherche IGN autour d’une zone, contrôle des branches/retracements et attributs BRouter | Graphe fournisseur réutilisé, pas de connexion inventée ni d’évitement de tout obstacle garanti |
| 20, 22–23 | Zone WFS IGN légale route+marge, chiffrée, publication atomique, lecture par viewport et détails ; extraction réelle Ceillac et réouverture logicielle sans réseau | Pas de routage/recalcul local, relief ombré, grille altimétrique ou GPS live ajouté ; recette mode avion/Keystore matérielle ouverte |
| 24–29 | Gate transversal et un seul APK substantiel prévu | Les preuves logicielles ne valent pas recette physique ; état exact dans HANDOFF |

## Historique du lot Run50

État du lot livré dans l’unique **APK Run50**, source `1e0c66c`, version 0.43.0 / 53.
Les tableaux historiques de couverture restent une référence de l’existant, pas des pourcentages
de conformité. Cette matrice suit les 29 sections de la directive conservée. Les preuves locales
citées sont synthétiques. « Raccordé » signifie accessible dans l’application, pas validé sur Galaxy.

Le gate local de consolidation est désormais réussi : **1 679 tests Kotlin/JVM/Robolectric**,
154 tests Python, 12 contrôles statiques et Lint Preview. Détail et périmètre réel dans
[GATE-FINAL-RUN50](GATE-FINAL-RUN50.md). **CI signée réussie : 1 366 tests sélectionnés**,
audit APK 22/22, signature/source et 21 composants réels revérifiés sur les octets récupérés.
À la livraison, aucun essai Galaxy Run50 n’était revendiqué. Le retour physique reçu ensuite
est consigné dans la section active ci-dessus. Manifeste historique dans HANDOFF.

| § / priorité | Besoin et implantation réelle | Accès / raccordement | Preuves et état | Manque / prochaine étape |
| --- | --- | --- | --- | --- |
| 1–2 / P0 | Reprise GitHub et directive conservée ; branche autorisée ; P0 avant P1 | PROJECT-LAWS, HANDOFF, DECISIONS ; aucune copie de l’Assistant | Base et concurrence vérifiées ; checkpoints cohérents ; gate et APK unique terminés | Recette physique du lot livré |
| 3–4 / P0 | Diagnostic avant append : première tâche persistée, méthode/fenêtre, requêtes/réponses/pages, étapes et codes fermés | Panneau de reprise Samsung et détails locaux protégés | SamsungTaskFailureTest, SamsungReadDiagnosticsTest, contre-épreuves REGRESSION-RUN49 | La cause exacte de la tentative privée Galaxy reste à lire au prochain essai ; ne pas confondre causes reproduites et preuve physique |
| 5 / P0 | Résultats par tâche, poursuite indépendante, arrêt stockage/global, partition atomique, reprise sélective, pas de faux complet | SamsungDataImport / HealthDataStore ; HC séparé | SamsungTaskIsolationTest, SamsungPendingImportTest, HealthConnectPendingImportTest, transactions/chunks | Essai Samsung réel et révocation Galaxy ; aucune purge de HC |
| 6 / P1 | Centre commun, bilan durable par canal, erreur/reprise avant réglages, identité de recette | SyncHubScreen → HealthArchiveOverview → chaque source | HealthArchiveOverviewTest, HealthPendingImportPanel, diagnostic natif 130 % | Autorisations actuelles dans chaque source ; pas d’exhaustivité déduite du bilan ; vérifier retour inter-apps Galaxy |
| 7 / P1 | Raw immuable, provenance, conversions déterministes, dates/offsets, dérivations versionnées | HealthEpisodes / TrustedHealthDisplay / vues source | TrustedHealthDisplayTest, SamsungMappingTest, tests horaires et unités existants | Formats/unités non interprétés restent bruts et explicites |
| 8 / P1 | Moteur unique d’identité et de choix métrique ; pas de priorité universelle de marque | EventIdentityResolver / EventMetricResolver → fiches communes | EventIdentityTest / EventReconstructionTest : Garmin, tapis, copies, voisins, ponts, segments | Pas de SDK Garmin/Strava/Technogym ajouté ; l’identité sans identifiant commun reste prudente |
| 9 / P1 | Identité, métrique, type personnel et exclusion de point durables, réversibles, sauvegardés, respectés après révision/reconstruction | Fiche → Mes corrections → confirmation / retour automatique | HealthCorrectionsTest, HealthCorrectionStoreTest, HealthCorrectionJourneyTest, restauration | Valeur personnelle remplaçante non proposée ; pas de généralisation implicite à un appareil ; résumés fournisseur préservés |
| 10 / P1 | Résumé, graphiques alignés, point exact, tableaux triables/paginés, provenance, filtres date/activité | Même fiche depuis Samsung et HC ; analyses santé | HealthEpisodeInspectionTest, HealthAnalysisViews ; originaux conservés | Vues enregistrées/favoris, choix libre de colonnes et exports sélectionnés restent hors de ce noyau ; pas de bouton fictif |
| 11 / P1 | Nuit traversant minuit, phases/durées/couverture, activité et mesures sans contexte ; mesures manuelles existantes | Fiches sommeil/activité, journée, Mesures/Boditrax | HealthEpisodesTest, HealthReasoningTest, parcours mesures existants | Champs non exposés non promis ; photos/vision non validées automatiquement |
| 12 / P2 | Contexte actif, plan séparé du réalisé, annotations d’interruption et données tardives | Séance → Chronologie / Noter une interruption ; EpisodeProgrammeContext | ActivityTimeline et SessionHealthContext, suites existantes | Pas d’inférence d’exercice/répétitions par FC ; édition rétroactive étendue à faire sur commandes auditées |
| 13 / P1 | Analyses descriptives explicables, trous et comparabilité, pas de causalité ni adaptation auto | HealthAnalysisViews / MeasurementComparability | HealthReasoningTest, tests couverture et valeurs manquantes | Analyses longitudinales supplémentaires seulement avec méthode définie, pas de score médical |
| 14 / P2 | Coach multisport existant, plusieurs objectifs et horizon glissant, pas de dette hebdomadaire | Coach / objectifs / programmes ; moteurs existants réutilisés | CoachCycleJourneyTest / IntegrationTest, CoachPreferences/Periodization/Recovery | Validation physique des parcours préservés ; aucun calendrier externe ajouté |
| 15 / P2 | Édition live, remplacement, ordre, charges, pause, partiel, matériel et comparabilité existants | LiveScreen / LiveSessionEditor / Exercices → Matériel | LiveEditJourneyTest, LiveEditIntegrationTest, SessionReducer et prescriptions | Verrouillage/audio/musique nécessitent appareil ; aucune prescription SYNTHETIC activée |
| 16 / fondation | Organisation cible et fiches de référence partagées, destination stable des sauvegardes | UX-ET-OUTDOOR-RUN50 ; MainActivity SyncPage.HEALTH_BACKUP | NavigationRoutesTest et parcours gestion des données | Pas de refonte à sept onglets ; vérifier restauration des références sûres |
| 17 / fondation | Réutilisation Page/Panel/Metric/typographie/espacements, états textuels, provenance progressive | Centre et fiches, rendus natifs synthétiques | Références officielles Apple/Samsung étudiées ; captures 360×640 / 130 % | Soleil, lecteur d’écran complet et clavier physique distincts des captures locales |
| 18 / P2 | Audit couches IGN/OSM/Topo25, profils/variantes/GPX ; profil inspectable ajouté | Carte et parcours → relief ; parcours enregistrés | RouteProfileInspectionTest, RouteServiceTest, GPX/RouteMath existants | Éditeur général de points de passage et collections non livrés ; Topo25 reste lien externe |
| 19 / fondation | Topologie/accessibilité/exclusions : limite du service explicitée, critères de tests décidés | Dossier UX-ET-OUTDOOR-RUN50 | Inspection du connecteur actuel ; aucun évitement fictif annoncé | Implémenter contraintes sur arêtes et rejeu des cas cimetière/portails/ponts avant badge d’évitement |
| 20 / fondation | Cinq capacités hors ligne distinguées ; fournisseurs/licences et roadmap étudiés | Panneau « Que reste-t-il disponible sans réseau ? » | RouteProfileInspectionTest ; politiques officielles OSMF, offre IGN, moteur BRouter | Pas de paquet de fond, GPS live, guidage/recalcul hors ligne, SOS, météo/avalanche automatique |
| 21 / P1 | Archive santé portable authentifiée, inventaire, vérification, ajout transactionnel, priorités locales | Gestion des données et deux sources ; deux fichiers complémentaires journal/santé | PortableHealthBackupTest, HealthPortableStoreTest, HealthBackupVolumeTest, UI | SAF/biométrie Galaxy à exercer ; clés/permissions/auto-sync/bilans techniques exclus explicitement |
| 22 / P0–P1 | SQLCipher sans repli clair, secret éphémère, fichiers de travail chiffrés, messages bornés, restauration rollback | Modèle de menace et frontières de stockage existantes | Tests transactions, crypto, import hostile, auth UI ; index contrôlé ; APK signé audit 22/22 | SQLCipher/Keystore/WAL matériel et trafic réel restent à observer ; audit statique distinct |
| 23 / P1 | Historique volumineux, fenêtres, streaming borné, calcul/tri hors UI, état durable indépendant de l’écran | Store/imports/workspace/sauvegarde | 20 000 records sur 4,56 ans et heap échantillonné ; navigation/recréation existantes | Pas d’extrapolation JVM SQLite vers SQLCipher Galaxy ; budgets batterie physiques ouverts |
| 24 / P0–P2 | Repro → correction → contre-épreuve ; balayage transversal de l’existant | Suites de parcours, security gates et tests Python | Gate local 1 679 tests et Lint ; CI 1 366 tests sélectionnés et audit APK réussis | Recette matérielle ; Assistant seulement non-régression |
| 25 / suivi | Cette matrice et preuves compactes remplacent tout pourcentage global | HANDOFF / COUVERTURE pointent ici | Chaque section a implantation et manque explicites | Mettre à jour les statuts après gate et recette, sans transformer test synthétique en preuve réelle |
| 26–27 / exécution | Travail autonome, commits cohérents, pas de merge général ni force-push, CI regroupée | Branche Samsung autorisée | Un seul dispatch signé final ; signature/secrets historiques inchangés ; pointeur SDK neutralisé et runner nettoyé | Pas de rebuild pour la passation documentaire |
| 28–29 / livraison | Noyau substantiel : import, consultation/corrections, continuité, navigation et sécurité | APK Preview historique, identité source/run embarquée | Construit/signé, récupéré, audits SHA/certificat/package/source/composants réussis ; manifeste HANDOFF | Recette humaine courte Run50 ; aucun succès Galaxy annoncé |

Documents de détail : REGRESSION-RUN49, CORRECTIONS-ET-CONSULTATION-RUN50,
SAUVEGARDE-PORTABLE-RUN50, UX-ET-OUTDOOR-RUN50 et THREAT-MODEL.
