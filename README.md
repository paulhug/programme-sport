> Reprise du 18 septembre : checkpoint interne 0.29.1/code39 vérifié ; dernière bêta utilisateur reconnue 0.29.0/code38. Lire `HANDOFF.md` et `docs/OUTILLAGE-REPRISE-2026-09-18.md` pour l’état actuel. Le gate inclut désormais `:toolingInventory` et deux rapports OSV distincts, runtime et outillage.

# Programme Sport — reprise après la bêta 0.29.0

**Reprise : commencer par [HANDOFF.md](HANDOFF.md), [le bilan](docs/BILAN.md) et [le lot d’outillage](docs/OUTILLAGE-REPRISE-2026-09-18.md).** Dernière bêta reconnue : 0.29.0/code38 ; checkpoint interne 0.29.1/code39 vérifié. Moteur 0.29.0, Room16, pack1.6.0 et certificat essai2 conservés. Les sections suivantes décrivent les lots historiques acquis. Les résultats actuels et les validations physiques encore ouvertes sont dans le HANDOFF.

## Coach multisport en 0.28

**Aujourd’hui → Coach multisport** donne accès à la trajectoire actuelle, à tous les objectifs et à l’analyse des progrès. Les séances compatibles servent une trajectoire commune, avec cinq étapes conditionnelles lorsque suffisamment d’options existent. Les priorités HAUTE/MOYENNE/FAIBLE restent distinctes de l’intensité ; le refus ne crée aucune dette. Les objectifs par exercice précisent mesure, charge, côté, fenêtre chronométrée, priorité et échéance. Les courbes et projections utilisent les résultats comparables effectivement enregistrés.

Voir [les lots et leurs limites](docs/LOT-0.28.0.md), [les trois parcours de recette](docs/RECETTE-BETA-0.28.md) et [le complément intégral](docs/specification/Directives-complementaires-Coach-multisport.md). Aucun nouveau journal ni calendrier hebdomadaire imposé ; aucune déclaration de V1 complète.

## Programme de course adaptatif en 0.26

**Aujourd’hui → Programme de course adaptatif** propose les prochaines séances compatibles avec un objectif Cooper, Luc Léger, 5/10/15/21/30/42 km. L’endurance utilise l’allure facile déclarée et la dernière durée facile réellement tolérée ; le travail spécifique exige un résultat standardisé de la même épreuve. Appuis, mollets, tronc et mobilité sont proposés séparément. Aucun calendrier ne se termine, aucun repos ne crée de dette et aucune cible future ne devient une performance actuelle. Voir [lot 0.26](docs/LOT-0.26.0.md).

**Course et tests → Mes objectifs de course** conserve les huit saisies dédiées du lot 0.25. La carte corporelle du lot 0.24 distingue notamment cuisses, adducteurs, ischio-jambiers et côtés ; une restriction pertinente bloque les propositions de course.

## Carte corporelle détaillée en 0.24

Onze localisations supplémentaires, dont cuisses/quadriceps, adducteurs et ischio-jambiers, se choisissent sur une couche détaillée avant/arrière. Les côtés et anciens signalements sont conservés. Les restrictions utilisent les zones larges du catalogue avec une explication ; elles ne constituent pas un diagnostic. Voir [lot 0.24](docs/LOT-0.24.0.md).

Protection du journal et des sauvegardes, à la suite de l’audit du 17 septembre 2026 : conception dans `docs/SECURITE-0.21.0.md`, résultats et limites dans `docs/BILAN.md`. Les preuves exécutées sont conservées dans `docs/evidence/`.

Application native Kotlin / Jetpack Compose, avec moteur déterministe et journal Room local. Ce dépôt constitue un **incrément de développement** du cahier des charges 1.9.1. Il ne constitue pas une certification de conformité de l’ensemble de la V1. Les fonctions non livrées et les preuves disponibles sont séparées dans `docs/RECETTE.md` et `docs/COUVERTURE.md`.

La 0.22.0 est installée sur Android 16 selon le diagnostic transmis. L’utilisateur y confirme sauvegarde/restauration chiffrées, verrouillage/déverrouillage et protection des captures avec verrou activé. L’analyse Play Protect était alors incomplète ; le retour après 0.23 la confirme réussie. Retour exact dans [RETOUR-BETA-0.22-2026-09-17.md](docs/RETOUR-BETA-0.22-2026-09-17.md).

## Accès et charges en 0.23

Accès rapides après la séance du jour : **Programme de course adaptatif**, **Course et tests**, **Carte corporelle**, **Matériel et charges**. **Rechercher** retrouve les fonctions par mots usuels. Les huit tests de course sont directement recherchables ; les objectifs correspondants alimentent les propositions adaptatives. La carte corporelle avant/arrière affiche les signalements déclarés, sans calcul de fatigue musculaire.

Haltères et autres charges numériques proposent **Minimum et maximum** ou **Liste de charges précises**. Exemple : deux champs 2 et 50 autorisent une charge saisie entre ces bornes ; une liste `2 ; 50` reste deux charges seulement. Les unités et la tare sont conservées, sans palier inventé.

En mode Luc Léger ou fractionné sur la carte, **Trouver des terrains autour du départ** cherche des stades et salles sans connaître leur nom. L’IGN peut renvoyer les noms sous forme de listes : le décodage est corrigé. Les terrains proposés restent à vérifier sur place. Détails : [lot 0.23](docs/LOT-0.23.0.md).

## Course et marche chargée en 0.22

**Progrès → Course / ruck** : dernière activité réelle, volume par période, repères historiques/récents comparables et tendance descriptive. Distance, durée, charge portée et RPE inconnus ne sont jamais inventés. Le ruck exige la même charge connue ; les comparaisons exigent le même contexte et une distance à ±5 %. Détails : [lot 0.22](docs/LOT-0.22.0.md).

Le banc de compilation a été restauré avec des versions et empreintes épinglées. La procédure reproductible est dans [RESTAURATION-BANC-0.22.md](docs/RESTAURATION-BANC-0.22.md) ; il n’est plus nécessaire de dépendre de l’ancien espace temporaire.

## Sauvegardes protégées et base chiffrée en 0.21

Les nouvelles sauvegardes complètes utilisent un fichier `.psbackup` chiffré avec un mot de passe choisi et confirmé. Le journal ne change qu’après déchiffrement, vérification et confirmation de restauration. Les anciens fichiers JSON restent importables. Le CSV destiné au tableur garde une action distincte, un avertissement et une confirmation : il reste en clair.

Room conserve le schéma 16 et passe à SQLCipher, avec une clé aléatoire enveloppée par Android Keystore. La migration crée un candidat privé, copie et vérifie l’ancien journal avant son nettoyage. Une clé inaccessible ou une base corrompue ne déclenche aucune réinitialisation automatique. Les 11 scénarios natifs réussissent séparément puis ensemble sur Android 15/API 35 ; les limites et essais restant sur téléphone sont détaillés dans `docs/BILAN.md` et `docs/SECURITE-0.21.0.md`. Aucun petit APK n’est envoyé pour ce lot.

## Distances longues et Luc Léger en 0.20

Course : 5, 10, 15, 21, 30 et 42 km exacts, références récentes propres à la distance, saisie du temps en h:mm:ss et restauration des résultats longs. Le Luc Léger 20 m ajoute une cadence WAV locale versionnée, une préparation avec changements de direction et la saisie palier/navette/FC maximale. L’audio interrompu ne peut produire un faux record standardisé, même avec un signalement tardif ; score et activité restent uniques. Pack1.6 : 15 protocoles dont14guidés. Voir `docs/LOT-0.20.0.md` et `docs/RECETTE-GROUPEE-0.20.md`.

## Cooper, 5 km et repères sonores en 0.19

Deux parcours de course rejoignent les six tests guidés : repère d’allure issu d’une course récente, conditions du parcours, préparation détaillée, résultat réellement saisi et correction traçable. Les 5 000 mètres ne sont jamais déduits du seul chronomètre. Les essais interrompus et les conditions non confirmées restent des relevés libres ; les comparaisons séparent notamment tapis et extérieur. Le pack 1.5 contient 201 exercices et neuf protocoles, dont huit guidés.

Les sons sont facultatifs et produits localement : chaque minute au Cooper, toutes les cinq minutes sur 5 km et aux échéances des tests de musculation plafonnés. Ils nécessitent l’écran du test au premier plan et ne rejouent pas les repères manqués. Ils ne constituent pas une bande officielle de navette. Voir `docs/LOT-0.19.0.md`, `docs/RECETTE.md` et `docs/RECETTE-GROUPEE-0.19.md`.

## Tests physiques guidés en 0.18

Six protocoles internes du cahier des charges disposent d’un parcours local : préparation à partir d’un repère facile récent, chronométrage continu, saisie du score, correction traçable et résultats dans Progression. Les conditions et écarts sont conservés ; une interruption ne produit pas un test standardisé. Le score reste une observation datée et ne déclenche pas de hausse automatique de charge. Le pack 1.4 contient 201 fiches illustrées. Voir `docs/LOT-0.18.0.md` et `docs/RECETTE-GROUPEE-0.18.md`.

## Douleurs et progression en 0.17

Carte corporelle avant/arrière et champs de suivi facultatifs ; conservation des anciennes dates de fin lors d’une modification. Progression enrichie avec repères datés distincts, médiane récente de séances comparables et accès par qualité aux indices de stimulus/fatigue et aux mouvements réalisés. Voir `docs/LOT-0.17.0.md` et `docs/RECETTE-GROUPEE-0.17.md`. Les capacités actuelles de toutes les qualités restent à compléter ; les indices logiciels ne deviennent pas des mesures physiologiques.

## Suggestions explicables en 0.15

L’adaptation d’une séance préremplit maintenant une proposition à partir du mouvement courant, d’un repère récent complet du même exercice ou d’un protocole de prise de repères déjà disponible. Le nombre de séries tient compte du réalisé et du travail restant ; les charges ne sont pas converties entre mouvements. Chaque proposition explique sa provenance et les données manquantes. Les valeurs restent modifiables et attendent l’aperçu puis la confirmation. RIR et tempo disposent d’aides de saisie ; les phases du tempo sont nommées. Les sources proposées et les valeurs acceptées sont conservées séparément du réalisé. Voir `docs/SUGGESTIONS-0.15.0.md`.

## Adapter la séance en cours en 0.14

Dans Aujourd’hui → Séance en cours → Adapter la séance : ajouter ou remplacer un exercice, retirer la suite non réalisée ou changer l’ordre. Chaque adaptation est vérifiée puis confirmée. Les résultats déjà validés et les anciennes prescriptions sont conservés. Un repos commencé continue ; un nouveau mouvement passe par une transition. La dernière adaptation peut être annulée avant une autre action de séance. Les charges restent choisies parmi le matériel confirmé ; les blocs et prérequis sont protégés. Guide : `docs/LIVE-EDIT-0.14.0.md`.

## Lectures Health Connect facultatives en 0.13

Profil → Configurer Health Connect → Lectures automatiques et horaires. Activation volontaire, catégories choisies, fenêtres locales 15:00/23:00 modifiables ou désactivables, reprise et bouton Synchroniser maintenant. La lecture de fond demande un choix et une permission Android séparés. Les données sont conservées dans un aperçu chiffré ; le journal et la séance en cours attendent la confirmation existante. Guide : `docs/HEALTH-AUTO-0.13.0.md`.

La capture Play Protect reçue après 0.12.1 montre une demande d’analyse d’application inconnue. Aucun verdict malveillant ou certificat Google n’y est visible. Le message différent de 0.12.0 reste connu seulement par la description utilisateur. Les protections de 0.12.1 sont conservées ; contrôle du binaire distribué à chaque livraison.

## Essayer

L’APK **Programme Sport · essai 2** porte l’identifiant `com.programmesport.adaptive.preview`. La 0.27.0 met à jour l’essai 2 existant avec la même signature : **ne pas désinstaller ni effacer les données**. Exporter puis vérifier d’abord le journal actuel ; suivre `docs/RECETTE-BETA-0.27.md`. La toute première variante debug, antérieure à l’essai 2, a une identité distincte : son ancien parcours de transfert reste décrit dans `docs/REPRISE-0.4.2.md` et ne doit pas être appliqué à une mise à jour normale de l’essai 2. Le programme, les fiches et le journal fonctionnent sans compte et hors ligne. Recherche de lieux, calcul de nouveaux parcours et fonds de carte sont des compléments facultatifs en ligne. Ne pas conserver un historique personnel durable sans copie récupérable séparée.

1. Installer l’APK d’essai 2 fourni sur un téléphone Android 14 ou ultérieur, ou utiliser Android Studio.
2. Ouvrir **Profil → Préférences et disponibilités** : choisir l’apparence et les disciplines disponibles. Pour une prescription de course, renseigner une allure facile actuelle en minutes/km, par exemple 6,5 pour 6 min 30 s par km ; sinon la course reste écartée.
3. Dans **Matériel et charges** depuis l’accueil, choisir le matériel et son mode de saisie : minimum/maximum ou liste précise. La charge exacte se choisit ensuite dans l’exercice, selon son unité. Une amplitude ne permet pas de déduire un palier de progression automatique.
4. Dans **Aujourd’hui**, consulter toute la séance avant de commencer. La prise de repères est sous-maximale. Dans le guidage, les champs du réalisé sont initialement vides ; « J’ai effectué exactement la cible » est une déclaration explicite. Le RIR réel reste facultatif.
5. Valider chaque série ou étape, avancer manuellement après le repos, mettre en attente un exercice occupé, ou terminer une séance partielle. Une fermeture du processus doit restaurer le dernier état validé.
6. Consulter le journal, ajouter une activité multisport, une mesure ou un objectif.
7. Avant réinstallation, exporter une sauvegarde complète depuis le Profil et vérifier qu’elle est récupérable. Avec 0.21, conserver séparément le mot de passe du fichier `.psbackup` ; les JSON des versions précédentes restent importables. Le CSV est un export lisible, pas un format de restauration.

Les anciennes séances prescrites et les captures corporelles fournies ne sont pas automatiquement insérées dans le journal. Elles ne prouvent ni une séance réalisée ni une capacité actuelle.

## Samsung et camembert en 0.12

Samsung Health est proposé en priorité lorsque plusieurs origines décrivent une même séance ou une mesure cardiaque avec correspondance forte. Health Connect reste le canal de lecture. Le pesage garde ses sources de balance ; les données sans équivalent Samsung restent disponibles. Un remplacement conserve les faits bruts et sa trace dans l’audit, sans écriture dans les applications sources. Les saisies et choix explicites de séparation sont protégés.

Les pas et le sommeil combinent les plages Samsung et les agrégats Health Connect sur les plages restantes. Le camembert complète les cinq formes précédentes : ses parts comptent les mesures par intervalle de valeurs, avec légende et pourcentages. Voir `docs/SAMSUNG-CAMEMBERT-0.12.0.md` pour les règles et limites.

## Progression et Android 14 en 0.11

Le PDF Android 14 minimum est ajouté aux instructions initiales. La modification minimale a été compilée, testée et sauvegardée séparément en 0.10.2 avant les graphiques. Cible et compilation API 37 stables, schéma 9 et signature essai 2 conservés.

**Progrès → Vue générale** propose cinq formes de graphiques, des filtres de période/source/provenance, regroupements par jour/semaine/mois, moyenne, médiane, extrema, variations et valeurs brutes. Les unités sont séparées. Trois taux BIA en pourcentage peuvent être saisis ; ils ne sont pas automatiquement déduits des masses ou ajoutés aux catégories Health.

Les mises à jour Health susceptibles de faire doublon demandent désormais un choix explicite. Les sources proches sont visibles dans l’aperçu, y compris dans le même lot. Voir `docs/PROGRESSION-0.11.0.md` et la recette.

## Sécurité renforcée en 0.10.1

La bêta distribuée désactive le débogage, conserve la même signature et ajoute des vérifications d’entrées malformées. Les dépendances runtime font l’objet d’une recherche d’avis connus ; Guava est mise à jour. Le conditionnement inspecte les permissions et la configuration du véritable APK. Détails, preuves et limites dans `docs/SECURITE-0.10.1.md`.

Les builds ordinaires vérifient `gradle/verification-metadata.xml` et utilisent les verrous existants. Les options `--write-locks --write-verification-metadata sha256` sont réservées à une mise à jour volontaire et revue, suivie d’une construction sans réécriture. Une erreur d’intégrité doit être diagnostiquée, jamais contournée par la désactivation de cette vérification.

## Health Connect : imports et reprise en 0.10

**Profil → Configurer Health Connect** : choisir les catégories et une période de 7, 14 ou 28 jours, puis **Actualiser les données et l’aperçu**. Le journal ne change qu’après confirmation. Les lectures suivantes suivent les changements des séances et mesures ; pas et sommeil sont recalculés par jour avec les agrégats du fournisseur. Les données inconnues restent inconnues.

L’aperçu en attente est conservé chiffré et retrouvé après fermeture. Les suppressions source sont présentées avec un choix explicite ; les corrections et activités manuelles associées restent protégées. Après expiration du suivi, une relecture bornée est signalée, sans inventer les suppressions manquées. Les changements antérieurs à l’activation du suivi ne sont pas reconstitués.

Six catégories facultatives : séances, poids, pas, sommeil, fréquence cardiaque au repos et VFC RMSSD. La 0.13 ajoute les lectures automatiques facultatives décrites ci-dessus. Aucune écriture dans Health Connect ou lecture GPS. Déconnecter conserve le journal et efface le suivi non confirmé. Les curseurs ne font jamais partie des sauvegardes ; restaurer un journal invalide le suivi précédent.

Guide et limites : `docs/HEALTH-CONNECT-0.10.0.md`. La recette physique du fournisseur et du Keystore sur S25+ reste à effectuer. Un service indisponible n’empêche pas les fonctions manuelles ; ce connecteur ne représente pas une connexion Samsung directe.

## Correctif après audit de la 0.7

Le lancement relit les données enregistrées et protège leur révision jusqu’à l’écriture transactionnelle. Un aperçu devenu obsolète ne peut plus démarrer à partir d’un écran encore en retard sur le journal. Détails et résultats dans `docs/AUDIT-0.7.0.md`. Les fonctions suivantes restent incluses.

## Prise de repères ajoutée en 0.8

- **Aujourd’hui → Prendre des repères sur un exercice** : parcours dédié à 22 mouvements, avec charges de travail/échauffement choisies explicitement et format sous-maximal.
- Consultation de la fiche, confirmation du matériel et retour à l’aperçu avec les champs conservés.
- Bilan du réalisé dans le journal : données manquantes et conditions de validation visibles, correction rejouable.
- Une prise de repères complète peut préparer une séance habituelle à la même dose. Une calibration seule n’entraîne pas de hausse de charge ; les règles de reprise après interruption restent actives.
- Schéma 8 et pack 1.3.0 conservés. Détails et limites dans `docs/REPERES-0.8.0.md`.

Les cartes, le suivi par exercice, les corrections de séries, les 200 fiches et le lexique restent inclus. Le cahier des charges complet, les intégrations et la validation physique S25+ restent à terminer.

## Suivi et corrections conservés depuis 0.6

- **Progrès → Par exercice** : courbes et repères datés, avec sélection du matériel, de la charge, de la période et du contexte. Les échauffements restent exclus ; la médiane exige au moins trois prescriptions comparables.
- **Modifier une série enregistrée** depuis « Validation par erreur ? », pendant la séance ou dans son entrée du journal. La correction conserve l’instant du réalisé, les minuteurs, les autres séries et la trace des anciennes valeurs.
- Conseil d’un seul palier matériel après deux réussites comparables, sans modification automatique de la prescription. Les inconnus et restrictions bloquent les hausses lorsqu’ils empêchent de conclure.
- Repos réel facultatif et contextes Reprise / Maladie. Dans le créateur, la prise de repères peut être décochée explicitement pour une séance habituelle.
- Migration 6→7 et anciennes sauvegardes conservées ; voir `docs/PROGRESSION-0.6.0.md` pour les règles et limites.

## Cartes et matériel conservés depuis 0.5

- Surcouches **Pentes ≥ 30°** et **Randonnée hivernale**, facultatives et indépendantes. Les niveaux de zoom officiels sont respectés ; au-delà, la dernière résolution disponible est agrandie.
- Bouton **Topo 25 · ouvrir chez IGN** : ouvre la carte officielle dans le navigateur, au centre et au zoom courants. Le flux SCAN 25 n’est pas intégré sans accès autorisé ; aucune clé privée ou provenant d’un autre site n’est embarquée. Voir `docs/CARTES-0.5.0.md`.
- **Chercher d’autres boucles** ajoute les nouvelles propositions à celles déjà trouvées avec les mêmes critères. **Réessayer avec les mêmes paramètres** conserve également le choix courant en cas de panne. Les propositions changent seulement après modification des critères, effacement explicite ou ouverture d’une trace enregistrée/importée.
- Toutes les alternatives peuvent apparaître ensemble : trait épais pour la sélection, pointillés pour les autres ; bouton de cadrage de l’ensemble. Le détail des cinq tentatives explique les doublons, rejets et interruptions. Cinq orientations sont essayées par recherche, sans garantie de cinq tracés distincts.
- **Matériel** a son propre onglet dans **Exercices**, avec recherche et filtre des éléments confirmés. Les valeurs déjà enregistrées sont réutilisées. Le Profil contient les préférences, la santé et les sauvegardes.
- Les réparations réseau de 0.4.3 sont conservées : arrêt réactif, réponse annulée ignorée, délai total de requête, conservation du tracé si un affinement échoue, poursuite après interruption d’une seule tentative vélo.

- Toucher le bouton distinct **Voir l’exercice en détail** pour ouvrir la fiche dans l’onglet Exercices. Le nom seul n’est pas un lien. Le bouton de retour et le retour Android ramènent à la séance ou à son aperçu, avec la position de lecture et les champs en cours.
- Lire les étapes détaillées, la respiration et les contrôles de posture des 200 fiches. Chaque exercice a des positions clés dessinées, agrandissables et animables, avec le matériel et les phases propres au geste. Ouvrir **Exercices → Lexique** pour les 104 termes, exemples et liens vers les exercices.
- Les repos et exercices en durée affichent **240 s**, puis **4 min 00 s** en dessous. Le minuteur d’exercice se démarre, se suspend et se réinitialise explicitement. Aucun compteur ne valide le réalisé.
- Ouvrir l’onglet **Carte**, ou le parcours associé à une séance de course. Choisir Course, Marche ou Vélo, puis un départ, une distance ou une durée avec allure/vitesse. Zoomer et dézoomer en écartant ou rapprochant deux doigts. Chaque recherche essaie cinq orientations et affiche la distance réellement calculée ainsi que l’écart à la cible. Les recherches suivantes peuvent porter la collection au-delà de cinq parcours ; enregistrer ceux à garder après fermeture.
- La cible vélo va jusqu’à **200 km** ; course et marche jusqu’à 50 km. L’allure se saisit directement en **minutes/km** : `5`, `5,5` ou `6,25`. Sa conversion en minutes et secondes apparaît dessous. L’allure reste facultative pour une cible en distance ; elle est nécessaire pour convertir une durée.
- Pour les chemins ou le relief, consulter les caractéristiques disponibles. Pour le fractionné ou les navettes, choisir un terrain ; le trajet calculé est son accès aller-retour. La mesure des 20 m s’effectue sur place.
- Choisir **Plan IGN**, **Photos IGN** ou **OSM**, et activer le relief ombré, les courbes de niveau, les pentes ou les traces hivernales alpines. Importer un GPX 1.0/1.1, choisir la trace à conserver et l’exporter à nouveau, avec ses segments séparés. Une préparation de parcours ne devient jamais une activité effectuée.

- En cas de validation accidentelle : **Validation par erreur ? → Annuler la dernière validation**. Pour un exercice : **Toute la séance → Réinitialiser cet exercice**. La remise au départ de la séance complète est également disponible, y compris depuis son entrée dans le journal. Les corrections restent traçables.

Ces ajouts complètent le cahier des charges initial ; voir `docs/ADDITIONS_UTILISATEUR.md`. Les exigences encore ouvertes de la V1 restent dans `docs/COUVERTURE.md`.

## Construire

Prérequis : JDK 17 pour la compilation, JDK 21 pour les tests Robolectric Android 16, SDK Android plateforme 37.0 et Build Tools 36.0.0, accès à Google Maven et Maven Central lors de la première construction. Installer les outils et accepter leurs licences avec Android Studio / SDK Manager. API minimale de l’application : 34 (Android 14), selon le complément PDF. Compilation et cible : 37. Le Galaxy S25+ sous Android 16 reste une recette physique à effectuer.

```bash
chmod +x gradlew
export SPORT_TEST_JAVA_HOME=/chemin/du/jdk-21
export SPORT_PREVIEW_KEYSTORE=/chemin/prive/Programme-Sport-cle-essai-preview.keystore
./gradlew :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview :toolingInventory --dependency-verification=strict --no-build-cache
```

La suite native SQLCipher/Keystore se lance sur un appareil de test isolé ou un émulateur API 34+ stable :

```bash
./gradlew :data-local:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.programmesport.EncryptedDatabaseDeviceTest --dependency-verification=strict --no-daemon
```

Définir `ANDROID_HOME` vers le SDK ou créer un `local.properties` contenant `sdk.dir=/chemin/du/sdk`. Aucun chemin propre à l’environnement de développement n’est nécessaire dans le code livré. Les versions sont fixées, les dépendances résolues sont verrouillées par les fichiers `gradle.lockfile`, et la distribution Gradle est contrôlée par SHA-256.

APK construit localement (pas de nouvelle bêta distribuée pour ce lot interne) : `app-ui/build/outputs/apk/preview/app-ui-preview.apk`. Rapports JUnit : `engine-core/build/test-results/test/` et `app-ui/build/test-results/testDebugUnitTest/`. Captures des tests graphiques : `app-ui/build/screenshots/`.

Pour un appareil de test connecté et autorisé :

```bash
adb install app-ui/build/outputs/apk/preview/app-ui-preview.apk
```

La variante `preview` utilise sa clé d’essai séparée, fournie par la variable `SPORT_PREVIEW_KEYSTORE` (alias et mot de passe de développement standard Android). Son empreinte attendue est dans `docs/preview-signing.json`. La variante `debug` reste disponible pour les développeurs mais n’est pas l’APK livré. Une distribution durable nécessite une clé de signature appartenant à l’utilisateur, conservée hors du dépôt et sauvegardée. Aucun secret ou fichier de clé n’est inclus dans les sources. Ne pas publier la build debug sur un store.

## Architecture

| Module | Responsabilité |
| --- | --- |
| `domain-model` | Contrats sérialisables : charges, prescriptions, réalisé, observations, objectifs, douleurs, événements et versions |
| `engine-core` | Recalcul temporel, sélection, contrôles, transitions de séance, progression de charge conservatrice, projections, validation des sauvegardes |
| `content` | Pack JSON embarqué, empreinte et fiches originales versionnées |
| `data-local` | Journal append-only, vues courantes, transactions, migrations, restauration atomique |
| `connectors` | Géocodage/routage piéton IGN, routage vélo BRouter, cache et annulation ; suivi Health Connect au premier plan ; état explicite des autres intégrations non livrées |
| `app-ui` | Cinq onglets Compose, fiches et croquis, minuteurs, carte native, courbes et export/import Android SAF |

## Maintenir

Lire `docs/ARCHITECTURE.md`, `docs/COUVERTURE.md`, `docs/RECETTE.md` et `docs/MAINTENANCE.md`. Les coefficients de couverture/fatigue sont des paramètres logiciels initiaux, pas des mesures physiologiques validées. Toute modification du pack ou de la logique doit changer sa version et relancer les contrôles de non-régression.

## Lot groupé interne vérifié

Le lot 0.16 regroupe les bornes de machines, la préparation des exercices ajoutés et le verrou facultatif. Voir `docs/LOT-0.16.0.md` et `docs/RECETTE-GROUPEE-0.16.md`. Pas de nouvelle bêta à envoyer pour la seule saisie de bornes ; la dernière version envoyée reste la 0.15.

## Correctifs après votre essai 0.26

Créer une échéance : **Programme de course adaptatif → Définir mes objectifs**. Boutons pour chaque épreuve et pour une distance libre. Date **JJ/MM/AAAA** ; modification, pause et suppression dans **Mes objectifs**. Échéance proche : allègement ; date dépassée : demande de mise à jour sans dette. Les distances libres disposent d’endurance et de soutien, sans spécifique inventé. Play Protect : analyse inachevée signalée sur 0.26 ; aucun verdict actuel garanti.
