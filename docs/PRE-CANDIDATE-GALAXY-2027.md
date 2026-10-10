# Pré-candidate Galaxy Experience 2027

Base produit : **5e1d30e685efe06e2c6052e2b13ebcc94ba84f31**, branche exclusive
`chatgpt/samsung-health-android-043`. Borne Experience Claude : **21cc301**.
Version conservée : **0.46.0 / 56**, identifiant de recette
`com.programmesport.adaptive.preview`. Aucun changement de schéma, de clé, de politique
de sauvegarde, de version produit ou de contenu pédagogique. Aucune Release publique.

Le workflow historique a livré la candidate finale sur **eaa99df**, run **65**, intégralement
vert. Les résultats authentiques CI et les métadonnées accessibles sont consignés ci-dessous ;
la relecture locale de l'archive et la synchronisation finale restent bloquées par la coupure
d'environnement. Une compilation locale ne qualifie pas la signature.

## Périmètre et frontière Claude

La candidate garde les 201 exercices (196 fiches essentielles et cinq guides complets),
le champ facultatif `coached`, les tempos convergés, les huit univers Experience et
l’Editorial déjà intégré : **664 entrées**. Les commits Editorial postérieurs à la borne
`21cc301` restent exclus, même lorsqu’ils sont présents dans le checkout utilisé pour
l’audit historique. Lire ces objets pour vérifier l’historique ne les incorpore pas au produit.

Dernier HEAD Claude observé pendant la consolidation :
**941027a0bb71ba75a488943cd47f6e3b7efc2e72**. Seize commits exclus :
`17e3a949`, `bf4bed0a`, `bd146197`, `ebd8a493`, `f41cca19`, `5b5493f6`,
`0f2cf368`, `d6f0697b`, `51707da7`, `1dc66c59`, `274cf01f`, `12b7ce2e`,
`e3c90e40`, `ab20e41c`, `6c926a9c` et `941027a0`. Les différences relues concernent le corpus,
les outils de sourcing et la sélection Editorial ; aucun nouveau relais P1 plateforme
compatible n’est constaté. Le registre sera revérifié avant les checkpoints.

## Corrections techniques

**P46-06 — affichage des durées.** Le formatter existant affiche `45 s`,
`1 min 30 s`, `1 h 05 min` et une absence explicite. Les prescriptions temporisées,
le résumé Assistant et les surfaces Android utilisent les mêmes unités. La politique
existante de repos sportif conserve les secondes sous deux minutes. L’allure reste
`5:30/km`. Les tests croisent les valeurs originales et les labels : aucune conversion
du stockage, aucun arrondi dans les calculs. Les quantités exactes Santé gardent leur
précision ; les textes Experience autour des valeurs ne sont pas réécrits.

**Mouvement réduit.** L’expansion Explorer consulte désormais la politique commune
de mouvement et le lifecycle au premier plan. Son animation normale est conservée ;
le mode réduit donne la même information sans transition. Le validateur reconnaît
le wrapper réel `rememberForegroundMotion`, dont le lien avec la politique système
fait l’objet d’un contre-test. Aucun seuil tactile Outdoor n’est modifié.

**Diagnostics de recette.** Le rapport existant expose le SHA construit, le run,
le fabricant/modèle, le schéma attendu et les compteurs locaux de création/destruction
MapView. Il ne prétend pas mesurer un TEE ni l’ouverture d’une base à partir de sa
version attendue. Aucune clé, note, mesure Santé, conversation ni coordonnée GPS
n’est ajoutée. Les diagnostics restent facultatifs et copiables par action explicite.

**Banc de tests.** Les anciens parcours attendent maintenant le calcul réel Progrès
hors Main, ainsi que la phrase et le titre Today chargés avant de tester le défilement.
Le helper déplace la page verticale via son action accessible, sans navigation directe
ni mutation de l’état produit ; les coordonnées d’un descendant du pager ne servent
plus à déclarer un bouton hors écran visible. Les fixtures Coach et sauvegarde ne bloquent plus le thread Android avec
`runBlocking` pendant une opération repository : elles utilisent le helper existant
qui pompe le looper. Les assertions de sauvegarde comparent les entrées durables,
pas l’horodatage variable de création du backup. Les oracles Santé conservent les nouvelles métadonnées de révision et de correction
sur les points originaux ; la comparaison avec le lecteur Run57 porte sur tous les champs
qu’il représentait, puis l’oracle vérifie exactement les nouveaux champs. L’assertion de
manifest exige les deux permissions du service de séance `specialUse` adopté et refuse
les services de localisation, alarmes exactes et écritures Santé. Le refus de restaurer une activité
réalisée déjà supprimée reste testé, ainsi que l’atomicité du journal et la restauration
cohérente dans une base neuve. Aucune attente produit n’est retirée.

## Gate historique et chaîne de construction

Le checkout local récupéré possède tous les fichiers et blobs du HEAD, mais pas tous
les ancêtres. Sa tentative full-history échoue fermée ; elle ne permet aucune conclusion
sur l’absence d’objets anciens. Le premier run **58** a ensuite prouvé **555 commits,
39 refs et 5 805 couples chemin/blob**, graphe complet et scan sans constat hors exception
ZIP canonique. Il s’est arrêté avant assemblage sur une ancienne assertion d’annonce
Today (`120 s` au lieu de `2 min` après P46-06). L’annonce reste vérifiée exactement et
la valeur stockée `120` reste inchangée ; les 107 tests Experience et le contre-test
durée passent avec cette attente. Aucun APK n’est livré par ce run initial.
Le run **59**, sur `e14ca2`, a à nouveau passé le full-history : **556 commits,
39 refs, 5 813 couples chemin/blob**, sans constat supplémentaire. Sa passe UI a exécuté
1 062 cas et trouvé une course de test : le bouton d’import était cliqué pendant sa
désactivation par la vérification asynchrone de reprise. Le parcours attend désormais
l’action effectivement disponible ; les neuf pages, trois records et la confirmation
unique restent exigés. Ce run s’est arrêté avant Lint/assemblage et n’a livré aucun APK.
Le run **60** a validé ce correctif Samsung dans sa passe complète de 1 062 cas UI.
Il a trouvé un seul autre défaut de fixture : le titre de semaine automatique Today
s’ajoutait entre les snapshots du test d’export chiffré. L’activité et la référence
quotidienne étaient strictement inchangées. La préparation attend désormais la phrase
et le titre engagés, puis quitte Today avant le reset de fixture. Les comparaisons
exactes du journal, le refus du mauvais secret et l’action de restore distincte restent
exigés ; aucun filtrage Editorial ni changement de sauvegarde. Aucun APK dans ce run.
Le run **61**, source `2edd2c6`, a passé les **2 494 tests**, le Lint et l’assemblage
signé. Le certificat Preview historique, le package/version/code et les 26 contrôles
de sécurité ont passé, avant le refus de deux anciens noms de classes Santé par le
contrôle de contenu. Ces écrans sont remplacés depuis la convergence : le contrôle exige
maintenant `Health2027Kt`, `HealthReading2027` et `HealthCharts2027Kt`, sans ressusciter
l’ancienne UI. Les contre-tests exigent chaque définition réelle même si les noms anciens
ou de simples mentions sont présents. **16 tests Python CI, trois tests de ressources**
et l’inspection du ZIP/DEX Android interne existant passent. Aucun changement produit,
aucune preuve de signature de recette attribuée à ce binaire interne. Le full-history
du run61 compte **559 commits, 39 refs et 5 836 couples chemin/blob**. L’upload n’a pas
été atteint, aucun APK n’est livré par ce run ; nettoyage éphémère réussi.
Le run **62**, source `f52dcc6`, a terminé 1 062 cas UI avec un seul échec dans la
préparation Benchmark : `repositoryFixture` demandait des racines sémantiques pendant
l’attente IO, ce qui invoquait l’idler Compose et une mesure Android réentrante.
L’attente pompe désormais le looper Main sans demander de layout, y compris avant
`setContent` ; les assertions UI restent dans les parcours. Les 26 contre-tests Benchmark,
backup, Coach et sécurité passent sur leurs configurations API34/36, sans changer les
assertions métier ni les dispatchers produit. Full-history : **563 commits, 39 refs,
5 863 couples chemin/blob** ; Lint/assemblage non atteints, aucun APK livré, nettoyage réussi.
Le run **63**, source `506244e`, s’est interrompu sur le timeout de 40 minutes du task
UI, sans nom de cas bloqué ni rapport complet exploitable. Il ne qualifie pas un nombre
partiel de tests. Full-history : **564 commits, 39 refs, 5 870 couples chemin/blob** ;
aucun assemblage ni APK, nettoyage réussi. Le contre-test local montre un défaut précis
du helper, sans attribuer un cas CI inconnu : `MainLooper.idle()` ne rend pas la main tant
qu’un producteur continue à poster des callbacks dus, même si l’IO est terminé. Deux cas
API34/36 échouent réellement avec l’ancienne pompe. Le correctif exécute un seul callback
déjà dû par passage, puis revient à la vérification de fin/deadline. Aucun callback futur
n’est avancé ; aucune requête de sémantique/layout ni dispatcher produit modifié.
Le premier contre-test (28 cas, un échec) expose aussi la capture de révisions Benchmark
avant les écritures automatiques Today. La fixture attend leurs engagements puis quitte
Today ; le refus de révision périmée reste inchangé, sans retry. La validation ciblée
finale passe : **28 cas sans échec/erreur/ignore**, avec retour réel au test en cours.
Le log CI expose désormais le début des cas synthétiques sans donnée
utilisateur. **Les limites de 40 minutes du task et de 55 minutes du job ne changent pas.**

Le run **64**, source `df93b976`, a terminé les **1 064 cas UI avec deux échecs**. La
pompe bornée et les parcours Benchmark passent cette passe ; le premier échec attendait
la confirmation de reset après `busy=false`, sans synchroniser sa fenêtre rendue.
Le log ne distingue pas « pas encore rendu » d’« expiré avant l’assertion ».
Le test avance désormais explicitement les frames avant de vérifier le message rendu,
sans laisser expirer sa courte fenêtre ; purge, fermeture du formulaire et réouverture
avec valeur vide restent exigées. Le second échec compare le journal pendant qu’une
référence quotidienne Today s’engage ; sa fixture quitte le producteur après engagement
avant le snapshot. Aucun filtrage d’entrée, changement de restore ou d’assertion métier.
La première tentative locale avec horloge Compose figée dépassait son attente : les
continuations Main natives du reset devaient aussi être pompées. Le test réutilise la
pompe déjà bornée, sans avancer les callbacks futurs. **Douze contre-tests finaux verts**
(reset API36, restore/pompe API34/36) ; aucune simulation de JNI. Full-history : **569 commits, 39 refs, 5 915 couples
chemin/blob** ; aucun Lint/assemblage ni APK, nettoyage réussi.

Le workflow historique `build-preview.yml` exige un
checkout complet, non superficiel et sans filtre, toutes branches/tags disponibles,
`git fsck --full --strict` et le scanner `--history`, **avant tout secret de build**.

L’exception ZIP historique demeure strictement limitée au chemin, SHA de blob et
SHA-256 canoniques. Trois littéraux de mots de passe de fixtures natives synthétiques
sont autorisés par chemin/règle/empreinte exacte, avec contre-tests d’altération et de
déplacement. Aucun wildcard, exclusion de catégorie ou désactivation de scan.

Le même workflow reçoit désormais les trois modules Experience dans son gate JUnit,
en plus des six modules déjà présents. Toute absence de rapport, erreur, échec ou test
ignoré refuse le gate. Les actions restent pinnées, les dépendances verrouillées et
vérifiées strictement, le SDK Samsung **officiel 1.1.0** contrôlé par empreinte, le cache
du SDK propriétaire désactivé. Aucun workflow parallèle ni modification de secrets.

Le pointeur SDK avait été neutralisé après Run57. L’entrée facultative
`samsung_sdk_blob_sha` permet de fournir le SHA de l’objet privé existant, par le **même
transport API Git blob** et le même token éphémère limité à ce dépôt. Ce paramètre
accepte exactement 40 caractères hexadécimaux minuscules ; ni URL, commande, chemin
ou autre dépôt. La taille et le SHA-256 de l’AAR restent obligatoires avant publication
du fichier privé éphémère. Les contre-tests refusent les entrées malformées et les octets
non officiels. Aucun AAR n’est ajouté à l’arbre Git, au cache CI ou aux artefacts livrés.

Le contrôle de l’APK vérifie les vraies classes Experience et compare chaque ressource
pédagogique/Editorial aux octets du checkout construit : index, IDs, JSON, Unicode,
champ facultatif typé, cinq guides non écrasés, shards et unicité. La signature doit porter
le certificat Preview historique :
`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

## Preuves locales et niveaux

Les preuves structurées sont dans
[evidence/pre-candidate-galaxy-2027](evidence/pre-candidate-galaxy-2027/).
Les résultats terminés sont distincts des tentatives interrompues et de leurs réparations.

| Preuve | Niveau et limite |
|---|---|
| Neuf modules, **2 494 cas**, zéro échec/erreur/ignore après contre-tests | JVM ; Framework SQLite/Robolectric selon les configurations API34/35/36 |
| Compile Preview, APK internes du banc | Vraie compilation Android Samsung, pas une signature de recette |
| Lint Preview : zéro erreur, 39 avertissements | Analyse Android ; aucun baseline ni contrôle désactivé |
| Ressources positives et contre-tests d’assets manquants/altérés | Python/ZIP, en attente du contrôle de l’APK finale |
| Privacy et gestures/lifecycle convergés | Sources/Robolectric ; captures, pinch, toucher réel : Galaxy |
| SQLCipher/Keystore/process death | Huit cas instrumentation frais API34 TCG : quatre bibliothèque, trois plateforme, un lecteur après force-stop réel ; écrivain interrompu non compté comme test réussi. JNI et Keystore logiciel réels ; ni TEE, LMK, reboot ni Galaxy |

Les six fichiers d’intégrité native et les chemins MapView, GPS, contrôleur route et
privacy restent byte-identiques au produit convergé. Les modifications d’affichage
ne réécrivent pas les repositories, le runtime, les packages offline ou la frontière
AssistantCommitGate. Les smokes nécessaires à la candidate utilisent le banc existant.

Les mesures proviennent des classes de performance de cette passe, sans nouveau benchmark.
Sur Framework SQLite/Robolectric API34, l’archive mixte synthétique (179 records, 37 020
points fins, 2 099 jours dont 123 occupés) garde l’égalité des données et lit zéro octet brut
pour ses dashboards : médiane optimisée **33,65 ms** sur trois échantillons. L’archive
clairsemée de cinq ans (1 826 jours, 60 records) conserve son résultat exact. Ce sont des
mesures descriptives du banc, sans extrapolation à SQLCipher ou à l’archive privée Galaxy.

Les tests synthétiques incluent Training, Programmes/roadmap, Progrès, Assistant long,
lookup pédagogique et profil de 20 000 points avec 12 alternatives. Les fichiers JSON
conservent datasets, nombre d’échantillons, timings et limites mémoire. L’estimation de
heap après GC ne mesure pas un pic Android. L’émulateur TCG API34 mesure réellement
les opérations SQLCipher, mais son CPU logiciel sans KVM et son Keystore logiciel
interdisent toute comparaison de latence avec un Galaxy. JVM/Robolectric ne mesure ni
le cold start réel Samsung, ni la batterie, ni le GPU.

## Recette physique et décisions ouvertes

Le [protocole Galaxy en dix sessions](RECETTE-GALAXY-EXPERIENCE-2027.md) couvre
l’installation **en mise à jour sans reset**, la navigation, la pédagogie, la séance,
Outdoor, l’offline, l’archive Santé réelle, l’Assistant avec vrai modèle, la confidentialité
et les comportements lifecycle Samsung. Chaque session indique préparation, actions,
résultat attendu, observations et diagnostic utile.

| Point | Verdict avant Galaxy |
|---|---|
| P46-01 pinch, P46-02 scroll, P46-03 édition physique | À VALIDER GALAXY ; pas de seuil physique inventé |
| P46-04 reprise Assistant longue | Mécanique locale testable ; absence réelle sur plusieurs jours ouverte |
| P46-05 généraliste | Frontière de contexte préservée ; vrai modèle sur Galaxy obligatoire |
| P46-06 durées | Correctif d’affichage local ; lisibilité physique à observer |
| P46-07 FLAG_SECURE | Matrice locale sensible/ordinaire ; capture et recent apps physiques ouverts |
| P46-08 archive Santé | Charges synthétiques et absence de chargement massif à vérifier ; archive personnelle ouverte |
| P46-09/10 profondeur visuelle et interaction | Jugement physique puis mandat Experience Claude, aucune refonte Work |
| TalkBack parlé, vibrations, rotation, GPS/OEM, GPU/batterie | À VALIDER GALAXY |
| TEE/StrongBox, LMK, reboot, fsync, power loss, ENOSPC | Preuves spécifiques manquantes ; aucune simulation promue |
| SEC-O2 | DÉCISION PROPRIÉTAIRE ; aucune rétention de purge ou politique backup créée |

## Livraison — résultat réel du run 65

**VALIDÉ CI FULL-HISTORY** et **VALIDÉ BUILD SIGNÉ (CI)** sur le SHA immuable
**eaa99df1581ff53c330272ed6ce73743764cc882**, arbre `81721ef12b6cb21b295638616b56ca754e62610a`.
Le [run 65](https://github.com/paulhug/programme-sport/actions/runs/38052466440) (tentative 1), job `build-preview`
**114214176244**, est terminé **success** le 10 octobre 2026 à 13:14:27 UTC.
Gate global : **2 496 tests réussis**, neuf modules, aucun échec/erreur/ignore admis par
`health_gate_report.py`. Gate Gradle 25 min 28 s ; Lint/assemblage 12 min 39 s.
Ces temps sont des durées CI, pas des performances Galaxy.

Le checkout complet comprend **574 commits, 39 refs, 5 952 couples chemin/blob** :
graphe complet, scan `reachable-history` complet, aucun constat hors exception ZIP exacte.
Le champ `history_scan_passed: false` du vérificateur de graphe n'est pas modifié :
le scanner historique séparé qui suit apporte le résultat positif.
L'exception ZIP canonique conserve son chemin, blob et empreinte ; ses octets de membres
déjà manquants restent non auditables. Aucun wildcard ni contrôle affaibli.

| Métadonnée | Valeur / preuve |
| --- | --- |
| APK finale dans l'archive | `Programme-Sport-0.46.0-Samsung-recette.apk` |
| SHA-256 APK, sortie réelle CI | `6b43b52d4cd62d9ebbd9e936db42f156d0bb3c964b67597f9a0ce20a40a707ea` |
| Identité contrôlée dans l'APK par CI | `com.programmesport.adaptive.preview`, **0.46.0 / code 56** |
| Certificat Preview historique contrôlé par CI | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Artefact privé | [11670349644](https://github.com/paulhug/programme-sport/actions/runs/38052466440/artifacts/11670349644) |
| Nom exact de l'artefact | `programme-sport-samsung-recette-eaa99df1581ff53c330272ed6ce73743764cc882-38052466440-1` |
| Taille **ZIP** donnée par GitHub | **60 968 266 octets / 58.14 Mio** ; ce n'est pas la taille APK |
| SHA-256 **ZIP** donnée par GitHub | `b9c58e7f167bf082911eb73b1d41bda57d2dd993e12114a504c5150bef2d3a18` |
| Création / expiration de l'artefact | **2026-10-10 13:14:23 UTC / 2026-10-13 13:14:18 UTC** |
| Taille propre à l'APK | **NON QUALIFIÉE localement** ; valeur originale dans `provenance.json` joint |

Le Lint, l'assemblage signé, l'identité, la signature, les **26 contrôles sécurité APK**,
les classes Samsung/Santé 2027/MapLibre arm64, le packaging byte-exact et la provenance
DEX/source/run ont passé dans le même run. Le contrôle de ressources compare au checkout
les **201 IDs**, **196 fiches**, **5 guides**, **57 coached=true**, Unicode et l'Editorial
de la borne (**664 entrées**), puis refuse toute ressource manquante, modifiée ou inattendue.
L'AAR officiel **Samsung 1.1.0**, **501 608 octets**, empreinte
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`,
a été vérifié avant construction par le mécanisme historique. Dépendances strictement
vérifiées ; actions pinnées ; wrapper 9.6.0 contrôlé. Pas de fichier SDK privé brut,
clé ou secret autorisé dans la livraison. Upload des dix fichiers et nettoyage éphémère
réussis. La provenance jointe est une trace d'audit, **pas une attestation SLSA signée**.

### Limite de finalisation — environnement déconnecté

L'archive a réellement été récupérée par le connecteur GitHub, puis le transfert a confirmé
sa copie de 60 968 266 octets dans
`/workspace/scratch/0f76d2a63196/candidate-delivery-run65/Programme-Sport-Samsung-recette-eaa99df-run65.zip`.
L'exécution locale, y compris la simple lecture Git et l'extraction, échoue **avant lancement** :
`409 Conflict, environment_offline: Environment is not connected`.
Le navigateur de recette est également déconnecté. L'archive n'a donc pas été extraite
ni réempreintée indépendamment, et `signature.txt`/`provenance.json` originaux n'ont
pas été relus localement. Aucune taille APK, empreinte locale, capture navigateur ou
sauvegarde persistante de l'APK n'est inventée.

Le dernier checkout local positivement vérifié était **eaa99df1581ff53c330272ed6ce73743764cc882**, propre et poussé.
La passation est publiée par l'API Git, avec lease et sans changement produit ; ce commit
documentaire ne peut pas être synchronisé/vérifié dans le checkout pendant cette coupure.
**Workspace final propre et aligné : NON REQUALIFIÉ.** Aucun reset, clean, nouveau clone,
nouveau workflow, Release, tag, changement de clé/version/secret ou branche Claude.

À la reprise de ce **même lot**, reconnecter le workspace existant, inspecter/préserver ses
modifications, synchroniser uniquement la passation documentaire sans reset, puis vérifier
l'archive déjà copiée (digest ZIP ci-dessus), extraire l'unique APK et les neuf preuves,
relire `provenance.json` et ses hashes, mesurer les octets APK, et exécuter
`apksigner verify --verbose --print-certs` ainsi que les contrôles APK existants.
Sauvegarder ensuite le binaire vérifié et compléter les seuls résultats manquants.
**Aucun nouveau build ni rerun des 2 496 tests n'est nécessaire pour ces opérations.**
L'artefact GitHub doit être téléchargé avant son expiration ; le protocole physique A–J
est déjà prêt et la candidate finale est disponible dans cette archive privée.

| Niveau | Qualification |
| --- | --- |
| VALIDÉ LOCAL | 2 494 cas historiques qualifiés, contre-tests ciblés conservés ; compilation/Lint Samsung ; huit cas natifs API34 TCG, JNI/Keystore logiciel/force-stop. Pas de rerun à cette reprise |
| VALIDÉ CI FULL-HISTORY | Run65, graphe complet puis scanner historique distinct ; gate 2 496 cas, statiques et dépendances strictes |
| VALIDÉ BUILD SIGNÉ | APK réellement vérifiée, signée et livrée par le runner ; archive récupérée et copie confirmée. Relecture locale indépendante bloquée |
| À VALIDER GALAXY | P46-01/02/03/04/05/07/08, captures/récents, modèle réel, archive privée, TalkBack, GPS/OEM/GPU/batterie, TEE/StrongBox, LMK/reboot/ENOSPC/fsync |

P46-06 reste corrigé localement ; aucune politique modifiée. **SEC-O2 : DÉCISION PROPRIÉTAIRE.**
Les seize commits Editorial après **21cc301**, jusqu'à **941027a0**, restent exclus ;
dernier HEAD Claude revérifié le 10 octobre à 13:20 UTC, aucun nouveau relais P1.
