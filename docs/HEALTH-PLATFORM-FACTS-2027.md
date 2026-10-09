# Relais plateforme Santé — 9 octobre 2026

Work `chatgpt/samsung-health-android-043`, base `ed3ecdec4d9e77320ad8e9c3366c69cfc052f62b`.
Claude initial `8d7bdb32ee3f60441d346e858ab05e5294340935` ; son HEALTH-2027 §10 a été lu
à ce SHA puis relu à la clôture sur `4bafe769123ff559da0c8ff6a0045ab0b7f9d77d`
(blob contrat `42e76ee9d6345885d1c4bd5cf9d15e27eb2a274d`). Ses six nouveaux commits/12
chemins portent l’Experience, ses tests/outils et contrats ; aucun chemin de données modifié
par ce lot ne se chevauche. Registre Claude relu : `CLAUDE-WORK-RELAYS.md`
(blob `654099b913eea0d4d82a3c2406400e760c1a082d`), jamais modifié sur Work.
Aucun nouveau code Claude fusionné, compilé ou modifié. Pas d’écran, graphe,
navigation, interprétation médicale, APK, Release, version, signature ou CI complète.
Les anciens lots sécurité/CI/runtime/performance ne sont pas recommencés.

## Capacités et statut des six besoins §10

Toutes les nouvelles API : **PRÉPARATION PLATEFORME — NON NORMATIVE**. Aucun besoin
réputé adopté par Claude. [Contrat court](contracts/HEALTH-PLATFORM-FACTS-2027.md).
Réponse Work aux IDs du registre : **LIVRÉ PAR WORK — À ARBITRER**, sous les frontières
ci-dessous ; CW-HEALTH-006 ferme le besoin d’un index/table « latest » seulement pour le
chemin mesuré. Le registre canonique reste tenu par Claude.

| Besoin Claude | Réponse Work | Statut |
| --- | --- | --- |
| CW-HEALTH-001 · Phases dans les synthèses | Totaux et états compacts par source/nuit, cache dérivé existant. Pas de timeline avec perte de chemins/détails. | CANDIDAT ; compression chronologique non nécessaire au résumé livré |
| CW-HEALTH-002 · Quantités par intervalle | Relation exacte + total vérifié ou issues, fenêtre civile/DST, aucune répartition inventée. | CANDIDAT |
| CW-HEALTH-003 · Mesures exclues | Comptage borné par série/source ; scope en-têtes vs observations fines ; réactivations seulement prouvées. | CANDIDAT |
| CW-HEALTH-004 · Révisions | Métadonnée current/providerRevised issue de l’index, aucune lecture d’anciens payloads. | CANDIDAT |
| CW-HEALTH-005 · Identité des épisodes | Information déjà couverte par EventIdentityResolver ; référence neutre ajoutée, aucune heuristique supplémentaire. | EXISTANT RÉUTILISÉ ; exposition CANDIDATE |
| CW-HEALTH-006 · Dernière valeur/résumé journalier | Dernière valeur dans la fenêtre via la projection existante ; lecture groupée bornée et index physique de fin d’intervalle, après mesure. | Index/table dédiée dernière valeur NON NÉCESSAIRE sur le chemin mesuré ; optimisation CANDIDATE |

## Vérité des quantités

Les scalaires fournissaient une date de début et un ID de révision, insuffisants pour
attester des quantités cumulées. La projection porte maintenant les bornes originales
(Instant, nanosecondes), clé source et métadonnée de version. Anciennes valeurs, unités,
labels, IDs, dates et sources restent égaux lorsque les métadonnées sont retirées.

`HealthIntervalTotals` utilise des intervalles demi-ouverts. Disjoint, adjacent, overlap
partiel, inclusion, doublon exact et invalidité sont distincts. Une passe triée conserve
l’intervalle au bout le plus lointain : les inclusions imbriquées ne masquent pas les overlaps.
Métrique/unité/sourceKey restent séparées, y compris producteur/appareil/canal ; provenance
inconnue reste incertaine. Le replay du même ID/fait est dédupliqué ; deux clés distinctes
sur un intervalle identique ne sont pas une preuve de même transport et n’autorisent pas
un cumul. Collision d’ID ou deux révisions du même record : refus explicite du total.

`verifiedTotal` est null sur overlap, incohérence, version historique, lecture limitée ou
intervalle traversant la fenêtre. Une nuit traversant minuit ne subit aucun prorata. Un jour
civil peut durer 23/25 h. Aucune observation ne produit aucun total ; une vraie quantité
reçue de zéro peut, seule et cohérente, donner zéro. La précision des quantités est conservée.
Une borne de précision/exposant protège la nouvelle primitive contre l’arithmétique hostile.
`scope=RECEIVED_INTERVALS` : total vérifié des intervalles **reçus**, jamais une attestation
d’exhaustivité de la source/import. `receivedIntervalsCoverWindow` indique séparément si
les intervalles valides adjacents couvrent exactement la fenêtre ; trous inconnus restent
inconnus. Une quantité d’une seule heure ne devient pas une journée exhaustive.

## Révisions et décisions personnelles

`HealthRevisionInfo` provient des heads et révisions acceptées (`NEWER`) déjà présents.
Deux versions fournisseur acceptées prouvent un record révisé ; un conflit, stale, replay
ou simple nouvelle réception ne le prouve pas. Le marqueur concerne le **record fournisseur**,
pas une affirmation que son seul champ numérique a changé. Le source modifiedAt demeure
la seule date de modification fournisseur lorsqu’elle est reçue ; aucune date de révision
n’est fabriquée. `current` distingue source actuelle et anciennes versions à l’inspection.
La détection lit au plus 101 décisions par clé : preuve de deux NEWER → true ; historique
épuisé sans cette preuve → false ; plus de 100 versions sans preuve trouvée → null, jamais
faux « non révisé ». Un batch contient au plus 400 IDs, sans payload historique.
VersionedHealthRecord/HealthDashboardValue sans lecture de cette preuve gardent null.

Les exclusions conservent l’empreinte existante (source/temps/métrique/valeur/unité), pas
une dépendance à un indice de tableau ou à un ID de révision. Métadonnées révisées : choix
conservé ; valeur/unité/temps réellement changés : nouvelle observation, pas d’exclusion
transférée silencieusement. Aucun changement de ce contrat métier. La dernière décision
personnelle prime ; RESTORED est compté uniquement après EXCLUDE, jamais par simple présence
d’un ordre RESTORE. Rejeu de transport et révisions identiques ne doublent pas le compte.

`HealthExclusionCounts` transporte seulement nombres/série et scope, aucun contenu ou
historique de correction. Dashboard : SCALAR_HEADERS. `readHealthExclusions` : toutes les
observations interprétables de la fenêtre ≤ 25 h et des types demandés, avec les règles
existantes qui distinguent résumé source et échantillons. Non interprétable ≠ zéro ni
observation exclue prouvée. Les limites suppriment le résultat entier.

## Identité et sommeil

`HealthEpisode.identityReference` expose l’eventId, les sources stables, décisions internes,
identityCandidates et DISTINCT existants. Confirmé, forte concordance, probable non rapproché,
ambigu et distinct restent les EventIdentityKind du moteur. Aucune comparaison à 50 %
ni fusion automatique ajoutée. Observations originales et corrections conservées.

La projection `health-browse-7` ajoute seulement `_PS_SLEEP_FACTS_V1` au cache dérivé
chiffré existant. `HealthEpisodes.sleep` reste le calcul autoritaire : une chronologie source
choisie par couverture cohérente, autres chronologies gardées dans le brut, aucune somme de
sources. Totaux par stade reçu, couverture, nombre de phases et avertissements ; pas de
phases détaillées dans le cache ni nouvelle table. Présence/absence/non lu/limité/invalide
sont distincts ; trous et overlaps ne fabriquent pas de couverture. Stades inconnus restent
nommés sans inventer du sommeil. Un cache incohérent/version inconnue/exposant hostile est
INVALID ; il ne devient pas une nuit vide. Le résumé agrégé expose source choisie, autres
chronologies et état de lecture de toutes les sources.

Le backfill est le mécanisme existant, une page transactionnelle et annulable entre pages,
restreint à la fenêtre demandée. La règle dérivée invalide les anciennes projections,
jamais les octets originaux. Restore n’exporte pas ce cache, qui est reconstruit.
Aucune nouvelle table, version de schéma, clé, format portable, tombstone ou writer brut.
Un index physique reconstructible est ajouté, décrit ci-dessous ; aucun fait durable nouveau.

## Cohérence d’une lecture

`projectionStamp` compare les IDs actuels, preuve de versions et décisions personnelles
avant/après les batches. Lecture bornée à la fenêtre (≤ 20 000 en-têtes, 2 000 en fenêtre fine),
pas aux payloads de toutes les années. Import/correction/restore/effacement détecté : résultat entier
limited, aucun total ni compte présenté complet. Annulation propagée ; aucun callback de
progression ne valide des faits. Les projections et calculs restent Dispatchers.IO/Default,
aucun cache plaintext global ni valeur Santé ajoutée à SavedState/SharedPreferences/logs.

## Décision mesurée sur les lectures

La projection de la dernière valeur dans les 35 jours déjà chargés coûte environ 0,03–1 ms
sur les profils synthétiques. Aucun index « latest » ni table de résumé journalier créé.
La dernière valeur **globale** hors de la fenêtre n’est pas déduite de son absence récente.

Le goulet démontré était le lecteur journalier : 107 requêtes dans une fenêtre occupée de
35 jours. Le nouveau chemin lit les en-têtes compacts une fois, prépare scalaires/catalogues
une fois, puis conserve exactement le regroupement/jour et l’ordre des faits antérieurs.
9–11 requêtes sur ces profils ; > 2 000 records ou limite d’octets → ancien chemin journalier
borné, vérifié sur 2 100 records sans perte ni résultat limité présenté complet.

`EXPLAIN QUERY PLAN` a aussi démontré que `revisions_type_time` cherchait
`type=? AND startSecond<?` : les anciens débuts pouvaient être parcourus.
L’index dérivé `revisions_type_end_time(type,endSecond,startSecond)` permet
`type=? AND endSecond>?` pour la fenêtre récente, en conservant les intervalles qui ont
commencé avant elle. SQLite choisit entre les index ; plans vérifiés sur les profils.
Création atomique et idempotente à la frontière IO existante ; échec explicite, reprise
possible, aucune suppression/fallback. Recréation après suppression de l’index testée sur
schéma v4 avec mêmes sources. Import, correction, restore et effacement utilisent les mêmes
tables et transactions ; l’index SQLite est maintenu automatiquement.

La première création parcourt les **métadonnées** pour bâtir cet index, une fois, sans lire
les pages brutes. Ce coût froid et son allocation sont mesurés séparément ; ce n’est pas
une garantie que tout coût froid est constant. La mise à jour de règle sommeil peut aussi
mettre des anciennes pages dans la file ; seul le backfill de la fenêtre demandée décode
le brut. Annulation observée entre pages, jamais faux succès partiel.

Les mesures exactes, médianes de trois lectures, plans SQL et allocation sont dans
[les preuves](evidence/health-platform-facts-2027/local-tests.json). Les temps ne sont pas
des seuils de test ni des garanties Galaxy ; les assertions portent sur égalité des faits,
limites, plans, nombres de requêtes et absence de lectures brutes à chaud.

## Mesures de ce checkpoint

Médianes de trois lectures chaudes sur SQLite native sous Robolectric, cinq années de
métadonnées indexées synthétiques. Le comparateur reproduit l’ancien algorithme journalier
mais utilise le même store enrichi et son index physique : ce tableau isole la lecture
groupée ; les plans/index de plage sont mesurés séparément dans les preuves.

| Profil | Révisions historiques | Valeurs sur 35 jours | Ancien lecteur (ms) | Lecture groupée (ms) | Requêtes avant → après | Dernière valeur dans la projection (ms) |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Clairsemé | 61 | 1 | 7,67 | 8,05 | 5 → 9 | 0,029 |
| Dense | 43 800 | 840 | 244,43 | 90,54 | 107 → 11 | 0,915 |
| Nombreuses sources | 14 600 | 280 | 119,37 | 31,84 | 107 → 9 | 0,397 |
| Révisions | 73 000 | 280 | 314,31 | 34,92 | 107 → 9 | 0,154 |

Le profil clairsemé ne gagne rien : les reçus de cohérence ajoutent quatre requêtes.
Recherche de plage avec 73 000 révisions : 6,45 → 1,12 ms et plan filtrant sur la fin.
Préparation froide : 0,67–86,26 ms selon le profil, 1–550 pages SQLite allouées pour l’index.
Ce coût froid comprend aussi la préparation existante de la file, pas seulement le DDL.

Sept nuits / 14 000 phases : détail 434,70 ms → résumé chaud 22,24 ms ;
7 → 0 lectures brutes ; encodage des records bruts 1 122 814 octets contre 4 256 octets
de records compacts. Mêmes totaux/couvertures par stade, aucun détail fin dans le cache.
Le détail mesure sept lectures explicites + calculs ; le résumé mesure une fenêtre groupée.
Cette comparaison démontre le chemin proposé, pas un temps d’ouverture d’écran Galaxy.

## Preuves locales et frontière physique

[Résultats exacts](evidence/health-platform-facts-2027/local-tests.json) : **96 exécutions
ciblées vertes** (78 métier, 18 framework SQLite/Robolectric API 34), dont 44 nouvelles
méthodes de test et 52 contre-vérifications existantes. Tests purs et
framework SQLite sous Robolectric, compilation Android ciblée uniquement. Le snapshot
local Work est sélectif ; un filtre de test externe sélectionne les sources du lot et
les ressources APK sont désactivées. Gradle/JDK/SDK/vérification/lockfiles inchangés depuis
le banc du runtime ; aucun assemble/sign/APK. Aucun nouveau commit Experience compilé.

Contre-cas : overlaps 1/50/100 %, inclusion, doublon transport vs autre clé, ordres inversés,
minuit/DST, nombreux producteurs et années/révisions, imports tardifs, correction vs révision,
exclusion/restauration/rejeu/restore portable/effacement/tombstone, sources historiques,
phases absentes/non lues/incomplètes/inconnues/corrompues, changement en cours de lecture,
annulation et limites. Égalité exacte des anciens faits et des totaux détaillés de sommeil.

Les nouveaux chiffres comparent seulement la nouvelle synthèse sommeil et mesurent le
chemin récent nécessaire à §10. Pas de reprise des anciens benchmarks ni affirmation
« instantané Galaxy ». Archive synthétique indexée ≠ import privé réel. SQLite native JVM
et crypto portable locale ≠ SQLCipher/Keystore Android natif, mort OS, Galaxy ou énergie.
P46-08 reste ouvert : coût d’ouverture réel, backfill froid, archive privée et SQLCipher à
recetter sur Galaxy. Les constats historiques/gate/sécurité antérieurs restent inchangés.

## Relais reçus à la clôture, hors de ce lot

CW-GEN-001/002, CW-HEALTH-007 : compilation des nouveaux écrans Claude, convergence et
validation Galaxy demandées, **non réalisées** conformément au mandat courant. Le code
Claude reste séparé et non compilé. CW-TRAINING-002/003, Today/Explorer/Editorial/Assistant :
reçus, prochains lots ; aucun chantier ouvert ici. Le registre indique désormais
CW-TRAINING-001 : timing/runtime/commandes/révisions/SessionActionSafety adoptés, SessionCue
adapté, ancien raccord LiveScreen non retenu comme écran. Arbitrage consigné, aucune
modification du runtime ni adoption de ces nouvelles primitives Santé supposée.
