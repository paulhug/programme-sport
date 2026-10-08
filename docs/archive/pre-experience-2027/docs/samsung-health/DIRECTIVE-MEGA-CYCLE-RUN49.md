> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/samsung-health/DIRECTIVE-MEGA-CYCLE-RUN49.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `1ceecdbbdd203d0e7f7ba1e022574a6f9b5a7de9`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/samsung-health/DIRECTIVE-MEGA-CYCLE-RUN49.md), pas depuis ce dossier d’archive.

---

# PROGRAMME SPORT — MÉGA-CYCLE DE FIABILITÉ, DONNÉES COMPRÉHENSIBLES, COACH PERSONNEL, OUTDOOR ET SÉCURITÉ

## 1. Mandat et reprise obligatoire

Reprends Programme Sport depuis le dépôt `paulhug/programme-sport`. La branche Samsung connue est `chatgpt/samsung-health-android-043` : vérifie son HEAD réel et la passation avant de travailler. Ne repars pas d’une ancienne copie ni d’un souvenir de conversation. Ne recommence pas les fonctions déjà implémentées.

Avant toute modification, lis intégralement `PROJECT-LAWS.md`, puis `HANDOFF.md`, `DECISIONS.md`, `KNOWN_ISSUES.md`. Lis ensuite les directives et documents pertinents : `docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md`, `EPISODES-ET-IMPORT.md`, `REGRESSION-RUN45.md`, `REGRESSION-RUN48.md`, `PRESENTATION-FIABLE.md`, `INTEGRATION-043.md`, `RECETTE-MULTI-SOURCES-GALAXY.md`, `THREAT-MODEL.md`, la passation Samsung dédiée, les exigences du coach et la documentation cartographique. Les noms courts ci-dessus désignent les fichiers du dossier Samsung. Recherche toute passation corrective plus récente.

Inspecte ensuite le code, les tests et les parcours réellement raccordés. Un document historique n’est pas automatiquement l’état actuel. Si une lecture est tronquée, poursuis-la au lieu de considérer le fichier comme lu.

Cette directive consolide les décisions récentes. Elle autorise un gros cycle de correction et de consolidation produit, sans recommencer l’application. Enregistre-la dans un document de directive du dépôt et référence-la depuis la passation. Les décisions de cycle vont dans `DECISIONS.md` ; ne réécris pas silencieusement les lois permanentes.

Programme Sport est mon système sportif personnel mono-utilisateur. Sa valeur vient de mes données, de mon historique, de mes objectifs et de son adaptation à ma vie réelle, pas d’une accumulation de fonctions grand public.

## 2. Priorités du cycle : un résultat substantiel, pas une dispersion

**Priorité P0 :** diagnostiquer et réparer le véritable échec Samsung du run 49, préserver Health Connect et toutes les données existantes, supprimer les blocages silencieux.

**Priorité P1 :** rendre la chaîne données utilisable : imports compréhensibles, consultation graphique et tabulaire, rapprochements contrôlables, corrections persistantes, navigation fiable, sauvegarde/restauration et sécurité.

**Priorité P2 :** consolider les parcours existants de séance, la trajectoire multisport, les mesures personnelles et la cartographie ; raccorder des améliorations réellement terminées et testées.

**Fondations à poser maintenant :** architecture cible de navigation, direction artistique inspirée de Samsung Health et Apple Santé, stratégie Outdoor/hors ligne et feuille de route des capacités plus avancées. Ces fondations doivent produire des décisions et des composants réutilisables, pas une refonte intégrale précipitée.

Corrige P0 avant d’empiler de nouvelles couches sur le chemin défaillant. Les audits, tests et travaux indépendants peuvent avancer sans prétendre que Samsung est validé. Ne transforme pas l’attente d’un test physique en prétexte pour ne faire aucun travail indépendant ; inversement, ne contourne pas un blocage indispensable en déclarant arbitrairement le système opérationnel.

## 3. Retour physique run 49 — constat prioritaire exact

Le correctif run 49 a amélioré la présentation du blocage : l’ancien import Samsung en attente est visible et peut être repris ou annulé. La discrimination Samsung/Health Connect semble donc avoir progressé.

**Cependant, l’import Samsung réel échoue toujours :**

- l’autorisation Samsung fonctionne dans le parcours testé ;
- un import peut maintenant être créé ;
- il passe en pause presque immédiatement ;
- le compteur affiche **0 enregistrement · 0 page lue** ;
- le code affiché est **`SOURCE_OR_STORAGE_ERROR`** ;
- le bouton proposé est **« Reprendre toutes les pages restantes »** ;
- le gros import Samsung n’a donc pas abouti.

Health Connect a présenté un bilan de nouvelles données importées. Cela constitue un retour favorable, mais pas une preuve que toutes les familles et tout l’historique HC sont exhaustivement récupérés.

La sélection Samsung couvre une période large et plusieurs familles. **Ne suppose pas que la période ou une famille particulière est responsable avant de l’avoir établi.**

Ne traite pas ce retour comme le simple bouton grisé du run 48 : ce premier obstacle semble amélioré, mais l’échec se produit maintenant dans le chemin d’import. Les 17 éléments comparés avec Samsung Health dans la recette antérieure restent une référence limitée à cet échantillon, pas une validation générale.

Mets à jour la passation avec ce constat utilisateur. Ne conserve pas « retour Galaxy attendu » comme seul état si ce retour existe ; n’efface pas pour autant les anciens constats.

## 4. Diagnostic Samsung : localiser l’échec avant le premier append réussi

Identifie la première `HealthImportTask` effectivement exécutée : source, famille/type, mode RECORD/TOTAL/CHANGES/association, fenêtre, identifiant local de tâche et étape atteinte.

Instrumente séparément :

1. récupération et vérification des permissions effectivement accordées ;
2. construction de la requête Samsung et validation de ses paramètres ;
3. invocation de `readData`, `aggregateData`, `readChanges` ou `readAssociatedData` selon le cas ;
4. réception et lecture de la réponse du SDK ;
5. mapping Samsung vers `RawHealthRecord` et construction d’`ArchiveBatch` ;
6. validations de page, unités, tailles et `ArchiveLimits` ;
7. encodage/sérialisation de la page ;
8. écriture SQLCipher, fragments/chunks, index, transaction et curseur ;
9. publication du nouvel état vers l’interface.

**Zéro page enregistrée ne prouve pas qu’aucun appel Samsung n’a eu lieu.** Distingue pages demandées, réponses reçues et pages durablement conservées. Localise la frontière exacte de l’échec.

Remplace le diagnostic unique par des codes bornés tels que `SAMSUNG_REQUEST_ERROR`, `SAMSUNG_SDK_READ_ERROR`, `SAMSUNG_MAPPING_ERROR`, `SAMSUNG_PAGE_VALIDATION_ERROR`, `HEALTH_STORAGE_APPEND_ERROR`, `HEALTH_STORAGE_QUOTA_ERROR`, ou leurs équivalents existants précis. Distingue aussi sérialisation, permission, annulation normale et expiration lorsque nécessaire.

Ces diagnostics doivent être exploitables sans exposer valeurs de santé, coordonnées, identifiants fournisseur, jetons, clés, exception brute ou message SDK personnel. Conserve localement sous protection les détails indispensables ; prépare une synthèse technique expurgée.

Compare le chemin global au lecteur historique fonctionnel avec une requête équivalente. Vérifie les contrats réels du SDK officiel fourni, pas des suppositions. Une réduction de période ou de sélection peut servir de test discriminant, **pas de solution définitive masquant l’échec de la demande initiale**.

Ajoute une contre-épreuve : le test doit échouer avec le défaut identifié et passer avec la correction. Si les données d’environnement manquent pour conclure, distingue l’hypothèse du diagnostic et prépare une seule demande ciblée à mon intention.

## 5. Imports robustes, indépendants et explicites

Les imports Samsung et HC partagent éventuellement le stockage, mais leur identité, leurs permissions, leurs tâches et leurs états doivent être séparés explicitement. Ne déduis pas la source de la simple présence d’un champ générique comme `families`.

Un import HC ne doit pas bloquer ou être repris par le contrôleur Samsung, ni inversement. Les migrations d’anciennes enveloppes doivent rester compatibles, non destructives et testées.

Par tâche/famille, distingue : réussie, vide, permission absente, non disponible, erreur source, erreur locale, en pause, restant à traiter. Une famille vide n’est pas une erreur ; une permission refusée n’est pas une absence de données.

Lorsqu’une erreur est isolable et que les autres tâches sont indépendantes, permets leur poursuite sûre et un bilan partiel. En revanche, une panne de clé, d’intégrité, de stockage ou de quota ne doit pas être ignorée pour continuer des écritures dangereuses. Ne franchis pas silencieusement une tâche échouée en avançant son curseur.

Le parcours normal doit être : sélection des sources/familles et de la période → permissions → lecture automatique de toutes les pages → bilan global → une confirmation. Le stockage intermédiaire chiffré reprenable est autorisé conformément à la décision existante.

Après consentement explicite distinct, la synchronisation automatique peut conserver les nouvelles données du périmètre autorisé. Elle ne doit pas élargir seule les familles, le GPS ou les destinations. Son activation ne vaut pas validation scientifique de chaque mesure.

Prévois pause, reprise, annulation ciblée, révocation, réponse tardive, curseur expiré ou cyclique, imports simultanés maîtrisés et relance idempotente. Une annulation ne supprime que le staging non confirmé concerné, jamais les données confirmées ou celles de l’autre source.

Conserve le lecteur de diagnostic éprouvé comme moyen de contrôle, sans me renvoyer à un archivage manuel page par page pour l’usage normal.

## 6. Centre des données : savoir immédiatement ce qui s’est passé

Crée ou complète un centre commun présentant séparément Samsung direct et Health Connect : état, dernier essai, dernier succès, période interrogée, familles autorisées, couverture reçue, volume conservé, import en pause, erreurs et actions possibles.

Distingue explicitement : **autorisation accordée ; lecture démarrée ; lecture terminée ; données en attente ; données confirmées ; épisodes calculés ; affichage actualisé**.

Une autorisation seule doit annoncer qu’aucune importation n’est encore prouvée. Un succès de stockage suivi d’un échec de recalcul doit rester un succès de stockage avec affichage à réparer, pas un faux échec global entraînant une réimportation.

Affiche un bilan lisible : nouveaux, déjà connus dans cette source, mises à jour, conflits, suppressions source, tâches vides, tâches échouées et tâches restantes. **Ne confonds pas « record déjà connu » et « observation d’un événement également reçu par une autre source ».**

« Terminé » doit décrire le périmètre effectivement traité. Ne confonds pas période demandée, historique accessible, période reçue et période affichée. Zéro nouveau peut signifier relecture réussie ; ce n’est pas automatiquement un échec.

Aucun bouton grisé sans raison visible. Une erreur ou un import en pause doit apparaître avant les longs réglages, pas être caché en bas. Permets de reprendre les seules tâches restantes ou en erreur lorsque cela est sûr.

Ajoute un identifiant de build/run/source clairement visible dans l’application et dans le diagnostic. L’utilisateur ne doit pas deviner sa version à partir du nom d’un APK téléchargé.

## 7. Modèle de données et fiabilité des conversions

Réutilise et consolide les couches existantes : sources brutes → représentations normalisées → lignée de provenance → rapprochement d’événements → résolution de métriques → épisodes/timeline → analyses → présentation humaine. L’Assistant restera un consommateur futur.

Conserve valeur et unité d’origine, horodatage de mesure, horodatage de réception, application productrice déclarée, canal, appareil/méthode si connus, identifiant externe et révision. Ce qui manque reste inconnu.

Les révisions source sont immuables ; les dérivations sont reconstructibles et versionnées. Une suppression expressément autorisée reste possible : l’immutabilité ne doit pas empêcher l’utilisateur de supprimer ses données.

Conversions déterministes, testées, jamais confiées au LLM. `40 min` ne devient pas `40 s`, `40 mL` ne devient pas `40 L`. Distingue température cutanée, corporelle et variation thermique ; fréquence cardiaque et variabilité cardiaque ; mesure, calcul et score fournisseur. Une VMA ou une VO₂ max estimée n’est pas une mesure brute directement observée.

Préserve les instants exacts et les offsets disponibles ; affiche dates/heures locales avec le fuseau pertinent. Traite changements d’heure, voyage, minuit, bornes inclusives/exclusives et horloges décalées sans déplacer les originaux.

Un affichage arrondi n’est pas forcément réversible : conserve la précision source et teste l’équivalence sémantique ainsi que les tolérances annoncées. Les unités inconnues sont signalées, jamais devinées. Une absence n’est jamais remplacée automatiquement par zéro.

## 8. Un événement réel, plusieurs observations

Consolide le moteur multi-sources sans créer un second moteur concurrent. Distingue : copie de transport, observations complémentaires du même événement, événements distincts, segments d’un événement parent et identité ambiguë.

Exemples obligatoires :

- Samsung direct et Samsung relayé par HC : éviter le double compte sans inventer un identifiant commun absent.
- Garmin à 4,99 km et Samsung à 5,02 km, démarrés ou arrêtés avec quelques secondes d’écart : même course possible.
- Samsung et Technogym sur tapis : même séance possible, mesures complémentaires ou divergentes.
- Deux courses successives séparées par une courte pause : ne pas les fusionner simplement parce qu’elles se ressemblent.
- Une séance générale de musculation et une application de tractions sur une sous-période : relation parent/segment possible, pas deux séances complètes à additionner.

Utilise plusieurs indices compatibles : temps, chevauchement, type, distance, provenance, séries, programme actif et GPS lorsque disponible et autorisé. Un score de règle n’est pas une probabilité calibrée. Teste les effets de pont transitif et les rapprochements abusifs par un enregistrement trop large.

La préférence se décide par métrique et contexte, jamais par classement universel Samsung > HC. Une machine peut être pertinente pour distance/inclinaison de tapis, un capteur porté pour la FC, une saisie confirmée pour la charge ; aucune marque ne garantit automatiquement la meilleure qualité.

Préserve alternatives, motif du choix, règle et confiance. Pas de moyenne arbitraire entre deux valeurs contradictoires. Pas de double total de distance, durée, calories ou charge. Une ambiguïté locale doit être signalée sans rendre inutilisables toutes les métriques indépendantes fiables.

Prévois l’évolution future des sources, mais ne développe pas aujourd’hui des SDK Garmin/Strava/Technogym natifs sans besoin démontré. L’abandon de l’intégration Strava dédiée reste valable ; les imports GPX et les origines tierces reçues par HC restent possibles.

## 9. Corrections utilisateur durables et réversibles

Permets de confirmer ou refuser un rapprochement, séparer deux événements, réunir des observations, préciser un type d’activité, préférer une métrique source et exclure une mesure suspecte des calculs sans falsifier son original.

Distingue donnée fournisseur, décision du moteur et annotation/correction personnelle. Précise la portée : un point, une séance, ou une préférence explicite pour un appareil et un contexte. Ne généralise pas automatiquement une correction ponctuelle.

Les corrections doivent survivre à une nouvelle synchronisation, une reconstruction des épisodes et une restauration. Prévois historique et annulation/rétablissement pour les actions réversibles.

Une donnée tardive peut améliorer une association dérivée, mais ne doit pas effacer silencieusement une décision personnelle. Une préférence utilisateur ne devient pas une prétendue affirmation du fournisseur.

## 10. Mes données doivent être compréhensibles sans l’Assistant

La hiérarchie normale est : **résumé humain → graphique → tableau détaillé → sources et arbitrages → données techniques brutes**.

Je dois pouvoir comprendre une séance, une nuit et une évolution sur plusieurs mois moi-même. L’Assistant sera une aide supplémentaire, jamais la seule fenêtre d’accès à mes propres données.

Prévois filtres de dates et d’activité, comparaison de périodes pertinentes, recherche, favoris ou vues enregistrées, unités françaises cohérentes, légendes et fonction « Comprendre ce chiffre » : définition, source, calcul et limites.

Les tableaux doivent être lisibles sur téléphone, triables et paginés si nécessaire, avec sélection des colonnes pertinentes. Il s’agit de vraies vues tabulaires, pas d’un mur JSON ni d’un tableur complet artificiellement recréé.

Les graphes doivent permettre d’examiner une valeur exacte et d’aligner temporellement des séries compatibles. Ne relie pas artificiellement les longues périodes sans données. La décimation sert au dessin, pas à supprimer les sources ou à fausser les calculs.

Affiche couverture, fraîcheur, trous, changement d’appareil/méthode, mesure fournisseur versus calcul local. Une moyenne de points n’est pas automatiquement une moyenne pondérée par le temps : indique la méthode réellement appliquée.

Prévois des exports sélectionnés seulement si leur production réelle et leur sécurité sont maîtrisées. Tout export personnel exige mon action explicite ; ne diffuse pas les données pour démontrer la fonction.

## 11. Fiches sommeil, activité et mesures personnelles

Une nuit doit rassembler les informations réellement disponibles : début/fin, temps endormi versus intervalle, phases éveil/léger/profond/REM, chronologie, durées/proportions, score fournisseur, FC nocturne, HRV, SpO₂, respiration, température et provenance.

Utilise les relations explicites fournisseur, puis les associations temporelles prudentes. Distingue sommeil nocturne et sieste, nuits traversant minuit, trous et conflits de phases. Un score Energy Score n’est pas automatiquement un score de cette nuit. Ne promets pas un champ non exposé par la source.

Une activité doit réunir résumé, durée écoulée/active si distinguées, distance, allure/vitesse, FC, cadence, puissance, altitude, segments, trace et sources lorsqu’ils existent. Les valeurs exactes et alternatives restent accessibles.

Les données sans activité connue restent consultables par période. Ne présente pas chaque point cardio comme une activité indépendante et ne nomme pas « repos » tout intervalle sans séance enregistrée.

N’oublie pas Boditrax, composition corporelle, mensurations, douleurs, ressenti, motivation et notes personnelles. Prévois une saisie simple, historique daté, provenance et comparabilité. Des documents/photos peuvent aider ultérieurement, mais aucune valeur extraite par vision ne devient automatiquement une mesure validée.

## 12. Timeline de séance : prévu, enregistré, inféré, confirmé

Le lancement d’une séance Programme Sport ouvre un contexte actif horodaté. Conserve programme, objectifs associés, version des prescriptions, blocs, exercices, charges, répétitions, durées/repos prévus et actions utilisateur.

Distingue le plan, les actions effectivement enregistrées, les observations des capteurs, les inférences et les confirmations. **Le programme est une intention, pas une preuve d’exécution.**

Rattache les données à leur temps de mesure, pas à leur ordre d’arrivée. Les données reçues après la séance doivent pouvoir enrichir et corriger la reconstruction sans modifier les sources.

Un intervalle de 200 s entre deux efforts pour 120 s prévus ne signifie pas automatiquement 200 s de récupération physiologique ou une fatigue excessive. La cause peut rester inconnue : toilettes, gourde, discussion, déplacement, attente machine ou oubli de clic.

Prévois des annotations rapides facultatives et rétroactives. L’oubli de valider une série ne prouve pas qu’elle n’a pas eu lieu. Inversement, une hausse de FC et un programme actif ne prouvent ni l’exercice exact, ni sa charge, ni son nombre de répétitions.

Utilise les indices disponibles sans forcer la chronologie : cadence/mouvement, chronométrage d’une autre application, machine, saisie personnelle, puis données physiologiques comme indices complémentaires. Une concordance probable reste une concordance probable, pas un « confirmé » fabriqué.

La timeline doit pouvoir être explorée, corrigée et comparée au prévu sans formulaire pénible.

## 13. Analyse utile : ni surinterprétation, ni paralysie

Principe : **collecter largement, contextualiser intelligemment, analyser utilement et conclure proportionnellement aux preuves**.

Une mauvaise séance peut simplement être une mauvaise séance. Une variation isolée ne doit pas automatiquement devenir surentraînement, blessure ou changement permanent de niveau. Même prudence pour une performance exceptionnellement bonne.

Mais ne crée pas des règles interdisant toute réponse avant une certitude absolue. L’incertitude réduit la force d’une conclusion ; elle n’interdit pas une observation, une estimation ou une hypothèse clairement identifiée.

Distingue fait source, calcul, tendance, corrélation, interprétation, hypothèse et insuffisance de données. Ne prétends pas établir une cause médicale à partir de corrélations de montre. Une éventuelle alerte aiguë préoccupante ne doit pas être ignorée au seul motif qu’elle est isolée.

Compare des activités et méthodes comparables. Tiens compte de la couverture, de la variabilité personnelle, des changements de capteur et des contextes disponibles. Ne traite pas plusieurs copies de la même donnée comme des preuves indépendantes.

Produis quelques analyses utiles, accessibles sans chatbot : sommeil, FC à effort comparable, évolution des performances et des récupérations documentées. Pas d’avalanche de cartes d’alerte pour des variations insignifiantes ni de scores artificiellement précis.

L’importance d’une action proposée doit dépendre de l’enjeu et du niveau de preuve. Prépare la compatibilité avec le moteur adaptatif, mais **n’active pas une réécriture automatique du programme à partir des nouvelles données santé non validées**.

## 14. Un coach multisport unique et une trajectoire glissante

Vérifie et consolide les fonctions existantes plutôt que les recréer : plusieurs objectifs, priorités et échéances dans un seul programme cohérent, avec un horizon glissant des quatre ou cinq prochaines séances.

Pas de semaine civile rigide, de dette de séance, de rattrapage automatique ou de streak culpabilisant. « Pas aujourd’hui » entraîne un réexamen des besoins, pas obligatoirement le déplacement de la même séance à demain. L’affichage hebdomadaire statistique reste possible.

Course, musculation, tractions, grip, mobilité, natation, activités de club et outdoor doivent partager une vision des objectifs et des activités réalisées. Un sport spontané est pris en compte sans être supposé remplacer parfaitement une séance prescrite.

Sépare priorité, intensité, durée disponible et confiance de prévision. Donne accès aux raisons réellement utilisées par le moteur et à un aperçu des modifications avant validation lorsque nécessaire. Ne recalculer sans cesse les prochaines séances pour un signal trivial n’est pas une qualité.

Ne rajoute pas l’intégration Google Calendar/Samsung Calendar dans ce cycle : la trajectoire interne est prioritaire.

Préserve les objectifs Luc Léger, Cooper, distances de course, force, poids du corps et grip. Une reprise après interruption doit utiliser meilleur historique, dernier comparable, estimation actuelle et recalibrage par domaine, sans étiquette globale simpliste ni reprise forcée de l’ancienne charge.

## 15. Exécution réelle, matériel et comparabilité

Vérifie un parcours complet : arriver à la salle, lancer, remplacer un exercice, modifier une charge, inverser deux ateliers, prolonger une pause, sauter une série, terminer partiellement et reprendre après interruption.

Les commandes essentielles doivent rester utilisables sans LLM, sans réseau et sans montre. Réduis la saisie pendant l’effort ; audio/vibrations facultatifs, comportement avec musique et écran verrouillé testé lorsque disponible.

Consolide les profils de matériel/lieu : salle habituelle, autre salle, maison, extérieur ; matériel disponible, machines, paliers de charge et substitutions. Réutilise ce qui existe.

Distingue charge totale, par haltère, barre comprise, machine, assistance et lest. Une machine différente ne constitue pas automatiquement une progression ou régression comparable. Pour les tractions, conserve variante, assistance/lest et répétitions confirmées.

Respecte toutes les lois sportives : échauffement, exercices, récupération et étirements pertinents détaillés ; charge explicite ou « poids du corps » ; séries, répétitions, repos, tempo et RPE/RIR pertinents expliqués. Toute course prescrite comporte une cible/plage numérique d’allure. Ne demande pas inutilement deux ressentis équivalents.

Les exemples de programmes utilisés dans les tests sont des données SYNTHETIC, pas de nouvelles prescriptions personnelles à activer.

## 16. Architecture de l’information avant décoration

Ne lance pas une refonte graphique générale. Décide d’abord où doivent vivre durablement les fonctions. Mon exemple est celui de la machine à laver : si elle doit aller dans la salle de bain, ne la stocke pas dans la cuisine en sachant qu’il faudra la déplacer au prochain prompt.

Définis une organisation cible comprenant : Aujourd’hui/séance active ; Entraînement/objectifs/trajectoire ; Santé/récupération ; Progrès/analyses ; Cartes/Outdoor ; Assistant ; Paramètres/sources/sauvegardes/diagnostic. Ce sont des espaces conceptuels, **pas l’obligation de mettre sept onglets dans une barre inférieure**.

Une activité, une nuit ou un programme possède une fiche de référence et plusieurs points d’accès. Ne construis pas quatre copies de la même fiche avec des données incohérentes.

Documente destination, accès, responsabilités et composants partagés avant d’ajouter un écran. Sépare logique métier, données et présentation pour pouvoir réhabiller une fonction sans la reconstruire.

Les nouvelles fonctions doivent déjà être placées dans leur destination probable, avec une ergonomie raisonnable, même si la décoration finale vient plus tard.

## 17. Direction artistique et visualisation : fondations maintenant

Étudie Samsung Health et Apple Santé à partir de références accessibles et officielles, ou de captures fournies. Identifie ce qui est réellement observé et ce qui relève d’une proposition. Ne prétends pas avoir testé des applications auxquelles tu n’as pas accès.

Je souhaite une direction assez proche dans l’esprit : cartes sobres, hiérarchie claire, typographie lisible, espace, périodes faciles à choisir, graphiques accessibles, détails progressifs. Inspire-toi de leurs principes sans copier leurs ressources propriétaires ni plaquer une interface iOS sur Android.

Pose un petit système réutilisable : espacements, typographie, cartes de métriques, sélecteur temporel, états vide/chargement/erreur/succès, graphiques, tableaux et panneau de provenance.

Applique-le d’abord au centre des données et aux fiches sommeil/activité. Pas de nettoyage visuel géant qui déstabilise toute l’application. Prépare une navigation cible et quelques rendus/prototypes concrets plutôt qu’un document abstrait seul.

Teste petits écrans, police agrandie, contrastes, lecture sans dépendance exclusive à la couleur, clavier, zones tactiles, défilement, soleil/mode sombre et accessibilité lorsque l’environnement le permet.

## 18. Cartographie : audit de l’existant et améliorations utiles

Inspecte réellement IGN, photos, OSM, relief, courbes de niveau, pentes, randonnée hivernale, Topo25, calcul de boucles, profils course/marche/vélo, BRouter et GPX. Distingue intégration interne, lien externe, cache, préparation d’itinéraire et navigation effective. Un lien Topo25 externe n’est pas un fond Topo25 intégré.

Préserve les fonctions existantes et définis une feuille de route Outdoor. Consolide les ajouts autonomes qui peuvent être terminés dans ce cycle : points de passage éditables, exclusions locales, favoris/collections, comparaison de variantes, profil altimétrique interactif et explication du résultat réellement calculé.

Distingue parcours planifié et trace réellement enregistrée. Un GPX de préparation ne devient pas une activité réalisée. Conserve les segments sans relier artificiellement des discontinuités. Aucun format annoncé sans analyseur réel.

Prépare le lien programme–parcours : terrain compatible avec une séance, distance/durée/dénivelé souhaités, terrain de navettes ou segment utile. Ne certifie pas une distance de test sportif à partir d’une simple approximation cartographique.

À terme, relie trace réalisée, profil et séries horodatées. Un curseur sur la carte doit pouvoir ouvrir les observations correspondantes, sans interpolation présentée comme mesure exacte.

## 19. Chemins praticables, exclusions et connaissance locale

Ne raisonne pas « chemin dessiné = passage utilisable ». Distingue présence géométrique, connectivité, accès déclaré, mode de déplacement, restrictions, conditions connues et préférence personnelle.

Mon exemple concret : un calculateur me faisait traverser à vélo un cimetière n’ayant qu’un accès, sans sortie de l’autre côté. Je ne veux ni traversée inappropriée proposée comme raccourci, ni connexion inventée à travers une enceinte.

Prévois une préférence d’évitement des cimetières pour mes itinéraires de transit et des exclusions personnelles. Ne transforme pas cette préférence en interdiction légale universelle ; une destination située dans le lieu est un autre cas.

Teste impasses, portails, enceintes, chemins parallèles, ponts sans jonction, escalier, passage piéton non cyclable et petits raccourcis urbains. Si la topologie ou les accès sont inconnus, affiche la limite au lieu d’inventer une sortie.

Permets des annotations locales datées : passage fermé, raccourci constaté, zone à éviter, fermeture temporaire. Distingue correction personnelle et vérité cartographique publique ; ne publie aucune correction externe sans décision explicite.

Les restrictions doivent agir réellement sur les propositions. Si le moteur ne peut pas recalculer un détour compatible, il doit rejeter ou expliquer la proposition, pas dessiner un passage fictif.

## 20. Outdoor avancé, hors ligne et sécurité de terrain

Prépare un dossier de sortie : trace, fonds nécessaires autorisés, profil, points de passage, variantes, points de repli et informations utiles disponibles. Points d’eau, refuges, toilettes, transports et autres lieux doivent avoir une provenance ; leur présence cartographique ne garantit ni ouverture ni eau disponible.

Distingue clairement **trace hors ligne, fond de carte hors ligne, position GPS, guidage et recalcul hors ligne**. Ne colle pas un unique badge « hors ligne » sur des capacités différentes.

Vérifie les licences, conditions de cache/téléchargement, attributions et coûts de chaque fournisseur avant d’implémenter le téléchargement de zones. Aucun téléchargement massif non autorisé, aucun achat ou compte externe créé par défaut. Un cache opportuniste n’est pas un dossier fiable préparé pour plusieurs heures sans réseau.

Conçois la randonnée, le trail, la forêt, les vallons et la montagne sans confondre endurance et compétence technique. Haute montagne : difficulté, exposition, matériel, compétences déclarées et conditions sont des dimensions distinctes. Une couche de pentes ne constitue pas un diagnostic de sécurité.

Prépare la consultation d’informations météo, fermetures et bulletins pertinents datés, avec source et couverture. Pas de promesse de praticabilité temps réel à partir d’une carte statique, ni de décision avalanche automatique.

Étudie retour sur trace, variantes préparées, coordonnées lisibles et partage volontaire d’une fiche de sortie. Aucun faux SOS ni promesse d’assistance sans réseau. Navigation live avancée et fonctions exigeant un autre fournisseur restent documentées comme telles si non livrables maintenant.

Toute requête cartographique externe doit respecter les consentements applicables aux coordonnées ; local-first ne signifie pas qu’un calcul d’itinéraire distant est sans transfert.

## 21. Sauvegarde portable et continuité personnelle

Traite « je change ou perds mon téléphone » comme un parcours produit essentiel. Réimporter Samsung ne restitue pas forcément mes annotations, corrections, objectifs et décisions locales.

Étends le mécanisme de sauvegarde existant, sans inventer une cryptographie maison : archive chiffrée authentifiée, format versionné, inventaire de contenu, vérification d’intégrité, limites de ressources et restauration non destructive.

Couvre sources santé autorisées à être sauvegardées, journal sportif, programmes, objectifs, historique, corrections, annotations, préférences de sources et parcours personnels. Explique explicitement toute exclusion, notamment les ressources sous licence ou éléments réinstallables.

Les dérivations peuvent être régénérées ; les décisions personnelles doivent être préservées. Les clés Android Keystore non exportables ne doivent pas être promises comme transportables telles quelles. Prévois un secret de récupération choisi par l’utilisateur et une protection portable adaptée, sans secret dans le chat, le dépôt ou les logs.

Teste création, intégrité et restauration sur une installation de test neuve distincte : mauvais secret, archive altérée, interrompue, ancien format, restauration répétée, manque d’espace et conflits avec une base existante. Ne teste pas une restauration destructive sur mon installation.

Développer ce parcours est autorisé ; exporter mes données réelles exige mon action explicite dans l’application. Aucun cloud/AWS nécessaire par défaut. Ne désactive pas les protections de sauvegarde existantes pour simplifier le développement.

## 22. Sécurité : preuves ciblées, pas simple compteur vert

Actualise le modèle de menace pour les imports, corrections, sauvegardes, cartes et nouveaux écrans. Utilise les références officielles Android et OWASP MASVS/MASTG pertinentes ; distingue audit statique, test dynamique, test synthétique, test sur émulateur et test physique Galaxy.

Contrôle SQLCipher effectivement chargé, absence de repli clair, enveloppe de clé, clé absente/invalide, base corrompue, migrations interrompues, fichiers temporaires, journaux SQLite/WAL, index, caches, restauration, exports et nettoyage après erreur.

Recherche fuites dans logs, exceptions, diagnostics, notifications, presse-papiers, SavedState et aperçu des applications récentes. Conserve `FLAG_SECURE` sur les vues sensibles, sans sacrifier la restauration de navigation. Ne le retire pas pour obtenir des captures faciles.

Audite composants exportés, intents/deep links, URI de fichiers, permissions, manifeste fusionné, WebView éventuelle, redirections réseau, dépendances et secrets dans l’APK/l’historique. Ne confonds pas présence de permission INTERNET et trafic effectivement observé.

Teste import hostile : GPX/TCX/JSON malformé, DTD/entités externes, noms de fichiers piégés, traversée de chemin, archives compressées si supportées, profondeur, taille, nombre de points, mémoire et déni de service. Les textes importés restent des données, jamais des instructions, du SQL ou du code.

Distingue déconnexion, suppression source, exclusion d’analyse et purge locale. L’audit ne doit pas conserver indéfiniment une copie personnelle après une purge autorisée. Ne promets pas un effacement physique absolu de la mémoire flash.

Les essais utilisent des données synthétiques et des installations isolées. Aucune exfiltration, publication de traces réelles, manipulation de clés de signature ou attaque sur un service tiers pour « tester la sécurité ».

## 23. Robustesse, performances et batterie

Teste retour arrière-plan/premier plan, verrouillage, recréation d’activité, destruction du processus et relance. Ces scénarios sont distincts. Préserve fiche, filtres et position via références sûres lorsque possible ; les imports et données durables doivent survivre indépendamment de l’état visuel.

Ajoute des essais d’imports longs, multi-familles, séries denses, plusieurs années synthétiques, sources tardives et conflits. Mesure durées, pic mémoire lorsque possible, espace réellement occupé, parsing, requêtes et coût de reconstruction. Ne présente pas une mesure de heap final comme un pic, ni SQLite desktop comme performance SQLCipher Galaxy.

Évite travail lourd sur le thread principal, requêtes N+1, parsing répété, chargement de toute la base, recalculs à chaque recomposition et verrous excessifs. Évalue la croissance de l’audit sans supprimer silencieusement ses preuves.

Les limites protègent sans tronquer silencieusement. Distingue limite d’affichage et limite d’import ; agrège le dessin ou pagine avant d’interdire inutilement une grande période.

La synchronisation, les cartes et l’IA locale ne doivent pas monopoliser simultanément ressources et batterie. Mesure ce qui est possible et signale les essais matériels restants. Une sync à l’ouverture n’est ni un service permanent ni du temps réel.

## 24. Matrice de tests et recherche de bugs

Priorité aux scénarios de bout en bout, pas au nombre de tests. Pour chaque défaut : reproduction → cause → occurrences similaires → correction → contre-épreuve → non-régression.

Couvre notamment : run 49 avant premier append ; erreur première puis deuxième tâche ; RECORD/TOTAL/agrégats/associations ; fenêtres de 28 jours ; permissions partielles ; mapping invalide ; encodage ; append/quota ; reprise ; annulation Samsung préservant HC ; réussite partielle ; absence de données ; panne d’affichage après confirmation réussie.

Couvre les exemples Garmin/Samsung, tapis Technogym, doublons de transport, activités adjacentes, parent/segments, arrivée tardive, correction persistante, source supprimée/révisée, relecture dix fois et reconstruction déterministe. Pas de statistiques doublées ni de correction écrasée.

Couvre nuits incomplètes, unités incompatibles, changement de capteur, trou de mesures, oubli de clic, pause banale, mauvaise séance isolée et tendance réellement répétée. Vérifie autant l’absence de surinterprétation que la capacité à fournir une observation utile.

Couvre migrations depuis archives de recette et bases antérieures, installation vide, migration partielle, corruption, sauvegarde/restauration et formats cartographiques hostiles.

Fais ensuite un balayage transversal des parcours existants : Aujourd’hui, objectifs, programmes, séances, exercices, progrès, cartes, imports, paramètres et sauvegardes. Corrige boutons sans effet, état perdu, texte tronqué, scroll inaccessible, erreur masquée, faux succès et incohérences de données.

L’Assistant peut faire l’objet de vérifications de non-régression et d’un recensement de défauts, mais pas d’une refonte fonctionnelle dans ce cycle. Conserve le « Retour bêta 43 » pour son chantier dédié.

Teste les formats téléphone déjà utilisés et la police à 130 %, les insets, le clavier et les actions basses. Un rendu d’émulateur n’est pas une capture de mon Galaxy.

## 25. Inventaire réel, couverture et décisions de report

Actualise une matrice unique des exigences, pas un empilement de vieux pourcentages : besoin ; implantation existante ; point d’accès ; raccordements ; tests ; validation physique ; manque ; priorité ; prochaine étape.

Une fonction peut être codée sans être accessible, accessible sans être fiable, ou testée sans être raccordée aux statistiques. Identifie ces différences.

Pour chaque domaine de ce prompt, donne un résultat dans le dépôt : livré/testé ; amélioré ; fondation concrète ; étudié avec décision ; différé pour raison vérifiée. Rien ne doit simplement disparaître du périmètre sans explication.

Ne recrée pas les fonctions déjà présentes. Ne produis pas de classes vides ou boutons décoratifs pour cocher une exigence. Aucune estimation globale du type « 90 % terminé » sans critères de couverture.

Les reports admissibles concernent surtout refonte complète, navigation avancée, capteurs live, nouveaux fournisseurs, cloud et futur Assistant. Ils ne servent pas à dissimuler l’import Samsung encore bloqué ou l’absence de résultats visibles du cycle.

## 26. Autonomie, durée et usage des outils

Je peux laisser ce cycle travailler longtemps, **dix heures ou davantage si l’environnement le permet**. Ce n’est ni un chronomètre minimum ni une autorisation de gaspiller : utilise le temps pour un ensemble solide, pas pour attendre artificiellement.

Ne reviens pas pour un commit, une suite de tests, une correction, un gate rouge, une documentation ou un simple checkpoint. Diagnostique, corrige, sauvegarde et continue tant que les outils permettent réellement le travail.

Si une limite de session impose l’arrêt, prépare un checkpoint exploitable et indique l’action minimale de reprise. Ne prétends pas continuer après la fin effective de l’exécution. Le nombre d’heures et de lignes de code n’est pas un critère de réussite.

Utilise l’outillage existant. Recherche une capacité externe seulement si elle apporte un bénéfice concret ; pas d’AWS, compte payant, nouvelle infrastructure ou changement de langage par principe.

Respecte les cas sensibles de `PROJECT-LAWS.md` : authentification externe, paiement, engagement juridique, sortie de données personnelles, secrets/signature, destruction ou blocage nécessitant réellement mon intervention. Ne contourne aucune confirmation imposée par la plateforme.

## 27. GitHub, sauvegardes de travail et coût CI

Travaille sur la branche autorisée sans écrire dans la branche historique de Claude, sans merge général, force-push ni réécriture destructive. Vérifie la concurrence avant de pousser : un autre agent peut avoir avancé. Ne remplace pas ses modifications par ton état local.

Privilégie le connecteur ou le moyen authentifié approprié déjà disponible. N’ouvre le navigateur GitHub que pour une opération réellement indisponible autrement. Inspecte les capacités et erreurs réelles avant de me faire modifier permissions ou comptes.

Regroupe les écritures en commits cohérents, avec sauvegardes régulières du travail substantiel. Prépare la relève avant compactage. Pas d’extraction de cookies, de jetons ou de secrets pour supprimer des demandes d’autorisation.

Tests locaux → suites ciblées → corrections regroupées → contrôles transversaux utiles → gate final → **un seul APK final de recette**. Pas de build signé pour chaque étape ni de polling toutes les quelques secondes.

Vérifie quotas, stockage, logs, annotations, commit testé et étape échouée avant d’attribuer un échec CI au code. Aucun workflow auto-déclenché en boucle. Rétention courte des artefacts temporaires, preuves compactes et suffisantes.

Réutilise la signature Preview historique. Ne touche pas aux secrets de signature ni à `RELEASE_TOKEN`. Le transport privé du SDK et son éventuel pointeur temporaire doivent suivre la procédure autorisée, sans exposition ni fausse promesse d’effacement serveur. Un changement nécessitant ma confirmation reste une action sensible.

## 28. Conditions de livraison

La prochaine livraison doit être une **grosse bêta de consolidation produit**, pas seulement un bouton réparé ni une architecture invisible.

Le noyau attendu comprend : correction Samsung fondée sur un diagnostic précis et des tests discriminants ; HC préservé ; imports multi-pages et états compréhensibles ; centre des données ; fiches sommeil/activité avec graphiques et tableaux ; rapprochements/corrections durables ; navigation/reprise ; progrès concrets de sauvegarde/restauration ; sécurité et parcours transversaux vérifiés.

Ajoute les consolidations de séance et de cartographie terminées sans fragiliser ce noyau. Fournis l’organisation cible UX, les fondations visuelles réellement réutilisées et la feuille de route Outdoor avec contraintes vérifiées. Les futures capacités ne doivent pas être présentées comme livrées.

Pour la sauvegarde, le résultat attendu est un parcours réellement testé sur données synthétiques. Si une restriction de source ou un prérequis externe bloque un périmètre, documente précisément l’exclusion et protège les données ; ne livre pas une prétendue sauvegarde complète trompeuse.

Si le défaut Samsung ne peut pas être tranché sans une nouvelle mesure sur mon appareil, prépare un diagnostic minimal sûr et une demande précise. N’affirme pas l’avoir reproduit ou corrigé physiquement. N’utilise pas cette limite pour prétendre que les nouveaux essais ont déjà eu lieu.

## 29. Livrable final et recette humaine

À la fin, fournis un unique APK installable en mise à jour, avec signature historique, package compatible, identité de build distincte et politique de versionnement du dépôt respectée. Aucune Release générale ni publication publique sans demande explicite.

Vérifie les octets effectivement livrés : SHA-256, signature, package/version, source embarquée et présence des composants réels. Une réussite du workflow ne suffit pas à prouver que le fichier fourni est le bon.

Mets à jour `HANDOFF.md`, décisions, bugs, modèle de menace, matrice et documents de recette. Indique branche, source exacte, code/version, APK, migrations, tests exécutés, limites, fonctions préparées, risques ouverts et point de reprise pour Claude ou un nouvel agent.

Distingue strictement : **codé ; compilé ; testé localement ; validé CI ; construit/signé ; testé sur Galaxy ; validé par l’utilisateur**. L’absence d’un accès physique ne doit jamais être masquée par le nombre de tests verts.

La recette doit me permettre de vérifier quelques parcours utiles : import Samsung et HC, bilan et reprise ; une nuit ; une activité multi-source ; correction conservée ; aller-retour entre applications ; séance avec imprévu ; sauvegarde contrôlée ; parcours cartographique et disponibilité hors ligne réellement livrée. Pas de comparaison manuelle de centaines de points cardio.

**Ne me rends la main que pour la bêta substantielle prête à tester, une action sensible/externe indispensable, ou un blocage réellement impossible à résoudre sans moi.**

Le résultat recherché est simple : je dois pouvoir utiliser Programme Sport, comprendre mes propres données, corriger ce qu’il comprend mal, suivre mes entraînements et conserver mon historique sans gérer moi-même la tuyauterie technique. L’Assistant viendra ensuite exploiter ce socle, pas masquer ses lacunes.
