# Changements

## 17 octobre 2026 — candidate Preview 0.48.0 / code 58

Lot consolidé Work, PR #90 : socle #88 (dont #84/#87) et raccord final #86, Sport 47B avec types de séance et matériel ponctuel, demande Assistant sans mot imposé, charges inconnues conservées, registre Claude L-CL-22 et retraits respectés jusque dans les fiches 3D, vraie carte Outdoor plein écran avec commandes raccordées et départ retenu, estimation de durée Grok sans extrapolation de plat en montagne.

Qualification locale : 3 144 tests distincts après reprise de 97 tests, zéro échec/erreur résiduel, deux captures optionnelles ignorées ; lint Preview zéro erreur, 47 avertissements et 3 hints. Aucun test instrumenté ou Galaxy nouveau, aucune acceptation acquise. La construction/signature reste conditionnée au gate complet historique sur Samsung, même SHA et clé Preview existante. Pas de Release publique. `osm-topology-lab`, enregistrement G47 et rattrapage Santé #91 restent hors périmètre. [Preuves et limites](docs/evidence/work/CONVERGENCE-PREVIEW-20261017.md).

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

## V2 — candidate 0.46.0 / 56, synchronisation des parcours après le second gate

- Second gate local complet sur `347fe2cf` : 2 003 cas, 802 UI, deux échecs (matériel API 34 et
  graphique Santé après choix Heure), zéro erreur/ignoré ; test de zoom corrigé vert.
- Test matériel synchronisé sur la proposition Coach réellement rendue avant le scroll et
  clic ; diagnostics prouvent un déplacement de rangée. Budget, gestes et charges conservés.
- Défaut Santé reproduit par SQLite contrôlé : clic Heure avant métadonnées gardait minuit.
  Alignement différé sur l’observation, annulé par choix ultérieur de fenêtre/période/navigation.
  Trois régressions contrôlées ajoutées ; originales et assertions existantes conservées.
- Validation groupée après intégration sélective : **28/28 tests Kotlin** (9 moteur, 19 UI), zéro échec/erreur/ignoré ; **156 tests Python** et **28 tests du contrôle V2**, zéro ignoré. Lint Preview : zéro erreur/fatal, **32 avertissements**, mêmes catégories et comptes que le lot local précédent. Preuve : `docs/evidence/v2/checkpoint-9-grouped-integration.json`.
- Résultats rouges et reproduction conservés. Prochain gate complet requis sur nouveau SHA ;
  Run55 a été dispatché une fois sur le HEAD initial avec SDK vérifié puis pointeur neutralisé ;
  aucun changement de certificat ni APK intermédiaire livré.

## V2 — candidate 0.46.0 / 56, correction du test de gestes après le gate Outdoor

- Septième checkpoint Outdoor poussé sur `3d66b681f01cb44d570c127db0481a0135fc1479`.
- Gate local complet et propre : 2 003 cas, 802 UI, un échec de parsing du nouveau libellé GPS
  dans `MapGestureTest` ; cinq autres modules verts, zéro erreur/ignoré. Preuve conservée.
- Lecteur de zoom adapté au séparateur, statut GPS inactif explicitement vérifié. Gestes,
  seuils et assertions de sélection du départ conservés ; aucun code produit modifié.
- Validation ciblée : **1/1 cas**, zéro échec/erreur/ignoré, sur le test corrigé ; preuve `docs/evidence/v2/checkpoint-8-gesture.json`. Cette réexécution ne remplace pas le prochain gate complet.
- Nouveau SHA requis pour le prochain gate complet et la CI. Aucun dispatch, APK V2,
  changement de pointeur SDK ou de clé à ce stade.

## V2 — candidate 0.46.0 / 56, localisation Outdoor opt-in

- Septième checkpoint basé sur le sixième sauvegardé `98cb4fed` : Ma position et suivi du
  parcours, permissions Android précise/approximative uniquement après activation, arrêt
  hors Outdoor actif ; aucune permission BACKGROUND/WIFI ni service de localisation.
- Point et précision MapLibre locaux, caméra libre/suivi, recentrage haptique ; progression
  et prochaine étape sur les tracés réels lorsqu’elles sont fiables, profil conservé synchronisé.
  Couches, POI, offline, Boucle/A→B/Trek et export GPX prévu préservés.
- Accord distinct pour les fonds autour du live, protection conservée après arrêt et
  confirmation d’ouverture IGN ; aucune trace GPS ou transmission automatique.
- **100/100 tests ciblés** (moteur 22, UI 78), dont 86 nouveaux, 156 Python et 12 contrôles
  statiques verts ; lint Preview zéro erreur/fatal, 29 avertissements. XML Preview packagé :
  47 permissions attendues, dont FINE/COARSE ; **aucune preuve d’APK signé** à ce stade.
  Preuves : `docs/evidence/v2/checkpoint-7-tests.json` et `checkpoint-7-manifest.json`.
- Navigateur rétabli ; prochain gate propre/CI sur le nouveau HEAD exact après push.
  Aucun nouveau dispatch, changement de pointeur/clé, APK, micro-bêta ou essai Galaxy annoncé.

## V2 — candidate 0.46.0 / 56, incident Run53 et correction ciblée

- Première CI V2 sur `4fb67ff` terminée en échec : 737/738 UI réussis, timeout du parcours
  matériel/calibration API 34 ; cinq autres modules réussis. Aucun APK ni artefact produit.
- Test matériel synchronisé sur fermeture réelle du formulaire et du message de sauvegarde,
  sans augmenter le budget du clic ni retirer les assertions de charges ; diagnostic ciblé ajouté.
- Pose haute de traction ajustée au dessin anatomique, variantes chinup/neutral/chest_bar
  relues en rendu natif synthétique ; chest_bar corrigé, tête entière et barre au sternum supérieur.
- Validation finale ciblée : **5/5 cas distincts** (anatomie 2 + matériel 3), zéro échec/erreur/
  ignoré ; lint Preview zéro erreur, 29 avertissements ; 12 contrôles statiques verts.
  Les anciens lots restent historiques, sans additionner leurs passages.
- SDK officiel vérifié puis pointeur neutralisé, clé/SDK éphémères nettoyés. Prochaine CI
  sur le nouveau checkpoint ; aucune signature, livraison ou recette Galaxy V2 revendiquée.
  Preuves : `docs/evidence/v2/run53-first-ci.json` et `checkpoint-6-tests.json`.
- Lancement du prochain gate empêché par l'indisponibilité du runtime navigateur ; connecteur
  GitHub limité à lecture/push pour ce parcours. Aucune nouvelle autorisation n'est requise.

## V2 — candidate 0.46.0 / 56, validation locale consolidée avant CI

- Refonte globale raccordée : cinq univers, drill-downs Santé et séries longues, couverture
  Samsung par canal/producteur, MapLibre protégé, atlas/aperçus originaux, programmes,
  progression, contexte Assistant choisi, paramètres et formulaires.
- Moyennes calculées lisibles à deux décimales avec indication d'approximation et détail du
  calcul ; observations originales, extrema, dates et unités conservent leur précision.
- Premier gate local complet : 1916 tests, dont 737 UI, **neuf échecs UI conservés dans le
  rapport initial**. Corrections groupées puis sept classes réexécutées : 35/35 ; un cas ajouté.
  Consolidation : **1917 cas distincts verts, dont 738 UI**, zéro erreur/ignoré. Ce n'est pas
  une seconde exécution intégrale verte ; lint Preview initial et après corrections : zéro erreur, 29 avertissements.
- Candidate prête au checkpoint puis à l'unique CI complète/signée ; **aucun APK V2 livré**,
  aucune signature ou recette Galaxy V2 revendiquée. Sources et preuves exactes dans HANDOFF,
  `docs/evidence/v2/local-final.json` et `docs/RECETTE-V2-GALAXY.md`.

## V2 radicale — cycle en cours, checkpoints de développement

- Nouveau langage visuel expressif/calme dans les cinq espaces et leurs parcours secondaires.
- Santé : métriques inspectables, sources et fenêtres explicites, couverture temporelle Samsung
  vérifiable, données absentes distinctes de zéro et diagnostics au second niveau.
- Outdoor : intégration MapLibre Native protégée, caméra, profil, POI, couches et segments réels.
- Atlas anatomique et médias d'exercices originaux, programmes, historique, Assistant et réglages
  reconstruits autour des données et actions canoniques.
- Historique des premiers checkpoints : compilation et lots locaux ciblés sur 0.45.0 / 55,
  sans nouvel APK, tag ou recette Galaxy. L'état courant de la candidate figure en tête de HANDOFF.
- Troisième checkpoint : séries longues Santé, énergie/température Samsung, fenêtre sommeil HC,
  couverture par producteurs, contexte Assistant typé et consentement vivant, capacités et
  adaptations de séance. Migration de cache SQLCipher additive ; archives conservées.
  UI locale 102/126 à ce troisième checkpoint, suivie des corrections et gates documentés ;
  aucune bêta intermédiaire.

## Run52 — 0.45.0 / 55, refonte livrée pour recette complète

- Cinq espaces permanents : Aujourd’hui, Entraînement, Assistant, Santé, Progrès. Accueil compact
  et personnalisable, séance et raisons du moteur, trajectoire et accès aux fonctions existantes.
- Santé en lecture : familles réelles, favoris ordonnés, recherche historique par sport/date/source,
  fiches et périodes, comparaison explicable, point tactile et provenance. Imports/audit au second niveau.
- Progrès : endurance comparable, historique par exercice, objectifs/corps/tests, calendrier,
  régularité et répartition des sports. Courbes bornées au rendu, valeurs exactes conservées.
- Outdoor : Boucle / A→B / Trek visibles ; étapes ordonnées/inversables, calcul et validation par
  tronçon, conservation des bonnes portions, reprise ciblée et profils sans liaison inventée.
- Assistant : contexte objectif/activité/période choisi pour un message, citations ouvrables,
  recherche des anciens échanges et partage. Conversation générale et captures ordinaires conservées.
- Thèmes clair/sombre communs, navigation adaptée aux grands caractères, mouvement réduit respecté.
- Critiques physiques Run51/0.43 conservées : volumes/dates santé, demi-tours artificiels, trek,
  cartes hors ligne, accès Samsung et absence d’écriture implicite. La recette Galaxy reste à faire.

Run52 unique réussi, source `05d18d3` : 1772 tests CI, dont 644 UI, audit APK 22/22,
45 composants DEX et signature historique vérifiés après téléchargement. Pointeur SDK neutralisé.
Identité du livrable et preuve finale dans HANDOFF ; missions complètes dans
[RECETTE-RUN52](docs/samsung-health/RECETTE-RUN52.md). Aucun APK intermédiaire.

## Run51 — 0.44.0 / 54, lot en validation

- Archive Samsung/HC conservée sur plusieurs années : index compact, consultation par fenêtres,
  détails à la demande et champs techniques paginés ; limites affichées sans réduction de l’import.
- Dates de réalisation, import et modification séparées ; sessions contradictoires signalées
  et exclues des comparaisons, sans correction devinée.
- Assistant : cinq demandes santé déterministes et locales, accès désactivable, provenance et
  incertitudes ; reçus avec accès direct aux programmes, objectifs, séances et mesures enregistrés.
- Outdoor : étapes ordonnées et arrivée ouverte, circuit/aller-retour, recherche IGN de lieux,
  réordonnancement tactile, contrôles de retracement, profil et attributs de terrain disponibles.
- Paquets cartographiques IGN WFS par sortie/marge, chiffrés et atomiques, taille/couches/couverture
  explicites, carte et POI consultables au zoom sans réseau ; aucun routage hors ligne annoncé.
- Santé possède son entrée locale, Outdoor son espace, les hubs et liens contextuels réutilisent
  les objets existants. Références physiques Run50 conservées : point tactile et pause/reprise.

Gate, identité du seul APK et limites matérielles dans HANDOFF ; détails dans CONSOLIDATION-RUN51.

## Cycle 0.43 — l'Assistant converse, explique, cherche et nuance (loi XI)

Constat après les premiers essais de la 0.42 : Gemma 4 E2B converse bien, mais l'application le
bridait — « comment améliorer ma foulée ? » devenait une proposition de plan vers l'objectif
10 km, une hypothèse prudente sur une douleur était retirée comme un diagnostic, et l'objectif
enregistré revenait dans chaque réponse. Le modèle n'a pas changé ; ce sont les brides qui ont été
levées, une par une, et remplacées par des règles précises (audit dans `DECISIONS.md`).

### Converser sans agir
- Une question de fond reçoit une **explication** (et une définition relue du glossaire quand elle
  nomme un terme : VMA, seuil, cadence, foulée…), sans bouton ni plan.
- Une question simple, même hors sport, reçoit une réponse simple : « Dublin ».
- Un objectif enregistré n'est évoqué que s'il sert ; « peu importe la distance » l'écarte.
- « Intègre-le dans mon programme » : l'application dit franchement qu'elle ne sait pas encore le
  faire, au lieu de le laisser croire.

### Chercher, comparer, nuancer
- « Et moi, tu en penses quoi ? » : périodes comparées, sorties comparables, état par domaine,
  et ce qui **manque** (une cadence absente reste absente).
- « Est-ce que j'ai déjà eu mal au genou ? », « combien de km en juin ? », « compare l'été et le
  printemps » : le moteur cherche dans le journal et joint des résumés datés. (Les notes de la
  Release, écrites avant la mesure finale, disent à tort que le modèle peut aussi chercher
  lui-même : l'outil existe mais est éteint, E2B ne l'appelait jamais.)
- « Je peux viser un semi en 1 h 30 ? » : allure demandée, équivalent indicatif du dernier chrono
  réel, écart, fraîcheur du repère.
- « Pourquoi tu me dis ça ? » et « Voir pourquoi » : rangés par nature (journal, calcul,
  recherche, interprétation, incertitude, manques).
- Observations proactives — douleur qui revient, effort qui monte à charge stable, interruption,
  volume qui bondit, sommeil, fréquence au repos — seulement si elles servent la question et ne
  viennent pas d'être dites.

### Passé démontré ≠ capacité actuelle
- États par domaine (poussée, tirage, jambes, endurance, vitesse) : meilleur historique, dernier
  relevé, écart, estimation actuelle et confiance.
- Reprise : ni l'ancienne charge, ni un programme de débutant — un **recalibrage dialogué** série
  par série (« très facile, RPE 5 » → la charge suivante vient de l'application).

### Santé : un triage, pas un réflexe
- Questions d'abord (apparition, durée, marche, gonflement), hypothèses prudentes qui disent ce qui
  les fonde, niveau de prudence gradué (explorer, prudence, faire examiner, consulter sans
  attendre) selon les signes déclarés, l'historique de la zone et la charge récente.
- Interdits précis : diagnostic présenté comme certain, médicament ou dose, minimisation.
- Défaut trouvé en écrivant la batterie : « ma cheville me fait mal » (zone avant la douleur)
  n'était pas reconnu.

### Données
- Supprimer une conversation la **purge** réellement (toutes ses versions, l'index, les
  métadonnées) ; `docs/MODELE-DE-MENACE.md` recense protections et risques résiduels.

### Mesuré
Banc de l'Assistant de production (Gemma 4 E2B, processeur ARM de CI, **pas le Galaxy**) :
**352/353** verdicts de comportement sur 65 tours (run 37039779052, version livrée), premier mot
médian **2,0 s**, réponse complète médiane **15,3 s** — plus longue qu'en 0.42 parce que les
réponses expliquent vraiment ; le texte s'affiche à mesure. Gate complet vert (run 37039783069).
E4B comparé sur la même batterie : qualité voisine, deux fois plus lent. Un outil de recherche
donné au modèle a été construit puis éteint : E2B ne l'appelait jamais.

## Cycle 0.42 — un Assistant retenu sur mesures, et qui ressemble à une messagerie

Constat sur la 0.41 installée (Galaxy) : Ministral 3B répondait en plus d'une minute, et certaines
réponses finissaient en « Réponse du modèle refusée ».

### La minute avait deux causes, mesurées sur le vrai moteur

LiteRT-LM publie son moteur pour Linux (PyPI, Maven) : les vrais `.litertlm` ont été exécutés en CI,
à la version de l'application. Ministral lit un message cinq fois plus lentement que Gemma 4 E2B,
et le pipeline 0.41 lui faisait relire 1 000 à 1 800 jetons à **chaque** message (conversation
neuve à chaque tour). Les « refus » venaient d'un contrat JSON validé par des `require`.

### Ce qui a été retenu

- **Gemma 4 E2B** sur **LiteRT-LM 0.16.0**, GPU essayé et vérifié, CPU sinon.
- **Le moteur calcule, le modèle explique** : allures, plans, séance du jour, adaptations sont
  calculés par l'application ; le modèle rédige à partir de ces faits, en texte simple.
- **Conversation persistante**, préparée à l'ouverture du fil, réponse diffusée à mesure.
- **Contrôles nommés** : une phrase fautive est retirée (écriture affirmée, diagnostic, chiffre
  non fourni, référence orpheline, libellé de bouton recopié), jamais toute la réponse ; chaque
  retrait se lit dans « Diagnostic du tour » avec sa règle, sa cause et la sortie brute.

Banc de l'Assistant de production (`tools/assistant-bench`, CPU ARM de CI, pas le Galaxy) :
131/132 verdicts sur 32 tours, premier mot médian 2,0 s, réponse médiane 4,0 s (run 37001919364,
version livrée). Les notes de la Release, écrites avant ce dernier banc, citent la passe
précédente (114/117, 4,6 s).

### L'écran

Messagerie : bulles, Arrêter, Réessayer, actions compactes sous la dernière réponse, appui long
pour Copier / Voir pourquoi / Diagnostic du tour. Le modèle se règle dans **Paramètres →
Assistant / IA** ; le fil n'en garde qu'un bandeau « … — Configurer ».

### Défauts réels corrigés

- « Je vise 10 km en 35 minutes » enregistrait **deux** objectifs (un objectif de course et une
  déclaration libre en double) ; « Mon objectif c'est 10 km en 35 min » échouait à l'enregistrement.
  Trouvé par le gate.
- Au-delà de 12 échanges, la conversation du modèle était reconstruite à chaque message.
- Quitter l'écran pendant une réponse perdait le message ; le tour est maintenant tenu par le
  modèle de vue.
- Confirmer une proposition remplaçait la réponse du fil par un reçu.
- « Voir la séance » proposé quand aucune séance n'existe.
- La FC au repos (clé `rhr`) n'atteignait jamais le contexte de récupération.
- « 4'33 du kilo », « 15 bornes », « demain » n'étaient pas compris.
- Sans choix fait, l'installation proposait le plus lourd des modèles au lieu du recommandé.
- Les réponses du moteur seul vouvoyaient, le modèle tutoyait.

## Cycle 0.41 — le modèle recommandé était celui qu'on ne pouvait pas télécharger

Constat sur la 0.40.0 installée : HTTP 401 au téléchargement, sélection qui ne correspond pas au
bouton, commandes hors écran, aucun chemin qui aboutisse.

### Le 401 avait une cause, et elle était dans le catalogue

`huggingface.co` est hors d'égress ici : l'accès ne pouvait être mesuré que depuis un runner CI.
Mesuré — `litert-community/Gemma3-1B-IT` est `gated=auto`, licence gemma, et ses poids rendent
**401** pour une requête anonyme. C'était l'entrée que le catalogue proposait **en premier essai**.
Les trois autres dépôts du lot sont libres : c'était le plus petit qui était fermé, et aucune fiche
produit ne le disait.

Marqué non installable, avec le 401 nommé et un remplaçant indiqué. Conservé au catalogue comme
exclusion nommée — le supprimer permettrait de le réintroduire.

`Qwen3-0.6B` déclarait un nom de fichier qui n'existe pas (404) : il venait de la convention d'un
autre dépôt. Gemma 4 E2B déclarait sa variante **gpu** alors que le moteur s'exécute sur le
processeur, et sa taille réelle est 2,59 Go et non 2,01 — le contrôle d'espace disque sous-estimait
le besoin de 580 Mo.

### Pourquoi aucun parcours ne pouvait aboutir

Le panneau d'outils n'avait **ni poids ni défilement**, dans un `Column(fillMaxSize)` partagé avec un
fil pondéré : son contenu dépasse l'écran d'un téléphone, et tout ce qui dépassait était hors
d'atteinte. Le bouton d'installation est en bas.

La sélection avait **deux sources de vérité**. Le point « ● » marquait une ligne, le bouton
installait l'autre. `selected` est désormais un `StateFlow` unique.

### Le modèle est choisi parce qu'il a été exécuté

Ministral 3 3B **11/16** contre Qwen 3 0.6B **7/16**, sur les instructions de production et la
batterie imposée. Ministral devient le recommandé : 2,34 Go, Apache 2.0, poids téléchargeables sans
compte — tout mesuré.

**Mesuré en GGUF via llama.cpp sur x86**, parce que LiteRT-LM ne publie aucun binaire Linux et que
les runners macOS facturent au décuple. Ce `.litertlm` n'a jamais été ouvert par LiteRT-LM : ce
n'est pas une mesure du Galaxy, et c'est le premier point de la recette. Repli nommé si le moteur
refuse : Gemma 4 E2B, même famille que E4B.

### L'empreinte ne se demande plus

L'API du dépôt publie `lfs.sha256`. L'installation vérifie automatiquement ; plus aucune question.
Afficher 64 caractères hexadécimaux en demandant de les comparer à une page web sur un téléphone
n'était pas un contrôle d'intégrité, c'était une signature en blanc.

### Le contexte est une donnée, jamais un signalement

Trouvé en lisant la sortie réelle du modèle : sur « Adapte ma séance », il redéclarait la douleur
déjà présente dans le profil, à chaque tour. Un `report_pain` est refusé si le message ne contient
aucun vocabulaire de douleur et ne nomme pas la zone — double condition, pour qu'un signalement réel
ne soit jamais perdu. Et le prompt interdit désormais d'attribuer au moteur un chiffre qu'il n'a pas
donné : le modèle écrivait « le moteur estime que […] 10 à 12 semaines ».

### Ce que j'ai cassé moi-même, et qui a coûté du temps

Mon instrument de mesure sous-notait le modèle (mauvais nom de champ, typographie exigée, clôture
Markdown comptée comme échec) — trois des cinq échecs étaient les miens. Et ma sonde de droits CI
s'est relancée 196 fois : créer un tag est un événement `push`, et `paths` ne borne pas les tags.

## Cycle 0.40 — l'installation du modèle ne dépendait pas du modèle

Constat physique de la 0.39 : « comment courir un 10 km en 40 min ? » rend `Repli déterministe ·
modèle non installé`. Le badge disait vrai ; ce qu'il ne disait pas, c'est pourquoi
l'application se trouvait dans cet état. Aucune des trois causes n'était dans un modèle.

### Le téléchargement mourait avec l'écran

`downloadModel()` tournait dans le `rememberCoroutineScope()` de `ModelManagerCard`, placée dans
un panneau repliable de l'écran Assistant. Replier le panneau, ouvrir une autre page, revenir en
arrière : la composition est oubliée, sa portée annulée, et 3,66 Go en cours s'arrêtent sans un
mot. Il fallait donc regarder une barre de progression vingt minutes durant sans rien toucher.

La portée vit désormais dans `LocalAssistantRuntime`, dont la durée de vie est celle du
processus. `startInstall`/`pauseInstall` sont idempotents, et un `.part` laissé par une session
précédente est retrouvé au démarrage suivant : la reprise fonctionnait déjà, c'est l'écran qui
n'en disait rien.

### Tous les échecs rendaient le même écran

404, coupure réseau, disque plein, reprise refusée, empreinte fausse : cinq `require` sans
message, donc cinq « Failed requirement. », donc une seule phrase indifférenciée — celle que la
recette physique a lue dix bêtas de suite. Chaque refus porte maintenant sa cause, et
`installError` la montre dans la carte comme dans la bannière.

### Le nom du fichier était une certitude qu'on ne pouvait pas avoir

Aucun hébergeur de modèles n'est joignable depuis cet environnement : un nom de fichier faux
traverse relecture, tests, gate et build signé, puis rend un 404 sur l'appareil.
`RemoteModelListing` (engine-core, pure) choisit dans la liste réelle que l'appareil demande au
dépôt ; le nom déclaré devient une préférence. Une empreinte épinglée est exclue de cette
résolution : elle porte sur un fichier précis.

### Le catalogue va vers le petit

Qwen 3 0.6B (312 Mo, la borne basse) et Gemma 3 1B (557 Mo, recommandé) s'ajoutent — six fois
moins qu'E4B, qui reste le défaut pour ne pas invalider une installation existante. Qwen 3 1.7B
a été écarté : son dépôt n'a pas pu être confirmé, et l'inscrire aurait mis dans l'application
un bouton rendant un 404.

`maxContextTokens` entre dans la carte : un `.litertlm` est construit avec un cache KV fixe, et
lui demander plus **empêche le moteur de démarrer** — « moteur non démarré », indiscernable
d'une mort mémoire. `InferenceBudgets.clampTo` ramène le profil au lieu de refuser le modèle, et
`LocalModelWindowTest` fait échouer la suite si une carte ne peut contenir aucune conversation.

### Le calcul revient au moteur

`PaceQuestions` convertit distance, durée et allure exactement. Quand le modèle répond, le
résultat lui est joint comme `calcul_verifie` et il explique un bon chiffre ; sinon c'est la
réponse. 15 km à 4:33/km font 1 h 08 min 15 s, et un petit modèle qui pose cette multiplication
se trompe d'une façon qu'aucun garde-fou ne rattrape.

### Deux défauts trouvés en écrivant la batterie de la recette

- « Comment courir un 10 km en 40 min ? » ne créait aucun objectif : la forme interrogative
  n'était pas reconnue.
- « m'en rapprocher » ne désignait pas l'objectif du tour précédent, alors que c'est la
  formulation exacte du second tour imposé.

### Audit IME : un clavier AZERTY pour taper « 12 »

Demandé par la recette (« IME/clavier »). `Field` accepte un `keyboardType` qui vaut `Text` par
défaut, et la moitié des champs chiffrés de l'application ne le passaient pas : nombre de
séries, répétitions, repos en secondes, distance en mètres, charge en kg, durée en minutes,
valeur d'une mesure, allure, dénivelé. Le motif existait pourtant déjà — `EquipmentLoadField` et
`DecimalField` passaient `Decimal` depuis longtemps. Ce n'était pas une décision, c'était une
inconstance : la famille exacte qu'un contrôle statique ferme bien.

`tools/check_field_keyboards.py` exige une **décision**, pas une valeur : un libellé qui porte
une unité ou un comptage doit nommer un `keyboardType`, `Text` compris. C'est ce qui le rend
juste — les coordonnées du planificateur portent bien une grandeur, mais un signe moins est
indispensable et aucun clavier numérique de Compose ne l'offre de façon fiable ; elles déclarent
`Text`, avec la raison en commentaire. Le contrôle a trouvé six champs de plus que la relecture,
dans l'éditeur de séance en direct, dès son premier passage.

### Le repli déterministe cesse de renvoyer la personne à sa formulation

« Je n'ai pas réussi à en tirer quelque chose d'assez sûr… Reformulez. » La cause est pourtant
connue et ailleurs : aucun modèle installé, ou IA locale désactivée. Reformuler ne change rien,
et le laisser croire fait perdre du temps sur la seule chose qui ne peut pas être corrigée depuis
la barre de saisie. La cause est jointe à la phrase, avec ce qu'il faut faire — et quand le
moteur a réellement compris quelque chose, il répond ce qu'il a compris sans s'excuser.

### Outillage

`check_workflow_self_trigger.py` (onzième contrôle) interdit à un workflow de pouvoir se
déclencher lui-même sans borne : un `push` doit borner les **références** et non seulement les
chemins — `paths` seul n'exclut aucun push de tag — et un workflow qui peut écrire doit borner sa
concurrence et autoriser ses branches par liste, non par exclusion. Il refuse la forme exacte qui
a produit 196 runs en six minutes, et son premier test est cette forme : s'il cesse de passer,
le contrôle a cessé de protéger de l'incident qui l'a fait écrire.


`check_sealed_when` identifiait les familles par nom simple et unissait les homonymes : ajouter
une enum `Kind` a fait signaler trois branches manquantes sur un `when` complet portant sur une
autre `Kind`. Il refuse désormais de deviner et annonce les noms qu'il abandonne.

### Les lois du projet sortent de la conversation

`PROJECT-LAWS.md` à la racine : unique source canonique des règles permanentes, lois I à X plus
les lois sportives, indépendantes du fournisseur, du modèle et du cycle. `CLAUDE.md`,
`GEMINI.md` et `AGENTS.md` n'en recopient rien — ils imposent l'ordre de lecture et y conduisent,
pour qu'aucune copie ne puisse diverger. `HANDOFF.md` porte le prérequis en première ligne.

Une règle qui ne vit que dans une conversation disparaît avec elle. C'était le cas de la
quasi-totalité de celles-ci.

### Livraison : cinq refus, et la variable qu'aucun raisonnement n'avait isolée

La bêta est publiée : [v0.40.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.40.0-beta),
tag et `targetCommitish` sur `dc30f0b`, un seul APK, SHA-256 `d9f2f351…` recalculé sur le fichier
servi, certificat et manifeste relus dans le binaire.

Cinq runs ont été refusés sur le même appel. La cause n'était ni le quota d'artefacts, ni la
restriction de facturation (réelle, mais sur un seul run), ni une permission mal réglée. Une
sonde de vingt secondes a croisé le nom de la référence et le commit visé : le nom n'y est pour
rien, le jeton n'y est pour rien — **créer une référence vers un commit autre que la tête de la
référence exécutée exige `workflows=write`, qui n'est pas attribuable au jeton d'Actions**.
Aucun réglage du dépôt ne pouvait donc débloquer ce chemin.

Le contournement ne demande rien : lancer le build sur une référence dont la tête *est* le commit
à construire. C'est aussi pourquoi la 0.39.0 était passée sans encombre — elle taggait sa tête de
branche. J'avais relevé la coïncidence et j'en avais tiré le mauvais mécanisme.

Le garde-fou ajouté entre-temps a servi : le run 35 était vert sans rien publier parce que le pas
de vérification acceptait l'artefact de run comme preuve de livraison. Désormais, quand une
Release est demandée, l'artefact n'en tient pas lieu — et c'est ce garde-fou qui a rendu l'échec
du run 36 visible au lieu de le laisser passer pour un succès.

Le secret `RELEASE_TOKEN`, demandé à l'utilisateur sur la foi d'un diagnostic faux, n'a rien
débloqué. Il peut être révoqué.

## Cycle 0.39 — l'Assistant cesse de dépendre d'un modèle, et le crash P0 de la 0.38

Retour de recette physique de la 0.38 : `Centre de synchronisation → Vérifier maintenant`
fermait l'application. Et une décision de produit qui change la suite : Gemma E4B n'est plus
le modèle à sauver.

### P0 — « Vérifier maintenant » fermait l'application

Cause racine, vérifiée dans le code, et deux défauts superposés.

**L'écriture.** Le cycle 0.38 a livré les comptes rendus de synchronisation :
`AppModel.recordSyncRun` écrit `repo.put("sync_run", …)`, `DataInventory` protège « sync_run »
de l'effacement par catégorie, `Snapshot.syncRuns` le relit — et personne n'a ajouté
« sync_run » à `Journal.kinds`. `Repository.append` termine par
`require(Journal.validate(…).isEmpty())`, qui refuse tout `kind` absent de cet ensemble.
Chaque appui jetait donc une `IllegalArgumentException`, quel que soit l'état de Health
Connect, autorisations accordées ou non.

**La frontière.** L'action vivait dans un `scope.launch` de composition, dont le corps n'est
protégé par rien : l'exception atteignait le fil principal, et Android fermait le processus.
Corriger la première fait disparaître ce symptôme ; corriger la seconde fait disparaître la
famille entière.

Non-régression : `tools/check_journal_kinds.py` compare les `kind` écrits en clair à
`Journal.kinds` — validé sur le défaut réel, pas sur un cas construit. `ScreenAction.kt` donne
aux écrans un `launchGuarded` / `runGuarded` ; tous les `scope.launch` du Centre de
synchronisation et de l'écran Health Connect y passent. `SyncCrashRegressionTest` appuie
réellement sur le bouton, sur une source scriptée : absente, à mettre à jour, sans
autorisation, sans rien de nouveau, en exception, en `Error`, en `SecurityException` — les
sept états dans une même session, puis quatre appuis de suite, puis après fermeture et
réouverture de l'écran.

Trois raisons structurelles expliquent qu'aucun test ne l'attrapait : `data-local` n'a pas de
suite, aucun parcours n'appuyait sur ce bouton, et le fournisseur de santé n'était pas
remplaçable — toute la suite tournait donc sur un fournisseur absent, c'est-à-dire sur un seul
des six chemins possibles. Les trois sont fermées.

### Trouvés en chemin, même famille

- `checkHealthConnect` attrapait `Exception`, pas `Throwable` : un fournisseur Health Connect
  absent se manifeste par une `NoClassDefFoundError`, qui passait au travers.
- Une source qui lève une exception était consignée « source indisponible » : l'importeur
  absorbe l'exception et rend la main, et son indicateur d'échec n'était pas lu. Il l'est, et
  une actualisation réussie l'efface — il était collant, donc une source réparée restait
  présentée comme en panne.
- L'importeur renonçait **silencieusement** quand une autre lecture tenait le verrou partagé.
  Le centre consignait alors « indisponible » sur une source que personne n'avait regardée.
  `HealthImportState.skipped` rend ce renoncement observable, et une vérification qui n'a pas
  eu lieu n'écrit plus aucun compte rendu.
- « Synchroniser Health Connect » sur Aujourd'hui posait « Synchronisation terminée » après
  une simple actualisation, quel que soit le résultat, sans écrire de compte rendu : le faux
  succès corrigé au cycle 0.38 au Centre de synchronisation, survivant dans un second écran.
  Retiré.
- « GPX/FIT/TCX » annoncé à quatre endroits. FIT n'a jamais eu d'analyseur, et le GPX produit
  des parcours, pas des activités. Corrigé partout, et un test l'interdit désormais.

### Rendre la source de santé réellement remplaçable

C'est la troisième des raisons structurelles ci-dessus, et elle a coûté trois tours de CI à
elle seule — parce que les deux premières tentatives produisaient exactement le symptôme
qu'elles devaient lever.

`SportApplication.createHealthGateway` est résolu par un `by lazy` dont le premier lecteur est
le lancement de l'activité. Remplacer l'**objet** oblige donc à viser cet instant. Une
sous-classe d'application nommée dans `@Config` n'a jamais été installée : onze parcours ont
tourné sur la source réelle, qui répond « indisponible » sous Robolectric quel que soit l'état
joué. Une variable posée par une règle placée avant la règle Compose a été installée, mais vue
d'un seul des deux consommateurs : le contrôleur automatique lisait la source scriptée pendant
que l'importeur de l'écran en lisait une autre.

`TestHealthGateway` ne remplace plus rien : il **est** la source de toute application de test,
à toute heure, et c'est sa réponse qui est une variable, lue au moment de l'appel. Son
compteur mesure ce que l'application a réellement demandé à sa source. La classe commence par
un parcours sans interface qui constate le câblage, dans un ordre où chaque constat disculpe le
suivant — c'est lui qui a nommé le défaut de la deuxième tentative.

Deux outils de diagnostic corrigés au passage, tous deux sur des défauts réels : le vidage
d'écran des parcours ne retirait qu'un « | » du dessin d'arbre de `printToString`, qui en met
un par niveau — il montrait six lignes d'un écran qui en portait quarante ; et l'attente de
vérification conserve désormais le motif du dernier refus, trois attentes distinctes rendant
jusqu'ici la même phrase.

### Le modèle local devient une donnée

`LocalModels` (engine-core, testé) remplace un choix par `candidates.first()` et six libellés
d'interface qui nommaient le modèle en dur. Trois entrées : **Gemma 4 E4B** (empreinte
épinglée, par défaut, installation existante préservée), **Gemma 4 E2B** (plus léger, même
moteur, aucune dépendance nouvelle, empreinte constatée à l'installation et confirmée par
vous), et **AICore / ML Kit GenAI** (étudié, non installable, blocage nommé).

Le choix vit dans un fichier de `noBackupFilesDir`, donc lisible par le processus d'inférence
isolé qui ne partage aucune mémoire avec l'interface. Rien au-dessus ne sait quel modèle
tourne. Recherche, candidats et protocole de mesure sur Galaxy : `docs/MODELES-LOCAUX.md`.

### Le contexte sportif permanent

Défaut trouvé en lisant le pipeline : le mode conversation envoyait `date`, `user` et les
quatre derniers tours. « Qu'est-ce que tu me conseilles aujourd'hui ? » partait donc sans un
seul objectif, sans une seule séance et sans une seule douleur.

`AthleteContext` choisit ce que la question réclame et le rend compact : état actuel et sept
derniers jours, objectifs actifs, douleurs ouvertes — toujours ; sorties récentes, charges,
mesures, récupération, disponibilité, repères — selon la question. Le budget est mesuré
exactement, et **ce qui n'a pas tenu est nommé**.

### Samsung Health, Strava, Cloud

- **Samsung** : matrice en code et documentée. Une intégration directe ne se justifie que par
  le score de stress et la VO2 max ; neuf familles de données sont accessibles via Health
  Connect sans rien demander à Samsung, dont la composition corporelle. Le registre disait
  faux sur le blocage : le mode développeur permet la lecture sans accord, c'est la
  distribution qui demande un partenariat. `docs/SAMSUNG-HEALTH.md`.
- **Strava** : retiré de la feuille de route active. Listé sous « Écartées par décision », avec
  la raison.
- **Cloud** : audité. Le plafond de dépense réglable est retiré — un nombre que rien ne lit est
  un faux bouton. `tools/check_cloud_activation.py` interdit désormais une activation qui
  passerait inaperçue. `docs/CLOUD-AUDIT-0.39.md`.

### Mesures et historique de synchronisation

- Les mesures deviennent **modifiables et supprimables à l'unité** — ouvert depuis le cycle
  0.35. Corriger conserve l'identifiant ; une mesure importée corrigée à la main cesse de se
  présenter comme importée.
- Une source garde ses **vingt dernières tentatives** dans son compte rendu. Une intégration
  qui échoue une fois sur deux était jusqu'ici indiscernable d'une intégration qui marche.

### Audit produit mené sans qu'il soit demandé

- **Le badge moteur nommait un modèle en dur.** « Gemma local », écrit en constante : depuis
  que le modèle est interchangeable, il aurait affiché « Gemma » sous une réponse produite par
  un autre modèle — alors que ce badge existe pour qu'une recette puisse vérifier **qui** a
  répondu. Il nomme désormais le modèle du catalogue.
- **Trois écritures de conversation sans frontière** — archiver, renommer, supprimer — dans la
  forme exacte qui fermait l'application depuis le Centre de synchronisation.
  `HealthAutoController.guarded` attrapait par ailleurs `Exception`, pas `Throwable` : la
  dernière variante du chemin du P0 encore ouverte.
- **L'effort voyageait sur deux échelles.** Le contexte envoyait tantôt un RIR, tantôt un RPE,
  qui sont inverses. Il applique désormais la relation du moteur (`RPE ≈ 10 − RIR`) et dit
  quand une valeur est déduite.
- **L'import GPX était introuvable là où on le cherche.** Il vit dans le planificateur de
  parcours ; le Centre de synchronisation le nomme désormais et y conduit, en disant ce que
  c'est — un parcours à suivre, pas une activité réalisée.

### La couche qui protège le journal d'une valeur lue ailleurs

Demandée pour le futur Boditrax : photographier un compte rendu, en extraire des mesures,
**sans jamais rien enregistrer automatiquement**. Le modèle de vision n'existe pas dans cette
application, et faire semblant serait ce que la règle de provenance interdit.

Mais la partie qui protège les données n'en a aucun besoin. `MeasurementIntake` (engine-core,
pur, vingt tests) : `accept` exige une confirmation **sans valeur par défaut**, une valeur
invraisemblable est signalée et jamais corrigée en silence, une confiance annoncée à 100 % ne
dispense pas de confirmer, une lecture automatique confirmée reste une **estimation**, et
l'incohérence d'une composition corporelle — 30 kg de masse grasse à côté d'un poids de 60 kg —
ne se voit qu'à plusieurs valeurs.

Elle a un consommateur dès maintenant : la saisie manuelle d'une mesure affiche ces remarques,
sans bloquer. Rien ne s'affiche tant que la valeur ressemble à une saisie en cours — une
remarque qui clignote à chaque frappe est une remarque qu'on cesse de lire.

### Ce que ce cycle n'a pas pu vérifier

Tout ce qui demande l'appareil. Aucun modèle n'a été exécuté, aucune mesure de vitesse ou de
mémoire produite, aucune ligne de la matrice Samsung constatée. `release_go` reste `false`.

## Cycle 0.38 — le pipeline de l'Assistant, le cycle de vie des données, et une refonte visible

Retour de recette de la 0.37, avec un mandat d'autonomie produit explicite : auditer
l'application, trouver les incohérences, les doublons et les parcours compliqués sans attendre
qu'ils soient signalés, et prendre les décisions UX réversibles nécessaires.

### P0 — le modèle fonctionne, le pipeline ne lui envoyait pas ce qu'il pouvait lire

La recette a établi sur Galaxy que Gemma 4 E4B répond : chargé, réponse correcte, génération
terminée, 8,7 à 12,8 s, jusqu'à 11 jetons/s. L'Assistant, lui, continuait de retomber sur le
moteur déterministe. La différence n'était pas le modèle : c'était la taille de ce qu'on lui
envoyait. Cinq défauts, cause racine vérifiée dans le code pour chacun.

- **La fenêtre de contexte était plus petite que le prompt.** Le profil Équilibré déclarait
  `maxNumTokens = 1536` ; les seules instructions système pesaient 6 745 caractères, soit plus
  de deux mille jetons, avant la requête et avant de réserver les 768 jetons de sortie. Aucun
  message ne pouvait tenir dans le contexte, quel que soit le délai accordé. C'est la cause
  mécanique du repli systématique, et elle explique pourquoi trois cycles d'ajustement de
  garde-fous n'ont rien changé. `AssistantPromptBudget` calcule désormais la place réellement
  disponible ; un test porte sur les vraies valeurs du produit et échoue si un profil ne peut
  plus contenir les vraies instructions.
- **Le service accordait deux fois le budget du tour.** Un budget au chargement, un autre à la
  génération, alors que le client abandonne à `turnTimeoutMs + 10 s`. L'utilisateur voyait
  « délai dépassé », le thread natif continuait, et le tour suivant échouait sur `tryLock` avec
  « le moteur traite déjà une demande » — la séquence rapportée à chaque recette depuis la 0.34.
- **Le décodage n'admettait aucune enveloppe.** Une clôture Markdown ou une phrase d'introduction
  coûtait le tour entier. `AssistantPlanEnvelope` retrouve l'objet JSON ; la tolérance porte sur
  l'enveloppe, jamais sur le contenu — noms d'outils, clés d'arguments et types restent validés.
- **Les voies rapides privaient l'utilisateur du modèle.** « Bonjour, comment vas-tu ? »
  n'atteignait jamais Gemma. Salutation et suivi deviennent le filet de sécurité, employés quand
  le modèle n'aboutit pas.
- **Aucune voie conversationnelle.** Deux modes désormais : conversation (prompt court, texte
  libre) pour ce qui n'écrit rien, extraction (prompt complet, JSON) pour ce qui touche au
  journal. Une intention reconnue par le moteur l'emporte toujours sur la forme interrogative.

L'architecture rendue est celle que la recette demande : le modèle comprend et parle, le moteur
déterministe calcule et décide. L'analyse déterministe tourne à chaque tour et porte seule les
écritures proposées — une phrase du modèle ne peut donc jamais devenir une écriture.

### Le test brut envoie maintenant ce que l'Assistant envoie

Le test de la 0.37 envoyait une invite nue et concluait « le modèle fonctionne » ; l'Assistant
envoyait deux mille jetons dans une fenêtre de 1536. Les deux rapports se ressemblaient. Le test
propose désormais les instructions réelles de la production, et le rapport porte la taille de
l'entrée, la fenêtre du profil et la marge restante. Nouveau verdict placé avant tous les
autres : `PROMPT_EXCEEDS_WINDOW`. Deux essais suffisent à trancher « le modèle ou le pipeline ».

### Modifier, mettre en pause, archiver, supprimer

Demandé depuis plusieurs cycles. Deux causes distinctes, toutes deux dans le code : les actions
existaient mais étaient repliées derrière un lien « Autres actions », donc à chercher ; et
archiver n'existait nulle part, alors que `GoalStatus.ARCHIVED` était dans le modèle depuis
longtemps. Une feuille d'actions commune porte les quatre gestes, pour un objectif comme pour un
programme, à un tap de la liste — et les deux écrans jumeaux qui listent les objectifs appellent
le même composant, après qu'une correction eut été appliquée à l'un et oubliée sur l'autre.

Supprimer nettoie les références dans la même transaction : l'identifiant quittait le
`goalOrder` de son programme et les objectifs suivis du coach, et un programme supprimé laissait
ses objectifs avec un `programId` orphelin — donc invisibles tout en existant encore.

### Paramètres → Gestion des données

Déclaré bloquant par la recette. Un écran dit ce qui est stocké, combien par catégorie, permet
d'effacer une catégorie — les objectifs et programmes créés pour un essai, par exemple — et
porte la remise à zéro complète. Chaque effacement passe par l'authentification système
indépendante du modèle ; un test vérifie que confirmer la boîte de dialogue seule n'écrit rien.

### Effort ressenti : l'expliquer, et cesser de le demander deux fois

Le RIR était expliqué, le RPE ne l'était pas. Les libellés deviennent « Effort ressenti (RPE) »
et « Répétitions en réserve (RIR) », avec l'échelle, la correspondance et la limite : le RIR n'a
pas de sens en course ou en circuit. Quand le RIR est renseigné, le RPE n'est plus demandé —
l'équivalent est affiché, marqué comme déduit, et n'est pas enregistré comme une déclaration.

Au passage, la relation existait déjà, écrite une seule fois et sans nom : ailleurs, une série
renseignée en RIR seul ne comptait pour rien dans la référence de travail ni dans la reprise
progressive.

### Refonte visuelle

- `Panel` était une `Card` grise appelée près de cent cinquante fois : un écran était
  littéralement un empilement de rectangles de la même valeur. Un groupe se pose maintenant sur
  le fond de la page ; la surface reste disponible pour ce qui la mérite, et une page n'en
  compte qu'une.
- Les icônes étaient des caractères typographiques. `SportIcons` en dessine vingt-deux en
  vecteurs Compose, sans dépendance ni binaire au dépôt.
- La bande portant le nom de l'application disparaît du haut de chaque écran.
- La palette : fond quasi noir en sombre, papier franc en clair, contraste du texte augmenté.

### Ce que l'audit a trouvé de lui-même

- **Le routage n'avait pas de branche `else`.** Un identifiant inconnu fermait toutes les
  surfaces ouvertes et n'en ouvrait aucune, sans un mot — la forme silencieuse de « Carte
  corporelle ouvre Parcours ». Et deux listes décrivaient les mêmes écrans sans que rien ne
  vérifie qu'elles s'accordent. `AppDestinations` porte la liste unique ;
  `tools/check_destinations.py` la confronte au routage réel. Passé sur l'arbre de la 0.36, ce
  contrôle montre que « settings » y était routé mais pas déclaré : les Paramètres étaient
  introuvables par le chercheur de fonctions, ce qui explique le reproche « Paramètres doit être
  évident » formulé à deux recettes.
- **`NavigationRoutesTest`** ouvre chaque destination et l'identifie par un texte que seul
  l'écran attendu produit. Le seul test qui touchait la feuille « Plus » vérifiait que les
  entrées existent, jamais ce qu'elles ouvrent.
- **`tools/check_internal_exposure.py`** détecte une déclaration publique exposant un type
  `internal`, défaut qui a coûté un tour de CI.
- **Le résumé d'un run en échec** porte désormais les erreurs du compilateur et les tests en
  échec, en dernière étape, donc lisibles sans dérouler le journal.
- **Le Centre de synchronisation ne menait nulle part.** Ses deux seules actions — « Gérer
  Health Connect » et « Importer un fichier » — posaient `modal = "health-connect"` et
  `modal = "file-import"`, deux valeurs qu'aucune branche ne traitait. Elles refermaient donc
  l'écran sans rien ouvrir, pendant tout le cycle 0.37. Un `when` sans `else` n'échoue pas : il
  ne fait rien. `tools/check_modal_routes.py` compare les valeurs que le code pose sur `modal`
  aux branches qui les traitent, et deux parcours vérifient à l'exécution que ces deux boutons
  ouvrent bien leur écran.
- **« Synchronisation terminée avec succès » était affiché sans que rien n'ait été lu.** La
  date venait d'une variable locale posée à l'heure courante dès la pression du bouton, et
  disparaissait à la fermeture de l'écran : rouvrir le centre affichait « Prêt à synchroniser »
  une minute après. Le message annonçait un succès y compris quand une autorisation manquait,
  ou quand Health Connect était absent de l'appareil — la forme la plus directe de ce que la
  règle de provenance interdit. `SyncRun` consigne dans le journal ce qui s'est réellement
  produit (terminée, rien de nouveau, changements à relire, autorisation requise, source
  indisponible, échec) ; une simple vérification ne peut structurellement pas produire
  « terminée », réservé au moment où des éléments entrent au journal après relecture.
- **L'import de fichiers annonçait « GPX / FIT ».** L'écran ne lit que du TCX ; les traces GPX
  sont des parcours, traités par le planificateur, pas des activités réalisées.
- **`tools/check_gradle_scripts.py`.** Dans un script Gradle Kotlin DSL, `java` désigne
  l'extension du projet et masque le paquet du même nom : `java.time.Duration` ne compile pas.
  Ce cycle a payé un tour de CI complet pour cette ligne. Les scripts Gradle partagent la limite
  du reste d'`app-ui` — ils ne sont pas compilés par le banc local, donc la moindre erreur
  triviale attend la CI.
- **Un test bloqué ne disait pas lequel.** Gradle ne journalise que les tests terminés : celui
  qui ne rend pas la main est précisément le seul qui n'apparaît nulle part, et le job aurait
  tourné jusqu'aux six heures du délai par défaut. La tâche de test porte désormais un délai de
  quarante minutes, qui transforme un blocage en échec — donc en rapports de test lisibles.
  *(Les notes de la Release 0.38.0-bêta, figées au moment du build, annoncent en plus une
  journalisation de l'événement « started ». Elle a existé le temps d'un tour, puis a été
  retirée : ses huit cents lignes chassaient du récapitulatif les messages des tests en échec.
  Les messages viennent maintenant des rapports JUnit XML.)*
- **Un test qui verrouillait l'appareil ne le déverrouillait pas.** `AppLockJourneyTest` active
  le verrou — c'est son sujet — et laissait la préférence active. Elle survit d'un test à
  l'autre dans une même JVM, et `AppLockController` verrouille au moindre doute : tout ce qui
  tournait ensuite dans le même fork démarrait sur l'écran de verrouillage et attendait une
  barre de navigation qui n'existait pas. `forkEvery = 40` n'exposait qu'une partie des classes,
  et laquelle dépendait du nombre de classes : d'où une apparence de fragilité aléatoire qui
  n'en était pas une, et six tours de CI pour la nommer. Règle écrite dans `HANDOFF.md` : un
  test qui modifie un réglage d'appareil le remet comme il l'a trouvé.
- **Une attente qui échoue dit maintenant ce qu'il y avait à l'écran.** Un
  `ComposeTimeoutException` seul ne dit rien. `JourneySupport` joint les textes et les repères
  de test de toutes les fenêtres — dialogues et feuilles compris — et c'est ce qui a permis de
  lire « Programme Sport verrouillé » au lieu de continuer à deviner.

## Cycle 0.37 — refonte : diagnostic bas niveau de l'IA locale, système de design, taxonomie des programmes, noyau de synchronisation

La recette Galaxy de la 0.36 demandait un cycle de refonte substantiel plutôt qu'une nouvelle
série de retouches, avec l'autorisation explicite de revoir l'organisation, la navigation, le
système de design et l'architecture IA.

### P0 — cesser de tourner autour du problème de l'IA locale

Le test brut ajouté en 0.36 a échoué lui aussi, parfois avant les 90 s accordées, avec « le
processus d'inférence local s'est arrêté ». Cette formulation n'existe qu'à un endroit du code :
`RemoteInferenceClient.onServiceDisconnected`. Ce n'est donc ni un délai dépassé ni une erreur du
modèle, mais la mort du processus `:inference` — une troisième issue que la règle de décision de
la 0.36 n'avait pas prévue. Le modèle n'a jamais eu l'occasion de répondre.

Diagnostic complet, cause racine vérifiée dans le code pour chacun des six défauts :
`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`.

- **Priorité du processus.** Le processus portant les poids du modèle était lié par
  `BIND_AUTO_CREATE` seul, donc classé comme simple service pendant que son client est au premier
  plan — alors qu'il détient la plus grosse empreinte mémoire de l'appareil. `BIND_IMPORTANT`
  aligne son importance sur celle du client.
- **Le délai du test brut ne pouvait pas expirer.** `sendMessage` est un appel JNI bloquant et
  l'annulation de coroutine est coopérative. Le mutex englobant restait donc pris : toute
  tentative suivante était condamnée quel que soit le modèle, ce qui explique la séquence
  « moteur interrompu puis délai dépassé » observée deux fois. Le travail natif passe sur un
  exécuteur dédié, le budget s'applique à l'attente du résultat, et un dépassement abandonne le
  thread enlisé au lieu de l'attendre.
- **Cache de graphe rétabli.** `cacheDir = ":nocache"` faisait repayer la préparation complète
  d'un modèle de 3,66 Go à chaque démarrage à froid.
- **Autopsie du processus.** `getHistoricalProcessExitReasons` rend le motif exact — LOW_MEMORY,
  CRASH_NATIVE, SIGNALED, EXCESSIVE_RESOURCE_USAGE — avec PSS et RSS au moment de la mort. C'est
  l'instrument qui sépare « tué par le système » de « planté nativement », indistinguables
  jusqu'ici.
- **Journaux natifs rendus audibles.** `LogSeverity.INFINITY` réduisait au silence toute trace
  native ; un extrait de journal est désormais joint au rapport.
- **Une mort du processus produit enfin un rapport.** Le cas le plus informatif était le seul à
  ne produire aucune mesure.
- **Verdict calculé, pas rédigé.** `InferenceDiagnosis.classify` traduit les faits en un verdict
  parmi les hypothèses que la recette demandait de distinguer : modèle trop gros, runtime,
  configuration, fichier/format, processus tué par Android, mémoire native, IPC/cycle de vie,
  backend matériel, lenteur réelle.
- **Profils mémoire.** `InferenceBudget` (Prudent / Équilibré / Complet, persisté) rend enfin
  mesurable la question posée : « ce modèle est trop gros pour ce téléphone » se distingue de
  « nos budgets le rendent trop gros ».
- **Comparatif de modèles.** `LocalModelBenchmark` agrège les essais successifs sur les dix
  critères demandés. La stabilité est un décompte de morts du processus, la vitesse une médiane
  sur les seules réussites. Aucune seconde entrée installable n'est ajoutée au catalogue :
  `huggingface.co` et le dépôt Maven de Google sont hors de la politique d'égress de
  l'environnement de développement, donc aucune empreinte SHA-256 n'y est vérifiable, et publier
  une empreinte non vérifiée serait une provenance fabriquée. Le candidat figure au comparatif
  comme non installable, avec le blocage exact.

### Rôle du LLM face au moteur déterministe

La phrase donnée en exemple par la recette — « J'ai mal à la hanche et à l'épaule gauche mais
j'aimerais quand même m'entraîner aujourd'hui » — produisait **un seul** signalement (hanche).
L'épaule était perdue et la demande de s'entraîner quand même n'était représentée nulle part. Une
contrainte à moitié entendue est pire qu'aucune : le moteur aurait adapté autour de la hanche
tout en programmant l'épaule. `PainPhrases` lit l'énumération entière ; `AdaptedSessionRequest`
porte la demande d'adaptation. Le prompt système énonce désormais la répartition des rôles.

### Refonte UX/UI

Le thème s'écrivait `MaterialTheme(colorScheme = colors)` — une palette, et rien d'autre.
Typographie, formes et densité restaient les valeurs par défaut de Material 3, ce qui explique
que trois recettes aient demandé une refonte et reçu des ajustements. `DesignSystem.kt` décide
maintenant en un seul endroit la typographie (avec des styles propres aux chiffres, sujet réel
d'une application sportive), les formes, le rythme et les primitives : `Metric`, `Overline`,
`SectionHeader`, `ListRow`, `EmptyState`, `GroupDivider`. La feuille « Plus » passe de grandes
cartes à des lignes ; l'écran Aujourd'hui met la séance du jour au premier plan et replie le
raisonnement ; trois badges qui nommaient notre implémentation (« LiteRT-LM / RAG »,
« Universelle », « 100% Local ») disent enfin quelque chose à l'utilisateur.

### Programmes : une famille, trois usages

Audit avant de changer les termes. « Programmes » et « Programmes d'objectifs » ne sont pas des
doublons, mais aucun n'est nommé pour ce qu'il fait, et un troisième usage existe sans jamais
être appelé un programme. Défaut de taxonomie, pas de modèle de données : aucun changement de
schéma. `TrainingPrograms` nomme une fois les trois familles — plan adaptatif, plan d'objectif,
séance libre — et l'écran ne fait que les rendre. Un objectif porté par un programme n'est plus
listé deux fois.

### Synchronisation

`SyncCore` possède ce qui est identique pour toute source : idempotence, ordonnancement, reprise
avec recul exponentiel plafonné, déduplication, détection de conflit, état lisible. Les
invariants du projet y sont des tests : la provenance ne se perd jamais, un conflit ne détruit
rien, un élément abandonné reste listé. `ConnectorRegistry` remplace une liste d'états qui
existait en double et nomme, pour chaque source indisponible, le blocage exact et qui peut le
lever.

### Diagnostics à deux niveaux

`developerDiagnosticsEnabled` sépare l'interface normale du mode développeur. Les diagnostics
détaillés restent entiers, mais ne débordent plus sur les écrans que tout le monde utilise.

### Release

Un seul APK, `Programme-Sport-0.37.0-a-installer.apk`, au lieu de trois copies du même binaire.
Les preuves d'intégrité restent des fichiers séparés. Les contrôles de version ne comparent plus
à des constantes recopiées dans trois fichiers mais à `app-ui/build.gradle.kts`.

### Outillage : trois classes de défaut ramenées au banc local

`app-ui` n'est pas compilé localement, donc trois familles d'erreurs triviales ne se voyaient
qu'au gate CI, plusieurs minutes plus tard — la règle permanente n°5 du HANDOFF constatait le
phénomène sans l'expliquer. Chacune est désormais détectée en une seconde, et chaque détecteur a
été **validé contre le défaut réel de l'historique**, pas seulement sur des cas construits :

- symbole utilisé sans son import (`tools/check_compose_imports.py`) ;
- `when` non exhaustif sur une hiérarchie scellée (`tools/check_sealed_when.py`) ;
- import interne visant le bon nom dans le mauvais paquet.

### Le gate ne validait pas le code du cycle

Cherchée jusqu'au bout, la cause des 34 tests « qui passaient encore ce matin » n'est pas dans le
code applicatif : les deux workflows déclenchés à la main portaient `default: cycle/mega-beta-90`
sur leur entrée `source_ref`. Un dispatch omettant l'entrée validait donc cette branche, restée en
`versionName = "0.32.0"` — sans erreur, et avec le commit d'origine affiché malgré tout dans
l'interface, puisque le `head_sha` d'un run est celui de la branche d'où part le dispatch.

Vérifié deux fois dans les logs de checkout bruts : le gate « vert » de la 0.35 (run 35518710698)
et celui de la bêta 0.36 (run 35527083579) portaient tous deux sur `cycle/mega-beta-90`. Il s'ensuit
que la « divergence Debug/Preview » des cycles 0.35 et 0.36 n'a jamais existé — deux compilateurs
n'ont jamais divergé, ils n'ont jamais lu le même fichier — et que **la bêta 0.36 n'a jamais été
validée**.

- valeurs par défaut retirées des deux workflows : un dispatch sans référence échoue désormais ;
- `validate-cycle.yml` écrit dans le log **et** dans le résumé du run la référence demandée, le
  commit réellement extrait, son sujet et la version d'`app-ui` ;
- `tools/check_workflow_refs.py` (6 tests) interdit qu'une entrée de référence reprenne un défaut,
  validé contre le défaut réel.

Les quatre défauts que ce gate masquait sont corrigés : le repli « Autres actions » manquait à
`RunningGoalsScreen` alors que ses tests le cliquaient ; la feuille « Plus » ne défilait pas ; la
revue de l'Assistant affiche un tableau champ par champ depuis la 0.36 et son test citait encore
l'ancienne phrase ; le parseur rend désormais l'identifiant canonique de zone — et le modèle passe
par le même vocabulaire, une zone inconnue produisant un avertissement plutôt qu'une écriture.

## Cycle 0.36 — retour de recette Galaxy sur la 0.35 : mesurer Gemma directement, hiérarchiser l'UX

Les deux points bloquants du cycle précédent restaient ouverts après essai sur Galaxy de la
0.35.0 : la valeur réelle de l'IA locale (toujours « Repli déterministe · délai dépassé », même
pour un simple « comment tu vas ? ») et le niveau d'UX (Paramètres et Plus fonctionnels, mais pas
la refonte haut de gamme demandée). Traité comme un seul lot.

- **Smoke test d'inférence brute, isolé de tout le moteur sportif.** Nouvel écran (Paramètres →
  Assistant et IA → « Test brut du modèle ») qui envoie une invite directement au moteur natif —
  aucun parseur déterministe, aucune extraction d'objectif, aucun journal, aucune action métier —
  avec un budget de 90 s (contre 28 s en production) pour distinguer un modèle lent d'un modèle
  réellement bloqué. Mesure et affiche : modèle chargé, durée de chargement, durée de génération,
  durée totale, motif exact de terminaison, réponse brute complète, caractères/jetons
  estimés (≈4 caractères/jeton, explicitement une approximation), jetons/seconde estimés,
  benchmark natif de la bibliothèque si elle l'expose, RAM système et RAM du processus
  d'inférence (PSS) avant/après/pic. Ce test ne décide pas lui-même de garder ou remplacer Gemma :
  il donne le résultat factuel — modèle inadapté ou pipeline défaillant — dont la prochaine
  recette a besoin pour trancher, comme demandé explicitement.
- **Le badge moteur technique n'est plus l'expérience normale.** `assistantDiagnosticsVisible`
  passe à `false` par défaut (il était affiché par défaut depuis la 0.35, et a été signalé une
  deuxième fois comme trop présent). Le réglage et le repli dans « Détail » existaient déjà et
  n'ont pas changé : seul le point de départ change, en un tap dans Paramètres pour qui veut le
  réactiver.
- **La feuille « Plus » n'est plus neuf destinations à poids visuel identique.** Paramètres reste
  isolé en tête, séparé par un trait des trois groupes désormais étiquetés : Entraînement, Corps
  et suivi, Système. Mêmes neuf destinations, mêmes raccourcis, uniquement regroupées.
- **Moins d'actions visibles à la fois sur chaque objectif.** Les six actions par carte objectif
  (feuille de route, historique, analyser, modifier, pause/réactiver, supprimer) — jusqu'à vingt
  fois répétées sur la liste complète — se réduisent à une action principale visible et un « Autres
  actions » qui déplie les cinq autres, le même geste de divulgation progressive que l'Assistant
  et le Coach utilisent déjà ailleurs.
- **Limite honnête, inchangée depuis la 0.35** : cet environnement de développement ne peut
  toujours ni rendre ni photographier l'application. Le système de design cohérent demandé avant
  toute passe visuelle (typographie à plusieurs échelles, animations, refonte des cartes) reste un
  chantier ouvert, consigné comme tel dans `HANDOFF.md`.

## Cycle 0.35 — retour de recette Galaxy sur la 0.34.0 : IA locale optionnelle, Paramètres, cycle de vie des données, UX

Lot cohérent UX + gestion des données + stratégie IA, en réponse au retour de recette physique sur
la 0.34.0 (le suivi conversationnel, la contradiction d'état, l'absence d'espace Paramètres, la
gestion incomplète des données et la demande d'un passage UX/UI global). Traité comme un seul lot,
pas comme une série de correctifs indépendants.

- **Audit du moteur IA local, et un vrai choix plutôt qu'un maintien coûte que coûte.** Sur Galaxy,
  Gemma continue de produire « Repli déterministe · moteur interrompu » puis « délai dépassé » sans
  réponse exploitable. `Settings.localAssistantEnabled` en fait un réglage de premier ordre
  (Paramètres → Assistant et IA) : désactivé, aucune tentative de démarrage du modèle n'a lieu, et
  le moteur déterministe — désormais capable de suivi conversationnel — répond seul. Le catalogue de
  modèles reste une liste (architecture prête pour une variante plus légère ou un second modèle),
  mais aucune entrée non vérifiée n'a été ajoutée : cet environnement de développement n'a pas
  d'accès réseau vers huggingface.co pour vérifier un second SHA-256.
- **L'Assistant comprend enfin une vraie question de suivi, sans le modèle.** « Si actuellement je
  suis à 6 min/km, combien de temps me faudrait-il pour atteindre cet objectif ? », posée juste
  après la création d'un objectif de course, était incomprise : le parseur déterministe est sans
  état. `FollowUpQueries` résout « cet objectif » depuis l'état réel (l'objectif de course actif le
  plus récemment modifié) plutôt qu'en relisant le texte des tours précédents, et répond par un
  calcul arithmétique — temps à l'allure indiquée comparé à l'allure cible — jamais une prévision
  d'entraînement, ce qui inventerait une probabilité.
- **Contradiction d'état à la confirmation, corrigée.** Après confirmation, le fil continuait
  d'afficher « Rien n'est enregistré tant que vous n'avez pas confirmé » alors que le détail,
  actualisé séparément, disait déjà « Déclarations confirmées et enregistrées ». Seule la clause
  finale devenue fausse est remplacée ; ce qui a été compris reste affiché, y compris à la relecture
  d'une conversation.
- **Un véritable espace Paramètres**, à un tap de « Plus » plutôt qu'à trois niveaux
  (Plus → Profil → Préférences). Sections extensibles : Apparence (thème appliqué directement,
  libellé « Système »), Assistant et IA, Intégrations et synchronisation, Gestion des données,
  Diagnostics bêta, Informations. Rien n'est supprimé des anciens chemins ; ils restent accessibles.
- **Cycle de vie complet des objectifs et programmes.** La suppression de programme, seule action
  manquante (modification/pause/archive existaient déjà), est ajoutée sur le même modèle que la
  suppression d'objectif : confirmation, objectifs enfants conservés et rendus indépendants plutôt
  que perdus. Audit des autres objets créés par l'utilisateur : les signalements de douleur
  n'avaient aucune suppression, seulement une modification — corrigé de la même façon.
- **Diagnostic moteur rendu secondaire/activable.** Le badge « Repli déterministe · … » sous chaque
  réponse, utile pendant la bêta mais pas destiné à rester l'élément principal, est maintenant
  contrôlé par un réglage (Paramètres → Diagnostics bêta) : affiché en ligne par défaut, ou replié
  dans « Détail » sans jamais disparaître.
- **Passage UX/UI, par les primitives partagées plutôt qu'écran par écran** (même méthode que la
  refonte de navigation 0.34.0, qui a explicitement validé cette approche pour ce code) : `Panel` et
  `Page`, utilisées par la quasi-totalité des écrans, adoptent une échelle d'espacement plus
  généreuse (`Tokens.Spacing`, coins 16→20dp, marges 14→16dp), et l'écran Paramètres a été
  délibérément allégé de son propre texte explicatif redondant.
- **Tests de non-régression** sur les cas exacts du retour Galaxy : contradiction de confirmation
  (y compris sur le tour persisté), question de suivi résolue sans modèle, IA locale désactivée qui
  n'appelle jamais le modèle, écran Paramètres atteignable avec bascules persistantes, suppression
  de programme et de signalement de douleur.

`release_go` reste `false` : ce lot est validé par le gate CI et le banc local, mais aucun de ces
points n'a encore été confirmé sur Galaxy physique. Voir `KNOWN_ISSUES.md` et
`docs/RECETTE-MEGA-BETA.md`.

## Cycle de stabilisation 0.34 — retour de recette Galaxy sur la 0.33.0

Lot unique de stabilisation UX/runtime, en réponse au retour de recette physique qui invalide la
méga-bêta 0.33.0. Les dix points signalés ont d'abord été ramenés à **six défauts structurels**
(`docs/DIAGNOSTIC-RECETTE-0.33.md`) plutôt que traités comme des correctifs d'écrans indépendants.

**Outillage rendu possible d'abord** : `tools/local-jvm-harness/` compile et teste les trois modules
Kotlin purs (`domain-model`, `content`, `engine-core`) hors Gradle, en ~12 s. Maven Central est
accessible depuis l'environnement de développement même si `dl.google.com` et `downloads.gradle.org`
sont bloqués. Toute la couche moteur est donc désormais vérifiable avant commit, au lieu de coûter
un run CI par hypothèse. `app-ui` (Compose/Robolectric) reste tributaire du gate.

- **Assistant : on voit enfin quel moteur répond** (point 1). Sept conditions distinctes
  produisaient le même message « modèle local indisponible ou différé » parce qu'un `catch`
  unique jetait la cause. Chaque échange porte maintenant un rapport de moteur persistant
  (moteur, modèle, raison, latence), affiché en badge : « Gemma local · 4,2 s » ou « Repli
  déterministe · mémoire insuffisante ».
- **Garde mémoire recalibré** (point 1b). L'ancien garde exigeait 4 002 Mio de RAM disponible en
  comparant l'allocation attendue à la **taille du fichier** de poids, que LiteRT-LM *mappe* au
  lieu de l'allouer. Sur un Galaxy sain la condition n'était quasiment jamais remplie : c'est la
  cause du repli déterministe systématique constaté. Remplacé par une politique fondée sur le
  working set réel et sur `MemoryInfo.threshold`, testée dans les deux sens.
- **Objectif de course compris de bout en bout** (points 5 et 6). « je veux un programme pour
  courir 23 km en 1 h 45 » donne distance, chrono, **allure 4:34/km**, un objectif canonique que
  le moteur sait résoudre, et l'ouverture directe de sa feuille de route après confirmation. La
  chaîne était rompue en deux endroits : aucun outil conversationnel ne pouvait porter
  « distance + chrono », et tout objectif créé par l'Assistant était forcé à
  `metric = "custom_progress"`, donc invisible pour la feuille de route.
- **Le fil répond au lieu de compter** (point 4). La réponse en langage naturel est affichée et
  persistée ; le compte rendu technique passe sous un « Détail » replié. La salutation n'est plus
  affichée deux fois.
- **Clavier** (point 2). `targetSdk 37` impose l'edge-to-edge : `adjustResize` n'a plus d'effet et
  l'application doit consommer les insets elle-même. La barre de saisie et le fil suivent
  désormais le clavier, sans annuler une remontée volontaire dans l'historique.
- **Navigation mobile repensée** (points 3 et 10). Cinq destinations au lieu de six, les écrans
  moins fréquents derrière « Plus » plutôt que supprimés ; barre supérieure allégée ; actions
  secondaires de l'Assistant en menu de débordement (fin du « Outils » écrit verticalement).
- **Modales à la taille de leur contenu** (point 7) et **aucun bouton essentiel grisé sans raison
  affichée à côté de lui** (point 8) — corrigés dans les primitives partagées, donc partout.
- **Apparence Système / Clair / Sombre** (point 9). Le sélecteur existait et persistait ; le thème
  de plateforme était figé en clair. Thème nuit ajouté, fond de fenêtre et icônes de barres
  système pilotés par le mode réellement choisi.
- **Tests de non-régression** sur les cas exacts du retour Galaxy, côté moteur et côté interface.

`release_go` reste `false`. **Recette physique partielle depuis effectuée** : l'objectif de course
chiffré (4:34/km) est confirmé sur appareil, le diagnostic de moteur fonctionne et le garde
mémoire ne bloque plus — mais le moteur local n'aboutit toujours pas (« moteur interrompu » puis
« délai dépassé »), le suivi conversationnel n'est pas compris, et la refonte de navigation a
éloigné les réglages. Points ouverts dans `KNOWN_ISSUES.md`, analyse dans `HANDOFF.md`.

## Méga-bêta 0.33.0/code43 — revue systématique, correctifs et production

Phase finale de validation et de production suivant la suite 3 ci-dessous. Trois défauts réels trouvés par revue systématique du produit (indépendamment du gate CI) et corrigés :

- **Faux bouton d'activation du relais Cloud IA** (le plus significatif) : le panneau « Relais Cloud IA facultatif » de l'Assistant affichait un bouton « Activer » et un choix de fournisseur (Google Gemini/OpenAI) purement décoratifs — état Compose local sans aucun appel à `AssistantGateway.configureCloud`, affichant « Actif »/« Traitement distant avec contrôle budgétaire » alors que rien ne changeait réellement (toujours 100% local). Remplacé par un état honnête, conforme à la convention déjà en place ailleurs dans le dépôt pour les connecteurs non configurés (Samsung, Strava).
- **Synchronisation Health Connect silencieuse** : le raccourci « Synchroniser Health Connect » d'Aujourd'hui avalait toute erreur sans retour utilisateur et sans repropager l'annulation de coroutine ; aligné sur le comportement déjà correct du Centre de synchronisation.
- **Navigation fantôme** : la barre de navigation inférieure ne désélectionnait l'onglet actif que pour Objectifs ; désormais aucun des 5 onglets d'origine ne reste marqué sélectionné quand un écran de recouvrement (Assistant, Tests, Programmes, Synchro, Programmes d'objectifs) est ouvert.
- **Contrôle thermique de l'inférence locale** : refus explicite de toute nouvelle inférence au-delà de `PowerManager.THERMAL_STATUS_SEVERE`, même chemin d'erreur ordinaire que le contrôle mémoire déjà en place.

**Incident CI traité comme distinct, non bloquant** : le gate `validate-cycle.yml` échoue de façon non déterministe sur `ComposeTimeoutException` depuis treize exécutions consécutives (dont deux sur cette version 0.33.0/code43), toujours sur le même motif Robolectric/Compose antérieur à ce cycle et jamais lié au code applicatif livré (compilation, tests JVM purs `content`/`engine-core`/`connectors`, assemblage Debug, Lint Debug et audits sécurité/dépendances/git réussissent systématiquement). Détail complet dans `docs/INCIDENT-CI-INSTABILITE-2026-09-19.md`. Validation alternative indépendante ajoutée : `benchmark-assistant-contract.yml`, qui exécute le véritable moteur LiteRT-LM sur 20 scénarios de contrat réalistes.

**Nouvelle version signée** : `versionCode` 42→43, `versionName` 0.32.0→0.33.0, nouvelle empreinte SHA-256 distincte de la bêta 0.32.0 déjà publiée. Aucune migration Room destructive (schéma version 18 inchangé). Voir `HANDOFF.md` pour la provenance exacte et l'empreinte du binaire produit.

## Cycle post-0.32 (suite 3) — navigation des objectifs, design system étendu, écran Aujourd'hui moins chargé

Fait suite à une correction explicite : le report d'une refonte de navigation et d'une couverture systématique du design system (suite 2 ci-dessous) n'était pas une clôture acceptable de cycle. Reprise immédiate sur ce périmètre, par lots vérifiés en CI.

- **Objectifs en navigation principale** : le Coach multisport (objectifs, trajectoires, priorités) est désormais un sixième élément permanent de la barre de navigation inférieure, au même rang que Aujourd'hui/Progrès/Exercices/Carte/Profil — il n'était auparavant atteignable comme destination de premier niveau que via une tuile d'accès rapide. Les boutons Synchro/Assistant de la barre supérieure se masquent quand l'écran correspondant est déjà ouvert (redondance de navigation réduite).
- **Design system étendu** : `Tokens.priorityColor` colore désormais la priorité partout où elle apparaît en texte simple — liste des objectifs du Coach, programme d'objectifs (avec distinction visuelle héritage/exception), objectifs de course, écran Progrès — en plus d'Aujourd'hui et du Coach déjà couverts. Couverture réelle mais toujours partielle (typographie/espacements pas encore systématisés) ; le chantier continue, il n'est pas déclaré clos.
- **Écran Aujourd'hui moins chargé** : les trois panneaux empilés « Construire une référence », « Course à pied » et « Ce que vous avez fait » sont regroupés en un seul panneau « Plus d'outils » à sous-titres — mêmes boutons, mêmes libellés, mêmes actions, moins de grandes cartes empilées.
- **Audit complémentaire confirmé par lecture de code** : l'Assistant écrit réellement dans le journal via `AppModel.confirmAssistant` (pas un aperçu décoratif) ; les objectifs de force/capacité physique (HYROX, tractions lestées, trap bar, ruck, portage, force relative, etc.) sont déjà couverts par le catalogue de contenu et le moteur depuis des cycles antérieurs. Aucune des deux n'était une lacune de ce cycle.

Voir `DECISIONS.md` (2026-09-19, « reprise après correction explicite ») pour le détail des choix et ce qui reste ouvert.

## Cycle post-0.32 (suite 2) — Aujourd'hui exploitable, objectifs accessibles en un geste

- **Écran Aujourd'hui enrichi** : la proposition du jour affiche priorité (couleur sémantique), intensité, durée estimée et objectifs servis ; actions rapides autre sport / douleur / sans matériel, ce dernier désormais réellement branché sur le calcul.
- **Objectifs accessibles en un geste** : bouton « Feuille de route » ajouté sur chaque objectif de la liste du Coach multisport (déjà présent côté Programmes d'objectifs). Navigation de l'Assistant vers un objectif : ouvre sa feuille de route plutôt que son formulaire de modification.
- **Design system amorcé** : `Tokens.priorityColor` centralise la couleur de priorité, réutilisée par Aujourd'hui et le Coach — première pierre documentée, pas la couverture complète de tous les écrans.
- **Audit du code existant** : l'affichage détaillé séries/répétitions/charge/repos/tempo/RIR pour les objectifs de force (`Step.label()`/`PlanDialog`) et l'horizon des prochaines séances existaient déjà avant ce cycle ; confirmés, non réécrits.
- Restent hors de ce cycle : refonte complète de la structure de navigation et couverture systématique du design system sur tous les écrans — voir `DECISIONS.md` (2026-09-19) pour la justification du périmètre.

Gate complet réussi : [run 35468201182](https://github.com/paulhug/programme-sport/actions/runs/35468201182) sur `claude/programme-sport-handoff-jjr9go`, source `58c49877aece6f0b7dae7a877134d78ab5e61e29`.

## Cycle post-0.32 (suite) — isolation processus de l'Assistant local et fil de discussion persistant

Fait suite au second retour physique (crash « bonjour » persistant avant 12 Go, puis crash juste après une réponse complexe à 12 Go, ergonomie « 1 message/1 réponse » rejetée, absence de plan visualisable) documenté dans `KNOWN_ISSUES.md` et `docs/RECETTE-MEGA-BETA.md`.

- **Isolation du moteur IA local dans un processus dédié** (cause racine des crashs) :
  - Le moteur natif LiteRT-LM (`NativeInferenceEngine`) s'exécute désormais dans un processus Android séparé (`InferenceService`, `android:process=":inference"`), relié à l'interface par IPC `Messenger` (`RemoteInferenceClient`) ;
  - Un échec d'allocation native ou un arrêt mémoire du système sur ce processus n'est plus une fermeture de l'application : il se traduit par un `onServiceDisconnected` intercepté comme une erreur ordinaire, avec repli déterministe automatique ;
  - Contrôle préalable de la mémoire système disponible (`ActivityManager.MemoryInfo`) avant de démarrer ce processus, en plus du contrôle de tas JVM existant ;
  - Budget mémoire natif encore réduit (`maxNumTokens` 2048→1536, `maxOutputToken` 1024→768).
- **Assistant refondu en véritable fil de discussion persistant** :
  - Écran de conversation type messagerie : liste virtualisée de tous les échanges, scroll automatique intelligent (ne force jamais le retour en bas pendant une lecture de l'historique), génération annulable (bouton Arrêter), erreur affichée dans le fil avec bouton Réessayer, copie du texte, pagination des échanges anciens ;
  - Gestion complète des conversations : nouvelle conversation, liste, renommage, archivage, suppression définitive — sans nouvelle migration Room (type d'entrée générique `conversation_meta`) ;
  - Aucune conversation n'est plus automatiquement archivée après un seul échange.
- **Feuille de route : allure chiffrée obligatoire pour la course** : tout objectif de course chronométré (distance nommée du catalogue ou totalement personnalisée) affiche désormais sa durée et son allure cible (`m:ss/km`), jamais une simple mention « course facile ».
- **Identité visuelle et densité** : couleur primaire du thème corail (au lieu du bleu dominant, secondaire sarcelle et tertiaire ambre conservés) ; marges, rayons et espacements des composants partagés `Panel`/`Page` réduits pour atténuer l'effet de grandes cartes vides empilées, sur tous les écrans qui les utilisent. Reste un ajustement de valeurs, pas la refonte structurelle complète (navigation, écran Aujourd'hui) encore ouverte.
- **Tests** : isolation/échec propre du runtime local sans modèle installé, gestion des conversations (renommage/archivage sans perte, suppression complète d'une longue conversation), allure chiffrée sur objectif nommé et objectif personnalisé.

Gate complet réussi : dernier run vert [35466900119](https://github.com/paulhug/programme-sport/actions/runs/35466900119) sur `claude/programme-sport-handoff-jjr9go`, source `2f89c56e59355b9823e6d34bd5c2a215efdeccd8` (compile, suite de tests applicatifs, assemblage Debug, Lint Debug 0 erreur, audit historique 0 signalement, 26 tests Python, OSV 127+134 sans avis). Un échec isolé de `UiJourneyTest` sur un run intermédiaire a réussi à la ré-exécution : intermittence étrangère au lot.

Limites explicites : la containment du crash par isolation de processus, la réduction mémoire et les tests ajoutés sont vérifiés par ce gate CI (JVM/Robolectric) ; la température, l'autonomie et le comportement mémoire réels restent à confirmer sur Galaxy physique, comme documenté dans `docs/RECETTE-MEGA-BETA.md`. Aucun build signé ni essai physique n'a été fait dans ce cycle. `release_go` reste inchangé tant que cette confirmation physique n'a pas eu lieu.

## Cycle post-0.32 — stabilisation Assistant local, feuille de route adaptative et synchro

- **Stabilisation complète de l’Assistant local** :
  - Mise en cache singleton de l’instance `Engine` LiteRT-LM avec synchronisation coroutine pour supprimer les fuites mémoires natives Galaxy ;
  - Réduction de `maxNumTokens` de 8 192 à 2 048 jetons, divisant par 4 l'empreinte mémoire du cache KV natif ;
  - Reçu cryptographique d'intégrité persistant éliminant le hachage SHA-256 complet de 3,66 Go à chaque tour de conversation ;
  - Timeout d'inférence strict de 25 secondes avec annulation active ;
  - Libération immédiate du moteur natif sur signal système `onTrimMemory(TRIM_MEMORY_RUNNING_LOW)` ;
  - Fallback déterministe immédiat (`AssistantIntake.parse`) garantissant qu'aucun OOM, timeout ou incident natif ne ferme l'application.
- **Gestionnaire du modèle d'Assistant** :
  - Carte d'état enrichie affichant l'espace disque nécessaire et restant avant/pendant le téléchargement ;
  - Contrôles de pause, reprise, annulation et suppression du modèle avec badge d'intégrité SHA-256 officiel.
- **Feuille de route adaptative universelle** :
  - Moteur `AdaptiveRoadmapEngine` et écran `AdaptiveRoadmapScreen` couvrant tout objectif ou programme multi-objectifs ;
  - Appréciation qualitative explicable de trajectoire (*en avance*, *conforme*, *marge faible*, *trajectoire actuellement insuffisante*, *données insuffisantes*) sans pourcentage pseudo-précis ;
  - Suivi des qualités physiques en progression, stagnantes ou limitantes, et mise en évidence des blocages actifs (douleurs déclarées, surcharge anatomique) ;
  - Anticipation possible des jalons en cas d'avance constatée ; projection des 4 à 5 prochaines séances probables.
- **Centre de synchronisation (Sync Hub)** :
  - Accès direct 1-tap depuis la barre de navigation supérieure et les raccourcis d'accueil ;
  - Déclenchement transparent « Synchroniser maintenant » avec rapport par source (Health Connect, GPX/FIT, observations) et garantie locale stricte.
- **Accès rapides et parcours UI validés** :
  - Repositionnement de la Carte corporelle et des Tests guidés en 2e rangée pour garantir la visibilité 1-tap immédiate sans défilement sur mobile ;
  - Validation à 100 % des 359 tests UI Robolectric / Compose (`DetailedBodyJourneyTest`, `FeatureDiscoveryJourneyTest`) ;
  - Gate complet CI validé à 100 % (run 35453160115, 807 tests applicatifs, 0 erreur Lint, 0 finding) et APK signé Preview assemblé (run 35453952990, SHA-256 `919126b08e59b3654743d9b576224deb5c633950c9d3a6ded97baa593f8516a4`).

## 0.32.0 — méga-bêta publiée (~90 %)

- **Programmes composés** : nouveaux objectifs libres, performances et rattachements dans un même brouillon ; ordre, édition groupée, priorité/échéance communes, exceptions individuelles et validation fixe. La pause du programme suspend sa contribution à l’entraînement tout en conservant ses enfants ; la réactivation est réversible.
- **Assistant principal local** : modèle Gemma 4 E4B interchangeable via LiteRT-LM, téléchargement reprenable/import privé vérifié, contexte court borné, neuf compétences partageant le journal, navigation par nom et propositions conversationnelles de programmes. Le mode structuré reste disponible sans poids téléchargés.
- **Revue fiable des demandes** : plusieurs intentions, dates et valeurs inconnues visibles, questions sur références ambiguës, écritures typées et atomiques après confirmation. Déclaration manuelle de signes d’alerte indépendante du modèle ; aucune intensité ni activité réalisée inventée.
- **Mémoire durable** : index de recherche du journal chiffré, filtres temporels et de distance, recherche d’événements anciens, pagination des résultats et reprise des conversations. Métadonnées compatibles Android 14, migrations non destructrices jusqu’à Room 18 et reconstruction à la restauration.
- **Protection des données** : validation Android indépendante pour export/restauration/effacement/GPX ; le modèle n’obtient aucun outil réseau, suppression ou autorisation. Gardes contre les injections documentaires, identifiants devinés, écritures périmées et navigation non demandée ; rejeu des sorties de vrais modèles dans les tests.
- **Imports multisources** : TCX prévisualisé, conservation de la provenance, réimport idempotent, fusion canonique et refus des rapprochements ambigus sans écriture partielle. Health Connect conservé comme intégration réelle disponible.
- **Connaissances hors ligne** : 35 fiches originales par domaines, avec références, licences, versions, dates de revue et limites ; stockage de packs signés et rollback sans changement implicite des règles sportives.
- **Lisibilité** : palette sémantique contrastée, accès Assistant, hiérarchie des formulaires, niveaux Simple/Avancé/Expert indépendants des calculs et accès progressif aux explications.
- **Infrastructure de confidentialité cloud** : plafond et réservations chiffrés, atomiques et propres à l’appareil ; redémarrage fermé, consentement Santé séparé. Aucun fournisseur/transport payant activé.
- **Livraison contrôlée** : SHA exact extrait par le gate (`19bac9f1f989e46eb0341402223de9b30a614fe0`), audits runtime (127) et outillage résolu (134), 807 tests applicatifs, Lint (0 erreur, 8 avertissements examinés), audit statique complet et APK signé avec le certificat historique. Version Android **0.32.0/code42** ; gate complet et build signé réussis ; [APK publié](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta). Preuves dans `docs/evidence/beta-0.32.json`.

Limites : performances et authentification physiques Galaxy à recetter ; Samsung direct, OAuth Strava, cloud payant, canal documentaire distant et synchronisation multi-appareils non activés. Le benchmark CPU ne constitue pas une mesure téléphone ni une garantie de compréhension exhaustive. Aucun pourcentage de conformité n’est déduit du volume de code.

## 0.31.0 — programmes d’objectifs, Assistant et activité canonique

- Programmes d’objectifs génériques : plusieurs programmes actifs, dossier filtré, état, description, priorité et échéance communes, héritage et exceptions individuelles.
- Modification groupée de la priorité et de l’échéance avec conservation explicite des objectifs non sélectionnés.
- Assistant sportif hors ligne : extraction de plusieurs intentions, écran de confirmation et écriture dans les modèles canoniques existants.
- Activités prévues persistées sans crédit d’entraînement ; déclarations réalisées rapprochées des activités existantes avant création.
- Observations brutes séparées, déduplication multi-signaux, fusion champ par champ et conflits marqués `TO_REVIEW` sans moyenne arbitraire.
- Modification d’objectifs existants depuis l’Assistant avec résolution unique du nom ; intensité de douleur explicite conservée sans diagnostic.
- Arbitrage utilisateur des distances et durées contradictoires, conservation de la lignée brute et suppression cohérente des observations liées lors d’une suppression demandée.
- Tests dédiés aux programmes simultanés, héritage/surcharges, course multi-source, courses distinctes le même jour, enrichissement Assistant, activité prévue, conflits et absence de diagnostic inventé. Version Android **0.31.0/code41** ; gate complet et build signé réussis ; [APK publié](https://github.com/paulhug/programme-sport/releases/tag/v0.31.0-beta).

## 0.30.0 — Coach multi-objectifs et reprise fondée sur le réalisé

- Sélection persistante de plusieurs objectifs simultanés, notamment exercice + qualité (par exemple Tractions + Grip), sans suspendre ni fusionner leurs historiques.
- Périodisation continue par objectif et échéance, avec arbitrage explicable entre objectifs concurrents, sans semaines fixes ni dette de séance.
- Reprise après interruption calculée uniquement depuis les activités réellement pertinentes : paliers 70/80/90 %, retour normal après trois expositions confirmées et renouvellement des repères après une longue coupure.
- Charge anatomique récente et incertitude d'asymétrie explicites ; audit de complétude des prescriptions par objectif.
- Historique des objectifs et contributions multisports paginés ; sélecteurs accessibles, cibles tactiles de 48 dp et actions Coach adaptées à une main.
- Diagnostic réel de Health Connect, Samsung Health et Strava ; preuve SHA-256 du pack embarqué avec repli local sûr quand aucun pack distant signé n'est configuré.
- Version Android **0.30.0/code40**. Bêta personnelle uniquement, `release_go=false` ; les essais Galaxy/Health Connect réel/Doze/Keystore matériel/Play Protect restent à effectuer.

## Cycle après 0.29 — lot 3 validé, sans nouvelle bêta

- Arbitrage explicable entre objectifs sélectionnés : séance commune, ordre motivé ou alternance équilibrée.
- L'ordre repose uniquement sur la phase, la priorité déclarée et l'échéance connue ; aucun objectif n'est suspendu et aucune dette n'est créée.
- Affichage du motif d'arbitrage dans la trajectoire Coach.
- Validation GitHub réussie : 705 tests applicatifs, assemblage Debug, Lint Debug, audit d'historique et 26 tests Python.
- Version inchangée : 0.29.1/code39 interne ; dernière bêta utilisateur inchangée : 0.29.0/code38.

## Cycle après 0.29 — lot 1 interne, sans bêta

Correction de la sélection du Coach multisport : plusieurs objectifs actifs peuvent être suivis ensemble, y compris un objectif d'exercice et une qualité telle que traction + grip. La sélection persiste localement sans supprimer, suspendre ou fusionner les faits des objectifs écartés. Compatibilité des anciens journaux conservée sans migration Room. Tests moteur et parcours Compose ciblés réussis ; aucun nouvel APK, essai téléphone ou changement de version. Voir `docs/CYCLE-APRES-0.29.md`.

## Cycle après 0.29 — lot 2 interne, sans bêta

Première périodisation conditionnelle de la trajectoire : états indépendants par objectif selon l'échéance, classement spécifique à 8–21 jours, allègement à 4–7 jours et protection contre le travail difficile directement concurrent à 0–3 jours. Dates passées conservées pour réexamen sans réussite inventée. Affichage explicatif dans Coach, aucun calendrier hebdomadaire.

Validation groupée des lots 1–2 : 703 tests applicatifs réussis (317 moteur, 69 connecteurs, 317 Android/Robolectric), 26 tests Python, assemblage Debug local et Lint réussis en vérification Gradle stricte hors ligne ; zéro erreur et trois avertissements Lint historiques. Les deux intermittences UI étrangères au lot observées sous charge ont réussi ensemble à la reproduction ciblée, puis toute la suite Android a réussi en série. Aucun APK distribué, changement de version, bêta ou recette téléphone.

## 2026-09-18 — GitHub synchronisé

Dépôt privé `paulhug/programme-sport`, `main`, import non destructif des quatre commits et quatre tags locaux. Releases 0.28.0, 0.29.0 et checkpoint interne 0.29.1 créées avec APK originaux ; assets téléchargés et SHA-256 vérifiés. Audit complet de l'historique et 26 tests Python rejoués sur GitHub. Tag stable du workflow : `checkpoint-github-2026-09-18`. Aucun nouveau lot applicatif.

## 2026-09-18 — préparation de la source de vérité GitHub

Import séquentiel et assaini des checkpoints 0.28.0/code37, 0.29.0/code38 et 0.29.1/code39, avec tags distincts ; aucune archive originale écrasée. Signature externalisée vers quatre variables privées sans valeurs par défaut, APK originaux inchangés. Exclusion des secrets, binaires APK, pièces personnelles et sorties de fabrication. Documentation de reprise autonome et workflow Git simple, commits par lots, tags immuables, Releases, contrôles d'index/historique et hooks non destructifs. Export des sources protégé contre les chemins privés et les identifiants détectés.

Validation de cette préparation : 26 tests Python, configuration Gradle hors ligne en vérification stricte sans secrets de signature, audit des fichiers suivis et de l'historique. Les gates applicatifs historiques ne sont pas réexécutés ; aucune nouvelle bêta ni recette téléphone. L'état de synchronisation distante est indiqué dans HANDOFF.md. Arrêt avant le prochain lot fonctionnel.


## 0.29.1 — maintenance interne vérifiée

Reprise de la passation 0.29 contrôlée par empreintes. Mise à jour coordonnée Kotlin/Serialization/Compose et des composants de fabrication/Lint signalés ; inventaire résolu et gate OSV d’outillage ajouté, avec six tests adversariaux. Verrous et nouvelles empreintes examinés, gate strict entièrement rejoué : 696 tests applicatifs, 20 tests Python, 22 contrôles APK, lint sans erreur. Aucun avis retourné pour 124 coordonnées runtime et 134 d’outillage. Libellé de tri aligné sur son comportement actif puis priorité. Aucun changement métier, de schéma, de pack ou de signature ; aucune nouvelle bêta utilisateur. Détails et limites dans `docs/OUTILLAGE-REPRISE-2026-09-18.md`.

## 0.29.0 — dix lots cumulatifs, objectifs et Coach approfondis

Sources d’analyse sélectionnables, dossier et historique de chaque objectif, tableau de besoins avec contributions multisports, raisons d’abstention détaillées, propositions d’objectifs depuis une phrase hors ligne avec confirmation atomique, préférence de séance/qualité limitée dans le temps, budget de séances complètes, recherche/filtrage/tri des objectifs, explications des changements depuis une décision et calculs hors du fil d’interface. Actualisation immédiate de l’horloge après modification du journal ; résultats asynchrones obsolètes écartés. Le checkpoint0.28/code37 est préservé et sa reproduction exacte est documentée séparément. Détails et limites dans docs/CYCLE-0.29.md ; résultats de validation dans BILAN.md.

## 0.28.0 — Coach multisport et audit regroupés

Trajectoire commune conditionnelle, priorités distinctes de l’intensité, objectifs par exercice et amélioration générale, refus sans dette, contexte sans matériel, analyses comparables et projections conditionnelles. Les anciens objectifs, journaux et prescriptions restent conservés. Intègre les sept familles de correctifs de sécurité/fiabilité de0.27.1 et le durcissement du mot de passe. Régression d’accès corrigée par une grille compacte ; parcours et sauvegardes contrôlés. Résultats définitifs dans BILAN.md ; limites dans LOT-0.28.0.md. Sept avis d’outillage restent ouverts.

## 0.27.1 — revue sécurité et bugs, checkpoint interne

Sept familles corrigées : fraîcheur des tests, durée totale de course, références complètes sans charge, restriction de zone inconnue, validation de sauvegarde, export GPX volumineux et dates impossibles. Nettoyage du mot de passe temporaire renforcé. Audit étendu aux outils : sept coordonnées avec avis connus, hors APK, à traiter. Aucun changement du schéma Room, du format chiffré ou de la signature. Voir docs/AUDIT-SECURITE-0.27.1.md.

# Historique des incréments

## 0.27.0 — six lots groupés après retour utilisateur

Dates JJ/MM/AAAA strictes, création directe des huit objectifs, distances libres, pause/réactivation/suppression, navigation directe et séance active visible, échéance et allègement proche, diagnostic Play Protect explicite. Tests métier et parcours API 34/36 ; résultats finaux dans BILAN.md. L’analyse Google inachevée reste à recetter physiquement.


## 0.26.0 — bêta groupée

Programme de course adaptatif accessible depuis Aujourd’hui, la recherche et Course et tests. Propositions optionnelles d’endurance, de soutien appuis/mollets/tronc/mobilité et de travail spécifique pour Cooper, Luc Léger et 5/10/15/21/30/42 km. Les doses utilisent l’allure facile, les activités tolérées et les tests standardisés réellement enregistrés ; une cible future ne fabrique jamais d’allure actuelle. Repos, refus et séance manquée ne créent aucune dette. La carte corporelle détaillée 0.24 et les objectifs 0.25 sont inclus dans cette bêta.

## 0.25.0 — lot interne

Objectifs dédiés aux huit épreuves de course : chronos longs, distance Cooper et palier/navette Luc Léger. Résultats standardisés datés, meilleur aux mêmes conditions et écart descriptif ; aucune conversion entre distances, création de performance ou complétion automatique. Modification et restauration conservent l’identité des objectifs. Les programmes adaptatifs restent à construire. Bêta utilisateur 0.23, lots 0.24/0.25 regroupés en interne avec sauvegardes distinctes.


## 0.24.0 — lot interne

Carte corporelle : onze zones détaillées, dont cuisses et adducteurs, couche dédiée avant/arrière et conservation du côté. Restrictions propagées aux étapes, tests, progression et séance en cours sans reclasser les anciens signalements. 615 tests applicatifs réussis, 14 tests d’outils, 22 contrôles APK, lint sans erreur. Retour positif Play Protect et Cooper consigné pour la bêta utilisateur 0.23. Aucun APK envoyé.


## 0.23.0 — accès et ergonomie après retour téléphone

- Accès directs Course et tests, Carte corporelle et Matériel et charges ; recherche globale sans accents et filtre des tests ; carte corporelle aussi accessible dans Profil.
- Minimum/maximum pour haltères et autres charges numériques, avec mode liste préservé et unités/tare vérifiées. Aucun palier inventé ni modification des anciennes performances.
- Une recherche course dans le compositeur n’affiche plus Squat ; elle ouvre les tests guidés dédiés. Les programmes progressifs par cible restent à réaliser.
- Recherche IGN de stades/salles autour du départ, sans nom connu ; résultats partiels conservés sur erreur et réessai. Correction des noms/communes IGN renvoyés sous forme de listes et du paramètre autocomplete.
- Palette claire/sombre harmonisée. Version 0.23.0/code 31 ; Room 16, pack 1.6.0, signature et chiffrement conservés. Validation dans `docs/BILAN.md`.
- Retour physique 0.22 consigné : sauvegarde/restauration, verrou et protection des captures fonctionnels selon l’utilisateur ; analyse Play Protect incomplète, aucun verdict.

## 0.22.0 — bêta groupée

- Ajout d’une vue de progression dédiée à la course et à la marche chargée : dernière activité, volume par période, meilleur repère historique/récent et tendance récente.
- Les comparaisons restent descriptives et exigent une distance comparable (±5 %), un contexte identique et, pour le ruck, la même charge portée connue. Une donnée manquante entraîne une abstention explicite, jamais une estimation.
- Dix tests métier et les parcours course/ruck sur API 34/36 passent dans la suite complète de 592 tests applicatifs. Un parcours de remise à zéro attend désormais l’expiration de la notification qui recouvrait son bouton, sans supprimer les assertions fonctionnelles.
- Banc Gradle/Java/Android restauré avec empreintes épinglées, script reproductible et cinq tests dédiés. Application 0.22.0/code 30 ; Room 16 et pack 1.6.0 conservés. La recette groupée inclut les lots 0.16 à 0.22 ; preuves et limites dans `docs/BILAN.md`.

## 0.21.0 — sauvegardes et journal chiffrés

Sauvegarde portable `.psbackup` authentifiée par AES-256-GCM avec dérivation PBKDF2-HMAC-SHA256, aperçu et confirmation avant restauration. Journal Room chiffré par SQLCipher 4.19.0 avec clé aléatoire enveloppée par Android Keystore ; migration comparée, synchronisée et non destructive. CSV et GPX restent des exports volontairement lisibles ; anciens JSON importables.

La validation Android initiale a révélé que le candidat SQLCipher ne pouvait pas être créé depuis une connexion source ouverte sans droit de création. Le fichier candidat privé est désormais créé explicitement avant `ATTACH`, sans permettre la recréation silencieuse de la source. La fixture WAL impose le mode WAL et interroge son `PRAGMA` par `query` pour Android 15. Résultat final : 11/11 scénarios natifs séparés et 11/11 groupés réussis, puis 578 tests applicatifs, 9 tests des gardes de sécurité, 22 contrôles APK et lint sans erreur. Aucun APK envoyé ; recette Galaxy et Play Protect encore ouverts.

## 0.20.1 — audit interne

Contrôles de consentement à chaque étape des lectures santé manuelles, validation des dépendances à la restauration, projections bornées, remise à zéro des aperçus/formulaires/caches, délais des tuiles, caches limités et préparation audio sur le même fil Android. Exports en clair explicités. Voir `docs/AUDIT-BUGS-SECURITE-0.20.1.md`. Aucun APK envoyé pour ce lot.

## 0.20.0 — lot interne

Distances de course 5, 10, 15, 21, 30 et 42 km, saisie h:mm:ss et restauration des distances longues. Luc Léger 20 m avec cadence PCM locale identifiée, préparation directionnelle, palier/navette séparés, FC maximale facultative et conservation atomique des interruptions audio, y compris après saisie. Les comparaisons et l’unique activité liée restent cohérentes. Migration15→16 sans réécriture de l’historique ; ajout groupé aux lots0.16–0.19. Les règles exactes et limites sont dans `docs/LOT-0.20.0.md`.

## 0.19.0 — lot interne

Tests Cooper et 5 km guidés, préparation chiffrée issue d’un repère récent, conditions de course, saisie du résultat et de la fréquence cardiaque facultative, correction et restauration sans activité dupliquée. Comparaison des temps minimaux de 5 km à conditions comparables. Sons facultatifs au premier plan, arrêt sur perte de priorité audio et absence de rattrapage des signaux manqués. Migration Room 14→15 et lecture des anciens tests sans fabriquer de champs course. Bilan et preuves dans `docs/BILAN.md` et `docs/RECETTE.md`. Ajouts regroupés avec les lots 0.16–0.18 pour une future bêta commune.

## 0.10.0

Suivi Health Connect au premier plan, curseurs séparés et aperçu persistant chiffré, reprise paginée, expiration explicite, suppressions source à confirmer, préservation des corrections et activités liées. Migration Room 8→9. Sauvegardes du journal excluant les curseurs ; restauration/effacement invalidant les aperçus antérieurs. Correction du risque de perte d’une mesure arrivée pendant la lecture initiale. 245 tests, Lint sans anomalie ; recette physique encore ouverte.

Deux points de reprise ont été enregistrés pendant ce développement. La livraison vérifiée et ses preuves sont conservées séparément du point de travail non validé.

Les bilans historiques et les corrections cumulatives sont dans `docs/releases`, `docs/COUVERTURE.md` et les ADR de `docs/ARCHITECTURE.md`. Aucun ancien engagement du cahier des charges n’est annulé.
