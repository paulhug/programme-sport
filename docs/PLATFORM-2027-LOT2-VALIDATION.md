# Plateforme Work 2027 — lot n°2, durcissement et preuves

Base **`fa68e0aa4b5b1c56f1c691d25f273cd54c754921`**. Le lot 1 est conservé ; aucun rebuild de
Run57. Claude au début : **`a6354641e9225fc9033b9c8be5e9d216709b539c`** ; avancée pendant le lot :
**`98708d2606afeece9120f73c315be4712c729eab`**, lue/testée avant checkpoint. [Compatibilité](REVUE-INTEGRATION-CLAUDE-V2.md). Un checkpoint Work, pas de
CI complète, APK, micro-bêta ou chantier créatif. Version/signature et schémas privés inchangés.

## Corrections nécessaires et scénarios

| Domaine | Preuve locale | Limite |
| --- | --- | --- |
| Scroll des six univers | [Audit des appels/gestes/effets](PLATFORM-2027-SCROLL-AUDIT.md). Profil Outdoor horizontal : un drag vertical de 60 px défile la page sans sélectionner un point | Pas de sensation/inertie/FPS Galaxy ; physique standard inchangée |
| Assistant | Offset limité à l’item ; en-tête de pagination distinct du message d’ancrage ; JSON/type/timestamp/ancre imbriquée corrompus ignorés. Lecture volontaire conservée au streaming, SavedState et recréation ; fermeture courte/longue distinguée même avec état de navigation gardé ; historique ancien accessible | Configuration/Activity simulées Robolectric, pas vraie mort de processus ni modèle Galaxy |
| Outdoor | Brouillon d’édition recréé sans commit ; insert/edit/delete/reorder/undo et IDs conservés. Memento périmé refusé. Réponse de routage non coopérative arrivant après modification du **même ID** ne remplace pas la géométrie actuelle | SavedState/UI + coroutine déterministe ; aucun GPS/terrain physique |
| Confidentialité | Vraies surfaces Compose Santé et Assistant, contexte Santé retiré, propriétaires simultanés/idempotence/verrou, nouvelle Activity avec ancienne Window libérée ; conversation générale libre après dernier propriétaire | Bits Window, pas capture/Recents/OEM. Classification libre reste heuristique |
| Transcript | Métadonnées seulement dans `assistant-viewport`, questions/réponses absentes. Chemin production lu : journal Room via SQLCipher `EncryptedDatabase.factory` | Room de test et Framework SQLite synthétiques ; pas nouvelle preuve crypto native |
| MapLibre / durée / étapes | Host natif encore testé ; `HumanDuration`, `RouteWaypointEdits` et pont Native conservés sans refonte | GPU/Galaxy ouverts ; aucune revendication d’intégration Experience |

Les tests/cas et empreintes des rapports sont dans [test-results](evidence/platform-2027-lot2/test-results.json).
**43 cas JUnit ciblés**, zéro échec/erreur/ignoré final : 30 Android Robolectric, 8 moteur JVM,
5 routage local. Les trois configurations SDK de l’unique scénario AppLock sont explicitement
comptées comme trois exécutions, pas trois parcours différents. Pas d’addition avec les 206 cas du lot 1.

## Santé : fixture mixte et protocole

`HealthMixedArchiveFixture` contient **179 records courants, 37 020 points fins**, Europe/Paris,
2021-01-01 → 2026-09-30 : 69 mesures de poids décimales mensuelles, FC ancienne par fenêtres
espacées et récente par 2 400 points/jour pendant deux semaines, appareil secondaire, activités,
pas (dont un vrai zéro), sommeil sans phases inventées, nuits traversant les DST de mars/octobre,
jours vides, trois producteurs, nanosecondes/offsets, réception en octobre distincte de la mesure.
Deux révisions tardives (poids et série FC) et un import ancien ajouté **après index chaud**.
Exclusion puis restauration et autre exclusion restent auditées ; la correction survit à la
révision de série. Pas de données privées ni de millions de lignes artificiels.

Comparaison des lecteurs Run57 et optimisé fa68e0a **inchangé dans ce lot**. Préparation froide,
imports/révisions/corrections, une chauffe de chaque lecteur, puis trois échantillons alternés
par lecteur pour le tableau. Agrégation fine : une mesure par lecteur, ordre ancien puis nouveau.
Les plages, échantillons bruts, compteurs Cursor/SQL et allocations JVM sont dans
[health-mixed-stress](evidence/platform-2027-lot2/health-mixed-stress.json).
Le fichier original `HealthMetricReading.kt` au SHA Run57 `a5616c75` a le même blob
`37f3fe913f542a9ada29b9fbd3b4b95e6084adcf` que la base pré-plateforme `9f168bc` copiée dans
l’oracle de test ; il conserve ses lectures exhaustives/corrections/liens. Les oracles ne sont
pas des chemins de production.

| Mesure descriptive | Run57 | Optimisé fa68e0a |
| --- | ---: | ---: |
| Tableau, trois temps chauds (ms) | 1 304 / 921 / 839 | 159 / 161 / 111 |
| Tableau, médiane (ms) | 921,5 | 158,6 |
| Journées interrogées | 2 099 | 123 |
| Lectures SQL du tableau | 4 199 | 248 |
| Allocations JVM approximatives, médiane | 49,0 Mo | 17,1 Mo |
| Agrégation fine, mesure unique (ms) | 2 170,7 | 657,9 |
| Journées fines interrogées | 2 099 | 42 |
| Lectures des corrections / liens | 2 099 / 42 | 1 / 0 |
| Octets de chunks bruts relus pour le fin | 13 338 943 | 13 338 943 |

Préparation froide : **228,8 ms**, 15 lectures de pages/chunks et 3 430 331 octets source.
Les lectures chaudes du tableau ne lisent aucun chunk brut. **Aucun objectif de multiplicateur**,
aucun intervalle de confiance : trois échantillons ne constituent pas une étude statistique.
Les allocations incluent les threads/banc JVM ; elles ne mesurent ni heap Android maximal,
ni mémoire native SQLCipher, ni frames. La variation des temps est conservée, pas masquée.

## Fidélité vérifiée et coûts qui restent

- Égalité complète des valeurs, descripteurs et épisodes entre lecteurs, avec révision/path,
  unité, sourceKey, dates et provenance ; records bruts courants et deux histoires révisées
  comparés exactement avant/après lectures.
- Agrégats fins égaux jour par jour à l’oracle Run57 et à l’énumération des observations
  originales corrigées : **35 939 points** de la source choisie, autres producteurs séparés.
  Fenêtres fines DST/récentes comparées avec IDs, extrema originaux, nanosecondes/décimales.
  Les maxima ex æquo peuvent appartenir à plusieurs originaux ; l’original retenu est vérifié.
- Ancres de correction physiologique conservées malgré nouveau numéro de révision ; exclu
  reste exclu, restauré reste présent, valeur révisée exacte. Résumé 999 bpm jamais compté.
  Un jour absent reste absent, tandis que le record de pas nul reste un zéro réellement fourni.
- **Coût résiduel** : 44 lectures de chunks et 13,34 Mo pour le fin, identiques dans les deux
  chemins. Les pages regroupant plusieurs dates sont redécodées par fenêtre. Le saut des
  jours vides ne résout pas ce coût, ni le nombre réel de heads d’une très grosse archive.
- **Index** : le plan de base parcourt `heads` puis lookup des révisions/projections. Un index
  `heads(revision)` **test seulement** permet à SQLite de partir de `revisions_type_time`.
  Trois lectures ensuite : 76,8 / 82,3 / 85,3 ms. Ordre/cache favorables possibles, seulement
  179 heads ; pas de migration promue sur ce contrôle. À reprendre avec densité de records
  représentative et mesure SQLCipher/appareil, en conservant l’intégrité des révisions.

## SQLCipher et niveaux de preuve

Mesure **Framework SQLite native sous Robolectric SDK34**, schéma réel du lecteur mais archive
synthétique. Inspection locale de l’AAR SQLCipher 4.19.0 : JNI Android arm64/armv7/x86/x86_64,
liens Bionic `libc.so`, `liblog.so`, etc. Aucun appareil/runtime Android natif disponible pour
les exécuter proprement ici. Pas de substitution JNI, secret, clé ou bricolage ; **aucun temps
SQLCipher** publié. Vraie mort de processus, capture OEM, sensation scroll et latence Galaxy
restent ouverts. Les P46 ne sont pas fermés par ces tests.

## Reproductibilité et incidents du banc

[Commandes](../tools/platform-2027/README.md), Gradle 9.6.0, JDK17 compilation/JDK21 tests,
SDK37.0, variante locale sans AAR Samsung, vérification stricte des dépendances.
Les suites `src/samsungTest` ne sont pas comptées. Claude a avancé d’un commit pendant le lot : 98708d2, cinq guides et corrections de frontière.
Snapshot exact 89 blobs, module Exercise compilé/testé contre Work (24 cas) ; replay Canvas natif
et frontière d’événements ciblés (2 cas). Les quatre autres modules restent sur les preuves du
lot 1, sources inchangées ; dépendance Anatomy compilée pour Exercise, pas sa suite relancée.
43 cas Work + 26 cas Claude/frontière : périmètres distincts, pas ajout aux 206 du lot 1.

Incidents visibles puis corrigés : import explicite de l’utilitaire SavedState ; activité de
probe enregistrée dans le PackageManager **de test** avant ActivityScenario (aucun manifest
produit changé) ; assertion d’extremum ex æquo clarifiée ; ordre des qualificateurs Android paysage corrigé avant validation de rotation. Un lancement Gradle concurrent a
échoué sur le verrou du cache avant de démarrer les tâches ; les validations finales ont été
sérialisées. Aucun échec final masqué par un ignoré ni nouvelle CI pour résoudre le banc.

Contrôles d’imports Compose/exposition/types/journal verts. Audit du repository : toujours le
seul ZIP historique illisible, blob inchangé ; l’audit global reste signalé en échec connu,
aucun finding sensible ajouté. [Audit](evidence/platform-2027-lot2/repository-audit.json).
Les commits locaux restent conservés si le transfert GitHub par objets est nécessaire ; arbre
local/distant exact exigé, avance normale de branche, aucun reset/force-push.
