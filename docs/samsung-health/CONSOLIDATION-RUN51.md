# Consolidation après retour physique Run50 — cycle Run51

État de travail, pas une livraison. Base reprise : `9171432c02024b745f19c001bfc91c221be65a1c`,
0.43.0 / 53. Mandat : [DIRECTIVE-RUN51](DIRECTIVE-RUN51.md). Aucun nouveau build signé à ce stade.

## P0 consultation : défaut reproduit et correction engagée

Le chemin Run50 `HealthDataWorkspace.overview → current(types=Exercise/Sleep/Distance/Calories)
→ HealthEpisodes.build` conservait les records complets des activités Samsung, donc leurs
`SESSIONS.log`, GPS et phases imbriquées, puis construisait les points et associations.
Le budget de 64 MiB concernait les pages JSON sérialisées, pas leur expansion en objets,
leurs copies et les points dérivés. La pagination de 20 épisodes arrivait ensuite, trop tard.
Le précédent test pluriannuel utilisait des enveloppes d’exercice HC sans log imbriqué :
il ne couvrait pas cette amplification Samsung. Un contre-test reproduit maintenant
1 800 points chargés par l’ancien chemin pour une simple liste, zéro par le nouveau chemin,
avec les 1 800 points toujours présents dans le détail et l’original intact.

Ce défaut architectural est établi par le code et le test synthétique. Il ne constitue
pas une attribution certaine du crash Galaxy privé, dont ni stacktrace ni archive ne sont
disponibles ici. La sonde JVM synthétique isolée confirme l’amplification : avec **256 MiB de heap**,
365 événements / 438 000 points (environ **33 453 345 octets JSON**, donc sous l’ancien
budget de 64 MiB) provoquent `OutOfMemoryError` en conservant les séries du mode `legacy`.
Le mode `indexed`, même générateur et même limite, termine avec 365 épisodes et zéro point
fin en liste. C’est une preuve d’allocation JVM, pas un essai Android/SQLCipher/Galaxy.
Reproduction : `gradle -I tools/health_archive_memory.gradle :domain-model:healthArchiveMemoryIndexed` ;
la tâche sœur `:domain-model:healthArchiveMemoryLegacy` **doit échouer par OOM** dans son
processus isolé et ne fait pas partie d’un gate normal censé rester vert.

Corrections engagées :

- schéma santé 3 : index compact chiffré dérivé, file de reconstruction persistante, une page
  à la fois, sans réécriture des sources ; migration ne décodant pas toutes les archives ;
- reconstruction à la demande de la période consultée, requêtes SQL bornées et lectures
  chaudes sans décodage brut ; confirmation/restauration enfilent leurs nouvelles pages ;
- consultation indépendante de l’import, fenêtres de 1/7/28 jours, navigation et saut de date ;
- détail chargé par fenêtres 15 min/1 h/6 h/24 h ; un dépassement garde les contrôles ouverts ;
- indices d’origine des tableaux conservés pour les références et corrections de points ;
- historique source : références seules dans la liste, original chargé au clic.

## P0 datation : aucune correction par supposition

Les deux lecteurs existants utilisent les `startTime/endTime` de mesure ; `importedAt` et
`modifiedAt` sont des champs d’audit distincts. La reconstruction prend aussi les dates de
mesure, sans repli sur l’import. Le cas mars → réception/mise à jour octobre passe sur le
stockage et la reconstruction synthétiques ; les contre-tests SDK multi-familles Samsung et HC passent.

L’audit compare l’enveloppe avec les sessions imbriquées, signale les intervalles invalides,
les sessions extérieures, chevauchantes ou l’écart enveloppe/session unique. Il ne déplace
jamais un événement en devinant quelle date serait vraie. Les écarts restent visibles dans
la fiche ; les comparaisons temporelles les excluent. Les dates brutes et dates d’audit ont
des libellés séparés. La cause des activités privées datées d’octobre n’est pas encore prouvée.

Références SDK primaires consultées :

- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data/-health-data-point/index.html
- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.data.entries/-exercise-session/index.html
- https://developer.samsung.com/health/data/api-reference/-shd/com.samsung.android.sdk.health.data.request/-data-type/-exercise-type/index.html

## Références physiques et suite du cycle

Run50 Galaxy : inspection tactile d’un point précis et pause/reprise ultérieure de séance
validées par le propriétaire. Ces constats ciblés sont conservés, pas étendus à d’autres fonctions.

Reste : terminer les preuves P0, l’accès Assistant local borné et la retrouvabilité des objets,
la généralisation des parcours, recherche/POI/qualité topologique, vrai paquet hors ligne,
consolidation navigation, tests volume/sécurité/restauration/non-régression, gate global et
un seul APK signé substantiel. Aucun de ces chantiers n’est déclaré terminé par ce document.

## Recherche Outdoor préparatoire

Le connecteur IGN accepte déjà les points intermédiaires ; le verrou boucle est dans
`RouteRequest`, la validation de fin de tracé, le contrôleur et l’UI. Réutiliser ce moteur.
L’autocomplétion IGN expose POI BD TOPO, adresses BAN, biais `lonlat` et filtre `bbox`.
Les serveurs de tuiles publics OSM raster et vector interdisent le téléchargement hors ligne
massif ; ne pas les détourner. Les extraits vectoriels BD TOPO par WFS sont une piste distincte
pour un paquet local, à valider en licence, couverture et rendu avant de promettre une carte.

Sources primaires :

- https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/autocompletion/
- https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/diffusion/wfs/
- https://operations.osmfoundation.org/policies/tiles/
- https://operations.osmfoundation.org/policies/vector/
- https://www.data.gouv.fr/datasets/bd-topo-r

## Checkpoint local P0

Les six classes ciblées passent : **28 tests, zéro échec/erreur/ignoré**.
Archive/index/détails, migration v1→v2→v3 et rollback, dates SDK multi-familles, parcours
sommeil/course, choix de métrique et restauration d’écran après arrière-plan/recréation.
Les rapports JUnit et la sonde mémoire sont dans `docs/evidence/run51-p0/`.
Une régression de feedback après correction a été détectée puis corrigée : ne plus
démonter la fiche pendant sa relecture, conserver son état pour le même épisode/fenêtre.
Le gate global du cycle et les essais volumétriques pluriannuels restent à exécuter après
les autres chantiers. Version inchangée ; aucun APK/CI supplémentaire.

## Checkpoint Assistant local et destinations d’enregistrement

Cinq requêtes typées : distance course/trail d’un mois, dernières sorties vélo, évolution de FC
explicitement au repos, deux sorties de 4,9–5,1 km, indices descriptifs de difficulté. Fuseau et
bornes exclusives visibles, dates de mesure seules, distances canoniques et ambiguïtés exclues.
Une demande « cette séance » demande le référent ; une insuffisance n’est ni zéro ni incapacité.
Recherche récente par fenêtres de 28 jours vers l’historique, sans charger les logs des séances.
Bornes de lecture explicites : 2 000 résumés/fenêtre, 4 000 épisodes/analyse ; aucune limite
sur la conservation brute ni troncature présentée comme résultat complet.

FC au repos : uniquement la famille HC explicitement nommée, médianes quotidiennes puis par
moitié de période, appareils/méthodes séparés, trois jours minimum par moitié. Une FC basse
ordinaire ne se substitue jamais à cette mesure. Comparaison 5 km : distances réelles, temps
écoulé avec pauses, aucun chrono artificiellement recalé. Difficulté : écarts descriptifs,
contexte absent nommé, causalité jamais établie.

Le modèle ne reçoit que les faits pertinents et références bornées ; aucune base brute, GPS,
note ni titre source libre. Résultat déterministe intact, fragments modèle non diffusés.
L’ajout éventuel sélectionne des paragraphes de méthode vérifiés : une liste noire de mots
ou de chiffres ne suffirait pas à empêcher une réattribution ou un nombre écrit en lettres.
« Voir pourquoi » et réglage d’accès local disponibles ; protection des captures Assistant.

Les confirmations enregistrent le reçu explicite et les liens vers les identifiants réellement
écrits : programme, objectif, séance, activité rapprochée, mesure, douleur. Programmes affiche
les séances prévues et l’accès aux programmes inactifs. Le lien reste dans les anciens tours.
Une destination supprimée est signalée, sans création d’un objet fantôme.

Preuves locales : **17 tests moteur + 27 tests Android/Robolectric**, zéro échec/erreur/ignoré,
rapports dans `docs/evidence/run51-assistant/`. Archive multi-fenêtres et conversation après
réouverture, absence d’appel hors sujet/désactivation, modèle mal attribuant septembre/octobre,
valeurs en lettres, reçus canoniques, programme après recréation puis hub. Sources synthétiques ;
aucun test Galaxy, chiffrement natif SQLCipher ou exécution du modèle natif prétendus ici.

Recherche Outdoor : requêtes publiques réelles WFS/complétion IGN du 4 octobre 2026 réussies.
`BDTOPO_V3:troncon_de_route` expose géométrie 3D, nature, privé, accès piéton et restrictions ;
`detail_hydrographique` expose cascade/source ; la complétion renvoie Lac Sainte-Anne, Ceillac,
05600 avec catégorie lac. `ELEVATION.CONTOUR.LINE:courbe` est annoncé par GetCapabilities,
licence et contenu encore à vérifier avant activation. Aucune nouvelle source réseau activée
par ce checkpoint. BD TOPO sous Licence Ouverte 2.0, confirmée par l’IGN et sa fiche publiée :
https://www.ign.fr/institut/des-donnees-et-logiciels-ouverts-au-service-de-la-nation
https://www.data.gouv.fr/datasets/bd-topo-r
