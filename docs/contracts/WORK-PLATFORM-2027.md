# Contrats Work pour Experience 2027

Interfaces existantes + primitives du lot plateforme. À lire par Claude avant de raccorder ses univers. Aucun layout ni flow imposé. Les [lois](../../PROJECT-LAWS.md) et [frontières](../BOUNDARIES-2027.md) dominent ce document. Les contrats peuvent évoluer avec compatibilité et garanties démontrées ; une classe n’est pas sacrée.

## Santé : vérité et lecture

| Objet / accès réel | Contrat que l’Experience doit préserver |
| --- | --- |
| `RawHealthRecord`, `RecordKey`, `MeasureTime`, `Provenance` | Source/type/ID opaques ; dates mesure/source, réception et modification distinctes ; offsets manquants restent manquants ; JSON source et révisions intacts |
| `VersionedHealthRecord`, `HealthDashboardValue`, `EpisodeMetricPoint` | Révision/path et provenance retrouvables ; précision décimale/nanosecondes ; projection, point original et résumé fournisseur distingués |
| `HealthMetricDescriptor`, clé `metric|unit|sourceKey` | Unités et appareils/producteurs séparés ; aucune fusion parce que les dates ou noms se ressemblent |
| `HealthMetricDayAggregate`, `HealthMetricAggregates` | Count/sum pondérés, extrema **originaux** avec ID/date/source ; jour absent ≠ zéro ; agrégat clairement calculé |
| `HealthCorrections` | Choix personnels audités par identités stables ; exclusions/restaurations appliquées sans réécrire le brut ; après correction, relire/invalider l’agrégat |
| `HealthRecordWindow.limited` et résultats `limited` | Une limite ne donne pas un total/tendance rassurant partiel. Le chemin archive/détail reste accessible ; état absent, erreur et partiel distincts |
| `bounds()`, `observationDays(from,until,zone,types)` | Bornes **source**. Dates occupées conservatrices, couvrant les intervalles/DST/fractions ; `null` signifie repli exhaustif, jamais « pas de donnée » |
| `prepareDashboardIndex()`, `indexBrowsePage()` | Projection reconstruisible ; première préparation par instance, confirmations/restaurations/révisions alimentent la file. Schéma SQLCipher 4 inchangé, aucune migration destructive |

`readDashboard` tourne hors UI, prépare les pages bornées puis consulte les journées occupées récentes d’abord. Les plafonds existants restent déclarés : refus complet de l’aperçu limité, aucune troncature silencieuse d’archive. Progress callback sur worker : le raccord Compose doit utiliser un état sûr/dispatcher approprié, pas exiger un aller-retour Main par jour absent.

`readHealthMetricWindow` garde les points fins originaux dans une fenêtre bornée. `correctionsOverride` évite une lecture répétée au sein d’une requête, `includeEpisodes=false` évite liens/épisodes inutiles pour l’agrégation. Ce sont des options internes de lecture, pas une permission d’omettre la provenance.

`readHealthMetricAggregation` lit uniquement les dates source occupées du type demandé, avec repli exhaustif ; les fenêtres/limites restent explicites. Pour un détail fin déjà identifié, l’aperçu n’est pas recalculé en parallèle. Pas de parsing lourd ni requête SQL pendant une recomposition. Le benchmark cinq ans est **synthétique**, pas SQLCipher/Galaxy ni validation de toutes densités ; première information utile et latence sur archive réelle restent à mesurer.

## Durée humaine centrale

`HumanDuration.seconds(Long|Double?|BigDecimal, Precision, Locale)` et `minutes(Long,…)` servent uniquement à l’affichage. `GENERAL` pour les durées courantes ; `SECONDS` lorsque le reliquat compte ; `EXACT` garde les décimales (Santé) ; `SPORT_REST` peut garder `90 s`. Absence explicite, invalides rejetés, longues durées sans overflow, séparateur selon locale. Allure/km et horloge live restent des conventions distinctes. Ne jamais parser ce texte pour stockage, statistiques, dose ou prescription. `TrustedHealthDisplay` conserve son contrat exact.

## Étapes et géométrie

`RouteWaypointEdits` : `insert`, `replace`, `remove`, `move`, `change`. Entrée intacte, validation de la liste entière avant commit, IDs uniques conservés par modification/réordre, maximum actuel 16. `RouteWaypointChange(before,after)` est sérialisable ; undo valide aussi le memento et n’est applicable que si l’état courant égale exactement `after`. Une annulation périmée est refusée, jamais appliquée sur un autre parcours.

Recherche/édition = brouillon : ouvrir ou abandonner la recherche ne modifie pas les étapes ni ne remplace la route validée. Le choix d’un lieu constitue le commit ; un changement de points invalide la géométrie actuelle et déclenche le recalcul explicite. SavedState conserve étapes, édition et undo pour recréation ; parcours confirmés restent dans le journal chiffré. SavedState/recréation simulée ≠ preuve de mort réelle du processus Android.

Le cache validé de `RouteService` réutilise les tronçons dont les extrémités/contraintes sont identiques. Ne pas copier une géométrie ancienne sur un tronçon modifié, ne pas raccorder des points voisins/croisements, ne pas inventer un accès. Les segments IGN sans attributs gardent leur **longueur avec nature inconnue**, afin de ne pas décaler la praticabilité des segments suivants.

## Android : gestes et conversation

`NativeMapGestureHost` protège le dispatch natif à chaque début de séquence Android (`DOWN`), car l’état d’interception est réinitialisé au début d’un geste. Aucun MotionEvent reconstitué ni facteur de vitesse artificiel. Un `POINTER_DOWN` désactive le tap pour toute la séquence ; `UP`/`CANCEL` libère l’interception. MapLibre garde reconnaissance de pan/tap/pinch, caméra, boutons zoom, suivi GPS et lifecycle. Le test du host utilise une vraie View native dans un scroll Compose ; MapLibre GPU/Vulkan reste à constater sur Galaxy.

`AssistantViewport` stocke seulement ID d’ancre/offset/nombre chargé/position récente/date de visite. Aucun message ou contexte Santé dans les préférences. 32 marqueurs par fil hashé ; le transcript reste dans le journal chiffré et paginé. Validation du marqueur (fenêtre actuellement 0…2 000 messages) n’efface pas le transcript ; une position hors budget nécessite un raccord de pagination/seek avant conservation arbitrairement profonde.

`AssistantViewportPolicy.restore` distingue courte absence d’absence longue ; défaut technique configurable 6 h, **pas une décision UX finale imposée à Claude**. Après plusieurs jours, retour récent possible en conservant les anciens tours et leur fil. Le marqueur n’est pas un résumé de conversation ni un contexte temporel pour le modèle.

`ChatThread` suit les nouveaux messages/streaming seulement tant que la personne suit le bas ; un drag volontaire vers l’historique suspend ce suivi. Scroll final = taille/offset de l’item réellement mesuré, pas mille pixels ni `Int.MAX_VALUE/2`. Le dispatcher de lifecycle enregistre pause/sortie et applique la politique à la reprise. Pas de retour en bas parce qu’un ancien tour reste visible.

## Confidentialité et future pédagogie

[Matrice FLAG_SECURE](../PLATFORM-PRIVACY-2027.md) : conserver les propriétaires imbriqués, verrou indépendant, acquisition avant affichage d’une ligne sensible. Un filtre visuel n’est pas une suppression de données ; une conversation générale ne donne pas accès au modèle à toute la base. Classification libre = heuristique, contexte `health_metric` = connu.

Modules Claude compilés/testés dans un snapshot identifié, pas dans le produit. Adaptateur de dessin natif d’essai dans `tools/platform-2027`, aucune nouvelle dépendance de production. Chargement d’atlas hors fil principal, chemins/brushes compilés une fois, labels/TalkBack à raccorder séparément, même information sans mouvement/haptique. Valider coordonnées/facteurs/deltas finis à la frontière Android ; ne pas changer le moteur créatif de Claude pendant son interruption. Catalogue général et tempo prescrit restent propriétaires de leurs faits : aucun guide générique ne réécrit une prescription numérique.

## Durcissement lot 2 (base Work fa68e0a)

Aucune API de faits Santé/étapes/MapLibre ni sérialisation de transcript changée. Les marqueurs
Assistant mal formés, de mauvais type SharedPreferences, à timestamp négatif ou ancre historique
invalide sont ignorés. Un offset positif arbitraire ne peut plus franchir plusieurs messages :
le seek est borné à l’item mesuré. SavedState garde la lecture volontaire ; une longue fermeture
reste prioritaire même si la navigation a conservé l’état. La rotation/recréation se vérifie
séparément de la mort réelle du processus. Aucun message/contexte ajouté aux préférences.

Le profil Outdoor arbitre désormais l’axe horizontal, comme les séries Santé/Progrès. Les retours
programmatiques vers recherche/carte restent des actions explicites. Aucun facteur de vitesse
ou fling Android modifié. [Audit global](../PLATFORM-2027-SCROLL-AUDIT.md).

La fixture mixte vérifie 179 records / 37 020 points fins, corrections conservées après révision
de série, deux DST et imports tardifs. Les lecteurs optimisés de fa68e0a restent identiques.
Un index `heads(revision)` est **uniquement expérimental dans la base synthétique du test** ;
pas de migration/schema de production sur ces mesures. [Résultats et limites](../PLATFORM-2027-LOT2-VALIDATION.md).

## Persistance et frontière Editorial — lot 3 (base Work 2a8ad9f)

[Contrat Editorial](WORK-EDITORIAL-PERSISTENCE-2027.md) : métadonnées utilisateur séparées
du corpus, deux kinds versionnés dans le journal existant, aucune table/migration SQLCipher.
Première sélection engagée conservée, favoris/historique durables, export/effacement intégrés.
Adapter Claude de test seulement ; aucune UI, citation, sélection ou ressource créative reprise.
Son API synchrone exige un worker et un raccord au résultat réellement engagé ; corpus absent
reste une référence conservée, jamais un effacement implicite. [Matrice backup/reprise](../PLATFORM-2027-PERSISTENCE-MATRIX.md).

Les chunks Assistant non engagés et brouillons Outdoor sans Bundle ne sont pas promis durables.
Cold repository et Activity Robolectric ne constituent pas un vrai kill Android. Les budgets
10k/25k Editorial et 134 scènes Android CPU/Skia sont descriptifs, pas des promesses Galaxy.
[Preuves](../PLATFORM-2027-LOT3-VALIDATION.md), dernier Claude exact 125f1e0, Experience inachevée.
