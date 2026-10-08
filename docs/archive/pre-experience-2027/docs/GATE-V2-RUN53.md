> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/GATE-V2-RUN53.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `5fa54481d831d83ed0cc13322dc9e4665adece49`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/GATE-V2-RUN53.md), pas depuis ce dossier d’archive.

---

# V2 — Run53 et checkpoint de reprise, candidate 0.46.0 / 56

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
Annotations, journal, source, nettoyage et quotas vérifiés : [run56-ci.json](evidence/v2/run56-ci.json).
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
comme micro-bêta**. Preuve : [run55-ci.json](evidence/v2/run55-ci.json).

Le présent checkpoint consolide la course Santé reproduite localement, la synchronisation
du test matériel, les options Assistant au toucher, la réduction des animations et l’export
GPX décimal/XML. La [revue Claude](REVUE-INTEGRATION-CLAUDE-V2.md) compare contrats,
performances, tests, risques et recouvrements jusqu’au HEAD Claude `26c24e3` en lecture seule.
Seuls son contrôle qualité ciblé et ses constats utiles d’export sont repris ; Outdoor live
reste inchangé. Validation locale groupée : 28 Kotlin, 156 Python et 28 contrôle V2 réussis ;
lint zéro erreur/fatal, 32 avertissements déjà présents dans le lot local précédent.

**Suite immédiate :** pousser ce checkpoint, vérifier le nouveau HEAD puis lancer une seule
CI complète sur ce SHA exact, branche figée, avec le même cycle SDK temporaire et
`publish_release=false`. Vérifier et remettre uniquement cet APK consolidé après succès.
La recette physique Galaxy reste intégralement ouverte ; les exigences Run50/51 sont conservées.

## Point de reprise actuel — corrections groupées après le second gate Outdoor

Le huitième checkpoint `347fe2cf1407f4879d05d7ddf954473282d6c9a8` contient Outdoor live et
la correction du zoom. Second passage local intégral propre : **2 003 cas**, **802 UI**, deux
échecs, zéro erreur/ignoré ; cinq autres modules et zoom verts. Matériel API 34 : le correctif
CP6 est bien présent, mais Coach déplace la rangée pendant le calcul ; le test attend maintenant
la proposition rendue avant scroll/clic. Santé : clic Heure avant métadonnées maintient minuit,
défaut produit reproduit sur SQLite contrôlé. Alignement différé sur la source, annulable par
une navigation/période explicite, et trois régressions ajoutés. Assertions et budgets conservés.
Validation groupée après intégration sélective : **28/28 tests Kotlin** (9 moteur, 19 UI), zéro échec/erreur/ignoré ; **156 tests Python** et **28 tests du contrôle V2**, zéro ignoré. Lint Preview : zéro erreur/fatal, **32 avertissements**, mêmes catégories et comptes que le lot local précédent. Preuve : `docs/evidence/v2/checkpoint-9-grouped-integration.json`.

Preuves : [gate complet rouge](evidence/v2/checkpoint-8-transversal.json),
[diagnostics matériel](evidence/v2/checkpoint-8-equipment-diagnostics.json),
[reproduction Santé avant correction](evidence/v2/checkpoint-9-health-hour-baseline.json).
**Suite :** collecte complète du Run55 sur le HEAD initial, checkpoint groupé, nouveau SHA
complet et branche figée pendant CI `build-preview.yml`, `source_ref=<ce SHA>`,
`publish_release=false`. Pas de gate local complet redondant. Le pointeur Run55 est neutralisé.
Procédure autorisée inchangée : réapprovisionner juste avant lancement et neutraliser dès
vérification runner. Les anciens SHAs restent historiques.

## Point de reprise actuel — correction du gate transversal Outdoor CP7

Le lot live est poussé sur **`3d66b681f01cb44d570c127db0481a0135fc1479`**.
Le passage local intégral sur checkout propre a terminé **2 003 tests**, dont **802 UI**,
avec un seul échec et zéro erreur/ignoré. Les cinq autres modules sont verts. L’échec
`MapGestureTest` est une `NumberFormatException` : le lecteur du zoom inclut désormais
le statut « Localisation inactive ». Preuve :
[checkpoint-7-transversal-first.json](evidence/v2/checkpoint-7-transversal-first.json).

Le lecteur est corrigé ; statut inactif, gestes, seuils de zoom et assertions du départ sont
conservés. Aucun code produit ou budget modifié.
Validation ciblée : **1/1 cas**, zéro échec/erreur/ignoré, sur le test corrigé ; preuve `docs/evidence/v2/checkpoint-8-gesture.json`. Cette réexécution ne remplace pas le prochain gate complet.
**Suite :** checkpoint corrigé, nouveau HEAD exact et gate intégral propre, puis CI sur ce SHA,
`publish_release=false`. Garder la branche figée pendant le run. Le pointeur SDK reste
neutralisé ; aucune nouvelle CI ni construction/signature/livraison V2 n’a encore eu lieu.
Ne rejouer ni l’ancien Run53 `4fb67ff` ni CP7 comme si ces SHAs contenaient ce correctif.

## Point de reprise actuel — septième checkpoint Outdoor live

Le sixième checkpoint corrigé est sauvegardé sur
**`98cb4fed5a5b64d6bc3158c168f5fdadcac80129`**. Le nouveau lot sur
`chatgpt/samsung-health-android-043` ajoute la localisation Outdoor opt-in à la candidate
**0.46.0 / code 56** : acquisition Android, précision/approximation, point MapLibre,
caméra libre/suivi, progression fiable sur segments réels, profil conservé et consentements
réseau/IGN. Contrat : [OUTDOOR-LOCALISATION-V2](OUTDOOR-LOCALISATION-V2.md).

Validation locale ciblée : **100/100** (moteur 22, UI 78), dont **86 nouveaux**, zéro
échec/erreur/ignoré ; **156 Python**, **12 contrôles statiques**, lint Preview zéro
erreur/fatal et **29 avertissements**. XML Preview packagé : **47 permissions**, FINE/COARSE
présentes, WIFI/BACKGROUND/services de localisation absents. Preuves :
[checkpoint-7-tests.json](evidence/v2/checkpoint-7-tests.json) et
[checkpoint-7-manifest.json](evidence/v2/checkpoint-7-manifest.json). L’XML ne constitue pas
un audit d’APK et les tests ciblés ne constituent pas un gate transversal propre ou une CI verte.

**Suite :** push du septième checkpoint, vérification du nouveau HEAD complet, gate sur
checkout propre et `build-preview.yml` avec ce `source_ref` exact et `publish_release=false`.
Le navigateur est rétabli ; aucun nouveau dispatch, approvisionnement SDK ou changement de
clé n’a encore eu lieu. Appliquer la procédure SDK déjà autorisée, neutraliser le pointeur
dès vérification runner, puis vérifier le seul APK signé si le gate est vert. Aucun APK V2,
micro-bêta ou résultat physique revendiqué. **Ne pas rejouer `4fb67ff`**, source historique
du premier Run53 ci-dessous, comme si elle contenait ces corrections et cette fonction.

## Résultat du premier lancement V2

[Run53 / 37663211886](https://github.com/paulhug/programme-sport/actions/runs/37663211886),
tentative 1, **échec** en 18 min 40 s ; run et job `112935725414` terminés le 7 octobre 2026
à **18:17 UTC**. Premier dispatch V2 de `.github/workflows/build-preview.yml`,
`source_ref=4fb67ff7130ea2efd2c48b262d923385ff3dd87b`, `publish_release=false`, branche
`chatgpt/samsung-health-android-043`. Source extraite identique au HEAD demandé,
arbre `11413ba69d763ab2fa4a3df1b65232347594f8dd` ; version **0.46.0 / 56**.

**Aucun APK V2 produit, signé ou livré.** La dernière bêta disponible reste Run52.
Le gate Debug a compilé le code avec le vrai SDK Samsung et vérification stricte des dépendances.
Il a terminé toutes les suites UI avant d'échouer ; aucune suite n'a été interrompue/rejouée en CI.

| Tâche de tests CI | Résultat |
|---|---|
| domain-model:test | Réussie |
| engine-core:test | Réussie |
| content:test | Réussie |
| connectors:testDebugUnitTest | Réussie |
| data-local:testDebugUnitTest | Réussie |
| app-ui:testDebugUnitTest | 738 exécutés, 737 réussis, un échec |

Le seul échec : `EquipmentRangeJourneyTest.EditMachineBoundsThenChooseExactWorkAndWarmupLoads[34]`,
`ComposeTimeoutException` à la ligne 93, après 10000 ms d'attente du choix d'exercice dans la
modale de prise de repères. La sauvegarde des bornes de machine était déjà vérifiée.
Les douze contrôles statiques et les tests Python SDK ont passé. Le rapport transversal
`health_gate_report.py` n'a pas été créé, le processus Gradle ayant échoué avant cette commande.
Les comptes locaux historiques ne sont donc pas présentés comme un rapport CI complet vert.

Lint/assemblage signé, contrôle d'identité/certificat, audits APK et publication ont été sautés.
La liste des artefacts est vide. La dernière étape « APK atteignable » échoue par conséquence ;
elle ne constitue pas une seconde cause ni un problème de quota établi. Les annotations de
dépréciation des actions et de migration future Ubuntu ne sont pas la cause de ce gate rouge.

Preuve durable principale : [run53-first-ci.json](evidence/v2/run53-first-ci.json).
[run53-ci.json](evidence/v2/run53-ci.json) et
[run53-ci-log.txt](evidence/v2/run53-ci-log.txt) conservent également la collecte de ce run,
sans secret ni donnée personnelle.

## Cycle de vie du SDK et de la clé

SDK officiel 1.1.0 vérifié par le runner à **17:58:37 UTC**, **501608 octets**,
SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.
Seul `SAMSUNG_HEALTH_SDK_AAR_URL` a été temporairement remis vers le blob privé préexistant.
Son identité locale et le SHA-256 officiel ont été vérifiés, puis confirmés par la lecture CI.

Immédiatement après cette lecture vérifiée, le pointeur a été neutralisé à
`DISABLED_AFTER_SDK_VERIFIED_RUN_37663211886`. GitHub a confirmé « Secret updated » ;
les dates des autres secrets sont restées inchangées. Nettoyage clé/AAR éphémères réussi
à 18:16:57–18:16:58 UTC. Aucune modification de clé, autre secret, autre branche/workflow,
Release ou tag. La neutralisation ne promet pas une suppression serveur du blob privé.

## Correction et diagnostic locaux après collecte complète

Une revue indépendante des captures a révélé un autre écart, pédagogique : la position haute
de traction dessinait le menton sous la barre alors que la consigne demande sa hauteur.
Le renderer raccourcit le cou ; la pose a donc été ajustée, sans changer le renderer global,
les mains/barre, les phases de départ/retour ni les proportions du tronc et des jambes.

Les rendus natifs synthétiques traction, supination et prise neutre ont été relus en
clair/sombre, 360 dp et texte 130 %. La pose chest-bar a reçu un correctif spécifique :
suspension en clair et position haute en clair/sombre relues, tête entière, mains/barre
immobiles, barre au sternum supérieur, suspension et retour cohérents.
La différence graphique pronation/supination reste subtile ; les consignes sont nécessaires.
La revue concerne ces images isolées, pas la fluidité, le layout exhaustif ni Galaxy.

**Timeout CI non reproduit et non expliqué.** Le sélecteur existe et se compose sans condition.
Le test attend désormais la fermeture effective du formulaire matériel et du message de
sauvegarde. Une avance d'horloge virtuelle pouvait précéder l'émission tardive du message ;
il s'agit d'une piste de synchronisation, pas d'une cause CI prouvée. Budgets du clic et
assertions de charges conservés, contrôles de non-écriture renforcés. Aucun code produit
de calibration modifié. Diagnostic synthétique : coordonnées et état avant/après tap,
toutes les fenêtres au timeout. Les en-têtes avant/après et l'arbre d'échec sont imprimés au
timeout pour être accessibles même lorsque la CI saute la livraison. Aucun remplacement du
clic physique, élargissement du délai, retrait d'assertion ou test ignoré.

Première exécution locale ciblée, conservée comme historique, avec dépendances strictement
vérifiées hors ligne et SDK réel : **5/5**, deux tests anatomie et trois matériel sur SDK
34/35/36, zéro échec/erreur/ignoré.
Dans ces passages, les bornes de cible restent `Rect(16,745,395,804)`, les fenêtres passent
de 1 à 2, la modale s'ouvre et le choix apparaît. Séance et trajectoire étaient déjà composées ;
aucune snackbar ni dialogue matériel résiduel. Ces observations n'établissent pas la cause CI
et l'instrumentation peut modifier l'ordonnancement. L'hypothèse de reflow n'est pas confirmée.
Rapport du premier lot ciblé :
[run53-local-targeted.json](evidence/v2/run53-local-targeted.json).
Il ne vaut pas validation de la correction chest-bar ultérieure.

**Validation finale des sources CP6 : 5/5 cas distincts**, anatomie 2/2 à 18:42 UTC après
correction chest-bar puis matériel 3/3 à 18:46 UTC avec synchronisation/diagnostic actuels.
Zéro échec/erreur/ignoré ; lint Preview zéro erreur/fatal, 29 avertissements ; 12 contrôles
statiques verts. [checkpoint-6-tests.json](evidence/v2/checkpoint-6-tests.json) lie ces
résultats aux SHA-256 des trois fichiers produit et deux tests actuels.
Les passages historiques ne sont pas ajoutés à ces cinq cas. Cette validation ciblée sur
sources locales modifiées n'est **pas** un gate transversal propre du checkpoint suivant.
Aucun assemblage APK local ni signature supplémentaire.

## Point de reprise du sixième checkpoint — historique

Sauvegarder le checkpoint puis vérifier le nouveau HEAD distant. La mission, les
checkpoints/builds et la procédure SDK restent couverts
par l'autorisation persistante ; aucune nouvelle approbation n'est nécessaire pour cette suite.
Lorsque la capacité d'outil sera rétablie, lancer le même `build-preview.yml`,
`source_ref` égal au **nouveau SHA complet** et
`publish_release=false`, avec pointeur temporaire neutralisé après lecture vérifiée.
Le workflow doit refaire les six modules sur checkout propre, lint et le seul APK signé ;
s'il échoue à nouveau, collecter les diagnostics avant les corrections groupées suivantes.
Ne pas rejouer l'ancien SHA comme s'il contenait les corrections, ni rejouer Run52.
La limite opérationnelle observée est l'indisponibilité du runtime navigateur : quatre
appels expirent après 300 s, réinitialisation et inventaire d'état compris. Le connecteur
GitHub fonctionne pour lecture/push, mais n'expose ni dispatch ni administration du pointeur
SDK. Aucun mur d'authentification ni nouveau droit requis n'a été constaté : interruption
technique de capacité, aucune nouvelle approbation à demander.

La recette des [23 missions Galaxy](RECETTE-V2-GALAXY.md) reste ouverte : GPU/gestes MapLibre,
IPC Samsung/HC, archive privée volumineuse, Keystore matériel, processus, offline et terrain.
Sans APK nouveau, aucune mise à jour V2 n'est proposée et aucune acceptation physique annoncée.
