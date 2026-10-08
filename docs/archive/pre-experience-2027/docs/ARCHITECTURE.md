> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/ARCHITECTURE.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `63b089963e230c33ff7724130790ab94d66066c3`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/ARCHITECTURE.md), pas depuis ce dossier d’archive.

---

# Décisions d’architecture — 0.10.0

## ADR-001 — Natif et hors ligne

Kotlin, Compose, Room. Aucune WebView, aucun HTML embarqué, aucune PWA. Aucun service distant n’est requis pour démarrer, écrire ou relire une séance. Le manifeste demande Internet pour la carte facultative et six permissions de lecture Health Connect, accordées facultativement par catégorie. Il ne demande ni localisation, ni capteurs corporels en direct, ni écriture de données de santé.

Health Connect possède un adaptateur réel pour une lecture initiale bornée puis un suivi incrémental au premier plan, avec aperçu persistant. Samsung direct et Strava restent non implémentés. Le moteur pur décide des correspondances et des conflits ; les appels Android restent dans `connectors`.

## ADR-002 — Événements immuables et corrections

Le journal Room conserve une ligne par création, correction ou suppression logique. Une correction référence la ligne qu’elle remplace. La table `heads` pointe vers la version courante de chaque entité ; elle est mise à jour dans la même transaction que le journal. Une suppression est une tombstone et cesse d’alimenter les calculs. Seul l’effacement global explicite supprime les lignes brutes.

Les écritures concurrentes de l’application sont sérialisées par mutex. Les actions de séance ont un identifiant d’idempotence. Le réalisé final et l’état terminé de la séance sont enregistrés dans une transaction unique. Les identifiants d’une source importée sont distingués de la proximité temporelle : une correspondance approchée appelle une décision humaine, jamais une fusion silencieuse.

Limite de l’incrément : `observe()` charge les dernières versions de toutes les entités en mémoire ; une requête paginée d’activités existe mais l’écran d’historique n’y est pas encore relié. La performance de plusieurs années de journal Room sur téléphone reste à mesurer. Chaque transition conserve un instantané de séance, ce qui accroît le volume du journal.

## ADR-003 — Horloge et séance

Le moteur reçoit une `Clock` et ne lit pas d’état Android. Les événements sont triés par instant et identifiant. Aucune semaine calendaire ne remet les besoins à zéro. Les actions ignorent les événements futurs lors du recalcul.

Les minuteurs de repos et d’exercice utilisent le temps monotone et un identifiant de démarrage. Après redémarrage, ils retombent sur une différence d’horloge murale bornée entre zéro et la durée prévue. Une modification de l’heure ne produit jamais de validation de série. La pause fige le temps restant ; une reprise globale ne redémarre pas un minuteur suspendu séparément. La transition, le repos, l’exercice et la pause sont des états distincts. Les champs et positions de lecture sont conservés par `rememberSaveable` et un `SaveableStateHolder` lors d’un aller-retour vers les fiches. Ils ne constituent pas un journal durable avant validation : une fermeture forcée peut perdre un brouillon. Le dernier réalisé validé et les minuteurs sont persistés dans Room.

Une nouvelle douleur active met la séance en pause. Les signaux d’alerte interdisent reprise et validation tant qu’ils sont actifs ; une restriction locale interdit la validation de l’exercice touché. Le signalement ne constitue pas un diagnostic.

## ADR-004 — Sens des charges et des absences

Barre connue : total incluant sa tare. Barre EZ inconnue : masse ajoutée seulement. Haltères : masse par main. Machine : charge affichée, liée à son identifiant. Poids du corps : catégorie explicite sans kg fictifs. Bande : niveau identifié. Les masses disponibles sont une liste confirmée, pas une interpolation du catalogue.

`null` représente une absence de mesure : durée, RPE, RIR, sommeil, poids et tare ne sont pas remplacés par zéro. L’e1RM d’Epley est affichée uniquement comme estimation historique sur séries principales de 3 à 10 répétitions, avec technique confirmée et RIR réel renseigné ≤ 2. Elle n’est pas injectée automatiquement dans une prescription.

La fonction de contexte pondéral n’utilise qu’une mesure antérieure datant d’au plus 30 jours et indique sa fraîcheur. Les estimations BIA gardent leur origine et ne pilotent pas directement la progression.

## ADR-005 — Paramètres initiaux du moteur

Demi-vies et espacements sont repris du cahier des charges. Les matrices des variantes et des sports, la normalisation externe sur 60 minutes et les paliers d’intensité 0,25/0,5/0,75 sont des choix initiaux transparents ; ils ne sont pas une équivalence physiologique démontrée. Ils nécessitent calibration et revue avant conformité V1.

Le stimulus est plafonné ; couverture et fatigue décroissent exponentiellement. Les échauffements et retours au calme ne créditent pas la force. Les séries guidées incomplètes contribuent au prorata de leur dose enregistrée et des cibles conservées. Les anciennes activités dépourvues de cibles détaillées utilisent la fraction de séries connue, sans inventer des répétitions.

La sélection applique d’abord restrictions, matériel, allures, références et espacement. Elle classe ensuite les possibilités par qualités en attente et moyenne de besoin moins fatigue. La moyenne évite qu’une séance très large gagne uniquement par le nombre de qualités citées. Une pénalité de 0,15 limite le retour systématique aux calibrations après acquisition de références. Les consultations et refus ne sont pas des opportunités ; les démarrages appliqués le sont.

Reprise depuis 0.7 : calcul par exercice et matériel, trois phases de dose confirmées par le réalisé pour les interruptions de 7–27 jours ; référence nouvelle nécessaire après au moins 28 jours. Les cas sans référence fiable et les limites spécifiques course/ruck restent explicites dans `PLANIFICATION-0.7.0.md`.

## ADR-006 — Progression et projections

Le module de progression propose au maximum un incrément confirmé, après deux expositions comparables réussies avec RIR réel et technique. Le suivi et le conseil visible sont raccordés en 0.6 ; la hausse et la baisse d’un palier dans une nouvelle proposition sont raccordées en 0.7. Les variantes, les cycles de course/ruck et le modèle complet par qualité restent à poursuivre.

Les projections utilisent des pentes robustes (médiane et quartiles), au moins 6 points comparables sur 28 jours, une direction favorable stable et un horizon borné à 180 jours. Les trois scénarios sont conditionnels, pas des intervalles statistiques ni des dates promises. L’interface livre les projections sur objectifs raccordés à des observations de même identifiant et unité ; les tableaux de performance par qualité restent partiels.

## ADR-007 — Restaurer sans perte silencieuse

Les sauvegardes complètes nouvelles utilisent l’enveloppe binaire `.psbackup` version 1 : JSON borné à 50 Mio, PBKDF2-HMAC-SHA256 à facteur fixe et AES-256-GCM. Après déchiffrement, les mêmes contrôles stricts rejettent version future, correction orpheline ou doublon de source avant l’aperçu et la confirmation. La restauration s’effectue dans une transaction ; une erreur annule le remplacement. Les anciens JSON restent importables, sans être chiffrés rétroactivement.

Room reste dans l’espace privé Android et utilise SQLCipher 4.19.0 avec une clé aléatoire enveloppée par Android Keystore. La migration crée et vérifie un candidat chiffré avant promotion atomique ; l’ancien journal n’est retiré qu’après validation Room et contrôle du reçu. Une clé absente/altérée ou une base illisible ne déclenche ni nouvelle clé ni récupération destructive. Les sauvegardes automatiques et transferts Android restent désactivés. CSV et GPX demandés sont volontairement lisibles ; l’application ne transmet rien automatiquement. Le verrouillage biométrique/code système facultatif est livré séparément du chiffrement du journal. Les 11 scénarios natifs ont réussi séparément puis groupés sur Android 15 ; le Keystore matériel Galaxy reste une recette physique.

## ADR-008 — Identité et build

L’identité debug est isolée de la future identité durable. Les clés ne sont pas versionnées. Un APK debug construit et vérifié ne prouve pas la compatibilité de tous les parcours sur Galaxy S25, ni la qualité clinique des recommandations. Les portes de sortie restantes sont explicites dans la recette.

## ADR-009 — Cartographie facultative et parcours prévus

`RouteMath` valide les réponses GeoJSON, la fermeture, le voisinage du départ, les coordonnées, le profil piéton, la cohérence géométrie/distance et les restrictions d’accès renseignées. Les points intermédiaires servent uniquement à demander des trajets au réseau IGN ; leur triangle n’est jamais affiché comme parcours calculé. Une panne ne produit aucun tracé de remplacement inventé.

`RouteService` recherche cinq orientations de boucle, corrige une fois la longueur si nécessaire, puis supprime les doublons. La distance cible n’est pas garantie ; l’écart reste affiché. Le temps provient de l’allure saisie, jamais du temps piéton renvoyé par le service. Chemins ruraux et exclusions de route utilisent les contraintes publiées par IGN. Dénivelé et part de chemins restent inconnus si les données manquent. Le relief est échantillonné et lissé ; ce n’est pas un relevé terrain.

Le départ n’est pas présumé. Les recherches/calculs transmettent les termes et coordonnées choisis à IGN après action explicite ; le chargement visible de la carte transmet les coordonnées de tuiles à OpenStreetMap. Le texte d’interface l’indique. Aucun réalisé ni donnée de santé ne part vers ces services. Les appels HTTPS sont identifiés, bornés en durée/taille et mis en cache. Les tuiles ne sont chargées que dans la fenêtre visible, avec attribution et cache de sept jours ; aucun téléchargement de région.

Un parcours enregistré est une entité `route`, distincte de `activity`. Il participe à la sauvegarde JSON mais n’alimente pas les performances, la fatigue ou les recommandations. Le GPX contient un tracé prévu sans temps de passage fictifs. Un travail de fractionné/navettes sur un lieu n’est pas inclus dans la longueur du trajet d’accès.

## ADR-010 — Migration du contrat 0.1 → 0.2

Le schéma Room passe de 3 à 4 sans changement de colonnes. Ce numéro empêche une ancienne application de réécrire silencieusement les nouveaux contrats JSON. Les nouveaux champs de séance et de préférences ont des valeurs par défaut compatibles. Le test construit le schéma 3 effectivement livré, y insère une séance au repos avec un réalisé, puis vérifie la migration 3→4 et l’identité du payload conservé. Cela complète les anciens tests de migration synthétiques ; une mise à jour installée sur téléphone reste à recetter.

## Contrats ajoutés en 0.3

La base passe au schéma 5 sans modification des colonnes SQLite : les champs JSON ajoutés ont des valeurs par défaut rétrocompatibles. Une ancienne version ne doit pas ouvrir les événements de la nouvelle version. Le pack passe à 1.2.0 et le moteur à 0.3.0.

`Session.corrections` conserve action, type, instant et cible des corrections. Le réducteur retire uniquement les résultats concernés. Une remise au départ complète conserve les actions antérieures mais redémarre en pause avec un nouvel instant de départ. Le dépôt met à jour ou retire la contribution d’activité dans la même transaction ; la version précédente reste dans le journal. Une séance terminée corrigée exercice par exercice reste terminée. Une remise au départ complète est refusée si une autre séance est en cours.

`RunningRoute.segments` conserve les séparations d’un GPX ; le champ `points` reste la concaténation exacte pour la compatibilité. Distance, dénivelé, rendu et export ne rajoutent pas de segment entre deux morceaux. Une trace importée a sa source propre et peut être ouverte. Les horodatages GPX ne créent ni activité ni durée réalisée. Le parseur SAX n’ouvre aucune URI externe et limite octets, profondeur, traces et points.

Le cache de tuiles inclut la couche dans la clé. Plan IGN et photographies utilisent PM_0_19 ; l’ombrage PM_0_15 ; les courbes PM_6_18. Les requêtes portent seulement sur la fenêtre visible, après stabilisation du déplacement. Aucune zone complète n’est prétéléchargée. Hors ligne, les tuiles déjà consultées peuvent être relues ; cela n’est pas une carte hors ligne exhaustive.

## Contrats et présentation ajoutés en 0.4

Le schéma 6 ajoute un mode de déplacement aux parcours sérialisés. La migration 5→6 conserve intégralement les événements existants ; les champs absents adoptent RUN, sens du calcul historique. `TravelMode` (RUN, WALK, BIKE) est distinct de `RunMode`, qui décrit le terrain ou la séance. Les estimations à pied viennent de l’allure saisie ; à vélo elles viennent de la vitesse en km/h. Aucune conversion implicite entre les saisies des trois modes.

BRouter répond au vélo via les profils `trekking` et `fastbike-verylowtraffic`. Les paramètres de profil booléens sont envoyés sous forme `0`/`1`, comme attendus par son serveur. Les réponses GeoJSON sont validées (profil, géométrie, distance, fermeture, attributs d’accès). Le cache HTTP couvre uniquement les hôtes IGN et BRouter, avec appels sérialisés et au moins une seconde entre départs de demandes. Pas de repli vers un profil automobile ou piéton pour le vélo. Les altitudes BRouter/IGN sont estimées et leurs sources restent identifiées.

Le zoom est fractionnaire, borné à 3–18. Les tuiles sont demandées au niveau entier inférieur et mises à l’échelle à l’affichage. Le changement d’échelle conserve le point géographique sous le centroïde des doigts ; les clés du détecteur restent stables pendant le geste. Les taps de choix du départ sont annulés lorsqu’un geste de transformation consomme les pointeurs.

Le pack 1.3 contient 200 exercices, 104 termes et 46 matériels. `catalogue_v04.py` et `glossary.py` produisent le contenu versionné ; `CatalogueSketches.kt` fournit les positions et `SketchEquipment.kt` les appareils. La résolution de chaque ID est obligatoire, sans dessin générique de remplacement. Les séquences ne sont pas des interpolations biomécaniques. L’interface affiche les résultats par groupes de 30, tout en recherchant dans le catalogue complet. Le lexique et le catalogue ont chacun leur état de lecture et de recherche.

## Ajustements de la v0.4.1

Les limites de distance sont centralisées dans `RouteMath` par mode : cible de 200 km à vélo et 50 km à pied. Les réponses réseau gardent une marge de détour de deux fois la cible maximale pour permettre la correction de distance ; cette marge n’est pas un plafond proposé à l’utilisateur. Les imports GPX conservent leur propre limite de 1 000 km et de 20 000 points. Une durée vélo peut atteindre 24 h, mais sa conversion en distance doit aussi rester dans 200 km.

`PaceInput` convertit les minutes/km saisies en secondes/km entières, format déjà conservé dans les préférences. Virgule et point décimal acceptés, ancien format minutes:secondes reconnu. L’affichage décimal est réversible à la seconde pour les plages admises, vérifié par un test. Aucun changement de schéma Room ni de pack d’exercices.

Le délai de lecture BRouter est de 60 s. Si le réseau échoue après au moins une proposition, le service rend les tracés déjà validés avec une note d’interruption. Une annulation volontaire reste une annulation et aucune géométrie de remplacement n’est produite.

## Reprise 0.4.2

`RouteController` est désormais isolé dans `connectors`, sans UI Android : flux d’état, génération de requête, sélection stable, arrêt et relance. Le service publie des copies triées des propositions validées après chaque orientation. La génération protège les nouveaux écrans des résultats et de la finalisation d’un ancien appel annulé. Une recherche ne crée aucune activité ni entrée de journal.

La variante `preview` conserve le même code et le contrat de données 6, avec un identifiant Android et une signature séparés de `debug`. Le fichier de clé est externe au dépôt. Le lecteur de permissions vélo tient compte d’une autorisation explicite de ce mode et rejette les interdictions propres au vélo.

## ADR-011 — Annulation réseau et erreurs par tentative (0.4.3)

Les lectures HttpURLConnection sont bloquantes. Le transport utilise une continuation annulable séparée du travail d’entrée/sortie : annuler libère immédiatement le mutex des requêtes, déclenche `disconnect()` sur un thread IO et empêche la réponse tardive d’atteindre le cache ou l’écran. Une limite totale de 75 s s’ajoute aux délais connexion 15 s / lecture 25 ou 60 s. Ce comportement local ne garantit pas l’arrêt du calcul déjà lancé sur le serveur. Le test simule aussi une implémentation dont la lecture reste bloquée après `disconnect()`.

Une interruption BRouter identifiée dans le corps HTTP 400 concerne une tentative : l’orientation est abandonnée, sans nouvel essai automatique de celle-ci, et le budget des cinq orientations reste borné. HTTP 429, panne réseau ou indisponibilité globale interrompent la recherche ; le résultat déjà mesuré reste disponible, y compris s’il provient de l’appel initial avant un affinement ou une recherche d’altitude. L’écran expose alors explicitement la relance. Les erreurs ne sont pas mises en cache.

## ADR-012 — Expositions comparables et corrections de série (0.6.0)

`ExerciseProgress` groupe par activité, exercice, charge, identifiant de matériel, tare/convention et comptage par côté. Il exclut échauffement et retour au calme. Les totaux incomplets restent inconnus ; le meilleur résultat individuel reste distinct du volume. Une comparaison normative exige une cible unique conservée ; plusieurs blocs du même exercice dans une activité restent visibles mais ne fournissent pas artificiellement deux expositions.

`Progression.advise` reçoit le temps, la restriction et l’inventaire confirmés ; il ne lit ni Android ni le réseau. Il examine les dernières expositions, sans ignorer les séances allégées ou douloureuses pour récupérer une réussite plus ancienne. Le conseil est présenté dans l’interface mais ne réécrit aucune prescription. Les champs de repos absents restent absents ; une durée de repos déclarée au-delà du prescrit empêche la hausse. Voir `PROGRESSION-0.6.0.md`.

`EDIT_RESULT` remplace une seule valeur structurée dans le nouvel instantané. Le réducteur protège identifiant, exercice, étape, ordinal, instant, convention de charge, matériel et comptage par côté. Le journal conserve l’instantané précédent et l’événement de correction. Si la séance est terminée, l’activité courante est révisée dans la même transaction. `ResultValidation` centralise les contraintes sur les doses et valeurs facultatives. Le dialogue ne se ferme qu’après sauvegarde réussie.

Le schéma Room passe à 7 sans changement de colonnes ; la migration vide protège le nouveau vocabulaire JSON contre les anciens lecteurs. Le moteur est versionné 0.6.0. Les nouvelles propositions enregistrent la version courante du moteur et les paramètres du pack ; les séances déjà enregistrées conservent leur prescription et leurs versions d’origine.

## ADR-013 — Nouvelle prescription, reprise mesurée et protection de l’aperçu (0.7.0)

`PrescriptionPlanning` adapte les modèles et les suites de séances conservées à partir des faits visibles. Il ne modifie aucune séance en place. `PrescriptionAdjustment` est une preuve de calcul embarquée dans chaque étape adaptée : dose d’origine, preuves, explication, phase et ancre éventuelles. Son validateur s’applique aux prescriptions et aux sauvegardes. Le numéro du contrat Room passe à 8, sans perte des anciens payloads.

La reprise est calculée par exercice et matériel ; elle ne dépend pas du simple dernier sport pratiqué. Les pourcentages se rapportent à une dose de référence fiable. La réalisation d’une phase et sa technique/marge doivent être confirmées, sinon elle reste proposée au même niveau. Les corrections révisent ce résultat au replay. Le temps et l’historique sont injectés ; ni calendrier hebdomadaire ni compteur de consultation.

Le lancement revalide et compare les étapes avec l’aperçu. Il refuse un écart, conserve le dialogue et y affiche l’erreur jusqu’à fermeture ou nouvel essai. Le journal et l’état de séance sont écrits seulement après ce contrôle. Les champs explicitement saisis dans une séance personnalisée ne sont pas modifiés silencieusement par la progression.

Les détails de quantification, d’effort déclaré et les limites sportives restantes sont dans `PLANIFICATION-0.7.0.md`. Les conseils de 0.6 restent consultables ; seule la préparation d’une nouvelle proposition peut maintenant appliquer le palier.


## ADR-014 — Références de travail explicites (0.8.0)

La prise de repères utilise une nouvelle proposition `Plan` et les résultats existants, sans table ni copie dérivée persistée. `CalibrationPlanning` construit un parcours contrôlé pour les mouvements pris en charge ; l’utilisateur choisit les charges présentes dans l’inventaire. `WorkReference` porte les mêmes critères de preuve pour le bilan et la reprise afin d’éviter deux définitions contradictoires de la référence.

La préparation d’une suite peut sortir du mode calibration si tous les blocs de travail principaux disposent de preuves complètes. Ce changement concerne uniquement la nouvelle proposition. L’activité historique reste en contexte calibration, ne compte pas comme une des deux réussites habituelles de progression et conserve ses corrections. La validité du repère se recalcule depuis la version visible du journal après restauration.

Aucun nouveau champ sérialisé ni vocabulaire d’action : schéma 8 inchangé. Paramètres de la prise de repères versionnés avec le moteur 0.8.0 ; ce format n’est pas déclaré test réglementaire standardisé. Les références complexes et les asymétries restent ouvertes.

## ADR-015 — Le lancement dépend du journal enregistré (audit 0.7, correctif 0.8.1)

Un StateFlow d’interface n’est pas une preuve de fraîcheur : une transaction Room peut avoir abouti avant que son invalidation atteigne l’écran. `Repository.current` lit les événements visibles en une requête. `AppModel.prepareNext` et `start` travaillent à partir de cette lecture. Le lancement conserve les identifiants des révisions examinées et `Repository.start` les compare dans sa transaction avant d’ajouter décision et séance. Une différence provoque un refus sans écriture. Les fixtures peuvent toujours créer directement un état via le dépôt ; l’unique point de lancement produit passe obligatoirement les révisions examinées.

La garde protège aussi les écritures d’un autre dépôt partageant la base : la comparaison et les ajouts ont lieu dans la transaction SQLite. Le garde-fou est conservateur : un changement du journal, même indépendant de la séance, peut demander un nouvel aperçu. Les valeurs historiques, les anciennes sauvegardes et les règles du moteur restent inchangées ; aucune migration de colonnes ni nouveau champ sérialisé.

## ADR-016 — Import Health Connect explicite, borné et révisable (0.9.0)

`AndroidHealthGateway` utilise la version stable AndroidX 1.1.0. Le contrat `HealthGateway` permet de tester les interruptions et révocations sans prétendre reproduire le fournisseur système. Les requêtes sont en lecture seule, déclenchées dans le dialogue à la demande. Elles sont limitées à 28 jours calendaires, 5 000 éléments, 100 jetons de continuation et un délai global de 90 secondes. Jeton vide ou nul : fin ; jeton répété : lecture rejetée. Une annulation ne publie pas de résultat partiel. Aucun jeton de changement, tâche WorkManager ou lecture historique étendue n’est encore utilisé.

Les enregistrements bruts conservent identifiant système, type, instant, décalage source ou fuseau d’affichage explicitement indiqué, origine et dernière modification source. Les séances utilisent la durée écoulée entre début et fin, pauses comprises ; aucun RPE, kilométrage, série ou crédit de force n’est fabriqué. Les types non mappés restent « autre ». Les séances en cours, hors fenêtre et d’origine propre sont écartées.

Pas et sommeil sont demandés séparément à l’API d’agrégation pour chaque journée locale, selon ses bornes réelles y compris le changement d’heure. La requête distincte évite d’attribuer au sommeil la source d’un total de pas. `null` reste absent ; un zéro réellement fourni reste zéro. L’identifiant comprend catégorie, fuseau et date, pour réviser un total de journée courante sans ajouter un deuxième total. Le champ de provenance temporelle porte ici le début du jour ; il ne prétend pas être la date de modification d’un enregistrement source. Le contexte distingue journée en cours et terminée.

`HealthImport.review` est déterministe et exécuté hors du thread d’interface. Les identifiants sont dérivés du type et de l’identifiant source. Les payloads sont décodés une fois pour les comparaisons, avec au plus 20 correspondances présentées par élément. Une proximité de cinq minutes signale les séances de même sport ou une activité guidée comportant des séries ; les pas/sommeil utilisent le même jour local. Ce sont des avertissements de doublon, pas des preuves d’identité. Les nouveaux éléments et mises à jour d’origine inchangée sont proposés ; les correspondances et modifications locales exigent un choix explicite.

`Repository.importHealth` compare les révisions courantes à celles de l’aperçu, recalcule les choix acceptables, puis écrit le lot dans une transaction. Une association ajoute la provenance à l’activité existante sans modifier son réalisé. `healthHeads` récupère en lecture la provenance précédant les suppressions pour empêcher une réimportation de leur source ; les tombstones persistées restent inchangées. L’instantané Health Connect comprend aussi les associations issues des versions historiques d’activités : si une remise au départ recrée l’activité sans sa provenance précédente, l’ancienne source reste reconnue et n’est pas réimportée. Cette projection est dérivée du journal, ne crée aucun fait fictif et reste reconstruisible après restauration. Une révocation avant confirmation bloque l’import. Une fermeture pendant la transaction ne doit laisser aucun lot partiel. Les tests de contrôleur et Room sont distingués de la recette système encore ouverte.

Le schéma 8 reste compatible : seuls `Activity`, `Observation`, `Source` et les révisions existantes sont utilisés. Les imports sont exportés/restaurés avec les autres faits, sans base parallèle. Les suppressions distantes ne sont pas propagées dans cet incrément, et les éléments associés ne sont pas réécrits silencieusement après une modification distante. Ces limites sont affichées avant import.


## ADR-017 — Curseurs et aperçu dans un même point de reprise (0.10.0)

`HealthSynchronizer` maintient un curseur indépendant pour chacune des quatre catégories de faits bruts. Le premier curseur est obtenu avant la première lecture ; les changements survenus pendant celle-ci sont ensuite consommés. Leur borne supérieure est l’heure de réception de la page, pas celle du premier aperçu : les nouvelles mesures arrivant pendant la lecture ne sont pas consommées puis perdues. Élargir la période consomme d’abord l’ancien curseur pour ne pas perdre les suppressions intermédiaires. Pas et sommeil restent des agrégats journaliers, recalculés sur la période demandée. Les absences ne deviennent jamais des zéros ou des suppressions.

`health_sync`, ajoutée par migration 8→9, contient une révision et une enveloppe chiffrée unique : curseurs, sélection, avertissement éventuel, données normalisées non confirmées. AES-GCM utilise une clé Android Keystore non exportée, un nonce produit par le fournisseur et des données associées fixes versionnées. Aucun journal de débogage n’affiche ces contenus. Les exports ne lisent que la table du journal, jamais cette table de suivi. L’état confirmé ne dépend pas de la disponibilité de la clé.

Chaque page fusionne les événements dans leur ordre et écrit l’enveloppe avec son prochain curseur par comparaison de révision. Une page invalide ou une écriture échouée ne peut avancer le curseur. Les pages précédentes restent durables. L’acquittement vient après la transaction d’import ; une interruption entre les deux relit un aperçu avec des faits déjà présents et des suppressions déjà acquittées, sans nouveau fait en double. Une restauration/effacement invalide le suivi dans sa transaction. La révision du suivi est contrôlée aussi à la confirmation : un aperçu d’avant restauration ne peut être utilisé même si les identifiants du journal restauré coïncident.

Un `health_deletion` est un reçu auditable, distinguant détection et instant inconnu de suppression. Le retrait explicite d’une copie importée intacte écrit un tombstone dans la même transaction. Les activités associées et corrections manuelles ne sont jamais retirées par cet écran. Un jeton expiré relance une lecture bornée avec avertissement, sans inférer de suppression à partir d’une absence. Les anciens historiques peuvent ainsi nécessiter un arbitrage manuel.

Cette étape reste au premier plan. Elle ne déclare ni planification de fond, ni recette physique du fournisseur. Les tests du chiffrement injectent une clé AES de test ; le Keystore matériel doit être vérifié sur appareil. Références : `HEALTH-CONNECT-0.10.0.md` et recette courante.


## ADR-018 — Les protections sont contrôlées sur l’APK distribué (0.10.1)

La variante preview garde son identité et sa signature, mais désactive explicitement `debuggable` et le débogage JNI. `tools/audit_apk_security.py` lit les XML compilés du fichier final avec AAPT2, contrôle les références effectives aux ressources de sécurité, les permissions, les composants publics admis, la configuration TLS, les exclusions de sauvegarde et l’absence de fichiers de clé. Le conditionnement échoue sur toute différence. Le service historique Health Connect conserve son contrôle Binder UID/paquet interne, examiné dans les sources AndroidX ; il n’est pas rendu inutilisable par l’ajout arbitraire d’une permission.

`InputLimits` impose des bornes pendant la lecture puis un parcours itératif des niveaux JSON avant le parseur. Une charge JSON encodée dans une chaîne d’événement est vérifiée séparément avant consommation. Les caches passent par les mêmes bornes et le même décodage UTF-8 strict que le réseau. `SafeTileImages` vérifie les dimensions sans allouer les pixels puis décode uniquement une taille de tuile admise. Le CSV neutralise les cellules susceptibles de devenir des formules ; les faits bruts et le JSON de sauvegarde restent inchangés.

Un marqueur de suppression importé sans ancienne révision ne constitue pas un fait validé. La projection `healthHeads` expose alors `null`, sans jamais analyser son contenu résiduel ni modifier l’événement conservé. Une chaîne remontant à un ancien fait validé conserve sa provenance pour protéger des doubles imports.

La dépendance transitive Guava dispose d’une contrainte corrigée. Les verrous et métadonnées SHA-256 sont versionnés ; la construction habituelle ne les réécrit plus automatiquement. Les coordonnées runtime sont interrogées auprès d’OSV, avec conservation des résultats datés avant/après et de leurs limites. Aucune donnée personnelle n’est nécessaire à cette analyse. La vérification de dépendances porte sur l’intégrité des octets, sans prétendre établir leur innocuité. Pas de migration de base : schéma 9 inchangé. Voir `SECURITE-0.10.1.md`.


## ADR Coach et trajectoire commune 0.28

Coach coordonne les candidats de Engine, RunningPrograms et PrescriptionPlanning. Les cartes de prévision ne sont pas sérialisées dans le journal sportif. Le classement d’étapes suivantes diversifie les objectifs et les qualités sur un horizon conditionnel ; il ne simule pas des activités réalisées, des charges acquises ou une récupération future certaine. Les prescriptions passent par les mêmes restrictions et validations au démarrage. Une décision deferredPlan non appliquée représente un refus, sans crédit de séance ni dette.

ExerciseGoalSpec ajoute une cible structurée au modèle Goal existant avec valeur par défaut null. GoalProgress lit les tests standardisés et séries/observations comparables, en conservant séparément leurs protocoles, charges, fenêtres, côtés, effort et provenance. Il réutilise Analytics.forecast et BenchmarkReview ; il ne stocke pas les projections comme faits. Aucun changement de table Room ni d’enveloppe de chiffrement n’est nécessaire.
