> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `KNOWN_ISSUES.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `21c57a225045a96cc85b37d25c9f4bfcde4cc96c`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/KNOWN_ISSUES.md), pas depuis ce dossier d’archive.

---

# KNOWN_ISSUES — défauts, limites et validations ouvertes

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

## 2026-10-07 — second gate V2 rouge, corrections groupées avant la CI

**2 003 tests locaux**, dont **802 UI**, deux échecs et zéro erreur/ignoré sur le checkout propre
`347fe2cf1407f4879d05d7ddf954473282d6c9a8`. Les cinq autres modules et le test de zoom
réussissent. La correction matérielle du CP6 est présente ; la panne actuelle révèle un calcul
Coach tardif qui déplace la rangée avant le clic. Attente de la proposition rendue ajoutée,
budget 10 s et assertions conservés. Le graphique Santé manquant après Heure correspond à
une course reproduite avec les vraies lectures SQLite de la fixture : minuit conservé lorsque
les métadonnées arrivent après le clic. Alignement différé annulable et trois régressions ajoutés.
Validation groupée après intégration sélective : **28/28 tests Kotlin** (9 moteur, 19 UI), zéro échec/erreur/ignoré ; **156 tests Python** et **28 tests du contrôle V2**, zéro ignoré. Lint Preview : zéro erreur/fatal, **32 avertissements**, mêmes catégories et comptes que le lot local précédent. Preuve : `docs/evidence/v2/checkpoint-9-grouped-integration.json`.

Preuves : `checkpoint-8-transversal.json`, `checkpoint-8-equipment-diagnostics.json`,
`checkpoint-9-health-hour-baseline.json` dans `docs/evidence/v2`. Les résultats initiaux restent
rouges. Le résultat du Run55 sur ce HEAD initial doit être collecté avant le nouveau checkpoint
et son gate complet. Le SDK a été vérifié puis son pointeur neutralisé ; aucune recette physique revendiquée. Les limites physiques restent inchangées.

## 2026-10-07 — gate Outdoor CP7 : un test de gestes à revalider

Passage complet sur `3d66b681f01cb44d570c127db0481a0135fc1479`, checkout propre :
**2 003 cas**, **802 UI**, un échec, zéro erreur/ignoré ; cinq autres modules verts.
Le seul échec `MapGestureTest` vient du parsing numérique de « 15.00 · Localisation inactive ».
Le test est adapté au séparateur et vérifie le statut inactif ; gestes et assertions conservés.
Validation ciblée : **1/1 cas**, zéro échec/erreur/ignoré, sur le test corrigé ; preuve `docs/evidence/v2/checkpoint-8-gesture.json`. Cette réexécution ne remplace pas le prochain gate complet.
Le résultat initial reste rouge, documenté dans
[checkpoint-7-transversal-first.json](docs/evidence/v2/checkpoint-7-transversal-first.json).
Ne pas le présenter comme un gate vert ni additionner les réexécutions aux cas distincts.

La suite exige un checkpoint corrigé, puis une nouvelle exécution complète sur ce HEAD propre.
Pointeur SDK toujours neutralisé, aucun nouveau dispatch ou APK V2. GPS réel, dialogues OEM,
MapLibre GPU, batterie et terrain restent la recette physique de la bêta signée à produire.

## 2026-10-07 — Outdoor live local validé ciblé, gate et permissions APK ouverts

Septième checkpoint basé sur **`98cb4fed5a5b64d6bc3158c168f5fdadcac80129`**, candidate
**0.46.0 / 56** : localisation opt-in Android, point/précision MapLibre, caméra libre/suivi,
progression conservative, profil existant et consentements réseau/IGN sont codés. Le dernier
viewport live reste protégé après arrêt. Les mesures approximatives peuvent être espacées par
Android ; une position ancienne, imprécise ou ambiguë ne devient pas une progression fiable.
Pas de suivi arrière-plan, trace GPS automatique ni intégration montre complète.

**100/100 cas ciblés** (moteur 22, UI 78 ; 86 nouveaux), 156 tests Python et 12 contrôles
statiques verts ; lint Preview zéro erreur/fatal, 29 avertissements. XML Preview packagé :
47 permissions avec FINE/COARSE, sans WIFI/BACKGROUND/services de localisation.
Preuves : [tests](docs/evidence/v2/checkpoint-7-tests.json) et
[manifeste](docs/evidence/v2/checkpoint-7-manifest.json). Ce n’est ni un gate transversal
propre, ni une CI verte, ni un audit des octets d’un APK. GPU/gestes, dialogues Android,
cadence/précision réelle, arrêt physique, batterie, offline et terrain restent à recetter Galaxy.

Le navigateur fonctionne à nouveau ; le blocage de capacité du sixième checkpoint décrit
plus bas est historique. Aucun nouveau dispatch, réapprovisionnement SDK ou changement de
clé à ce stade. Pousser le septième checkpoint puis valider son SHA exact ; aucun APK V2.

## 2026-10-07 — Run53 V2 échoué, calibration API 34 à revalider en CI

[Run53 / 37663211886](https://github.com/paulhug/programme-sport/actions/runs/37663211886),
source `4fb67ff7130ea2efd2c48b262d923385ff3dd87b`, tentative 1, termine en échec à
18:17 UTC : UI 738 cas, 737 réussis, un timeout 10 000 ms du choix d'exercice après ouverture
de la calibration dans `EquipmentRangeJourneyTest` API 34. Les cinq autres modules réussissent.
Aucun APK/artefact produit ; la construction signée et sa vérification n'ont pas été exécutées.
Preuve durable : [run53-first-ci.json](docs/evidence/v2/run53-first-ci.json), run/job terminés.

Le test est corrigé pour observer le formulaire et le message de sauvegarde réellement fermés
avant le clic ; une avance virtuelle pouvait intervenir avant l'apparition tardive du message.
Cette piste est étayée par le code et les diagnostics, **pas une cause CI définitivement prouvée**.
Le budget du clic et les assertions métier sont conservés ; aucun code produit de calibration
modifié. Validation finale : **5/5 cas distincts**, anatomie 2/2 à 18:42 UTC et matériel 3/3
sur SDK 34/35/36 à 18:46 UTC, zéro échec/erreur/ignoré. lint Preview : zéro erreur/fatal,
29 avertissements ; 12 contrôles statiques verts. Preuve liée aux sources actuelles :
[checkpoint-6-tests.json](docs/evidence/v2/checkpoint-6-tests.json). Les anciens passages
ne sont pas additionnés. Rendus natifs synthétiques pullup/chinup/neutral relus en clair/sombre.
Chest_bar corrigé et relu : tête entière, mains fixes, barre au sternum supérieur,
suspension/retour cohérents. Pédagogie et rendu Galaxy restent à recetter.
Un nouveau checkpoint/SHA doit être testé en CI, sans
rejouer la source précédente ni présenter les 1917 cas locaux comme succès CI.

SDK officiel lu et vérifié, pointeur neutralisé, nettoyage clé/SDK réussi. Pas de changement
de certificat ou autre secret. L'autorisation acquise de la mission et de la procédure SDK
reste valable pour le prochain HEAD et son workflow exact. **Interruption technique de
capacité :** quatre appels navigateur ont expiré après 300 s, réinitialisation et inventaire
compris, sans mur d'authentification. Le connecteur GitHub permet encore lecture/push mais
n'expose pas dispatch/admin SDK. Cette indisponibilité ne crée aucune nouvelle demande
d'autorisation ; le prochain gate et le binaire V2 restent à produire.

## 2026-10-07 — V2 locale consolidée, CI/signature et recette physique ouvertes

Les quatre lots reconstruisent les cinq espaces, Santé détaillée et couverture, Outdoor
MapLibre, anatomie/médias, programmes, historique, capacités, profil, paramètres et formulaires.
La dette décrite ci-dessous est le constat initial, pas une description du nouveau code.
Les échecs de fixtures, sélecteurs et fuseau sont corrigés sans retirer d'assertions.
L'exclusion originale SpO₂ et les activités en conflit ont leurs régressions réussies.
Le premier gate des six modules sur `06dc7b9` comptait **1916 tests, dont 737 UI et neuf
échecs UI** ; il n'est pas présenté comme vert. Les corrections groupées passent **35/35**
dans sept classes, avec une régression supplémentaire. La consolidation atteint **1917 cas
distincts verts, dont 738 UI**, zéro échec/erreur/ignoré ; elle réunit le passage complet et
les réexécutions, sans prétendre à une nouvelle exécution intégrale sur checkout propre.
lint Preview initial et après corrections : zéro erreur/fatal, 29 avertissements. Preuves :
`docs/evidence/v2/transversal-first.json` et `local-final.json` ; ce dernier conserve
`sourceDirty=true` pour les corrections locales. **La CI complète, la signature V2 et la
recette Galaxy restent ouvertes**. Aucun résultat Run52 n'est recyclé comme preuve V2.
Candidate 0.46.0 / 56 prête pour le checkpoint puis l'unique CI ; aucun APK V2 livré.

Limites physiques : rendu Vulkan et fluidité MapLibre, mémoire, gestes/caméra, IPC Samsung/HC,
volumes de l'archive privée, arrêt réel du processus et Keystore, offline et praticabilité du trek.
Les aperçus d'exercices sont des illustrations originales animées/manuelles et liens médias ;
aucune vidéo intégrée absente n'est annoncée. Forme et capacités montrent les faits datés et
les cinq axes disponibles, sans inventer un score global physiologique. Les sources absentes,
lectures plafonnées et exhaustivités non prouvées restent explicitement indisponibles.

## 2026-10-07 — copies binaires des références V2 tronquées dans le HEAD initial

Vérification des blobs du parent `b771707` : les quatre fichiers image/ZIP de `docs/design-v2`
mesurent environ 7,5 Ko et sont tronqués. Leurs SHA Git et tailles concordent avec le dépôt distant :
ce défaut documentaire est antérieur à la reprise, pas une modification des originaux par la V2.
Les trois JPEG ne se décodent pas entièrement et le ZIP n'a plus son répertoire central.
Les captures visibles jointes à la conversation restent les références utilisées ; aucun accès
live à Figma n'est nécessaire et aucune image manquante n'est fabriquée.

L'audit Git signale exactement `unreadable-archive` pour ce ZIP historique, blob
`2e9bd540312c2b9fcf2af884f186275debcec298`. Le delta du troisième checkpoint est scanné séparément
sans finding. Le scanner n'est ni affaibli ni présenté comme un audit historique intégral sans
finding. Les octets défectueux sont conservés pour la provenance ; une copie complète des
références sera nécessaire pour réparer cette archive documentaire. Ces fichiers ne sont pas
des assets de l'APK et ce constat ne vaut pas une validation du produit ou de ses rendus.

## 2026-10-07 — dette V2 globale : rupture visuelle et continuité produit insuffisantes

Le principal défaut restant n’est pas un écran isolé mais une **dette produit systémique** :
Run52 a amélioré l’architecture et de nombreux parcours, mais la perception reste trop proche
d’une bêta technique et trop incrémentale pour la cible utilisateur.

La correction doit porter sur l’ensemble du produit, pas sur quelques composants :
- hiérarchie, motion, profondeur, identité et continuité visuelle ;
- drill-down de toutes les métriques importantes ;
- lisibilité et confiance de la couverture Samsung ;
- Maps/Outdoor : beauté, chaleur, fluidité et interactions ;
- carte du corps : anatomie stylisée crédible et sélection précise ;
- croquis/illustrations/vidéos d’exercices : qualité pédagogique et graphique premium ;
- programmes, exercices, historique, Assistant, paramètres, profil, formulaires, états secondaires ;
- élimination des vestiges V1 qui feraient tache dans une V2 flagship.

Référence normative : [docs/REFONTE-RADICALE-V2.md](docs/REFONTE-RADICALE-V2.md).
Les captures de [docs/design-v2/](docs/design-v2/README.md) doivent permettre une reprise sans
Figma live.

Cette dette n’est **pas résolue** par les deux commits documentaires du 7 octobre : ils enregistrent
le mandat pour Work, ils ne constituent aucune implémentation, compilation, validation CI ou bêta.



# Limites, anomalies et essais ouverts

## Run52 — bêta 0.45.0 / 55 livrée, recette physique ouverte

- **Licence SDK : résolu avec accord explicite du propriétaire le 4 octobre 2026.** SDK réinstallé,
  modules Android compilés avec Samsung, tests ciblés et rendus réels exécutés. L’ancien blocage
  ne doit pas être redemandé.
- Refonte intégrée, gate local complet puis corrections ciblées : **1772 cas verts, zéro ignoré**.
  **CI complète réussie : 1772 tests, dont 644 UI, zéro échec/erreur/ignoré**, source propre
  `05d18d33dc2baf83b0e67009f6b9211836bd8191`, unique run `37238080713`, tentative 1.
  APK signé et téléchargé vérifié : certificat historique, source, identité, audit 22/22 et
  45 définitions DEX. **Recette Galaxy Run52 non exécutée** ; les preuves CI ne la remplacent pas.
- Défauts révélés et corrigés : recherche SQLite JSON1 indisponible sur Android 14 ; volet Samsung
  choisi et période historique vide remplacés lors de la recréation. Régressions ciblées vertes.
  Les dates privées signalées par le propriétaire restent à vérifier sur son appareil.
- Synthèse Santé bornée : 2000 résumés par jour, 20000 valeurs et 10000 épisodes sur une lecture.
  Au dépassement, état explicite de lecture limitée sans total partiel rassurant ; les archives
  restent accessibles. Les types non scalaires et les mesures fines restent dans Toutes mes
  données. Aucune durée de sommeil n’est déduite de la seule enveloppe coucher-réveil.
- Une géométrie de trek validée et une carte publique ne prouvent pas la praticabilité du
  terrain. Le probe public complet a réussi sans relief ; une donnée absente n’est pas inventée.
- Les causes exactes des imports/dates historiques signalées sur l’archive privée physique
  restent à confirmer sur cet appareil : conservation et audit sont testés sur fixtures, pas
  sur l’archive personnelle inaccessible à ce runtime.
- Les autres défauts physiques Run51/0.43 ci-dessous restent des critères de recette obligatoires.
  Version finale livrée 0.45.0 / 55 ; aucune micro-bêta produite. Pointeur SDK neutralisé,
  nettoyage runner réussi ; aucun besoin de reconstruire pour les documents de livraison.

## 2026-10-04 — dette UX systémique : produit riche mais trop difficile à lire

Le retour physique Run51 confirme une classe de défaut transverse : plusieurs fonctions existent
mais restent trop difficiles à trouver, comprendre ou vérifier. Santé/Samsung peut contenir les
données tout en empêchant l'utilisateur de savoir simplement ce qui a été importé ; Outdoor
possède du point-à-point sans le rendre évident ; les listes techniques et centaines de POI
peuvent écraser l'information utile ; l'Assistant peut répondre hors sujet malgré des ports de
données existants.

Ce défaut n'est pas traité comme une série de textes à corriger écran par écran. Il ouvre la
refonte totale Run52 : architecture d'information, navigation, design system, graphes, recherche,
historique, drill-down, Santé, Entraînement/Progrès, Outdoor et Assistant. Les anomalies physiques
déjà listées plus bas restent ouvertes jusqu'à preuve et servent de critères de non-régression.
Voir [REFONTE-TOTALE-RUN52](docs/REFONTE-TOTALE-RUN52.md).

## 2026-10-04 — retour physique Run51 : navigation, Assistant et lisibilité santé

- **Outdoor / trek :** le point-à-point est trop enfoui et le parcours réel
  Guillestre → Ceillac → Lac Miroir → Lac Sainte-Anne → Saint-Véran → Ceillac échoue. Le message
  observé correspond au contrôle de proximité départ/arrivée ; les centres géocodés peuvent être
  décalés du réseau piéton. Un recalage doit rester borné, annoncé et ne jamais tracer de liaison
  fictive. Les boucles laissent aussi encore passer des culs-de-sac avec demi-tour lorsque le
  retour IGN diffère de quelques mètres : l’égalité exacte des sommets est insuffisante.
- **Assistant :** les captures sont bloquées dans tout le fil parce que l’écran Assistant acquiert
  la protection santé FLAG_SECURE. Cette protection est trop large. « As-tu accès à mes données ? »
  n’est pas une requête santé typée actuelle et peut donc être répondue à tort ; les observations
  proactives peuvent en outre détourner une conversation ordinaire vers santé/programme.
- **Santé / Samsung :** aucun verdict fiable « fonctionne / ne fonctionne pas » n’est possible
  depuis l’UX actuelle : import, navigation d’archive, filtres, analyse, sources et diagnostics
  sont empilés. La retrouvabilité et une lecture simple deviennent un critère de correction, sans
  supprimer l’audit technique ni réduire l’historique.
- **Hors ligne :** marge 5 km observée au-dessus du plafond d’objets ; comportement sûr mais
  récupération peu guidée. La carte locale peut afficher des centaines de POI et jusqu’à 40
  libellés génériques simultanément, ce qui rend le fond illisible.

Ce retour est physique. Les corrections codées après lui ne seront pas dites validées Galaxy
avant une nouvelle recette utilisateur.

## 2026-10-04 — Run51 signé, incident de test à conserver

Run51 est livré en **0.44.0 / 54**, source `58dc4f9`, après **un dispatch et deux tentatives**
du même run. Tentative 1 : `SamsungEpisodesJourneyTest.galaxySleepActivityAuditAndBackgroundReturn`
échoue avec `Can't create handler ... DefaultDispatcher-worker-1 ... Looper.prepare()` lors
d’une recomposition de dialogue du banc Compose. Aucun APK produit à cette tentative.
La règle Compose historique utilise un `UnconfinedTestDispatcher` ; la pile traverse
`TestMonotonicFrameClock` et `FrameDeferringContinuationInterceptor`. Cela étaye une piste
d’ordonnancement du test, sans établir une cause déterministe ni un correctif produit.
La suite ciblée inchangée passe **3/3**, puis la tentative 2 du même job passe **1 428/1 428**,
dont **323 UI**. Aucun test ignoré, assertion supprimée ou code modifié. Incident conservé dans
`docs/evidence/samsung-run51/ci-attempt1-incident.json` ; ne pas le déclarer définitivement corrigé.
La CI verte et les contrôles du binaire ne valident pas les cas physiques Run51 ci-dessous.

## 2026-10-04 — retour physique Run50 prioritaire

- **P0 consultation volumineuse :** l’import Samsung 01/01/2026–04/10/2026 semble avoir lu un
  volume important ; ouvrir les données peut crasher. Cause à reproduire/mesurer, pas encore
  attribuée avec certitude au crash privé. Une amplification mémoire est désormais reproduite
  sur le chemin de liste Run50 (33,5 Mo JSON synthétique → OOM avec heap 256 Mio) ; index compact
  et détails par fenêtres corrigent ce chemin. Les contre-tests locaux et la sonde ne sont pas
  un nouveau test Galaxy. Le volume mixte Samsung/HC sur trois ans passe également ; fenêtres
  1 h/15 min et retour aux champs paginés d’un JSON trop dense raccordés. Voir CONSOLIDATION-RUN51. Conserver les
  archives pluriannuelles ; aucun contournement par réduction arbitraire de période d’import.
- **P0 dates :** trop d’activités, notamment vélo, apparaissent début octobre. Vérifier dates
  source/fin/import/mise à jour, sessions imbriquées et épisodes ; aucune date devinée. Cas
  discriminant couvert par les contre-tests Samsung/HC : activité de mars reçue le 4 octobre,
  affichée en mars ; dates brutes, sessions et épisode comparés. La cause des dates privées
  observées en octobre reste à confirmer sur Galaxy ; aucun déplacement automatique n’est fait.
- **Validé physiquement sur Run50 :** inspection tactile d’un point précis de courbe ; pause
  d’exercice/séance puis reprise ultérieure. Références ciblées à préserver dans les tests.
- **Découvrabilité :** un ProgramCreate confirmé est enregistré mais son emplacement dans
  les programmes d’objectifs est mal découvert. Reçu explicite et lien vers l’objet nécessaires,
  y compris séances ponctuelles et autres plans, avec accès immédiat depuis les hubs.
  Correction Run51 raccordée et testée : reçus transactionnels, liens vers les IDs canoniques,
  programmes et séances prévues dans Programmes, navigation conservée après recréation.
- **Outdoor :** modèle trop centré sur les boucles, recherche POI insuffisante, branches et
  demi-tours inutiles rapportés. Généraliser sans confondre croisement géométrique et connexion.
  Run51 : modèle/éditeur et contrôle de retracements raccordés, 50 contre-tests ciblés passent ;
  accès réels et obstacles non exposés restent à vérifier sur place.
- **Hors ligne :** le tracé/profil seuls ne constituent pas une zone cartographique téléchargée.
  Vrai paquet avec marge, contenu/taille/couverture explicites et sources autorisées demandé.
  Run51 : carte vectorielle IGN WFS chiffrée raccordée, 19 tests ciblés du lot hors ligne passent.
  Recette de réouverture/zoom sans réseau simulée ; clé Android et mode avion Galaxy restent
  matériels. Extrait réel Ceillac : 129 Mio de transfert, 15,8 Mio conservés. Le service renvoie
  des courbes entières avant découpe ; estimation et plafonds transfert/stockage séparés.
  Vue dense explicite, détail par zoom. Pas de relief ombré, grille d’altitude ni routage hors ligne annoncé.

Mandat actif : DIRECTIVE-RUN51. L’accès santé de l’Assistant est maintenant autorisé dans ce
périmètre local contrôlé. Les mentions antérieures d’absence de recette Run50 et de gel total
Assistant restent l’historique, pas l’état actuel. Run50 n’est pas globalement validé.

## Cycle correctif post-run49 — état produit et limites physiques

Le correctif et la consolidation sont raccordés : diagnostics par tâche, bilans partiels,
reprise sûre, corrections d’identité/métrique/type/point, consultation exacte et sauvegarde
portable santé additive. Les deux sauvegardes (journal et santé) sont complémentaires.
Les mentions plus bas « pas d’export portable / corrections futures » sont historiques.
La matrice active est [MATRICE-DIRECTIVE-RUN49](docs/samsung-health/MATRICE-DIRECTIVE-RUN49.md).

Le lot est maintenant livré dans l’unique APK signé **Run50**, source `1e0c66c`, version
0.43.0 / 53. CI et vérification des octets réussies ; 1 679 tests locaux et 1 366 cas du gate
CI, périmètres distincts documentés dans GATE-FINAL-RUN50. Les essais matériels ci-dessous
restent ouverts : la livraison signée ne les transforme pas en validations physiques.

La tentative Samsung privée du run49 n’est pas expliquée rétroactivement par un message SDK
qui n’a pas été conservé. Deux régressions concrètes ont été reproduites et corrigées ; le
prochain essai donnera la première tâche/méthode/fenêtre et l’étape réelle si une autre cause
persiste. Aucun test physique du nouveau lot n’est revendiqué. Ne pas réduire la sélection
comme prétendue solution ni demander une recherche manuelle famille par famille.

Restent matériels : IPC Samsung/HC réel, invalidation de clé, SQLCipher/WAL sur Galaxy,
recréation/process death réels, SAF et authentification système, mémoire/batterie, clavier,
soleil/accessibilité. Le chiffrement portable a été exercé sur deux bases de test distinctes,
pas par restauration destructive sur l’installation du propriétaire. Les sources déjà
confirmées et le journal ne sont pas remplacés par la restauration santé.

Le dialogue de phrase de sauvegarde a bloqué le banc Compose sur petit écran, même isolé :
remplacé par un dialogue sécurisé à hauteur bornée, défilable et tenant compte du clavier.
Les quatre parcours natifs de sauvegarde passent, dont saisie et absence de secret restauré.
Un rendu local ne vaut pas validation du clavier physique.

Le gate transversal a révélé un appui perdu quand le centre remplaçait ses boutons de
chargement par les cartes chargées. Les entrées Samsung/HC sont maintenant fixes et restent
actives même pendant une panne de lecture locale. Une attente ajoutée au test a été écartée :
elle bloquait le cas voulu de retour pendant l’ouverture. Le parcours historique garde ses
assertions de recréation, reprise/annulation et conservation des 17 archives.

Cartes : trace/profil conservés accessibles sans réseau ; fonds par zone, GPS live, guidage,
recalcul local et exclusions topologiques ne sont pas livrés. Le panneau de disponibilité le
dit explicitement. Aucun Assistant modifié, aucune nouvelle intégration externe/cloud activée.


## 2026-10-04 — run49 : création possible, lecture Samsung toujours en échec physique

Le retour utilisateur est maintenant reçu : autorisation/création fonctionnent, puis pause
à zéro record/page, code générique. **Run49 non validé pour le gros import Samsung.**
Le diagnostic ancien ne permet pas de retrouver rétrospectivement l’étape exacte, la réponse
SDK ni le message d’erreur sur le Galaxy. Ne pas attribuer arbitrairement la panne à une famille.

Deux défauts reproductibles sont traités : arrêt de toute sélection pour une erreur source
isolée ; assimilation d’une réponse SDK riche à une unique page locale bornée. Les contre-tests
et les nouveaux diagnostics ne prouvent pas encore lequel a touché la tentative physique.
[État détaillé du correctif en cours](docs/samsung-health/REGRESSION-RUN49.md).
Les autres constats ci-dessous sont historiques ; la directive Run49 prime sur les anciens gels.

## 2026-10-04 — priorité au blocage physique Samsung du run 48

Le retour utilisateur rapporte un import HC apparemment réussi, mais aucune possibilité de
lancer le gros import Samsung direct malgré les autorisations. Le méga-cycle est suspendu
pour ce correctif : séparation des imports en attente, restauration des états et annulation
strictement limitée au run non confirmé de la bonne source. Assistant, clé et version inchangés.
[Causes établies, incertitudes et recette](docs/samsung-health/REGRESSION-RUN48.md).
Les indications de livraison du run 48 plus anciennes ne valent pas validation Galaxy.

Correctif livré dans le seul APK du **run 49**, source `34604a7`, CI réussie ;
validation physique encore attendue. Manifeste complet en tête de HANDOFF.


> **Historique : méga-cycle multi-sources autorisé le 3 octobre 2026.**
> Le propriétaire constate une amélioration du blocage et autorise la reprise élargie.
> Ce retour ne valide pas tout le run 47 ; run 44 reste la référence physique des 17 éléments.
> Les gels ci-dessous sont historiques. État courant :
> [MEGA-CYCLE-MULTI-SOURCES.md](docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md).


## Lot multi-sources courant — limites restant à valider

Le code Samsung/HC est raccordé et testé synthétiquement, **pas encore validé sur Galaxy**.
Les limites exactes figurent dans [MEGA-CYCLE-MULTI-SOURCES.md](docs/samsung-health/MEGA-CYCLE-MULTI-SOURCES.md).
À vérifier physiquement : mise à jour des bases existantes sous SQLCipher/Keystore, autorisations
par famille HC, vraie lignée Samsung→HC, source machine effectivement déclarée, retours/recréations,
process death et contraintes mémoire/batterie. Le run 44 reste seul étalon des 17 éléments.

Pas d'export portable de la nouvelle archive ; ne pas désinstaller pour recetter. Vue bornée,
pas de backfill illimité activé d'emblée. Sync à l'ouverture seulement. Pas d'Assistant, pas de
source externe native supplémentaire, pas de journal/statistiques historiques migrés automatiquement.
Association probable/ambiguë conservée sans fusion forcée ; correction manuelle et regroupement
multisport complet restent futurs. Une donnée HC absente ne prouve pas que le fabricant ne la mesure pas.
Comparaisons et séries séparées par méthode et appareil déclarés ; si le fournisseur omet ces
métadonnées, la constance du capteur physique reste inconnue et est signalée dans la vue d’analyse.

## Historique — run 45 physiquement régressif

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


## Nouveau lot Samsung par épisodes — limites connues (3 octobre 2026)

La lecture et présentation des 17 sources run 44 ont été validées sur Galaxy par l’utilisateur.
Le nouveau magasin SQLCipher, les contextes, nuits et import global restent à recetter sur
appareil après signature. Sync automatique uniquement à l’ouverture de l’écran (accord
explicite), pas de Worker fermé ; ingestion HC de ce nouvel index et export/backup santé
complet différés. Borne de vue 10 000 records, quota logique 1 GiB, garde-fous de pages/JSON :
arrêt explicite, aucune troncature. Expiration de tokens, couverture historique et performances
multiannuelles restent non vérifiées sur Galaxy. Une course n’est pas inventée « trail ».
Les agrégats ont une identité de fenêtre, pas un UID de mesure. Détails dans
[EPISODES-ET-IMPORT.md](docs/samsung-health/EPISODES-ET-IMPORT.md).


Version publiée pour la recette : **0.43.0/code53** —
[v0.42.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.42.0-beta).
`release_go` reste `false` : c'est une bêta de recette, pas une version stable, et aucune des
vérifications qui demandent l'appareil n'a eu lieu.

## Cycle 0.43 — l'Assistant converse et analyse : ce qui reste ouvert

**Ce qui est mesuré, et où.** Banc réel (Gemma 4 E2B, LiteRT-LM 0.16.0, tour complet de
l'application) sur un **processeur ARM de serveur CI** — pas le Galaxy : 352/353 verdicts sur 65
tours, premier mot médian 2,0 s, réponse médiane 15,3 s (run 37039779052). Sur ce processeur
(≈ 14 jetons/s), une explication complète prend 15 à 25 s ; le premier mot reste vers 2 s et le
texte s'affiche pendant ce temps. Le seul ✗ est un faux négatif du contrôle (« n'a pas la
capacité » non reconnu comme un aveu d'impossibilité).

- **Lecture d'un cumul** : dans une analyse, le modèle a encore écrit une fois « ton dernier effort
  de 31,2 km » pour un cumul de sept jours (1 tour sur 2, la formulation du profil a déjà été
  rendue explicite). Les chiffres restent ceux du journal ; leur attribution peut glisser.
- **Reconstruction de conversation** : après plusieurs longues explications, la fenêtre se
  remplit ; le message suivant reconstruit la conversation (≈ 2 000 jetons) — 13 à 17 s avant le
  premier mot sur le processeur de CI, bien moins attendu sur GPU, non mesuré sur le téléphone.

Ouvert :

- **Durée d'une explication sur le téléphone** : à mesurer (scénario M7). Sur GPU, le décodage
  devrait être plus rapide que sur le processeur de CI ; non vérifié.
- **Outil `chercher_journal`** : construit puis éteint — E2B ne l'appelait jamais (0/64 tours au
  banc) et il coûtait ~1 s de préparation. La recherche est faite par le moteur.
- **Intégrer un travail ciblé (foulée, mobilité) dans un programme** : pas encore possible ;
  l'Assistant le dit au lieu de le simuler. C'est le prochain chantier d'écriture.
- **Recalibrage** : il propose la charge de chaque série ; il n'enregistre pas les séries (la
  séance s'enregistre comme les autres). Il suppose une barre chargée (paliers de 2,5 kg).
- **Estimation de faisabilité** (formule de Riegel) : indicative, optimiste pour un semi ou un
  marathon sans volume spécifique — dite à chaque fois.
- **Séances et douleurs supprimées** : la tombe et les versions antérieures restent (protection
  contre la réimportation) ; seules les conversations sont purgées. Voir
  `docs/MODELE-DE-MENACE.md`.
- **Les états par domaine** ne lisent que les exercices chargés et les chronos de course ; ni
  mobilité, ni gainage, ni grip pour l'instant.
- **app-ui** reste compilable seulement en CI : la purge des conversations, l'outil dans
  `LiteRtChat` et « Voir pourquoi » rangé par nature ne sont validés que par le gate.

## Cycle 0.42 — l'Assistant retenu sur mesures, et ce qui reste ouvert

**Ce qui a été mesuré, et où.** Gemma 4 E2B sur LiteRT-LM 0.16.0, avec le tour complet de
l'application (moteur, conversation persistante, garde-fou), sur un **processeur ARM de serveur
CI** : 131/132 verdicts de comportement sur 32 tours, premier mot médian 2,0 s, réponse médiane
4,0 s (run 37001919364, consignes livrées). **Rien de cela n'a été mesuré sur le Galaxy.**

Ouvert, à trancher par la recette (scénario L de `docs/RECETTE-MEGA-BETA.md`) :

- **GPU** : le mode Automatique essaie le GPU et le vérifie par une génération réelle ; son
  comportement sur le Snapdragon 8 Elite n'a jamais été observé. Le repli CPU est sûr, y compris
  si le processus meurt pendant l'essai.
- **Temps sur le téléphone** : la préparation de la conversation (~700 jetons de préface) prend
  ~6 s sur le processeur de CI ; un premier message envoyé avant qu'elle finisse l'attend.
- **Profil modifié** (douleur, séance, mesure enregistrée) : la préface change, la conversation
  du modèle est reconstruite au message suivant (préface + 4 derniers échanges), donc ce message
  est plus lent que les autres.
- **Formulation du modèle** : il lui arrive de dire « ces douleurs » sans nommer les zones, ou de
  terminer par une question générale ; les faits restent ceux du moteur (« Voir pourquoi »).
- **Gemma 4 E2B n'a pas d'empreinte épinglée dans le code** : elle est vérifiée à l'installation
  contre celle publiée par le dépôt, comme Ministral en 0.41.
- **app-ui** n'est compilable qu'en CI : l'écran de conversation, les Paramètres → Assistant / IA
  et le tour tenu par le modèle de vue n'ont été validés que par le gate (tests Robolectric).

## Cycle 0.41 — le 401 était dans le catalogue, pas dans le code

**Constat physique sur la 0.40.0 installée** : refus **HTTP 401** au téléchargement du modèle,
sélection qui ne correspondait pas au bouton d'installation, commandes inaccessibles à l'écran,
aucun chemin qui aboutisse.

### La cause du 401, mesurée et non supposée

`huggingface.co` est hors de la politique d'égress de l'environnement de développement : l'accès
réel ne pouvait être mesuré que depuis un runner CI. C'est ce qu'a fait
`tools/probe_model_access.py` (workflow `diagnostic-modeles.yml`), le 2 octobre 2026 :

| entrée du catalogue | dépôt | porte | poids, requête anonyme |
| --- | --- | --- | --- |
| `gemma4-e4b` | gemma-4-E4B-it-litert-lm | libre, apache-2.0 | **206**, 3 659 530 240 |
| `gemma4-e2b` | gemma-4-E2B-it-litert-lm | libre, apache-2.0 | **206** |
| `gemma3-1b-it` | **Gemma3-1B-IT** | **`gated=auto`, licence gemma** | **401** |
| `qwen3-0-6b` | Qwen3-0.6B | libre, apache-2.0 | **404** — nom de fichier inexistant |

**L'entrée qui rendait 401 était celle que le catalogue recommandait en premier essai.** La
bannière de l'écran Assistant proposait `LocalModels.recommended`, c'est-à-dire Gemma 3 1B : le
seul dépôt du lot derrière une porte d'autorisation. Les trois autres sont libres — c'était
précisément le plus petit qui était fermé, et aucune fiche produit ne le disait.

Le dépôt exige un compte Hugging Face et l'acceptation de la licence Gemma. Ce produit installe
son modèle **sans compte ni jeton** : c'est une propriété voulue, et un jeton embarqué dans l'APK
serait un secret publié. L'entrée est donc marquée non installable, et conservée au catalogue comme
exclusion nommée — la supprimer permettrait de la réintroduire.

`Qwen3-0.6B` déclarait `qwen3_0.6b_q4_block32_ekv1280.litertlm`, qui n'existe pas dans ce dépôt :
le nom avait été écrit d'après la convention d'un autre dépôt. Les fichiers réels sont
`Qwen3-0.6B.litertlm` et `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm`.

### Les deux défauts d'écran, et pourquoi aucun parcours ne pouvait aboutir

**Le panneau d'outils n'avait ni poids ni défilement.** Il vivait dans un `Column(fillMaxSize)`
partagé avec un fil de conversation pondéré. Son contenu — cinq candidats, leurs détails, la
surface d'erreur, les boutons — dépasse l'écran d'un téléphone, et **tout ce qui dépassait était
définitivement hors d'atteinte**. Le bouton d'installation est en bas. Il défile désormais, avec
une part d'écran bornée.

**La sélection avait deux sources de vérité** : `chosenId`, tenue par l'écran, et `runtime.card`,
relue du disque sans rien signaler. Dès que la sélection changeait ailleurs — la bannière
« essayer ce modèle » appelle aussi `select()` — le point « ● » marquait une ligne et le bouton
installait l'autre. `selected` est maintenant un `StateFlow`, source unique.

### Le modèle est choisi parce qu'il a été exécuté

`tools/measure_model_capability.py` (workflow `mesure-modele.yml`) exécute un candidat sur les
**instructions de production** de ce projet et sur la batterie imposée :

| candidat | score |
| --- | --- |
| **Ministral 3 3B Instruct** (2,34 Go, apache-2.0) | **11/16** |
| Qwen 3 0.6B (345 Mo, apache-2.0) | 7/16 |

Ministral devient le recommandé. Vérifié sur sa sortie réelle : il converse en français, reprend le
chiffre du moteur sans le refaire, rend un JSON valide, appelle `create_running_goal` avec
`distance_m = 23000`, transmet « la hanche **et** l'épaule gauche » en **deux** `report_pain`,
conserve le référent d'un tour à l'autre, sollicite le moteur sur « adapte ma séance » sans créer
d'objectif parasite, et n'enregistre aucun objectif quand on l'interroge sur une performance.

**Ce que cette mesure ne couvre pas, et il faut le lire avant de conclure quoi que ce soit.** Elle
s'est faite en **GGUF via llama.cpp sur un processeur x86**, parce que LiteRT-LM ne publie **aucun
binaire Linux** — vérifié : macOS arm64 et iOS seulement — et que les runners macOS facturent au
décuple. Ce fichier `.litertlm` **n'a jamais été ouvert par LiteRT-LM**, et la quantification du
GGUF mesuré n'est pas celle du `.litertlm`. **Ce n'est pas une mesure du Galaxy.**

C'est le premier point que la recette sur appareil doit trancher. Si le moteur refuse de s'ouvrir,
**Gemma 4 E2B est le repli nommé** : même famille et même producteur que E4B, donc la compatibilité
du moteur y est la plus probable du catalogue, au prix d'une compétence non mesurée.

### L'empreinte se vérifie toute seule

L'application affichait 64 caractères hexadécimaux et demandait de les comparer à ceux d'une page
web, sur un téléphone. Personne ne fait cela : c'était une signature en blanc déguisée en contrôle
d'intégrité.

Mesuré : l'API du dépôt publie `lfs.sha256` pour chaque fichier. `RemoteModelFile` la lit, et
l'installation la vérifie **automatiquement**. Aucune question n'est posée. Le repli sur
confirmation manuelle ne subsiste que pour un dépôt qui ne publie rien.

Ce que cette empreinte prouve : le fichier reçu est **celui que le dépôt annonce** — contre une
coupure, une troncature, un fichier de remplacement. Ce qu'elle ne prouve pas : que le dépôt soit
digne de confiance, puisqu'elle vient du même hôte. C'est strictement mieux qu'une comparaison à
l'œil, et ce n'est pas présenté comme plus.

### Un défaut trouvé en lisant la sortie du modèle, pas par une assertion

Sur « Adapte ma séance », le modèle émettait un `report_pain` recopiant la douleur déjà présente
dans le profil envoyé en contexte. À chaque tour. Le journal se serait rempli d'entrées que
personne n'a dites.

Le prompt disait déjà « report_pain : NOUVEAU signalement » — insuffisant, et c'était prévisible :
une règle de données appartient au moteur, pas à une consigne. Un `report_pain` est désormais refusé
si le message ne contient **aucun** vocabulaire de douleur **et** ne nomme **pas** la zone. La double
condition protège les signalements réels : « mal au tendon d'Achille » passe par « mal », « mon
genou me tire » par « genou ». Perdre un signalement serait pire que d'en garder un de trop — le
moteur adapterait autour d'une zone en programmant l'autre.

Le modèle écrivait aussi « **le moteur estime que** […] il te faudrait environ 10 à 12 semaines ».
C'est pire qu'inventer un délai : c'est l'attribuer au moteur, qui n'a rien dit. Deux règles ajoutées
au prompt de conversation.

### Mes propres erreurs de ce cycle, puisqu'elles ont coûté du temps

- **Mon instrument de mesure a sous-noté le modèle.** Il envoyait `calcul_du_moteur` là où
  l'application envoie `calcul_verifie`, exigeait la typographie « 1 h 08 » en refusant « 1 heure 8
  minutes et 15 secondes » — la bonne réponse — et comptait une clôture Markdown comme un échec
  alors qu'`AssistantPlanEnvelope` extrait le premier objet équilibré. **Trois des cinq « échecs »
  étaient les miens**, et j'ai failli signaler un défaut produit inexistant.
- **Ma sonde de droits CI s'est relancée 196 fois en six minutes.** Créer une référence de tag *est*
  un événement `push`, et le filtre `paths` ne protège pas : sur un push de tag il est évalué sur
  les fichiers du commit pointé. Loi VIII points 16 à 20 et
  `tools/check_workflow_self_trigger.py` ferment la classe.
- **Deux de mes tests confondaient des règles.** « Le recommandé doit coûter trois fois moins que
  le défaut » était un facteur arbitraire qui interdisait de recommander un modèle choisi pour sa
  compétence. Et une donnée de test — « Déclaration multiple » — était un libellé que personne ne
  tape.

### La bêta 0.41.0 est publiée et vérifiée

[v0.41.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.41.0-beta), publiée le
2 octobre 2026 à 02:25 UTC.

| | |
| --- | --- |
| Tag | `v0.41.0-beta` → `e4769ec65086afe6efc9563ee00c338e9b5beb73` |
| APK à installer | `Programme-Sport-0.41.0-a-installer.apk` — **le seul APK** |
| SHA-256 | `6bb6a5a448bd1168ae31f60ed98b0c3c814808f5266e139ee6a9592c9fc29078` |
| versionName / versionCode | `0.41.0` / `51`, lus dans le manifeste binaire publié |
| applicationId | `com.programmesport.adaptive.preview` |
| Certificat | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` — clé historique |
| Gate complet | [36953328903](https://github.com/paulhug/programme-sport/actions/runs/36953328903) **vert** sur `e50cc51` |
| Build signé | [36954831470](https://github.com/paulhug/programme-sport/actions/runs/36954831470) |

L'APK a été téléchargé, haché, dézippé, son certificat extrait et son manifeste binaire décodé :
ces lignes sont des vérifications, pas des recopies de notes de publication.

Le gate complet était vert sur `e50cc51` ; le commit livré ajoute la documentation de ce cycle et
le passage de version 0.40.0/50 → 0.41.0/51. Le build signé recompile, relint et revérifie
l'identité de l'APK sur le commit exact, donc ce delta est couvert.

### Le run du build signé est ROUGE, et la livraison est pourtant bonne

Il faut le dire clairement plutôt que de le laisser inquiéter : **mon propre pas de vérification a
crié au loup.**

Il lisait `targetCommitish` de la Release et le comparait au commit construit. Or, quand la Release
est créée sur un tag qui **existe déjà** — ce que ce workflow fait, et délibérément, parce que c'est
le tag qui porte la provenance — GitHub remplit `targetCommitish` avec la branche par défaut
(`main`) et ignore ce champ. Il ne décrit alors plus rien.

Le tag, lui, pointe exactement sur `e4769ec`. Vérifié par l'API. La provenance est juste.

Corrigé pour les prochaines livraisons : le contrôle relit le **tag**, vérifie que la Release y est
attachée, et compte les APK pour imposer la règle « un seul APK utilisateur ». Un garde-fou qui
crie au loup sera affaibli au cycle suivant par quelqu'un qui voudra du vert ; le réparer vaut mieux
que l'assouplir.

### Ce qui reste à faire, et vous seul le pouvez

Dérouler la recette sur le Galaxy. `release_go` reste **`false`** : rien de ce qui précède n'a été
constaté sur l'appareil.

## Ce que le cycle 0.40 a corrigé

### Le constat physique : « Repli déterministe · modèle non installé »

Le badge disait vrai. Ce qu'il ne disait pas, c'est pourquoi l'application se trouvait dans cet
état ni comment en sortir — et aucune des trois causes n'était dans un modèle.

- **Le téléchargement mourait avec la composition.** Il vivait dans le
  `rememberCoroutineScope()` d'une carte placée dans un panneau repliable de l'écran Assistant.
  Replier le panneau ou quitter l'écran annulait 3,66 Go en cours, sans un mot. La portée vit
  désormais dans l'application ; quitter l'écran ne fait plus rien, et un téléchargement
  interrompu est retrouvé et repris au démarrage suivant.
- **Tous les échecs rendaient la même phrase.** 404, coupure réseau, disque plein, reprise
  refusée, empreinte fausse : cinq `require` sans message, donc un seul écran indifférencié.
  Chaque refus porte maintenant une phrase qui nomme sa cause.
- **Le nom du fichier était une certitude invérifiable depuis cet environnement.** L'appareil
  demande au dépôt sa liste réelle et choisit dedans ; le nom déclaré est devenu une préférence.

### Trouvés pendant le cycle, non signalés par la recette

- Le sélecteur de modèles de la 0.39 **n'indiquait pas lesquels étaient installés** : choisir
  une autre entrée éteignait l'Assistant conversationnel en silence, alors que le modèle
  précédent était toujours sur l'appareil.
- **« Comment courir un 10 km en 40 min ? » ne créait aucun objectif** — la forme interrogative
  n'était pas reconnue, alors que « mon objectif est 10 km en 40 min » créait l'objectif et sa
  feuille de route.
- **« m'en rapprocher » ne désignait pas l'objectif du tour précédent**, alors que c'est la
  formulation exacte du second tour que la recette impose.
- **La moitié des champs chiffrés ouvrait un clavier AZERTY complet** — nombre de séries,
  repos en secondes, distance en mètres, charge en kg, allure. Le motif correct existait
  ailleurs dans le même code depuis longtemps.
- **Le repli déterministe renvoyait à la formulation** (« Reformulez ») alors que la cause était
  connue : aucun modèle installé.
- **Aucune conversion distance/durée/allure n'était calculée** : « combien de temps pour 15 km à
  4:33/km ? » partait au modèle, qui se trompe d'une façon qu'aucun garde-fou ne rattrape.
- **Demander une fenêtre plus large que celle du fichier de modèle empêche le moteur de
  démarrer**, et le symptôme s'affichait « moteur non démarré » — indiscernable d'une mort
  mémoire.

### Livré

- Le catalogue descend à **312 Mo** (Qwen 3 0.6B) ; le candidat recommandé pèse **557 Mo**
  (Gemma 3 1B), contre 3,4 Go jusqu'ici.
- Une bannière permanente tant qu'aucun modèle n'est installé, avec le candidat le moins cher à
  essayer et la progression en cours.
- `PaceQuestions` : les conversions sont exactes et, quand un modèle répond, le chiffre lui est
  joint comme fait vérifié.

## La bêta 0.40.0 est publiée — et la cause du blocage n'était aucune de celles annoncées

**Publiée le 1er octobre 2026 à 23:25 UTC** :
[v0.40.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.40.0-beta).

| | |
| --- | --- |
| Tag | `v0.40.0-beta` → `dc30f0b679acf1b7a686b7afb6f9da246baa35f1` |
| `targetCommitish` de la Release | `dc30f0b679acf1b7a686b7afb6f9da246baa35f1` |
| APK à installer | `Programme-Sport-0.40.0-a-installer.apk` — **le seul APK** de cette Release |
| SHA-256 | `d9f2f35162dfb93af85980a9dd67be17488b7b06fbef3dbe81b87cda5af935d4` |
| versionName / versionCode | `0.40.0` / `50`, **lus dans le manifeste binaire publié** |
| applicationId | `com.programmesport.adaptive.preview` |
| Certificat | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` — clé historique, **lue dans l'APK téléchargé** |
| Run | [36939694710](https://github.com/paulhug/programme-sport/actions/runs/36939694710) (run 37) |

Les trois dernières lignes ne sont pas recopiées des notes de publication : l'APK a été
téléchargé, haché, dézippé, son certificat extrait et son manifeste binaire décodé. Une note de
Release est une affirmation ; une empreinte calculée sur le fichier servi est une vérification.

### La cause réelle : le commit visé, pas le jeton

Une sonde de vingt secondes a croisé deux variables — le **nom** de la référence et le **commit**
visé — avec les deux jetons disponibles. Résultat identique pour les deux :

| nom de la référence | commit visé | résultat |
| --- | --- | --- |
| `sonde-…` | tête de la réf exécutée | **201** |
| `sonde-…-beta` | `dc30f0b` | **403** |
| `v0.0.0-sonde-…` | tête de la réf exécutée | **201** |
| `v0.40.0-beta-…` | `dc30f0b` | **403** |

Les mêmes huit essais rejoués **après** la publication rendent **201 partout** : voir plus bas,
c'est ce qui empêche de clore le mécanisme.

Le nom n'y est pour rien. Le jeton n'y est pour rien. **Créer une référence qui pointe vers un
commit autre que la tête de la référence exécutée est refusé**, et l'en-tête de la réponse dit
pourquoi :

```
x-accepted-github-permissions: contents=write; contents=write,workflows=write
```

`workflows=write` **n'existe pas** parmi les permissions attribuables au jeton d'Actions. Ce
n'était donc pas une permission mal réglée mais une permission inattribuable, et aucun réglage du
dépôt ne pouvait débloquer ce chemin — ce qui condamnait d'avance les trois premiers diagnostics.

**Le mécanisme exact, en revanche, n'est pas entièrement établi, et il faut le dire.** Une
troisième mesure, prise après la publication, rend **201 sur les huit essais**, y compris ceux qui
visent `dc30f0b`, avec les deux jetons. La seule chose qui ait changé entre-temps est que
`v0.40.0-beta` existe désormais **à** `dc30f0b`.

L'explication la mieux soutenue par les trois mesures est donc : la permission `workflows=write`
est exigée quand la référence créée exposerait, **à sa pointe**, des définitions de workflow qui
ne sont pas déjà à la pointe d'une référence existante. Avant la publication, aucune référence ne
pointait `dc30f0b` et ses `.github/workflows/` différaient de ceux de la tête de branche ; depuis,
le tag les expose, et créer une référence de plus n'introduit rien.

C'est une inférence cohérente avec tout ce qui a été mesuré, pas une certitude : GitHub ne
documente pas cette règle à ce niveau de détail, et je n'ai pas isolé le cas « commit ancien dont
les workflows sont identiques ». Ce qui est **mesuré**, et suffit à agir, est plus simple : le
commit visé était la variable discriminante, et construire sur une référence dont la pointe est ce
commit lève le refus.

### Le contournement, qui ne demande rien à personne

Une branche `beta/v0.40.0-source` a été créée **à `dc30f0b`**, et le build a été lancé sur cette
référence. La tête de la référence exécutée devient alors le commit construit : tagger ce commit
n'introduit plus aucune divergence de workflow, et la publication passe.

Effet de bord heureux : la définition de workflow utilisée est celle de `dc30f0b` elle-même,
c'est-à-dire exactement celle que le gate 145 avait validée.

C'est aussi, rétrospectivement, pourquoi la 0.39.0 avait été publiée sans encombre le
22 septembre : elle taggait la tête de sa branche. J'avais relevé cette coïncidence et j'en avais
tiré le mauvais mécanisme.

### Quatre diagnostics, trois faux, et ce que cela a coûté

| # | Cause affirmée | Sort |
| --- | --- | --- |
| 1 | « Vérifier **Workflow permissions** » | **faux.** Le réglage a été activé, le refus est resté identique — et il ne pouvait pas en être autrement : la permission exigée n'est pas attribuable à ce jeton. |
| 2 | « `gh release create --target` sur un commit qui n'est plus la tête » ([cli/cli#9514](https://github.com/cli/cli/issues/9514)) | **faux sur le mécanisme, juste sur l'indice.** Le refus tombe un appel plus tôt. Mais « ce n'est pas la tête » était bien la variable discriminante. |
| 3 | « Le compte est restreint pour facturation » | **vrai au run 34 seulement**, et éteint depuis. Ce n'était pas la cause du 403. |
| 4 | « Le jeton n'a pas `contents: write` » | **faux.** Mesuré : les deux jetons créent une référence en 201. |

**Le secret `RELEASE_TOKEN` n'était pas nécessaire.** Je l'ai demandé sur la foi du diagnostic
n° 4, qui était faux. Il fonctionne, il ne gêne pas, et le workflow continue de l'utiliser s'il
existe — mais il n'a rien débloqué, et un jeton personnel qui ne sert à rien est une surface
d'attaque gratuite : **le révoquer est le choix propre**
(`https://github.com/settings/personal-access-tokens`). Le workflow retombe alors sur le jeton
d'Actions, qui suffit par le chemin ci-dessus.

### Ce que ces quatre erreurs ont en commun

Chacune expliquait tous les faits connus au moment où je l'ai écrite. Aucune n'a été mesurée
avant d'être affirmée. Ce qui a tranché n'est aucun raisonnement : c'est une sonde de vingt
secondes qui a fait varier **une variable à la fois**, et un en-tête HTTP que je ne lisais pas.

La première version de cette sonde ne lisait que le code de réponse et deux en-têtes, pas le
**corps**. C'est le corps et l'en-tête `x-accepted-github-permissions` qui portaient la réponse.
Ne pas lire une source disponible est exactement la faute que la sonde existait pour corriger.

### Incident : la sonde s'est relancée elle-même, 196 fois

Déclenchée par `on: push` avec un filtre `paths`, elle créait des références de tag — **et créer
une référence de tag EST un événement `push`**. Chaque essai relançait donc la sonde. 196 runs en
six minutes.

Le filtre `paths` n'a rien retenu, et c'est le point raisonné au lieu d'être mesuré : sur un push
de tag, `paths` est évalué sur les fichiers du commit pointé, pas sur ceux du push. Le fichier de
la sonde faisait partie de ce commit.

Deux faits utiles en sont sortis :

- **La protection anti-boucle de GitHub ne couvre pas les jetons personnels.** Les références
  créées par le jeton d'Actions ne déclenchaient rien ; celles créées par `RELEASE_TOKEN`
  déclenchaient un run. Toutes les branches de tête des runs de la boucle portent `-secret-`.
- **Une mesure prise pendant sa propre inondation ne vaut rien.** À 23:03 la sonde rendait
  201/403 ; à 23:07, après des centaines d'écritures, elle rendait 403 partout, témoin compris.
  J'ai failli lire ce second résultat comme un fait. Le seul exploitable est celui du run 9,
  pris avant la saturation.

Dégâts : aucun. Chaque référence jetable était supprimée par la sonde elle-même ; le dépôt
compte ses 17 références attendues, aucune `sonde` ni `diagnostic` résiduelle, et les Releases
0.36 à 0.39 sont intactes. Le déclencheur `push` a été retiré.

### Correction : l'APK est reproductible au bit près

Ce fichier affirmait qu'une reconstruction ne serait pas identique, l'horodatage de signature
changeant l'empreinte. **C'est faux pour ce build** : l'APK publié par le run 37 porte
exactement l'empreinte `d9f2f351…` déjà observée au run 32. L'empreinte du run 32 était donc
utilisable, contrairement à ce qui était écrit ici.

### Le garde-fou qui manquait, et qui a servi

Le run 35 s'était terminé **vert sans rien publier** : le pas de vérification finale acceptait
« l'artefact de run existe » comme preuve de livraison alors qu'une Release était demandée.
Corrigé — et c'est ce garde-fou qui a fait échouer le run 36, rendant le problème visible au lieu
de le laisser passer pour un succès. Un run vert qui ne livre rien est pire qu'un rouge.

### Le ménage des artefacts

2,24 Go → **1,13 Go**, 129 → 112 artefacts : 17 artefacts d'APK périmés (0.30 à 0.36, plus trois
copies des APK signés 0.37/0.38/0.39 déjà joints à leurs Releases — vérifié avant suppression).
Aucune preuve de gate touchée. Utile en soi ; ce n'était pas le blocage.

### Reste à faire, et vous seul le pouvez

**Rien pour publier.** La bêta est en ligne. Ce qui reste est la recette physique sur Galaxy —
`docs/RECETTE-MEGA-BETA.md`, scénarios **I et J d'abord** — et, si vous le souhaitez, la
révocation du secret `RELEASE_TOKEN` devenu inutile.

La branche technique `beta/v0.40.0-source` existe encore, à `dc30f0b`. Elle ne sert plus à rien
une fois le tag posé : le tag retient le commit. Elle n'a pas été supprimée parce que supprimer
une référence du dépôt n'est pas une opération que je prends seul — dites-le et elle part.

## Un gate rouge dont le code était juste

Le gate 144 a été rendu **rouge par son dernier pas** alors que la validation était verte de
bout en bout : `BUILD SUCCESSFUL in 17m 36s`, tous les tests, Lint, les dix contrôles statiques
et les tests d'outillage. Le message est `Artifact storage quota has been hit`.

Le téléversement ne décide donc plus du verdict du gate : un plafond de stockage ne peut plus
faire passer une validation verte pour un échec. L'étape reste visible, et son échec est
désormais **écrit dans le journal** au lieu de disparaître.

## Ce que le cycle 0.40 n'a pas pu vérifier — et c'est l'objet de la recette

Tout ce qui demande l'appareil. Cet environnement n'exécute aucun modèle, ne rend ni ne
photographie l'application, et n'atteint ni `huggingface.co`, ni `dl.google.com`, ni
`developer.samsung.com`.

- **Une installation de modèle aboutit-elle ?** Scénario I. C'est le seul résultat qui compte
  de ce cycle : tout le reste de l'Assistant en dépend.
- **Les sept messages imposés.** Scénario J. Le badge moteur doit nommer le modèle installé.
- **Le crash P0 est-il réellement mort ?** Scénario A — corrigé au cycle 0.39, **toujours non
  confirmé sur appareil**, la recette de cette bêta n'ayant pas eu lieu.
- Chauffe, mémoire réelle (RSS/PSS), Health Connect réel, Doze, arrêt forcé, Play Protect.
- **La refonte visuelle est-elle perceptible ?** Toujours la seule chose qu'aucun cycle ne peut
  instruire depuis ici.

## Limites connues, non traitées dans ce cycle

- **Le comparatif n'a pas de Qwen à une taille utilisable.** Ce serait le candidat le plus
  intéressant qui manque : une autre famille, à une taille qui tienne la conversation. La
  recherche de ce cycle confirme `litert-community/Qwen3-0.6B` et `Qwen3-8B` par leur URL, pas
  le 1.7B ; l'inscrire aurait mis dans l'application un bouton rendant un 404.
- **`SyncRunOutcome.NEEDS_REVIEW` n'est pas exercé par le bouton « Vérifier maintenant ».** Les
  six autres issues le sont. Le produire demanderait de semer l'état de synchronisation
  chiffré ; la correspondance elle-même est testée en pur et le pipeline de relecture a ses
  propres tests. Coût élevé, gain faible.
- **Le téléchargement n'a pas de service de premier plan.** Le manifeste retire délibérément
  `FOREGROUND_SERVICE`. Avec un modèle de 557 Mo, une portée de processus suffit et coûte zéro
  autorisation nouvelle. Si la recette montre des installations tuées en arrière-plan, c'est là
  qu'il faudra revenir.
- **La variante déclarée pour Gemma 4 E2B est la variante « gpu » du dépôt**, alors que le
  moteur s'exécute sur le processeur. S'il refuse de s'ouvrir, c'est la première piste — et
  Gemma 3 1B est le candidat à essayer à la place.

## Cycle 0.39 — historique

Publiée le 22 septembre 2026 : [v0.39.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.39.0-beta),
APK `Programme-Sport-0.39.0-a-installer.apk`, empreinte
`63d310a1cbf48e6aa0021e5c288cc28dff2566f1cb6e347b4579eb371b0849f0`, depuis le commit
`dbac9bff137dbf4e73ddbf0145a61f569c426b28`. **Jamais recettée sur appareil.**

## Ce que le cycle 0.39 a corrigé

### P0 de la bêta 0.38 — l'application se fermait sur « Vérifier maintenant »

Cause racine vérifiée dans le code, et deux défauts superposés. « sync_run » n'était pas
déclaré dans `Journal.kinds`, donc `Repository.append` refusait l'écriture du compte rendu par
`require(Journal.validate(…).isEmpty())` ; et l'action vivait dans un `scope.launch` de
composition que rien ne protégeait, donc l'exception atteignait le fil principal. Corrigé des
deux côtés : le `kind` est déclaré et validé, et toute action d'écran passe désormais par une
frontière qui produit un message au lieu d'une fermeture.

Deux contrôles statiques ferment la famille : `tools/check_journal_kinds.py` (tout `kind`
écrit doit être déclaré) et, pour un sujet voisin, `tools/check_cloud_activation.py`.

### Trouvés pendant le cycle, non signalés par la recette

- Une source Health Connect qui lève une exception était consignée « source indisponible » ;
  et quand une autre lecture tenait le verrou, le centre consignait « indisponible » sur une
  source que personne n'avait regardée. Les deux sont corrigés, et le renoncement est devenu
  observable (`HealthImportState.skipped`).
- Le bouton « Synchroniser Health Connect » de l'écran Aujourd'hui annonçait
  « Synchronisation terminée » après une simple actualisation — le faux succès corrigé au
  cycle 0.38, survivant dans un second écran. Retiré.
- Le format **FIT** était annoncé à quatre endroits sans qu'aucun analyseur n'existe.
- L'écran cloud offrait un plafond de dépense réglable dont rien ne lisait la valeur.

### Livré, demandé depuis plusieurs cycles

- **Mesures modifiables et supprimables à l'unité** (ouvert depuis le cycle 0.35).
- **Historique de synchronisation** : une source garde ses vingt dernières tentatives.
- **Modèle local interchangeable** et un second candidat plus léger réellement installable.
- **Contexte sportif permanent** injecté dans les deux modes de l'Assistant.

## Ce que le cycle 0.39 n'a pas pu vérifier — et c'est l'objet de la recette

Tout ce qui demande l'appareil. Cet environnement n'exécute aucun modèle, ne rend ni ne
photographie l'application, et n'atteint ni `huggingface.co`, ni `dl.google.com`, ni
`developer.samsung.com`.

- **Le crash P0 est-il réellement mort ?** Sept gestes, scénario A de la recette. C'est le seul
  résultat qui compte.
- **L'Assistant se sert-il du contexte ?** Scénario B. Le verdict est simple : redemande-t-il
  une information qu'il aurait dû avoir ?
- **Le second modèle est-il utilisable ?** Scénario C. Première comparaison chiffrée entre deux
  modèles de ce projet ; protocole complet dans `docs/MODELES-LOCAUX.md`, §5.
- Chauffe, mémoire réelle (RSS/PSS), Health Connect réel, Doze, arrêt forcé, Play Protect.
- **La refonte visuelle est-elle perceptible ?** Toujours la seule chose qu'aucun cycle ne peut
  instruire depuis ici.

## Limites connues, non traitées dans ce cycle

- **`MeasurementIntake` ne couvre pas encore l'import par lot.** La couche de vraisemblance est
  écrite, testée et branchée sur la saisie manuelle ; le cas qui l'a motivée — photographier un
  compte rendu Boditrax — demande un modèle de vision qu'aucune entrée du catalogue ne fournit
  aujourd'hui. Aucune capture, aucune extraction, aucun écran de validation par lot n'existe, et
  rien ne prétend le contraire.

- **`SyncCore` n'a toujours aucun consommateur.** Le noyau (idempotence, reprise, conflits sans
  destruction) est complet et testé ; le seul connecteur implémenté porte déjà un mécanisme
  équivalent dans son propre vocabulaire, et le réécrire serait un risque de régression pour
  aucun gain visible. Arbitrage inchangé depuis le cycle 0.37, et toujours assumé.
- **Neuf familles de données Health Connect ne sont pas lues**, dont la composition corporelle
  — le terrain des futures mesures Boditrax. Aucune autorisation Samsung n'est nécessaire pour
  cela : c'est la prochaine étape de plus forte valeur. Détail : `docs/SAMSUNG-HEALTH.md`, §5.
- **Aucune intégration Samsung directe.** Trois obstacles nommés, un seul dépendant de Samsung.
  Rien n'est simulé ; chaque ligne de la matrice porte `verifiedOnDevice = false`.
- **AICore / ML Kit GenAI n'est pas embarqué.** Le projet vérifie l'empreinte de ses 564
  dépendances et `dl.google.com` est hors politique d'égress : les empreintes de
  `com.google.mlkit:genai-*` ne sont pas calculables ici. Ce qu'il faudrait :
  `docs/MODELES-LOCAUX.md`, §4.
- **Le catalogue de modèles compte un seul candidat à empreinte épinglée.** Le second est en
  « empreinte constatée à l'installation », et l'application ne prétend pas l'avoir vérifiée.
- **Transitions et animations** : aucune. Le mouvement n'a toujours pas été abordé.
- **L'import FIT n'existe pas** et n'est plus annoncé. GPX reste réservé aux parcours, TCX aux
  activités.

## Limites de l'outillage de validation — à connaître avant de s'y fier

- **Le banc local ne compile pas `app-ui`.** `tools/local-jvm-harness/` couvre `domain-model`,
  `content` et `engine-core` en ~12 s. Toute erreur d'`app-ui`, même triviale, attend la CI :
  ce cycle en a payé un tour, sur deux références à une variable supprimée par une refonte.
  Ne **jamais** élargir son classpath « pour que ça compile ».
- **`check_compose_imports` a un angle mort par construction** : il ne surveille que les noms
  déjà importés ailleurs dans le projet. Un fichier entièrement neuf qui emploie un type
  qu'aucun autre n'importe lui est invisible. Relire à la main les imports d'un fichier
  `app-ui` neuf.
- **Aucun contrôle statique ne remplace le compilateur.** Les dix contrôles ferment des
  familles précises de défauts, pas la résolution de symboles.
- **Un contrôle statique qui identifie par nom simple doit refuser de deviner.** Deux
  énumérations homonymes faisaient signaler trois branches manquantes sur un `when` complet.
  `check_sealed_when` abandonne désormais les noms ambigus **et les annonce** : une couverture
  perdue doit se voir.
- **`check_field_keyboards` ne voit pas une grandeur sans unité dans son libellé.** « Priorité »,
  « Palier », « Séries à effectuer » lui échappent. Élargir le motif ramènerait des faux
  positifs sur des champs de recherche et des noms — un contrôle qui crie à tort n'est plus lu.
- **Un point d'injection de test se vérifie, il ne se suppose pas.** Deux tentatives de
  remplacer la source de santé de l'application ont échoué avant la bonne : une sous-classe
  nommée dans `@Config(application = …)`, jamais installée ; puis une variable posée par une
  règle, installée mais lue par un seul des deux consommateurs. Les deux dépendaient de
  l'instant où un `by lazy` était résolu. La source de toute application de test est désormais
  un **relais permanent** (`TestHealthGateway`) dont seule la réponse se règle, et la classe
  commence par un parcours sans interface qui constate le câblage.
- **L'état partagé entre classes de test produit de faux symptômes.** Les tests tournent par
  lots de quarante classes dans une même JVM ; un réglage écrit par un test survit aux
  suivants du même lot. Un test qui modifie un réglage partagé le remet comme il l'a trouvé —
  y compris un fournisseur scripté statique.

---

## Bêta 0.37.0 — ce qui avait été vérifié

Publiée le 21 septembre 2026 : [v0.37.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.37.0-beta),
un seul APK depuis le commit `424e191cbf45114b5a09f6ea5863e148dfd4b765`. Première bêta dont le
gate a prouvablement porté sur son propre arbre — les précédentes validaient
`cycle/mega-beta-90` (voir plus bas).

Sa recette a produit le résultat qui a orienté tout le cycle 0.38 : le test brut réussit, donc
le modèle fonctionne, donc la cause est en aval. Elle l'était.

## Retour de recette physique de la 0.36 — traité dans le cycle 0.37, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.36.0. Analyse complète : `HANDOFF.md`, section
« Cycle 0.37 », et `docs/DIAGNOSTIC-RUNTIME-IA-0.37.md` pour la cause racine du runtime IA.
Scénarios de recette : `docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.37 |
| --- | --- | --- |
| 1 | Le test brut du modèle échoue lui aussi, parfois avant les 90 s, avec « le processus d'inférence local s'est arrêté » | **Diagnostiqué, six causes racines corrigées, non confirmé sur appareil.** Le message identifie son origine : `onServiceDisconnected`. Ce n'est donc ni un délai ni une erreur du modèle, mais la mort du processus `:inference`. Corrections : `BIND_IMPORTANT` (le processus n'était plus prioritaire que le client), exécuteur natif dédié (le délai ne pouvait pas expirer, et le mutex restait pris — toute tentative suivante était condamnée), cache de graphe rétabli, autopsie `getHistoricalProcessExitReasons`, journaux natifs rendus audibles, rapport produit même en cas de mort du processus. |
| 2 | Impossible de distinguer les neuf hypothèses (modèle trop gros, runtime, configuration, fichier, processus tué, mémoire native, IPC, backend, lenteur) | **Corrigé dans le code, testé.** `InferenceDiagnosis.classify` rend un verdict parmi ces hypothèses, calculé à partir des mesures et non rédigé. 19 tests fixent la règle avec des chiffres réalistes. |
| 3 | Le choix de Gemma E4B n'est plus sacré : benchmarker des alternatives | **Outillage livré, une étape bloquée.** `InferenceBudget` (trois profils mémoire persistés) et `LocalModelBenchmark` (dix critères, stabilité en décompte de morts, vitesse en médiane des réussites) permettent la comparaison sur appareil. **Bloqué** : aucune seconde entrée installable, car `huggingface.co` et le dépôt Maven de Google sont hors de la politique d'égress de l'environnement de développement — aucune empreinte SHA-256 n'y est vérifiable, et en publier une non vérifiée serait une provenance fabriquée. |
| 4 | Rôle attendu du LLM : comprendre, le moteur construit | **Corrigé côté déterministe.** La phrase exemple de la recette produisait un seul signalement sur deux. `PainPhrases` lit l'énumération entière ; `AdaptedSessionRequest` porte la demande d'adaptation ; le prompt système énonce la répartition des rôles. |
| 5 | Refonte UX/UI, pas une couche de peinture | **Système de design livré, rendu non vérifié.** Le thème n'était qu'une palette : typographie, formes et densité restaient les valeurs par défaut de Material 3 — la raison pour laquelle trois recettes ont demandé une refonte et reçu des ajustements. `DesignSystem.kt` décide l'ensemble en un endroit, avec des primitives (`Metric`, `Overline`, `ListRow`, `EmptyState`, …). **Limite inchangée** : cet environnement ne peut ni rendre ni photographier l'application ; chaque décision est vérifiable dans le code, aucune n'a été jugée à l'œil. |
| 6 | « Programmes » et « Programmes d'objectifs » semblent redondants | **Corrigé.** Audit d'abord : ce ne sont pas des doublons, mais aucun n'est nommé pour ce qu'il fait, et un troisième usage n'était jamais appelé programme. Défaut de taxonomie, pas de modèle de données — aucun changement de schéma. `TrainingPrograms` nomme les trois familles ; un objectif porté par un programme n'est plus listé deux fois. |
| 7 | Peu de progrès perceptible sur la synchronisation | **Noyau livré, transport toujours bloqué.** `SyncCore` (idempotence, reprise, conflits sans destruction, état lisible) est commun à toute source. `ConnectorRegistry` nomme le blocage exact de chaque source indisponible. `HealthSynchronizer` n'est pas migré : composant qui fonctionne et largement testé, le réécrire dans ce cycle aurait été un risque de régression pour aucun gain visible. |
| 8 | « Plus » reste une liste de grosses cartes | **Corrigé.** Lignes compactes (`ListRow`) au lieu de cartes ; une carte annonce une surface propre, une entrée de menu n'est pas cela. |
| 9 | Diagnostics : deux niveaux demandés | **Corrigé.** `developerDiagnosticsEnabled` sépare l'interface normale du mode développeur ; les diagnostics restent entiers mais ne débordent plus. |
| 10 | Release : trois fichiers identiques | **Corrigé.** Un seul APK, `Programme-Sport-<version>-a-installer.apk`, nommé pour ce qu'il est ; les preuves d'intégrité restent séparées. |

Aucun de ces points n'est déclaré résolu sur la seule foi du code tant qu'il n'a pas été confirmé
sur Galaxy physique. **`release_go=false`.**

---

Version précédemment **publiée** : **0.36.0/code46** —
[Release v0.36.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.36.0-beta),
source `ad93875`, SHA-256 `34acbd016aa23ab9e141b4d606e82914065483da5a3beb90d3c266aa7010a4d0`.
Provenance complète dans `HANDOFF.md`. La 0.35.0/code45 (`v0.35.0-beta`) reste disponible comme
version précédente publiée.
Statut global : **`release_go=false`**. Le cycle 0.36 traite les points ouverts par le retour de
recette Galaxy sur la 0.35 (tableau ci-dessous, colonne « Traité dans le cycle 0.36 ») ; aucun
n'est déclaré résolu sur la seule foi du code tant qu'il n'a pas été confirmé sur Galaxy physique.

## Retour de recette physique de la 0.35 — traité dans le cycle 0.36, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.35.0 : les deux points bloquants du cycle précédent
restaient ouverts — « comment tu vas ? » et une question de douleur produisaient toujours
`Repli déterministe · délai dépassé`, et Paramètres/Plus restaient fonctionnels sans être la
refonte haut de gamme demandée. Analyse complète : `HANDOFF.md`, section « Cycle CLOS —
0.36.0/code46 ». Scénarios de recette : `docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.36 |
| --- | --- | --- |
| 1 | Diagnostiquer Gemma via l'Assistant ne dit pas si le modèle ou le pipeline est en cause | **Corrigé dans le code, testé, non confirmé sur appareil.** Nouveau smoke test isolé (`RawInferenceMetrics`/`RawInferenceReport`, `NativeInferenceEngine.rawInfer`), atteignable depuis Paramètres → Assistant et IA : invite brute → moteur natif, sans parseur déterministe ni journal, budget de 90 s, mesure chargement/génération/motif exact de terminaison/réponse brute/jetons estimés/RAM et PSS avant-après-pic. Ne tranche pas lui-même entre garder ou remplacer Gemma — fournit le résultat factuel dont la prochaine recette a besoin pour trancher. |
| 2 | UX/UI encore trop proche d'un outil technique | **Partiellement traité, honnêtement limité (même limite que le cycle 0.35).** Badge moteur masqué par défaut (`assistantDiagnosticsVisible=false`) ; feuille « Plus » regroupée par catégorie au lieu de neuf destinations à poids égal ; six actions par objectif repliées derrière « Autres actions ». Un système de design cohérent appliqué globalement (typographie, densité par écran, animations) n'a pas été tenté : cet environnement de développement ne peut toujours ni rendre ni photographier l'application. |

## Retour de recette physique de la 0.34.0 — traité dans le cycle 0.35, à reconfirmer sur Galaxy

Constats après essai sur Galaxy de la 0.34.0. Chaque point a une correction dans le code de ce
cycle ; **aucun n'est confirmé sur appareil**. Analyse complète : `HANDOFF.md`, section
« Retour de recette physique 0.34.0 » et « Cycle 0.35 ». Scénarios de recette :
`docs/RECETTE-MEGA-BETA.md`.

| # | Constat | Traité dans le cycle 0.35 |
| --- | --- | --- |
| A | Gemma : « moteur interrompu » puis « délai dépassé » | **Cause de la mort du processus toujours non établie** — aucun accès à un appareil réel pour l'instrumenter. Traité autrement : `Settings.localAssistantEnabled` fait de l'IA locale un choix explicite plutôt qu'un mode qui échoue silencieusement ; désactivée, aucune tentative de démarrage n'a lieu et le moteur déterministe répond seul (point C ci-dessous comblant l'essentiel de la valeur conversationnelle perdue). |
| B | 23 km en 1 h 45 → 4:34/km compris | Déjà confirmé sur appareil en 0.34.0 ; aucune régression attendue (non retouché ce cycle). |
| C | Question de suivi (6:00/km → objectif) non comprise | **Corrigé dans le code, testé, non confirmé sur appareil.** `FollowUpQueries` résout « cet objectif » depuis l'état réel (l'objectif de course actif le plus récemment modifié), répond par un calcul d'allure sans dépendre du modèle. |
| D | Pas de véritable espace Paramètres | **Corrigé.** `SettingsScreen`, atteignable depuis « Plus » en un tap, six sections extensibles (Apparence, Assistant et IA, Intégrations, Gestion des données, Diagnostics bêta, Informations). L'ancien chemin reste accessible, rien n'est supprimé. |
| E | Gestion incomplète objectifs/programmes | **Corrigé.** Suppression de programme ajoutée (même mécanisme que la suppression d'objectif déjà en place) ; objectifs enfants conservés et rendus indépendants. Modification/pause/archive existaient déjà. |
| F | Réinitialiser les données de test | **Reconnu, non changé.** `vm.reset()` reste la seule remise à zéro complète, désormais atteignable depuis Paramètres → Gestion des données. La suppression individuelle d'un objectif ou d'un programme de test (point E) couvre le cas d'usage principal sans affaiblir la protection de l'effacement complet. |
| G | Apparence : Système / Clair / Sombre | **Corrigé.** Libellé « Suivre l'appareil » renommé « Système » (dans le nouveau réglage direct de Paramètres et dans les Préférences avancées) ; réglage désormais accessible en un tap. |
| H | Chantier UX/UI global demandé | **Partiellement traité, honnêtement limité.** Échelle d'espacement plus généreuse appliquée aux primitives partagées (`Panel`/`Page`, donc la quasi-totalité des écrans) ; diagnostic moteur rendu secondaire/activable ; Paramètres allégé de son propre texte explicatif. Une refonte visuelle plus profonde (typographie, densité par écran) n'a pas été tentée : cet environnement de développement n'a aucun moyen de rendre ou photographier l'application pour vérifier un résultat visuel avant de le livrer. |

**Audit complémentaire du cycle 0.35, hors des huit points ci-dessus** : les signalements de
douleur n'avaient aucune suppression (seulement une modification) — corrigé sur le même modèle que
E. Les mesures/observations (poids, etc.) restent créables mais toujours ni modifiables ni
supprimables après coup : identifié, non traité dans ce cycle (portée déjà large), signalé comme
point de reprise dans `HANDOFF.md`.

---

## Statut des dix points du retour Galaxy sur la 0.33.0 (20 septembre 2026)

Diagnostic complet et causes racines : `docs/DIAGNOSTIC-RECETTE-0.33.md`. Les dix points se
ramènent à six défauts structurels ; « corrigé » signifie ici *corrigé dans le code et vérifié
par le gate CI*, jamais *confirmé sur appareil*.

| # | Point | État | À vérifier en recette |
| --- | --- | --- | --- |
| 1 | Gemma installé mais non utilisé | Cause racine trouvée et corrigée : le garde mémoire exigeait 4 002 Mio disponibles en se fondant sur la **taille du fichier** de poids, que LiteRT-LM mappe au lieu de l'allouer. Politique recalibrée et testée. | **Le badge sous chaque réponse doit afficher « Gemma local ».** S'il affiche « Repli déterministe », il en donne désormais la raison exacte : c'est cette raison qu'il faut relever. |
| 1b | Diagnostic du moteur | Ajouté : moteur, modèle, raison du repli et latence, persistés par échange. | Que le badge soit lisible et que la raison affichée corresponde au comportement constaté. |
| 2 | Clavier masquant le fil | Corrigé : insets IME consommés (edge-to-edge imposé par targetSdk 37). | Saisie multi-lignes, clavier Samsung **et** Gboard, rotation, reprise du défilement manuel. |
| 3 | Layout cassé, « Outils » vertical | Corrigé : navigation ramenée à 5 destinations, actions secondaires en menu de débordement, barre supérieure allégée. | Largeur réelle du Galaxy, et au moins une autre taille d'écran. |
| 4 | Fil affichant des reçus et doublons | Corrigé : réponse en langage naturel d'abord, reçu replié, salutation émise une seule fois. | Que les réponses se lisent comme une conversation, y compris après réouverture d'un fil. |
| 5 | « 23 km en 1 h 45 » mal compris | Corrigé à la racine : aucun outil conversationnel ne pouvait porter distance + chrono, et tout objectif créé par l'Assistant était forcé à `custom_progress`. | Que la revue affiche distance, chrono **et allure (4:34/km)** avant confirmation. |
| 6 | Plan d'entraînement inatteignable | Corrigé : l'objectif créé est désormais résolvable par le moteur, et confirmer ouvre directement la feuille de route. | Le parcours complet : demande → revue → confirmation → objectif → feuille de route → séances. |
| 7 | Modale « J'ai compris » géante | Corrigé dans la primitive partagée : la hauteur épouse le contenu. | Que **toutes** les modales de l'application soient à la taille de leur contenu. |
| 8 | « Tout enregistrer » grisé sans raison | Corrigé : la raison est affichée à côté du bouton. | Qu'aucun bouton désactivé ne reste muet, ailleurs aussi. |
| 9 | Apparence Système/Clair/Sombre | Le sélecteur existait et persistait ; le thème de plateforme était figé en clair. Thème nuit ajouté, barres système pilotées par le mode choisi. | Que Clair et Sombre s'appliquent vraiment, y compris fond de fenêtre et barre d'état, en contradiction avec le thème du téléphone. |
| 10 | Ergonomie encore insuffisante | Partiellement traité : navigation, densité des modales, hiérarchie du fil. Le design system reste partiel et le chantier n'est pas déclaré clos. | Impression d'ensemble : est-ce enfin une application mobile cohérente ? |

## Incident CI — cause principale trouvée, clôture non prononcée

Treize gates consécutifs échouaient sur `ComposeTimeoutException`. Cause principale identifiée le
20 septembre : trois `performClick()` sans `performScrollTo()` sur une tuile hors champ — le clic
tombait à côté de sa cible, sans erreur. Premier gate entièrement vert au run 35507425921.

**Le run suivant a toutefois de nouveau échoué**, avec **un seul** test sur 366 au lieu de 2 à 7 :
une attente budgétée à 10 s là où le reste de la suite en accorde 15, sur un écran lourd à
composer. Corrigée séparément. L'amplitude du problème est donc passée de 2-7 échecs à 1, puis à 0
sous réserve de confirmation : **la clôture demande plusieurs runs verts consécutifs, pas un seul.**
Détail : `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`.

**Seconde cause, trouvée le 21 septembre 2026 — celle qui rendait les résultats illisibles.** Les
deux workflows déclenchés à la main portaient `default: cycle/mega-beta-90` sur leur entrée
`source_ref`. Un dispatch qui omettait l'entrée validait donc cette branche — restée en
`versionName = "0.32.0"` — sans la moindre erreur, et l'interface affichait quand même le commit
d'où partait le dispatch. Vérifié deux fois dans les logs de checkout bruts (runs 35518710698 et
35527083579). Conséquences : la « divergence Debug/Preview » des cycles 0.35 et 0.36 n'a jamais
existé, **la bêta 0.36 n'a jamais été validée**, et les 34 tests « inexpliqués » du cycle 0.37
étaient rouges depuis le commit `80516a8` sans qu'aucun gate ne les ait jamais exécutés.
Valeurs par défaut retirées ; `tools/check_workflow_refs.py` empêche leur retour ; le commit
réellement extrait est désormais écrit dans le log et le résumé du run.

## Banc de vérification local

`tools/local-jvm-harness/` compile et teste `domain-model`, `content` et `engine-core` hors
Gradle en ~12 s (Maven Central reste accessible alors que `dl.google.com` et
`downloads.gradle.org` sont bloqués). **`app-ui` n'est pas couvert** : Compose/Robolectric exigent
le SDK Android, le gate CI reste la seule validation de cette couche.

## Points hérités du premier retour physique, à reconfirmer

Le premier retour physique avait aussi signalé : compression/squeeze de l'écran pendant le téléchargement du modèle, absence de bouton d'activation Cloud IA utilisable, absence de bouton de synchronisation visible. Le Centre de synchronisation (Sync Hub) et les cartes d'accueil Assistant/Feuille de route/Synchro ont depuis été ajoutés (voir DECISIONS.md, 2026-09-19). Ces points restent à reconfirmer sur appareil réel et ne doivent pas être déclarés résolus sans nouvelle recette physique.

---

## 1. Anomalies critiques issues des derniers tests réels (19 septembre 2026)

Les tests sur appareil physique réel ont invalidé la stabilité utilisateur et mis en évidence les blocages suivants :

### A. Crashs et instabilités du runtime IA local (LiteRT-LM / Gemma) — cause racine traitée, confirmation physique requise
- **Crash immédiat sur salutation simple (« bonjour »)** et **crash post-inférence sur requête complexe** : le diagnostic retenu est qu'un échec d'allocation native ou un arrêt mémoire du système (low-memory killer Android) ne sont jamais des exceptions JVM interceptables, quel que soit le soin apporté au `try/catch` applicatif. Le moteur natif LiteRT-LM s'exécute désormais dans un processus Android isolé et dédié (`InferenceService`, `:inference`), relié à l'interface par IPC `Messenger` (`RemoteInferenceClient`, `NativeInferenceEngine`) : un crash natif ou un arrêt mémoire de ce processus se traduit côté interface par une erreur ordinaire et interceptée, plus jamais par la fermeture de l'application. Contrôle préalable de mémoire système avant de démarrer ce processus, budget mémoire natif réduit (`maxNumTokens` 1536, `maxOutputToken` 768). **Vérifié par le gate CI complet — [run 35465542980](https://github.com/paulhug/programme-sport/actions/runs/35465542980), succès total (compile, tests, Lint, audits) — mais non encore confirmé sur Galaxy physique — c'est la prochaine recette à faire.**
- **Comportement thermique critique** : la réduction du budget mémoire natif et l'absence de rechargement inutile du moteur limitent la charge CPU soutenue, et un contrôle explicite (`PowerManager.currentThermalStatus`) refuse désormais toute nouvelle inférence locale à partir du statut SEVERE plutôt que d'ajouter de la charge sur un appareil déjà en surchauffe — même chemin d'erreur ordinaire que le contrôle mémoire existant, jamais un crash. Non retesté sur appareil réel dans ce cycle : reste à confirmer que le seuil SEVERE se déclenche assez tôt en usage réel pour être utile, et non seulement en théorie.

### B. Ergonomie et persistance de l'Assistant conversationnel — traité par le code, à valider en usage réel
- **Paradigme « 1 message / 1 réponse / archivage »** : remplacé par un véritable fil de discussion persistant (liste virtualisée de tous les échanges, scroll automatique intelligent, génération annulable, erreur affichée dans le fil avec reprise, copie, pagination des échanges anciens). Aucune conversation n'est plus automatiquement archivée après un seul échange.
- **Reprise d'une conversation existante** : gestion complète des conversations ajoutée (liste, ouverture, renommage, archivage volontaire, suppression volontaire), sans perte des échanges déjà enregistrés.
- Non testé physiquement : fluidité réelle du scroll sur de longues conversations (50-100 messages), comportement après rotation/mise en arrière-plan prolongée sur appareil réel.

### C. Expérience utilisateur et interface graphique (UX/UI) — en cours, non figé sur un périmètre restreint
- **Palette et densité** : la couleur primaire du thème est passée du bleu dominant à un corail énergique (secondaire sarcelle et tertiaire ambre conservés), et les composants de mise en page partagés `Panel`/`Page` ont des marges, rayons et espacements réduits — effet appliqué automatiquement à tous les écrans qui les utilisent.
- **Écran Aujourd'hui** : la proposition du jour affiche désormais priorité (couleur sémantique via `Tokens.priorityColor`), intensité, durée estimée et objectifs servis, plus des actions rapides autre sport / douleur / sans matériel (ce dernier réellement câblé au calcul). Les trois panneaux secondaires (référence, course à pied, activité libre) sont regroupés en un seul panneau « Plus d'outils » pour réduire l'empilement de grandes cartes, sans changer un seul libellé ni une seule action.
- **Navigation globale** : le Coach multisport (objectifs, trajectoires, priorités) est désormais une destination permanente de la barre de navigation inférieure (« Objectifs »), plus seulement une tuile d'accès rapide. Les boutons Synchro/Assistant de la barre supérieure se masquent quand l'écran correspondant est déjà ouvert, pour réduire la redondance de navigation.
- **Design system** : `Tokens.priorityColor` couvre désormais Aujourd'hui, le Coach multisport, le programme d'objectifs, les objectifs de course et l'écran Progrès (couleur sémantique de la priorité partout où elle est affichée en texte). Couverture réelle mais toujours partielle : reste ouvert l'alignement de la typographie/des espacements sur le reste des écrans. Ce chantier n'est pas considéré terminé ni figé sur ce périmètre ; il se poursuit par lots vérifiés en CI plutôt que par une réécriture large non vérifiable (voir DECISIONS.md, 2026-09-19, « reprise après correction explicite »).

### D. Plans d'entraînement visualisables — déjà largement couvert, confirmé par audit
- **Allure chiffrée pour la course** : toute cible de course chronométrée (distance nommée du catalogue ou personnalisée) affiche sa durée et son allure cible en `m:ss/km` dans la feuille de route adaptative. Une prescription ne doit plus jamais se limiter à « course facile ».
- **Séries/répétitions/charge/repos/tempo/RIR pour la force** : audit du code confirme que `Step.label()` (utilisé par `PlanDialog` pour toute séance prévisualisée, course comme force) affichait déjà l'ensemble de ces informations avant ce cycle — poids du corps explicite, charge barre comprise, repos, tempo, RIR cible, allure. Ce n'est pas une lacune restée ouverte.
- **Horizon des prochaines séances** : déjà présent (Coach « Prochains entraînements », feuille de route « Prochaines séances probables »), confirmé et non réécrit dans ce cycle.

---

## 2. Connecteurs et synchronisation

- **Cloud IA** : désactivé par défaut, sans transport ni fournisseur payant configuré. Registre chiffré et passerelle étanches. **Corrigé (revue systématique du 20 septembre 2026)** : le panneau « Relais Cloud IA facultatif » de l'Assistant affichait jusque-là un bouton « Activer »/sélecteur Gemini/OpenAI purement décoratif — un `rememberSaveable` local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif »/« Traitement distant » alors que rien ne changeait réellement (toujours 100% local). Remplacé par un état honnête et non interactif expliquant qu'aucun relais n'est disponible dans cette version. Le réglage du plafond budgétaire (`CloudBudgetLedger`), réel et fonctionnel, est conservé.
- **Samsung direct & Strava OAuth** : SDK officiel Samsung Health et clés Strava non embarqués ; Health Connect et imports GPX/FIT/TCX restent les voies physiques réelles.
- **Centre de synchronisation (Sync Hub)** : présent localement, mais synchronisation multi-appareils non livrée.

---

## 3. Synthèse et statut des essais

- Les tests unitaires et Robolectric JVM (807 tests) sont validés à 100 % en CI, mais ne reproduisent pas les contraintes réelles de mémoire native, de gestion thermique et de cycle de vie sur smartphone.
- **Instabilité CI identifiée, non résolue après trois hypothèses testées (19-20 septembre 2026)** — **détail complet, preuve par preuve et pistes de reprise dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`** : onze gates CI consécutifs ont échoué de façon non déterministe sur `androidx.compose.ui.test.ComposeTimeoutException`, toujours sur le même motif — une navigation ordinaire (cliquer une tuile d'accès rapide) dont l'écran cible n'apparaît jamais, y compris sur des parcours jusque-là toujours verts (`RunningProgramsJourneyTest`). Le sous-ensemble de tests touchés change à chaque run (2 à 7 échecs selon le run, toujours 366 tests au total) et **aucun des changements de code applicatif de ce cycle n'apparaît dans une seule des traces d'échec** : le motif était déjà présent sur `cad5c80`, avant toute modification de navigation ou de design system de ce lot. Un dump de l'arbre de sémantique (commit `6812d50`) confirme que l'application reste bloquée sur l'écran de départ (la tuile cliquée est toujours visible, aucune erreur affichée) plutôt que de simplement mettre du temps à afficher l'écran suivant.
  - Trois hypothèses distinctes, testées et **toutes infirmées par preuve** (pas seulement non confirmées) : (1) synchronisation insuffisante du test — un `waitUntil` actif de 15s ne change rien par rapport à `performScrollTo()` échouant immédiatement ; (2) pression mémoire du fork JVM de test — `maxHeapSize` relevé à 3 Go (commit `a9120f2`) ne change rien, motif identique au run suivant ; (3) accumulation d'état natif Robolectric à travers ~730 exécutions dans un seul fork — `forkEvery=40` (commit `26eb105`) ne change rien non plus, motif identique une nouvelle fois.
  - **Décision** : arrêt des correctifs à l'aveugle sur cette piste précise après trois tentatives raisonnées et documentées — la directive de ce cycle demande justement d'éviter ce genre de cycle répétitif sans nouvelle preuve, et cela s'applique aussi à l'instrumentation de test elle-même, pas seulement au code produit. Les réglages `maxHeapSize`/`forkEvery` sont conservés (défensifs, sans risque comportemental sur l'application) mais ne sont plus présentés comme un correctif de ce problème précis.
  - **Ce qui est établi avec confiance** : le code applicatif livré dans ce cycle (navigation, design system, regroupement des cartes d'Aujourd'hui, contrôle thermique de l'inférence) n'est impliqué dans aucune des dix traces d'échec observées — le motif est antérieur à ces changements et leur est indépendant. **Ce qui ne l'est pas** : la cause racine exacte de l'instabilité CI elle-même, qui nécessiterait un accès direct au runner (profilage mémoire/CPU en direct, reproduction locale avec un SDK Android réel) hors de portée de cet environnement de développement. Prochain pas utile si repris : comparer un run réussi archivé (par ex. `run 35468201182`) à un run échoué sur des métriques d'exécution Gradle (temps par tâche, usage mémoire du build scan) plutôt que sur le code des tests.
- Aucun ticket ne doit être clos tant que ces 8 points critiques ne sont pas résolus et validés sur appareil physique.

Références normatives : `HANDOFF.md`, `DECISIONS.md`, `docs/DIRECTIVE-MEGA-BETA-90.md`, `docs/RECETTE-MEGA-BETA.md`.
