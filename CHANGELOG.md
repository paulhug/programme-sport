# Changements

### Cycle méga-bêta — programmes conversationnels et mémoire parcourable (non livré)
- Proposition atomique de programme avec plusieurs nouveaux objectifs libres et rattachements explicitement nommés ; aucune cible inventée.
- Mise en pause de programme avec protection contre les confirmations périmées et conservation de ses objectifs.
- Refus des fusions ambiguës dans les déclarations Assistant et manuelles ; écriture entièrement annulée en cas de conflit.
- Recherche historique paginée et filtres date/distance visibles ; contexte local borné sans perdre les références situées en fin de phrase.
- SHA réellement testé archivé par le gate ; le commit déclencheur est extrait explicitement.

### Cycle méga-bêta — bibliothèque et compatibilité Android (non livré)
- 35 fiches documentaires consultables par thème, avec références, dates de revue, preuves et limites distinctes du moteur.
- Pack documentaire 1.1.0, mises à jour idempotentes et retour de version explicite.
- Projection de métadonnées compatible Android 14 sans JSON1 ; migration non destructive vers Room 18.


### Cycle méga-bêta — garde cloud durable et recherche datée (non livré)
- Le registre chiffré porte désormais les réservations de la passerelle ; redémarrage fermé et consentement Santé séparé.
- Recherche du journal par mois/date/jour relatif et vocabulaire des mesures, sans limite d’ancienneté.


### Cycle méga-bêta — mémoire consultable et lisibilité (non livré)
- Reprise des conversations précédentes et pagination des échanges conservés, sans suppression de l’historique.
- Résumés spécialisés repliables selon le niveau de détail ; informations Santé conservées intégralement.
- Barre supérieure adaptable et contrôle documentaire des contrastes du thème.


## 0.31.0 — programmes d’objectifs, Assistant et activité canonique

- Programmes d’objectifs génériques : plusieurs programmes actifs, dossier filtré, état, description, priorité et échéance communes, héritage et exceptions individuelles.
- Modification groupée de la priorité et de l’échéance avec conservation explicite des objectifs non sélectionnés.
- Assistant sportif hors ligne : extraction de plusieurs intentions, écran de confirmation et écriture dans les modèles canoniques existants.
- Activités prévues persistées sans crédit d’entraînement ; déclarations réalisées rapprochées des activités existantes avant création.
- Observations brutes séparées, déduplication multi-signaux, fusion champ par champ et conflits marqués `TO_REVIEW` sans moyenne arbitraire.
- Modification d’objectifs existants depuis l’Assistant avec résolution unique du nom ; intensité de douleur explicite conservée sans diagnostic.
- Arbitrage utilisateur des distances et durées contradictoires, conservation de la lignée brute et suppression cohérente des observations liées lors d’une suppression demandée.
- Tests dédiés aux programmes simultanés, héritage/surcharges, course multi-source, courses distinctes le même jour, enrichissement Assistant, activité prévue, conflits et absence de diagnostic inventé. Version Android **0.31.0/code41** ; gate complet et build signé réussis ; [APK publié](https://github.com/paulhug/programme-sport/releases/tag/v0.31.0-beta).

## 0.30.0 — Coach multi-objectifs et reprise fondée sur le réalisé

- Sélection persistante de plusieurs objectifs simultanés, notamment exercice + qualité (par exemple Tractions + Grip), sans suspendre ni fusionner leurs historiques.
- Périodisation continue par objectif et échéance, avec arbitrage explicable entre objectifs concurrents, sans semaines fixes ni dette de séance.
- Reprise après interruption calculée uniquement depuis les activités réellement pertinentes : paliers 70/80/90 %, retour normal après trois expositions confirmées et renouvellement des repères après une longue coupure.
- Charge anatomique récente et incertitude d'asymétrie explicites ; audit de complétude des prescriptions par objectif.
- Historique des objectifs et contributions multisports paginés ; sélecteurs accessibles, cibles tactiles de 48 dp et actions Coach adaptées à une main.
- Diagnostic réel de Health Connect, Samsung Health et Strava ; preuve SHA-256 du pack embarqué avec repli local sûr quand aucun pack distant signé n'est configuré.
- Version Android **0.30.0/code40**. Bêta personnelle uniquement, `release_go=false` ; les essais Galaxy/Health Connect réel/Doze/Keystore matériel/Play Protect restent à effectuer.

## Cycle après 0.29 — lot 3 validé, sans nouvelle bêta

- Arbitrage explicable entre objectifs sélectionnés : séance commune, ordre motivé ou alternance équilibrée.
- L'ordre repose uniquement sur la phase, la priorité déclarée et l'échéance connue ; aucun objectif n'est suspendu et aucune dette n'est créée.
- Affichage du motif d'arbitrage dans la trajectoire Coach.
- Validation GitHub réussie : 705 tests applicatifs, assemblage Debug, Lint Debug, audit d'historique et 26 tests Python.
- Version inchangée : 0.29.1/code39 interne ; dernière bêta utilisateur inchangée : 0.29.0/code38.

## Cycle après 0.29 — lot 1 interne, sans bêta

Correction de la sélection du Coach multisport : plusieurs objectifs actifs peuvent être suivis ensemble, y compris un objectif d'exercice et une qualité telle que traction + grip. La sélection persiste localement sans supprimer, suspendre ou fusionner les faits des objectifs écartés. Compatibilité des anciens journaux conservée sans migration Room. Tests moteur et parcours Compose ciblés réussis ; aucun nouvel APK, essai téléphone ou changement de version. Voir `docs/CYCLE-APRES-0.29.md`.

## Cycle après 0.29 — lot 2 interne, sans bêta

Première périodisation conditionnelle de la trajectoire : états indépendants par objectif selon l'échéance, classement spécifique à 8–21 jours, allègement à 4–7 jours et protection contre le travail difficile directement concurrent à 0–3 jours. Dates passées conservées pour réexamen sans réussite inventée. Affichage explicatif dans Coach, aucun calendrier hebdomadaire.

Validation groupée des lots 1–2 : 703 tests applicatifs réussis (317 moteur, 69 connecteurs, 317 Android/Robolectric), 26 tests Python, assemblage Debug local et Lint réussis en vérification Gradle stricte hors ligne ; zéro erreur et trois avertissements Lint historiques. Les deux intermittences UI étrangères au lot observées sous charge ont réussi ensemble à la reproduction ciblée, puis toute la suite Android a réussi en série. Aucun APK distribué, changement de version, bêta ou recette téléphone.

## 2026-09-18 — GitHub synchronisé

Dépôt privé `paulhug/programme-sport`, `main`, import non destructif des quatre commits et quatre tags locaux. Releases 0.28.0, 0.29.0 et checkpoint interne 0.29.1 créées avec APK originaux ; assets téléchargés et SHA-256 vérifiés. Audit complet de l'historique et 26 tests Python rejoués sur GitHub. Tag stable du workflow : `checkpoint-github-2026-09-18`. Aucun nouveau lot applicatif.

## 2026-09-18 — préparation de la source de vérité GitHub

Import séquentiel et assaini des checkpoints 0.28.0/code37, 0.29.0/code38 et 0.29.1/code39, avec tags distincts ; aucune archive originale écrasée. Signature externalisée vers quatre variables privées sans valeurs par défaut, APK originaux inchangés. Exclusion des secrets, binaires APK, pièces personnelles et sorties de fabrication. Documentation de reprise autonome et workflow Git simple, commits par lots, tags immuables, Releases, contrôles d'index/historique et hooks non destructifs. Export des sources protégé contre les chemins privés et les identifiants détectés.

Validation de cette préparation : 26 tests Python, configuration Gradle hors ligne en vérification stricte sans secrets de signature, audit des fichiers suivis et de l'historique. Les gates applicatifs historiques ne sont pas réexécutés ; aucune nouvelle bêta ni recette téléphone. L'état de synchronisation distante est indiqué dans HANDOFF.md. Arrêt avant le prochain lot fonctionnel.


## 0.29.1 — maintenance interne vérifiée

Reprise de la passation 0.29 contrôlée par empreintes. Mise à jour coordonnée Kotlin/Serialization/Compose et des composants de fabrication/Lint signalés ; inventaire résolu et gate OSV d’outillage ajouté, avec six tests adversariaux. Verrous et nouvelles empreintes examinés, gate strict entièrement rejoué : 696 tests applicatifs, 20 tests Python, 22 contrôles APK, lint sans erreur. Aucun avis retourné pour 124 coordonnées runtime et 134 d’outillage. Libellé de tri aligné sur son comportement actif puis priorité. Aucun changement métier, de schéma, de pack ou de signature ; aucune nouvelle bêta utilisateur. Détails et limites dans `docs/OUTILLAGE-REPRISE-2026-09-18.md`.

## 0.29.0 — dix lots cumulatifs, objectifs et Coach approfondis

Sources d’analyse sélectionnables, dossier et historique de chaque objectif, tableau de besoins avec contributions multisports, raisons d’abstention détaillées, propositions d’objectifs depuis une phrase hors ligne avec confirmation atomique, préférence de séance/qualité limitée dans le temps, budget de séances complètes, recherche/filtrage/tri des objectifs, explications des changements depuis une décision et calculs hors du fil d’interface. Actualisation immédiate de l’horloge après modification du journal ; résultats asynchrones obsolètes écartés. Le checkpoint0.28/code37 est préservé et sa reproduction exacte est documentée séparément. Détails et limites dans docs/CYCLE-0.29.md ; résultats de validation dans BILAN.md.

## 0.28.0 — Coach multisport et audit regroupés

Trajectoire commune conditionnelle, priorités distinctes de l’intensité, objectifs par exercice et amélioration générale, refus sans dette, contexte sans matériel, analyses comparables et projections conditionnelles. Les anciens objectifs, journaux et prescriptions restent conservés. Intègre les sept familles de correctifs de sécurité/fiabilité de0.27.1 et le durcissement du mot de passe. Régression d’accès corrigée par une grille compacte ; parcours et sauvegardes contrôlés. Résultats définitifs dans BILAN.md ; limites dans LOT-0.28.0.md. Sept avis d’outillage restent ouverts.

## 0.27.1 — revue sécurité et bugs, checkpoint interne

Sept familles corrigées : fraîcheur des tests, durée totale de course, références complètes sans charge, restriction de zone inconnue, validation de sauvegarde, export GPX volumineux et dates impossibles. Nettoyage du mot de passe temporaire renforcé. Audit étendu aux outils : sept coordonnées avec avis connus, hors APK, à traiter. Aucun changement du schéma Room, du format chiffré ou de la signature. Voir docs/AUDIT-SECURITE-0.27.1.md.

# Historique des incréments

## 0.27.0 — six lots groupés après retour utilisateur

Dates JJ/MM/AAAA strictes, création directe des huit objectifs, distances libres, pause/réactivation/suppression, navigation directe et séance active visible, échéance et allègement proche, diagnostic Play Protect explicite. Tests métier et parcours API 34/36 ; résultats finaux dans BILAN.md. L’analyse Google inachevée reste à recetter physiquement.


## 0.26.0 — bêta groupée

Programme de course adaptatif accessible depuis Aujourd’hui, la recherche et Course et tests. Propositions optionnelles d’endurance, de soutien appuis/mollets/tronc/mobilité et de travail spécifique pour Cooper, Luc Léger et 5/10/15/21/30/42 km. Les doses utilisent l’allure facile, les activités tolérées et les tests standardisés réellement enregistrés ; une cible future ne fabrique jamais d’allure actuelle. Repos, refus et séance manquée ne créent aucune dette. La carte corporelle détaillée 0.24 et les objectifs 0.25 sont inclus dans cette bêta.

## 0.25.0 — lot interne

Objectifs dédiés aux huit épreuves de course : chronos longs, distance Cooper et palier/navette Luc Léger. Résultats standardisés datés, meilleur aux mêmes conditions et écart descriptif ; aucune conversion entre distances, création de performance ou complétion automatique. Modification et restauration conservent l’identité des objectifs. Les programmes adaptatifs restent à construire. Bêta utilisateur 0.23, lots 0.24/0.25 regroupés en interne avec sauvegardes distinctes.


## 0.24.0 — lot interne

Carte corporelle : onze zones détaillées, dont cuisses et adducteurs, couche dédiée avant/arrière et conservation du côté. Restrictions propagées aux étapes, tests, progression et séance en cours sans reclasser les anciens signalements. 615 tests applicatifs réussis, 14 tests d’outils, 22 contrôles APK, lint sans erreur. Retour positif Play Protect et Cooper consigné pour la bêta utilisateur 0.23. Aucun APK envoyé.


## 0.23.0 — accès et ergonomie après retour téléphone

- Accès directs Course et tests, Carte corporelle et Matériel et charges ; recherche globale sans accents et filtre des tests ; carte corporelle aussi accessible dans Profil.
- Minimum/maximum pour haltères et autres charges numériques, avec mode liste préservé et unités/tare vérifiées. Aucun palier inventé ni modification des anciennes performances.
- Une recherche course dans le compositeur n’affiche plus Squat ; elle ouvre les tests guidés dédiés. Les programmes progressifs par cible restent à réaliser.
- Recherche IGN de stades/salles autour du départ, sans nom connu ; résultats partiels conservés sur erreur et réessai. Correction des noms/communes IGN renvoyés sous forme de listes et du paramètre autocomplete.
- Palette claire/sombre harmonisée. Version 0.23.0/code 31 ; Room 16, pack 1.6.0, signature et chiffrement conservés. Validation dans `docs/BILAN.md`.
- Retour physique 0.22 consigné : sauvegarde/restauration, verrou et protection des captures fonctionnels selon l’utilisateur ; analyse Play Protect incomplète, aucun verdict.

## 0.22.0 — bêta groupée

- Ajout d’une vue de progression dédiée à la course et à la marche chargée : dernière activité, volume par période, meilleur repère historique/récent et tendance récente.
- Les comparaisons restent descriptives et exigent une distance comparable (±5 %), un contexte identique et, pour le ruck, la même charge portée connue. Une donnée manquante entraîne une abstention explicite, jamais une estimation.
- Dix tests métier et les parcours course/ruck sur API 34/36 passent dans la suite complète de 592 tests applicatifs. Un parcours de remise à zéro attend désormais l’expiration de la notification qui recouvrait son bouton, sans supprimer les assertions fonctionnelles.
- Banc Gradle/Java/Android restauré avec empreintes épinglées, script reproductible et cinq tests dédiés. Application 0.22.0/code 30 ; Room 16 et pack 1.6.0 conservés. La recette groupée inclut les lots 0.16 à 0.22 ; preuves et limites dans `docs/BILAN.md`.

## 0.21.0 — sauvegardes et journal chiffrés

Sauvegarde portable `.psbackup` authentifiée par AES-256-GCM avec dérivation PBKDF2-HMAC-SHA256, aperçu et confirmation avant restauration. Journal Room chiffré par SQLCipher 4.19.0 avec clé aléatoire enveloppée par Android Keystore ; migration comparée, synchronisée et non destructive. CSV et GPX restent des exports volontairement lisibles ; anciens JSON importables.

La validation Android initiale a révélé que le candidat SQLCipher ne pouvait pas être créé depuis une connexion source ouverte sans droit de création. Le fichier candidat privé est désormais créé explicitement avant `ATTACH`, sans permettre la recréation silencieuse de la source. La fixture WAL impose le mode WAL et interroge son `PRAGMA` par `query` pour Android 15. Résultat final : 11/11 scénarios natifs séparés et 11/11 groupés réussis, puis 578 tests applicatifs, 9 tests des gardes de sécurité, 22 contrôles APK et lint sans erreur. Aucun APK envoyé ; recette Galaxy et Play Protect encore ouverts.

## 0.20.1 — audit interne

Contrôles de consentement à chaque étape des lectures santé manuelles, validation des dépendances à la restauration, projections bornées, remise à zéro des aperçus/formulaires/caches, délais des tuiles, caches limités et préparation audio sur le même fil Android. Exports en clair explicités. Voir `docs/AUDIT-BUGS-SECURITE-0.20.1.md`. Aucun APK envoyé pour ce lot.

## 0.20.0 — lot interne

Distances de course 5, 10, 15, 21, 30 et 42 km, saisie h:mm:ss et restauration des distances longues. Luc Léger 20 m avec cadence PCM locale identifiée, préparation directionnelle, palier/navette séparés, FC maximale facultative et conservation atomique des interruptions audio, y compris après saisie. Les comparaisons et l’unique activité liée restent cohérentes. Migration15→16 sans réécriture de l’historique ; ajout groupé aux lots0.16–0.19. Les règles exactes et limites sont dans `docs/LOT-0.20.0.md`.

## 0.19.0 — lot interne

Tests Cooper et 5 km guidés, préparation chiffrée issue d’un repère récent, conditions de course, saisie du résultat et de la fréquence cardiaque facultative, correction et restauration sans activité dupliquée. Comparaison des temps minimaux de 5 km à conditions comparables. Sons facultatifs au premier plan, arrêt sur perte de priorité audio et absence de rattrapage des signaux manqués. Migration Room 14→15 et lecture des anciens tests sans fabriquer de champs course. Bilan et preuves dans `docs/BILAN.md` et `docs/RECETTE.md`. Ajouts regroupés avec les lots 0.16–0.18 pour une future bêta commune.

## 0.10.0

Suivi Health Connect au premier plan, curseurs séparés et aperçu persistant chiffré, reprise paginée, expiration explicite, suppressions source à confirmer, préservation des corrections et activités liées. Migration Room 8→9. Sauvegardes du journal excluant les curseurs ; restauration/effacement invalidant les aperçus antérieurs. Correction du risque de perte d’une mesure arrivée pendant la lecture initiale. 245 tests, Lint sans anomalie ; recette physique encore ouverte.

Deux points de reprise ont été enregistrés pendant ce développement. La livraison vérifiée et ses preuves sont conservées séparément du point de travail non validé.

Les bilans historiques et les corrections cumulatives sont dans `docs/releases`, `docs/COUVERTURE.md` et les ADR de `docs/ARCHITECTURE.md`. Aucun ancien engagement du cahier des charges n’est annulé.

## Cycle méga-bêta — développement, non livré

- Composition multi-objectifs en brouillon, ordre et exceptions ; contrôle des modifications concurrentes.
- Intensité de douleur facultative et localisation normalisée sans inventer les données absentes.
- Mémoire historique indexée, propositions d’assistant local, références canoniques, navigation et confirmations applicatives.
- Runtime local à poids vérifiés ; comparaisons synthétiques CPU archivées, validation téléphone non revendiquée.
- Niveaux de détail Simple/Avancé/Expert et palette multicolore.
- Pack documentaire hors ligne, métadonnées de sources, recherche, vérification de mises à jour signées et retour à la version précédente ; aucun canal distant configuré.

Aucune petite bêta publiée. Ces éléments restent soumis au gate du cycle et ne constituent pas à eux seuls la cible ~90 %.

### Cycle long — sécurité des actions et continuité conversationnelle

- Confirmation Android indépendante pour les exports et remplacements de journal ; preuve éphémère, callback unique et retour au premier plan obligatoire.
- Recherche des échanges par conversation, sans perdre une discussion après de nombreux échanges ailleurs ; reçu de confirmation et analyse recalculée depuis le journal.
- Mode de secours : négations et conditions de douleur ne créent pas un signalement positif.
- Quatre benchmarks CPU v2 archivés ; aucune performance téléphone déduite, aucune petite bêta publiée.

- Registre cloud privé chiffré et atomique : plafond nul par défaut, réservations maximales durables, coût inconnu conservé à travers redémarrages et changement de mois, corruption bloquante. Réglages 0/5/10/personnalisé disponibles, sans fournisseur ni émission cloud.
- Conversation courante retrouvée après fermeture de l’écran ; nouveau fil explicite, historique conservé.

- Vues spécialisées de l’Assistant reliées aux calculs canoniques de récupération, progression et mobilité ; références traçables en mode Expert. Navigation directe pour une demande d’ouverture seule.
- Objectifs libres et mesures corporelles via outils typés ; refus des unités incompatibles et des faits datés dans le futur ; protection des objectifs modifiés depuis l’aperçu.
- Parcours de composition multi-objectifs avec restauration du brouillon et contrôle de la validation fixe sur API 34/36 ajouté.

- Tableau de bord allégé : traces denses, observations brutes et discussions ne transitent plus dans son flux ; compteur brut séparé, parcours paginés par métadonnées et chargement du tracé sélectionné.
- Export GPX soumis à la même confirmation Android indépendante que les exports du journal.
