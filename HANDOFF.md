## Pré-candidate Galaxy 2027 — source avant gate signé — 10 octobre 2026

Branche exclusive `chatgpt/samsung-health-android-043`, base **5e1d30e**. Borne produit
Claude **21cc301**, dernier HEAD de coordination **941027a0** : seize commits Editorial
postérieurs exclus, aucun nouveau relais P1 plateforme compatible. Version **0.46.0/56**,
clé Preview historique et politiques natives/backup/SEC-O2 inchangées.

Lire [le rapport](docs/PRE-CANDIDATE-GALAXY-2027.md),
[le protocole Galaxy A–J](docs/RECETTE-GALAXY-EXPERIENCE-2027.md) et
[les preuves](docs/evidence/pre-candidate-galaxy-2027/).
**Local terminé** : neuf modules, **2 494 cas** qualifiés sans échec/erreur/ignore ; passe UI
complète puis seul contre-test de 36 cas nécessaire. Compilation Samsung Preview et
Lint zéro erreur (39 avertissements conservés). P46-06 corrigé en affichage sans mutation
des valeurs ; Explorer respecte le mouvement réduit ; diagnostics techniques non sensibles.
Fixtures asynchrones corrigées, assertions de vérité durable/restore et métadonnées Santé
conservées. Les chemins d’intégrité natifs, MapView, GPS et privacy restent identiques. Huit cas natifs
frais verts API34 TCG : SQLCipher JNI, Keystore logiciel, service, offline, consentement
Santé ; force-stop réellement observé et lecteur dans un nouveau processus. Écrivain
interrompu non compté comme test réussi ; ni Galaxy, TEE, LMK ou reboot.

**VALIDÉ CI FULL-HISTORY** : runs 58 et 59, checkout complet avant secrets, graphe et
scan sans constat supplémentaire ; run59 : 556 commits, 39 refs, 5 813 couples chemin/blob.
Le checkout local incomplet n’est pas promu à ce niveau. **Non encore livré dans ce commit
de source** : gate global final, assemblage signé et APK. Le run59 `38038075833` s’est arrêté
sur une course du test Samsung : bouton cliqué pendant sa désactivation asynchrone de
reprise. Seule l’attente de disponibilité du test est corrigée ; neuf pages, trois records
et confirmation unique restent exigés. Aucun changement produit après `f44540c`.
Le run60 `38039754088` a passé le correctif Samsung, puis trouvé une autre course de
fixture : le titre de semaine Today s’ajoutait entre les snapshots du test de backup.
Seule sa préparation est stabilisée (phrase/titre engagés puis sortie de Today avant
reset) ; activité, références, secrets, journal exact et restore explicite restent testés.
Run60 : 557 commits, 39 refs, 5 820 couples chemin/blob ; aucun APK, nettoyage réussi.
Le SHA privé facultatif SDK utilise le transport Git blob existant, avec checksum officiel,
sans nouveau secret ni AAR dans l’arbre. Aucun APK intermédiaire, Release, tag ou nouvelle clé.

Le run61 `38041290083`, source **2edd2c6**, a passé les **2 494 tests**, le Lint,
l’assemblage signé, le certificat Preview historique, l’identité **0.46.0/56** et les
26 contrôles de sécurité APK. Le contrôle de classes a ensuite refusé deux anciens
écrans Santé supprimés par la convergence. Il exige désormais les trois implémentations
réelles Santé 2027 (univers, lecteur borné, graphes), avec contre-tests d’absence :
16 tests Python CI, trois ressources et contrôle de l’APK interne existante verts.
Aucun code produit changé. Run61 : 559 commits, 39 refs, 5 836 couples chemin/blob ;
aucun artefact livré, nettoyage réussi. Le gate global vert est une preuve distincte
de cette livraison encore bloquée ; nouveau workflow requis sur ce correctif ciblé.

Le run62 `38044537127` a terminé 1 062 cas UI avec un seul échec de fixture Benchmark :
la lecture de racines sémantiques dans `repositoryFixture` provoquait une mesure Compose
réentrante pendant le démarrage/chargement repository. Le helper pompe désormais Main
sans demander de layout ; aucune assertion métier, donnée ou dispatcher produit changé.
26 contre-tests Benchmark, backup, Coach et sécurité verts sur leurs configurations API34/36.
Run62 : 563 commits, 39 refs, 5 863 couples chemin/blob ; aucun APK, nettoyage réussi.

Le run63 `38046499860`, source **506244e**, a dépassé la limite existante de 40 minutes
sur le task UI ; aucun cas bloqué ni nombre complet de tests n’est qualifié par ce log.
Full-history : 564 commits, 39 refs, 5 870 couples chemin/blob ; Lint et assemblage sautés,
aucun APK, nettoyage réussi. Un contre-test local démontre séparément que `MainLooper.idle()`
peut rester dans la pompe après la fin IO lorsqu’un producteur Main continue : deux cas
réellement rouges sur API34/36. La pompe traite désormais un seul callback déjà dû et
rend la main à son deadline ; elle ne demande aucun layout ni avance les callbacks futurs.
Les débuts de cas sont journalisés pour identifier un éventuel prochain blocage ; limites
40/55 minutes conservées. Le premier contre-test du correctif (28 cas, un échec Benchmark)
révèle une fixture capturant les révisions avant la fin des références Today ; sa préparation
quitte désormais Today après ces engagements, sans retry ni suppression du refus métier.
Les 28 contre-tests finaux passent sur API34/36, y compris le retour réel au test en cours.
Aucun fichier produit ni dispatcher runtime modifié ; workflow signé requis sur ce correctif.

Le run64 `38050299960`, source **df93b976**, a terminé 1 064 cas UI avec deux échecs
identifiés : confirmation de reset interrogée sans synchroniser sa fenêtre de rendu, et écriture Today
concurrente au snapshot du test de restore malformé. Aucune preuve de gate global vert ni
APK ; full-history 569 commits, 39 refs, 5 915 couples chemin/blob, nettoyage réussi.
Seules les synchronisations de ces deux fixtures sont corrigées : confirmation exigée à
l’écran avant expiration, puis formulaire rouvert vide ; départ de Today avant snapshot,
comparaison exacte de tout le journal et restore valide conservés. Douze contre-tests
finaux verts (reset API36, restore/pompe API34/36). La première tentative avec horloge
Compose figée manquait la pompe Main native ; ce rouge est conservé séparément.

P46-01/02/03/04/05/07/08, TalkBack parlé, GPS/OEM, capture/récents, TEE/StrongBox,
LMK/reboot/GPU/batterie et lisibilité physique restent Galaxy selon le protocole.
Cette section sera remplacée par la passation finale depuis les résultats réellement livrés.

## Checkpoint Work — convergence Experience 2027 n°3 — 10 octobre 2026

Branche exclusive `chatgpt/samsung-health-android-043`, base Work locale/distante
**81db618f0d30386cdbceaf64ffd5c8d7e53f2c1c** ; HEAD = commit contenant cette passation.
Borne produit Claude intégrée **21cc30189c2d5b3bde61c097b43baed904ec0224**. Dernier HEAD
Claude observé **bf4bed0a259e8466de4993c07e8fb9aa9dfb3304** : `17e3a94` et `bf4bed0`
Editorial Wikisource relus pour coordination et volontairement exclus, aucun nouveau P1
compatible. Aucun contenu sourcé futur intégré. Versions **0.46.0/56**, schéma18 et formats
inchangés ; ni Release, APK utilisateur, CI complète ni migration supplémentaire.

Lire le [rapport n°3](docs/EXPERIENCE-CONVERGENCE-2027-3.md),
[l’index des cas](docs/evidence/experience-convergence-2027-3/validated-cases.json) et
[les commandes ciblées](tools/platform-2027/experience-convergence/README.md).

**TERMINÉ** :201/201 exercices accessibles,196 fiches essentielles + cinq guides complets
préservés ; coached facultatif (57 true), fallback et Unicode. Tempo compact/dash/slash,
3/4 phases selon contrat, stockage historique brut inchangé, contre-exemples invalides et
parcours réel éditeur→journal→Explorer→runtime. Inventaire Pédagogie régénéré/déterministe.
Aucune restriction déduite des71 écarts WC-PEDAGOGY-C03, aucune prose pédagogique réécrite.

OutdoorRoute/Profile2027 et page sortie plein écran montés ; un retained host déplace la
composition native. Voir le parcours/Retour gardent le suivi ; Arrêter appelle réellement
le contrôleur. Profil/GeoJSON préparés hors Main, position insuffisante explicite, relief
inconnu conservé, aucune promesse de praticabilité. Alternatives bornées à12 avec retrait
dit, édition/undo/invalidation conservés, manifeste publié conservé pendant remplacement,
partiel jamais prêt. `ElevationChart` inutilisé retiré, ses trois scénarios reportés sur le
nouvel instrument ; ancres des outils adaptées sans requalifier le kit historique Outdoor.

Passe transversale et Editorial de la borne (664 entrées) intégrés. Actions d’une longue
citation accessibles par défilement à200%. Une seule AssistantCommitGate domain-model.
**BUG CORRIGÉ — WC-OUTDOOR-C04 P1** : une publication CAS ancienne pouvait rétablir une
ancienne géométrie après invalidation. Publication et invalidation partagent une frontière,
contre-test réellement rouge puis vert. Aucun arbitrage Experience nécessaire.

**PREUVES HÔTE** :147 cas JVM et96 Robolectric API34 distincts terminés verts, quatre
Python + validateur d’ancres ; résultats dédupliqués, cas corrigés remplacés par leur preuve
finale. Plusieurs campagnes ciblées, aucune campagne interrompue ni SDK36 filtré promu.
Vraie compilation Android Samsung et binaires internes verts ;202 ressources comparées
exactement à l’APK du banc. Aucun binaire utilisateur publié.

**PREUVES NATIVES FRAÎCHES** : trois smokes SQLCipher JNI/Keystore Android logiciel API34
sur émulateur x86_64 TCG : reopen exact, purge multi-connexion sans résurrection, séance
journal/replay/clock incertaine. Six smokes plateforme verts :201 fiches depuis l’application
installée, Activity recreation, service/notification, offline prêt/partiel, consentement Santé.
MapLibre JNI : vraie MapView identique et caméra/zoom conservés sur six transitions avec le
retained host de production + composant sortie, une création/destruction. Le parcours complet
du shell est vérifié séparément sous Robolectric. **Neuf cas natifs frais**, aucune preuve Galaxy.
Les33 preuves natives acquises81db618 restent historiques ; leurs deux exports manquants
ne sont pas reconstitués. Six fichiers natifs d’intégrité byte-identiques, cinq guides complets
byte-identiques ;405 absences du checkout partiel préservées.

**RELAIS** : CW-PEDAGOGY-001/002 et CW-OUTDOOR-001/002/003 fermés localement ; Galaxy
reste ouvert. WC-ASSISTANT-C04 fermé et préservé. P46-01/02/03, TalkBack parlé, soleil,
pouce, GPS/OEM, rotation physique, GPU/batterie, TEE/StrongBox, reboot/LMK/power-loss,
ENOSPC/fsync et modèle réel P46-05 gardent leurs limites. **SEC-O2 : DÉCISION PROPRIÉTAIRE**,
aucune rétention de purge ni sémantique backup changée.

Lot arrêté après checkpoint unique poussé et workspace propre. Aucune vague Editorial
Wikisource ni Release commencée. Rapport natif81db618 et passations précédentes ci-dessous
restent les sources de leurs validations historiques.

## Checkpoint Work — durabilité Android native 2027 — 10 octobre 2026

Branche exclusive `chatgpt/samsung-health-android-043`, base locale/distante
**02929015513b71143e07cf9f455e4cb797ae4098** ; HEAD = commit contenant cette passation.
Modifications préservées, 405 absences du checkout partiel conservées. Versions produit
**0.46.0/56**, schéma **18**, formats et dépendances inchangés. Aucun nouveau chantier,
Experience, guide, UX ou convergence finale ; aucune Release/APK utilisateur/CI complète.

Lire [rapport](docs/NATIVE-DURABILITY-2027.md), [index des cas](docs/evidence/native-durability-2027/validated-cases.json),
[état récupéré](docs/evidence/native-durability-2027/workspace-recovery.json) et
[commandes du banc](tools/native-durability/README.md). **33 cas natifs réussis avec preuves
conservées**, SQLCipher JNI 4.19.0 et Android Keystore logiciel sur émulateur API 34 x86_64,
TCG sans KVM. **24 rapports Robolectric présents et empreintes vérifiées**, six Python
consignés ; vraie compilation Samsung et APKs internes empreintés, binaires non publiés.
Plusieurs campagnes ciblées, pas une invocation unique entièrement verte. Aucun test relancé
à cette reprise : finalisation documentaire et publication uniquement.

**BUG CORRIGÉ — WC-NATIVE-C01/C02/C03** : frontière Assistant commune entre connexions Room
au même fichier, fichier Santé vide refusé sans réinitialisation, verrou de première ouverture
SQLCipher jusqu’à validation JNI/Room. Teardown Santé sous verrou des transactions, sessions
fines/helper/secret libérés, close pendant write éprouvé. Aucun fallback plaintext, rétention
cachée de purge, brouillon persistant ou refonte des repositories.

**TERMINÉ ET PROUVÉ** : création/reopen, mauvaise clé/alias/enveloppe, corruption/version99,
JNI absent, schémas 3–17 →18 et promotion plaintext9/WAL/interruption ; rollback et reader
concurrent. Second PID writer réellement tué en transaction, Binder death, aucun événement/head
non commité. Vraie Application/Activity/foreground service : force-stop **PID8510 →8724**, draft
absent, contexte engagé/offline restaurés, service absent avant relance. Séance résultat unique,
repos/pause/replay/stale/origine incertaine/fin ; Assistant pages/FTS/purge et 12 courses ;
Editorial sélection/favoris/ID retiré ; Santé pending/close/crypto portable/corrections/identité/
tombstone/head récent ; route/offline AES/partial/delete ; backups journal/Santé et resets/reopen.

**BLOQUÉ PAR ENVIRONNEMENT — QUALIFICATION FINALE NON CONSERVÉE** : après coupure du
transport, `/tmp` toolchain/AVD/logs absent. Deux exports manquent : contre-épreuve Santé
201 records (dernier JSON présent rouge, assertion décimale corrigée compilée) et force-stop
bibliothèque complet. Le nombre35 annoncé avant coupure n’est pas promu en preuve durable ;
aucun JSON/PID positif reconstitué depuis la conversation, aucune simulation substituée.
Harness et commandes préservés pour une future recette ; mesures du cas rouge exclues.

Claude **21cc30189c2d5b3bde61c097b43baed904ec0224**, HEAD réel et nouveaux commits/registre
lus, aucun nouveau P1 ni chevauchement natif. **CW-OUTDOOR-003** P2 bloque la recette de la
page sortie ; reporté avec CW-PEDAGOGY-001/002 et CW-OUTDOOR-001/002 à la convergence finale
explicitement différée. Aucun chapitre intégré ; registre Claude non modifié. WC-ASSISTANT-C04,
CW-ASSISTANT-005/006 renforcés par preuves natives ; CW-TRAINING-004 et CW-HEALTH-007 restent
partiels, leurs validations Galaxy/modèle/IPC ne sont pas closes.

**À VALIDER GALAXY / NON COMMENCÉ ICI** : TEE/StrongBox/invalidation OEM, reboot/power loss/LMK,
ENOSPC/fsync, restart Samsung/notification, aperçu clipboard, SAF externe, TalkBack/GPU/batterie.
Schémas1/2 exacts absents. Draft durable optionnel et auth biométrique NON APPLICABLE.
**SEC-O2 : DÉCISION PROPRIÉTAIRE**, aucune trace de purge ni changement du backup.
Lot arrêté après checkpoint unique poussé et workspace propre ; aucune convergence commencée.

## Checkpoint précédent — préparation Outdoor 2027 — 9 octobre 2026 (historique)

**PRÉPARATION WORK — NON NORMATIVE.** Branche exclusive
`chatgpt/samsung-health-android-043`, base Work locale/distante
**f5895b8871542efe9799cbd219dc1dc111f41098**, workspace initial propre ; HEAD = commit
contenant cette passation. Claude **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db** observé à la reprise
et avant publication, inchangé : aucun commit/P1 nouveau ni début Outdoor. Registre relu,
non modifié. Experience n°1/n°2 et kit Pédagogie acquis ; SEC-O2 **DÉCISION PROPRIÉTAIRE**.

Commencer par le [paquet Outdoor court](docs/OUTDOOR-2027-WORK-PREPARATION.md), le
[résumé généré](docs/generated/outdoor-2027/SUMMARY.md) et les
[outils/requêtes](tools/outdoor/README.md). **32 capacités, 167 fichiers empreintés**, graphe
d'intégration réel, sources/API/SavedState, contrats/preuves/maturités, offline/GPS/routes/
gestes/profil/terrain/navigation/safety/export et [sources/licences](docs/OUTDOOR-2027-WORK-SOURCES.md).
Inventaire déterministe ; source/raccord changé déqualifie la revue et preuve courantes,
sans transformer une interface, un test JVM ou un enfant Android factice en preuve native.

Deux corrections : manifest offline refuse counts invalides/overflow avant publication en
gardant l'ancien paquet (rouge avant/vert après) ; cache de positions d'étapes borné aux IDs
courants après éditions répétées. **194 tests Gradle ciblés / 23 suites + 12 Python verts**,
vrai `:app-ui` compilé avec AAR Samsung officiel ; [méthodes, mesures, empreintes et coordination](docs/evidence/outdoor-2027-work-preparation/local-tests.json).
Cas 20k points/16 étapes, profil/GPX denses, offline 80k points/5,38 Mo, 3k POI/viewport borné,
JSON et 100 attach/detach simulés. Aucun nouveau design, seuil physique, UI concurrente ou
schéma spéculatif. GPS/consentement live restent éphémères et privés ; aucun réseau implicite.

**CANDIDATS — NON INTÉGRÉS** : map-v2/navigation-v2/route-safety-v2/route-export-v2 restent
hors dependency/import app-ui ; suivi actuel = OutdoorProgress. Relais **WC-OUTDOOR-C01**
adoption libre ; **C02** stockage chiffré de signalements si besoin ; **C03** cardinalité des
alternatives, JSON sur Main/nesting et budget SDK natif. Reprise durable de transfert offline,
collecte durable de feedback et catalogue public absents/incomplets, sans promesse inventée.

**À VALIDER GALAXY** : P46-01/02/03 restent ouverts, MapLibre JNI/Vulkan/GPU, gestes/inertie,
GPS/OEM/batterie, Keystore/ENOSPC/fsync/crash, mortalité OS, lisibilité/TalkBack/pouce. Temps
CPU locaux ne prouvent pas fluidité native ; ancien Run50/GL-JS ne devient pas preuve actuelle.
Dernière APK/version Run57 0.46.0/56 inchangée. Aucun APK, Release, gate, CI complète ni
changement de backup. Lot arrêté après checkpoint poussé et workspace propre.

## Checkpoint précédent — préparation Pédagogie / Exercices 2027 — 9 octobre 2026 (historique)

**PRÉPARATION WORK — NON NORMATIVE.** Branche exclusive
`chatgpt/samsung-health-android-043`, base locale/distante
**3da0a370b9718f38797786c1dc7182946e5110de**, workspace initial propre ; HEAD = commit contenant
cette passation. Claude **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db** vérifié à la reprise et avant
publication, inchangé : aucun nouveau commit/P1 ni début Pédagogie. Registre canonique relu,
inchangé ; les garanties P1 de la convergence précédente restent acquises, SEC-O2 reste
**DÉCISION PROPRIÉTAIRE**. Aucune convergence Experience recommencée.

Commencer par le [paquet court de reprise](docs/PEDAGOGY-2027-WORK-PREPARATION.md) et son
[résumé généré](docs/generated/pedagogy-2027/SUMMARY.md). Inventaire régénérable : **201 exercices,
46 matériels**, six modèles/48 étapes, 14 tests guidés ; 17 IDs dans les modèles fixes et 38 dans
modèles/sorties moteur de fixtures/tests. Anatomie et dessins historiques Android : 201 ; guides
et motions 2027 : cinq ; assets du manifeste : zéro. Priorités factuelles **11 P1 / 27 P2 / 17 P3 /
146 P4**, dont neuf P1 sans guide. Aucun usage privé/actif inventé, aucun score pédagogique.

`tools/pedagogy/build_pedagogy_inventory.py` exécute les vrais moteurs JVM, exporte graphe,
couverture, matériel, identités, sélecteurs et empreintes ; les requêtes de reprise sont dans son
[README](tools/pedagogy/README.md). Le test Android exporte le vrai registre, avec empreintes de
source. Validateurs de cohérence et compatibilité des cinq guides, sans nombre imposé d'étapes,
vues ou caractères. **67 tests JVM Gradle, 1 Android Robolectric et 36 Python verts ; deux
régénérations complètes identiques.** Résultats dans les [preuves ciblées](docs/evidence/pedagogy-2027-work-preparation/local-tests.json).
Aucun code produit, guide, mapping, prescription, renderer ou version modifié.

À arbitrer par Claude : **WC-PEDAGOGY-C01** alias partagés/identité hors catalogue,
**WC-PEDAGOGY-C02** lecteurs de tempo et contexte `Step`, **WC-PEDAGOGY-C03** export des 71 écarts
anatomie/zones déjà connus (aucune restriction réécrite). Réglages machine, ancrages, timelines
course/carry/tenue et vues restent ouverts ; aucune primitive spéculative ajoutée. Les fréquences
dynamiques sont bornées aux fixtures, l'historique complet reste non validé. Aucun APK, Release,
gate ou CI complète ; aucun nouveau média ni pédagogie écrit. Lot arrêté au checkpoint publié
et propre ; reprendre seulement après lecture des deux refs et nouveaux relais.

## Checkpoint précédent — convergence Experience 2027 n°2 — 9 octobre 2026 (historique)

Branche exclusive `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base Work locale/distante **c5759b1f16f71864b5dd09ed32b6db8c64621e5f**, workspace initial propre.
Borne Assistant Claude **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db** : neuf descendants depuis
`647efc5` lus, contrats et relais relus ; `28810fd` Santé déjà acquis à la première vague.
Aucune reprise Today/Editorial/Explorer/Santé, aucun chapitre Pédagogie/Outdoor/transversal futur.
Publication à deux parents et lease Work, sans toucher la branche Claude. Dernière observation
Claude, inventaire des commits et résultats dans le [rapport du lot](docs/EXPERIENCE-CONVERGENCE-2027-2.md)
et ses [preuves locales](docs/evidence/experience-convergence-2027-2/local-tests.json).

Entraînement/Programmes/Progrès/Assistant 2027 sont les surfaces autoritaires. `TrainingLiveHost.send`
utilise le vrai runtime Work, la révision rendue, owner attach/detach, `SessionTime`, safety revérifiée
transactionnellement, service/notification privés. `TrainingCues` reste la politique : claim unique,
pas de replay/son, haptique seulement demandée et autorisée. Aucun minuteur ne valide une série.
Programmes consomme les vrais BenchmarkHub/ExerciseGoalForm et garde le contexte au retour ; démarrer
ferme le parent et ouvre le live réel. Progrès utilise summary/rhythm/graphes et identités source exactes.
Assistant généraliste, contexte explicite, reprise temporelle ON_RESUME, retour à la lecture, streaming,
historique/objets/reçus réels. Brouillon ViewModel hors Bundle ; clipboard sensible.

**P1 WC-ASSISTANT-C04 fermé localement** : une seule politique `AssistantCommitGate` Claude dans
le domain-model, portée par une frontière partagée par base et la transaction Work. Fil/catégorie/reset,
réponse tardive/double/retry, nouveau fil, anciennes générations, concurrence : aucun tour recréé.
**P1 CW-ASSISTANT-006 fermé localement** : aucun contexte Santé au modèle si accès désactivé,
y compris préface/AthleteContext/world/notes/replay/préchauffage, provenance réelle (Origin, champs,
IDs bruts, SourceDataDomain), consentement activé testé aussi. Imports TCX volontaires préservés via
provenance USER_FILE et transport réel ancien ; texte volontaire et historique connu non Santé gardés.
Réponses opaques des anciens tours modèle sans provenance écartées du rejeu automatique quand accès
refusé ; historique affiché intact, limite compatible documentée. Révocation annule/efface le cache natif.
**SEC-O2 reste DÉCISION PROPRIÉTAIRE** : aucune trace durable de purge ni changement du backup.

Compilation du vrai Samsung `:app-ui`, vérification stricte, versions/locks/API conservés. **266 exécutions Android (33 classes), 279 JVM purs, 7 imports TCX et 14 contrôles Python verts**,
reprises dédupliquées ; preuves, scopes et limites consignés. Le contrôle exige la nouvelle surface.
Mesures ciblées sur 1 000 activités/12 objectifs, 1 000 attach/detach et 1 000 tours Assistant ; calculs
hors Main. Grand texte 200 %, clair/sombre, mouvement réduit, contrôles/rails/graphes accessibles relus.
Anciens hubs supprimés, ancien live/aperçu inutilisés retirés après validation ; capacités conservées.
Références Work courantes mises à jour, preuves historiques datées conservées.

Réponses : **CW-TRAINING-002/003/004, CW-PROGRAMS-001, CW-PROGRESS-001, CW-ASSISTANT-001/002/005/006,
WC-ASSISTANT-C02/C03/C04, WC-SEC-O1**. Le registre canonique reste tenu par Claude : réponses dans le
rapport sans changer ses statuts. Nouveaux P2 livrés pour reprise Claude : **WC-TRAINING-C01**
(timer inconnu), **WC-PROGRESS-C01** (ID de fait d'objectif), **WC-PROGRAMS-C01** (retour et démarrage),
**WC-ASSISTANT-C05** (retour lecture sans recouvrir pagination, mouvement réduit).

**OUVERT** : CW-ASSISTANT-003/P46-05 exige un modèle réellement exécuté, absent du banc ; le backend
capturant ne vaut pas cette preuve. CW-ASSISTANT-004 persistance facultative du brouillon P3 non créée.
Autres relais hors lot inchangés. **À VALIDER GALAXY** : TalkBack parlé/focus physique, vibrations/OEM,
portée du pouce, grand texte réel, notification, mortalité du processus/performance. SQLCipher/Keystore/JNI
natifs restent distincts des fixtures SQLite/backend. Full-history gate **NON VALIDÉ**, objets anciens
incomplets ; exception historique exacte inchangée. Aucun APK, Release, version ou CI complète.
Lot arrêté après checkpoint publié et workspace propre ; toute reprise relit les deux refs et nouveaux relais.

## Checkpoint précédent — convergence Experience 2027 n°1 — 9 octobre 2026 (historique)

Branche exclusive `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base locale/distante **c504c870dfb9d9569f7eb967dc42a545cd7448f6**. Workspace initial propre,
modifications du lot conservées. Merge borné à **647efc5c07cd447f1245ad8405cfc7f8009f0c7c**,
clôture Santé documentée après `de08f3d`/`4bafe76` ; **52 commits Claude** dans la vague.
Comparaison des trois arbres complets, dry-merge, seul fichier réellement divergent des deux
côtés : MainActivity. Initialisations/lock/privacy/permissions/runtime/intents Work préservés.
Auth Git native indisponible : objets vérifiés et publication GitHub avec deux parents et lease.

Today 2027, Editorial/« Mes phrases », Explorer des cinq guides/Anatomy arbitrés, Santé 2027 et
graphes lacunes présents dans Work. Une seule surface Today/Santé/Explorer. Santé c504c87 réellement
consommée : résumés de nuits, quantités vérifiées ou reçues non vérifiées, exclusions par fenêtre,
révisions prouvées, identité du moteur ; anciennes heuristiques ≥50 % supprimées. CW-HEALTH-001…004
adoptés, 005 adapté, 006 fermé sans nouvelle table. Host Explorer Work rejeté, accessibleSelect,
ancienne selection policy/viewport superseded : aucun rétablissement.

**Entraînement 2027 exclu** dès `a560f9f`, y compris écrans/tests/session/accueil nouveaux ; ancienne
séance stable/runtime conservés. Claude initial **28810fddd13390702928973ff872389caaf3199e**,
dernier observé **15d9cd4f5a6f23358e4a6afa92d3b97aaa53d5db**. Neuf descendants de la borne exclus :
Training, Programmes, Progrès, nouvel Assistant. L'arbitrage documentaire Santé `28810fd` est appliqué
sans fusion de son ascendance Training. Six commits nouveaux depuis ce premier contrôle lus ;
aucune correction critique Today/Santé/Explorer ni arbitrage superseded de la vague ajouté.

Android/Compose Samsung réel compilé, versions/locks/vérification stricte inchangés. **119 exécutions
Android (29 classes) et 137 JVM vertes**, reprises dédupliquées. Preuves
ciblées dans [rapport](docs/EXPERIENCE-CONVERGENCE-2027-1.md) et
[résultats exacts](docs/evidence/experience-convergence-2027-1/local-tests.json) ; aucun ancien lot
compté comme preuve d'intégration. Gestes Santé/Explorer/Today, retour fiche, aperçu/séance stable,
import/recréation, Editorial historique/favoris/recherche, contexte Santé Assistant volontaire.
Explorer SavedState restauré par empreinte stable et commandes ≥48 dp sur 60 configurations
(5 guides, clair/sombre, font scales 1/1,5/2, 280/600 dp). Blocage de fixtures Room/Main corrigé
dans les tests, sans changement de dispatcher ou physique produit.

**P1 WC-ASSISTANT-C04** : frontière Repository partagée, capacité en mémoire invalidée après purge,
catégorie/reset/restore réussi ; engagement/effacement atomiques, callbacks AppModel générationnés.
Claude a maintenant une frontière Experience distincte (`15d9cd4`) : **chevauchement documenté,
à arbitrer lors de sa convergence**, aucune seconde couche ajoutée à son nouveau chapitre ici.
**Nouveau P1 CW-ASSISTANT-006** : préface/préchauffage et notes du tour courant privent le modèle des
mesures du journal quand accès Santé désactivé ; observations brutes intactes, provenance non typée
⇒ toutes les observations retenues hors contexte automatique, sans heuristique de nom fournisseur.
Ce raccord moteur indépendant n'intègre aucun écran Assistant nouveau. Historique déjà partagé et
texte de la personne restent des entrées distinctes : garantie globale du nouveau contrat à confirmer
dans le lot Assistant. **CW-ASSISTANT-005 P1** (compilation/recette de ce nouveau chapitre) reste ouvert
hors borne ; C02/SEC-O1 livrés côté Claude, non intégrés. SEC-O2 reste **DÉCISION PROPRIÉTAIRE**.

CW-GEN-001/002 fermés côté preuve locale pour cette borne ; CW-HEALTH-007/TODAY-001/EXERCISE-001/002/
EDITORIAL-001 : preuves locales fournies, parties Galaxy ouvertes. CW-ASSISTANT-001/002/003/004 et
CW-TRAINING-002/003/004, CW-PROGRAMS-001, CW-PROGRESS-001 consignés pour leurs chapitres.
**WC-EXERCISE-C01** : annotations natives très petites en vue entière, observation mesurée ;
arbitrage typographique/lisibilité Claude et Galaxy ouverts, aucune taille arbitraire imposée.
Le registre canonique reste celui de la borne, tenu par Claude ; réponses par IDs dans le rapport.

**À VALIDER GALAXY / SQLCIPHER / KEYSTORE NATIF** : TalkBack parlé, gestes au doigt, labels/typo,
captures/Recents/verrou, coût archive chiffrée et moteur réel. Robolectric/SQLite de test ≠ ces preuves.
Full-history gate **NON VALIDÉ**, objets anciens incomplets ; exception ZIP exact blob/chemin/hash,
historique seulement, inchangée. Aucun APK, Release, changement de version ni CI complète.
[Contrat court](docs/contracts/EXPERIENCE-CONVERGENCE-2027-1.md) : toute préparation non adoptée reste
candidate non normative ; aucune obligation Experience fondée sur le coût engagé. Lot arrêté après
publication du checkpoint cohérent ; prochaine reprise : deux refs réelles et nouveaux relais.

## Checkpoint précédent — relais plateforme Santé 2027 — 9 octobre 2026 (historique)

Branche `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base **ed3ecdec4d9e77320ad8e9c3366c69cfc052f62b**. À la reprise : HEAD local et distant
identiques, 18 fichiers de ce lot non poussés préservés ; aucune modification locale jetée.
Code et tests déjà terminés reconnus depuis leurs fichiers/logs, sans nouveau chantier ni
réexécution à la reprise. Auth Git native indisponible ; publication GitHub avec parent et
comparaison atomique de ref, uniquement Work. Aucun nouveau commit Claude intégré/compilé.
Claude initial **8d7bdb32ee3f60441d346e858ab05e5294340935** ; dernier observé
**4bafe769123ff559da0c8ff6a0045ab0b7f9d77d**. Six nouveaux commits/12 chemins :
Santé Experience/tests/outils et contrats ; aucun chemin de données du lot en chevauchement.
HEALTH-2027 §10 et registre CLAUDE-WORK-RELAYS relus à ce dernier SHA.

[Capacités, statuts et preuves](docs/HEALTH-PLATFORM-FACTS-2027.md),
[contrat candidat court](docs/contracts/HEALTH-PLATFORM-FACTS-2027.md),
[tests et mesures exactes](docs/evidence/health-platform-facts-2027/local-tests.json).
**PRÉPARATION PLATEFORME — NON NORMATIVE** ; réponse CW-HEALTH-001 à 006 :
**LIVRÉ PAR WORK — À ARBITRER**. Aucune nouvelle primitive Santé réputée adoptée.
Le registre canonique reste tenu par Claude ; sa copie n’est pas modifiée par Work.

- CW-HEALTH-002 : relations exactes d’intervalles et total vérifié par métrique/unité/source,
  ou incertitude explicite. Overlap/inclusion/doublon distinct, invalidité et limites refusent
  le total ; nuit/minuit et DST sans prorata. Scope = intervalles reçus, couverture distincte
  de l’exhaustivité source/import. Aucun faux zéro ni cumul de producteurs.
- CW-HEALTH-004/003 : clé/provenance/version actuelle conservées ; révision fournisseur
  prouvée par versions acceptées, jamais correction/import tardif. Détection bornée à 101
  décisions/clé, trop d’historique sans preuve → inconnu. Comptages exclus/réactivés par
  fenêtre/série, scopes en-têtes vs observations fines, sans contenu de corrections.
- CW-HEALTH-005 : identité et candidats déjà résolus exposés sans nouvelle heuristique ni
  rapprochement ; observations source conservées. CW-HEALTH-001 : résumé sommeil par source,
  totaux/couverture/states/avertissements dans le cache chiffré reconstructible existant ;
  non lu ≠ absent, sources non moyennées. Pas de timeline comprimée trompeuse.
- CW-HEALTH-006 : projection dernière valeur dans la fenêtre ~0,03–1 ms ; index/table
  « latest » non nécessaire sur ce chemin. Lectures groupées 107 → 9–11 requêtes, fallback
  journalier exact testé sur 2 100 records. Plan SQL ancien : tous les débuts antérieurs
  possibles ; index dérivé sur fin d’intervalle justifié, créé atomiquement hors Main,
  reconstructible/échec retryable. Aucune nouvelle table/version de schéma/clé/format brut.
  Reçus avant/après fenêtre : changement concurrent → résultat entier limité.

**96 exécutions ciblées vertes** : 78 métier, 18 framework SQLite/Robolectric API 34,
44 nouvelles méthodes et 52 contre-vérifications existantes. Compilation Android ciblée ;
ni test des nouveaux écrans Claude ni CI complète. Overlaps 1/50/100 %, doublon transport,
révision/correction/replay/restore/effacement, DST, import tardif, données invalides/limites,
annulation/changement en cours de lecture, échec/reconstruction index. Anciens faits et
sommeil détaillé exactement égaux dans les comparateurs.
Mesures synthétiques : cinq ans/73 000 révisions, 314 → 35 ms pour lecture récente ;
sept nuits/14 000 phases, 435 → 22 ms, 7 → 0 lectures brutes à chaud.
Clairsemé : 7,67 → 8,05 ms (reçus supplémentaires), pas de gain universel revendiqué.
Index froid : 0,67–86,26 ms, 1–550 pages SQLite, métadonnées parcourues une fois ;
limites/backfill froid et coûts SQLCipher physiques explicitement ouverts.

**À prouver Galaxy / SQLCipher / Keystore natif** : archive privée, coût froid/chaud réel,
P46-08, fonctionnement chiffré natif. SQLite JVM/crypto portable ≠ ces preuves.
CW-GEN-001/002, CW-HEALTH-007 (compiler/converger nouveaux écrans, recette Galaxy), autres
relais Today/Explorer/Editorial/Assistant et CW-TRAINING-002/003 : reçus pour d’autres lots,
aucun nouveau chantier. CW-TRAINING-001 désormais arbitré par Claude : timing/runtime/
commandes/révisions/SessionActionSafety adoptés, cues adaptés, LiveScreen non retenu comme
écran. [Runtime précédent](docs/ACTIVE-SESSION-RUNTIME-2027.md) inchangé dans ce lot.

Aucun APK, Release, changement version/signature, écran/graphe/UX ou CI complète.
[CI précédente](docs/CI-SUPPLY-CHAIN-2027.md) et [sécurité](docs/SECURITY-2027-AUDIT.md)
conservées : **full-history Git réel toujours NON VALIDÉ** ; exception ZIP exacte,
historique uniquement et scan brut de secrets inchangés. Anciennes preuves non rejouées.

## Règle canonique permanente

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Primitives/interfaces/adaptateurs paramétrables tant que la solution est ouverte ; ne jamais figer
une hypothèse ni invoquer tests verts, finition, performances ou heures investies pour imposer adoption.
Statuts : CANDIDAT — NON INTÉGRÉ ; PRÉPARATION PLATEFORME — NON NORMATIVE ; VALIDÉ TECHNIQUEMENT —
DÉCISION PRODUIT OUVERTE ; ADOPTÉ PAR CLAUDE ; ADAPTÉ PAR CLAUDE ; REJETÉ / SUPERSEDED.

> Les éléments Work préparés pendant ta pause sont des capacités candidates et non des décisions déjà prises. Audite-les avant utilisation. Tu es libre de les adopter, adapter ou rejeter entièrement. Leur existence ne constitue pas une contrainte d’architecture.

À la reprise Claude : lire le nouveau HEAD Work, identifier les préparations, vérifier correspondance
à son architecture actuelle et absence d’hypothèse ouverte figée, accepter/adapter/rejeter librement,
documenter l’arbitrage. Aucun composant de ce lot n’est réputé adopté par sa seule présence.

## Reprise suivante

Lot arrêté après ce checkpoint unique poussé. Fetch, deux refs réelles et préservation locale ;
respecter l’activité Experience de Claude. Work garde Android/données/sécurité/build/outillage.
Préparations candidates réévaluables ; aucun nouveau lot, release, version, signature ou CI
complète déclenchés par cette passation. Le scan historique complet reste préalable au gate.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Ce checkpoint n’y figure pas. Version/signature inchangées.
