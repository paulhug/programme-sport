> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `HANDOFF.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `bd6e7435cf3ba8b6697b37c49e80b64766ab8ddc`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/HANDOFF.md), pas depuis ce dossier d’archive.

---

# HANDOFF — reprise technique et passation Claude Code

## 8 octobre 2026 — APK Run57 récupéré et octets vérifiés, recette Galaxy ouverte

Reprise depuis le HEAD distant **`b33b9101cad20cc7fcf9215ad07aa4488eff4c30`**.
Le diff avec **`a5616c75f26888676e8d61477f66e70edfdee46c`** ne contient que neuf documents :
aucun produit, test ni workflow modifié. **Run57 / 37698230808** reste le seul gate de cette
candidate **0.46.0 / code 56** ; aucun rebuild, dispatch, secret, tag ou Release supplémentaire.

**Blocage de transfert levé.** Le téléchargement HTTP direct reproduit le 403/1010 ; la copie
prise en charge de la référence de fichier du connecteur récupère le ZIP existant. Aucune
action manuelle de téléchargement n’est désormais nécessaire.
ZIP : **59 202 881 octets**, SHA-256
`2273e81a0227ac556dd6076c8c6e91384b45e6f08c80c387eb3a3c7b6bc7630d`, identique au digest GitHub ;
intégrité CRC vérifiée. APK **Programme-Sport-0.46.0-Samsung-recette.apk** :
**147 350 361 octets**, SHA-256
`5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`, identique au runner.

Vérifications locales des octets reçus : identité du manifeste compilé Preview / 0.46.0 / 56 ;
signature v3 RSA/SHA-256 et empreinte du certificat historique ; digest de contenu signé
recalculé sur 143 blocs ; corruption volontaire d’un octet refusée ; **68 définitions DEX**
requises Samsung/V2 et bibliothèque ELF MapLibre arm64 présentes. Le contrôle cryptographique
est étroit et spécifique à cet APK, pas un remplacement général d’apksigner. Les **23 audits
Android complets** restent la preuve CI sur ces mêmes octets ; ils ne sont pas présentés comme
réexécutés ici, où aapt2/apksigner sont absents.
Rapport JUnit téléchargé : **2 015 réussis**, zéro échec/erreur/ignoré
(93 domaine, 959 moteur, 3 contenu, 118 connecteurs, 30 données locales, 812 UI).
Preuve durable : **docs/evidence/v2/run57-local-delivery.json**.

Claude reste **`ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`**, vérifié et ses trois rapports
d’intégration relus en lecture seule. Aucun nouveau checkpoint, aucun merge ni écriture sur
sa branche. Les choix sélectifs de la revue sont conservés pour cette recette. Le renderer
géométrique actuel reste une couche intermédiaire, **pas la cible anatomique/exercices 2027** :
tout nouveau chantier Claude doit être comparé sur qualité, pédagogie, coût et intégration.

**Point de reprise :** remettre cet APK exact et l’installer en mise à jour sans effacer les
données ; exécuter **docs/RECETTE-V2-GALAXY.md**. Recette physique, GPU, IPC Samsung/HC, archive
privée, process death/Keystore et praticabilité du terrain restent **non vérifiés**. Préserver
les non-régressions 0.43 / Run50 / Run51. Avant une future candidate modifiée, relire les trois
rapports Claude et intégrer au cas par cas ; nouveau gate uniquement après un vrai lot produit.
Garmin propriétaire/SDK/travail spécifique n’est pas prioritaire ; export/handoff génériques utiles.

## 7 octobre 2026 — Run57 vert, APK signé ; transfert local bloqué

[Run57 / 37698230808](https://github.com/paulhug/programme-sport/actions/runs/37698230808)
est **vert**, terminé à **23:21:14 UTC**, sur le SHA exact
**`a5616c75f26888676e8d61477f66e70edfdee46c`**, `publish_release=false`.
**2 015 tests réussis**, zéro échec/erreur/ignoré selon le rapport JUnit des six modules ;
lint/assemblage, identité, certificat Preview historique, contenu Samsung/V2/MapLibre arm64
et **23 contrôles de sécurité** réussis. Nettoyage clé/SDK et verdict d’artefact atteignable verts.
SDK officiel vérifié à 22:46:09 UTC ; pointeur neutralisé dès constat de cette étape verte.
Aucune Release ni tag créé. Les références Work et Claude sont restées inchangées pendant le run.

L’unique APK consolidé est **Programme-Sport-0.46.0-Samsung-recette.apk**, code **56**.
SHA-256 APK rapporté par le runner :
`5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
Artefact privé **11518090890**, `programme-sport-samsung-recette`, ZIP **59 202 881 octets**,
SHA-256 `2273e81a0227ac556dd6076c8c6e91384b45e6f08c80c387eb3a3c7b6bc7630d`,
expiration annoncée **10 octobre 2026 à 23:21 UTC**. Preuve : `docs/evidence/v2/run57-ci.json`.

**Seul blocage restant : transfert du ZIP vers l’environnement de travail.** Le connecteur
renvoie bien sa référence de fichier, mais son URL de transfert répond 403 (`error code: 1010`).
Le téléchargement navigateur et son API documentée expirent ; les actions navigateur suivantes
sont refusées par la politique de sécurité d’URL. Aucun APK n’a été obtenu localement ni joint.
Les contrôles du runner sont acquis ; ne pas prétendre avoir revérifié les octets téléchargés.

**Action manuelle exacte :** ouvrir Run57 → Artifacts → `programme-sport-samsung-recette`,
télécharger le ZIP et le joindre à la conversation. Reprendre ensuite la comparaison des deux
empreintes, la vérification locale de signature/contenu et la remise du fichier. **Ne relancer
aucun workflow, ne réapprovisionner aucun secret, ne refaire ni Outdoor ni ses tests ciblés.**
La recette physique Galaxy complète reste ouverte. Les critiques Run50/51 restent obligatoires.

La revue Claude couvre `ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`, relu/vérifié en lecture seule,
et les décisions sélectives documentées dans `docs/REVUE-INTEGRATION-CLAUDE-V2.md`.
Ce checkpoint documentaire ne change aucun produit, test ni workflow du SHA construit.

## 7 octobre 2026 — Run56 collecté, dixième checkpoint de non-régression

Le checkpoint produit **`122a2bfd42eaad238c255e48a952f0afb24a0919`** est sauvegardé.
[Run56 / 37694206212](https://github.com/paulhug/programme-sport/actions/runs/37694206212),
terminé à **22:29 UTC**, échoue dans le gate : **804/805 tests UI réussis**, cinq autres
modules sans échec rapporté. Unique panne : `EncryptedBackupIntegrationTest` cherche
« Ouvrir la gestion des données » avant de trouver la destination. Assemblage, signature et
upload non exécutés ; aucun artefact. Le second échec est le verdict final d’absence d’APK.
Annotations, journal, source, nettoyage et quotas vérifiés : [run56-ci.json](docs/evidence/v2/run56-ci.json).
SDK officiel vérifié, pointeur neutralisé immédiatement, clé/SDK éphémères effacés.

La même panne est **reproduite sur les API 34 et 36** avec les vraies lectures Room retenues :
le helper revient avec `journalLoaded=false`, alors que la barre reste cliquable. Quatre cas
Paramètres/Synchronisation rouges avant correction, sans modifier le produit. Le helper partagé
attend désormais le sous-titre propre à la destination, avec le budget commun existant de
15 secondes et un diagnostic sémantique. Aucune assertion de sécurité ni geste n’est retiré.
**38/38 cas groupés réussissent** : démarrage lent, sauvegarde chiffrée/CSV, gestion des données,
réglages historiques, états de synchronisation et navigation Samsung. Preuves `checkpoint-10-startup-*`.

La revue Claude est actualisée en lecture seule jusqu’à **`ef70fb3f6a0ddce7018a3ed8169be2a50b20bc17`**,
rapports phase 1, phase 2 et alignement compris. Les arbitrages produit restent inchangés.
Le manque de couverture « pause → quitter → recréer → revenir → reprendre » relevé par la
matrice Run50 est comblé par un parcours réel supplémentaire. **3/3 cas réussis (API 34/35/36)**, identité et résultats enregistrés inchangés ; preuve `checkpoint-10-pause-recreation.json`.
Cette recréation d’activité n’est ni un arrêt matériel du processus ni une recette Galaxy.

**Suite :** checkpoint de tests/preuves (produit identique à `122a2bf`), puis une seule nouvelle
CI complète sur son SHA exact, branche figée, `publish_release=false`, cycle SDK temporaire
inchangé. Candidate **0.46.0 / code 56**. Ne pas relancer de gate local équivalent, ne pas
refaire Outdoor, ne pas livrer l’APK de base Run55 à la place de la candidate consolidée.

## 7 octobre 2026 — Run55 vert, consolidation CP9 avant recette finale

[Run55 / 37689655076](https://github.com/paulhug/programme-sport/actions/runs/37689655076)
a terminé avec succès à **22:01 UTC**, sur le SHA exact
`347fe2cf1407f4879d05d7ddf954473282d6c9a8`, `publish_release=false` :
**2 003 tests réussis**, lint/assemblage signé, identité/contenu et artefact privé vérifiés.
Le SDK officiel a été vérifié à 21:28:42 UTC puis son pointeur neutralisé immédiatement.
L’APK 0.46.0 / 56 existe désormais ; il reste une preuve de la base et **n’est pas livré
comme micro-bêta**. Preuve : [run55-ci.json](docs/evidence/v2/run55-ci.json).

Le présent checkpoint consolide la course Santé reproduite localement, la synchronisation
du test matériel, les options Assistant au toucher, la réduction des animations et l’export
GPX décimal/XML. La [revue Claude](docs/REVUE-INTEGRATION-CLAUDE-V2.md) compare contrats,
performances, tests, risques et recouvrements jusqu’au HEAD Claude `26c24e3` en lecture seule.
Seuls son contrôle qualité ciblé et ses constats utiles d’export sont repris ; Outdoor live
reste inchangé. Validation locale groupée : 28 Kotlin, 156 Python et 28 contrôle V2 réussis ;
lint zéro erreur/fatal, 32 avertissements déjà présents dans le lot local précédent.

**Suite immédiate :** pousser ce checkpoint, vérifier le nouveau HEAD puis lancer une seule
CI complète sur ce SHA exact, branche figée, avec le même cycle SDK temporaire et
`publish_release=false`. Vérifier et remettre uniquement cet APK consolidé après succès.
La recette physique Galaxy reste intégralement ouverte ; les exigences Run50/51 sont conservées.

## V2 — neuvième checkpoint, corrections groupées du gate (7 octobre 2026)

Le huitième checkpoint est sauvegardé sur **`347fe2cf1407f4879d05d7ddf954473282d6c9a8`**,
arbre `0a1751bd1045a4c5eb35e63d36486e715c171627`. Outdoor live et le test de zoom corrigé y
sont présents. Candidate toujours **0.46.0 / code 56** ; aucun APK intermédiaire.

**Second gate local intégral propre : 2 003 cas, 802 UI, deux échecs**, zéro erreur/ignoré ; cinq
modules hors UI verts. Le test de zoom passe. Le test matériel API 34 est strictement celui
corrigé au CP6 : même blob `3331af11a0a3ebd2e70afc9aea5bc1452c6d4042`, attente de fermeture
du message incluse. Les diagnostics montrent le calcul Coach enrichissant la page entre
scroll et clic, déplaçant la rangée hors écran ; aucun message n’est présent. Le test attend
maintenant la proposition réellement rendue avant le scroll, avec le budget existant de 10 s.
Gestes, bornes 10/70, charges 52,5/20,5 et assertions de non-écriture conservés.
[Gate rouge complet](docs/evidence/v2/checkpoint-8-transversal.json),
[diagnostics synthétiques](docs/evidence/v2/checkpoint-8-equipment-diagnostics.json).

L’autre échec attendait le graphique après une sélection « Heure » dans Santé. Une fixture
SQLite contrôlée reproduit le défaut produit : le choix avant résolution des métadonnées
conserve 00:00–01:00, malgré les observations source à 10:12–10:14. Cette preuve est cohérente
avec le timeout du gate, dont l’état interne exact n’avait pas été capturé.
[Reproduction avant correctif](docs/evidence/v2/checkpoint-9-health-hour-baseline.json).
Santé conserve désormais cette demande et aligne une fois la fenêtre sur l’heure observée
lorsque la métrique se résout. Une navigation/période explicite ultérieure l’annule. Trois
régressions SQLite contrôlées protègent alignement, fenêtre manuelle et période choisie ;
observations originales, budgets et assertions existantes conservés.
Validation groupée après intégration sélective : **28/28 tests Kotlin** (9 moteur, 19 UI), zéro échec/erreur/ignoré ; **156 tests Python** et **28 tests du contrôle V2**, zéro ignoré. Lint Preview : zéro erreur/fatal, **32 avertissements**, mêmes catégories et comptes que le lot local précédent. Preuve : `docs/evidence/v2/checkpoint-9-grouped-integration.json`.

**Suite :** finir la collecte Run55, pousser le checkpoint groupé puis lancer le gate complet
CI sur son SHA exact, branche figée, `publish_release=false`. Pas de second gate local lourd
équivalent. Le pointeur SDK a été réapprovisionné pour Run55 puis neutralisé après vérification ;
autres secrets et certificat inchangés.
Aucun résultat local ne constitue une CI verte, un audit d’APK ou une recette Galaxy.

## V2 — huitième checkpoint, test de gestes adapté au statut GPS (7 octobre 2026)

Le lot Outdoor est sauvegardé sur **`3d66b681f01cb44d570c127db0481a0135fc1479`**,
arbre `d7bfbc968ca2c8de02b93ec2129bc91ae44ecc11`, après le sixième checkpoint corrigé.
Candidate **0.46.0 / code 56**, branche `chatgpt/samsung-health-android-043`.

**Premier gate transversal propre sur ce SHA : 2 003 tests exécutés**, dont **802 UI**,
**un échec**, zéro erreur/ignoré. Les cinq autres modules réussissent. Le seul échec est
`MapGestureTest.pinchZoomsBothWaysInsideTheScrollablePlannerWithoutChoosingADeparture` :
son lecteur de zoom convertissait aussi le nouveau suffixe « Localisation inactive » en nombre.
La cause `NumberFormatException` précède les gestes ; ce résultat n’est pas un gate vert.
Preuve complète : [checkpoint-7-transversal-first.json](docs/evidence/v2/checkpoint-7-transversal-first.json).

Le test extrait maintenant la valeur avant le séparateur et exige explicitement le statut
inactif. Tous les gestes, seuils de zoom, assertions de non-sélection du départ et clic final
restent inchangés. Aucun code produit ou budget de test n’est modifié.
Validation ciblée : **1/1 cas**, zéro échec/erreur/ignoré, sur le test corrigé ; preuve `docs/evidence/v2/checkpoint-8-gesture.json`. Cette réexécution ne remplace pas le prochain gate complet.

**Suite :** pousser ce correctif avec sa preuve, vérifier le nouveau HEAD complet, réexécuter
les six modules sans filtre sur son checkout propre, puis le seul workflow autorisé avec
`source_ref=<ce nouveau SHA>` et `publish_release=false`. La branche reste figée jusqu’à la
fin du run. Le pointeur SDK est toujours neutralisé : aucun nouveau réapprovisionnement ou
dispatch CI n’a eu lieu. Le réapprovisionner seulement juste avant ce prochain lancement,
le neutraliser dès lecture officielle vérifiée. **Aucun APK V2 ni recette Galaxy revendiqué.**

## V2 — septième checkpoint, localisation Outdoor opt-in (7 octobre 2026)

Base locale et distante vérifiée : **`98cb4fed5a5b64d6bc3158c168f5fdadcac80129`**, sixième
checkpoint déjà sauvegardé. Branche **`chatgpt/samsung-health-android-043`**, candidate
**0.46.0 / code 56**. Le commit contenant cette section identifie le lot Outdoor suivant.
L’ancien Run53 reste l’échec historique sur `4fb67ff` ; ne pas rejouer cette source comme si
elle contenait les corrections matériel/anatomie du sixième checkpoint ou la localisation.

**Lot codé et testé localement :** Ma position et suivi du parcours activés explicitement,
permissions précise/approximative au runtime, acquisition Android limitée à Outdoor actif,
marqueur/précision MapLibre inline, recentrage ponctuel et caméra libre/suivi. Progression
conservative sur les seuls segments réels, prochaine étape lorsqu’elle est fiable, profil
conservé synchronisé ; aucune liaison, altitude ou distance parcourue inventée. Fonds online
soumis à un accord distinct, protection du dernier viewport live après arrêt, ouverture IGN
confirmée. Pas de stockage automatique, suivi en arrière-plan ou intégration montre annoncée.
Les capacités Outdoor existantes et l’export GPX prévu protégé sont conservés.
[Contrat fonctionnel et confidentialité](docs/OUTDOOR-LOCALISATION-V2.md).

**Validation ciblée : 100/100 cas distincts** (moteur 22, UI 78), dont **86 nouveaux**,
zéro échec/erreur/ignoré. **156 tests Python**, **12 contrôles statiques** ; lint Preview
zéro erreur/fatal, **29 avertissements**. Ces résultats sur les sources locales modifiées
ne constituent pas un gate transversal propre ni une CI verte.
[checkpoint-7-tests.json](docs/evidence/v2/checkpoint-7-tests.json).
Manifeste XML Preview packagé : **47 permissions**, FINE/COARSE présentes, WIFI/BACKGROUND
et services de localisation absents. Cela ne prouve pas les permissions d’un APK signé :
[checkpoint-7-manifest.json](docs/evidence/v2/checkpoint-7-manifest.json).

**Suite exacte :** pousser ce checkpoint, vérifier son HEAD distant complet, puis gate
transversal sur checkout propre de ce SHA et `build-preview.yml`, `source_ref=<ce SHA>`,
`publish_release=false`. Le navigateur fonctionne de nouveau ; aucun nouveau dispatch,
réapprovisionnement du pointeur SDK ni changement de clé n’a encore eu lieu. La procédure
SDK déjà autorisée reste valable : approvisionnement temporaire du seul pointeur existant,
neutralisation dès lecture/empreinte officielles vérifiées, nettoyage éphémère. Poursuivre
jusqu’au seul APK V2 signé et audité si le gate est vert. **Aucun APK V2 construit ou livré,
aucune micro-bêta ni recette physique revendiquée** ; dernière livraison utilisateur : Run52.

## V2 — sixième checkpoint, incident CI Run53 et corrections ciblées (7 octobre 2026)

Parent poussé : **`4fb67ff7130ea2efd2c48b262d923385ff3dd87b`**, arbre
`11413ba69d763ab2fa4a3df1b65232347594f8dd`. Candidate toujours **0.46.0 / code 56**.
Le commit contenant cette section identifie le correctif suivant ; aucune micro-bêta.

Première CI V2 : [Run53 / 37663211886](https://github.com/paulhug/programme-sport/actions/runs/37663211886),
tentative **1**, job **112935725414**, source exacte du cinquième checkpoint. Le run est
**terminé en échec le 7 octobre 2026 à 18:17 UTC**. Les cinq autres modules réussissent ;
UI : **738 tests, 737 réussis, un échec**. Le cas
`EquipmentRangeJourneyTest.EditMachineBoundsThenChooseExactWorkAndWarmupLoads[34]`
expire après 10 000 ms à la ligne 93, dans l'attente du formulaire de calibration.
Ce résultat ne constitue pas un gate CI vert. Lint/assemblage/signature/audits et publication
sont sautés : **aucun APK ni artefact V2 produit ou livré**. L'échec du dernier contrôle
d'accessibilité de l'APK découle de cette absence, pas d'une seconde panne d'artefact.
Preuve durable, run et job terminés :
[run53-first-ci.json](docs/evidence/v2/run53-first-ci.json).

SDK Samsung **1.1.0**, **501 608 octets**, SHA-256 officiel
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`, vérifié sur le
runner à **17:58:37 UTC**. Pointeur privé neutralisé dès cette vérification, confirmation UI
« Secret updated. », valeur `DISABLED_AFTER_SDK_VERIFIED_RUN_37663211886`. Nettoyage de la
clé et du SDK éphémères réussi ; aucun autre secret ou certificat changé. La preuve du run
global terminé prévaut sur le snapshot ancien où le job de nettoyage apparaissait encore
`in_progress` ; ne pas reproduire ce statut périmé comme état actuel.

**Correction ciblée du test :** attendre la fermeture effective du formulaire matériel puis
du message d'enregistrement avant le geste de calibration, au lieu d'un délai virtuel qui
pouvait précéder leur émission. Budgets du clic et assertions charges/travail/échauffement
conservés ; assertions de non-écriture et diagnostic des fenêtres ajoutés. Ce correctif ne
modifie pas le code produit du matériel et ne prétend pas attribuer avec certitude la cause CI.
**Validation finale ciblée :** **5/5 cas distincts**, zéro échec/erreur/ignoré, dans deux
lots finaux : anatomie 2/2 (XML à 18:42 UTC) et matériel 3/3 sur SDK 34/35/36 (18:46 UTC).
Les passages précédents sont historiques, pas des cas supplémentaires. lint Preview :
zéro erreur/fatal, 29 avertissements ; 12 contrôles statiques repassés, zéro échec.
[checkpoint-6-tests.json](docs/evidence/v2/checkpoint-6-tests.json) lie ces résultats aux
SHA-256 des trois fichiers produit et deux tests actuels. Cette validation locale sur sources
modifiées ne remplace pas le gate CI complet du nouveau SHA.
**Illustration :** pose haute des tractions dans `MoreSketches` ajustée pour aligner le menton
avec la barre, mains fixes et corps remonté ensemble ; variantes chinup/neutral/chest_bar
ajoutées à la revue de rendu anatomique. Rendus natifs synthétiques pullup/chinup/neutral
relus en clair et sombre. La pose spécifique chest_bar est corrigée : suspension en clair,
position haute en clair/sombre relues, tête entière, mains/barre immobiles, barre au sternum
supérieur, suspension et retour cohérents. Rendus synthétiques à 360 dp / texte 130 % ;
aucun rendu Galaxy ni pédagogie physique anticipés.

**Suite exacte :** sauvegarder le sixième checkpoint puis vérifier son HEAD distant.
Lorsque la capacité d'exécution sera rétablie, lancer `build-preview.yml` avec
`source_ref` égal à **ce nouveau SHA complet** et `publish_release=false` ; ne pas rejouer
le cinquième checkpoint comme s'il contenait les corrections. L'autorisation de la mission,
des checkpoints/builds et de la procédure SDK persiste ; aucune nouvelle approbation n'est
requise pour cette suite déjà autorisée. Neutralisation du pointeur dès lecture vérifiée et
nettoyage inchangés. **Interruption technique de capacité :** quatre appels navigateur
expirent après 300 s, y compris réinitialisation et inventaire d'état, sans mur d'authentification.
Le connecteur GitHub conserve lecture/push, mais n'expose ni dispatch du workflow ni
administration du pointeur SDK. Il manque ces capacités d'outil, pas une nouvelle permission.
Signature, octets livrés, GPU/IPC et recette Galaxy restent ouverts ; aucun APK V2.

## V2 — cinquième checkpoint, validation locale consolidée prête pour la CI unique (7 octobre 2026)

Parent local vérifié : **`06dc7b9007f01327f3e9373e3fada8710029fc69`**, arbre
`63cc2c1e14c0f93e4fe03bcaa9c66038985cae69`. Les quatre checkpoints de développement sont
sauvegardés. Le commit contenant cette section identifie les corrections finales et leur
passation. Candidate **0.46.0 / code 56** ; **aucun APK V2 construit, signé ou livré**,
aucun dispatch CI, tag ou nouvelle clé à ce stade. La dernière bêta livrée reste Run52.

**Le premier gate local n'était pas vert.** Sur le quatrième checkpoint propre, les six
modules ont exécuté **1916 tests**, dont **737 UI** : neuf échecs UI, zéro erreur/ignoré.
Rapport conservé : [transversal-first.json](docs/evidence/v2/transversal-first.json).
Après collecte et corrections groupées, sept classes UI ont été réexécutées : **35/35**,
sans échec/erreur/ignoré. Les assertions de sauvegarde, prescriptions complètes, références
datées et provenance sont conservées ; la navigation et les sélecteurs suivent les surfaces V2.
Un nouveau cas vérifie le format des moyennes calculées : lecture arrondie avec `≈` si nécessaire,
calcul détaillé accessible, observations/extrema et horodatages source inchangés.

Consolidation par suite du passage complet et des sept réexécutions : **1917 cas distincts
verts**, dont **738 UI**, sans échec/erreur/ignoré. Ce résultat **n'est pas une seconde
exécution intégrale verte sur un arbre propre** : les corrections locales sont indiquées
`sourceDirty=true` dans [local-final.json](docs/evidence/v2/local-final.json).
Répartition : domaine 93, moteur 935, contenu 3, connecteurs 118, données locales 30, UI 738.
**lintPreview : zéro erreur/fatal, 29 avertissements** sur le passage initial et après les corrections groupées. Les derniers
contrôles outils conservés comptent 156 tests Python et 12 vérifications statiques réussis.
Aucun test métier ignoré ni invariant supprimé pour obtenir ce résultat.

**Suite exacte :** checkpoint de ces sources/documents et vérification du HEAD GitHub réel,
puis **un seul** `build-preview.yml` sur ce SHA exact, `publish_release=false`. Ce workflow
refait le gate intégral des six modules sur checkout propre, lint Preview, assemblage/signature
historique et audits du seul APK. Le pointeur SDK privé préexistant peut être réapprovisionné
selon la procédure déjà autorisée ; le neutraliser dès la lecture du SDK vérifiée sur le runner.
Ne pas lancer un APK intermédiaire, relancer Run52 ni demander à nouveau l'autorisation acquise.
Une CI réussie, le téléchargement du binaire, son SHA, sa source embarquée, le certificat,
les audits manifeste/classes V2/ELF arm64 et son accessibilité restent à établir.

La [matrice des 23 missions](docs/REFONTE-V2-IMPLEMENTATION.md) et la
[recette Galaxy unique](docs/RECETTE-V2-GALAXY.md) sont prêtes. GPU Vulkan/fluidité MapLibre,
IPC Samsung/HC, archive privée volumineuse, Keystore/processus, offline, qualité ressentie et
praticabilité terrain ne sont pas prouvés par JVM/Robolectric. Le défaut historique de ZIP
documentaire tronqué reste conservé ; aucun asset APK concerné, scanner inchangé.

## V2 — quatrième checkpoint, fermeture des parcours secondaires (7 octobre 2026)

Parent local/distant vérifié : **`eb058ea144426aab5f7924ee02d3ffbd31f3f7db`**, arbre
`b0222bfefa5beaad846088bf2aa1a0b78c94d2e0`. Les trois checkpoints antérieurs sont poussés.
Le commit contenant cette section identifie le quatrième lot. Version candidate préparée
**0.46.0 / 56** pour l'unique bêta V2 ; **aucun APK, dispatch CI, tag ou nouvelle signature**.

Huit formulaires utilisent les compositions V2, actions fixes, gardes d'abandon et restauration
des brouillons. Programmes, objectifs, matériel et préférences gardent leurs validations et
confirmations. Toutes les synthèses distinguent une heure inconnue d'un vrai minuit.
Les activités en conflit restent consultables avec leurs sources ; leurs valeurs sont exclues
des volumes et comparaisons, sans devenir zéro ni être remplacées par une performance ancienne.
Santé conserve l'identifiant original des mesures exclues, notamment SpO₂, jusque dans les
statistiques longues. L'ouverture d'un extremum revient à l'heure originale ; les filtres de
contexte ne cachent plus le point choisi. Les moyennes journalières calculées sont identifiées.

**Preuves locales :** lot de 143 tests UI, 22 échecs collectés puis corrections regroupées ;
réexécution des quatre classes concernées : **60/60**, dont 45 parcours historiques sur trois
SDK. Corrections Santé **13/13**, Dashboard/contexte Assistant/Endurance **35/35**. Aucun
échec, erreur ou ignoré dans cette réexécution. Les autres nouveaux formulaires, compositeur,
adaptation live, contexte Santé, filtres et navigation passent dans le premier lot.
**156 tests Python** et **12 contrôles statiques** réussis. Captures natives synthétiques
clair/sombre, 360dp et texte 130 %, relues. Cela ne constitue pas un gate global ni un essai Galaxy.

**Suite exacte :** garder les sources gelées, exécuter un gate transversal des six modules et
lint Preview sans APK intermédiaire ; collecter tous les échecs éventuels et corriger par familles.
Puis unique construction signée avec la clé historique, sur HEAD exact, via `build-preview.yml`,
`publish_release=false`. Réapprovisionner seulement le pointeur privé SDK préexistant selon la
procédure déjà autorisée et le neutraliser après lecture vérifiée. Ne pas relancer Run52.
Matrice des 23 missions et recette : `docs/REFONTE-V2-IMPLEMENTATION.md`,
`docs/RECETTE-V2-GALAXY.md`. GPU/IPC/terrain et qualité ressentie restent des contrôles physiques.

**Limite documentaire conservée :** archive de références tronquée dans le HEAD initial ;
finding historique `unreadable-archive`, scanner inchangé. Aucun asset APK affecté.

## V2 — troisième checkpoint de profondeur et continuité (7 octobre 2026)

Parent local/distant vérifié : `b8f60a3c9212deacdd82838ce2c6d8a9923ba829`, arbre
`c8275742408c39de5ea58d8bca03026e6d1f9a2a`. Les deux premiers checkpoints sont déjà sauvegardés.
Version toujours **0.45.0 / 55** ; aucun APK, dispatch CI, tag ou changement de signature.

Séries Santé longues agrégées à partir des échantillons réels, retour aux extrema/points exacts,
énergie/température Samsung et fenêtre sommeil HC distincte de durée réelle sont raccordés.
Today relit le vrai dernier point FC, jamais le point de découverte. Couverture par producteur
HC avec cache SQLCipher v4 additif, reprise bornée et traitement des pages illisibles sans perte
des originaux. Assistant reçoit une identité typée, relit les corrections au Send et respecte
le consentement vivant ; triage douleur/palpitations prioritaire corrigé après tests.
Capacités, compositeur, adaptation live, corrections, verrouillage et diagnostics utilisent les
compositions V2. Journal ouvre les faits/sources et distingue heure inconnue d'un vrai minuit.
MapLibre n'ajoute aucune permission GPS/Wi-Fi ; audit packaging V2 et ELF arm64 renforcé.

**Preuves locales :** compilation réussie ; couverture domaine 8/8 ; moteur 52 tests puis
16 tests recouvrants réussis. UI 126 tests : 102 réussis, 24 échecs en correction groupée.
Animations système et Observations passent désormais. Archives, migrations, anatomie,
signaux, capacités et diagnostics passent. Audit packaging Python 13/13. Aucun gate global vert
ou essai Galaxy revendiqué. Détails : `docs/REFONTE-V2-IMPLEMENTATION.md`.

**Travail suivant encore actif :** derniers formulaires/gardes et restauration, dateOnly dans
toutes les synthèses, Endurance en présence de conflits, filtre de contexte Santé au changement
de fenêtre, corrections de fixtures/clics hors viewport et vérification du triage. Préserver
les modifications locales postérieures à l'index de ce checkpoint. Compiler/tester en lots,
mettre à jour la matrice des 23 missions, puis un gate transversal et l'unique bêta signée.

## V2 — intégration substantielle, deuxième checkpoint de travail (7 octobre 2026)

Premier checkpoint poussé : `2fa8e60db40933e42c00d8c04753448934d29014`, arbre
`7e8cfd6ab897e840b5832223d1310a16235dadce`. Ce lot poursuit la même branche ; version
toujours **0.45.0 / 55**, aucun APK utilisateur, gate CI, tag ou nouvelle clé de signature.

Santé dispose désormais de fiches par métrique/source/unité, heures/jour et périodes,
min/max/moyenne, points exacts, comparaison et plage personnelle lorsqu'elles sont établies.
Les signaux du jour ouvrent ces fiches ; les lectures restent bornées et protégées contre
les captures. La couverture Samsung affiche les vrais jours indexés, les fenêtres demandées,
les quantités, erreurs et confirmations, sans promettre une exhaustivité non prouvée.

Outdoor utilise MapLibre Native 13.6.1 avec transport protégé et style local, segments réels,
caméra, couches, POI, profil synchronisé et offline existant. Le fallback Robolectric reste
une preuve de parcours, pas une preuve GPU. Atlas anatomique face/dos et médias de mouvements
originaux remplacent les silhouettes anciennes. Assistant, programmes, progression, profil,
paramètres, imports, sauvegardes, formulaires et exécution bénéficient des nouvelles compositions.

Compilation principale et tests Kotlin réussies avec dépendances strictement vérifiées.
Premier lot ciblé : domaine couverture 5/5, exploration Santé 9/9 ; UI 64 tests, 46 réussis,
18 échecs principalement de sélecteurs anciens. Après corrections groupées : comparaison
observations 12/12 ; UI 44 tests, 41 réussis, 3 échecs encore en correction (deux sélecteurs
source ambigus et notification système du test Robolectric). Navigation 19/19, Santé détaillée
7/7, couverture 5/5, anatomie 2/2 et shell 2/2 passent dans ce second lot.
Les résultats des lots ne s'additionnent pas en un gate global. Captures synthétiques natives
360dp / police 130 % relues pour anatomie, exercices et plusieurs surfaces produit ; recette
Galaxy, GPU MapLibre, performance et gate transversal **restent ouverts**.

Suite exacte : fermer les écarts identifiés par la revue des 23 missions (énergie/température
Samsung, agrégats explicables des séries fines longues, ventilation des producteurs HC,
contexte de l'Assistant, forme/capacités sans score inventé, compositeur et adaptation live),
revoir tous les rendus et non-régressions, puis gate transversal et une seule bêta substantielle.
Voir `docs/REFONTE-V2-IMPLEMENTATION.md`. Les travaux suivants ne doivent pas être perdus.

## V2 — premier socle produit sauvegardé, cycle toujours actif (7 octobre 2026)

Base vérifiée et restaurée exactement : `b77170725bca1198281431e742ede1fe4397c86a`, arbre
`79cb6fa0316997c9b21a5ad8f0025fcef17c3d3e`, branche `chatgpt/samsung-health-android-043`.
Les fichiers locaux de l'exécution précédente n'avaient pas été modifiés : son patch initial
avait été refusé avant application. Le checkout a été reconstitué avec vérification des SHA
de chaque blob, sans nouveau jeton ni perte de code GitHub.

**Ce checkpoint contient du code raccordé, pas une bêta.** Version encore 0.45.0 / 55,
aucun APK utilisateur, dispatch CI, tag, changement de signature ou migration destructive.

- Socle V2 : palettes clair/sombre lilas/menthe/lumière chaude, surfaces expressives distinctes
  des détails calmes, navigation flottante à cinq destinations, grands caractères conservés.
- Aujourd'hui : objet de rythme issu des activités réellement enregistrées et prochaine séance
  du moteur dans une surface chaude. Aucun score physiologique inventé.
- Mouvement/haptique : sélection et tracés interactifs ; réduction système observée pendant
  l'ouverture des écrans, préférence haptique conservée ; courbes inspectables par glissement,
  réticule et navigation accessible dans les observations exactes.
- Entraînement, Programmes et Progrès : premières compositions V2 raccordées aux destinations
  et moteurs existants ; données absentes distinctes de zéro.

**Vérifié à ce stade :** contrôles d'imports Compose, scripts Gradle et bornage des workflows
réussis. **Compilation Android encore en cours de rétablissement/validation**, tests UI et rendu
V2 non exécutés ; aucune CI ou recette Galaxy V2 revendiquée. Le premier essai de compilation
a révélé un chemin JDK 17 manquant dans le runtime, corrigé dans le lanceur local sans changer
les contraintes Gradle du dépôt.

**Suite exacte :** valider ce socle puis continuer Santé/drill-down et couverture Samsung,
Outdoor/MapLibre, anatomie/médias, programmes détaillés/Assistant/profil/paramètres et cohérence
des écrans secondaires. Les travaux partiels hors de ce checkpoint doivent être conservés et
intégrés lorsqu'ils sont cohérents. Lire `docs/REFONTE-V2-IMPLEMENTATION.md`. Gate transversal et
unique bêta seulement lorsque la directive V2 entière est satisfaite.

## V2 radicale active — mandat canonique du 7 octobre 2026

**Le développement produit est rouvert par décision explicite du propriétaire.** L'ancienne phrase
Run52 « aucun nouveau développement sans retour » reste l'historique de la bêta 0.45.0, mais ne
bloque plus le nouveau méga-cycle V2.

Référence prioritaire : **[docs/REFONTE-RADICALE-V2.md](docs/REFONTE-RADICALE-V2.md)**.
Cette directive impose une refonte sans angle mort et un saut de perception **2008 → 2027** :
flagship/Ultra, interactive, vivante, cohérente, avec profondeur fonctionnelle et simplicité
d'usage. Elle supersède la cible visuelle Run52, sans supprimer ses moteurs, données, tests,
sécurités, preuves ni non-régressions.

Références durables : **[docs/design-v2/](docs/design-v2/README.md)**. Les deux captures
Programme Sport sont normatives pour l'identité V2 ; la planche Samsung Health et l'archive des
captures originales sont des références fonctionnelles **et esthétiques** (drill-down, richesse,
élégance, continuité accueil → détail → historique). **Aucun accès live à Figma n'est requis.**

Le périmètre couvre réellement **toute l'application** : Aujourd'hui, Santé, Entraînement,
programmes, exercices, historique, Assistant, Progrès, Outdoor/maps, synchronisation Samsung,
paramètres, profil, formulaires, états secondaires, carte du corps humain, blessures/douleurs,
croquis/illustrations/vidéos d'exercices. Aucun vestige V1 grossier ne doit faire tache au milieu
d'une V2 premium.

Décision concurrentielle : cas par cas. Ne pas copier pour copier et ne pas inventer pour
inventer. Reprendre un principe tiers s'il est excellent, l'améliorer ou le combiner lorsque
c'est meilleur, inventer lorsque nécessaire, tout en conservant une identité Programme Sport
cohérente et sans copier code/assets propriétaires.

**Point de reprise Work :**
1. vérifier le HEAD réel de `chatgpt/samsung-health-android-043` et lire les lois/documentation ;
2. considérer `REFONTE-RADICALE-V2.md` et les références statiques comme source de vérité V2 ;
3. pousser un **premier checkpoint substantiel assez tôt**, puis continuer avec des checkpoints
   cohérents : une conversation/runtime ne doit plus pouvoir emporter plusieurs heures de travail ;
4. travailler de façon autonome, sans validation frame/onglet/écran par écran ;
5. ne produire aucune micro-bêta ; revenir uniquement pour un vrai blocage décisionnel ou lorsque
   la bêta complète mérite une recette physique Galaxy.

**Ce checkpoint est documentaire uniquement.** Il ne prétend ni avoir implémenté la V2, ni
compilé, ni exécuté un gate, ni produit un APK. La dernière bêta signée reste Run52 0.45.0 / 55.

## Run52 — bêta substantielle 0.45.0 / 55 signée, vérifiée et livrée

**Ne plus déclencher de build Run52. Prochaine étape : recette utilisateur complète sur Galaxy.**
La refonte des cinq espaces et les correctifs physiques antérieurs sont intégrés. Le SDK Android
a été réinstallé après accord explicite sur sa licence ; cette autorisation est acquise.

Un seul dispatch `build-preview.yml`, `publish_release=false` :
[Run52 / 37238080713](https://github.com/paulhug/programme-sport/actions/runs/37238080713),
tentative **1**, job `111541110578`, succès le **4 octobre 2026 à 22:24:44 UTC**
(5 octobre à 00:24 à Paris), durée **28 min 19 s**. Aucun rejeu, aucune correction de source
après le dispatch, aucun tag ni Release. Les commits documentaires postérieurs ne reconstruisent pas l’APK.

- Source de l’APK : **`05d18d33dc2baf83b0e67009f6b9211836bd8191`** ; arbre
  `0d4057fe2e7be6cf32d7a5ee60dc38820f41fa73`, checkout CI propre et source embarquée concordante.
- Fichier unique livré : **`Programme-Sport-0.45.0-Run52.apk`**, **94 728 717 octets**.
- SHA-256 : **`d7136a9a4e3593ba1c4b8d2ea0d5c245fb223e5a5a27588aefb7eb0e5a877238`**.
- Package `com.programmesport.adaptive.preview`, version **0.45.0 / code 55**, min 34 / cible 37.
- Certificat Preview historique inchangé :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` ; signature v3 vérifiée.
- **1772 tests CI**, dont **644 UI**, zéro échec/erreur/ignoré ; 12 contrôles statiques et
  11 tests Python, lint Preview et assemblage verts. Les 22 contrôles APK et 45 définitions DEX
  sont aussi revérifiés sur le fichier téléchargé ; alignement 16 KiB contrôlé.
- Artefact privé `11317011539`, ZIP **39 489 573 octets**, SHA-256
  `9490f59d3a935a0ba8fffe119abd22d6405b9478fbf1dd1174c9ae55ee02945c`,
  expiration GitHub **7 octobre 2026 à 22:24:34 UTC**. Le nom de livraison remplace uniquement
  le nom canonique CI `Programme-Sport-0.45.0-Samsung-recette.apk`, sans changer un octet.

Le SDK officiel 1.1.0 a été vérifié à **21:56:35 UTC**, avant compilation. Son seul pointeur
a ensuite été neutralisé à `DISABLED_AFTER_SDK_VERIFIED_RUN_37238080713`, confirmation GitHub
**« Secret updated »** constatée. Le nettoyage de la clé et de l’AAR éphémères du runner a réussi.
Secrets de signature et `RELEASE_TOKEN` inchangés ; aucun effacement serveur du blob privé promis.

Preuves : [gate final](docs/samsung-health/GATE-FINAL-RUN52.md) et
`docs/evidence/samsung-run52/`. Installer **en mise à jour, sans désinstaller ni effacer les données**,
puis suivre les dix missions et les trois contrôles physiques de la
[recette complète Run52](docs/samsung-health/RECETTE-RUN52.md).
**La nouvelle bêta n’est pas encore validée sur Galaxy.** Volumes/dates de l’archive privée,
IPC Samsung/HC, reprise réelle du processus, Keystore, hors ligne, demi-tours et praticabilité
du trek restent à confirmer par le propriétaire. Aucun nouveau développement sans son retour.

### Checkpoints antérieurs de préparation du même Run52



## Run52 — lot final 0.45.0 / 55, gate local terminé, construction à lancer

Branche `chatgpt/samsung-health-android-043`, base du dernier lot `d6612e0e278fef9ab0008426fe5a3b2c010f9e9f`.
**La refonte substantielle est intégrée et validée localement. Aucun dispatch ni APK Run52 à ce
checkpoint.** La licence SDK est acceptée avec l’accord explicite du propriétaire ; ne pas la redemander.

Le gate complet a exécuté 1769 tests et trouvé 52 échecs. Leur correction groupée, puis les
parcours ciblés nécessaires, donnent **1772 tests distincts réussis, zéro échec/erreur/ignoré** :
83 domain-model, 894 engine-core, 3 content, 118 connectors, 30 data-local, 644 app-ui.
Il s’agit d’un passage complet suivi de corrections ciblées, pas d’une unique invocation CI
sur source propre. Preuve compacte et identification des cas dans `docs/evidence/run52-product/`.
Lint Android exécuté sans erreur (26 avertissements conservés), contrôles statiques verts.
Le dernier ajustement de conservation de période vide a sa vérification Android ciblée ; lint
Preview sera exécuté sur le commit final dans le même run que la signature.

Défauts réels corrigés : recherche de conversations sans dépendance à SQLite JSON1 (Android 14),
archives filtrées avant pagination par lots bornés ; conservation du volet Samsung choisi et
d’une période historique vide après recréation. Tests 14/16, 125 conversations, anciens messages,
archives, restauration et 17 records originaux. Les anciennes suites utilisent maintenant les
hubs Run52 et les volets lecture/sources. Les fenêtres de fixture suivent le fuseau local réel ;
les messages temporaires terminent leur durée avant un clic recouvert. Aucune assertion métier
ni suite n’a été supprimée. Le protocole complet de recette est `docs/samsung-health/RECETTE-RUN52.md`.

Le workflow final inclut désormais **toutes** les suites UI, conserve les matrices, les refus
release/autre arbre, la signature historique et la rétention privée 3 jours. Délai borné 55 min
pour le gate UI borné 40 min plus installation/lint/signature. Le contrôle DEX exige 45 définitions,
dont les hubs, graphiques, contexte Assistant et tronçons Run52. Aucun autre workflow ne change.

**Suite exacte, sans redéveloppement ni micro-bêta :** vérifier le HEAD actuel et l’absence d’un
run déjà déclenché pour lui ; réapprovisionner seulement le pointeur SDK privé existant via le
chemin web autorisé ; unique dispatch `build-preview.yml` sur cette branche, `source_ref=HEAD`
exact, `publish_release=false`. Vérifier toutes les étapes et les octets téléchargés, signature,
source embarquée et 45 composants ; neutraliser le pointeur SDK après lecture vérifiée et
livrer l’unique APK Run52. Aucun build pour les seules mises à jour documentaires ultérieures.
Au moment de ce checkpoint, le pointeur reste celui neutralisé après Run51 ; aucune clé ni
aucun autre secret n’a été modifié. L’interface GitHub connectée et le formulaire du pointeur
ont été vérifiés accessibles, sans écriture.

Les critiques physiques Run51/0.43 restent des critères de recette : archive privée et dates,
IPC Samsung/HC, matériel/Keystore, arrêt réel du processus, hors ligne et praticabilité du trek.
Le test public du trek et les captures SYNTHETIC ne sont pas une validation Galaxy.

### Historique du lot intégré précédent

## Reprise Run52 — SDK rétabli, refonte intégrée et tests ciblés (4 octobre 2026, soirée)

Branche `chatgpt/samsung-health-android-043`. Base de ce lot vérifiée sur GitHub :
`36dc102b99f1bf0d098c5c0e41b1947f5e7c05d5`. **Le méga-cycle reste actif : aucun APK Run52,
aucun dispatch CI, aucune nouvelle version et aucun changement de secret.** Version de travail
encore 0.44.0 / 54 ; seul APK signé historique Run51, source
`58dc4f9cf4b4d046bbf8c4fcb8dba6ab1ce1c119`. Ne pas redémarrer Run51.

**L’ancien blocage de licence est levé.** Le propriétaire a explicitement autorisé l’acceptation
le 4 octobre 2026. La licence a été acceptée dans sdkmanager, puis `platforms;android-37.0` et
`build-tools;37.0.0` installés. Compilation Android et tests avec le véritable AAR Samsung
réussis. Ne pas redemander cet accord. L’AAR original terminé par `.aar.zip` doit être copié
avec l’extension `.aar` pour que Gradle applique la transformation Android ; ses 501608 octets
et son SHA-256 officiel restent identiques. Ne pas modifier le SDK ni ses dépendances.

Socle réellement intégré :
- Aujourd’hui compact, semaine détaillable, séance moteur conservée ; Entraînement expose la
  séance, son explication, les suivantes, programmes, exercices, Outdoor et l’historique.
- Progrès possède une synthèse, endurance comparable, force, objectifs, corps, tests,
  répartition sportive, calendrier et accès au journal filtrable avant pagination.
- Santé recherche dans toute l’archive (sport, date source, source/appareil), restreint la
  lecture aux dates explicitement demandées, compare les périodes à source/unité identiques,
  conserve favoris/ordre, détail, table exacte et provenance du point touché. L’index dérivé
  `health-browse-4` ajoute les scalaires corporels, cardio, récupération et nutrition présents.
- Graphiques bornés à 320 sommets de rendu en conservant extrêmes/lacunes ; originaux et
  valeurs exactes intacts. Anneau d’activité, calendrier et distributions ne prétendent pas
  mesurer les activités non enregistrées. Transitions 240 ms désactivées si Android retire
  les animations. Navigation adaptée aux grands caractères.
- Outdoor distingue Boucle / A → B / Trek, garde les variantes circuit/aller-retour, inverse
  les étapes et valide chaque tronçon. Un échec conserve les bons tronçons ; la relance ne
  redemande pas leurs géométries pendant une heure. Aucun pont droit entre accès recalés.
- Assistant : contexte explicite facultatif pour un objectif, une activité ou une période,
  résolu depuis les objets courants, conservé dans le tour avec citations ouvrables ; recherche
  FTS des anciens messages/titres avant pagination, archives séparées, partage natif. Conversation
  générale, confirmation des écritures, captures et faits calculés du moteur restent conservés.

Preuves locales : compilation Android Samsung ; migration de l’index et conservation des sources ;
recherche/réouverture des conversations ; 19 destinations réelles et 14 scénarios de recette ;
parcours sommeil 3 mois → point exact → source → vélo de mars 2024 ; contexte Assistant sans
écriture implicite ; écrans réels clair/sombre et téléphone 360 dp. Les gestes des anciens tests
Plus/Objectifs ont été migrés vers les hubs, sans retirer leurs assertions métier.
Le trek public demandé a été rejoué avec les réponses IGN collectées ce jour : **5 tronçons
validés, 51796 m, 5339 points**, géométrie source conservée, pas de liaison inventée. Fixtures,
SHA des réponses et test reproductible sont dans `connectors/src/test/resources/run52-public-trek/`.
Ce test ne prouve ni l’ouverture actuelle des chemins ni une recette Galaxy. Le relief du probe
n’a pas été téléchargé ; son absence reste annoncée. Voir `docs/evidence/run52-product/`.

**Point de reprise exact :** terminer la revue visuelle et les dix missions de
`docs/REFONTE-TOTALE-RUN52.md`, puis lancer le gate transversal du lot complet. Corriger ses
vrais défauts sans refaire les développements ci-dessus, sans multiplier les gates par patch et
sans micro-bêta. Vérifier en particulier les anciens parcours Progrès/pause-reprise, les grands
volumes santé, le calendrier/source/exclusions, l’Assistant général multitour et l’Outdoor.
Compléter la sélection de tests CI pour inclure les nouveaux scénarios Run52 avant l’unique
construction finale. Ensuite incrément cohérent de version, push source, unique dispatch
`build-preview.yml` avec SHA exact et `publish_release=false`, validation CI, signature
historique, contrôles source/octets/certificat/composants et nettoyage du pointeur SDK privé.
Aucun build pour les seuls changements documentaires.

Runtime local de cette session : `/tmp/ps-gradle.sh`, Gradle 9.6.0 vérifié, JDK 21 + JDK 17,
SDK sous `/tmp/programme-sport-android-tools/`, caches sous `/tmp/programme-sport-gradle/`.
Le proxy change à chaque commande d’exécution : le wrapper reconstruit ses propriétés Gradle
à chaque invocation à partir de l’environnement courant. Le certificat proxy fourni par le
runtime est ajouté à une copie du truststore ; vérification TLS et dépendances strictes conservées.
Ne pas interpréter un ancien port de proxy comme une dépendance absente.

### Historique du checkpoint précédent — son blocage SDK est désormais levé


## Reprise Run52 — premier socle produit, SDK Android à rétablir (4 octobre 2026)

**Ce checkpoint ne constitue ni un gate Run52 ni une bêta livrable.** Base GitHub vérifiée et
reprise : `423b173409707cc6c32c4d508a598319fb060755`. Tous les correctifs Run52 préexistants
sont conservés. Aucun dispatch CI, build signé, changement de version ou de secret effectué.

Codé dans ce checkpoint : cinq entrées principales Aujourd’hui / Entraînement / Assistant /
Santé / Progrès ; accueil recentré sur semaine, prochaine séance, derniers résultats et cap ;
hub Entraînement réutilisant le moteur et les écrans existants ; composants héros, résumés,
graphiques tactiles avec valeurs exactes ; premier espace Santé avec périodes, familles réelles,
recherche dans la période, favoris ordonnés chiffrés, détails, épisodes et accès aux sources.
La projection SQLCipher passe à `health-browse-3` pour les résumés corporels et autres mesures
scalaires, avec réindexation par page des anciennes archives, sans réécrire les originaux.
Les exclusions explicites de points restent appliquées à ces résumés.

**Blocage réel nécessitant l’accord utilisateur, conformément à la loi VII, cas 8 :**
les anciens `/tmp/ps-gradle.sh`, SDK Android et caches Gradle ont disparu avec le renouvellement
du runtime. Gradle 9.6.0 (SHA vérifié contre le wrapper), JDK 21 et les outils en ligne de commande
ont été retéléchargés. L’installation de `platforms;android-37.0` et `build-tools;37.0.0`
a présenté la licence Android SDK datée du 16 janvier 2019, puis a refusé l’installation sans
acceptation. **Aucune acceptation n’a été fournie.** Demander l’autorisation de cet accord,
ou utiliser une installation déjà licenciée fournie par le propriétaire. Ne pas contourner
le dialogue en fabriquant un fichier de licence. Conditions : https://developer.android.com/studio/terms.
Il ne s’agit pas du pointeur privé Samsung ; celui-ci reste neutralisé depuis Run51.

**Point exact de reprise après accord :**
1. Rétablir le SDK Android local et la commande Gradle stricte avec l’AAR Samsung déjà disponible
   `/workspace/scratch/samsung-health-data-api-1.1.0.aar.zip` (501608 octets, SHA officiel connu).
   Outils actuellement dans `/tmp/programme-sport-android-tools/`. Ne pas rediagnostiquer les
   anciens échecs réseau : les téléchargements fonctionnent dans ce runtime. Le nom de paquet
   SDK disponible est `platforms;android-37.0`, pas `platforms;android-37`.
2. Compiler les écrans et le stockage Android. Exécuter `HealthDashboardStoreTest` et créer les
   parcours/snapshots réels des nouveaux écrans. Les contrôles statiques et les tests JVM ne
   prouvent PAS que les modules Android compilent. Les anciens tests UI utilisant `nav-more`,
   `nav-objectifs`, « À votre rythme » et les trois cartes promotionnelles doivent être migrés
   vers les nouveaux gestes, en conservant leurs assertions métier ; ne pas supprimer ces tests.
3. Continuer la refonte substantielle : Progrès, recherche globale Santé au-delà de la période,
   métriques/familles restantes, comparaison de périodes, densité des grandes séries, sélection
   de source au point inspecté, variantes graphiques/mouvement réduit, Outdoor trois modes et
   segments partiels, Assistant/contextes/historique. Les détails sont dans
   [la matrice d’implémentation](docs/REFONTE-RUN52-IMPLEMENTATION.md).
4. Seulement après les dix missions et le lot complet, gate transversal puis unique bêta signée
   selon le processus existant. Aucun APK intermédiaire pour ce socle.

Preuves actuelles : compilation JVM pure des modules domain-model/content/engine-core ; suites
ciblées de la projection Santé, du catalogue de destinations et des correctifs Assistant/trek.
Voir `docs/evidence/run52-refonte/`. Aucun résultat de compilation Android, rendu, CI Run52,
installation Galaxy ou validation utilisateur ne doit être déduit de ce checkpoint.

## Mandat élargi Run52 — refonte totale produit décidée le 4 octobre 2026

Le propriétaire confirme que Run52 ne doit plus être un simple cycle correctif post-Run51 :
il devient un **méga-cycle de refonte ergonomique, visuelle et pratique de toute l'application**.
Les corrections Run51 déjà codées restent dans le lot ; les critiques antérieures de la bêta
0.43 restent des exigences de non-régression. La prochaine bêta doit être nettement différente
à l'ouverture et rentable à tester.

Référence normative du cycle : [REFONTE-TOTALE-RUN52](docs/REFONTE-TOTALE-RUN52.md).
Benchmark assumé : Samsung Health, Apple Health/Fitness, Google Health/Fitbit, Huawei Health,
Garmin Connect, Oura, WHOOP, Strava, Hevy/Strong, Komoot/AllTrails et Technogym, plus les
captures physiques fournies par le propriétaire. L'objectif n'est pas de copier les données
qu'ils collectent mais leur **façon de structurer, présenter, chercher, historiser et expliquer**
les informations.

Architecture cible de haut niveau : Aujourd'hui / Entraînement / Assistant / Santé / Progrès ;
suppression des fourre-tout de navigation, Santé en consultation claire avec familles/tendances/
historique/recherche puis provenance en second niveau, Outdoor explicitement Boucle / A→B /
Trek multi-étapes, Assistant généraliste par défaut et données personnelles seulement quand
pertinentes.

Ne pas produire d'APK pour les seuls correctifs actuels. Prochaine livraison uniquement après
transformation substantielle du shell, des hubs, de la hiérarchie d'information et des parcours
principaux, puis gate transversal unique.

## Retour physique Run51 — cycle correctif Run52 ouvert le 4 octobre 2026

Le propriétaire a testé l’APK signé Run51 sur Galaxy. Ce retour physique prime sur le gate vert :
**Run51 n’est pas validé globalement.** La livraison signée reste la référence 0.44.0 / 54,
source `58dc4f9cf4b4d046bbf8c4fcb8dba6ab1ce1c119`, mais le travail a repris sur la même branche
après le commit documentaire de livraison.

Constats physiques à traiter ensemble avant une nouvelle bêta substantielle :

- **Outdoor :** le point-à-point existe mais était placé sous la carte et les outils hors ligne,
  assez loin pour donner l’impression que seules les boucles existaient. Le trek connu
  Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne → Saint-Véran → Ceillac échoue avec le
  contrôle de proximité du réseau, et des boucles automatiques montrent encore des branches en
  cul-de-sac suivies d’un demi-tour.
- **Assistant :** le fil entier héritait de `FLAG_SECURE`, empêchant les captures d’écran même
  pour une conversation ordinaire. La question simple « as-tu accès à mes données ? » n’était pas
  traitée comme une question de capacité ; le modèle pouvait répondre trop longuement ou à tort,
  puis dériver vers santé/programme. La conversation générale doit rester générale.
- **Santé / Samsung :** le retour ne permet pas de conclure à une panne de stockage, mais
  l’interface mélange lecture, filtres, imports, sources, audit, diagnostic, sauvegarde et
  suppression au point que l’utilisateur ne sait plus où chercher. La **retrouvabilité** devient
  un critère de validation au même titre que l’intégrité des données.
- **Carte hors ligne :** une marge de 5 km peut dépasser la limite d’objets WFS et la carte
  vectorielle affiche trop de libellés génériques simultanément.

**État Run52 déjà codé et poussé, pas encore validé par un gate :** le fil Assistant redevient
capturable tandis que les écrans santé gardent leur protection ; une question de capacité reçoit
une réponse déterministe courte ; les observations proactives santé/programme sont limitées aux
vraies décisions d’entraînement. Le choix « Trek / point à point » et la recherche d’arrivée sont
remontés avant la carte ; les recalages vers le réseau sont bornés et annoncés sans liaison
inventée ; la détection de cul-de-sac tolère le jitter de géométrie. La carte hors ligne réduit
les libellés et propose des marges plus petites après dépassement.

La consultation Samsung est désormais séparée en **« Mes données »** et **« Sources et imports »** :
une archive remplie ouvre directement la lecture, saute aux dernières données si la fenêtre
courante est vide, permet recherche + filtres, et garde l’audit technique dans l’onglet de gestion.
Les archives pluriannuelles, la pagination, le chiffrement et les sources brutes ne sont pas
supprimés.

**Niveau de preuve actuel : codé et poussé uniquement.** Aucun nouveau Galaxy, aucun APK Run52,
aucun gate final n’est encore revendiqué. Prochaine étape : tests ciblés puis un seul gate cohérent
de ce lot transversal ; corriger ce que ce gate révèle réellement. Ne pas construire une
micro-bêta pour ces seules corrections : la prochaine livraison utilisateur doit rester
substantielle.

## Run51 livré — point de reprise au 4 octobre 2026

**Construction signée terminée : 0.44.0 / code 54**, branche
`chatgpt/samsung-health-android-043`. Source exacte de l’APK :
`58dc4f9cf4b4d046bbf8c4fcb8dba6ab1ce1c119`, arbre
`a6e39bf60954007101154250a3c7c82ced4b03b9`. Aucun développement, changement de test ou de workflow
pendant cette reprise ; le gate local déjà validé n’a pas été recommencé.

**Un seul dispatch** `build-preview.yml`, `publish_release=false` :
[Run51 / 37209464562](https://github.com/paulhug/programme-sport/actions/runs/37209464562),
créé à **14:29:49 UTC**, terminé **success à 15:14:46 UTC**. La première tentative a échoué
avant tout assemblage/signature : un test UI sur 323 a levé une exception de Looper lors de
la création d’un dialogue depuis un worker du banc Compose. La suite concernée a été vérifiée
seule, inchangée (**3/3**), puis **le seul job échoué a été rejoué dans ce même Run51**.
Tentative 2, job `111461245107` : **1 428 tests CI**, dont **323 UI**, aucun échec/erreur/ignoré ;
Lint, assemblage, signature, audits, publication de l’artefact et nettoyage réussis.
La cause déterministe de l’incident n’est pas présentée comme corrigée : voir KNOWN_ISSUES
et `docs/evidence/samsung-run51/ci-attempt1-incident.json`. Aucun second dispatch.

### Identité de l’unique APK

- **Programme-Sport-0.44.0-consolidation-run51.apk**, **94 401 037 octets** ; simple renommage
  de `Programme-Sport-0.44.0-Samsung-recette.apk`, sans modification des octets signés.
- SHA-256 : `05bbe6049d3b6e044c7f0d4eb2c17113057d1ac43de0ebf1a80a004ae0b0dc82`.
- Package `com.programmesport.adaptive.preview`, version **0.44.0 / 54**, min SDK **34**,
  target SDK **37**. Source embarquée et `source-sha.txt` identiques au SHA ci-dessus.
- Certificat SHA-256 historique :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Artefact privé `programme-sport-samsung-recette`, ID `11306554685`, ZIP **39 362 806 octets**,
  SHA-256 `0c9687bbd5e8ce7f5cdf3bfa387bf226d399603876338ba147d858b01b1131d2`.
  Expiration GitHub : **2026-10-07T15:14:38Z**. Copie de livraison récupérée et enregistrée.
- Après téléchargement : taille et digest ZIP, SHA APK, signature, identité/source,
  audit **22/22** et **34 définitions de classes DEX** vérifiés sur les octets livrés.
  Preuves et rapports CI dans `docs/evidence/samsung-run51`.

Le SDK officiel 1.1.0 (**501 608 octets**, empreinte attendue) a été vérifié avant chaque
tentative. Seul le pointeur privé préexistant a été réapprovisionné puis neutralisé après
lecture vérifiée, avec confirmation « Secret updated ». Valeur finale non URL :
`DISABLED_AFTER_SDK_VERIFIED_RUN_37209464562_ATTEMPT_2`. Clé et SDK éphémères effacés sur le
runner ; secrets de signature et RELEASE_TOKEN inchangés. Aucun effacement serveur du blob
privé n’est promis. **Aucun tag ni Release créé.**

**Prochaine étape exacte : recette physique Run51**, installation en mise à jour sans
désinstallation ni effacement, selon [RECETTE-RUN51](docs/samsung-health/RECETTE-RUN51.md).
Consultation volumineuse/dates privées, IPC Samsung/HC, SQLCipher/Keystore matériel, mémoire,
arrêt réel du processus et zone hors ligne en mode avion restent à vérifier sur Galaxy.
**Aucune validation physique Run51 revendiquée.** Les références physiques Run50 restent
limitées au point tactile de courbe et à la pause/reprise de séance.
Les commits de cette passation ne changent que documentation et preuves : **ne pas reconstruire,
ne pas relancer les gates verts, ne pas reprendre les checkpoints historiques ci-dessous**.

---

## Historique du checkpoint local après retour physique Run50 — 4 octobre 2026

**Checkpoint prêt pour la construction unique Run51 — 0.44.0 / code 54.** Les corrections,
Assistant santé local contrôlé, objets retrouvables, parcours généraux, vraie zone hors ligne
et consolidation des hubs sont raccordés. Gate local final : **1 737 tests**, zéro échec/erreur/
ignoré ; **154 tests Python**, **12 contrôles statiques**, Lint **0 erreur / 26 avertissements**.
OSV complet : 128 coordonnées runtime et 134 d’outillage, aucun avis retourné. Détail, assemblage
des preuves et limites dans [GATE-FINAL-RUN51](docs/samsung-health/GATE-FINAL-RUN51.md), recette
matérielle dans [RECETTE-RUN51](docs/samsung-health/RECETTE-RUN51.md).

Aucun nouvel APK construit/signé à ce checkpoint. Prochaine action autorisée : figer/pousser
ce lot, réapprovisionner uniquement le pointeur SDK privé préexistant puis déclencher UNE fois
`build-preview.yml` sur le HEAD propre de cette branche, `source_ref` SHA exact et
`publish_release=false`. Conserver la signature historique ; vérifier SDK, CI, octets de l’APK,
identité/source, certificat et les 34 classes réelles requises avant livraison. Neutraliser
le pointeur SDK après lecture vérifiée. Ne pas relancer un cycle ni reconstruire pour de seules
preuves documentaires. Les checkpoints détaillés ci-dessous retracent la progression du même lot.


Reprise vérifiée sur GitHub : `9171432c02024b745f19c001bfc91c221be65a1c`, branche
`chatgpt/samsung-health-android-043`, version 0.43.0 / code 53. Le propriétaire a maintenant
testé Run50 sur Galaxy : l’import Samsung du 01/01/2026 au 04/10/2026 semble avoir lu un gros
volume, mais **la consultation peut crasher** ; de nombreuses activités, notamment vélo,
apparaissent début octobre à des dates incompatibles avec l’activité réelle. Ces deux P0
priment sur les gates verts précédents. Aucune cause privée ni exhaustivité n’est encore établie.

**Références physiques à préserver :** toucher une courbe pour inspecter un point précis
fonctionne ; mettre en pause un exercice/séance puis reprendre ultérieurement fonctionne.
Ces validations ciblées ne valent pas validation globale de Run50.

Le nouveau mandat est conservé dans [DIRECTIVE-RUN51](docs/samsung-health/DIRECTIVE-RUN51.md).
Le gel Assistant est levé **seulement pour l’accès analytique local contrôlé aux données santé
et la découvrabilité des objets enregistrés**. Aucune base brute exposée au modèle, aucun
export santé implicite. Les anciennes consignes « ne pas modifier l’Assistant » sont historiques
pour ce chantier explicitement autorisé. Aucun changement de loi permanente nécessaire.

Point de travail : index compact SQLCipher v3, navigation par fenêtres indépendante de l’import,
détail à la demande et audit des dates codés ; 28 tests locaux ciblés passent et la sonde
256 Mio reproduit l’OOM ancien / réussit avec l’index. Aucun essai Galaxy nouveau. Voir
[CONSOLIDATION-RUN51](docs/samsung-health/CONSOLIDATION-RUN51.md) pour les mécanismes établis,
les limites de preuve privée et la suite Assistant/navigation/Outdoor. Plusieurs
années doivent rester conservées ; fenêtres/index/pagination/détails à la demande dans les vues,
jamais réduction arbitraire de l’import. Un seul APK substantiel après gate cohérent, pas de
micro-bêta. Aucune nouvelle livraison, modification de signature ou nouvelle CI à ce stade.

Checkpoint suivant : accès santé Assistant typé local et reçus avec destinations enregistrées
raccordés. Le lot ciblé passe : 27 tests Android/Robolectric, 17 tests moteur (dont 9 nouveaux
santé), aucune erreur/ignoré. Recréation et accès au programme par le reçu puis le hub testés.
Pas de modèle natif ni Galaxy revendiqués. Les calculs restent intégraux ; le modèle peut
sélectionner des paragraphes explicatifs vérifiés, sans réécrire chiffres/dates ni inventer
une conclusion. Voir CONSOLIDATION-RUN51 et docs/evidence/run51-assistant.
Suite immédiate : modèle générique des étapes Outdoor, qualité topologique, recherche/POI,
paquet vectoriel hors ligne légal, consolidation navigation puis gate global et unique APK.

Checkpoint Outdoor suivant : parcours ordonnés/circuit/aller-retour, éditeur et recherche IGN
raccordés. 50 tests ciblés passent (26 moteur, 15 connecteur, 9 UI/service). Réponses IGN publiques
Ceillac réelles vérifiées, dont arrivée à Sainte-Anne à 113 m du POI annoncée sans liaison inventée.
Suite précise : implémenter le paquet vectoriel WFS chiffré/atomique avec marge, couverture et
lecture de carte par fenêtre (revue du modèle de menace déjà faite), puis hubs et gate final.

Socle hors ligne ajouté : modèles de couches/couverture, extraction WFS paginée et bornée,
clipping cartographique, stockage AES-GCM par pages et publication atomique du manifeste.
7 premiers tests passent : réouverture sans port réseau, zoom détaillé, clés/intégrité,
remplacement incomplet et pagination répétée. Raccordement Android effectué ensuite : clé Keystore
séparée, espace noBackup, liste des zones, marge/taille/couches, téléchargement annulable et carte
vectorielle par viewport. La recette Compose ouvre une nouvelle instance de contrôleur/stockage
avec tout appel réseau d’extraction interdit, retrouve la zone et zoome. 19 tests ciblés passent,
zéro échec/erreur/ignoré (ce total remplace les 7 premiers, il ne s’y ajoute pas).
Douze couches IGN publiques réelles vérifiées ; extraction complète Ceillac en vérification.
Aucun essai matériel mode avion n’est revendiqué. Suite : profil/terrain, hubs, fenêtres denses,
gate transversal et unique APK signé.


Consolidation suivante : Santé est une destination locale multi-sources (aucun import automatique
à l’ouverture), Outdoor séparé de l’entraînement, liens vers sources et Assistant ; fenêtres
1 h/15 min en plus de 1/7/28 jours, y compris les deux heures d’automne. JSON technique préparé
hors UI et borné, retour vers les champs paginés conservant leurs indices. Surfaces/passages
BRouter et pentes du profil affichés avec limites de source/résolution.

L’extraction Ceillac réelle a révélé les géométries WFS entières intersectant la zone :
135 296 145 octets reçus, 16 549 531 octets chiffrés conservés, 200 pages. Estimation sur une
page de 20 objets ; transfert et stockage distincts (plafonds 256 / 64 Mio). Sonde Kotlin sous
256 Mio de heap : réouverture sans réseau, 1 077 points de trace identiques, détails du lac
accessibles malgré la limite de la vue générale. POI prioritaires avant décoration.

Volume mixte : trois ans, 3 756 records, 1 576 800 points FC HC + 188 400 points de logs Samsung,
137 622 496 octets bruts en 1 095 pages ; index/détail/réouverture passent. Dates Samsung de
réalisation antérieures à octobre, import du 4 octobre distinct. Tests ciblés navigation,
localité de Santé, terrain, dates/heure d’hiver et vue brute dense passés. Gate global à faire.
Version préparée de l’unique prochaine bêta : **0.44.0 / code 54**. Aucun nouvel APK signé.

---

## Historique de livraison — bêta substantielle Run50

Le gate local du lot a été poussé en `32f3aebe734e955b2dc5b2b09304232194201f47`.
La passation documentaire suivante porte le **HEAD de build exact**
`1e0c66cf9476d5171abad1983c1b98a9c930a2bd`, arbre
`6e3c2d569cf4c857c597603404492f71dea3f4b2`, sur
`chatgpt/samsung-health-android-043`. Version **0.43.0 / 53** ; Assistant,
package Preview et signature historique inchangés. Cette mise à jour est documentaire.

**Terminé localement :** 1 679 tests sans échec/erreur/ignoré, 154 tests Python, 12 contrôles
statiques, Lint Preview **0 erreur / 26 avertissements**. Index final contrôlé : 1 403 couples
chemin–blob, aucune détection non autorisée. Réponses OSV complètes : runtime 128 coordonnées,
outillage résolu 134, aucun avis retourné. Voir [gate final](docs/samsung-health/GATE-FINAL-RUN50.md).

La confirmation d’accès GitHub a été effectuée par le propriétaire via GitHub Mobile ;
**Secret updated** a été constaté. Seul le pointeur SDK privé préexistant a été réapprovisionné,
sans toucher aux secrets de signature ni à RELEASE_TOKEN.

**Un seul dispatch effectué :** [Run50 / 37190504157](https://github.com/paulhug/programme-sport/actions/runs/37190504157),
créé le **4 octobre 2026 à 08:55:50 UTC**, terminé **success à 09:18:31 UTC**,
`publish_release=false`. Job `111401486558` réussi : SDK officiel vérifié, contrôles statiques,
**1 366 tests CI** sans échec/erreur/ignoré (dont 296 UI sélectionnés), Lint Preview, assemblage,
signature, audits, publication effective et nettoyage. Aucune Release ni aucun tag créé.

### Manifeste de l’unique APK final

- Fichier livré : **Programme-Sport-0.43.0-consolidation-run50.apk**, **93 958 669 octets**.
  Renommé depuis `Programme-Sport-0.43.0-Samsung-recette.apk` sans modifier les octets signés.
- SHA-256 APK : `5d0489e76c11128bfbd80e5d03220a64f59d3cb1ae4ca17f54137b001dbded8e`.
- Package `com.programmesport.adaptive.preview`, version **0.43.0 / code 53**, min SDK 34.
- Certificat SHA-256 historique :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Source embarquée exacte : `1e0c66cf9476d5171abad1983c1b98a9c930a2bd` ; arbre
  `6e3c2d569cf4c857c597603404492f71dea3f4b2`. Les commits de passation ultérieurs ne changent
  que documentation/preuves ; ils ne justifient aucun nouveau build.
- Artefact privé `programme-sport-samsung-recette`, ID `11298719005`, ZIP **39 190 572 octets**,
  SHA-256 `869b766c20598e7ff6d715a454a14f2e9ff522e386511d7478968b5c8c889bd9`.
  Expiration GitHub : **2026-10-07T09:18:22Z**. APK récupéré et copie de livraison enregistrée.
- Après téléchargement : digest ZIP et APK, signature, package/version, source embarquée,
  audit APK **22/22** et **21 définitions de classes requises** vérifiés indépendamment de la CI.
  Preuves compactes dans `docs/evidence/samsung-run50/delivered-apk.json`,
  `final-ci-tests.json`, `delivered-apk-security.json` et `delivered-components.json`.

Le nettoyage de la clé et du SDK éphémères a réussi sur le runner. Le pointeur SDK a été
neutralisé dès la fin de sa vérification par le runner, **à 08:57 UTC** :
`DISABLED_AFTER_SDK_VERIFIED_RUN_37190504157`, confirmation « Secret updated » observée.
Le runner avait terminé la vérification du SDK (étape 5 success) avant cette neutralisation.
Aucun effacement serveur du blob privé n’est promis. Secrets de signature et RELEASE_TOKEN inchangés.

**Prochaine étape : recette physique Run50**, installation en mise à jour sans désinstallation
ni effacement, selon la [recette courte](docs/samsung-health/RECETTE-CONSOLIDATION-RUN50.md).
Le schéma santé reste 2 ; aucune nouvelle migration destructive. **Aucun essai Galaxy Run50
ni validation utilisateur revendiqués.** La cause exacte du 0 page privé Run49 reste ouverte,
malgré deux défauts reproduits/corrigés localement. Recueillir uniquement le diagnostic minimal
si l’échec persiste ; ne pas réduire arbitrairement la sélection et ne pas purger HC.
Ne pas reconstruire le cycle, relancer les gates verts pour ces seuls documents ou toucher à
l’Assistant. La matrice détaille les capacités livrées et les limites Outdoor/sauvegarde/matériel.

---

## Historique du cycle livré — échec physique Samsung du run 49, 4 octobre 2026

Les paragraphes ci-dessous décrivent les checkpoints successifs. Le manifeste Run50 ci-dessus
est l’état courant ; les anciens « pas encore d’APK » ne sont plus des actions à reprendre.

Retour reçu : l’ancien import Samsung est visible et reprenable/annulable, l’autorisation
fonctionne et l’import se crée, puis passe immédiatement en pause à **0 record / 0 page**
avec `SOURCE_OR_STORAGE_ERROR`. Le gros import Samsung **n’a pas abouti**. HC a présenté un
bilan favorable ; cela ne prouve pas son exhaustivité. Le run 44 reste la référence des
17 éléments réellement comparés. Aucun Assistant n’est modifié.

Base vérifiée et restaurée exactement depuis GitHub : `b2f73843c79ac202b40ed836f095a013a4b61d19`,
branche `chatgpt/samsung-health-android-043`. La [directive Run49](docs/samsung-health/DIRECTIVE-MEGA-CYCLE-RUN49.md)
a été conservée intégralement. P0 d’abord ; les gels historiques plus bas ne remplacent pas
ce mandat. Un seul nouvel APK de recette à la fin du lot, pas de release/tag.

Travail en cours : diagnostics fermés par étape, état par tâche, bilan explicitement partiel,
reprise sélective et partition atomique des réponses source trop grandes pour une page locale.
[Comparaison run44/run49, contre-tests, limites et suivi](docs/samsung-health/REGRESSION-RUN49.md).
**Pas encore de nouvel APK ni de validation Galaxy.** Les résultats intermédiaires ne sont pas
une validation finale : compléter les tests/transactions/parcours avant tout build signé.

Consolidation suivante : choix personnels durables d’identité et de source métrique,
inspection des courbes et tableaux exacts raccordés aux deux entrées santé.
[Portée, stockage et tests de ce checkpoint](docs/samsung-health/CORRECTIONS-ET-CONSULTATION-RUN50.md).
La sauvegarde portable santé est maintenant raccordée et testée sur données synthétiques,
avec restauration transactionnelle additive et reçu durable.
[Format, périmètre, preuves et limites](docs/samsung-health/SAUVEGARDE-PORTABLE-RUN50.md).
Le centre commun lit maintenant les bilans durables Samsung/HC ; les séries et tris des fiches
sortent du thread UI. Le profil de relief devient inspectable et les capacités hors ligne sont
séparées dans l’écran. [Organisation, composants et roadmap vérifiée](docs/samsung-health/UX-ET-OUTDOOR-RUN50.md).
[Matrice unique des 29 sections](docs/samsung-health/MATRICE-DIRECTIVE-RUN49.md).
Le type personnel d’activité et l’exclusion/réintégration d’un point sont raccordés aux mêmes
commandes durables et à la sauvegarde. Le travail continue : consolidation transversale et gate final.

### Reprise après interruption — gate local terminé

Le HEAD `7731485f159ade83fb4d0d4ecf3fdff7f682dda5` a été revérifié sur GitHub le 4 octobre.
Le travail non poussé a été conservé. Le défaut de navigation pendant le chargement des bilans
est corrigé pour Samsung et HC ; les parcours reprise/premier plan/recréation/sauvegarde passent.
Gate local final réussi : **1 679 tests Kotlin/JVM/Robolectric**, aucun échec ni ignoré,
dont 609 UI réexécutés ; modules non modifiés UP-TO-DATE. **154 tests Python**, 12 contrôles
statiques et Lint Preview réussis. Version **0.43.0 / 53** conservée, Assistant inchangé.
[Preuves, revue et limites du gate](docs/samsung-health/GATE-FINAL-RUN50.md).
[Recette humaine courte](docs/samsung-health/RECETTE-CONSOLIDATION-RUN50.md).

Point suivant exact : pousser ce lot cohérent, préparer le pointeur SDK privé existant selon
RECETTE-SIGNEE-GALAXY, puis **un seul dispatch** `build-preview.yml` sur cette branche et son
HEAD exact, `publish_release=false`. Télécharger et contrôler les octets avant toute annonce
de livraison. Aucun APK Run50 n’existe encore ; la validation physique du gros import reste
ouverte. Ne pas retester/reconstruire les checkpoints précédents et ne pas modifier l’Assistant.

---

## Historique — correctif du blocage physique Samsung du run 48, 4 octobre 2026

Le run 48 **n'est pas validé sur Galaxy** : gros import HC apparemment terminé avec bilan,
mais Samsung direct ne permet pas de lancer « Lire toute la période » malgré les autorisations.
Aucun gros import Samsung effectué. Toute nouvelle évolution est suspendue jusqu'au correctif.
Base GitHub vérifiée `7792aadfbfb3793b44a72d31899fceb920332aa3`, branche Samsung actuelle,
version 0.43.0 / code 53 et clé historique conservées ; Assistant inchangé.

Correction : identité de source typée et compatibilité des anciennes enveloppes, sélection
indépendante Samsung/HC, début atomique, restauration durable des états, panneau de reprise
visible avant les réglages et annulation ciblée sûre des seuls imports non confirmés.
Un run illisible/obsolète n'est plus un verrou silencieux. Les sources inconnues restent
conservées avec avertissement ; aucune origine ni suppression n'est inventée.

[Diagnostic, correction, couverture et recette courte](docs/samsung-health/REGRESSION-RUN48.md).
Validation locale du correctif : **230 tests Kotlin/JVM réussis** (70 domaine, 24 stockage,
136 UI), sans échec ni cas ignoré ; **23 nouveaux tests** (4 identité, 18 imports en attente,
1 recréation Activity), inclus dans ce total. Lint Preview : 0 erreur, 27 avertissements existants.
12 contrôles statiques et 154 tests Python réussis. Rendu natif 360×640 du REVIEW inspecté.
La contre-épreuve avec l'ancien écran échoue bien sur le bouton de lecture désactivé.
Rapport : `docs/samsung-health/VALIDATION-IMPORTS-RUN48-LOCAL.json`.

CI corrective **run 49 / 37160574603 réussie**, source logicielle exacte
`34604a78ffd02e01c3dcafff60a9622c8ae028ce` ; arbre `fa6dee05876c8b8f816aa51f28888f6e357bd330`.
**1 281 tests Kotlin/JVM réussis**, sans échec ni cas ignoré. Rapport exact :
`docs/samsung-health/VALIDATION-IMPORTS-RUN48-CI.json`. Un seul dispatch, `publish_release=false`,
aucune Release ni tag créé. Le commit de cette passation est documentaire uniquement ;
il ne change pas la source embarquée et ne justifie aucune reconstruction.

### APK correctif de recette — run 49

- [Run 49](https://github.com/paulhug/programme-sport/actions/runs/37160574603),
  état GitHub final `success`, dernière mise à jour `2026-10-03T23:27:13Z`.
- APK : `Programme-Sport-0.43.0-Samsung-correctif-import-run49.apk`, **93 549 069 octets**.
  Renommé depuis `Programme-Sport-0.43.0-Samsung-recette.apk` sans changer les octets signés.
  Package `com.programmesport.adaptive.preview`, **0.43.0 / code 53**.
- SHA-256 APK : `2831ac70815dc0ab36c3b04a52a13d14f3ae2a9309c7a9a348ab22ef0d1da878`.
- Certificat Preview historique SHA-256 :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Artefact privé `programme-sport-samsung-recette`, ID `11288101216`,
  ZIP **39 045 110 octets**, SHA-256 `d24d9caadf09644619c300323faa24618def07a4fdc1c1c0a01fb577b8c5ff4a`.
  Rétention **3 jours**, expiration `2026-10-06T23:27:04Z`.
- Empreinte ZIP, source du manifeste et source embarquée, signature, package/version,
  classes SDK Samsung et HC et audit APK **22/22** revérifiés après téléchargement.
- Nettoyage runner de la clé et du SDK éphémères réussi. Le seul pointeur SDK autorisé a été
  neutralisé après récupération (« Secret updated » constaté). Secrets Preview et RELEASE_TOKEN
  inchangés. Aucune suppression serveur du blob privé préexistant non référencé n'est revendiquée.

**À tester sur Galaxy : correctif run 49 non validé physiquement.** Installer en mise à jour,
sans désinstallation ni effacement des données, puis suivre la recette courte de
`REGRESSION-RUN48.md`. Les livraisons plus bas restent historiques.

---

## Historique — méga-bêta multi-sources, run 48, 3 octobre 2026

- Branche **`chatgpt/samsung-health-android-043`**, base de cycle
  `151bb603bae4a4dbd0bd19301b064f51355cd5c0` ; checkpoint poussé
  `dc8dc04c82753c2f64da6f01563edc3557afbe0e`. Version **0.43.0 / code 53**, inchangée.
- Claude historique `claude/youthful-faraday-jfif52`, SHA
  `26a8d167c2d416a89e544161857ec3213e5279d4` : aucune écriture, merge ou force-push.
- La directive propriétaire autorise explicitement la reprise élargie après amélioration du
  blocage. Les gels plus bas sont historiques. **Run 44 reste la référence physique des
  17 éléments ; run 45 régressif ; run 47 non validé globalement.**

### Architecture et fonctions raccordées

Sources Samsung SDK officiel 1.1.0 + 40 types HC réels → staging brut SQLCipher → têtes/révisions
et lignée → identité d'événement multi-critères → résolution par métrique → épisodes/timeline →
API d'analyse locale. Aucun Assistant, prompt, modèle ou comportement conversationnel modifié.
Pas de source brute remplacée, pas d'alternative supprimée, pas d'upload ajouté.

Le flux HC est utilisable dans Synchronisation : familles/permissions, période, pages automatiques,
pause/reprise et une confirmation, Changes/révisions/suppressions, sync opt-in à l'ouverture.
Les mêmes vues permettent de comparer les sources d'une activité/nuit et de retrouver le JSON.
Le lecteur Samsung direct et les archives AES-GCM historiques restent accessibles indépendamment
d'une panne du nouvel index. Sessions guidées : prescriptions/actions/révisions/annotations,
chronologie prévu/observé/inféré/confirmé et rattachement de données reçues après la séance.

### Migrations, sécurité et navigation

Base `health-data-v1.db` et enveloppe existantes conservées, schéma **1→2 transactionnel**, sans
reset destructif. Archives 44 copiées idempotemment sans changer les originaux. Échecs de copie,
clé absente/invalide, corruption et import en attente restent explicites. Pas de JSON1 requis.
Indices, curseurs, audits et réglages dans SQLCipher/Keystore/noBackup. FLAG_SECURE est désormais
arbitré entre verrou et écrans santé imbriqués, pour résister à la recomposition du shell.
Navigation par références ; pas de payload santé dans SavedState. Pas d'export portable nouveau.

### Ce qui est seulement préparé ou limité

Pas de capteurs live/Worker fermé, HC GPS, SDK Garmin/Technogym natif, segmentation multisport
universelle, rapprochement géométrique GPS, correction manuelle des associations ambiguës,
migration automatique des statistiques historiques ni adaptation automatique du programme.
La qualité machine exige une déclaration réelle d'appareil : le package Technogym ne suffit pas.
L'analyse UI initiale couvre sommeil à stades complets et FC à effort comparable ; le contrat
plus large est testé synthétiquement, tous les extracteurs ne sont pas raccordés.
Bornes : brut 1 GiB, audit dérivé 64 MiB, vues 10 000 records/64 MiB par défaut ; limites annoncées.

### Validation et livraison du gate final

Codé et compilé avec vrais AAR Samsung/HC. Modules hors UI : **1 046 tests locaux réussis**
(66 domaine, 843 moteur, 3 contenu, 110 connecteurs, 24 stockage). **213 tests UI réussis
en un passage groupé** après reprise. Total Kotlin/JVM : **1 259**, sans échec ni cas ignoré ; lint Preview réussi, 27 avertissements
existants/non bloquants. Preuves : `docs/samsung-health/VALIDATION-MEGA-LOCAL.json`.
12 contrôles statiques,
154 tests Python. Tests natifs téléphone 411×891, 360×640, police 130 %, clavier, retour/recréation.
Charge synthétique trois ans / 1,58 million de points cardio ; métriques et limites dans le dossier.
**CI run 48 réussie : 1 258 tests Kotlin/JVM, sans échec ni cas ignoré** (212 UI ; le test de
charge supplémentaire est exécuté localement). Rapport exact :
`docs/samsung-health/VALIDATION-MEGA-CI.json`. Lint, assemblage, signature et publication privée
réussis. **Galaxy : non testé. Validation utilisateur du méga-cycle : absente.**
Aucun résultat synthétique ne valide SQLCipher,
Keystore matériel, permissions/IPC réels ou performances du Galaxy.

### Manifeste de l'unique APK final

- Source logicielle exacte : `607ed6898e3b885d532d7707e37115665b76757d` ; arbre
  `43a7e70192b35954fd7b49decc775e671b1efbf9`. Le commit de cette passation est documentaire
  uniquement ; il n'est pas la source intégrée à l'APK et ne justifie pas une reconstruction.
- [Run 48 / 37154334644](https://github.com/paulhug/programme-sport/actions/runs/37154334644),
  terminé avec succès le 3 octobre 2026 à 21:33 UTC ; un seul dispatch de ce cycle,
  `publish_release=false`, aucune Release ni tag créé.
- APK livré : `Programme-Sport-0.43.0-Samsung-mega-beta-run48.apk`, **93 516 301 octets**.
  Nom dans l'artefact : `Programme-Sport-0.43.0-Samsung-recette.apk` ; renommage sans modifier
  les octets signés. Package `com.programmesport.adaptive.preview`, **0.43.0 / code 53**.
- SHA-256 APK : `492347e0cb9d51b93ebe00112784aaddef6abf592089233981160cee09c072bf`.
- Certificat Preview historique SHA-256 :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Artefact privé `programme-sport-samsung-recette`, ID `11286185512`, ZIP 39 024 760 octets,
  SHA-256 `d8552dd5ecd69cace1bb9cf11b4486bcc92eb0c54c77c58a90bbc94e4bbad0f4`.
  Rétention GitHub de ce run : **3 jours**, expiration le 6 octobre 2026 à 21:33 UTC.
- Après téléchargement : empreinte ZIP, manifeste de source, source embarquée, signature,
  package/version, présence effective des classes SDK/Samsung/HC/multi-sources et audit APK
  **22/22** revérifiés. Aucun résultat de lecture physique Galaxy revendiqué.
- Nettoyage de la clé et de l'AAR temporaires réussi dans le runner. Seul le pointeur SDK
  temporaire autorisé a été neutralisé après son téléchargement ; « Secret updated » constaté.
  Aucun secret Preview ni RELEASE_TOKEN changé. Le blob SDK privé préexistant, non référencé
  dans l'arbre/l'historique Git, n'est pas annoncé comme supprimé du serveur.

### Reprise vérifiée depuis GitHub

Le HEAD distant `dc8dc04c82753c2f64da6f01563edc3557afbe0e` correspondait exactement au
checkout retrouvé. 54 fichiers non poussés ont été préservés et revus, aucun commit local
supplémentaire ni stash. Tests réellement relancés ; comparabilité capteur/méthode corrigée
et quatre tests adversariaux ajoutés. Le gate CI couvre les mêmes suites (sauf la charge
synthétique, exécutée localement). Audit index et historique : aucune détection non revue.

### Reprise autonome

1. Lire [MEGA-CYCLE-MULTI-SOURCES.md](docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md),
   [modèle de menace](docs/samsung-health/THREAT-MODEL.md) et
   [recette finale](docs/samsung-health/RECETTE-MULTI-SOURCES-GALAXY.md).
2. Le lot logiciel et ses preuves sont poussés ; le run 48 est l'APK final de ce cycle.
   Ne pas refaire de build pour cette seule mise à jour documentaire.
3. Installer cet APK en mise à jour de Preview, **sans désinstallation ni effacement**.
   Exécuter la recette physique courte, d'abord sur environ 30 jours.
4. Consigner le retour Galaxy avant de généraliser. Une régression physique prime sur les tests
   locaux/CI ; toute correction suivante part du HEAD GitHub vérifié et d'un défaut réel.

---

## Historique — correctif de la régression Galaxy du run 45

**Le run 45 est non validé sur Galaxy / régression observée** : ouverture indisponible,
import désactivé et navigation perdue. Le run 44 reste la référence physique pour les
17 éléments. Les indications antérieures « prêt pour recette » ci-dessous sont historiques.
**Ne plus installer le run 45. Le gel du chantier élargi ci-dessous a été levé par la directive du méga-cycle.**

Branche `chatgpt/samsung-health-android-043`, base `84b4a4a1509d73ad72f97a1f251014c5c3c3a9a7`.
Correction de l’ouverture SQLite native, découplage du lecteur direct, restauration par
références chiffrées et tests avec MainActivity. Aucun Assistant, version ou clé changé.
[Diagnostic précis, preuves, limites et recette corrective](docs/samsung-health/REGRESSION-RUN45.md).

**Correctif livré : run 47 / 37127793434 réussi**, source exacte
`0cfaa633be7e1da91e57dcbe53bc7e93b52e7166` ; un seul APK correctif,
`Programme-Sport-0.43.0-Samsung-correctif-run47.apk` (0.43.0 / 53, clé Preview historique inchangée).
Codé ; **105 tests locaux distincts réussis** ; compilé et lint réussi ; **20 tests ciblés
passés en CI** ; APK signé, identité/source/DEX et audit **22/22** revérifiés après téléchargement.
SHA-256 APK : `e114616fd1e328c5f4c0339a3963a067078d5e0c3fc58346d5bc4eec6222ee56`.
Clé/AAR temporaires nettoyés par le runner ; seul pointeur SDK neutralisé, « Secret updated » constaté.
**Physiquement sur Galaxy : correctif non validé ; run 45 régression observée.**
Prochaine action : installer le correctif en mise à jour sans effacer les données et exécuter
la recette liée ci-dessus. **Cette attente a été levée par la directive explicite du méga-cycle ; la validation physique globale reste absente.**

---


> **PRÉREQUIS : lire [`PROJECT-LAWS.md`](PROJECT-LAWS.md) avant cette passation.**
>
> Ce fichier décrit un **état** — il change à chaque cycle. `PROJECT-LAWS.md` décrit les
> **lois** — elles ne changent pas avec le cycle. Lire l'état sans les lois conduit à
> refaire les erreurs que les lois existent pour empêcher.

## Historique — lot Samsung du run 45, régressif sur Galaxy

Branche **chatgpt/samsung-health-android-043**, base de ce lot
`e88206a321d89e9acf6961557de70e7840a58361`, version **0.43.0 / 53** inchangée.
L’utilisateur a validé sur Galaxy la fidélité des 17 éléments du **run 44** et demande
maintenant un lot architectural, pas un perfectionnement isolé du visualiseur.
La neutralisation du pointeur SDK précédent a été confirmée par l’utilisateur.

**Source du lot : `0666f4aab693a4df6b8b8fa2d36428e50f46bfec`**, arbre
`ce9b9d761dd9c034b055146868de231399cf3d29`, poussé via connecteur, branche propre.
**APK signé prêt pour la recette — run 45 / 37122256935 réussi.** Source construite
`0ad454efb3b5b23708387dc9cdd95c5b74499479` (code du lot `0666f4aab693a4df6b8b8fa2d36428e50f46bfec`).
Le propriétaire a effectué le dispatch ; le blocage navigateur précédent est résolu.
APK `Programme-Sport-0.43.0-Samsung-recette-episodes.apk`, SHA-256 `5f3599043235a27c6059f340f8cea74432b15ef0b0ef3e849d4577cc6475e0f2`.
Signature APK v3 et certificat Preview historique revérifiés sur le téléchargement,
package/version inchangés, SDK réel et classes du lot présents, audit APK **22/22**.
Le runner a nettoyé clé/AAR ; le seul pointeur SDK a été neutralisé, **« Secret updated »**
constaté. Aucun secret Preview changé, aucune Release/tag ni écriture sur la branche Claude.
**Prochaine action : recette physique du nouveau lot sur Galaxy**, en mise à jour sans
désinstallation. Voir [RECETTE-SIGNEE-GALAXY.md](docs/samsung-health/RECETTE-SIGNEE-GALAXY.md).

**Codé :** import automatique de toutes les pages, staging SQLCipher/Keystore indépendant,
reprise atomique et confirmation globale, révisions/tombstones, migration exacte des
archives déjà confirmées, contextualisation déterministe, vues riches sommeil/activité,
courbes, audit source/révisions, navigation conservée en arrière-plan. Synchronisation
facultative à l’ouverture de cet écran, activée seulement par accord explicite enregistré
lors d’un import confirmé. Aucun Worker permanent ni raccordement Assistant.

**Reprendre par [EPISODES-ET-IMPORT.md](docs/samsung-health/EPISODES-ET-IMPORT.md)** :
architecture, décisions de consentement, limites et recette. **115 tests ciblés distincts réussis**, lint et compilation Preview réussis, rendus natifs
411×891 / 360×640 à 130 % inspectés. Le run 45 apporte le lot nouveau ; le run 44 reste
la référence précédente validée sur Galaxy pour ses 17 sources lisibles.
Ne pas présenter le nouveau magasin SQLCipher ou les contextes comme validés sur appareil.
Aucune écriture sur la branche historique Claude, aucune loi/version/clé Preview changée.

## Historique — retour Galaxy et présentation fiable des archives (run 44)

L’utilisateur confirme la **lecture réelle et une archive de 17 éléments** avec l’APK du
run 43. Le présent lot rend tous les éléments consultables, nomme les sports en français,
affiche dates locales/fuseau et mesures présentes, avec JSON complet séparé. La couche de
conversion déterministe est décrite dans [PRESENTATION-FIABLE.md](docs/samsung-health/PRESENTATION-FIABLE.md).
Base du lot `87ffde6cfdd4fb6ea0fbc9860530417c29328675`, même branche/version/signature Preview.
Aucune conversion ne réécrit les archives existantes, aucun Assistant raccordé.

**APK signé prêt, run 44 / 37099507715 réussi**, source exacte
`79d3443d0c47487a424490664c143535f7f0ab5c`. SHA-256 APK :
`e174b6ddf05fb71d85bfa028993f8c4e659b5c619ba3fa9cfb555975d79a5c38`.
Signature Preview historique et audit 22/22 revérifiés après téléchargement ; **73 tests
locaux réussis**, formats téléphone 411 × 891 / 360 × 640 à 130 % inspectés. Installer comme
mise à jour, puis **Archives confirmées → Voir les 17 éléments** ; aucune réimportation.
Cette présentation a depuis été comparée et validée par l’utilisateur sur Galaxy (voir lot courant). [APK et recette](docs/samsung-health/RECETTE-SIGNEE-GALAXY.md).

**Historique GitHub :** nettoyage clé/SDK runner réussi ; la neutralisation du pointeur
`SAMSUNG_HEALTH_SDK_AAR_URL` a ensuite été confirmée par l’utilisateur. Aucune valeur secrète
n’a été relue, aucune clé Preview changée, aucune Release ni merge.

## Historique : correction UI Samsung après 0.43 — run 43

Sur **`chatgpt/samsung-health-android-043`**, le premier retour Galaxy a révélé Samsung
superposé à Aujourd’hui. **Corrigé**, ainsi que l’import TCX : les deux pages remplacent
le contenu du Scaffold, avec fond opaque, scroll, marges système/clavier et retour vers
Synchronisation. Cause et preuves : [UI-RECETTE-GALAXY.md](docs/samsung-health/UI-RECETTE-GALAXY.md).

**Nouvel APK signé livré, run 43 / 37081166597 réussi**, source exacte
`0f808f0b43de1d9d3d7948e68eb6b2d7b669cf95`. Artefact privé `11258858511`, expiration 17 octobre.
SHA-256 APK : `2b923a2558307aebaeeda0ffa18ba3f31f0f5818ae1af7b386ed8271692924e7`.
Signature Preview historique, package/version 0.43.0 / 53, code corrigé, SDK réel et audit
22/22 revérifiés sur le téléchargement. **24 tests locaux ciblés réussis**, rendus natifs
411 × 891 / 360 × 640, grande police et insets clavier. Ce ne sont pas des lectures Galaxy.

**Prochain pas : installer cet APK comme mise à jour et reprendre le parcours Galaxy.**
Ne pas réutiliser l’ancien APK du run 42. Le pointeur SDK Actions a été neutralisé après
le nouveau succès ; aucune clé ni secret de signature remplacé. Aucun merge, tag ou Release.
[Livraison et recette exacte](docs/samsung-health/RECETTE-SIGNEE-GALAXY.md).

Le HEAD Claude final `26a8d167…` demeure la base préservée. Le SDK 1.1.0 est raccordé ;
les limites d’archive et de lecture sont dans [INTEGRATION-043.md](docs/samsung-health/INTEGRATION-043.md)
et [HANDOFF Samsung](docs/HANDOFF-SAMSUNG-HEALTH-WIP.md). Aucune loi, classe Assistant,
prompt, version, migration ou manifeste modifié par le correctif UI. La passation Claude
ci-dessous est conservée comme historique du cycle terminé.

## MISSION 0.43 — l'intelligence réelle de l'Assistant (ouverte le 2 octobre 2026, publiée)

**Ce bloc est le point de reprise. Il survit au compactage ; il est la première chose à relire.**
Directive « RECENTRAGE FONDAMENTAL », reçue après les premiers essais de la 0.42 (Gemma 4 E2B).
Le principe produit est désormais une loi : **`PROJECT-LAWS.md`, loi XI**.

### Le constat

Gemma 4 E2B converse en français, suit plusieurs tours et garde ses références. Ce qui le bride
vient **de l'application** : consignes (« une à trois phrases », « n'invente aucun exercice »,
« ne propose rien d'autre »), garde-fous trop larges (toute hypothèse médicale retirée, tout
chiffre pédagogique retiré), sélection de contexte (l'objectif 10 km ressorti même quand la
personne dit « peu importe la distance »), et un planificateur qui transforme une question
(« comment améliorer ma foulée ? ») en action. **Ne pas changer de modèle avant d'avoir levé ces
brides et remesuré** ; un changement ne se justifie que par des échecs mesurés venant du modèle.

### Ce que ce cycle doit livrer

1. **Converser sans agir** : explication, enseignement, comparaison, hypothèses, questions —
   sans écriture ni bouton quand rien n'est demandé. Flux : comprendre → expliquer →
   personnaliser → discuter → éventuellement agir.
2. **Sélection de contexte par pertinence** (message › conversation › état actuel › données
   pertinentes › objectifs pertinents › historique) ; une exclusion explicite du tour domine.
3. **Récupération contextuelle** : question → intentions → données pertinentes datées, avec
   provenance, fraîcheur et confiance → contexte compact. Jamais toute la base.
4. **Passé démontré ≠ capacité actuelle** : états par domaine (meilleur historique, récent,
   estimation, confiance), interruption détectée, recalibrage dialogué (« RPE 5 » → moteur).
5. **Observations proactives** pertinentes, nouvelles, répétitives ou anormales seulement.
6. **Santé : triage raisonné** (questions, hypothèses prudentes, signes qui font consulter),
   au lieu du réflexe binaire ; interdits précis : diagnostic certain, prescription de
   traitement, minimisation.
7. **Exercices** : information et exemple pédagogique libres ; prescription chiffrée au moteur.
8. **Questions générales** : réponse brève, pas de refus artificiel.
9. **« Pourquoi ? »** : fait observé / calcul / interprétation / hypothèse / incertitude.
10. **Revue du modèle de menace** avant d'élargir l'accès du modèle aux données.
11. **Batterie comportementale** avec paraphrases, au banc réel E2B, avant toute bêta.

**Condition de livraison** : pas de bêta « parce que des prompts ont changé ». Une bêta seulement
quand les comportements ci-dessus sont mesurés au banc réel et testés.

### Journal d'avancement du cycle 0.43

- **Départ** : `023d667` (0.42.0 / 52 livrée, `v0.42.0-beta`). Loi XI inscrite.
- **Moteur** (`a96e800`) : sujets « question de fond », « analyse », « pourquoi », « reprise »,
  « recalibrage » ; passe de pertinence (exclusion explicite d'un objectif, rappel seulement s'il
  sert) ; `CapabilityStates`, `Recalibration`, `PainTriage`, `AssistantNotices`, `PersonalAnalysis` ;
  garde-fou resserré règle par règle (audit dans `DECISIONS.md`) ; consignes réécrites ; réponses
  à 512 jetons, fenêtre équilibrée à 4 096. Défaut trouvé par la batterie : « ma cheville me fait
  mal » (zone avant la douleur) n'était pas lu.
- **Banc réel 37023778731** (E2B, CPU ARM de CI, pas le Galaxy) : 305/311, premier mot 2,0 s,
  tour médian 16,1 s. Lecture des réponses : vraies explications, données réelles citées, Dublin
  sans refus, triage gradué, recalibrage 60 → 77,5 → 82,5 kg, aucune écriture sur les questions.
  Défauts : réponses trop longues (jusqu'à 38 s, coupées), « VMA = vitesse maximale sans
  alvéoles », « Salut ! » à chaque message, reprise sans explication, une durée « 1 heure, 8
  minutes et 15 secondes » retirée à tort. **E4B** au même banc : qualité voisine, deux fois plus
  lent (premier fragment 2,7 à 13 s, tours 20 à 50 s) → E2B confirmé.
- **Corrections** (`94bcd1e`) : 150 mots au plus pour expliquer, définitions relues du glossaire
  jointes au tour (« Référence », glossaire complété), salut au premier message seulement, consigne
  explicite de reprise, virgules dans les durées. Suppression **effective** d'une conversation
  (purge). `docs/MODELE-DE-MENACE.md`. Banc 37029006803 en cours sur ce commit.
- **Banc 37029006803** (`94bcd1e`) : 310/311 ; VMA juste, reprise expliquée (exercice nommé,
  60 kg × 8), plus aucune réponse coupée.
- **Relectures à sec** (planificateur exécuté localement sur des dizaines de messages réels) :
  trois défauts graves trouvés hors de toute batterie — « est-ce que j'ai déjà eu mal au genou ? »
  proposait d'**enregistrer** une douleur, « mon sommeil a changé ? » devenait une adaptation de
  séance, « combien de km en juin ? » partait sans données — plus « je me sens lourd », « mon
  volume », « le mollet qui tire », « pourquoi tu m'as proposé… », « puis-je viser un semi en
  1 h 30 ? ». Tous corrigés (sujets « historique » et faisabilité, `RaceFeasibility`), testés.
- **Outil `chercher_journal`** : construit et câblé jusqu'au processus d'inférence ; **banc
  37032056871 : jamais appelé par E2B** (0/64 tours) et +1 s de préparation → **éteint**
  (`JournalLookup.OFFERED_TO_MODEL = false`) ; la recherche est faite par le moteur.
- **Gate 37032602751 rouge** : collision de nom `JournalSearch` (moteur) / entité Room de
  `data-local` à la fusion des dex → renommé `JournalLookup`, contrôle
  `tools/check_duplicate_types.py` ajouté aux deux chaînes. **Gate 37035318333 vert** (`fa3b436`).
- **Banc 37035990724** (`bc1c4c2`) : 352/353 ; comparaison de saisons juste ; restaient « une
  sortie de 31,2 km » (cumul hebdomadaire mal lu), allure de l'équivalent attribuée au chrono,
  « intègre-le » trop vague → formulations corrigées (`2a0654d`, version 0.43.0 / 53).
- **Banc final 37039779052** (`2a0654d`) : **352/353**, premier mot médian 2,0 s, réponse médiane
  15,3 s (CPU ARM de CI) ; faisabilité juste (4:08/km → équivalent 4:19/km, écart ~1 %) ; le seul ✗
  est un faux négatif du contrôle. Limite lue : « ton dernier effort de 31,2 km » encore une fois.
- **Gate final 37039783069 vert** sur `2a0654d`. Les commits suivants ne touchent que la
  documentation.

### Livraison de ce cycle — v0.43.0-beta

| | |
| --- | --- |
| Release | [v0.43.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.43.0-beta), prerelease, 2 octobre 2026 17:54 UTC |
| Tag | `v0.43.0-beta` → `3a3b7384c037ac2ccb8e20d8afe34d92e327bedb` (vérifié par l'API) |
| APK à installer | `Programme-Sport-0.43.0-a-installer.apk` — le seul APK de la Release, 91 927 053 octets |
| SHA-256 (empreinte de l'asset, API GitHub) | `3be9ac6246222c11cf43cce4c250a44e4102213e2a747338c134fd8975e89155` |
| Version / applicationId / certificat | `0.43.0` / `53`, `com.programmesport.adaptive.preview`, `df0def04…f74f` (clé historique) — contrôlés dans le run |
| Gate complet | [37039783069](https://github.com/paulhug/programme-sport/actions/runs/37039783069) **vert** sur `2a0654d` ; `3a3b738` n'ajoute que de la documentation |
| Build signé | [37042780244](https://github.com/paulhug/programme-sport/actions/runs/37042780244) vert |
| Banc de la version livrée | [37039779052](https://github.com/paulhug/programme-sport/actions/runs/37039779052) : 352/353, 2,0 s / 15,3 s (CPU ARM de CI) |

**Non vérifié par moi** : le binaire n'a pas été téléchargé depuis cet environnement ; l'empreinte
est celle que GitHub calcule pour l'asset. Les notes de la Release disent à tort que le modèle peut
chercher lui-même dans le journal (outil éteint) ; le CHANGELOG du dépôt est corrigé.

**Point de reprise** : la recette Galaxy, **scénario M** puis L de `docs/RECETTE-MEGA-BETA.md`.
`release_go=false`. Prochain chantier d'écriture identifié : intégrer durablement un travail ciblé
(foulée, mobilité) dans un programme, aujourd'hui dit indisponible.

## CYCLE PRÉCÉDENT (0.42) — sortir définitivement du cycle « Assistant qui ne fonctionne pas »


**Bloc du cycle 0.42, conservé pour mémoire : le point de reprise est le bloc 0.43 ci-dessus.**
Directive reçue le 2 octobre 2026, après la recette de la 0.41.0 sur le Galaxy S25.

### Le constat physique qui ouvre ce cycle (0.41.0, Galaxy S25)

| | |
| --- | --- |
| Téléchargement de Ministral 3 3B | **fonctionne** |
| Installation | **fonctionne** |
| Réponse | **plus d'une minute** |
| Certaines réponses | **« Réponse du modèle refusée »** par le pipeline, sans explication |

Huit à dix bêtas ont été consacrées à l'Assistant. **Cela s'arrête.** La prochaine bêta doit
contenir une solution que l'agent considère **techniquement viable et exploitable au
quotidien** — pas une hypothèse de plus à tester.

### Ce que ce cycle est, et ce qu'il n'est pas

- Ce n'est **pas** « essayer encore un modèle ». C'est **trouver et intégrer une combinaison
  modèle + runtime + pipeline qui fonctionne réellement**.
- **Rien n'est acquis** : ni Gemma, ni Ministral, ni Qwen, ni LiteRT-LM, ni le backend CPU, ni
  l'architecture de chargement, ni le format des prompts. AICore / Gemini Nano, llama.cpp ou un
  autre runtime local se comparent sérieusement. Le coût déjà investi n'est pas une raison.
- **Seul invariant** : les données sportives restent locales par défaut, et le moteur métier
  reste la source de vérité.
- **Ministral 3B n'est pas validé** : il peut rester candidat de comparaison, il ne doit plus
  être recommandé par défaut en l'état. **Les mesures GGUF/x86 ne priment jamais sur le
  comportement Android réel.**
- Chercher le meilleur compromis réel : qualité suffisante × latence × RAM × stabilité × taille
  × compatibilité Android. Le modèle n'a pas à être généraliste ; il doit être **rapide et
  fiable dans Programme Sport** (français naturel, conversation, références aux tours
  précédents, contexte injecté, appel correct du moteur, reformulation, contraintes, plusieurs
  tours, sorties structurées quand nécessaire).

### Critères de performance — éliminatoires

Pour une demande conversationnelle ordinaire, **premier retour perceptible en quelques
secondes** : < 5–10 s bon ; 10–15 s acceptable si la qualité le justifie ; 15–30 s mauvais, à
justifier fortement ; **> 30 s normalement éliminé ; > 60 s éliminatoire**. Aucun modèle retenu
s'il tue régulièrement son processus, déclenche des OOM, chauffe anormalement, produit trop de
sorties rejetées, ne tient pas le contexte, ou exige souvent le repli déterministe.

### Exigences de fond

1. **« Réponse du modèle refusée » ne suffit plus.** Chaque refus montre, en Diagnostics bêta :
   sortie brute, étape, parsing, schéma attendu, validateur, règle exacte, classification
   (sécurité · sortie invalide · JSON/schéma · hallucination métier · sortie vide · parser trop
   strict · prompt inadéquat). **Ne désactiver aucun contrôle ; corriger la couche fautive.**
   « alors prépare-moi un plan » ne doit jamais finir en refus après une minute.
2. **Le moteur décharge le LLM** : allures, chronos, RPE/RIR, règles, prescriptions sont au
   moteur. Le LLM : comprendre → récupérer le contexte → identifier l'intention → appeler le
   moteur → expliquer. Cela doit permettre un modèle nettement plus petit.
3. **Contexte sportif récupéré à la demande** (objectifs, programme, séances récentes et
   prévues, charges, allures, RPE/RIR, douleurs, ressentis, mesures, récupération, tendances),
   **compact** : demande → données pertinentes → contexte compact → modèle. Jamais toute la base.
4. **Refonte du fil** en messagerie moderne : bulles compactes, petites cartes d'action
   (« Voir la séance », « Enregistrer », « Adapter », « Voir pourquoi »), détails techniques
   cachés derrière ⋮ → Diagnostics ou Diagnostics bêta, gestion des modèles déplacée dans
   **Paramètres → Assistant / IA**, bandeau compact « Assistant local indisponible —
   Configurer », composer visible avec le clavier (multiligne, envoyer, arrêter, réessayer),
   dernier message visible, historique (fils, renommer, archiver, supprimer, reprendre).
5. **Bug sweep complet** : crash, perte de données, action sans effet, mauvaise navigation, faux
   succès, données non modifiables/supprimables, état non persistant, UX bloquante.
   Reproduire → cause → occurrences similaires → correction → test.

### Batterie minimale avant toute bêta (avec **plusieurs formulations** par scénario)

| Scénario | Attendu |
| --- | --- |
| « Bonjour, comment vas-tu ? » puis plusieurs échanges | vraie conversation |
| « Combien de temps pour 15 km à 4:33/km ? » | **1 h 08 min 15 s** du moteur, expliqué, jamais recalculé |
| « Je vise 10 km en 35 minutes. » puis « Alors prépare-moi un plan. » | « alors » compris, objectif **non** redemandé |
| « Qu'est-ce que tu me conseilles aujourd'hui ? » | informations locales pertinentes utilisées |
| « Adapte ma séance. » (profil de test renseigné) | séance, objectifs, contraintes, douleurs, récupération exploités |
| « J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner. » | contraintes comprises, adaptation demandée au moteur |
| Plusieurs tours → fermer → rouvrir → reprendre | fil cohérent |

**Pas de moteur rempli de cas particuliers** (`if texte == phrase de recette`) : le système doit
généraliser.

### Condition de livraison

**Pas de 0.42, 0.43… pour tester une hypothèse.** Une bêta n'est justifiée que lorsque
**Assistant de production + modèle retenu + contexte + pipeline + UX conversationnelle** forment
un ensemble viable, sur preuves. Le message de livraison doit dire : « Après comparaison et
mesures, j'ai retenu X avec Y ; voici ce qui a été réellement exécuté, ses performances, les
scénarios passés, les défauts corrigés, les limites restantes et l'unique APK à tester. »

Revenir vers l'utilisateur **uniquement** avec cette solution, ou avec un blocage impossible à
franchir sans lui. Ne pas l'interrompre pour un commit, un test, la CI, une correction, un
changement réversible de modèle/runtime, un refactor, un compactage ou la documentation.

### Discipline

Checkpoint → push → HANDOFF → compactage → poursuite. Tests locaux et ciblés avant les gates
(loi VIII). Aucun workflow de mesure ne peut se redéclencher lui-même.

### Journal d'avancement de ce cycle

- **Départ** : branche `claude/youthful-faraday-jfif52`, commit `89fd817`, arbre propre. Dernière
  bêta : `v0.41.0-beta` (code 51), tag sur `e4769ec`, SHA-256
  `6bb6a5a448bd1168ae31f60ed98b0c3c814808f5266e139ee6a9592c9fc29078`.
- **Appareil de recette** : Galaxy S25 (Snapdragon 8 Elite, SM8750) — d'après les recettes
  antérieures du dépôt.
- **Lecture du pipeline 0.41** (avant toute mesure) : un appel modèle par tour, mais une
  **conversation LiteRT-LM neuve à chaque message** (aucune réutilisation du cache KV : les
  instructions sont repréremplies à chaque tour), **backend CPU imposé** (`Backend.CPU()`),
  réponse **non diffusée** (rien n'apparaît avant la fin de la génération), et tout
  `IllegalArgumentException` du tour — y compris un garde-fou de liaison — rangé sous la même
  étiquette « Réponse du modèle refusée ».
- **Instrument trouvé** : LiteRT-LM publie `litert-lm-api` sur PyPI avec des roues **Linux
  x86_64 et aarch64**. Le vrai moteur et les vrais `.litertlm` deviennent exécutables en CI ;
  la mesure GGUF/llama.cpp n'est plus la seule possible.

- **Banc réel exécuté** (run 36971023701, `ubuntu-24.04-arm`, 4 cœurs, CPU, `litert-lm-api` 0.16.0
  = version de l'AAR, vrais `.litertlm`, empreintes conformes). **Ce n'est pas le Galaxy.**

  | modèle | tour façon 0.41 | extraction 0.41 | persistant : 1er fragment | persistant : tour | préremplissage | décodage |
  | --- | --- | --- | --- | --- | --- | --- |
  | **Gemma 4 E2B** | 13,4 s | 22,1 s | **1,0 s** | **4,8 s** | ~120 j/s | 13,9 j/s |
  | Gemma 4 E4B | 31,3 s | 49,6 s | 2,7 s | 11,2 s | ~45 j/s | 9,1 j/s |
  | Ministral 3 3B | **58,9 s** | **95,8 s** | 5,6 s | 21,1 s | **~22 j/s** | 7,3 j/s |
  | Qwen 3 0.6B | 41,4 s | 73,7 s | 21,5 s | 21,5 s | ~55 j/s | 11,7 j/s |
  | MiniCPM5 1B / 2B | plantage / gabarit refusé | | | | | |

  **Le banc reproduit le constat Galaxy** (Ministral > 1 min) et en donne la cause : un
  préremplissage cinq fois plus lent que Gemma 4 E2B, multiplié par un pipeline qui repréremplissait
  ~1 000 à 1 800 jetons à chaque message. Qualité lue sur les réponses : E2B naturel, reprend les
  chiffres du moteur, ne s'attribue aucune écriture ; Ministral invente (« 150 kg »,
  « 8×800 m à 3:25/km ») et met du Markdown.
- **Décision** : Gemma 4 E2B (`gemma-4-E2B-it.litertlm`, 2,59 Go, Apache 2.0, libre, empreinte
  publiée) + LiteRT-LM 0.16.0 + conversation persistante + pipeline « le moteur calcule, le modèle
  explique ». Fiche du dépôt (présélection, pas preuve) : le même fichier tourne en CPU et en GPU
  sur Galaxy S26 Ultra ; GPU 3 808 j/s de préremplissage, 676 Mo de pic mémoire. Backend :
  automatique — GPU validé par une génération d'essai pendant la préparation, repli CPU sûr même
  en cas de mort du processus.
- **Défaut réel trouvé en écrivant la batterie** : « …mais je veux m'entraîner » (phrase de la
  directive) ne produisait aucune demande d'adaptation. Corrigé dans `PainPhrases`.
- **Banc de l'Assistant DE PRODUCTION** (`tools/assistant-bench`, `banc-assistant.yml`) :
  `AssistantTurnRunner` + `LiteRtChat.kt` (le même fichier que l'APK) + vrais `.litertlm` via
  `litertlm-jvm`, 30 tours de la batterie sous plusieurs formulations. Trois passes :

  | run | modèle | verdicts | 1er mot médian | réponse médiane | ce que la lecture des réponses a montré |
  | --- | --- | --- | --- | --- | --- |
  | 36976239952 | E2B | 85/86 | 2,0 s | 5,4 s | séances chiffrées inventées (3/12), « le moteur indique… », « le repos ne crée aucune dette » lu à l'envers, 4'33 du kilo / demain incompris, 7,8 s de reconstruction après chaque phrase retirée |
  | 36996352124 | E2B | **114/117** | **2,0 s** | **4,6 s** | plus aucune séance inventée ni « moteur » ; restaient : « demain » répondu pour aujourd'hui, libellé de bouton recopié, « voir la séance » sans séance |
  | 36996352124 | E4B | 116/117 | 5,2 s | 9,3 s | qualité équivalente, 2,5× plus lent, moteur ouvert en 14,7 s |
  | 36998509989 | E2B | 131/132 | 2,0 s | 4,6 s | + scénario « vraie séance » (profil sans douleur) ; une séance « Endurance facile · Course · 10 km » lue « séance de 10 km » |
  | 37000164280 | E2B | 131/132 | 2,0 s | 4,7 s | séance expliquée juste (« 65 minutes pour préparer ton objectif ») ; restait : sans bouton, offres vides en fin de réponse → consigne ajoutée |
  | **37001919364** | **E2B** | **131/132** | **2,0 s** | **4,0 s** | **consignes livrées** ; le seul ✗ : « ces douleurs » sans nommer l'épaule (faits justes) |

  Toutes ces mesures : processeur ARM de serveur CI, **pas le Galaxy**.
- **Corrections issues de ces lectures** (moteur, toutes testées en local, 809 tests) : consignes
  (n'invente aucune séance, ne contredit pas, ce que l'application sait faire, question sur le
  premier bouton, ni « moteur » ni « notes ») ; faits en langage de coach sous « NOTES DU COACH » ;
  profil en français (et la FC au repos, clé `rhr`, enfin transmise) ; « 4'33 du kilo »,
  « bornes », « demain » ; garde-fou : référence orpheline et libellé de bouton recopié retirés ;
  une réponse corrigée n'entraîne plus de reconstruction, mais une note au tour suivant.
- **Défaut trouvé par le gate** : « Je vise 10 km en 35 minutes » enregistrait deux objectifs, et
  d'autres formulations échouaient à l'enregistrement (déclaration libre en double). Corrigé.
- **Défauts applicatifs trouvés en refondant l'écran** : au-delà de 12 échanges, reconstruction
  à chaque message (compte de tours limité à la page) ; la confirmation remplaçait la réponse par
  un reçu ; « Voir la séance » proposé sans séance. Corrigés.
- **Écran** : messagerie (bulles, diffusion, Arrêter, Réessayer, actions compactes, appui long :
  Copier / Voir pourquoi / Diagnostic du tour) ; modèle dans **Paramètres → Assistant / IA**
  (processeur Automatique / GPU / CPU, « Réessayer le GPU ») ; bandeau « … — Configurer ».

### Livraison de ce cycle — v0.42.0-beta

| | |
| --- | --- |
| Release | [v0.42.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.42.0-beta), prerelease, 2 octobre 2026 12:25 UTC |
| Tag | `v0.42.0-beta` → `ec0ef2994d27a6bed1fb88ae619a27ac798aae41` (vérifié par l'API) |
| APK à installer | `Programme-Sport-0.42.0-a-installer.apk` — le seul APK de la Release, 91 763 213 octets |
| SHA-256 (empreinte de l'asset, API GitHub) | `28dfb25fbc8d165767d6c79c9916f81091b5702cea6084233e7fb29447fb5df2` |
| Version / applicationId / certificat | `0.42.0` / `52`, `com.programmesport.adaptive.preview`, `df0def04…f74f` (clé historique) — contrôlés dans le run |
| Gate complet | [37003597065](https://github.com/paulhug/programme-sport/actions/runs/37003597065) **vert** sur `0a99d2d` ; `ec0ef29` n'ajoute que de la documentation |
| Build signé | [37005480992](https://github.com/paulhug/programme-sport/actions/runs/37005480992) vert (Lint, assemblage, signature, identité, APK unique, tag) |
| Banc de la version livrée | [37001919364](https://github.com/paulhug/programme-sport/actions/runs/37001919364) : 131/132, 2,0 s / 4,0 s (CPU ARM de CI) |

**Non vérifié par moi** : le binaire lui-même n'a pas pu être téléchargé depuis cet environnement
(dépôt privé, stockage des artefacts hors égress) ; l'empreinte ci-dessus est celle que GitHub
calcule pour l'asset, et les contrôles de signature et de manifeste sont ceux du run.

**Point de reprise** : la recette Galaxy, scénario L de `docs/RECETTE-MEGA-BETA.md`.
`release_go=false`.

### Outils de mesure disponibles (hérités du cycle 0.41)

| Outil | Ce qu'il mesure | Déclenchement |
| --- | --- | --- |
| `tools/probe_model_access.py` | accès anonyme réel aux poids, portes d'autorisation, tailles, empreintes publiées | `diagnostic-modeles.yml` |
| `tools/measure_model_capability.py` | compétence d'un modèle exécuté en GGUF/llama.cpp (x86) — **pas** le moteur ni le format réels | `mesure-modele.yml` |
| `tools/check_workflow_self_trigger.py` | un workflow capable de se relancer sans borne | les deux chaînes CI |

## PASSATION — à lire en premier

**État au 1er octobre 2026, 23:30 UTC.** Le cycle **0.40** répond à un seul constat physique : sur Galaxy,
« comment courir un 10 km en 40 min ? » rendait `Repli déterministe · modèle non installé`.

| | |
| --- | --- |
| Branche de travail | `claude/youthful-faraday-jfif52` — **source de vérité** |
| Version | 0.41.0 / code 51 |
| Statut produit | **`release_go=false`** — la recette physique n'a pas eu lieu |
| Recette | `docs/RECETTE-MEGA-BETA.md`, scénarios **I et J d'abord**, puis A à E |
| Modèles locaux | `docs/MODELES-LOCAUX.md` — candidats, blocages, protocole de mesure |
| Lois du projet | **`PROJECT-LAWS.md`** — à lire avant cette passation, et avant toute modification |
| Bêta de ce cycle | **publiée et vérifiée** : [v0.41.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.41.0-beta), tag sur `e4769ec`, APK `Programme-Sport-0.41.0-a-installer.apk`, SHA-256 `6bb6a5a448bd1168ae31f60ed98b0c3c814808f5266e139ee6a9592c9fc29078`, certificat et manifeste relus dans le binaire téléchargé. Le run du build est rouge à cause d'une assertion fausse de mon pas de vérification (`targetCommitish` vaut `main` quand le tag préexiste) — corrigé ; la livraison est bonne. **Non recettée.** |
| Bêta précédente | [v0.40.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.40.0-beta) — publiée, **sans parcours d'installation utilisable** : ne pas s'en servir |
| Bêta précédente | [v0.39.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.39.0-beta) — publiée, **jamais recettée** |

### Le diagnostic, et pourquoi dix bêtas l'ont manqué

Le badge disait vrai : aucun modèle n'était installé. Ce qu'il ne disait pas, c'est **pourquoi
l'application se trouvait dans cet état**, et c'est là qu'était le défaut. Trois causes
superposées, toutes vérifiées dans le code, aucune dans un modèle.

**1. Le téléchargement mourait avec la composition.** `downloadModel()` tournait dans le
`rememberCoroutineScope()` de `ModelManagerCard`, elle-même à l'intérieur d'un panneau
repliable de l'écran Assistant. Replier le panneau, ouvrir une autre page, revenir en arrière :
la composition est oubliée, sa portée annulée, et **3,66 Go en cours de route s'arrêtent sans
un mot**. Pour qu'une installation aboutisse, il fallait regarder une barre de progression
pendant vingt minutes sans rien toucher.

**2. Tous les échecs rendaient le même écran.** Un 404, une coupure réseau, un disque plein, un
serveur qui refuse la reprise, une empreinte fausse : tous écrits `require(condition)` sans
message, donc tous rendus « Failed requirement. », donc tous affichés comme la même phrase
indifférenciée. **Un message qui couvre tout ne dit rien** — et c'est celui que la recette
physique a lu dix bêtas de suite.

**3. Le nom du fichier était une certitude qu'on ne pouvait pas avoir.** Une carte de catalogue
déclare un nom de fichier ; aucun hébergeur de modèles n'est joignable depuis cet environnement.
Un nom faux traverse la relecture, les tests, le gate et le build signé, puis rend un 404 sur
l'appareil — et rien ne dit jamais que le nom était le problème.

Et un piège ouvert par le cycle précédent : le sélecteur de modèles de la 0.39 **n'indiquait pas
lesquels étaient sur l'appareil**. Choisir une autre entrée faisait basculer l'Assistant en repli
immédiatement et en silence, alors que le modèle précédent était toujours là.

### Ce que le cycle 0.40 change

| Défaut | Correction |
| --- | --- |
| Le téléchargement meurt avec l'écran | La portée vit dans `LocalAssistantRuntime`, donc dans le processus. `startInstall`/`pauseInstall` idempotents, reprise retrouvée au démarrage suivant |
| Tous les échecs se ressemblent | Chaque refus porte une phrase qui nomme sa cause ; `installError` la montre dans la carte et dans la bannière |
| Un nom de fichier invérifiable | `RemoteModelListing` (pure, testée) choisit dans la liste réelle que l'appareil demande au dépôt ; le nom déclaré devient une préférence |
| La carte modèle est cachée | Une bannière permanente tant qu'aucun modèle n'est installé, avec le candidat le moins cher à essayer |
| Le sélecteur est muet | Chaque candidat dit s'il est sur l'appareil, commencé, ou à télécharger |
| 3,66 Go pour tout premier essai | Le catalogue descend à 312 Mo ; le recommandé pèse 557 Mo |
| Une fenêtre trop large empêche le moteur de démarrer | `maxContextTokens` par carte, `InferenceBudgets.clampTo`, et un test qui refuse un modèle incapable de contenir une conversation |
| Le modèle calculait | `PaceQuestions` convertit distance/durée/allure exactement ; le chiffre part au modèle comme `calcul_verifie` |

### Deux défauts trouvés en écrivant la batterie de tests

Ils comptent plus que leur taille, parce qu'ils disent comment les chercher.

- **« Comment courir un 10 km en 40 min ? » ne créait aucun objectif.** Le déclencheur couvrait
  « mon objectif », « je vise », « je veux » — jamais la forme interrogative. La même intention,
  deux formes, deux résultats.
- **« m'en rapprocher » ne désignait pas l'objectif du tour précédent.** `FollowUpQueries`
  reconnaissait « cet objectif », « l'atteindre », « y arriver » — pas le rapprochement.

Les deux sont sur des phrases que la recette prescrit **mot pour mot**, et aucun test ne les
voyait. **Une batterie écrite à partir de la liste du client, et pas à partir du code, trouve ce
que le code ne dit pas qu'il manque.** C'est la leçon de méthode la plus réutilisable du cycle.

### Ce qui n'a pas été fait, et pourquoi

- **Aucun modèle n'a été exécuté.** Cet environnement n'en exécute aucun, et aucune empreinte
  n'y est calculable. Rien ici n'affirme qu'un modèle répond bien.
- **Qwen 3 1.7B écarté faute de preuve d'existence.** Ce serait le candidat le plus intéressant
  qui manque — une autre famille à une taille utilisable. La recherche confirme
  `litert-community/Qwen3-0.6B` et `Qwen3-8B` par leur URL, pas le 1.7B. L'inscrire aurait mis
  dans l'application un bouton rendant un 404 et une provenance affirmée sans preuve.
- **`SyncRunOutcome.NEEDS_REVIEW` n'est pas exercé par le bouton.** Les six autres issues le
  sont. Le produire demanderait de semer l'état de synchronisation chiffré ; la correspondance
  elle-même est testée en pur (`SyncRunsTest`) et le pipeline de relecture a ses propres tests.
  Coût élevé, gain faible : assumé, et écrit plutôt que tu.
- **Aucun service de premier plan pour le téléchargement.** Le manifeste retire délibérément
  `FOREGROUND_SERVICE`. Avec un modèle de 557 Mo, une portée de processus suffit et coûte zéro
  autorisation nouvelle. À rouvrir seulement si la recette montre des installations tuées en
  arrière-plan.
- **La refonte visuelle n'a toujours pas été jugée à l'œil.**

### Enseignements de méthode de ce cycle

1. **Un travail de fond peut être annulé par sa portée.** Le téléchargement était correct :
   reprise par `Range`, vérification d'empreinte, plafonds, `fsync`. Il était lancé depuis la
   composition d'un panneau repliable. Aucune relecture du téléchargement n'aurait trouvé le
   défaut, parce qu'il n'était pas dans le téléchargement. **Quand une opération longue échoue
   sans trace, regarder qui possède sa portée avant de regarder ce qu'elle fait.**
2. **Un message qui couvre tout ne dit rien.** Cinq causes distinctes rendaient la même phrase,
   parce que cinq `require` n'avaient pas de message. Le coût n'est pas cosmétique : c'est dix
   bêtas pendant lesquelles personne, y compris le développeur, ne pouvait savoir laquelle.
3. **Ne pas déclarer ce qu'on ne peut pas vérifier — mais ne pas s'arrêter là non plus.** Le
   réflexe du projet était binaire : soit on épingle une empreinte vérifiée, soit on n'ajoute
   rien, et cela a bloqué le comparatif trois cycles. La sortie est de déplacer la vérification
   là où elle est possible : **l'appareil joint le dépôt, lui.** Le nom déclaré devient une
   préférence, la liste réelle décide, l'empreinte reste constatée et confirmée.
4. **Une batterie de tests écrite depuis la demande trouve ce que le code cache.** Voir
   ci-dessus : deux défauts, sur deux phrases prescrites, invisibles à toute relecture.
5. **Un contrôle statique qui identifie par nom simple doit refuser de deviner.**
   `check_sealed_when` unissait les valeurs des énumérations homonymes : ajouter une enum `Kind`
   a fait signaler trois branches manquantes sur un `when` parfaitement complet portant sur une
   **autre** `Kind`. Il abandonne désormais les noms ambigus et **les annonce** — une couverture
   perdue doit se voir. L'enum du cycle a été renommée, ce qui rend la surveillance : 56
   énumérations contre 55.
6. **Un test qui se fabrique son propre objet vérifie son objet.** Le premier jet de la batterie
   construisait un `Goal` à la main : il ressemblait à un objectif de course sans en être un,
   et `FollowUpQueries` ne le retrouvait pas. Les fixtures passent par `RunningGoals.timedGoal`,
   comme la production.
7. **Un gate rouge n'est pas forcément un code faux — lire l'échec avant de corriger quoi que
   ce soit.** Le run 144 s'est terminé rouge. La validation, elle, était verte de bout en bout :
   `BUILD SUCCESSFUL in 17m 36s`, tous les tests d'`app-ui`, Lint, les dix contrôles, les 112
   tests d'outillage. Le message était `Artifact storage quota has been hit` — un plafond de
   compte, sur le **dernier** pas du job. Modifier du code sur cette foi aurait été corriger
   un défaut qui n'existait pas, sur la base d'une croix rouge.

   C'est le même piège que le rectificatif du run 138, sous une autre forme : une impression
   tirée d'un indicateur, à la place d'une lecture. **Le verdict d'un run se lit dans son
   journal, pas dans sa couleur.**

   Correction structurelle prise dans la foulée : le téléversement d'artefacts ne décide plus
   du verdict des deux workflows. Il reste visible et reste rouge dans le détail du run ; ce
   qui change est qu'un plafond de stockage ne peut plus faire passer une validation verte pour
   un échec — ni bloquer la bêta, le téléversement précédant la publication de la Release alors
   que les fichiers joints à une Release sont stockés ailleurs.

### Ce que ce cycle a coûté

Deux gates. Le premier (run 144) a validé le code sans réserve et n'a échoué que sur le quota
d'artefacts du compte ; le second porte les corrections trouvées pendant qu'il tournait. Aucun
tour n'a été perdu sur une erreur de compilation d'`app-ui`, pour la première fois depuis
plusieurs cycles — les dix contrôles statiques et la relecture manuelle des imports de tout
fichier neuf y sont pour quelque chose, et c'est la seule mesure qui dise s'ils servent.

**Ce qui reste à la charge du propriétaire du compte** : le quota d'artefacts d'Actions est
plein — 2,24 Go pour 500 Mo inclus sur un dépôt privé en plan gratuit. Cela **n'empêche plus la
livraison de la bêta**, un fichier joint à une Release n'étant pas stocké dans les artefacts
d'Actions ; cela empêche seulement de joindre les rapports de gate et la copie de l'APK. Détail
chiffré par famille d'artefacts : `KNOWN_ISSUES.md`, première section.

**Le huitième enseignement.** Le `continue-on-error` posé sur le téléversement pour éviter un
faux négatif a produit pire : un pas rapporté « success » alors qu'il avait échoué, et il
fallait compter les artefacts du run par l'API pour le voir. **Rendre un échec non bloquant
n'autorise pas à le rendre invisible.** Les deux workflows portent désormais un pas de verdict
explicite.

**Le neuvième, et c'est le plus cher payé du cycle : une théorie plausible tenue pour un
diagnostic.** Le `HTTP 403: Resource not accessible by integration` à la publication de la
Release a reçu deux explications successives, et la seconde était fausse.

1. D'abord : « le jeton n'a pas le droit d'écriture, voir Workflow permissions ». Juste, mais
   posé sans preuve.
2. Puis un rectificatif confiant : `gh release create --target` est refusé quand l'empreinte
   visée n'est plus la tête de branche ([cli/cli#9514](https://github.com/cli/cli/issues/9514)).
   Le raisonnement s'appuyait sur une coïncidence réelle — la 0.39.0 avait visé la tête et
   était passée, la 0.40.0 non et avait échoué — et sur une source qui décrivait exactement le
   symptôme. Tout concordait. **Et c'était faux.**
3. Le run 32 a tranché parce que le correctif séparait l'opération en deux appels : le refus
   tombe dès `POST /git/refs`, un appel entier **avant** `--target`. Le jeton n'a réellement
   pas `contents: write`. La première lecture était la bonne, abandonnée pour une théorie qui
   expliquait les mêmes faits sans avoir été testée.

**Et la vraie cause n'était aucune des deux.** Le run 34 n'a pas démarré du tout — zéro pas,
six secondes — et son **annotation de job** dit : *« The job was not started because recent
account payments have failed or your spending limit needs to be increased »*. Une restriction
de facturation du compte, qui se manifestait depuis le début par des symptômes croissants :
d'abord le quota d'artefacts, puis un 403 sur toute écriture, enfin le refus de démarrer.

**La règle, et elle vaut au-delà de ce sujet.** Deux explications peuvent rendre compte des
mêmes observations, et une source qui décrit le même symptôme n'établit pas qu'il s'agit de la
même cause. J'ai produit deux diagnostics successifs, tous deux cohérents avec tous les faits
connus, tous deux faux — et le second a coûté un build de vingt minutes.

Ce qui a tranché n'est aucun raisonnement : c'est **une source de données que je n'avais pas
regardée**. Les annotations d'un job ne sont pas son journal. Les runs 31 à 33 échouaient assez
tard pour qu'on lise leur journal, et le journal ne dit rien de l'état du compte ; le run 34 a
échoué assez tôt pour qu'il ne reste que l'annotation — laquelle nommait la cause depuis le
début, sur les autres runs aussi.

**Avant de bâtir une théorie sur un échec de CI, énumérer les sources : journal, annotations,
état du job, état du compte.** Une théorie qui n'explique qu'une source n'est pas un
diagnostic. Corollaire : une coïncidence de calendrier est un indice, jamais une preuve — « la
fois où ça marchait, X était vrai » ne dit rien tant qu'on n'a pas essayé sans X.

**Avant de pousser, dans cet ordre** : `./tools/local-jvm-harness/build.sh && ./tools/local-jvm-harness/test.sh`,
les dix contrôles `tools/check_*.py`, `python3 -m unittest discover -s tools -p 'test_*.py'`,
puis relire à la main les imports de tout fichier `app-ui` **neuf** — le contrôle ne surveille
que les noms déjà importés ailleurs, donc un type qu'aucun autre fichier n'importe lui reste
invisible.

---

## Cycle 0.39 — le crash P0 et le modèle devenu une donnée

### Le P0, et pourquoi aucun test ne l'a vu

`Centre de synchronisation → Vérifier maintenant` fermait l'application, à chaque appui, quel
que soit l'état de Health Connect. **Deux défauts superposés, les deux corrigés.**

**L'écriture.** Le cycle 0.38 a livré les comptes rendus de synchronisation :
`AppModel.recordSyncRun` écrit `repo.put("sync_run", …)`, `DataInventory` protège « sync_run »
de l'effacement par catégorie, `Snapshot.syncRuns` le relit — et personne n'a ajouté
« sync_run » à `Journal.kinds`. `Repository.append` termine par
`require(Journal.validate(…).isEmpty())`, qui refuse tout `kind` absent de cet ensemble.

**La frontière.** L'action vivait dans un `scope.launch` de composition, dont le corps n'est
protégé par rien : l'`IllegalArgumentException` atteignait le gestionnaire du fil principal, et
Android fermait le processus.

### Les enseignements du cycle 0.39, conservés

1. **Un `kind` de journal est un routage par chaîne de caractères comme un autre.**
2. **Un renoncement silencieux devient une affirmation fausse un étage plus haut.**
3. **Un test qui ne peut jouer qu'un seul chemin ne mesure presque rien.**
4. **Un contrôle qui crie à tort n'est plus lu.**
5. **`app-ui` n'est pas compilable en local, et une refonte laisse des références derrière elle.**
6. **Un contrôle statique se répare avec le défaut qui l'a traversé, pas en général.**
7. **Avant de déclarer un run bloqué : `date -u`, l'heure de départ du job, et la durée
   habituelle.** Le run 138 a été annulé à tort, à quatorze minutes, contre quinze à dix-neuf
   pour un gate normal.
8. **Un point d'injection dont la correction dépend d'un instant est un point d'injection
   fragile.** Préférer un relais permanent dont on change le comportement à un objet qu'on
   installe au bon moment. Deux tentatives ont échoué avant `TestHealthGateway`.
9. **Un outil de diagnostic se teste comme le reste.** Le vidage d'écran retirait **un** « | »
   du dessin d'arbre de `printToString`, qui en met un par niveau : seuls les nœuds de premier
   niveau survivaient au filtre.

---

## Historique des cycles antérieurs

Ce qui suit est conservé tel quel : chaque section décrit l'état du projet à la clôture de son
cycle, y compris ses points de reprise, dont certains ont été traités depuis.

### Ce que la 0.38 a tranché, et qui change la lecture de tout ce qui précède

La recette 0.37 a établi sur Galaxy que **Gemma fonctionne** : chargé, réponse correcte,
génération terminée, 8,7 à 12,8 s, jusqu'à 11 jetons/s. Le test brut le disait, et il avait
raison. L'Assistant, au même moment et sur le même appareil, retombait toujours sur le moteur
déterministe.

La cause n'était ni le modèle, ni un délai, ni un garde-fou : **la fenêtre de contexte était
plus petite que le prompt**. Le profil Équilibré déclarait `maxNumTokens = 1536` ; les seules
instructions système de l'Assistant pesaient 6 745 caractères, soit plus de deux mille jetons,
avant la requête et avant de réserver les 768 jetons de sortie. Aucun message ne pouvait tenir.

C'est ce qui explique rétrospectivement pourquoi **trois cycles d'ajustement de garde-fous,
de délais et de priorités de processus n'ont rien changé** : ils corrigeaient des défauts
réels — ils l'étaient tous — mais aucun n'était celui-là. Et pourquoi le test brut et
l'Assistant rendaient des verdicts opposés : ils n'envoyaient pas la même chose, et rien dans
les rapports ne le disait.

**Règle qui en découle, à appliquer avant toute autre hypothèse sur l'IA locale : vérifier
d'abord que ce qu'on envoie tient dans la fenêtre qu'on accorde.** `AssistantPromptBudget` le
calcule, `InferenceDiagnosis` rend le verdict `PROMPT_EXCEEDS_WINDOW` avant tous les autres, et
`AssistantPromptBudgetTest` fait échouer la suite si un profil cesse de pouvoir contenir les
vraies instructions du produit.

Le test brut peut désormais envoyer les instructions réelles de la production. **Deux essais
suffisent à trancher « le modèle ou le pipeline »** : même invite en « Invite nue », puis en
« Prompt d'extraction ». Deux résultats différents désignent la taille de l'envoi ; deux
résultats identiques désignent le modèle.

### Point de reprise : ce que la recette 0.38 doit trancher

**A. L'Assistant répond-il réellement avec le modèle ?** Les six messages imposés, dans l'ordre.
Le badge moteur (mode développeur) doit afficher « Gemma local » et non « Repli déterministe »
pour les quatre premiers. Si ce n'est pas le cas, le test brut en mode « Prompt de
conversation » dit immédiatement de quel côté chercher.

**B. La refonte visuelle est-elle perceptible au premier lancement ?** C'est la seule chose que
ce cycle ne peut pas vérifier : cet environnement ne rend ni ne photographie l'application.
Chaque décision a été choisie pour être vérifiable dans le code — une primitive, une échelle,
un libellé — et **aucune n'a été jugée à l'œil**. Des captures d'écran après recette
débloqueraient la passe suivante.

**C. Le cycle de vie et l'effacement.** Créer un objectif fictif, le modifier, le mettre en
pause, l'archiver, le supprimer ; vérifier qu'il ne reste nulle part. Puis
Paramètres → Gestion des données → effacer la catégorie « Objectifs et programmes ».

**D. Migrer `HealthSynchronizer` sur `SyncCore`.** Toujours non fait, et toujours délibérément.
`SyncCore` est complet et testé mais **n'a aucun consommateur** : le seul connecteur implémenté
porte déjà un mécanisme équivalent, bien testé, dans son propre vocabulaire, et le réécrire
serait un risque de régression réel pour aucun gain visible. Les connecteurs qui en
bénéficieraient demandent tous des identifiants que seul l'utilisateur peut créer. C'est
l'audit honnête du point 9, pas un report de plus.

**E. Mesures et observations : créables, toujours ni modifiables ni supprimables.** Identifié au
cycle 0.35. L'effacement par catégorie les couvre désormais en bloc ; l'édition unitaire reste
à faire.

### Gouvernance

L'autonomie de développement est pré-approuvée, et le retour de recette 0.38 l'étend
explicitement au produit : auditer, trouver les incohérences sans qu'elles soient signalées, et
prendre les décisions UX réversibles. Interrompre l'utilisateur uniquement pour les neuf cas
listés plus bas.

### Ce qu'il faut savoir avant de toucher au code

**1. Un banc de vérification local existe — servez-vous-en.** `tools/local-jvm-harness/` compile
et teste `domain-model`, `content` et `engine-core` hors Gradle en ~12 s (Maven Central est
accessible ; `dl.google.com`, `maven.google.com` et `huggingface.co` sont bloqués — donc pas de
build Android local, pas de téléchargement de modèle, et **pas de vérification de l'API de
LiteRT-LM depuis ici**).

```sh
./tools/local-jvm-harness/fetch.sh   # une fois
./tools/local-jvm-harness/build.sh && ./tools/local-jvm-harness/test.sh
python3 tools/check_compose_imports.py && python3 tools/check_sealed_when.py
python3 tools/check_workflow_refs.py && python3 tools/check_destinations.py
python3 tools/check_modal_routes.py && python3 tools/check_gradle_scripts.py
python3 tools/check_internal_exposure.py
python3 -m unittest discover -s tools -p 'test_*.py'
```

Sa limite reste absolue : **`app-ui` n'est pas compilé**. Ne jamais élargir son classpath « pour
que ça compile » : une version antérieure y avait mis kotlinx-coroutines et a laissé passer une
référence non déclarée que le build signé a rejetée.

**2. Trois contrôles statiques compensent en partie cette limite — c'est nouveau en 0.37.** La
règle permanente n°5 constatait, sans l'expliquer, qu'un import manquant traversait un gate vert
et n'était vu que par le build signé. Le phénomène n'avait rien de mystérieux : `app-ui` n'étant
pas compilé localement, **toute** erreur triviale de cette couche attendait la CI. Trois classes
sont désormais détectées en une seconde, et **chaque détecteur a été validé contre le défaut réel
de l'historique**, pas seulement sur des cas construits :

| Contrôle | Défaut réel sur lequel il a été validé |
| --- | --- |
| `tools/check_compose_imports.py` | `padding` (0.35), `rememberSaveable` (0.36), `Snapshot` importé du mauvais paquet (0.37) |
| `tools/check_sealed_when.py` | `when` non exhaustif sur `AssistantIntent` dans `AssistantScreen.kt` (0.37) |
| `tools/check_workflow_refs.py` | `default: cycle/mega-beta-90` sur `source_ref` (0.35 et 0.36, trouvé en 0.37) |
| `tools/check_destinations.py` | « settings » routé sans être déclaré, donc introuvable par la recherche (0.36) ; absence de branche `else` |
| `tools/check_modal_routes.py` | « health-connect » et « file-import » posés sur `modal` sans aucune branche : les deux actions du Centre de synchronisation n'ouvraient rien (0.37, trouvé en 0.38) |
| `tools/check_gradle_scripts.py` | `java.time.Duration` dans un `.gradle.kts`, où `java` est l'extension Gradle et masque le paquet (0.38) |
| `tools/check_internal_exposure.py` | `DataManagementScreen` public exposant un type `internal` (0.38) |

Ce cycle en a tout de même payé deux tours de CI avant de les écrire. **Les lancer avant chaque
commit touchant `app-ui`.**

**Un test qui modifie un réglage d'appareil le remet comme il l'a trouvé.** Constaté en 0.38,
après six tours de CI. `AppLockJourneyTest` activait le verrou — c'est son sujet — et laissait
la préférence `device-lock` active. Elle survit d'un test à l'autre dans une même JVM, et
`AppLockController` verrouille au moindre doute : tout ce qui tournait ensuite dans le même fork
démarrait sur « Programme Sport verrouillé » et attendait quinze secondes une barre de
navigation qui n'existait pas. `forkEvery = 40` faisait repartir une JVM neuve toutes les
quarante classes, donc seules les classes du même fork étaient touchées — et lesquelles dépendait
du nombre de classes, c'est-à-dire de ce qu'on venait d'ajouter. D'où une apparence de fragilité
aléatoire qui n'en était pas une.

**Leur angle mort, constaté en 0.38.** `check_compose_imports` ne surveille que les noms *déjà
importés quelque part* dans le projet : c'est ce qui lui permet de travailler sans classpath.
Un fichier neuf qui emploie un type qu'aucun autre n'importe est donc hors de sa portée —
`JourneySupport.kt` a coûté un tour pour `ComposeTestRule`, qui vit dans
`androidx.compose.ui.test.junit4` et non dans `androidx.compose.ui.test`. Une fois le bon import
écrit, le nom entre dans le corpus et le prochain oubli sera signalé. Conséquence pratique :
**relire à la main les imports d'un fichier `app-ui` entièrement nouveau**, le contrôle ne le
fera pas pour vous.

**3. Un gate CI vert ne prouvait pas que le code du commit compile.** Le cache de build Gradle
servait des sorties périmées. `--no-build-cache` est appliqué aux deux workflows. Lire
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md` **avant** d'interpréter un résultat CI.

**4. Diagnostiquer avant de modifier.** Méthode consignée dans
`docs/DIAGNOSTIC-RECETTE-0.33.md`, appliquée de nouveau en 0.37
(`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`) : ramener les symptômes à un petit nombre de défauts
structurels, chacun avec une cause racine **vérifiée dans le code**, avant d'écrire.

**5. Ne pas fabriquer une provenance vérifiée qui ne l'est pas.** `huggingface.co` est hors
politique d'égress : aucune empreinte de modèle n'y est vérifiable. C'est la seule raison pour
laquelle le catalogue ne compte toujours qu'un modèle installable, et cette raison est écrite en
clair dans `LocalModelCatalogue.profiles`.

**6. Toujours lancer un workflow avec une référence explicite, et vérifier laquelle il a extraite.**
La « divergence Debug/Preview » des cycles 0.35 et 0.36 n'existait pas : les deux workflows
portaient `default: cycle/mega-beta-90` sur leur entrée `source_ref`, branche restée en 0.32.0.
Un dispatch omettant l'entrée validait donc cet arbre-là, sans erreur — et le `head_sha` affiché
par l'interface est celui de la branche d'où part le dispatch, pas celui du code extrait. Les
gates « verts » des bêtas 0.35 et 0.36 n'ont jamais porté sur leur code. Les valeurs par défaut
sont retirées, `tools/check_workflow_refs.py` empêche leur retour, et `validate-cycle.yml` écrit
maintenant dans le log et dans le résumé du run le commit réellement extrait et la version
d'`app-ui`. **Lire ce résumé avant de croire un résultat.** Preuves :
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

Deux conséquences pratiques qui restent :

  · un gate vert et un build signé restent deux exécutions distinctes, et c'est le build signé
    qui produit l'APK livré : **ne jamais publier une prerelease sur la seule foi d'un gate** ;
  · `actions/checkout` refuse une **empreinte courte** (`e9551bb`) : passer les 40 caractères.
    Cette erreur a coûté deux runs à ce cycle, elle échoue en quinze secondes sans message
    explicite dans la liste des runs.

### Point de reprise : ce que la recette 0.37 doit trancher

**A. Le verdict du runtime IA — scénario 1, le plus important.** Le test brut rend désormais un
VERDICT nommé parmi les neuf hypothèses que la recette demandait de distinguer, calculé à partir
des mesures (autopsie du processus par Android incluse) et non rédigé à la main. Trois essais
suffisent : Équilibré, puis un second essai immédiat (avant la 0.37 il était condamné d'avance,
le mutex restant pris par l'appel natif du premier), puis Prudent. La réponse à « garder ou
remplacer Gemma » sort de ces trois rapports.

> **Correction d'une règle antérieure.** Le point de reprise A de la 0.36 prévoyait deux issues,
> « COMPLETED » ou « TIMEOUT/ERROR ». La recette en a produit une troisième, non anticipée : le
> processus meurt avant de conclure, donc aucune mesure n'est rendue. Ne pas reconduire cette
> dichotomie.

**B. Le rendu visuel — la seule chose que ce cycle n'a pas pu vérifier.** Le système de design
existe désormais réellement (avant la 0.37, le thème n'était qu'une palette, ce qui explique que
trois recettes aient demandé une refonte et reçu des ajustements). Mais cet environnement ne peut
ni rendre ni photographier l'application : chaque décision a été choisie pour être vérifiable
dans le code — une échelle, une primitive, un libellé — et **aucune n'a été jugée à l'œil**. Des
captures d'écran après recette débloqueraient la passe suivante, et c'est le seul moyen de le
faire.

**C. Migrer `HealthSynchronizer` sur `SyncCore`.** Non fait délibérément : composant qui
fonctionne et largement testé, le réécrire dans ce cycle aurait été un risque de régression réel
pour aucun gain visible par l'utilisateur. Le noyau est l'architecture déclarée pour la suite.

**D. Mesures et observations : créables, toujours ni modifiables ni supprimables.** Identifié au
cycle 0.35, non traité depuis — la portée de chaque cycle était déjà large.

### Gouvernance

L'autonomie de développement est pré-approuvée (voir « Gouvernance permanente », plus bas).
Interrompre l'utilisateur uniquement pour les neuf cas listés.

---

## Cycle 0.38 — pipeline de l'Assistant, cycle de vie des données, refonte visible

Retour de recette de la 0.37 : « le test brut isolé de Gemma fonctionne réellement », « le
problème prioritaire devient le pipeline », et un mandat d'autonomie produit explicite.

### Le chaînon cassé, cinq défauts

| Défaut | Correction |
| --- | --- |
| A — la fenêtre de contexte (1536 jetons) était plus petite que les seules instructions système (plus de 2 000 jetons) | `AssistantPromptBudget` ; profils redimensionnés 2560/3072/6144 ; un test porte sur les vraies valeurs |
| B — le service accordait le budget du tour DEUX fois (chargement puis génération), le client une seule | échéance unique partagée entre les deux étapes |
| C — `decodeFromString` sur la sortie brute : une clôture Markdown coûtait le tour | `AssistantPlanEnvelope` retrouve l'objet ; la validation du contenu est inchangée |
| D — salutation et suivi court-circuitaient le modèle | ils deviennent le filet de sécurité, employés quand le modèle n'aboutit pas |
| E — aucune voie conversationnelle : deux mille jetons d'outils pour répondre « Paris » | deux modes (`AssistantPromptMode`), routage pur et testé |

**Ce qu'il faut retenir pour la suite.** Les défauts corrigés en 0.35, 0.36 et 0.37 étaient
tous réels. Aucun n'était celui-là. Quand un symptôme résiste à trois cycles de corrections
justes, l'hypothèse à tester n'est pas une quatrième correction du même genre : c'est que la
mesure qui disculpe un composant ne porte pas sur la même chose que celle qui l'accuse. Ici, le
test brut envoyait dix jetons et l'Assistant deux mille ; les deux rapports se ressemblaient.

### Cycle de vie et gestion des données

Une feuille d'actions commune (`EntityLifecycle`) porte modifier, mettre en pause, archiver et
supprimer, pour un objectif comme pour un programme. Les deux écrans jumeaux qui listent les
objectifs l'appellent tous les deux — après qu'une correction eut été appliquée à l'un et
oubliée sur l'autre au cycle précédent.

`Repository.deleteGoal` et `deleteGoalProgram` nettoient les références dans la même
transaction. Le calcul est pur (`GoalLifecycle`) et testé sur chaque détenteur de référence :
le `goalOrder` du programme, les objectifs suivis du coach, le `programId` des enfants.

`Paramètres → Gestion des données` (`DataManagementScreen`, `DataInventory`) : ce qui est
stocké, le compte par catégorie, l'effacement par catégorie et la remise à zéro. Les réglages
ne sont dans aucune catégorie effaçable, et un `kind` ajouté puis oublié est détecté par un
test plutôt qu'effacé en silence.

### Refonte visuelle

`Panel` était une `Card` grise appelée près de cent cinquante fois. Elle est plate par défaut ;
`elevated` reste disponible pour ce qui mérite une surface, et une page n'en compte qu'une.
`SportIcons` remplace les glyphes typographiques par vingt-deux vecteurs dessinés. La bande
portant le nom de l'application disparaît. La palette descend au quasi-noir en sombre et au
papier franc en clair.

**Aucune de ces décisions n'a été jugée à l'œil** : cet environnement ne rend pas
l'application. Chacune est vérifiable dans le code, et c'est la recette qui dira si l'effet est
celui qui était demandé.

### Ce que l'audit a trouvé de lui-même

- Le routage des destinations n'avait pas de branche `else` : un identifiant inconnu fermait
  tout et n'ouvrait rien, sans un mot. Et deux listes décrivaient les mêmes écrans sans que rien
  ne vérifie qu'elles s'accordent — `AppDestinations` + `tools/check_destinations.py`.
- Une déclaration publique exposant un type `internal` — `tools/check_internal_exposure.py`.
- La relation RPE ≈ 10 − RIR existait, écrite une fois et sans nom : ailleurs, une série
  renseignée en RIR seul ne comptait pour rien dans la référence de travail.
- `NavigationRoutesTest` : le seul test qui touchait la feuille « Plus » vérifiait que les
  entrées existent, jamais ce qu'elles ouvrent.
- Le Centre de synchronisation, livré en 0.37, ne menait nulle part : ses deux boutons posaient
  une valeur de `modal` qu'aucune branche ne traitait, donc refermaient l'écran sans rien
  ouvrir. Un `when` sans `else` n'échoue pas — il ne fait rien. C'est la troisième occurrence
  en trois cycles d'un routage par chaîne qui avale silencieusement une valeur ;
  `tools/check_modal_routes.py` ferme cette famille-là.
- Le même écran affichait « Synchronisation terminée avec succès » sans que rien n'ait été lu,
  et l'oubliait à sa fermeture. `SyncRun` consigne ce qui s'est réellement produit, et une
  simple vérification ne peut structurellement plus produire « terminée ».

### Ce qui n'a pas été fait, et pourquoi

`SyncCore` reste sans consommateur. C'est l'audit honnête du point 9 : le seul connecteur
implémenté (Health Connect) porte déjà un mécanisme équivalent et bien testé dans son propre
vocabulaire, le réécrire serait un risque de régression pour aucun gain visible, et tous les
connecteurs qui bénéficieraient du noyau demandent des identifiants que seul l'utilisateur peut
créer. Le catalogue de modèles ne gagne toujours aucune seconde entrée installable, pour la
raison écrite en clair dans `LocalModelCatalogue.profiles`.

Ce que la synchronisation a gagné de concret, en revanche, ne demandait aucun identifiant : ses
deux actions ouvrent enfin un écran, et son compte rendu dit ce qui s'est réellement produit au
lieu d'annoncer un succès. `SyncRun` est volontairement écrit dans le vocabulaire de
`ConnectorRegistry`, pour qu'un deuxième connecteur n'ait pas à en inventer un troisième. Un
connecteur qui apporte réellement des données — un import de fichier, par exemple — peut
consigner son propre `SyncRun` sans rien changer d'autre ; c'est le point d'entrée naturel du
prochain cycle sur ce sujet.

## Cycle 0.37 — refonte

Retour de recette Galaxy sur la 0.36 : « La 0.36 ne constitue toujours pas le saut qualitatif
attendu. Je ne veux plus d'une succession de petites retouches. » Avec autorisation explicite de
revoir l'organisation, la navigation, le système de design et l'architecture IA.

### P0 — l'IA locale

Le test brut ajouté en 0.36 échouait lui aussi, parfois avant les 90 s accordées, avec « le
processus d'inférence local s'est arrêté ». Cette formulation n'existe qu'à un endroit du code :
`RemoteInferenceClient.onServiceDisconnected`. Ce n'est donc **ni un délai dépassé ni une erreur
du modèle**, mais la mort du processus `:inference` : le modèle n'a jamais eu l'occasion de
répondre, et l'accuser aurait été une conclusion non étayée.

Six défauts structurels, cause racine vérifiée dans le code pour chacun
(`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`) :

| Défaut | Correction |
| --- | --- |
| A — processus lié par `BIND_AUTO_CREATE` seul, donc classé simple service alors qu'il porte la plus grosse empreinte de l'appareil | `BIND_IMPORTANT` |
| B — le délai ne pouvait pas expirer : `sendMessage` est un appel JNI bloquant, l'annulation est coopérative, donc le mutex restait pris et **toute tentative suivante était condamnée quel que soit le modèle** | exécuteur natif dédié ; budget appliqué à l'attente du résultat ; thread enlisé abandonné, pas attendu |
| C — `cacheDir = ":nocache"` : préparation complète du graphe de 3,66 Go à chaque démarrage à froid | répertoire de cache réel sous `codeCacheDir`, présence et taille mesurées |
| D — aucune autopsie du processus mort | `getHistoricalProcessExitReasons` : motif exact, PSS et RSS à la mort, importance |
| E — `LogSeverity.INFINITY` réduisait au silence toute trace native | sévérité adaptée au contexte, extrait de journal joint au rapport |
| F — une mort du processus ne produisait aucune mesure | rapport complet portant l'autopsie |

Au-dessus : `InferenceDiagnosis.classify`, fonction pure (19 tests), rend un verdict parmi les
neuf hypothèses listées par la recette. `InferenceBudget` (trois profils persistés) rend
mesurable la distinction « ce modèle est trop gros » / « nos budgets le rendent trop gros ».
`LocalModelBenchmark` agrège les essais sur les dix critères demandés — stabilité en décompte de
morts du processus, vitesse en médiane des seules réussites.

**Ce qui n'a pas pu être fait, et pourquoi** : aucune seconde entrée installable au catalogue.
`huggingface.co` et le dépôt Maven de Google sont hors politique d'égress, donc aucun dépôt,
révision ou SHA-256 n'y est vérifiable. Publier une empreinte non vérifiée pour un fichier de
3,6 Go que l'application mappe ensuite serait la provenance fabriquée que `DECISIONS.md`
interdit. Le candidat figure au comparatif comme non installable, blocage écrit en clair.

### Rôle du LLM face au moteur

La phrase donnée en exemple par la recette produisait **un seul** signalement sur deux. Une
contrainte à moitié entendue est pire qu'aucune : le moteur aurait adapté autour de la hanche
tout en programmant l'épaule. `PainPhrases` lit l'énumération entière ; `AdaptedSessionRequest`
porte la demande d'adaptation ; le prompt système énonce la répartition des rôles.

### Système de design

Le thème s'écrivait `MaterialTheme(colorScheme = colors)` — une palette et rien d'autre.
Typographie, formes et densité restaient les valeurs par défaut de Material 3 : voilà pourquoi
trois recettes ont demandé une refonte et reçu des ajustements, et pourquoi le seul geste
disponible était de retoucher les écrans un par un. `DesignSystem.kt` décide l'ensemble en un
endroit, avec des primitives réutilisables (`Metric`, `Overline`, `SectionHeader`, `ListRow`,
`EmptyState`, `GroupDivider`).

### Programmes, synchronisation, diagnostics, Release

Voir `CHANGELOG.md`, section « Cycle 0.37 », et le tableau point par point de `KNOWN_ISSUES.md`.

### Validation

**Banc local** : 510 tests moteur verts (437 à la clôture de la 0.36). **Outillage** : 50 tests
Python (36). Deux tours de gate CI ont rejeté des erreurs réelles de compilation dans `app-ui`
avant que les contrôles statiques correspondants ne soient écrits.

---

---

## Cycle CLOS — 0.36.0/code46, retour de recette Galaxy sur la 0.35

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** Les deux points bloquants du
retour de recette Galaxy sur la 0.35 (valeur réelle de l'IA locale, niveau d'UX) restaient
ouverts : « comment tu vas ? » et une question de douleur produisaient toujours `Repli
déterministe · délai dépassé`, et Paramètres/Plus restaient fonctionnels sans être la refonte
haut de gamme demandée. Traité comme un lot unique.

### Ce que ce cycle corrige, par point du retour de recette

1. **Cesser de diagnostiquer Gemma par l'intermédiaire de l'Assistant (point 1).** Nouveau smoke
   test d'inférence brute (`RawInferenceMetrics`/`RawInferenceReport` en engine-core,
   `NativeInferenceEngine.rawInfer` côté runtime), atteignable depuis Paramètres → Assistant et
   IA → « Test brut du modèle ». Invite → moteur natif directement : aucun `AssistantIntake`,
   aucun `FollowUpQueries`, aucune écriture de journal, et ni le garde mémoire ni le garde
   thermique de `interpret()` ne s'appliquent — ce sont eux-mêmes une part du pipeline que ce
   test existe à auditer. Budget de 90 s (contre 28 s en production) pour distinguer un modèle
   lent d'un modèle réellement bloqué. Mesure et affiche : modèle chargé, moteur déjà chaud ou
   non, durée de chargement, durée de génération, durée totale, motif exact de terminaison
   (COMPLETED/TIMEOUT/ERROR/MODEL_NOT_INSTALLED/MODEL_FILE_ALTERED), réponse brute complète,
   caractères et jetons estimés (≈4 caractères/jeton, explicitement une approximation),
   jetons/seconde estimés, benchmark natif de litertlm-android si la bibliothèque l'expose
   (accédé par réflexion — voir `DECISIONS.md` pour pourquoi), état thermique, RAM système et RAM
   du processus d'inférence (PSS) avant/après/pic. **Ce test ne recommande rien lui-même** : il
   produit le résultat factuel qui doit trancher entre « corriger le pipeline » et « arrêter de
   maintenir Gemma coûte que coûte », comme demandé explicitement — la décision elle-même attend
   toujours un run sur un appareil réel (voir « Point de reprise » plus haut).
2. **Diagnostic moteur : le défaut change, pas le mécanisme (point 2, suite).** Le cycle 0.35
   avait déjà replié le badge moteur derrière `Settings.assistantDiagnosticsVisible`, mais avec un
   défaut à `true` : sur Galaxy, le badge restait donc visible par défaut, exactement ce que la
   recette venait de signaler une deuxième fois comme faisant partie de « l'expérience utilisateur
   normale ». Le défaut passe à `false` ; la bascule, le repli dans « Détail » et la persistance
   du choix sont inchangés.
3. **La feuille « Plus » n'est plus neuf destinations à poids visuel identique.** Restructurée en
   Paramètres isolé au-dessus d'un séparateur, puis trois groupes étiquetés (Entraînement, Corps
   et suivi, Système). Mêmes neuf destinations, mêmes `testTag`, un tap partout comme avant.
4. **Moins d'actions visibles simultanément par objectif.** Les six actions par carte objectif de
   « Tous mes objectifs » (feuille de route, historique, analyser, modifier, pause/réactiver,
   supprimer) — jusqu'à vingt fois répétées sur la liste complète — se réduisent à un bouton
   principal et un lien « Autres actions : nom » qui déplie les cinq autres. Même geste de
   divulgation progressive que « Détail » (Assistant, 0.33) et « Pourquoi cette séance ? »
   (Coach) : réutilisation d'un motif déjà validé, pas une nouvelle convention.
5. **Limite honnête, inchangée depuis la 0.35.** Cet environnement de développement ne peut
   toujours ni rendre ni photographier l'application. Le système de design cohérent demandé avant
   toute passe visuelle (typographie à plusieurs échelles, densité par écran, animations, refonte
   des cartes) reste un chantier ouvert, pas traité par ce cycle — voir « Point de reprise ».

### Validation

**Banc local** : 437 tests verts (433 à la clôture de la 0.35), dont 4 nouveaux ciblés sur
l'estimation de jetons et le formatage du rapport du smoke test (`RawInferenceMetricsTest.kt`,
engine-core — la partie testable sans SDK Android).

**Gate CI** : [run 35527083579](https://github.com/paulhug/programme-sport/actions/runs/35527083579)
sur `ad93875b1e42a9127d0397128a7725ce8cedbcbb`, **vert** en 14 min 52 s. Un run précédent sur un
commit intermédiaire (`165831a`) avait échoué sur un seul test parmi 362
(`RunningProgramsJourneyTest`, fichier non touché par ce cycle, `ComposeTimeoutException` — flake
reconfirmé par un re-run réussi sur du code identique) : voir
`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

**Tests Robolectric ajoutés** (`RecetteGalaxyRegressionTest.kt`) : le smoke test brut est
atteignable depuis Paramètres avec ses trois invites de recette ; le badge de diagnostic est
masqué par défaut. Quatre parcours existants (`CoachJourneyTest`, `RunningGoalsJourneyTest`,
`GoalLifecycleJourneyTest`, `CoachCycleJourneyTest`) mis à jour pour déplier « Autres actions »
avant de cliquer une action désormais repliée.

### Bêta 0.36.0/code46

**[Release v0.36.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.36.0-beta)**, prerelease publiée automatiquement par [build-preview.yml run 27](https://github.com/paulhug/programme-sport/actions/runs/35527084424).

- **Commit source construit** : `ad93875b1e42a9127d0397128a7725ce8cedbcbb`, vérifié à la fois par le `head_sha` du run, par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`) et par le `target_commitish` de la Release elle-même — les trois concordent.
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) : `34acbd016aa23ab9e141b4d606e82914065483da5a3beb90d3c266aa7010a4d0` — distincte de la 0.35.0/code45 (`493f391c…4d8be1601`) et de toutes les bêtas précédentes.
- **Certificat de signature** : empreinte historique attendue `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `46`/`0.36.0`, vérifiés dans le manifeste extrait de l'APK **signé**.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.

**Deux essais précédents sur ce même cycle ont échoué et ont été corrigés avant publication** :
1. Le premier build signé ([run 35526766395](https://github.com/paulhug/programme-sport/actions/runs/35526766395), commit `4645f38`) a rejeté `RawModelSmokeTestScreen.kt` — `Unresolved reference 'rememberSaveable'`, un import manquant réel (`androidx.compose.runtime.saveable.rememberSaveable`) — alors que le gate `validate-cycle.yml` sur ce même commit avait réussi, y compris la compilation de ce même fichier côté Debug. **Deuxième occurrence indépendante de la divergence Debug/Preview déjà documentée en 0.35** (fichier et symbole différents à chaque fois) : voir `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`, désormais expliquée : ce gate-là validait `cycle/mega-beta-90` (0.32.0), pas `4645f38`. Voir la règle permanente n°6.
2. Un gate intermédiaire (commit `165831a`) a échoué sur un flake `ComposeTimeoutException` sans rapport avec le code de ce cycle — voir « Validation » plus haut.

Corrigé (commit `ad93875`), reconfirmé vert sur les deux workflows indépendamment avant de publier.

**Aucune migration destructive** : aucun nouveau champ persistant sauf la nouvelle valeur par
défaut de `Settings.assistantDiagnosticsVisible` (champ déjà existant depuis la 0.35, seul son
défaut change) ; aucun changement de schéma Room (version 18 inchangée). Installation par-dessus
la 0.35.0 attendue sans perte.

---

## Cycle CLOS — 0.35.0/code45, retour de recette Galaxy sur la 0.34.0

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** Lot cohérent UX + gestion des
données + stratégie IA, en réponse explicite au retour de recette physique sur la 0.34.0. Traité
comme un lot unique, pas comme une série de correctifs indépendants — même méthode que le cycle
0.34.

### Ce que ce cycle corrige, par point du retour de recette

1. **Audit du moteur IA local (point A du retour).** Gemma continue de produire
   `ENGINE_PROCESS_LOST` puis `TIMEOUT` sans réponse exploitable sur Galaxy. Cause profonde toujours
   non établie — aucun accès à l'appareil pour l'instrumenter. Décision retenue : ne pas chercher à
   le maintenir coûte que coûte. `Settings.localAssistantEnabled` (nouveau réglage, Paramètres →
   Assistant et IA) fait de l'IA locale un choix explicite plutôt qu'un mode qui échoue en silence ;
   désactivée, aucune tentative de démarrage n'a lieu (`AssistantSession.interpretAssistant`, nouveau
   garde avant le chemin modèle) et le moteur déterministe répond seul.
2. **Suivi conversationnel sans le modèle (point C).** « Si actuellement je suis à 6 min/km,
   combien de temps me faudrait-il pour atteindre cet objectif ? », posée juste après la création
   d'un objectif, n'était pas comprise : `AssistantIntake.parse` est sans état. Nouveau module
   `FollowUpQueries` (engine-core) : résout « cet objectif » depuis l'état réel — l'objectif de
   course actif le plus récemment modifié dans `state.goals` — plutôt qu'en relisant le texte des
   tours précédents, et répond par un calcul arithmétique (temps à l'allure indiquée comparé à
   l'allure cible), jamais une prévision d'entraînement qui inventerait une probabilité.
3. **Contradiction d'état à la confirmation.** Après confirmation, le fil continuait d'afficher
   « Rien n'est enregistré tant que vous n'avez pas confirmé » alors que le détail, actualisé
   séparément, disait déjà « Déclarations confirmées et enregistrées ». `AssistantReplyComposer
   .confirmed()` remplace uniquement cette clause finale devenue fausse ; ce qui a été compris reste
   affiché, y compris à la relecture d'une conversation (le correctif touche `AssistantTurn.answer`
   lui-même, pas seulement le receipt, donc le tour persisté est correct, pas seulement l'état en
   mémoire pendant la confirmation).
4. **Un véritable espace Paramètres (point D).** `SettingsScreen.kt`, atteignable depuis « Plus » en
   un tap (nouvelle tuile en tête de liste), six sections extensibles : Apparence (thème appliqué
   directement sur la page, libellé « Système » au lieu de « Suivre l'appareil »), Assistant et IA,
   Intégrations et synchronisation, Gestion des données, Diagnostics bêta, Informations. L'ancien
   `SettingsForm` reste accessible comme « Préférences avancées » ; `ProfileScreen` n'a pas été
   modifié — rien n'est supprimé, uniquement réorganisé.
5. **Cycle de vie complet des objectifs et programmes (point E).** Modification/pause/archive
   existaient déjà (statuts `GoalStatus`/`GoalProgramStatus`) ; seule la suppression de programme
   manquait. Ajoutée sur le même modèle que la suppression d'objectif déjà en place
   (`Repository.delete("goal_program", id)`, tombstone générique, confirmation avant destruction) :
   les objectifs enfants sont conservés et redeviennent indépendants
   (`GoalPrograms.trainingGoals` traitait déjà un `programId` orphelin ainsi — vérifié par test, pas
   seulement supposé). Audit des autres objets créés par l'utilisateur : les signalements de douleur
   n'avaient aucune suppression, seulement une modification — corrigé de la même façon
   (`Repository.delete("pain", id)`). Les mesures/observations restent un point ouvert (voir
   « Point de reprise » plus haut).
6. **Réinitialisation des données de test (point F).** `vm.reset()` n'a pas changé de comportement
   ni de protection ; il est désormais atteignable depuis Paramètres → Gestion des données plutôt
   qu'enfoui dans Profil. La suppression individuelle d'un objectif/programme de test (point 5)
   couvre le cas d'usage principal sans avoir à tout effacer.
7. **Apparence, libellé et accès (point G).** « Suivre l'appareil » renommé « Système » (dans le
   nouveau réglage direct et dans les Préférences avancées) ; accessible en un tap depuis Paramètres
   plutôt qu'au bout du chemin du point D.
8. **Diagnostic moteur rendu secondaire/activable.** Demande explicite : les informations
   techniques comme « Repli déterministe · moteur interrompu » sont utiles pendant la bêta mais ne
   doivent pas rester l'élément principal de l'expérience. `Settings.assistantDiagnosticsVisible`
   contrôle si le badge s'affiche sous chaque réponse ou se replie dans « Détail » —
   jamais perdu, seulement moins central une fois le choix de moteur stabilisé.
9. **Passage UX/UI, par les primitives partagées (point H, partiel).** Même méthode que la refonte
   de navigation 0.34.0 : `Tokens.Spacing` (nouveau, `DesignTokens.kt`) change `Panel` et `Page` —
   utilisées par la quasi-totalité des écrans — en un seul endroit (coins 16→20dp, marges 14→16dp,
   espacement interne 8→10dp, espacement entre sections 12→16dp) plutôt que de retoucher des écrans
   un par un. `SettingsScreen` a été délibérément allégé de son propre texte explicatif redondant.
   **Limite honnête** : aucune vérification visuelle réelle n'a eu lieu, cet environnement de
   développement n'ayant aucun moyen de rendre ou photographier l'application. Une passe plus
   profonde (typographie, densité par écran, divulgation progressive) reste à faire avec un moyen de
   voir le résultat.

### Validation

**Banc local** : 433 tests verts (425 à la clôture de la 0.34.0), dont 8 nouveaux tests ciblés sur
les cas exacts du retour de recette (contradiction de confirmation persistée, suivi conversationnel
avec allure actuelle et cible, IA locale désactivée qui n'appelle jamais le modèle — vérifié par un
faux moteur qui échoue si on l'appelle).

**Gate CI** : [run 35518710698](https://github.com/paulhug/programme-sport/actions/runs/35518710698) sur `993c2d16e6bb9792b2fc6e6acc919d8311b6eeb1`, **vert** en 14 min 30 s (compilation, lint, l'ensemble de la suite de tests applicatifs y compris les huit tests ajoutés ce cycle, audit de l'historique, tests Python, audits OSV). Un run précédent sur un commit intermédiaire (`840e561`) a été annulé après plus de 50 minutes sans progression observable — anomalie d'exécution, pas un échec réel : le run relancé sur le même code a réussi en un temps normal.

**Tests Robolectric ajoutés** (`RecetteGalaxyRegressionTest.kt`) : écran Paramètres atteignable
depuis « Plus » avec bascule IA locale persistée ; suppression de programme conservant ses
objectifs comme indépendants ; suppression de signalement de douleur retirant l'entrée de
l'instantané courant.

### Bêta 0.35.0/code45

**[Release v0.35.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.35.0-beta)**, prerelease publiée automatiquement par [build-preview.yml run 25](https://github.com/paulhug/programme-sport/actions/runs/35520739531).

- **Commit source construit** : `14c7da6fc038bebbc2e45e19a4e8949b4c644c22`, vérifié à la fois par le `head_sha` du run et par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`) — les deux concordent, et correspondent au HEAD exact de la branche au moment du build.
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) : `493f391c9d792f40cd8d875d3ba8c780cd641a8fdfa2300a95d880d4d8be1601` — distincte de la 0.34.0/code44 (`83da5f6a…4801a22`) et de toutes les bêtas précédentes.
- **Certificat de signature** : empreinte historique attendue `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `45`/`0.35.0`, vérifiés dans le manifeste extrait de l'APK **signé**.
- **Audit sécurité statique de l'APK** : 22/22 contrôles réussis. Contrôle d'absence de contenu sensible dans l'archive : passé.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.

**Un essai précédent sur ce même cycle a échoué et a été corrigé avant publication** : le premier build ([run 24](https://github.com/paulhug/programme-sport/actions/runs/35519543036), commit `993c2d1`) a rejeté `SettingsScreen.kt` — `Unresolved reference 'padding'`, un import manquant réel — alors que le gate `validate-cycle.yml` sur ce même commit avait réussi, y compris la compilation de ce même fichier côté Debug. Corrigé (commit `14c7da6`), reconfirmé vert sur les deux workflows indépendamment avant de publier. Cause de cette « divergence Debug/Preview » établie depuis : le gate validait une autre branche (`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`, règle permanente n°6).

**Aucune migration destructive** : `Settings` gagne deux champs (`localAssistantEnabled`,
`assistantDiagnosticsVisible`) à valeurs par défaut ; le journal reste du JSON générique par type
`kind`, aucun changement de schéma Room (version 18 inchangée). Installation par-dessus la 0.34.0
attendue sans perte.

---

## Cycle CLOS — stabilisation 0.34.0/code44 après le retour de recette Galaxy sur la 0.33.0

**Branche de travail : `claude/programme-sport-handoff-jjr9go`.** `main` et `cycle/mega-beta-90`
n'ont toujours pas reçu ce travail ; GitHub reste la source de vérité.

La méga-bêta 0.33.0 a échoué sa recette physique. Dix points ont été signalés. Ce cycle les traite
comme **un lot unique de stabilisation**, pas comme une série de correctifs d'interface.

### Méthode : diagnostiquer avant de modifier

Les dix points ont d'abord été ramenés à **six défauts structurels**, chacun avec une cause racine
vérifiée dans le code — `docs/DIAGNOSTIC-RECETTE-0.33.md`. Deux constats ont changé le plan :

- Les points **5 et 6** n'étaient pas deux bugs mais **un seul chaînon manquant** : aucun outil
  conversationnel ne pouvait porter « distance + chrono », et tout objectif créé par l'Assistant
  était forcé à `metric = "custom_progress"`, donc invisible pour le moteur de feuille de route.
  Le « Course prévue » observé venait du modèle, qui avait bien tourné et avait choisi le seul
  outil disponible pour une course future : **le défaut était dans le contrat, pas dans le modèle.**
- Les points **3, 7, 8 et 10** tenaient à des **primitives partagées** (un `Row` sans stratégie de
  débordement, un `FormDialog` figé à 93 % de hauteur, un bouton désactivé sans raison rattachée),
  pas aux écrans où ils ont été constatés.

### Un banc de vérification local, qui change la méthode de travail

`tools/local-jvm-harness/` compile et exécute les suites de `domain-model`, `content` et
`engine-core` **hors Gradle**, en ~12 s. Maven Central est accessible depuis l'environnement de
développement, même si `dl.google.com` et `downloads.gradle.org` restent bloqués par la politique
d'égress. Toute la couche moteur se vérifie donc avant commit — au lieu de coûter un run CI par
hypothèse, ce qui avait mené à treize runs rouges consécutifs sur le cycle précédent.

**Limite à ne jamais présenter autrement : `app-ui` n'est pas couvert.** Compose et Robolectric
exigent le SDK Android ; le gate CI reste la seule validation de cette couche.

### Ce que ce cycle corrige, par défaut structurel

1. **Diagnostic du moteur (point 1)** — sept conditions distinctes produisaient le même message
   opaque parce qu'un `catch` unique jetait la cause. Chaque échange porte désormais un rapport
   persistant (moteur, modèle, raison du repli, latence), affiché en badge : « Gemma local · 4,2 s »
   ou « Repli déterministe · mémoire insuffisante ». **C'est ce badge qui tranchera la recette.**
2. **Politique mémoire (point 1b)** — le garde exigeait 4 002 Mio disponibles en comparant
   l'allocation attendue à la **taille du fichier** de poids, que LiteRT-LM mappe au lieu de
   l'allouer. Sur un Galaxy sain la condition n'était quasiment jamais remplie : c'est la cause la
   plus probable du repli systématique constaté. Remplacée par une fonction pure testée
   (`InferenceMemoryPolicy`) fondée sur le working set réel et `MemoryInfo.threshold`.
3. **Objectif de course de bout en bout (points 5 et 6)** — intent canonique, outil
   `create_running_goal`, règle déterministe générique, construction unique de la métrique, allure
   affichée dans la revue avant confirmation, feuille de route ouverte après confirmation.
4. **Réponse contre reçu (point 4)** — la réponse en langage naturel est affichée et persistée ; le
   compte rendu technique passe sous un « Détail » replié ; la salutation n'est plus émise deux fois.
5. **Insets IME (point 2)** — `targetSdk 37` impose l'edge-to-edge, `adjustResize` n'a plus d'effet
   et `imePadding()` n'existait nulle part. Barre de saisie et fil suivent désormais le clavier.
6. **Primitives partagées (points 3, 7, 8, 10)** — navigation ramenée à cinq destinations avec un
   « Plus » explicite, menu de débordement dans l'Assistant, modales à la taille de leur contenu,
   règle « aucun bouton essentiel grisé sans raison affichée à côté de lui ».

**Apparence (point 9)** : le sélecteur Système/Clair/Sombre existait et persistait ; le thème de
plateforme était figé en clair (aucun `values-night`, `windowLightStatusBar` en dur). Thème nuit
ajouté, fond de fenêtre et icônes de barres système pilotés par le mode réellement choisi.

### Incident CI résolu — cause racine trouvée

Treize gates consécutifs échouaient sur `ComposeTimeoutException`. **Cause réelle : trois
`performClick()` sans `performScrollTo()`** sur une tuile de l'écran Aujourd'hui. Hors champ, le
clic tombe à côté de sa cible : rien ne se passe, aucune erreur n'est levée, l'écran de départ
reste affiché — exactement le symptôme documenté. Cela explique aussi l'apparition du motif à
`cad5c80`, commit qui allongeait précisément l'écran Aujourd'hui. Les trois hypothèses précédentes
(tas JVM, `forkEvery`, synchronisation) cherchaient une cause d'infrastructure là où le défaut
était dans l'instrumentation de test. Détail : `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

### Validation

**Gate CI entièrement vert — le premier après treize échecs** :
[run 35507425921](https://github.com/paulhug/programme-sport/actions/runs/35507425921), commit
`096e374`. `BUILD SUCCESSFUL`, 152/152 tâches actionnables, `:app-ui:testDebugUnitTest` réussi,
assemblage Debug, Lint Debug 0 erreur, audit d'historique 0 signalement, 26 tests Python, audits
OSV runtime (127) et outillage (134) sans avis. Côté banc local : **425 tests moteur verts**
(389 avant ce cycle).

**Deux causes distinctes ont été trouvées, pas une.** La seconde est la plus grave : le cache de
build Gradle servait des classes compilées périmées, si bien que le gate n'exécutait pas
nécessairement le code du commit testé. Preuve directe : un run a échoué en citant une ligne et un
délai qui n'existaient plus dans le commit testé. Cela rendait tous les résultats antérieurs
douteux **dans les deux sens** — c'est d'ailleurs ce qui avait laissé passer, sur deux gates verts,
une référence à `kotlinx.coroutines` non déclarée par `engine-core` que le build signé a rejetée.
`--no-build-cache` est désormais appliqué aux deux workflows, comme le faisait déjà la procédure
locale documentée dans `README.md`.

Gate final : [run 35512062463](https://github.com/paulhug/programme-sport/actions/runs/35512062463)
sur `8dbd33b`, **premier exécuté avec le cache désactivé — vert**. La clôture formelle de
l'incident demande encore plusieurs runs verts consécutifs dans ces conditions.

### Bêta 0.34.0/code44 publiée

**[Release v0.34.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.34.0-beta)**,
prerelease publiée automatiquement par
[build-preview.yml run 23](https://github.com/paulhug/programme-sport/actions/runs/35511525666).

- **Commit source construit** : `16560b56d223c8695751bf51259c22fbae268773`, vérifié par le
  `head_sha` du run et par `git rev-parse HEAD` exécuté dans le job (`source-sha.txt`).
- **SHA-256 de l'APK publié** (identique pour les trois noms de fichier) :
  `83da5f6a7adee9e101a2675c7004e379911c4f1a32e1ba974feab713b4801a22` — distincte des bêtas
  0.33.0 (`a4dd979b…`) et 0.32.0 (`7ee347a3…`). 90 857 855 octets.
- **Certificat de signature** : empreinte historique attendue
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` vérifiée. Aucun changement
  de clé.
- **applicationId / version** : `com.programmesport.adaptive.preview`, `44`/`0.34.0`, vérifiés
  dans le manifeste extrait de l'APK **signé**, pas seulement dans les sources.
- **Audit sécurité statique de l'APK** et contrôle d'absence de contenu sensible : passés.
- **Aucun second APK reconstruit** : le binaire publié est exactement celui vérifié par ce run.
- Ce build est le premier produit **avec `--no-build-cache`**, donc sans risque qu'une sortie de
  tâche périmée soit servie à la place du code du commit.

Une première tentative de publication (run 22, commit `b755a11`) avait échoué sur
`HTTP 403: Resource not accessible by integration` à la seule étape de publication, alors que le
build et tous ses contrôles avaient réussi. La tentative suivante, inchangée sur ce point, a
publié sans erreur : l'échec était transitoire, pas un réglage de permissions à corriger.

### Statut### Statut

- **Version** : 0.34.0/code44 (`versionCode` 43→44), même certificat Preview, même `applicationId`.
- **Aucune migration destructive** : les nouveaux champs d'`AssistantTurn` ont des valeurs par
  défaut, schéma Room 18 inchangé. Installation par-dessus la 0.33.0 attendue sans perte.
- **`release_go=false`** : rien n'est déclaré résolu tant que la recette physique n'a pas eu lieu.
  Suivre `docs/RECETTE-MEGA-BETA.md` (5 scénarios, calqués sur les dix points signalés).

## Retour de recette physique 0.34.0 — constats et état vérifié dans le code

> **Traité dans le cycle 0.35** (voir plus haut, « Cycle CLOS — 0.35.0/code45 ») — dans le code
> et par le banc local/gate CI, **pas encore confirmé sur Galaxy physique**. Section conservée
> intacte pour la traçabilité des constats d'origine.

Constats rapportés après essai sur Galaxy de la bêta 0.34.0/code44. Pour chacun : ce qui a été
observé, puis **ce que dit le code**, vérifié dans cette session. `release_go` reste `false`.

### 1. Gemma : « moteur interrompu » puis « délai dépassé »

**Observé** : le badge de diagnostic affiche successivement « Repli déterministe · moteur
interrompu », puis « Repli déterministe · délai dépassé ».

**Ce que cela établit** — et c'est la première fois qu'on peut le dire :
- **Le diagnostic ajouté en 0.34.0 fonctionne.** On ne lit plus « modèle local indisponible ou
  différé » : on lit la cause réelle, et elle change d'un essai à l'autre.
- **Le garde mémoire n'est plus le blocage.** Ni « mémoire insuffisante » ni « modèle non
  installé » n'apparaissent : la recalibration de `InferenceMemoryPolicy` a bien levé le verrou
  qui empêchait Gemma d'être tenté. C'était la cause du repli systématique en 0.33.0.
- **La containment tient.** L'application ne se ferme pas, conformément à l'isolation du
  processus `:inference` livrée en 0.33.0.

**Ce que cela ne résout pas — le vrai sujet du prochain cycle** : le moteur est maintenant
*tenté* mais n'aboutit pas.
- `ENGINE_PROCESS_LOST` (« moteur interrompu ») est émis par `RemoteInferenceClient` sur
  `onServiceDisconnected`/`onBindingDied` : le processus `:inference` **est mort** pendant le
  travail — arrêt par le low-memory killer du système, ou échec natif de LiteRT-LM.
- `TIMEOUT` (« délai dépassé ») vient du `withTimeout(28_000)` de `LocalAssistantRuntime` :
  l'inférence n'a pas rendu de réponse en 28 s.

Pistes, par ordre de coût : instrumenter la mémoire réellement consommée par le processus
`:inference` (`Debug.MemoryInfo` côté service, journalisé dans le rapport de moteur) pour savoir
si la mort vient de la pression mémoire ou du natif ; réduire encore `maxNumTokens` /
`maxOutputToken` et mesurer l'effet sur la latence ; envisager un backend GPU/NNAPI plutôt que
`Backend.CPU()` ; relever le timeout seulement une fois la cause de la mort connue — un timeout
plus long sur un moteur qui meurt ne fait que retarder le repli.

### 2. L'objectif de course est correctement compris — point 5 confirmé sur appareil

**Observé** : « 23 km en 1 h 45 » est compris, avec l'allure **4:34/km**, par le moteur
déterministe. C'est la confirmation sur appareil du chaînon rétabli en 0.34.0
(`RunningGoalPhrases` → `AssistantIntent.RunningGoal` → `RunningGoals.timedGoal`). Le fait que
cela marche **sans** Gemma est le comportement voulu : la règle déterministe n'est pas un
pis-aller, c'est le socle hors-ligne.

### 3. La question conversationnelle de suivi n'est pas comprise

**Observé** : après la création de l'objectif, la question de suivi sur le passage de 6:00/km à
l'allure cible n'est pas comprise.

**Ce que dit le code** : c'est une lacune réelle et structurelle, pas un réglage.
`AssistantIntake.parse` est **sans état** — il analyse une phrase isolée, sans aucun accès aux
tours précédents ni aux objectifs existants autrement que pour les apparier par nom. Le contexte
conversationnel n'existe que dans le chemin modèle : `AssistantOrchestrator.request(...)` reçoit
bien `previous: List<AssistantTurn>`. Or Gemma n'aboutit pas (point 1) — **tout retombe donc sur
un parseur qui ne sait pas ce qui vient d'être dit.**

Conséquence à retenir pour le prochain cycle : les points 1 et 3 sont **liés**. Tant que le
moteur local n'aboutit pas, aucune question de suivi ne sera comprise, sauf à donner au chemin
déterministe une mémoire de conversation minimale (dernier objectif créé, dernière allure
évoquée) — ce qui est faisable et testable sur le banc local, indépendamment de Gemma.

### 4. Il manque un véritable espace Paramètres

**Observé** : pas d'espace Paramètres identifiable.

**Ce que dit le code** : les réglages existent mais sont enfouis à **trois niveaux** —
*Plus → Profil → Préférences* (`ProfileScreen` déclenche `modal = "settings"` →
`SettingsForm`). **Et c'est une régression que j'ai introduite en 0.34.0** : avant la refonte de
navigation, Profil était un onglet de la barre inférieure ; il est maintenant derrière « Plus ».
En corrigeant l'encombrement de la barre (point 3 du retour précédent), j'ai éloigné les
réglages. À traiter comme tel : ce n'est pas une fonctionnalité manquante, c'est une
arborescence à revoir.

### 5. Gestion incomplète des objectifs et programmes

**Observé** : il manque une gestion complète modification / archive / suppression.

**Ce que dit le code**, précisément — les briques existent mais sont dispersées et incomplètes :
- Objectifs : les six statuts (`ACTIVE`, `MAINTAIN`, `PAUSED`, `COMPLETE`, `ABANDONED`,
  `ARCHIVED`) **sont** proposés, mais seulement à l'intérieur du formulaire d'édition. La
  suppression existe comme bouton séparé dans la liste du Coach (`CoachScreen`), avec
  confirmation. Rien ne réunit ces actions en un endroit cohérent.
- Programmes : le changement d'état, archive comprise, est dans le formulaire d'édition
  (`GoalProgramsScreen`). **Aucune suppression de programme n'est exposée** — c'est un manque
  réel, pas une question de découvrabilité.

### 6. Réinitialiser les données de test

**Observé** : besoin de pouvoir réinitialiser les données de test.

**Ce que dit le code** : `vm.reset()` existe, atteignable par *Plus → Profil → Effacer le journal
local*, protégée par authentification (`protectedAction`) et par une confirmation explicite. Deux
écarts avec le besoin exprimé : elle est enfouie au même endroit que les réglages (point 4), et
elle est présentée comme un effacement définitif du journal, pas comme une remise à zéro de jeu
d'essai. **Ne pas affaiblir la protection** en la rendant plus accessible : c'est une suppression
irréversible de données utilisateur.

### 7. Apparence : Système / Clair / Sombre

**Observé** : Apparence doit proposer Système / Clair / Sombre.

**Ce que dit le code** : le sélecteur existe déjà avec exactement ces trois valeurs
(`Forms.kt`, `Choose("Apparence", …)`), mais la première est libellée **« Suivre l'appareil »** et
non « Système », et l'ensemble est au fond du même chemin à trois niveaux que le point 4. Le
mécanisme livré en 0.34.0 (thème `values-night`, barres système pilotées par le mode choisi) est
en place ; c'est le libellé et l'emplacement qui sont en cause, pas la fonction.

### 8. Nouveau chantier UX/UI global demandé

**Demande** : une interface plus simple et plus élégante — « premium » — tout en restant
professionnelle et riche fonctionnellement. Ce chantier **n'est pas commencé** : il constitue
l'objet du prochain cycle. Cadrage en fin de document, section « Passation ».

---

## Méga-bêta 0.32.0 publiée — retour physique invalide la stabilité utilisateur

**Retour appareil réel du 19 septembre 2026 : ne pas considérer la 0.32 comme proche de la stabilité produit malgré le gate CI.** L’Assistant local Gemma peut dépasser 30 s puis faire crasher/fermer l’application, y compris sur des requêtes simples ; le téléchargement du modèle déforme le layout ; le cloud n’est pas activable au-delà du plafond budgétaire ; aucun bouton de synchronisation clair n’est visible ; l’UX/UI nécessite une refonte majeure. Ces constats priment sur toute estimation antérieure de « ~90 % » et doivent être traités avant toute nouvelle prétention de maturité.

## Vision prioritaire post-0.32 — stabilité, refonte produit et feuille de route adaptative

La prochaine phase doit transformer l'application en une **véritable application unifiée de santé, sport, bien-être et assistant**, et pas en un empilement d'écrans techniques.

Priorités produit :
- corriger tous les bugs et crashes observés sur appareil réel avant de revendiquer une nouvelle maturité ;
- optimiser fortement le runtime local de l'Assistant : mémoire, temps de réponse, température, stabilité native, reprise après erreur, timeout/cancellation, fallback sûr et absence de crash de l'application ;
- revoir l'ergonomie du téléchargement/installation du modèle local : progression stable, aucun écran compressé/squeezé, reprise claire, états d'erreur compréhensibles ;
- conserver le cloud IA comme capacité optionnelle distincte de la synchro ; son absence de transport/fournisseur en 0.32 est une limite connue, pas un bug à masquer ;
- ajouter un accès évident à la synchronisation manuelle (« Synchroniser maintenant ») avec statut, dernière synchro, sources, erreurs et provenance ;
- repenser si nécessaire l'architecture de navigation complète, l'accueil, les priorités visuelles, la découvrabilité et l'esthétique. Une simple substitution vert → bleu sombre n'est pas considérée comme une refonte. L'application doit être moderne, cohérente, motivante et donner envie d'être ouverte et utilisée pour faire du sport ;
- préserver les niveaux Simple / Avancé / Expert, avec une interface adaptée sans brider la profondeur réelle d'analyse.

### Feuille de route adaptative universelle

Tout **programme** et tout **objectif** doit pouvoir afficher une feuille de route compréhensible, prospective et révisable.

Exemple illustratif et non exhaustif : un objectif 10 km doit permettre de voir comment la préparation est susceptible de se structurer, avec les grandes phases/chapitres, types de séances attendus, jalons, prérequis, critères de passage, repères/temps de passage pertinents, durée estimée sous forme de plage, prochaines étapes et risques de blocage.

Cette logique doit être générique et applicable aux objectifs de course, force, tractions, grip, natation, HYROX/hybride, mobilité, remise en forme, préparation physique, sélection, etc.

La feuille de route doit distinguer :
- **point de départ observé** : faits réellement mesurés/déclarés/importés, qualité et fraîcheur des données ;
- **destination** : cible, échéance, priorité et contraintes ;
- **phases/chapitres prévus** : objectifs de chaque phase, familles de séances, prérequis d'entrée, critères de sortie, jalons et plages temporelles ;
- **position actuelle** : chapitre/palier en cours et raisons ;
- **prochain jalon** et 4–5 prochaines séances probables, avec confiance décroissante plus on regarde loin ;
- **trajectoire estimée** : en avance / conforme / marge faible / trajectoire actuellement insuffisante / données insuffisantes, sans pourcentage pseudo-précis ;
- **facteurs explicatifs** : quelles qualités progressent, stagnent ou limitent l'objectif ;
- **changements de feuille de route** : conserver l'historique et expliquer pourquoi une phase, un jalon ou une estimation a bougé.

La feuille de route **prévoit sans promettre**. Les séances proches peuvent être précises ; les éléments éloignés doivent rester plus abstraits et révisables. Une donnée isolée ne doit pas bouleverser le plan ; les tendances et signaux concordants peuvent le faire selon les règles déjà validées.

Quand les données montrent que la cible devient difficile à l'échéance actuelle, l'application doit pouvoir le signaler clairement et expliquer les causes, sans inventer une probabilité de réussite. À l'inverse, une progression plus rapide peut avancer certains jalons.

La feuille de route doit être visible directement depuis le programme/objectif et contribuer à rendre l'application plus lisible : **où je vais, où j'en suis, ce qui vient ensuite et pourquoi**.

### Exigences de sécurité conservées pendant la refonte

Aucune refonte UX, optimisation IA ou nouvelle automatisation ne doit affaiblir les invariants existants :
- local-first/offline-first pour les fonctions critiques ;
- aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- un prompt, document, fichier, page web ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- actions sensibles protégées par une couche de sécurité indépendante du LLM et authentification utilisateur lorsque nécessaire ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base ;
- provenance des données conservée ; aucune donnée inconnue transformée en mesure connue ;
- déduplication/fusion sans destruction des données brutes ;
- aucun secret, clé, token, donnée santé ou identifiant sensible dans Git, logs, artefacts ou prompts externes ;
- aucune migration destructive, changement de clé de signature ou suppression de données sans accord explicite ;
- dépendances, modèles, packs et mises à jour vérifiés, épinglés/audités selon les règles du projet.

## Statut d'exécution de la 0.32 — HISTORIQUE, ne plus utiliser comme point de reprise

> **Section historique.** Les valeurs ci-dessous décrivent le cycle 0.32 et sont **périmées** :
> branche, commits et APK ne sont plus ceux du projet. L'état courant est en haut de ce
> document, et le point de reprise est la section « Passation ». Conservée pour la traçabilité
> des livraisons, pas comme consigne.

- **Branche active (à l'époque)** : `cycle/mega-beta-90`
- **Dernier commit de code stabilisé** : `584cd19b15dc17fb3be10b5657d0355bd94a47a1`
- **Derniers commits documentaires et de validation** : `23c71707dc384adb3ffaadc79a2020b94fe293ac` et le commit de passation associé à cette mise à jour.
- **Derniers APKs signés produits** : Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) sur `cycle/mega-beta-90` avec certificat Preview historique (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`). APKs `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`). Disponibles sur la release GitHub [v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).
- **Statut de validation utilisateur** : **`release_go=false`**. Les tests sur smartphone physique invalident la maturité utilisateur.

---

## Retours des tests physiques du 19 septembre 2026 (bêta 0.32.0) — HISTORIQUE

> Constats qui ont motivé les cycles 0.33 et 0.34. Le retour courant est celui de la 0.34.0,
> plus haut.

Les essais sur appareil réel ont révélé les blocages critiques suivants :

1. **Crash sur requête simple (« bonjour »)** : « bonjour » faisait crasher l'application avant l'allocation extrême de 12 Go de RAM sur le terminal.
2. **Crash post-inférence avec 12 Go de RAM** : avec 12 Go alloués, une requête complexe obtient bien une réponse générée par l'Assistant, mais l'application crash immédiatement après la production de la réponse.
3. **Surchauffe thermique** : forte surchauffe de l'appareil observée pendant l'inférence locale LiteRT-LM.
4. **Ergonomie de l'Assistant rejetée** : le fonctionnement « 1 message / 1 réponse / archivage » est formellement rejeté par l'utilisateur. Il est impératif de disposer d'un véritable fil conversationnel persistant (chat interactif multi-tours naturel).
5. **Impossibilité de reprise de conversation** : impossibilité actuelle de reprendre réellement et interactivement une conversation existante.
6. **Refonte UX/UI insuffisante** : la refonte visuelle actuelle est jugée insuffisante (les simples ajustements de cartes/couleurs ne suffisent pas).
7. **Nouveau design system requis** : besoin d'une refonte visuelle complète et d'un nouveau design system moderne, cohérent, motivant et attractif.
8. **Plan d'entraînement visualisable manquant** : absence de véritable plan d'entraînement visualisable pour les objectifs de course (ex: 21,1 km en 1 h 50), avec nécessité absolue de généraliser ce système de plan d'entraînement visualisable à tous les objectifs compatibles (course, force, répétitions, etc.).

---

## Ordre de lecture recommandé (prochain agent)

1. **`HANDOFF.md`** (ce document) — en commençant par « Passation » et « Cycle CLOS —
   0.36.0/code46 », qui sont l'état courant ; le reste est historique ;
2. **`KNOWN_ISSUES.md`** — état point par point, ce qui est corrigé vs ce qui attend l'appareil ;
3. **`docs/DIAGNOSTIC-RECETTE-0.33.md`** — méthode de diagnostic et six défauts structurels du
   cycle précédent ; à lire avant de rouvrir un de ces sujets ;
4. **`docs/RECETTE-MEGA-BETA.md`** — scénarios de recette physique ;
5. **`DECISIONS.md`** — décisions d'architecture, règles normatives et gouvernance permanente ;
6. **`docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`** — pourquoi le gate a menti pendant treize
   runs ; indispensable avant d'interpréter un résultat CI ;
7. **`tools/local-jvm-harness/README.md`** — banc de vérification local et sa limite ;
8. **`docs/DIRECTIVE-MEGA-BETA-90.md`** — directive de cycle long, toujours normative ;
9. **`README.md`**, **`CHANGELOG.md`**, **`docs/GIT-WORKFLOW.md`**.

---

## Chantiers prioritaires du cycle 0.32 — HISTORIQUE

> **Section historique.** Ces quatre chantiers ont été traités par les cycles 0.33 et 0.34 ; la
> branche citée n'est plus la branche de travail. Le point de reprise réel est la section
> « Passation », en haut de ce document. Conservée pour comprendre d'où vient le produit.

Sur la branche de l'époque **`cycle/mega-beta-90`**, les 4 chantiers prioritaires étaient :

### 1. Diagnostic et stabilisation du runtime IA local (LiteRT-LM / Gemma)
- Investiguer le crash post-inférence : pourquoi l'application crash juste après avoir généré la réponse sur une requête complexe avec 12 Go de RAM (gestion du cycle de vie coroutine, libération mémoire C++, déchargement de tenseurs ou fuite de contexte JNI/LiteRT).
- Résoudre le crash mémoire sur requête sans 12 Go de RAM : garantir une consommation mémoire compatible avec les smartphones réels du marché ou un fallback déterministe immédiat et transparent qui ne plante jamais l'application.
- Limiter la surchauffe thermique (optimisation des threads CPU LiteRT, limitation du throttle, KV-cache).

### 2. Refonte de l'Assistant : véritable fil conversationnel persistant
- Remplacer le paradigme « 1 message / 1 réponse / archivage » par une véritable interface de chat multi-tours persistante.
- Assurer la conservation visible des échanges dans un fil conversationnel interactif.
- Permettre la reprise réelle et fluide de n'importe quelle conversation passée, avec chargement du contexte historique canonique.

### 3. Refonte visuelle complète et nouveau design system (UX/UI)
- Dépasser les ajustements cosmétiques mineurs et concevoir un nouveau design system complet pour l'application.
- Interface moderne, soignée, cohérente, attrayante et motivante pour la pratique sportive quotidienne.
- Organisation claire des écrans : accueil, entraînement, objectifs, assistant, synchronisation, analyse.

### 4. Plan d'entraînement visualisable et généralisable
- Concevoir un composant de visualisation concrète de plan d'entraînement (phases, semaines, blocs de séances programmés, progression des charges/distances).
- Implémenter en premier lieu sur les objectifs de course (ex: semi-marathon 21,1 km en 1 h 50).
- Généraliser cette visualisation à l'ensemble des objectifs compatibles (force, répétitions/callisthénie, hybride/HYROX, etc.) selon la règle normative d'extensibilité (décision du 2026-09-18).

---

## Exigences de sécurité et invariants conservés

Toute modification par Claude Code doit respecter strictement les invariants établis :
- **Local-first / offline-first** pour toutes les fonctions critiques ;
- Aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- Un prompt, document, fichier ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- Actions sensibles protégées par une couche de sécurité indépendante du LLM et validation utilisateur ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base de données Room ;
- Provenance des données conservée ; aucune donnée inconnue transformée en mesure inventée ;
- Déduplication et fusion sans destruction des données brutes ;
- Aucun secret, clé, token, donnée santé dans Git, logs ou artefacts ;
- Aucune migration destructive, suppression de base ou changement de clé de signature.

---

## Historique des validations et builds CI

- **Gate complet CI (run 35458936669)** sur `cycle/mega-beta-90` : 807 tests applicatifs réussis (359 app-ui, 72 connectors, 3 content, 373 engine-core), assemblage Debug, Lint Debug (0 erreur), 26 tests Python, audit de l'historique 0 finding.
- **Build signé CI (run 35459742382)** sur `cycle/mega-beta-90` : Lint Preview, signature historique certifiée (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), applicationId `com.programmesport.adaptive.preview`, versionCode `42`, versionName `0.32.0`. APKs produits : `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`).
- **Artefacts et Release** : Disponibles sur [GitHub Releases v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).

---

## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente l'exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas interrompre l’utilisateur sauf pour :
1. une authentification ou autorisation externe que seul l’utilisateur peut effectuer ;
2. un paiement ou engagement financier ;
3. une suppression irréversible de données utilisateur ;
4. un export ou envoi de données sensibles hors de l’appareil ;
5. une création, exposition ou rotation de secrets nécessitant son intervention ;
6. un changement de clé de signature Android ;
7. un force-push, une réécriture destructive de l’historique Git ou la suppression d’une Release/tag stable ;
8. une action juridique ou acceptation de conditions externes ;
9. un blocage réellement impossible à résoudre sans une information détenue uniquement par l’utilisateur.

GitHub reste l’unique source de vérité.

## Historique des livraisons et de la provenance (pré-0.32)

Gate **archivé** de 0.29.1 : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android/Robolectric), 20 tests Python, 22 contrôles APK, assemblage et Lint réussis (0 erreur, 3 avertissements historiques). OSV au contrôle archivé : 124 coordonnées runtime/134 outillage, aucun avis retourné. Ces résultats décrivent le checkpoint original.

Pour la **mise en place Git historique** : 26 tests Python réussis (20 existants et 6 régressions de sécurité Git), audit index/historique et archives documentaires, configuration Gradle `:app-ui:tasks --offline --dependency-verification=strict` réussie sans secrets de signature. Le code Kotlin applicatif, les ressources, schémas, verrous et empreintes Gradle restaient identiques au checkpoint interne. Seuls signature, outillage Git/export et documentation changeaient. Aucun build APK complet, audit OSV en ligne ni essai physique n'avait alors été exécuté. Ne jamais recycler le digest historique pour une future livraison.

Pour les **lots 1–2 du cycle après 0.29** : 703 tests applicatifs réussis (317 moteur, 69 connecteurs, 317 Android/Robolectric), 26 tests Python, audit de l'index et de l'historique, assemblage Debug local, Lint Debug et inventaire réussis avec dépendances vérifiées strictement hors ligne. Lint : zéro erreur, trois avertissements historiques. Deux intermittences de parcours étrangères au lot, observées dans une exécution concurrente avec rapport Gradle tronqué, ont réussi à la reproduction ciblée ; la suite Android complète a ensuite réussi en série. L'APK Debug n'est pas une bêta, n'utilise pas la signature historique et n'est pas distribué.

Pour le **lot 3** : porte GitHub réussie en 18 min 34 s avec 705 tests applicatifs (319 moteur, 69 connecteurs, 317 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La branche et son bundle ont été contrôlés sans secret avant synchronisation. Aucun APK utilisateur ni essai physique.

Pour la **bêta 0.30.0/code40** : gate GitHub Actions n°7 réussi avec **713 tests applicatifs** (324 moteur, 69 connecteurs, 320 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La construction Preview utilise exclusivement les secrets GitHub Actions, vérifie l'applicationId, la version et l'empreinte SHA-256 du certificat historique avant de publier l'artefact, puis supprime le keystore temporaire. Aucun essai physique n'est revendiqué par ce gate.

**Essais physiques encore ouverts** : Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect de la version courante. Les 11 scénarios natifs 0.21 et retours téléphone antérieurs restent historiques. `release_go=false`, V1 non déclarée complète.

## Données, identité et secrets

Android natif Kotlin/Compose, offline/local-first, moteur déterministe, Room16, pack1.6.0, application installée `com.programmesport.adaptive.preview`. Certificat SHA-256 attendu : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. La clé d'essai historique a été retrouvée hors dépôt et son certificat contrôlé ; ne jamais l'envoyer dans Git ni afficher ses secrets. Journal et données du téléphone hors dépôt. Ne jamais désinstaller, réinitialiser, migrer destructivement ou remplacer la clé historique. Aucune semaine fixe, dette ou donnée inventée.

Signature privée : le workflow reçoit `SPORT_PREVIEW_KEYSTORE_BASE64`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS` et `SPORT_PREVIEW_KEY_PASSWORD` uniquement comme secrets GitHub Actions, sans valeur dans Git ni dans les artefacts. Les keystores, valeurs OAuth/API/Strava, mots de passe et sauvegardes utilisateur restent hors GitHub. Aucun secret ne doit être publié pour rendre la reprise artificiellement autonome et aucune nouvelle clé ne doit remplacer la clé historique.

## Point de reprise de la 0.32 — HISTORIQUE

> **Section historique**, conservée pour la provenance de la 0.32. Le point de reprise courant
> est la section « Passation », en haut de ce document.

### Reprise après livraison de la méga-bêta 0.32

Source compilée et taguée : `19bac9f1f989e46eb0341402223de9b30a614fe0` (`v0.32.0-beta`). Les commits de documentation associés complètent le lot.

[Gate complet](https://github.com/paulhug/programme-sport/actions/runs/35424661998) réussi : 807 tests applicatifs, tests Python, assemblage Debug, Lint Debug (0 erreur, 8 avertissements examinés), audits OSV runtime (127) et outillage résolu (134) sans avis. [Build signé](https://github.com/paulhug/programme-sport/actions/runs/35424833059) réussi : Lint Preview, signature historique, applicationId Preview, version 0.32.0/code42, intégrité ZIP et audit statique validés. L’archive téléchargée et le fichier publié ont la même empreinte SHA-256 (`e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`). Secrets de signature masqués dans les logs ; aucune valeur sensible publiée.

Recette et essais physiques : suivre `docs/RECETTE-MEGA-BETA.md`. Les essais Galaxy, Health Connect réel sur appareil, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect restent ouverts (`release_go=false`).

Prochaines étapes vers la version 1.0 :
- essais réels Galaxy et Health Connect sur appareil physique selon `docs/RECETTE-MEGA-BETA.md` ;
- intégration Samsung Health direct dès l'obtention du partenariat / SDK Samsung ;
- intégration Strava OAuth dès configuration des accès utilisateur / clés API ;
- pack documentaire distant avec canal signé et clés d’éditeur ;
- synchronisation multi-appareils chiffrée de bout en bout et transport cloud optionnel ;
- finalisation des points ouverts du cahier des charges V1.9.1.

La procédure complète de fabrication est dans README.md. Toute étape importante met à jour HANDOFF et CHANGELOG, fait l'objet d'un commit cohérent puis d'un push vérifié. Les anciennes versions ne sont jamais écrasées.

## Transfert initial

Le workflow manuel d'import a utilisé un bundle assaini épinglé par SHA-256 pour préserver exactement les commits et tags locaux. Le commit initial GitHub et les commits importés sont réunis par une fusion conservant les deux ascendances, sans force-push. Aucun secret permanent n'a été ajouté ; le transfert utilise uniquement le jeton éphémère fourni par GitHub au job. Le workflow refuse de recommencer lorsque le tag stable existe.


## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente, pour toutes les futures bêtas et tous les futurs cycles jusqu’à la version finale sauf instruction contraire explicite, l’exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas demander de validation intermédiaire pour approuver un plan, lancer un lot, passer au suivant, corriger un échec, relancer les tests ou choisir entre plusieurs solutions techniques réversibles compatibles avec les décisions du projet. Diagnostiquer, corriger, tester, sauvegarder sur GitHub et continuer.

Interrompre l’utilisateur uniquement lorsqu’une action exige réellement son intervention personnelle : authentification externe, engagement financier, action irréversible sur des données utilisateur, sortie de données sensibles hors appareil, gestion de credentials nécessitant son intervention, changement de clé de signature Android, réécriture destructive d’un historique ou suppression d’une version stable, action juridique, ou blocage réellement impossible sans une information qu’il est seul à détenir.

GitHub reste l’unique source de vérité. Cette autonomie de développement ne modifie aucune règle de sécurité, de confidentialité, de consentement, de provenance ou de protection des données.
