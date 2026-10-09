# Lot autonome Work — Santé fine et reprise plateforme

9 octobre 2026. Base Work réelle **7c90ff3e15325485e60062190c5f2f9ce7b5d2cd**,
workspace initial propre. Première action : fetch natif, refusé faute d’authentification Git ;
réalignement effectué par les refs/objets de la connexion GitHub autorisée. Aucun commit ou
travail local jeté. Claude initial/avant code : **125f1e0c970a0e7105e26ba723cdece47fa11ed1** ;
dernière vérification avant publication : **e867ff28b1cb0e542cc848509cf9465ed451b741**.
Delta final lu ci-dessous, sans chevauchement de code avec les cinq sources plateforme modifiées.
Today/Editorial UX/Explorer/Anatomy/motion/pédagogie et leurs préparations restent intacts chez Work.

## Santé : deux coûts mesurés, deux corrections bornées

La fixture est nouvelle, exclusivement synthétique : **6 000 heads scalaires sans rapport avec
la requête, deux producteurs de fréquence cardiaque, 5 000 points, quatre fenêtres journalières**
traversant le passage Paris à la journée de 23 h. Les deux séries partagent une page source
de **448 941 octets**. Chargement/import de la fixture exclu des durées de lecture.
Le benchmark 179 records / 37 020 points du lot 2 n’est pas relancé.

Trois passages alternés par lecteur, JVM déjà amorcée ; chaque passage optimisé ouvre une
session neuve. Référence : mêmes requêtes et projection de la base 7c90, sans session et avec
jointure sur revision seule. La trace test-only rétablit cette jointure sur le même stockage.
Ce n’est pas une comparaison avec Run57, dont le tableau de bord a déjà été éprouvé.

| Mesure, médiane de trois passages | Référence 7c90 | Correction |
| --- | ---: | ---: |
| Quatre fenêtres fines, ms | 86,975 | 42,041 |
| Étendue des durées, ms | 72,623–193,018 | 36,867–51,199 |
| Requêtes de chunks | 4 | 1 |
| Octets bruts relus | 1 795 764 | 448 941 |
| Allocations JVM approximatives, octets | 65 633 592 | 43 959 536 |
| Lot de 40 requêtes heads seules, ms | 183,190 | 1,974 |

Mesures natives **Framework SQLite sous Robolectric SDK34**, pas SQLCipher/ART/Galaxy. Les
allocations de tous les threads incluent le banc et restent approximatives. Trois échantillons
ne sont pas une certification de latence. La mesure heads ne comprend ni décodage ni rendu.

`HealthFineReadSession` retient au maximum **deux pages / 2 MiB de poids encodé** ; ce poids
n’est pas une borne de heap des arbres JSON. La session appartient à une seule instance de
store et à une seule agrégation ; `finally` la ferme sur succès, limite ou annulation. Aucun
cache global de plaintext ni changement de données durables. Les heads et le manifeste de page
(taille/digest) sont relus ; les pages sources sont immuables dans le store. Une nouvelle révision
reste visible. Un manifeste changé invalide l’entrée et exige une nouvelle vérification des chunks.
La fermeture abandonne les références ; les chaînes JSON immuables ne peuvent être mises à zéro.
L’effacement confirmé ferme les sessions encore vivantes ; un refus de confirmation les conserve.

La jointure ajoute `h.recordKey=r.recordKey` à l’égalité de révision pour `current`,
`overviewRecords` et `observationDays`. Le planner peut filtrer par l’index **déjà existant**
`revisions_type_time`, puis retrouver le head par sa clé primaire. Sur cette fixture typée et
sélective, le scan des heads disparaît ; le tri temporaire reste. Aucune nouvelle table, aucun
index expérimental promu, aucune migration. L’effet sur de très grandes archives de révisions
ou des requêtes peu sélectives reste à mesurer ; aucun facteur universel annoncé.

Égalité exacte des records projetés avant/après sur toutes les fenêtres : champs, valeurs,
unités, dates/nanosecondes, source/provenance/révision. L’agrégation réellement raccordée est
comparée à un oracle construit à partir des points source et d’une exclusion : compte, sommes,
extrema et jours conservés, absence sans zéro inventé. Régressions ciblées : révisions tardives,
jours DST, sources séparées, précision, corrections et série de 9 000 points sans double-compte
du résumé. Le cache est aussi éprouvé sur éviction de la troisième page, manifeste corrompu,
nouvelle révision, mauvais store, effacement et fermeture idempotente.

Coût restant : projection des fenêtres et contextualisation des points allouent encore beaucoup.
Le cache ne supprime pas ces opérations. Pas de nouvelle réécriture sans autre gain démontré.

## Reprise, sauvegarde, confidentialité

| Frontière exécutée localement | Résultat et limite |
| --- | --- |
| Room fichier, transaction annulée après écritures réelles | Réouverture par un nouveau Repository : sélection/favori engagés intacts ; tour partiel, nouvelle sélection et route non engagés absents. Ni Compose ni mort OS simulés par cette transaction |
| Journal → AEAD → base indépendante → réouverture | Historique/favori/choix engagé et toutes les révisions conservés ; ciphertext altéré refusé ; inspection sans changement ; première sélection engagée reste gagnante |
| Effacement | Conversation : toutes ses versions absentes du backup. Editorial par catégorie : tombstones et historique/favoris visibles vides, anciens événements toujours dans l’audit/export. Reset global : journal vide après réouverture. Aucune nouvelle politique de purge |
| Assistant viewport | XML réellement écrit, parsé indépendamment de l’objet SharedPreferences : fil hashé, ancre/offset/temps seulement, aucune phrase Santé. Reprise courte/longue et historique conservé ; marqueur corrompu ignoré. Commit explicite de test, pas une garantie de flush de `apply` avant kill |
| Assistant/Outdoor existants | Regressions : stream annulé non promu, arrêt volontaire durable ; étapes confirmées/IDs après réouverture, undo périmé refusé, nouveau contrôleur sans géométrie héritée. Brouillon/undo restent temporaires selon le contrat actuel |
| Santé portable AEAD + Framework SQLite | Trois révisions, correction et tombstone ; annulation après inserts réels et corruption tardive rollbackent sans table transitoire ni receipt. Preview sans engagement ; merge puis fermeture/réouverture exactement conservés ; merge répété sans doublon ; clear refusé/confirmé vérifiés |
| FLAG_SECURE | SDK34/36 : trois propriétaires, verrou global, sorties désordonnées/doubles, fenêtres indépendantes et libération tardive de l’ancienne Activity. Aucun propriétaire ne libère le flag de la nouvelle fenêtre |

Le store production conserve SQLCipher, ses migrations et l’absence de fallback plaintext.
L’AAR JNI Android dépend du runtime natif Android ; le JVM local ne fournit pas un banc SQLCipher
propre. **Aucune mesure native SQLCipher ni preuve Keystore/chiffrement de fichier ajoutée.**
Le chiffrement portable Java AEAD et les transactions Framework sont des preuves distinctes.
Auto Backup/transfert système restent désactivés ; réinstallation nécessite export/restore explicites.
Pas de nouvelle donnée durable en preferences, pas de promesse de brouillon durable créée.

## MapLibre : lifecycle et révocation

Deux défauts de plateforme corrigés, sans changement du design, des gestes ni des autorisations :

- La fin d’une ancienne coroutine annulée pouvait désinscrire sa requête de la liste après
  démarrage de sa remplaçante. Elle ne désinscrit désormais que son propre Job courant. Un test
  synchronise les deux jobs puis révoque le consentement : la remplaçante est annulée, sans réponse.
- Un changement de LifecycleOwner détruisait le MapView, puis réutilisait la vue mémorisée avec
  le même Context. La durée de vie native, la vue, l’hôte AndroidView et l’état carte partagent
  désormais la clé Context/owner. Les callbacks retardés après destruction sont ignorés.

`NativeMapLifecycle` ne porte que les appels natifs. LifecycleRegistry rejoue l’état courant ;
start/resume/pause/stop/destroy sont ordonnés/idempotents, les callbacks mémoire post-destruction
ignorés et les références des appels libérées. Tests SDK34/36 avec compteurs d’appels, pas MapView
JNI. Le vrai transport coroutine est éprouvé avec un loader synthétique sans socket ; refus du
consentement, bulk offline, style distant/hôte non autorisé et dispatch View natif sont rejoués.
GPU, consommation mémoire réelle MapLibre et reprise physique restent hors preuve.

## Preuves et coût de reprise

**27 exécutions ciblées vertes**, zéro échec/skip : 17 nouvelles et 10 régressions.
Compilation réelle Work Android/Compose ; Gradle9.6, JDK17/21, SDK37.0/buildtools36.0.0,
verrous/checksums et vérification stricte conservés. Aucun overlay/compilation Claude supplémentaire,
gate complet, workflow, APK, Release ou artefact massif.

[Sélection, méthodes et hash inputs/XML](../tools/platform-2027/evidence/autonomous-android.json),
[mesures brutes/plans](../tools/platform-2027/evidence/autonomous-health-fine.json),
[médianes](../tools/platform-2027/evidence/autonomous-health-summary.json),
[alignement](../tools/platform-2027/evidence/autonomous-alignment.json).
Les XML du lancement courant remplacent les précédents ; les deux premiers tests de mesure
exploratoire ne sont pas additionnés. Le petit planner `work_probe_plan.py` imprime une sélection
Work par domaine, sans exécuter quoi que ce soit ; la mesure fine demande `--measure-health`.
Les anciens benchmarks et les surfaces Claude ne sont jamais ajoutés par défaut.

Toute préparation destinée à Claude demeure candidate et non normative jusqu’à son adoption
explicite ; ses arbitrages reçus sont consignés ci-dessous, sans intégration Work. Mort OS/power-loss, FLAG_SECURE physique, Keystore,
SQLCipher et MapLibre natif/GPU restent des validations appareil. Lot arrêté après un checkpoint.

## Avancée Claude à la dernière vérification

Depuis 125f1e0 : merges `5b998bc`/`9349ca1`, fonctionnalités `01cea7b`/`e867ff2` ; le compare
inclut aussi quatre commits Work déjà acquis, non refaits. Contrats Assistant Resume, Today,
Editorial, Exercise et alignement lus ; code SavedState/worker et patch Assistant inspectés.
Claude importe Work jusqu’à 7c90 dans sa branche. Aucun changement Claude aux cinq sources
Santé/MapLibre de ce lot ; types de journal et stockage utilisateur inchangés.

| Frontière | Décision Claude / suivi Work |
| --- | --- |
| Editorial durable, binding, NativeDrawOps/AndroidSceneViewport | ADOPTÉ PAR CLAUDE ; références retirées maintenant explicites, intérim supprimé chez lui. Aucun nouvel écran éditorial Work |
| Today | ADAPTÉ PAR CLAUDE ; cycle/SavedState/actions gardés, présentation d’une référence retirée décidée par lui |
| Saver / scène worker Explorer | ADOPTÉ PAR CLAUDE ; code sans scène au restore. Une phrase finale du contrat Exercise §10 reste périmée à ce sujet |
| Runtime Explorer | ADAPTÉ PAR CLAUDE ; état/lifecycle/effets conservés, gestes et sémantique dans son hôte |
| Host candidat, bridge accessible, selection policy, viewport compensé | REJETÉ / SUPERSEDED par son écran, SelectTarget et cadre stable. Sources candidates gardées comme références historiques, sans imposer réemploi |
| Assistant reprise | Nouveau contrat de journée dans `experience-2027`, mécanique viewport inchangée. Relais nouveaux : contextNoteFr, retour à lecture, ON_RESUME aligné à sa règle ; reçus, pas réalisés dans ce lot indépendant |
| Android des nouvelles surfaces | Compose annoncé non compilable chez Claude. Snapshot exact/compilation/tests ciblés à prendre au prochain lot de frontière ; les 27 tests Work ne le certifient pas. Pas de fusion ni CI supplémentaire maintenant |

Les tests de durabilité portent le store/viewport Work actuel, pas les nouveaux parcours Experience.
Ce delta ne déclenche ni répétition du lot, ni reprise créative, ni relance de l’ancien overlay125f1e0.
