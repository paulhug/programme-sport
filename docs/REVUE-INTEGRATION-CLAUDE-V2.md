# Revue active Work ↔ Claude — 8 octobre 2026

Base lot 1 `9f168bc`, checkpoints acquis `fa68e0a` / `2a8ad9f` ; lots 2/3 de durcissement relus/testés. [WORK-PLATFORM-2027](WORK-PLATFORM-2027.md). Claude distant revérifié : **`125f1e0c970a0e7105e26ba723cdece47fa11ed1`**, branche `claude/v2-specialized-systems`, lecture seule. Son cycle Experience reste incomplet. Aucune écriture sur sa branche, aucun module créatif ajouté au graphe produit Work.

Rapports obligatoires [phase 1](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT.md), [phase 2](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT-PHASE2.md), [alignement](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/CLAUDE-WORK-ALIGNMENT.md), plus [phase 3](https://github.com/paulhug/programme-sport/blob/a6354641e9225fc9033b9c8be5e9d216709b539c/docs/contracts/INTEGRATION-REPORT-PHASE3.md) et contrats Anatomy/Exercise Visuals lus. Rapports anciens et contrat Exercise restent partiellement datés (7 tests, absence de guide) : le **code a635** et ses tests décrivent le nouvel explorateur. Les 122 tests déclarés par Claude couvrent un autre ensemble de modules ; ne pas les confondre avec le banc Work.

## Commits apparus depuis le dernier alignement `738cb488`

| SHA Claude | Apport relu | Adaptation du lot Work |
| --- | --- | --- |
| `493b16a6278c66a850b5d7864c0a39f0e85421c3` | Traction en diptyque, mains/pieds construits, textes/cadrage et nouvelles previews | Arrêt de toute amélioration visuelle parallèle Work ; préparer le replay Android du renderer premium, pas une seconde figure |
| `feacf503f1c96ab670056fa315508920d0efda1a` | Laboratoire/contrats alignés sur la doctrine Work `9f168bc` | Requalifier les anciennes réserves sur versions réelles ; première compilation séparée des cinq modules |
| `a6354641e9225fc9033b9c8be5e9d216709b539c` | Guide bench JSON complet, repères/correction/sécurité pédagogique, rig, erreurs, frise/explorateur pur Kotlin, prototype HTML | Aucun corpus/guide/UX concurrent ; vérifier ressources et APIs, adapter drawing/événements Android, laisser Claude finir architecture/motion |

14 PNG modifiées depuis `738cb488` récupérées par SHA et décodées/inspectées : cartes, modes, extrémités, cinq planches et quatre feuilles du guide. Gain visuel visible : volumes/structures plutôt que mannequin géométrique, diptyque lisible, repères ancrés et contre-exemples pédagogiques. Ce constat n’est ni une relecture anatomique professionnelle ni une preuve de gestes/lisibilité sur téléphone ; les grandes planches denses ne doivent pas être copiées telles quelles comme un écran.

## Arbitrages sélectifs

| Domaine | Ce que Work conserve / apporte | Apport Claude et décision préparée |
| --- | --- | --- |
| Anatomie | Données, IDs/sites, restrictions/mapping compatible ; Android/Compose/chargement, pas dessin historique | Atlas 2027 candidat à reprendre : gain réel sur les previews, 141 structures/modes/thèmes. Replay natif préparé ; coût réel/interaction Galaxy et mapping persistant à finaliser, aucune obligation de garder l’écran Work |
| Exercise Visuals et pédagogie | Prescription/tempo exact, catalogue et ID ; Android/ressources/reduced motion | Prendre/combiner rig, phases, matériel et guide là où le gain est démontré. 5 exercices et **1 guide bench** ne couvrent pas 201 exercices. Illustration et synthèse non relues restent explicitement qualifiées |
| Explorateur interactif | Frontière native : coordonnées finies, horloge/lifecycle, accessibilité, haptique opt-in et état | Claude reste propriétaire du reducer et du parcours. Une dépendance de test `:content` manque au module a635 ; raccord explicite, pas « passe sans adaptation ». Filtre de rôles : sélection filtrée mais `roles` absent de `GuideView`, à vérifier aussi au niveau des opérations peintes |
| Index carte | Vraie MapLibre Native, politique réseau/offline/licences, dispatch/pinch/pan, GPS/permissions | Index Claude corrigé sur arêtes extrêmes, latitude, antiméridien : compilé/testé séparément ; candidat pour synchronisation complète carte/profil. Pas branché dans ce lot |
| Navigation | Consentement/accuracy/monotone, prudence des raccords, lifecycle Android et stockage | Continuité Claude prometteuse ; corrections reprises de Work (accuracy inconnue, 50 m, gaps non prouvés). Test simulé ≠ terrain. Préparer adaptation, pas remplacement précipité du suivi actuel |
| Praticabilité | Longueurs IGN inconnues désormais conservées pour ne pas décaler la donnée ; provenance/inconnues | Combiner `route-safety-v2` avec sources exactes, horodatage et unknown. Aucun seuil de distance ne prouve une connexion ni une sécurité absolue. Signalements persistants non livrés ; schéma chiffré/revue à prévoir si cette capacité est retenue |
| Export / quality / médias anciens | GPX corrigé et contrôle D déjà acquis sur Run57, à garder selon qualité réelle | Ne pas réintégrer un acquis ; fabrique H ancienne ne remplace pas le renderer premium récent. Export/handoff génériques, aucun SDK Garmin prioritaire |
| Today / motion / éditorial / Experience | Contrats données, durées, états robustes, consentement, benchmarks | Domaine Claude en cours. Work n’ajoute ni Today concurrent, ni corpus ni citations non validées ; raccorder ses checkpoints futurs au cas par cas |

**SUPERSEDED :** « garder Work pour Run57 », « Work garde écran/style/textes » ou anciens tests structurels utilisés comme veto durable. [Première comparaison](archive/pre-experience-2027/docs/REVUE-INTEGRATION-CLAUDE-V2.md) et réserves datées conservées. Ni ancienneté ni auteur ne protègent une implémentation.

## Preuves et reprise Claude

[Validation Work](PLATFORM-2027-VALIDATION.md) et [banc reproductible](../tools/platform-2027/README.md) distinguent compilation/JVM/Android Robolectric/CI/Galaxy. Snapshot a635 : 85 blobs code/config/ressources vérifiés, cinq modules inclus uniquement par init de test, ressource `base-fr.json` fournie explicitement au runtime de test. Replay Android de gradients/clips/tirets/glows/ombres ; texte/labels/TalkBack et coût Compose complet ne sont pas évalués par un replay géométrique.

Avant une future candidate consolidée : fetch réel, lire tous nouveaux commits et trois rapports obligatoires, requalifier ces écarts, compiler/tester les raccords, puis seulement checkpoint produit + gate final sur SHA exact. Si Claude reste interrompu, Work continue plateforme/performance/sécurité, sans figer son architecture. À son retour : lire HEAD Work + HANDOFF + contrats + cette revue en quelques minutes.

## Compatibilité après lot Work n°2 (base fa68e0a)

Claude au début : **a6354641e9225fc9033b9c8be5e9d216709b539c**. Pendant le lot, un nouveau commit apparaît :
**98708d2606afeece9120f73c315be4712c729eab** (parent a635464), relu avant checkpoint. 36 fichiers :
guide/rig/explorateur/frise/build/tests/previews/prototype ; aucun chantier Android Work concurrent.
Contrat [Exercise à ce SHA](https://github.com/paulhug/programme-sport/blob/98708d2606afeece9120f73c315be4712c729eab/docs/contracts/EXERCISE-VISUALS-2027.md)
et nouveau registre d’alignement lus. Phase 3 reste un rapport daté : le contrat/code 987 est la
référence actuelle. Claude a lui-même lu fa68e0a et repris les primitives plateforme sans les refaire.

| Frontière / écart | Observation actuelle et preuve |
| --- | --- |
| Guides / ressources | 5 guides complets, contre bench seul à a635 ; 34 sujets, erreurs et contrôles de rig. 24 tests Exercise réels contre domain-model/content Work, ressources à la demande ; pas 201 guides ni relecture professionnelle |
| Catalogue de test | `testImplementation(:content)` désormais déclaré upstream. Injection runtime retirée pour ce snapshot, conservée uniquement pour le banc historique a635 |
| PRIMARY peint | `GuideView.roles` → `VisualOptions.roles` ; replay Android compare commandes/peintures réelles pour les cinq guides, écart a635 fermé sur ce SHA |
| Événements finis | `ExplorerEvent.isFinite` protège aussi le reducer upstream ; frontière native Work conservée, compilation/test ciblé ; pas réécriture du moteur créatif |
| Lecture / mouvement réduit | Scène en lecture légère, scène arrêtée détaillée ; Play refusé en mouvement réduit pour les cinq guides. Différence d’opérations mesure aussi les fantômes : pas un benchmark isolé du modelé |
| Tempo / durées | Prescription reste autorité Work ; `RepTimeline.withPrescription` existe. Les tenues visuelles peuvent avoir un minimum 0,3 s, donc la frise ne doit pas devenir l’horloge/dose de séance. Conseil éditorial Claude sur « 1 h 50 » reçu, `HumanDuration` non refait dans ce lot |
| Today / Anatomy / motion / citations | Aucun chantier concurrent ni API produit modifiée ; sources des autres modules inchangées, leurs preuves lot 1 restent identifiées a635 |
| Navigation / map / sécurité route | APIs/IDs inchangés ; événement tardif testé après modification de même ID, aucune vieille géométrie appliquée |
| Santé / Assistant / confidentialité | Valeurs/unités/source/révisions inchangées, fixture mixte exacte ; marqueurs/recréation durcis ; adaptations Compose internes compatibles |
| Intégration Android finale | Snapshot 89 blobs du tree `447143cea74a30fd3a0985347a91340e54fc29cf` vérifiés, Exercise + dépendance Anatomy uniquement ; module non embarqué. Canvas géométrique, pas texte/TalkBack/Compose complet/Galaxy |

Les constats anciens « 1 guide », dépendance absente et PRIMARY non peint restent datés a635
ci-dessus ; ils sont **superseded à 98708d2**. 24 cas module + 2 probes ciblés nouveaux, pas les
105 cas des cinq modules relancés. [Preuves lot 2](PLATFORM-2027-LOT2-VALIDATION.md).
Aucune fusion Experience inachevée ni nouveau gate/APK. Prochain gros point après une avancée
substantielle supplémentaire ; vérifier ses contrats à nouveau avant de coder.

## Compatibilité après lot Work n°3 (base 2a8ad9f)

Claude observé début/mi-lot **be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39** ; avancée Today avant clôture ci-dessous.
Nouveaux first-parent depuis 987 : `3e4d3e3` (Editorial modèle/corpus/recherche/sélection,
563 entrées, 14 tests) et `be496c8` (fusion Work 2a8 dans Claude). Le compare inclut aussi
15 commits Work déjà acquis ; ils ne déclenchent aucun chantier redondant.
Contrat [Editorial exact](https://github.com/paulhug/programme-sport/blob/be496c88fc0a6d2fd4d3f16acb6169a0d58a9f39/docs/contracts/EDITORIAL-2027.md)
et registre d'alignement lus. 89 blobs des cinq modules précédents inchangés ; snapshot
130 blobs, dont 21 Editorial et 20 contrats textuels. Aucune fusion Experience.

| Frontière | Preuve actuelle / raccord encore requis |
| --- | --- |
| Editorial compilation | Module séparé contre Work : 14 cas upstream verts ; deux probes Android (échelle et adapter) verts. Corpus réel ni modifié ni copié dans Work |
| Editorial 10k/25k | Fixture OWN ; valeurs et recherche normalisée vérifiées. Index froid ~655/1 043 ms, chaud ~1,3…41,9 ms ; allocations significatives à 25k. Worker/cache nécessaires, pas une preuve ART/Galaxy |
| Recherche par préfixe | Expansion limitée à 64 tokens, rappel potentiellement incomplet à grande échelle. Contrat produit à discuter avec Claude, aucune réécriture parallèle |
| Historique / favoris | Deux kinds journal format 1, transaction/idempotence/pages/export chiffré ; aucun nouveau schéma. Prototype `EditorialStore` synchrone hors main, non branché au produit |
| Sélection / corpus absent | `record(): Unit` ne retourne pas le gagnant transactionnel : adapter refuse un conflit. Référence absente conservée, mais `mapNotNull` Claude la cache ; futur raccord explicite requis |
| Anatomy / Exercise | Sources identiques à 987, 134 scènes budget natif CPU/Skia, couches/thèmes/phases/zoom/reduced/NaN ; allocations génération ~0,9 Mo exercice/guide. Labels/TalkBack/GPU/frames non prouvés |
| Map / navigation / praticabilité | Sources/API identiques : preuves précédentes gardées, pas de tests module inchangé relancés pour le chat. Contrôleur froid sans géométrie et SavedState Outdoor contre-testés |
| Android reprise / backups | Base fichier reopen, restauration chiffrée, migration 17→18 ciblée, Activity Robolectric ; backup système désactivé, vraie mort de processus reste Galaxy |
| Prochain alignement | Planner local sept modules + sources Today + contrats, SHA/tree/blobs vérifiés, tâches/filters ciblés. Autres nouveaux modules Experience nécessitent toujours lecture des commits |

[Résultats et limites lot 3](PLATFORM-2027-LOT3-VALIDATION.md),
[contrat](contracts/WORK-EDITORIAL-PERSISTENCE-2027.md), [banc](../tools/platform-2027/README.md).
Anciens constats datés ci-dessus gardés pour provenance ; le présent tableau est la frontière
actuelle. Lot arrêté après un checkpoint ; prochaine intégration selon convergence Claude.

### Nouveau Today observé avant clôture

Dernier HEAD **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, parent be496c8 : Today vivant,
module pur Experience et pont natif. Contrat TODAY et deltas Editorial/alignement lus.
14 cas Experience verts. Main Work + quatre sources Today exactes en overlay externe :
compilation Compose verte sans patch Claude ; ni fusion ni suite UI complète. Snapshot final
147 blobs, tree `c336a1c1b22dab73e27d284220ada3d027a42fa8`. Code des six modules antérieurs
inchangé ; stress Editorial et budget 134 scènes gardent leur provenance be496c8.

L'intérim SharedPreferences est reconnu comme tel par Claude. Le futur raccord doit typer le
store par interface et déplacer les lectures/favoris/QuoteSheet hors main ; notre adapter
synchrone ne se substitue pas directement au store concret Today. Migration des preferences
si utilisées : validation, conflit explicite, commit puis vérification, aucune suppression
silencieuse. [Contrat Work](contracts/WORK-EDITORIAL-PERSISTENCE-2027.md).
FLAG_SECURE appelle les propriétaires Work existants ; cette compilation ne certifie pas
captures/haptique/gestes/lifecycle de la nouvelle UI. `NativeDrawOps` n'a pas de garde explicite
pour dimensions/bounds non finis : à préparer à la vraie frontière d'intégration. La preuve
des événements explorateur finis acquise reste distincte du replay de scènes atlas finies.

## Lot court pendant la pause Claude — base Work fb034954

Claude observé **125f1e0c970a0e7105e26ba723cdece47fa11ed1**, inchangé depuis le lot 3.
[Workflow 37846584822](https://github.com/paulhug/programme-sport/actions/runs/37846584822)
terminé **failure** : 73/619 exécutions app échouent sur les attentes de l'ancien titre Today
dans neuf suites ; l'audit historique échoue séparément sur le ZIP de références illisible.
Compilation passée, verdict final assemblage/Lint non atteint. Aucune relance du workflow.

Work prépare un helper de test commun pour l'ancien écran et le tag existant `today-2027`,
en gardant les assertions métier et l'absence de Today après navigation. Reproduction locale
de l'échec initial, puis neuf cas ciblés verts sur overlay exact ; pas de suite entière déclarée verte.
Ces changements de tests sont disponibles pour le prochain raccord Claude, sans écrire sur sa
branche et sans intégrer ses quatre sources Today au produit Work.

Le [rapport court](PLATFORM-2027-CLAUDE-PAUSE.md) précise les frontières encore bloquées :
store Editorial concret/synchrone, sélection transactionnelle, migration de l'intérim si utilisé,
SavedState clé jour/exercice/guide/tempo, pause/horloge lifecycle, effets opt-in, actions Canvas
accessibles, labels et validation des dimensions/offsets natifs. Aucune API produit, création
UX, corpus, visuel ou pédagogie modifié ; preuves d'échelle/budget du lot 3 conservées.

## Relais explicites Work — base 1e10499

Claude reste à **125f1e0c970a0e7105e26ba723cdece47fa11ed1** lors de l'alignement de ce lot.
21 contrats/rapports recherchés ; [inventaire et cutover](PLATFORM-2027-CLAUDE-RELAYS.md).
La compilation Today exacte et le diagnostic du workflow précédent restent acquis.

| Frontière | Raccord préparé et preuve locale | Limite conservée |
| --- | --- | --- |
| Editorial → journal | API suspend indépendante, snapshot immutable pour Claude ; sélection engagée retournée exactement, références absentes explicites ; migration transactionnelle stricte, export/restore/effacement réels | Stopper le writer provisoire au cutover. Conflit/corruption : garder source, résoudre explicitement. Aucun écran éditorial concurrent. |
| Today Android | Patch isolé sur ses composants : SavedState jour/page/plan, frises accessibles, grands textes, reprise d'Ensuite après recalcul, motion/annonces/haptique limitées au lifecycle | Tests composants/pager et SavedState Robolectric, pas Activity Today complète ou Galaxy. Aucune permission/lecture Santé ajoutée. |
| Explorer / Anatomy Android | Clé exercice/guide/timeline, pause à restauration, frame clock sans background, effets Android live, vrai Canvas Compose, inverse hit-test, guide/état producteur vérifiés, gardes Path/Paint/labels/zones | Host final/typographie des labels et graphe produit à consolider avec Claude ; TalkBack/gestes/GPU/kill physique restent Galaxy. |
| Compatibilité | Profil `claude-relays-*` distingue patch plateforme et sources exactes ; vérifie blobs, Work copié, bindings ; aucun module Claude au graphe produit | Patch lié au seul SHA 125f1e0, à revoir après delta pertinent ; cycle Experience non fusionné. |

Preuves ciblées `tools/platform-2027/evidence/relays-*.json`. Aucun nouveau gate, workflow,
APK, corpus, renderer créatif ou changement de prescription. Les coûts JVM/Canvas du lot 3
ne sont pas requalifiés en performances Galaxy.

## Host Android candidat — base Work 57467b9

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Cette règle requalifie aussi les préparations Editorial/Today/renderer ci-dessus ; les preuves
historiques n’imposent ni leur architecture ni leur adoption.

Snapshot Claude exact `125f1e0c970a0e7105e26ba723cdece47fa11ed1`, 147 blobs ;
[inventaire/statuts/preuves du lot](PLATFORM-2027-EXPLORER-HOST.md),
[interfaces et graphe candidat](contracts/WORK-EXPLORER-HOST-CANDIDATE-2027.md).

| Frontière | Capacité candidate | Décision ou preuve restante |
| --- | --- | --- |
| Explorer / Anatomy → Android | Assets et scènes worker, publication main, Canvas DrawOps réel, labels intégraux/repli, transform commun, zones exactes, scroll parent à zoom ×1 | VALIDÉ TECHNIQUEMENT — DÉCISION PRODUIT OUVERTE ; aucun ancien écran remplacé, aucun module intégré au produit |
| SavedState / lifecycle | Decode sans génération de scène, clé exercice/guide/timeline, visibilité restore sur worker, pause et première frame nulle, effets live seulement | Processus OS/ART/Galaxy non testés ; protocole et mesures locales distincts |
| Accessibilité / typographie | Phases, scrub, rôles/couches/zoom/pan en actions ; traversal et labels ×1/1,5/2, deux largeurs/deux thèmes | SelectTarget : CANDIDAT — NON INTÉGRÉ, reducer intact ; TalkBack parlé et décision de présentation à Claude |
| Graphe / contrats | Loader sans donnée démo, slots/styles/modifiers neutres ; collisions ExerciseDetails/BodyMap documentées | PRÉPARATION PLATEFORME — NON NORMATIVE ; adoption/navigation/UX/architecture ouvertes |

Le diagnostic 37846584822, la compilation Today exacte et les stress Editorial/Santé précédents
ne sont pas rejoués. Aucun gate/CI, APK, Release, corpus ou visuel nouveau.

## Lot Work autonome depuis 7c90 — Claude e867ff2 observé avant publication

Claude initial125f1e0, puis **e867ff28b1cb0e542cc848509cf9465ed451b741** : merges5b998bc/9349ca1
et features01cea7b/e867ff2 lus ; quatre commits Work déjà acquis dans le compare ne sont pas refaits.
[Compatibilité/statuts reçus](PLATFORM-2027-AUTONOMOUS.md#avancée-claude-à-la-dernière-vérification) :
Editorial/binding/Saver/worker adoptés, Today/runtime adaptés, host/bridge/policy/viewport candidats
rejetés ou superseded. Aucun changement aux cinq sources Santé/MapLibre modifiées dans ce lot.
Aucune fusion Experience dans Work. Nouveaux relais Assistant reçus, nouveaux Compose Claude
à compiler/tester sur snapshot exact dans le prochain lot de frontière ; les 27 exécutions Work
ne certifient pas ce nouveau HEAD. Mesures et preuves antérieures restent datées de leur snapshot.
