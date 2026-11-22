# Recette sur appareil réel — 20-21/11/2026

- **Appareil** : Samsung Galaxy S21+ (SM-G996B, `t2sxeea`), Android 15, 1080×2400, USB, batterie 100 %.
- **Build** : branche `claude/sharp-knuth-ox64hf` @ `8fe263188`, `:app-ui:installDebug` → `com.programmesport.adaptive.debug` (compilation propre : **10 min 55 s**, aucune erreur, 3 avertissements Kotlin).
- **Contexte du téléphone** : aucune clé IA en ligne, Gemini Nano « Indisponible », Gemma non installé, localisation **non autorisée** pour l'app, Health Connect **non autorisé**, journal vide (aucune sortie enregistrée).
- **Méthode** : pilotage par `adb` (`input`, `uiautomator dump`), captures `screencap` réduites en JPEG 540 px dans [`device-captures/`](device-captures/). Aucun code modifié. Je n'ai saisi ni clé ni mot de passe, et je n'ai accordé aucune permission.

## Synthèse

| Scénario | Verdict | Détail |
|---|---|---|
| A. Démarrage à froid | **OK** | `am start -W -S`, 3 essais : **1 576 / 1 601 / 1 610 ms** (TotalTime, COLD). Relance après force-stop : 2 048 ms. Aucun plantage. Le premier écran est l'accueil d'intégration (1/2). |
| B. Carte, fonds, calques, gestes | **PROBLÈME** | Les 3 fonds s'affichent (Rando IGN, Satellite IGN, Routes OpenFreeMap). Les 5 calques s'activent et se désactivent. 30 s de glisser/zoomer : **32,4 % d'images saccadées** (14,5 % *legacy*), p90 15 ms, p99 32 ms, **pic GPU p99 = 4 950 ms**, 274 « Slow UI thread ». Température : AP 29,2 → 34,3 °C, peau 28,2 → 29,5 °C, statut thermique 0 avant et après. Aucun bandeau d'erreur. Voir B1 à B3. |
| C. Recherche de lieu | **OK (réserve)** | New York → « New York, États-Unis » en 1er ; Berlin → « Berlin, Allemagne » en 1er ; Ceillac → « Ceillac, Hautes-Alpes » en 1er. Réserve C1 : des lettres se perdent à la frappe rapide. |
| D. Assistant (Auto) | **PROBLÈME** | VMA : c'est **l'application sans IA** qui répond, par un refus (« il me faut le modèle local »). Boucle 10 km depuis ma position : refusée (localisation non autorisée, réponse correcte). Avec « depuis Ceillac » : **aucune carte d'itinéraire**, seulement un bouton « Préparer ce parcours », puis le village est refusé comme départ. Une fois une boucle calculée (9,13 km), elle **ne s'affiche pas** sur la carte. « Plus court » → propose une *séance* de 27 min. Voir D1 à D5. |
| E. Cartes téléchargées | **BLOQUÉ** | Plus petite région : Andorre (Données détaillées ≈ 5 Mo). **« Échec : Geofabrik a répondu 301. »** au bout d'environ 6 s, aucun bouton Réessayer, 0 octet reçu, taille finale 1 Ko utilisés sur 16,1 Go. Je n'ai vu aucune ligne de mesure. « Relief et 3D » (11 Mo) reste **« En pause : la carte est utilisée »** pendant plus de 60 s, carte masquée. Voir E1 et E2. |
| F. Santé et synchronisation | **PROBLÈME** | Corps > Santé : « Pas de donnée Santé enregistrée depuis le 18 oct. », carte « Accès à autoriser ». « Synchroniser maintenant » : **aucun effet visible** (ni dialogue de permission, ni message, ni changement d'état) en 60 s. Durée non mesurable. Ensuite, toute l'app passe en FLAG_SECURE (voir F2). |
| G. Programme multi-objectifs | **OK (réserves)** | Création de « Recette S21 » avec 2 objectifs (Cooper 12 min, cible 2 800 m ; Course libre 10 km) : enregistrement < 6 s. Les 2 objectifs apparaissent sur l'accueil, section « Le cap ». Suppression OK. Les objectifs restent ensuite comme objectifs libres, ce que l'écran annonce. Voir G1 et G2. |
| H. Mode fantôme | **BLOQUÉ** | Aucune sortie enregistrée sur le téléphone (« Ton fil commence aujourd'hui »). Le bouton « Refaire avec le fantôme » est introuvable. Il faut une sortie GPS réelle ou une fixture. |

## Détail des problèmes

### B — Carte
- **B1. Fond Rando ignoré hors de France, sans explication.** Après un déplacement vers les Pays-Bas (Nimègue), toucher « Rando » ne change rien. La pastille Routes reste sélectionnée et le bouton des couches annonce « OpenFreeMap · vectoriel ». Si c'est une bascule automatique hors couverture IGN, l'utilisateur ne voit aucun message. Captures : `B-rando-hors-france-panneau.jpg`, `B-rando-hors-france-carte.jpg`.
- **B2. « Relief ombré » affiché désactivé** dans le panneau après son activation, hors de France, alors que les autres calques sont visibles. Même cause probable que B1 : la source IGN est absente hors couverture. Capture : `B-panneau-apres-gestes.jpg`.
- **B3. Fluidité** : un tiers des images rate l'échéance pendant le glisser/zoomer avec 5 calques, dont un pic GPU de près de 5 s (p99). Le bouton 3D disparaît pendant certaines phases (absent de l'arbre d'accessibilité après les gestes, revenu ensuite). Captures : `B-apres-gestes-calques.jpg`, `B-calques-desactives.jpg`.
- Crédits : en fond Routes, la mention affichée est « © IGN · © OSM », sans mention d'OpenFreeMap/OpenMapTiles.

### C — Recherche
- **C1. Perte de caractères à la frappe rapide** : `input text "New York"` donne « Nw Yok », « Berlin » donne « Brlin », « Ceillac » donne « Cilac ». Les résultats deviennent faux (codes postaux britanniques, Indonésie). Tapé lettre par lettre à 400 ms d'intervalle, tout est correct. Probablement une recomposition du champ à chaque frappe (recherche à la volée), qui avale les caractères. À vérifier au clavier réel.
- Doublon : « New York, États-Unis d'Amérique » apparaît deux fois de suite.

### D — Assistant
- **D1. VMA** : réponse « Application · sans IA », un refus. Aucune fiche terrain locale ne couvre une notion aussi centrale que la VMA. Capture : `D-vma.jpg`.
- **D2. Pas de carte d'itinéraire dans la conversation** : la demande de boucle produit un texte et un bouton « Préparer ce parcours ». Il faut ensuite rechercher le lieu, choisir un résultat, puis « Calculer depuis ce lieu ». Captures : `D-boucle-10km-ceillac.jpg`, `D-preparer-parcours.jpg`.
- **D3. Départ refusé pour le village** : choisir « Ceillac, Hautes-Alpes, France », premier résultat, donne « Ce résultat désigne une rue ou une zone. Choisis une adresse ou un point nommé précis… ». Le message n'est visible qu'en bas de la feuille, hors écran, et le toucher semble sans effet. Le calcul n'a fonctionné qu'avec « les Baladins — Ceillac ». Capture : `D-refus-ceillac-zone.jpg`.
- **D4. Boucle calculée invisible** : « Voir Boucle 1 · 9,13 km » (pour 10 km demandés, une seule proposition, calcul ≈ 7 s) ouvre l'écran Itinéraire, mais **la carte reste centrée sur Nimègue**, sans tracé visible. Le panneau ne montre ni distance ni dénivelé, et le champ Arrivée est vide. Capture : `D-boucle1-carte.jpg`.
- **D5. « Plus court » hors contexte** : la réponse est « Prise de repères · corps entier, environ 27 min », une séance, au lieu de raccourcir la boucle. Capture : `D-plus-court.jpg`.
- Accents : `adb input text` ne transmet pas « é » (« départ » est devenu « au  de »). C'est un artefact de test, pas un bug de l'app.

### E — Cartes téléchargées
- **E1. Geofabrik 301** : le téléchargement des données détaillées ne suit pas la redirection HTTP. Je n'ai trouvé aucune trace de cet échec dans le logcat, même au niveau Warning. Il n'y a ni bouton Réessayer ni détail. Capture : `E-echec-301.jpg`.
- **E2. Relief bloqué en pause** : « Relief : en attente — En pause : la carte est utilisée. La partie reçue est gardée. » reste affiché pendant plus de 60 s alors que l'écran Cartes téléchargées masque la carte. La condition « carte utilisée » ne se libère jamais dans ce parcours. Capture : `E-relief-pause.jpg`.

### F — Santé
- **F1. « Synchroniser maintenant » sans retour** : aucun dialogue Health Connect, aucun message, l'état reste « Accès à autoriser… Date de synchronisation inconnue ». Capture : `F-acces.jpg`. Remarque : l'écran s'est éteint pendant l'attente. Si un dialogue système s'est ouvert puis fermé, je ne l'ai pas vu.
- **F2. FLAG_SECURE collant** : après l'ouverture de Santé, la fenêtre porte `fl=0x81812100` (FLAG_SECURE). La protection reste active dans les autres onglets (Jour), ce qui rend les captures noires jusqu'au redémarrage de l'app. Si c'est voulu pour Santé, il faudrait le retirer en sortant de l'écran. Capture : `F-apres-sync.jpg` (noire).

### G — Programme
- **G1.** L'accueil montre les 2 objectifs sous « Le cap », mais pas le nom du programme (« Recette S21 »). Capture : `G-accueil-programme-visible.jpg`.
- **G2. Message contradictoire** : la confirmation annonce « Cette action ne peut pas être annulée depuis l'application », puis le bandeau affiche « Programme supprimé… » avec un bouton **Annuler**. Captures : `G-confirmation-suppression.jpg`, `G-supprime.jpg`.
- Accueil d'intégration : le texte « Tu peux les passer et compléter tes repères **plus tard**. » côtoie le bouton « Plus tard ». Ça rend le ciblage par texte ambigu pour les tests automatisés. Ce n'est pas un bug utilisateur.

## Logcat (niveau E) lié à `com.programmesport`

Fichier brut : [`logcat-erreurs.txt`](logcat-erreurs.txt), 2 534 lignes, 216 liées à l'app (pid 29709 puis 9877).

- **Aucun FATAL, aucune exception `AndroidRuntime`, aucun ANR.**
- Seules erreurs émises par le processus de l'app : des sondes d'allocation graphique, en rafale, à l'ouverture de la carte (23:51:57) et à l'affichage de l'itinéraire (00:07:44). Probablement MapLibre/Skia qui teste des formats non pris en charge par le pilote Mali. Elles semblent sans conséquence, mais coïncident avec les phases de saccades :
  ```
  11-20 23:51:57.663 E/gralloc4(29709): ERROR: Unrecognized and/or unsupported format 0x38 and usage 0x300
  11-20 23:51:57.663 E/GraphicBufferAllocator(29709): Failed to allocate (4 x 4) layerCount 1 format 56 usage 300: 5
  11-20 23:51:57.663 E/AHardwareBuffer(29709): GraphicBuffer(w=4, h=4, lc=1) failed (Unknown error -5), handle=0x0
  11-20 23:51:57.663 E/gralloc4(29709): ERROR: Unrecognized and/or unsupported format 0x3b and usage 0x300
  11-20 23:51:57.669 E/GraphicBufferAllocator(29709): Failed to allocate (4 x 4) layerCount 1 format 59 usage 300: 5
  11-21 00:07:44.042 E/GraphicBufferAllocator(29709): Failed to allocate (4 x 4) layerCount 1 format 56 usage 300: 5
  ```
- Côté système, au nom de l'app :
  ```
  11-21 00:02:37.696 E/NotificationService( 1409): Suppressing notification from package com.programmesport.adaptive.debug by user request.
  11-21 00:03:22.056 E/NotificationService( 1409): Suppressing notification from package com.programmesport.adaptive.debug by user request.
  ```
  Les notifications de l'app sont désactivées par l'utilisateur sur ce téléphone, et l'app tente quand même d'en émettre, pendant l'usage de l'assistant.
- Le reste (`SurfaceFlinger alpha changed`, `WindowManager destroySurfaces`) correspond aux animations de transition normales.

## Durées mesurées

| Mesure | Valeur |
|---|---|
| Compilation + installation `installDebug` | 10 min 55 s |
| Démarrage à froid (3 essais) | 1 576 / 1 601 / 1 610 ms |
| Résultats de recherche de lieu | < 4 s (valeur plafond de l'attente) |
| Calcul de boucle 10 km (depuis « les Baladins ») | ≈ 7 s → 9,13 km |
| Échec du téléchargement Andorre | ≈ 6 s |
| Création du programme à 2 objectifs | < 6 s |
| Synchronisation Santé | non mesurable (aucun retour) |

## État laissé sur le téléphone

- App debug installée, ouverte sur Entraîner.
- 2 objectifs de test libres restants (« Cooper · 12 minutes », « Course libre · 10 km »), issus du programme supprimé, visibles sur l'accueil.
- Téléchargement « Relief et 3D » d'Andorre en attente (en pause).
- 5 calques de la carte réactivés en fin de reproduction ; fond Routes.
- Pendant la recette, j'ai activé par erreur le réglage système « rester allumé sur USB » (`svc power stayon usb`). Je l'ai remis à 0 immédiatement (`stay_on_while_plugged_in = 0`).

## Pour débloquer

- **E** : suivre les redirections Geofabrik (OkHttp `followRedirects`, ou nouvelle URL) et ajouter Réessayer ; revoir la condition « carte utilisée ».
- **H** : enregistrer une vraie sortie, ou fournir une fixture de sortie en debug.
- **D/F** : refaire avec la localisation et Health Connect autorisés par le propriétaire, et une clé IA en ligne si on veut tester le routage Mistral/Claude.

---

# Passe 2 — 21/11/2026 (nuit)

- **Builds testés** : `6fb6ad8c3` (installé à 01:30, 6 min 40 s) puis **`b27dd12fb`** (installé à 03:00, 6 min 51 s). Les corrections E1, E2 et C1 sont arrivées sur la branche *après* mon premier pull. Tout ce qui suit porte sur `b27dd12fb`, sauf mention contraire.
- **Permissions accordées** (consigne du propriétaire) : `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `POST_NOTIFICATIONS` via `pm grant`. Health Connect : 29 lectures, puis historique étendu et arrière-plan, **validés à la main par le propriétaire**.
- **Clés IA** : saisies par le propriétaire (Mistral, Claude). Je n'ai saisi aucune clé.
- **Localisation système désactivée** sur le téléphone (`location_mode = 0`). Je ne l'ai pas activée, puisque c'est un réglage système : la position reste indisponible pour toutes les applis.
- Captures : [`device-captures/passe2/`](device-captures/passe2/) ; comparatif Samsung dans [INSPIRATION-SAMSUNG.md](INSPIRATION-SAMSUNG.md).

## Synthèse passe 2

| Scénario | Verdict | Détail |
|---|---|---|
| A. Démarrage à froid | **OK** | 1 814 / 1 651 / 1 654 ms. |
| **CRASH Explorer** | **PROBLÈME BLOQUANT** | Dès qu'un relief est installé, ouvrir Explorer plante, **de façon systématique et toujours sur `b27dd12fb`**. `NullPointerException` à [DemModulesImpl.kt:103](../../app-ui/src/main/kotlin/com/programmesport/adaptive/DemModulesImpl.kt). `init { refresh() }` (l. 94) s'exécute avant l'initialisation de `idBySlug` (l. 160), qui vaut donc `null`. Correctif : déclarer `idBySlug` avant le bloc `init`, ou le rendre `lazy`. Trace complète : [`crash-explorer-p2.txt`](crash-explorer-p2.txt). Contournement pour la recette : `files/dem` déplacé en `files/dem-sauvegarde-recette` (via `run-as`, accord du propriétaire). |
| B. Carte | **OK (amélioré)** | B1 corrigé : « Hors de France, Rando affiche le plan OpenStreetMap : la carte IGN ne couvre que la France. Elle revient d'elle-même en France. » Fluidité sur 30 s : **20,3 % d'images saccadées** (32,4 % en passe 1), p90 11 ms, p99 34 ms, **GPU p99 7 ms** (4 950 ms en passe 1). AP 33,6 → 36,2 °C, statut thermique 0. |
| C. Recherche | **OK** | C1 corrigé : frappe rapide sans perte (New York, Berlin, Ceillac entiers ; bonne ville en premier). |
| D. Assistant Auto | **PROBLÈME** | Voir D-P2 ci-dessous. |
| E. Cartes téléchargées | **PROBLÈME** | E1 : la 301 est suivie, mais l'échec devient **« Somme de contrôle Geofabrik illisible : réessaie plus tard. »** (4 s). « Réessayer » est présent ; il affiche « En attente du Wi-Fi et d'une batterie suffisante » (Wi-Fi non facturé validé, batterie 99 %), puis le même échec 70 s plus tard. E2 **OK** : Relief Andorre 27 % → 55 % → 81 % → « Relief prêt · 17 Mo · zooms 0 à 12 » en **21 s**, carte masquée. Ensuite, crash d'Explorer (voir ligne CRASH). |
| F. Santé / Health Connect | **PROBLÈME** | Voir F-P2. |
| H. Mode fantôme | **BLOQUÉ** | Aucune sortie importée dans le journal (« Ton journal sportif commence aujourd'hui · ta santé remonte au 22 août 2026 »). Aucune course GPS réelle possible sans déplacer le téléphone. |
| GPX (partage) | **PROBLÈME** | Mes fichiers > Download > `recette-ceillac.gpx` (5 points, Ceillac) > Partager > « Programme Sport · essai » : l'appli s'ouvre sur l'écran **Itinéraire vide**. Départ et Arrivée vides, aucun tracé, carte restée sur Nimègue (attente de 10 s, rien dans le logcat). Captures `P2-GPX-2` à `P2-GPX-5`. Le filtre `SEND` déclare bien `application/gpx+xml`, `application/octet-stream`, etc. |

### D-P2 — Assistant (Mistral actif)
- **D-a. Clé enregistrée mais assistant en ligne éteint.** Il faut un second interrupteur, « Assistant en ligne · Désactivé · l'Assistant reste sur le téléphone ». Sans lui, la réponse reste « Application · sans IA ». Activé pendant la recette.
- **VMA** (Mistral, 21 s) : réponse juste et contextualisée (Cooper, objectif 2 800 m). Mais elle se termine par « tu n'as aucune séance enregistrée », alors que l'import Santé a ramené des séances.
- **Boucle « depuis ma position »** : « la localisation du téléphone n'est pas autorisée ». Faux : la permission Android est accordée, c'est la localisation système qui est coupée. Le message devrait distinguer « permission refusée » de « localisation Android désactivée ». L'interrupteur « Ma position » de l'appli a été activé en plus, sans effet.
- **Boucle depuis Ceillac** : D3 toujours présent (« Ce résultat désigne une rue ou une zone » pour le village). D4 toujours présent : « Voir Boucle 1 · 9,13 km » (8 s) ouvre Itinéraire sur Nimègue, sans tracé, Départ rempli et Arrivée vide. Nouvelle bulle « Afficher la carte autour de toi ? Elle se charge depuis internet. » ; répondu « Plus tard ».
- **« Plus court »** : sur `6fb6ad8c3`, « Assistant en ligne injoignable ; coût éventuellement réservé » (compteur à 0,00 € sur 2,00 €), puis proposition de séance. Sur `b27dd12fb` (D5), juste après une boucle calculée, la réponse reprend mot pour mot la première (« Je peux rechercher « les Baladins Ceillac »… »), sans distance réduite visible ; à confirmer.
- **« À quelle allure je cours un 10 km »** : santé en ligne coupée, puis activée. Les deux fois : « aucune course enregistrée ces 90 derniers jours ». Les 5 sorties Samsung ne sont pas visibles pour l'assistant, ce qui est cohérent avec F-P2.
- **Interrupteur « Santé avec l'Assistant en ligne »** : une fois activé (état « coché »), le libellé reste « Désactivé : aucune donnée de santé ne part en ligne » (capture `P2-D-sante-en-ligne`). Libellé faux, ou état faux : à vérifier, c'est un sujet de confidentialité.

### F-P2 — Santé / Health Connect
1. Avant l'autorisation, « Synchroniser maintenant » ne fait toujours rien. Seul un toucher sur la carte « Accès à autoriser » ouvre l'écran Health Connect. Le correctif F1 (`b0c4bbe76`) n'est pas présent dans `6fb6ad8c3` ; sur `b27dd12fb`, la permission était déjà accordée et je n'ai pas pu retester ce cas.
2. Après les 29 permissions : synchronisation automatique, « Lecture incomplète. Pas encore de données. Synchronisé · 21 nov. 2 h 26 ». « Synchroniser maintenant » ne change rien.
3. Pourtant, **Health Connect contient bien les données** (Données et accès > Exercice > 18 nov. : « Jogging · 52 min · Samsung Health »).
4. Le vrai import passe par la carte d'état, puis « La période à importer » (3 mois), puis « Importer mes données Santé ». Il demande l'historique étendu (validé par le propriétaire). Résultat : « Synchronisation en cours », puis en environ 25 s **« Lecture partielle : des totaux journaliers ont déjà été vérifiés. Les autres lectures restent à reprendre. (code : X:java.lang.IllegalStateException) »**. « Reprendre la synchronisation » donne le même échec en 10 s.
5. Exception avalée sans trace : [HealthConnectDurableImport.kt:378](../../app-ui/src/main/kotlin/com/programmesport/adaptive/HealthConnectDurableImport.kt) attrape `Throwable` et ne garde que le nom de classe. Rien dans le logcat ; il faudrait au moins un `Log.w` avec la pile en debug.
6. Données réellement reçues : totaux journaliers (18 nov. : distance 10 km, énergie totale 2 204 kcal ; 21 nov. : 1 559 kcal), « 52 min · 2 séances cette semaine ». **Aucune sortie** n'arrive au journal, d'où H bloqué et l'allure inconnue de l'assistant.
7. Incohérence : avant l'import, l'écran Santé affiche « Pas de donnée Santé enregistrée depuis le 18 oct. » alors qu'il n'a aucune donnée.
8. Protection de capture : Le Fil, Corps, Santé et Progrès sortent noirs une fois des données santé présentes. C'est cohérent avec F2, mais Le Fil n'affiche que des séances.

## Données fictives créées (téléphone et compte de test dédiés, accord du propriétaire)

Saisies à la main dans Samsung Health > Ajout rapide :

| Type | Date | Détail |
|---|---|---|
| Course | mer. 18 nov., 07:30 | 10,00 km · 52:00 · 5'12"/km |
| Course | lun. 9 nov., 06:45 | 5,50 km · 27:00 · 4'54"/km |
| Course | mer. 28 oct., 18:10 | 8,00 km · 44:00 · 5'30"/km |
| Course | mer. 14 oct., 09:00 | 12,00 km · 1:08:00 · 5'40"/km |
| Course | ven. 2 oct., 08:15 | 7,00 km · 33:00 · 4'42"/km |
| Marche | lun. 16 nov., 17:00 | 4,20 km · 50:00 |
| Sommeil | nuit du 19 au 20 nov. | 23:04 → 06:04 (7 h) |
| Poids | sam. 21 nov., 01:50 | 72,4 kg |

- **Erreurs de saisie supprimées** : 6 courses enregistrées par erreur à 0,50 km (27 oct., 28 oct., 12 oct., 14 oct., 27 sept., 2 oct.) et une course à 7 km datée du 25 août. Toutes ont été supprimées du journal Samsung (vérifié semaine par semaine). Une course de test de 14 s (démarrage chronométré pour le comparatif) a aussi été supprimée.
- **FC au repos** : pas de saisie manuelle possible dans cette version de Samsung Health ; rien créé.
- **Données déjà présentes avant moi** : FC (58-82 bpm, repos 63 bpm le 9 nov.), poids précédent environ 65 kg, marches du 2 et du 8 nov., course de 4 km le 7 nov.
- Fichier `recette-ceillac.gpx` (5 points) poussé dans `Download/`.

## État laissé sur le téléphone (passe 2)

- `b27dd12fb` installé ; Health Connect autorisé (lecture, historique, arrière-plan) ; Assistant en ligne **activé** ; Santé avec l'Assistant en ligne **activé** (libellé contradictoire) ; « Ma position » de l'appli activé.
- Relief Andorre **déplacé** en `files/dem-sauvegarde-recette` (la sauvegarde de la passe 1 a été remplacée par le nouveau relief, identique). Pour le remettre : `adb shell run-as com.programmesport.adaptive.debug mv files/dem-sauvegarde-recette files/dem`, mais **seulement après correction du crash**.
- Samsung Health : refus du partage de position pour la météo. Mode modification de l'accueil ouvert puis quitté par Retour, sans retrait volontaire de tuile.

## Pour la suite

1. Crash `DemModulesImpl` : ordre d'initialisation, correctif trivial et prioritaire.
2. Import Health Connect : exposer la pile de l'`IllegalStateException`, puis relancer l'import des sorties (exercices).
3. GPX partagé : brancher l'intent `SEND` sur l'écran Itinéraire (tracé, départ et arrivée).
4. E1 : contrôle de la somme Geofabrik après redirection ; libellé d'attente Wi-Fi faux.
5. D : message de localisation (système coupé ou permission refusée) ; D3 et D4 toujours ouverts ; libellé « Santé avec l'Assistant en ligne ».

---

# Passe 3 — 21/11/2026 (consignes Fil 2, items 1 à 5)

- **Build** : `28d10a8a6` (`:app-ui:installDebug`, 3 min 1 s). Depuis `b27dd12fb` (passe 2), seuls D3 (défilement du refus) et le plafond Mistral ont changé. Les items GPX, D1, D5, B1, F1 et F2 de la consigne étaient déjà dans `b27dd12fb` ; je les ai rejoués sur `28d10a8a6`.
- La section « Passe 2 » existait déjà (ma passe précédente) ; celle-ci s'appelle donc « Passe 3 ».
- Captures : [`device-captures/passe3/`](device-captures/passe3/).

| Item | Verdict | Détail |
|---|---|---|
| 1. GPX partagé | **PROBLÈME** | Mes fichiers > Download > `recette-ceillac.gpx` > Partager > « Programme Sport · essai » : l'écran Itinéraire s'ouvre et la carte saute vers une zone zoomée, mais **aucun tracé**, Départ et Arrivée vides. Une bulle « Afficher la carte autour de toi ? » masque la carte ; répondu « Plus tard ». `P3-GPX-resultat`, `P3-GPX-apres-plustard`. |
| 2. D4 « Cette proposition n'est plus actuelle… » | **NON** | Le message n'apparaît nulle part dans la feuille, que j'ai parcourue en entier. « Voir Boucle 1 · 9,13 km » remplit Départ (les Baladins), laisse Arrivée vide, et la carte **ne se centre sur aucun tracé visible**. `P3-D4-voir-boucle`. |
| 3. B3 fluidité, 5 calques (relief ombré, courbes, pentes ≥ 30°, itinéraires de randonnée, pistes cyclables) | voir chiffres | 30 s : 1 749 images, **Janky 70,38 %**, mais **legacy 6,52 %**. p50 8 ms, p90 10 ms, p95 12 ms, p99 23 ms. GPU p99 7 ms. High input latency 244, Slow UI thread 99. AP 30,8 → 33,6 °C, statut 0. |
| 3. B3 fluidité, 0 calque | **OK** | 30 s : 1 901 images, **Janky 10,36 %**, legacy 4,63 %. p50 6 ms, p90 7 ms, p95 9 ms, p99 23 ms. GPU p99 4 ms. High input latency 45, Slow UI thread 102. AP 31,5 → 33,2 °C, statut 0. |
| 4. F1 Synchroniser sans permission | **PROBLÈME** | Les 31 permissions Health Connect ont été retirées (`pm revoke`), puis Santé > carte d'état > « Synchroniser maintenant » : **aucun message**. Rien de nouveau dans l'arbre d'accessibilité à 0,6 s ni à 2,6 s ; l'écran est protégé, la capture sort noire. La carte affiche « Accès à autoriser. Données indisponibles ». |
| 4. F2 protection limitée | **OK** | Après Santé : Jour, Entraîner, Explorer et Corps se capturent normalement (414, 200, 211, 495 Ko). Santé et Le Fil restent protégés (noir). |
| 4. D1 VMA sans IA | **OK** | Assistant en ligne coupé le temps du test : fiche locale complète (définition, 4 à 7 min, tests terrain, 95-105 % / 80-90 % / 60-70 %), « Application · sans IA », 17 s. Assistant en ligne réactivé ensuite (« Actif · repli… »). |
| 4. D5 « Plus court » après une boucle | **PROBLÈME** | Juste après « Voir Boucle 1 · 9,13 km » : réponse générique « Je peux rechercher « Ceillac », puis calculer une boucle… », sans distance réduite. Le bouton « Préparer ce parcours » de cette réponse **n'ouvre rien** (2 essais). |
| D3 (nouveau commit) | **OK partiel** | Le refus « Ce résultat désigne une rue ou une zone… » est désormais visible à l'écran sans défilement manuel. Le village « Ceillac, Hautes-Alpes » reste refusé comme départ. |
| 5. E Données détaillées Andorre | **PROBLÈME** | « Réessayer », puis en 5 s « Échec : Somme de contrôle Geofabrik illisible : réessaie plus tard. ». La 301 est suivie ; c'est la somme de contrôle qui échoue. Taille 0, état Échec. |
| 5. E Relief Andorre | **OK, mais crash** | 25 % → 53 % → 80 % → « Relief prêt · 17 Mo · zooms 0 à 12 » en **21 s** (le compteur « utilisés » est resté à 1 Ko cette fois). **Crash d'Explorer reproduit sur `28d10a8a6`** dès le relief installé (`DemModulesImpl.kt:103`, init avant `idBySlug`). Relief remis de côté (`files/dem-sauvegarde-recette`). |

**Remarque B3.** Les deux compteurs de gfxinfo divergent fortement avec 5 calques (70 % contre 6,5 %), alors que les centiles restent bons. Le compteur récent compte les échéances manquées par rapport au rafraîchissement de l'écran (120 Hz) ; le *legacy* reflète mieux la saccade perçue. En passe 2, sur `b27dd12fb`, avec 2 calques actifs, l'écart était moindre (20,3 % contre 10,4 %).

**État après passe 3.** Permissions Health Connect **retirées** pour le test F1 : il faudra les réaccorder à la main (écran Health Connect) avant la suite (synchronisation, allure, fantôme). Assistant en ligne actif. Relief de côté. Calques tous désactivés.

---

# Passe 4 : 21/11/2026 matin

Build `0079c04f4` (`claude/sharp-knuth-ox64hf`), installé par `:app-ui:installDebug`. Aucun code modifié, aucune clé saisie. Captures : [`device-captures/passe4/`](device-captures/passe4/).

## Synthèse passe 4

| # | Test | Résultat |
|---|---|---|
| 1 | Relief remis en place (`files/dem`), Explorer | **OK** : aucun plantage ([p4-1](device-captures/passe4/p4-1-explorer.jpg)) |
| 2 | `recette-ceillac.gpx` partagé depuis Mes fichiers | **OK** : tracé dans Itinéraire en 3 s, « 1 trace(s) GPX ouverte(s)… » ([p4-2](device-captures/passe4/p4-2-gpx-partage.jpg)). Le champ Départ reste vide. |
| 3 | Andorre, Données détaillées | **PROBLÈME** (voir ci-dessous) |
| 4 | Import Santé après réaccord | **PROBLÈME** : même code, aucune pile au journal (voir ci-dessous) |
| 5 | « Synchroniser maintenant » sans permission | **PROBLÈME** : un message apparaît, mais c'est le mauvais ([p4-5](device-captures/passe4/p4-5-sync-sans-permission.jpg)) |
| 6 | D4 : force-stop, Assistant, « Voir Boucle 1 » sans passer par Itinéraire | **OK** : boucle tracée à Ceillac ([p4-6](device-captures/passe4/p4-6-boucle1-panneau-reduit.jpg)). Le panneau la masque tant qu'on ne le réduit pas ([p4-6b](device-captures/passe4/p4-6-voir-boucle1.jpg)). |
| 7 | B3, un calque à la fois | Relief ombré nettement le plus coûteux (tableau ci-dessous) |
| 8a | Recherche « Nimègue », puis Assistant, puis « Voir Boucle 1 » | **PROBLÈME** : Départ = Ceillac 1, mais la carte reste sur Nimègue, sans tracé visible ni centrage ([p4-8a](device-captures/passe4/p4-8a-boucle1-apres-nimegue.jpg)) |
| 8b | Recherche « Nimègue », puis GPX partagé | **OK** : tracé visible, carte centrée sur Ceillac ([p4-8b](device-captures/passe4/p4-8b-gpx-apres-recherche.jpg)) |

## Détails

**2. Méthode.** Un partage envoyé directement par `adb am start … SEND` avec l'URI MediaStore n'est pas représentatif : `SecurityException: … has no access to content://media/external/file/122`, car le shell ne peut pas transmettre ce droit. Le test valide passe par Mes fichiers, puis Partager, puis « Programme Sport · essai ».

**3. Message exact entre parenthèses :**
`Geofabrik renvoie vers une adresse non autorisée (download.geofabrik.de).`
Texte complet : « Échec : Somme de contrôle Geofabrik illisible (Geofabrik renvoie vers une adresse non autorisée (download.geofabrik.de).) : réessaie plus tard. » ([p4-3](device-captures/passe4/p4-3-andorre.jpg))

**4. Import Santé.**
- 29 permissions Santé accordées à la main par le propriétaire. `logcat -s HealthImport` tournait dès avant l'accord.
- « Synchroniser maintenant » touché deux fois. La carte passe brièvement à « Lecture à vérifier… », puis revient à :
  « Lecture partielle : des totaux journaliers ont déjà été vérifiés. Les autres lectures restent à reprendre. (code : X:java.lang.IllegalStateException) »
- **Pile logcat : aucune.** Il n'y a aucune ligne `HealthImport` en 2 essais, ni dans le filtre ni dans le journal complet, tous processus confondus.
- Dans `0079c04f4`, le seul endroit qui fabrique « X:… » est `HealthConnectDurableImport.kt:385`, juste après `Log.w("HealthImport", …)` (l. 384, en debug).
- Deux conclusions possibles :
  - (a) le code affiché est un **état ancien conservé** (il n'a pas le suffixe `/stage/reason` ni `/HEALTH_…` que le nouveau code ajouterait), et l'import du jour n'est pas passé par ce `catch` ;
  - (b) l'import n'atteint pas ce chemin.
- Le journal ne montre que des contentions de verrou de 1,5 à 7,5 s sur `HealthDataStore` (`pendingImports` l. 276, `latestJournalMeasurements` l. 1244, `sourceBounds` l. 1224, `healthConnectDailyTotals` l. 1490), recopiées dans `logcat-p4-import.txt`.
- L'écran affiche aussi « ✓ Activités sportives jusqu'au 18 novembre ». Le compte rendu de l'import reste illisible.

**5. Sans permission (0 accordée) :**
- Le message est celui de la lecture partielle et de l'IllegalStateException ci-dessus, au lieu de « accès à autoriser ».
- Calories actives et Distance affichent « ✓ jusqu'au… » alors qu'aucune permission n'est accordée. Activités sportives et Pas affichent bien « non autorisé » et un bouton Autoriser.

**8a. Autres constats.**
- Taper « Nimègue » dans le champ Départ déplace la carte sans remplir le champ.
- « Itinéraire » depuis la fiche du lieu Nimègue demande « Touche la carte pour placer le point » au lieu de prendre le lieu.
- Le village de Ceillac reste refusé (« Ce résultat désigne une rue ou une zone… », D3) ; « Ceillac 1 » a servi de départ.

**7. Fluidité de la carte.** 30 s de gestes (pincements, glissés), un seul calque actif, fond Plan IGN, zone de Ceillac. Comparaison de la passe 3 : 0 calque, 4,6 % legacy.

| Calque seul | Images | Saccadées (legacy) | p90 / p99 | Slow UI thread | AP avant → après |
|---|---|---|---|---|---|
| Relief ombré | 1879 | **49,4 %** | 21 / 29 ms | 905 | 31,9 → **43,9 °C** |
| Courbes de niveau | 1785 | 26,8 % | 17 / 30 ms | 379 | 37,4 → 39,0 °C |
| Pentes ≥ 30° | 1783 | 18,1 % | 15 / 25 ms | 252 | 36,5 → 38,0 °C |
| Randonnée balisée | 1761 | 15,8 % | 13 / 21 ms | 235 | 35,7 → 37,9 °C |
| Pistes cyclables | 1742 | 16,6 % | 14 / 23 ms | 243 | 35,6 → 38,1 °C |

- Le pourcentage « Janky frames » moderne reste entre 68 et 78 % partout, car l'échéance à 120 Hz pénalise tout. La colonne legacy est celle qui discrimine.
- Le GPU reste bas (p99 de 8 à 12 ms) : le coût est sur le fil UI. Thermique au statut 0 tout du long.

## État laissé (passe 4)
- Relief remis en place dans `files/dem` (Andorre, 17 Mo).
- 29 permissions Health Connect accordées.
- Itinéraire : dernier GPX ouvert, non enregistré.
- Aucun fichier supprimé. Aucun réglage système modifié.

---

# Passe 5 : 21/11/2026 fin de matinée

Builds `daed14b0a` (points 1 à 7), puis `0ccae0ec5` (point 8, pont Santé vers le journal D-61). Aucun code modifié, aucune clé saisie. Captures : [`device-captures/passe5/`](device-captures/passe5/). Les écrans Santé, Le Fil et Assistant sortent noirs (protection de capture) ; leur texte est relevé dans l'arbre d'accessibilité.

## Synthèse passe 5

| # | Test | Résultat |
|---|---|---|
| 1 | B3, relief ombré seul, 30 s | **Mieux** : 41,6 % saccadées (legacy), contre 49,4 % en passe 4 ; AP 28,4 → 36,7 °C (+8,3), contre 31,9 → 43,9 °C (+12,0) ([p5-b3](device-captures/passe5/p5-b3-relief.jpg)) |
| 2 | Andorre, Données détaillées | **PROBLÈME** : chemin refusé désormais affiché ([p5-2](device-captures/passe5/p5-2-andorre.jpg)) |
| 3 | Nimègue, puis Assistant, puis « Voir Boucle 1 » | **Partiel** : boucle tracée, carte sur Ceillac (plus sur Nimègue), mais le panneau masque l'essentiel de la boucle ([p5-3](device-captures/passe5/p5-3-boucle1-apres-nimegue.jpg)) |
| 4 | Import Santé, avec logcat | **Cause trouvée** : `HEALTH_HISTORY_PERMISSION_REQUIRED` (pile ci-dessous) |
| 5 | « Synchroniser maintenant » sans aucune permission | **Non fait** : exige de retirer toutes les permissions ; reporté |
| 6 | Ouvrir une sortie du Fil | Voir point 8 |
| 7 | Automatique, « Séances sportives », synchronisation | Catégorie déjà cochée (« Autorisé ») ; aucun aperçu ; même erreur |
| 8 | Aperçu, courses Samsung dans Le Fil, fiche, assistant | **PROBLÈME** : 2 courses sur 5, sans distance ; pas d'aperçu ; l'assistant dit n'avoir aucune distance |

## Détails

**1. Méthode.** Point de départ identique à la passe 4 : carte centrée sur Ceillac par le GPX, puis relief ombré seul, même script. Un premier essai, sur une carte zoomée dans une zone vide, donnait 3,4 % : il n'est pas comparable et je ne le retiens pas.

| Mesure | Passe 4 | Passe 5 |
|---|---|---|
| Saccadées (legacy) | 49,4 % | **41,6 %** |
| p90 / p99 | 21 / 29 ms | 17 / 31 ms |
| Slow UI thread | 905 | 737 |
| AP avant → après | 31,9 → 43,9 °C | 28,4 → 36,7 °C |

**2. Message exact entre parenthèses :**
`Geofabrik renvoie vers une adresse non autorisée (download.geofabrik.de/europe/andorra/andorra-latest.osm.pbf.md5).`

**4. Import Santé.**
- **Aperçu « à vérifier » :** aucun aperçu n'attend de confirmation. L'écran indique : « Le bilan conservé concerne une autre sélection. Ce nouveau choix n'a pas encore été lu. » Cela confirme que le code vu en passe 4 était un état ancien.
- **Lancement :** « Importer mes données Santé » (30 jours) seul ne produit rien pendant 90 s. L'import ne part qu'avec « Reprendre la synchronisation ».
- **Message affiché ensuite :** « Lecture partielle : des totaux journaliers ont déjà été vérifiés. Les autres lectures restent à reprendre. (code : X:java.lang.IllegalStateException/HEALTH_HISTORY_PERMISSION_REQUIRED) »
- **Diagnostic de l'import :** « Aucune cause technique conservée pour cet import. »
- **Ligne Activités sportives :** « ✓ jusqu'au 18 novembre », alors que la lecture échoue.
- **Pile complète (`logcat-p5-healthimport.txt`), identique sur `daed14b0a` et `0ccae0ec5` :**
```
W/HealthImport: Manual import failed
java.lang.IllegalStateException: HEALTH_HISTORY_PERMISSION_REQUIRED
  at com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport.requirePublicationAccess(HealthConnectArchiveTransport.kt:102)
  at com.programmesport.adaptive.HealthConnectDurableImport$execute$2$guarded$1.requirePublicationAccess(HealthConnectDurableImport.kt:214)
  at com.programmesport.adaptive.HealthConnectDataImport.confirmFamily(HealthConnectDataImport.kt:313)
  at com.programmesport.adaptive.HealthConnectDataImport$confirmFamily$1.invokeSuspend(Unknown Source:15)
  at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:100)
  …
```
- **État des permissions :** 29 accordées sur 31. `READ_HEALTH_DATA_HISTORY` et `READ_HEALTH_DATA_IN_BACKGROUND` sont à `granted=false`. « Tout autoriser » dans la fenêtre Health Connect ne les inclut pas : il faut aller dans Santé Connect > appli > « Accès supplémentaires ». Elles n'étaient toujours pas activées au moment du test.
- **Anomalie :** l'import publie via `confirmFamily` et exige l'historique même pour des séances de moins de 30 jours (la course du 18 nov.). Sans cette permission, aucune séance n'est confirmée.

**8. Le Fil et l'assistant (`0ccae0ec5`).**
- **Le Fil :** « 11 activités · 3 familles », journal sportif depuis le 28 octobre. Semaine du 16 au 22 nov. : « 2 activités, 1 h 42 connues », c'est-à-dire Course 52 min et Marche 50 min, notées « Réalisé · Importé · Health Connect · com.sec.android.app.shealth ».
- **Courses Samsung présentes : 2 sur 5.**
  - 18 nov. (52 min) et 9 nov. (27 min) sont visibles.
  - 28 oct. (44 min) n'a pas été vue.
  - 14 oct. et 2 oct. sont absentes : « Avant le 28 octobre 2026, seules tes mesures de santé sont connues ».
  - Elles viennent d'un import antérieur : l'import manuel du jour échoue.
- **Distance :** aucune n'est affichée dans la liste.
- **Fiche de la course du 18 nov.** (« Séance et sources ») :
  - Durée « 52 min · 3120 secondes ».
  - **Distance « Non renseignée »**, alors que Samsung a 10,00 km.
  - Effort et charge « Non renseigné(e) ».
  - Note : « effort et distance non fournis ».
  - Ni grille de cartes, ni allure moyenne : une liste de 4 champs.
  - La distance D-61 n'a pas pu s'appliquer, faute d'import réussi sur cette version.
- **Aperçu « activités sportives » à confirmer :** aucun n'est apparu, ni avec « Synchroniser maintenant », ni avec « Reprendre la synchronisation ».
- **Assistant (Mistral en ligne), question « À quelle allure je cours un 10 km ? »** Il **n'utilise pas les sorties** :
  > « Je n'ai pas de distance enregistrée sur tes sorties récentes, donc je ne peux pas calculer ton allure réelle sur 10 km à partir de tes données. Par contre, ton objectif Cooper (2800 m en 12 min) donne une allure de référence : environ 14 km/h, soit un 10 km en ~43 min… »

## État laissé (passe 5)
- Build `0ccae0ec5` installé.
- 29 permissions Health Connect sur 31 (historique et arrière-plan non accordés).
- Itinéraire : boucle 1 de Ceillac affichée.
- Aucun fichier supprimé, aucun réglage système modifié.

## Passe 5, complément : historique et arrière-plan accordés (`0ccae0ec5`)

`READ_HEALTH_DATA_HISTORY` et `READ_HEALTH_DATA_IN_BACKGROUND` sont passés à `granted=true` après validation manuelle du propriétaire (31 permissions sur 31).

- **« Synchroniser maintenant » :** aucun import ne part. La carte garde l'ancien message `…/HEALTH_HISTORY_PERMISSION_REQUIRED`.
- **« Reprendre la synchronisation » sur la sélection 30 jours :** rien ne se passe en 60 s, et rien n'apparaît au journal.
- **« 3 mois », puis « Importer mes données Santé » :** le bilan « de cet échec » affiche aussitôt `…/HEALTH_HISTORY_PERMISSION_REQUIRED`, sans nouvelle ligne `HealthImport`. C'est le bilan conservé de cette sélection, pas une nouvelle lecture.
  - Diagnostic affiché : « Aucun détail technique n'a été conservé pour cet échec. »
  - Le redémarrage forcé de l'appli ne change rien.
- **« Reprendre la synchronisation » sur la sélection 3 mois :** l'import part vraiment et échoue autrement. Le message devient « (code : X:java.lang.IllegalStateException) », sans suffixe.
  - Pile (`logcat-p5b-healthimport.txt`) :
```
W/HealthImport: Manual import failed
java.lang.IllegalStateException: Check failed.
  at com.programmesport.healtharchive.HealthDataStore.apply$lambda$1(HealthDataStore.kt:733)
  at com.programmesport.healtharchive.HealthDataStore.tx(HealthDataStore.kt:180)
  at com.programmesport.healtharchive.HealthDataStore.apply(HealthDataStore.kt:721)
  at com.programmesport.healtharchive.HealthDataStore.confirmHealthConnectFamily(HealthDataStore.kt:712)
  at com.programmesport.adaptive.HealthConnectDataImport$confirmFamily$4.invokeSuspend(HealthConnectDataImport.kt:316)
  …
```
  - Lecture du code (`data-local/…/HealthDataStore.kt:733`) : `check(r.status==REVIEW || r.status==CONFIRMED || selectedFamilies!=null && r.status==READING)`.
  - Le run repris est celui qui avait échoué. Son statut n'est donc aucun des trois, et la confirmation de famille est refusée.
  - Aucun moyen visible de repartir d'un import neuf : « Importer » réaffiche le bilan d'échec, « Reprendre » relance le run en échec.
- **Aperçu « activités sportives » :** toujours aucun.
- **Le Fil :** inchangé (11 activités ; 2 courses Samsung sur 5, sans distance).
- **Assistant :** inchangé (pas de distance connue).

---

# Passe 6 : 21/11/2026 après-midi

Build `6745c38c9`. Aucun code modifié, aucune clé saisie. Captures et relevés : [`device-captures/passe6/`](device-captures/passe6/).

## Synthèse passe 6

| # | Test | Résultat |
|---|---|---|
| 1a | Andorre, Données détaillées | **OK** : prête en 13 s environ ([p6-1](device-captures/passe6/p6-1-andorre.jpg)) |
| 1b | Classement de Cartes téléchargées | **OK** : zones dans l'ordre demandé, alphabétique dans chaque zone ([p6-1-liste](device-captures/passe6/p6-1-liste-haut.jpg), [liste complète](device-captures/passe6/liste-regions.txt)) |
| 2 | Import Santé neuf (30 jours, puis 3 mois) | **PROBLÈME** : aucun import neuf ne démarre ; `HEALTH_IMPORT_RUN_NOT_PUBLISHABLE` |
| 3 | Accueil 5 min sans toucher | **OK** : aucun flash relevé |
| 4 | « Voir Boucle 1 » | **PROBLÈME (régression)** : aucune boucle visible ; la carte montre l'Ubaye au lieu de Ceillac ([p6-4](device-captures/passe6/p6-4-voir-boucle1.jpg), [panneau réduit](device-captures/passe6/p6-4-boucle1-panneau-reduit.jpg)) |

## Détails

**1a. Andorre.**
- Déroulé chronométré : 8 s jusqu'au premier changement d'état, 13 s jusqu'à « Prête ».
- Affichage : « Prête · 1 Mo · données du 2026-11-20 », « 792 lieux · 5590 chemins · 57 itinéraires balisés », « Traitement 2 s · base 1 Mo ».
- Fichiers : `files/osm/europe_andorra.db` (1 388 544 octets), plus un `europe_andorra.db.building-journal` vide resté sur place.
- Stockage affiché : 18 Mo utilisés (relief 17 Mo compris).

**1b. Classement.**
- Relevé complet par l'arbre d'accessibilité : 135 lignes.
- Zones dans cet ordre : France (25), Europe (37), Afrique (11), Amérique centrale (4), Amérique du Nord (23), Amérique du Sud (7), Asie (16), Océanie (4).
- Ordre alphabétique (collation française) vérifié dans chaque zone : conforme.
- Remarques :
  - L'outre-mer (Guadeloupe, Guyane, Martinique, Mayotte) est classé dans France.
  - Les États-Unis et le Canada sont listés par État ou province, avec le pays entre parenthèses.
  - Bosnie-Herzégovine a été vue lors d'un premier passage rapide, mais pas lors du relevé lent : elle est à revérifier.

**2. Import Santé.** 31 permissions sur 31 accordées.
- **30 jours, puis « Importer mes données Santé » :**
  - Rien ne démarre en 45 s, et le journal reste vide.
  - Le bouton « Importer » disparaît ; seul « Reprendre la synchronisation » reste.
  - L'écran garde « Le bilan conservé concerne une autre sélection. Ce nouveau choix n'a pas encore été lu. »
- **« Reprendre la synchronisation » :** l'ancien run est repris et échoue aussitôt (`logcat-p6-healthimport.txt`) :
```
W/HealthImport: Manual import failed
java.lang.IllegalStateException: HEALTH_IMPORT_RUN_NOT_PUBLISHABLE
  at com.programmesport.healtharchive.HealthDataStore.apply$lambda$1(HealthDataStore.kt:733)
  at com.programmesport.healtharchive.HealthDataStore.tx(HealthDataStore.kt:180)
  at com.programmesport.healtharchive.HealthDataStore.apply(HealthDataStore.kt:721)
  at com.programmesport.healtharchive.HealthDataStore.confirmHealthConnectFamily(HealthDataStore.kt:712)
  at com.programmesport.adaptive.HealthConnectDataImport$confirmFamily$4.invokeSuspend(HealthConnectDataImport.kt:316)
```
- **3 mois, puis « Importer » :**
  - Le bilan d'échec conservé s'affiche aussitôt : « Lecture partielle … (code : X:java.lang.IllegalStateException/HEALTH_IMPORT_RUN_NOT_PUBLISHABLE) ».
  - Aucune nouvelle ligne `HealthImport` en 60 s.
  - Le correctif `e44d3f0d1` (« Importer abandonne un run en échec resté en pause ») ne se déclenche donc pas ici. Le run en échec n'est probablement pas « en pause ».
- **Conséquences :**
  - Aucun aperçu « activités sportives ».
  - Le Fil est inchangé : 11 activités, 2 courses Samsung sur 5, sans distance.
  - Fiche de course : non retestée (inchangée).
  - Assistant : non retesté, faute de nouvelles données.

**3. Accueil 5 minutes (14:07:30 → 14:12:30), écran allumé (`mWakefulness=Awake` à chaque relevé).**
- **Captures :** 110 captures, environ une toutes les 2,7 s, avec la luminance moyenne de 12 points. Elle est restée à 237 sur les 110, sans aucune capture noire ni vide. La protection d'écran n'a donc pas basculé.
- **Rendu :** 61 images seulement en 5 min (gfxinfo), donc presque aucun redessin.
- **Journal :** les seules lignes WindowManager ou SurfaceFlinger liées à l'appli sont 2 lignes SurfaceFlinger à 14:10:00, qui retirent le calque d'animation du démarrage (`animation-leash of starting_reveal`) :
```
I/SurfaceFlinger: id=23689 Removed Surface(name=112efba com.programmesport.adaptive.debug/com.programmesport.adaptive.MainActivity)/@0x5550a5f - animation-leash of starting_reveal#23689 (179)
I/SurfaceFlinger: destroyed Surface(… MainActivity)/@0x5550a5f - animation-leash of starting_reveal#23689
```
  Aucune modification de FLAG_SECURE, aucun relayout.
- **Limite de la méthode :** un flash de moins de 2,7 s entre deux captures peut échapper à ce relevé.
- Un premier essai à 14:01 n'est pas retenu : le téléphone s'était verrouillé (écran de verrouillage dans l'arbre).

**4. « Voir Boucle 1 ».**
- Déroulé : nouvelle conversation Assistant (« boucle de 10 km au départ de Ceillac »), puis « Préparer ce parcours », « Ceillac 1 », « Calculer », et enfin « Voir Boucle 1 » (9,07 km).
- Départ renseigné : « Ceillac 1, France ».
- La carte reste sur la vallée de l'Ubaye (St-Antoine, Fouillouse, Torrent de Chillol). La boucle n'est visible ni au-dessus du panneau, ni panneau réduit (seule la légende « Départ / retour » apparaît).
- En passe 5, la boucle était tracée sur Ceillac : c'est une régression.

## État laissé (passe 6)
- Build `6745c38c9`.
- Andorre : données détaillées (1 Mo) et relief (17 Mo).
- 31 permissions Health Connect sur 31.
- Itinéraire : départ Ceillac 1, boucle 1 sélectionnée.
- Aucun réglage système modifié.

---

# Passe 7 : 21/11/2026 fin d'après-midi (dernière avant l'APK)

Build `91682b23e`. Aucun code modifié, aucune clé saisie. Captures : [`device-captures/passe7/`](device-captures/passe7/). Santé, Le Fil et Assistant sont protégés à la capture ; leur texte est relevé dans l'arbre d'accessibilité.

## Synthèse passe 7

| # | Test | Résultat |
|---|---|---|
| 1 | Import Santé « 30 jours », puis « Importer » | **PROBLÈME** : aucun import neuf visible ; « Reprendre » échoue sur `HEALTH_IMPORT_RUN_NOT_PUBLISHABLE` |
| 1 | Aperçu « activités sportives » | **Absent** |
| 1 | 5 courses Samsung dans Le Fil, avec distance | **3 sur 5, sans distance** (cumul 0,0 km) |
| 1 | Assistant « À quelle allure je cours un 10 km ? » | **Partiel** : il liste les sorties mais ne calcule aucune allure (aucune distance) |
| 2a | Boucle Ceillac, puis « Voir Boucle 1 » (sans recherche avant) | **PROBLÈME** : la carte reste sur l'Ubaye, aucune boucle visible ([p7-2a](device-captures/passe7/p7-2a-voir-boucle1.jpg), [réduit](device-captures/passe7/p7-2a-panneau-reduit.jpg)) |
| 2b | Après une recherche « Nimègue » | **OK** : boucle tracée, cadrée sur Ceillac, entièrement visible ([p7-2b](device-captures/passe7/p7-2b-boucle1-apres-nimegue.jpg)) |
| 3 | Explorer avec relief | **OK** : relief présent (`files/dem/europe-andorra.pmtiles`), aucun plantage (tampon crash vide) |
| 3 | GPX partagé | **OK** ([p7-3-gpx](device-captures/passe7/p7-3-gpx.jpg)) |
| 3 | Accueil 2 min | **OK** : 78 captures identiques (luminance 237), écran allumé, 26 images rendues, aucune ligne WindowManager ou SurfaceFlinger de l'appli |
| 3 | Andorre | **OK** : « Prête · 1 Mo · données du 2026-11-20 » ([p7-3-andorre](device-captures/passe7/p7-3-andorre.jpg)) |

## Détails

**1. Import Santé.** 31 permissions sur 31. `logcat -s HealthImport` tourne en arrière-plan (`logcat-p7-healthimport.txt`).
- **« 30 jours » (23 oct. → 22 nov.), puis « Importer mes données Santé » :**
  - Aucune ligne au journal en 40 s.
  - L'écran garde « Le bilan conservé concerne une autre sélection. Ce nouveau choix n'a pas encore été lu. » et le bilan précédent `…/HEALTH_IMPORT_RUN_NOT_PUBLISHABLE`.
  - « Détail de cet import » : « Aucune cause technique conservée pour cet import. »
- **« Reprendre la synchronisation » :** échec quelques secondes plus tard.
```
W/HealthImport: Manual import failed
java.lang.IllegalStateException: HEALTH_IMPORT_RUN_NOT_PUBLISHABLE
  at com.programmesport.healtharchive.HealthDataStore.apply$lambda$1(HealthDataStore.kt:733)
  at com.programmesport.healtharchive.HealthDataStore.tx(HealthDataStore.kt:180)
  at com.programmesport.healtharchive.HealthDataStore.apply(HealthDataStore.kt:721)
  at com.programmesport.healtharchive.HealthDataStore.confirmHealthConnectFamily(HealthDataStore.kt:712)
  at com.programmesport.adaptive.HealthConnectDataImport$confirmFamily$4.invokeSuspend(HealthConnectDataImport.kt:316)
```
  Rien à l'écran ne permet de savoir si c'est un run neuf qui échoue à la confirmation ou l'ancien run repris. Le correctif `aa1362998` ne produit pas d'import réussi sur cet appareil.
- **Le Fil :** inchangé, « 11 activités · 3 familles », journal sportif depuis le 28 octobre.
- **Assistant (réponse « Application · sans IA »)** : liste des « Activités réalisées … 11 sur 90 jours ».
  - Courses Samsung présentes : 18 nov. (52 min), 9 nov. (27 min) et **28 oct. (44 min)**. Les courses du 14 oct. et du 2 oct. sont absentes ; elles sont antérieures au début du journal.
  - « Cumul de distance sur la période (ce n'est pas une séance) : 0,0 km. » Aucune allure n'est calculée.
  - Contradiction dans la même réponse : « Journal local — course, 90 derniers jours : rien dans le journal pour cette période. »
  - Elle mentionne aussi : « L'accès aux archives est désactivé dans Paramètres → Assistant / IA. »
- **Fiche de course :** inchangée depuis la passe 5 (distance « Non renseignée », ni grille ni allure). Je ne l'ai pas rouverte, aucune nouvelle donnée n'étant arrivée.

**2. Boucle.**
- **Sans recherche préalable :** nouvelle conversation, « Préparer ce parcours », « Ceillac 1 », « Calculer », puis « Voir Boucle 1 » (9,07 km).
  - Départ renseigné : « Ceillac 1, France ».
  - La carte reste exactement sur la vue de la passe 6 (Ubaye : St-Antoine, Torrent de Chillol). Aucune boucle n'est visible, même panneau réduit et après un dézoom.
  - Le correctif `91682b23e` ne couvre pas ce cas : la vue retenue lors de la session précédente prime toujours.
- **Après une recherche « Nimègue » :** même enchaînement. La boucle est tracée, cadrée sur Ceillac et entièrement visible au-dessus des boutons (panneau en position réduite).

**3. Non-régression.**
- **Accueil :** une capture par seconde environ pendant 120 s, avec `mWakefulness=Awake` vérifié à la fin. Les 78 valeurs de luminance sont identiques. Seules 26 images ont été rendues sur la période. Aucun flash relevé.
- **Andorre :** le fichier vide `europe_andorra.db.building-journal` est toujours présent à côté de la base.

## État laissé (passe 7)
- Build `91682b23e`.
- Andorre : données détaillées et relief.
- 31 permissions Health Connect.
- Itinéraire : dernier GPX ouvert.
- Aucun réglage système modifié.

---

# Passe 8 : 21/11/2026, 16 h 20

Build `7df2d8eca` (journal d'étapes de l'import en debug). Aucun code modifié, aucune clé saisie. Captures : [`device-captures/passe8/`](device-captures/passe8/).

## Synthèse passe 8

| # | Test | Résultat |
|---|---|---|
| 1a | « 30 jours », puis « Importer » | **PROBLÈME** : le toucher est reçu (16:21:05), mais **aucune ligne `HealthImport`**, même pas « click start » ; aucun message à l'écran |
| 1b | « Reprendre la synchronisation » | **PROBLÈME** : reprend l'ancien run sur 3 mois (pas 30 jours) ; échec `HEALTH_IMPORT_RUN_NOT_PUBLISHABLE` sur `HeartRateRecord` (statut PAUSED) |
| 1c | Aperçu « activités sportives » | **Absent** ; Le Fil et la fiche non revérifiés (aucun import réussi) |
| 2 | Force-stop, relance, Assistant, boucle Ceillac, « Voir Boucle 1 » sans recherche avant | **Partiel** : carte sur Ceillac, boucle tracée ; le panneau la masque à l'ouverture ([p8-2](device-captures/passe8/p8-2-voir-boucle1.jpg)) ; panneau réduit, elle est presque entière, le bas touchant la barre de navigation ([réduit](device-captures/passe8/p8-2-panneau-reduit.jpg)) |

## 1. Import Santé : toutes les lignes HealthImport (`logcat-p8-healthimport.txt`)

**Après « 30 jours » (23 oct. → 22 nov.), puis « Importer mes données Santé » :** aucune ligne.
- Le journal complet de l'appli montre le toucher (`ViewPostIme pointer 0/1` à 16:21:05), puis plus rien.
- Lecture du code (`HealthConnectDataEntry.kt:693-722`) : `startManual` (l. 177, qui écrit « click start ») n'est pas atteint. Le clic s'arrête dans les contrôles du bouton : liste des permissions requises (l. 699-711), comparaison de la sélection (l. 714-717, qui devrait afficher « La sélection ou les données ont changé… », non vu), ou `requestPermissions` (l. 720, aucune fenêtre Santé Connect ouverte).
- L'écran garde « Le bilan conservé concerne une autre sélection. Ce nouveau choix n'a pas encore été lu. »

**Après « Reprendre la synchronisation » :**
```
I/HealthImport(10857): click start from=2026-08-22 until=2026-11-22
I/HealthImport(10857): startManual from=2026-08-22 until=2026-11-22 types=31
I/HealthImport(10857): ticket=FAILED run=68d2d9fe31c8473abb0c3c1b8a0523e5
I/HealthImport(10857): pending=[68d2d9fe31c8473abb0c3c1b8a0523e5:PAUSED]
I/HealthImport(10857): cancel 68d2d9fe31c8473abb0c3c1b8a0523e5: refused HEALTH_IMPORT_ALREADY_CONFIRMED
I/HealthImport(10857): decision adopted=68d2d9fe31c8473abb0c3c1b8a0523e5:PAUSED resumed=true retry=31
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=ActiveCaloriesBurnedRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BasalMetabolicRateRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BloodPressureRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BodyFatRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BodyTemperatureRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BodyWaterMassRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=BoneMassRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=CyclingPedalingCadenceRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=DistanceRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=ElevationGainedRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=ExerciseSessionRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=FloorsClimbedRecord
I/HealthImport(10857): confirmFamily run=68d2d9fe31c8473abb0c3c1b8a0523e5 status=PAUSED type=HeartRateRecord
W/HealthImport(10857): Manual import failed
W/HealthImport(10857): java.lang.IllegalStateException: HEALTH_IMPORT_RUN_NOT_PUBLISHABLE
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore.apply$lambda$1(HealthDataStore.kt:733)
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore$$ExternalSyntheticLambda60.invoke(D8$$SyntheticClass:0)
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore.tx(HealthDataStore.kt:180)
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore.apply(HealthDataStore.kt:721)
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore.apply$default(HealthDataStore.kt:720)
W/HealthImport(10857): 	at com.programmesport.healtharchive.HealthDataStore.confirmHealthConnectFamily(HealthDataStore.kt:712)
W/HealthImport(10857): 	at com.programmesport.adaptive.HealthConnectDataImport$confirmFamily$4.invokeSuspend(HealthConnectDataImport.kt:316)
W/HealthImport(10857): 	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
W/HealthImport(10857): 	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:100)
W/HealthImport(10857): 	at kotlinx.coroutines.internal.LimitedDispatcher$Worker.run(LimitedDispatcher.kt:124)
W/HealthImport(10857): 	at kotlinx.coroutines.scheduling.TaskImpl.run(Tasks.kt:89)
W/HealthImport(10857): 	at kotlinx.coroutines.scheduling.CoroutineScheduler.runSafely(CoroutineScheduler.kt:586)
W/HealthImport(10857): 	at kotlinx.coroutines.scheduling.CoroutineScheduler$Worker.executeTask(CoroutineScheduler.kt:798)
W/HealthImport(10857): 	at kotlinx.coroutines.scheduling.CoroutineScheduler$Worker.runWorker(CoroutineScheduler.kt:717)
W/HealthImport(10857): 	at kotlinx.coroutines.scheduling.CoroutineScheduler$Worker.run(CoroutineScheduler.kt:704)
```

**Lecture de ces lignes :**
- « Reprendre » relance la sélection du run en attente (22 août → 22 nov., soit « 3 mois »), pas les 30 jours choisis.
- Le ticket est FAILED, le run `68d2d9fe…` est PAUSED.
- L'abandon est refusé : `HEALTH_IMPORT_ALREADY_CONFIRMED`. Le run est alors adopté et repris (`resumed=true retry=31`).
- `confirmFamily` passe 12 familles, dont `DistanceRecord` et `ExerciseSessionRecord`, sans erreur, puis échoue sur `HeartRateRecord`, toujours au statut PAUSED.
- En résumé : un run déjà partiellement confirmé ne peut être ni abandonné, ni publié en PAUSED. L'import reste bloqué sur ce run.

## 2. Boucle (relance à froid, sans recherche avant)
- Déroulé : nouvelle conversation, « Préparer ce parcours », « Ceillac 1 », « Calculer », puis « Voir Boucle 1 » (9,07 km).
- La carte est sur Ceillac ; la vue Ubaye des passes 6 et 7 ne revient plus.
- Le cadrage ne tient pas compte du panneau à mi-hauteur : à l'ouverture, seuls le haut de la boucle et le point de départ sont visibles.
- Panneau réduit : la boucle est visible presque entière, le bas touchant la barre de navigation.

## État laissé (passe 8)
- Build `7df2d8eca`.
- 31 permissions Health Connect.
- Run Santé `68d2d9fe…` toujours PAUSED.
- Itinéraire : boucle 1 de Ceillac.

---

# Passe 9 : 21/11/2026, 17 h

Build `a4ebac94f` (D-62 : une famille complète reste publiable quand le run est en pause). Aucun code modifié, aucune clé saisie. Journal complet : [`logcat-p9-healthimport.txt`](logcat-p9-healthimport.txt) (76 lignes).

## Synthèse passe 9

| # | Test | Résultat |
|---|---|---|
| 1a | L'import se termine-t-il ? | **OUI** : « Bilan de la sélection précédente : À jour · 21 nov. · 17 h 05 », environ 10 min après « Reprendre » |
| 1b | Aperçu « activités sportives » à confirmer | **Absent** : aucun aperçu ni bouton de confirmation n'est apparu ; la publication s'est faite sans étape visible |
| 1c | Courses Samsung dans Le Fil, avec distance | **Inchangé** : 11 activités, courses du 18 nov. (52 min) et du 9 nov. (27 min) ; **distance toujours « Non renseignée »** |
| 1d | Fiche de course | Inchangée : liste Durée / Distance / Effort / Charge, ni grille ni allure |
| 1e | Assistant « À quelle allure je cours un 10 km ? » | **Partiel** : Mistral voit la course du 18 nov. (52 min) mais pas sa distance, et la demande |
| 2 | « Voir Boucle 1 » : panneau réduit, boucle visible ? | **Partiel** : panneau plus bas (environ 1520 px au lieu de 1070), mais le cadrage ne suit pas ; seuls le départ et le haut de la boucle sont visibles ([p9-2](device-captures/passe9/p9-2-voir-boucle1.jpg)) |

## 1. Import Santé

**Note de méthode.** Mes premiers touchers sur « Importer » (passes 7 et 8, et le premier de cette passe) tombaient à côté du bouton : la page se réorganise pendant la lecture de l'arbre. L'absence de ligne « click » en passe 8 venait donc de ma méthode, pas de l'appli. En visant le bouton parent (`[45,1321][1035,1456]`, enabled, clickable), le clic est bien journalisé.

**« 30 jours », puis « Importer » (16:53:29) :**
```
click Importer pending=68d2d9fe31c8473abb0c3c1b8a0523e5 issue=false
permissions required=30 missing=0
click start from=2026-10-23 until=2026-11-22
startManual from=2026-10-23 until=2026-11-22 types=31
ticket=FAILED run=68d2d9fe31c8473abb0c3c1b8a0523e5
pending=[68d2d9fe31c8473abb0c3c1b8a0523e5:PAUSED]
cancel 68d2d9fe31c8473abb0c3c1b8a0523e5: refused HEALTH_IMPORT_ALREADY_CONFIRMED
```
Message à l'écran : « Une lecture est déjà en attente. Reprends-la ici ou vérifie Sources et imports avant de choisir une autre période ou sélection. »

**« Reprendre la synchronisation » (16:55:48) :**
```
click start from=2026-08-22 until=2026-11-22
startManual from=2026-08-22 until=2026-11-22 types=31
ticket=FAILED run=68d2d9fe…
pending=[68d2d9fe…:PAUSED]
cancel 68d2d9fe…: refused HEALTH_IMPORT_ALREADY_CONFIRMED
decision adopted=68d2d9fe…:PAUSED resumed=true retry=31
16:55:49  confirmFamily … status=PAUSED  (ActiveCalories → HeartRateRecord : 13 familles)
16:58:10–17:01:47  confirmFamily … status=READING  (HeartRateVariability → TotalCaloriesBurnedRecord)
17:02:49–17:02:50  confirmFamily … status=PAUSED  (nouvelle reprise, les 30 familles en 1 s)
17:05:36  confirmFamily … status=READING type=Vo2MaxRecord
17:05:38  confirmFamily … status=REVIEW  type=WeightRecord
```
- Aucune ligne `Manual import failed` : le blocage `HEALTH_IMPORT_RUN_NOT_PUBLISHABLE` sur `HeartRateRecord` a disparu.
- Pendant la lecture, l'écran affiche « Synchronisation en cours », puis « Ouverture des données locales… » et enfin « À jour · 21 nov. · 17 h 05 ».
- La période reprise est toujours celle de l'ancien run (22 août → 22 nov.), et non les 30 jours choisis.
- **Après l'import :** Le Fil affiche toujours « 11 activités · 3 familles ». La fiche de la course du 18 nov. indique « Distance : Non renseignée » et « effort et distance non fournis ». Les séances déjà présentes au journal ne reçoivent pas la distance relue (`DistanceRecord` est confirmé dans le run).
- **Assistant (Mistral en ligne) :** « Appliquée sur 10 km, ça donne environ 43 minutes. Attention : c'est une extrapolation… Tu as une idée de ce que tu as parcouru en 52 min le 18 novembre ? » Il voit donc la sortie, mais sans distance.

## 2. Boucle
- Déroulé : nouvelle conversation, « Préparer ce parcours », « Ceillac 1 », « Calculer », puis « Voir Boucle 1 » (9,07 km).
- La carte est sur Ceillac. Le panneau arrive en position basse : sa poignée est à 1 565 px, contre 1 110 px en passe 8.
- Mais le cadrage ne tient pas compte du panneau : la boucle reste sous lui, on ne voit que le point de départ, le début du tracé et le départ du lacet.

## État laissé (passe 9)
- Build `a4ebac94f`.
- Import Health Connect « À jour » (run `68d2d9fe…`).
- 31 permissions.
- Itinéraire : boucle 1 de Ceillac.

---

# Passe finale : 21/11/2026 soir

Build `a1e88f06c` (horloge de séance posée au départ, refus de départ journalisés, en-tête Santé). Aucun code modifié. Captures : [`device-captures/finale/`](device-captures/finale/) ; journal `SessionStart`, `AppOperation` et `HealthImport` : [`logcat-finale.txt`](logcat-finale.txt).

- **Mot de passe de test de la sauvegarde (fourni par le propriétaire, téléphone et compte de test) : `Recette-S21-test`.**
- **Localisation :** active depuis 19:47 (`location_mode=3`), activée par le propriétaire avant la passe. Je l'avais d'abord crue coupée : erreur de ma part, corrigée ici.

## Synthèse

| # | Test | Résultat |
|---|---|---|
| 1a | « Commencer cette séance », séance du jour (Prise de repères) | **PROBLÈME** : refusée, `START_PREVIEW_STALE` ([01](device-captures/finale/01-seance-jour.jpg)) |
| 1b | « Commencer cette séance », séance du bouton Play (Course facile à la demande) | **PROBLÈME** : même refus ([02](device-captures/finale/02-seance-play.jpg)) |
| 2 | Séance libre neuve | **OK** : durée affichée et qui compte (4 s, puis 43 s, puis 1 min 8 s) ; plus de « Reprendre une séance conservée » ni de « Durée inconnue » ; le résumé affiche « 1 min 28 s de séance hors pause, repos inclus » ([03](device-captures/finale/03-libre-depart.jpg), [03b](device-captures/finale/03b-libre-30s.jpg), [04](device-captures/finale/04-libre-resume.jpg)) |
| 3a | En-tête Santé conforme à l'import | **PROBLÈME** : l'en-tête reste « Lecture à vérifier. Données indisponibles. Date de synchronisation inconnue », alors que le bilan indique « À jour · 21 nov. · 17 h 05 » |
| 3b | Aperçu « activités sportives » à confirmer | **Absent** |
| 3c | Distances dans Le Fil, fiche de course | **PROBLÈME** : course du 18 nov. avec « Distance : Non renseignée » ; ni grille ni allure |
| 3d | Assistant « À quelle allure je cours un 10 km ? » | **Partiel** : il voit 4 courses (27, 30, 44 et 52 min) « enregistrées sans distance » et ne donne pas d'allure ; il assimile à tort l'allure du test Cooper (12 min) à une allure de 10 km |
| 4 | Vraie sortie de 2 min (téléphone immobile, en intérieur, branché en USB) | **Partiel** : « Recherche du GPS… » pendant environ 50 s, puis « GPS perdu · la distance reprendra avec le signal » jusqu'à la fin. Le système a reçu un point GPS (6 satellites, précision d'environ 64 m), que l'appli n'a pas retenu. Résumé : « Sortie trop courte pour être mesurée · Trace incomplète · 2 min 43 s ». La sortie de test a été supprimée. |
| 5 | Sauvegarde avec le mot de passe de test | **PROBLÈME (BLOQUANT)** : après « Choisir le fichier », la fenêtre se ferme, aucun sélecteur de fichier ne s'ouvre et aucun fichier n'est créé |

## 1. Lignes SessionStart et AppOperation (toutes)

Séance du jour, 19:54:01 :
```
W/SessionStart: preview stale: plan=true heads={assistant_turn=29} day=2026-11-21/2026-11-21 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
W/AppOperation: operation failed: com.programmesport.adaptive.AppModel$PublicOperationRefusal: java.lang.IllegalArgumentException: START_PREVIEW_STALE
W/AppOperation: com.programmesport.adaptive.AppModel$PublicOperationRefusal: java.lang.IllegalArgumentException: START_PREVIEW_STALE
W/AppOperation: 	at com.programmesport.adaptive.AppModel.requireSessionPreview(AppModel.kt:898)
W/AppOperation: 	at com.programmesport.adaptive.AppModel.access$requireSessionPreview(AppModel.kt:209)
W/AppOperation: 	at com.programmesport.adaptive.AppModel$start$3.invokeSuspend(AppModel.kt:2095)
W/AppOperation: 	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
W/AppOperation: 	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:100)
W/AppOperation: 	at android.os.Handler.handleCallback(Handler.java:959)
W/AppOperation: 	… (pile Android)
W/AppOperation: Caused by: java.lang.IllegalArgumentException: START_PREVIEW_STALE
W/AppOperation: 	at com.programmesport.adaptive.AppModel.requireSessionPreview(AppModel.kt:899)
```
Séance du bouton Play, 19:54:30 : lignes identiques (`preview stale: plan=true heads={assistant_turn=29} …`, `START_PREVIEW_STALE` à `AppModel.kt:898/899`).

- **Message à l'écran :** « L'aperçu, le budget, le matériel ou le programme a changé. Relis une nouvelle proposition avant de commencer. »
- **Lecture :** la seule « tête » signalée comme changée est `assistant_turn=29`. Chaque tour de conversation de l'Assistant semble rendre périmé l'aperçu des séances proposées.
- **Aucune issue à l'écran :** relire l'aperçu ne régénère rien, et le même refus revient.

## 3. Santé, détail
- La carte d'en-tête, une fois ouverte, montre « Ouverture des données locales… » pendant environ 20 s, puis « Bilan de la sélection précédente : À jour · 21 nov. · 17 h 05 ».
- Revenu sur l'en-tête, il affiche toujours « Lecture à vérifier… ».
- Aucune ligne `HealthImport` pendant la passe : aucun import n'a été relancé.

## 5. Sauvegarde, détail
- Réglages, « Sauvegarde et restauration », « Créer une sauvegarde », puis saisie du mot de passe dans les deux champs (16 caractères chacun, vérifiés dans l'arbre d'accessibilité ; le message « Les deux mots de passe doivent correspondre » disparaît), puis « Choisir le fichier ».
- La fenêtre se ferme. L'activité au premier plan reste `MainActivity` : aucun sélecteur de fichiers Android n'est lancé.
- Rien au journal. Aucun fichier `.psbackup` nouveau dans le stockage.
- Reproduit 2 fois.
- Remarque : lorsque le clavier est ouvert, toucher le second champ ne lui donne pas le focus ; la saisie continue dans le premier champ (32 caractères). Il faut fermer le clavier entre les deux champs.

## État laissé
- Build `a1e88f06c`.
- Une séance libre « Marche · endurance » arrêtée sans série (historique « abandonnée »).
- Aucune sauvegarde créée.
- 31 permissions Health Connect.

## Passe finale, complément : vraie sortie dehors (propriétaire, 21/11 à 20:45)

Sortie faite par le propriétaire, téléphone débranché, en marchant. Constats du propriétaire, puis relevés sur le téléphone. Aucune capture de carte ni aucune coordonnée n'est mise dans le dépôt.

| Point | Résultat |
|---|---|
| Position reçue, distance qui avance | **OK** : 1,7 km mesurés |
| Allure pendant la sortie | **OK** : elle varie en direct (propriétaire) |
| Écran éteint | **OK** : l'enregistrement continue (propriétaire) |
| Arrêt | **GÊNANT** : il faut appuyer plusieurs fois sur « Terminer », environ 10 à 13 s avant que la sortie s'arrête (propriétaire). Le journal de ce moment n'est plus disponible (tampon écrasé). |
| Écran de fin | « Marche · 1,7 km · 28 min 2 s · Trace incomplète », avec Distance 1,7 km, Durée 28 min 2 s, Dénivelé 100,57 m et **Allure 10:44/km**. Bouton « Garder dans mon journal ». |
| Le Fil | Sortie présente : « Marche · **19 min** · 1,7 km · Réalisé · Mesuré · Outdoor GPS · trace incomplète ou non qualifiée ». La semaine affiche 1,7 km et 13 activités au total. |
| Fiche de la sortie | Distance mesurée 1,7 km ; Durée totale **28 min** (pauses comprises) ; Durée active **18 min** ; « Données interrompues : cette sortie ne sert pas de référence. Hors comparaison ». **Pas d'allure** sur la fiche, ni de grille de cartes. |
| Assistant (Mistral) | **Utilise la sortie** : « D'après ta dernière sortie, aujourd'hui : 1,73 km en 28 minutes, soit environ **16 min 10 au kilomètre**, ce qui fait environ 3,7 km/h. C'est une allure de balade… » |

**Incohérences relevées**
- **Trois durées pour la même sortie :** 28 min 2 s sur l'écran de fin, 19 min dans Le Fil, 18 min actives sur la fiche. Le Fil arrondit l'active à 19 au lieu de 18, ou utilise une autre base.
- **Deux allures :** 10:44/km à l'écran de fin (sur la durée active, 1,73 km en environ 18,6 min) contre 16:10/km pour l'assistant (sur la durée totale de 28 min). L'assistant en conclut « allure de balade », alors que l'allure active correspond à une marche rapide (environ 5,6 km/h).
- **Trace « incomplète » :** la sortie est marquée « Données interrompues… Hors comparaison », alors que le propriétaire a marché sans interruption volontaire. Sans le journal de la sortie, impossible de dire quelles coupures GPS ont été détectées.
- **« Outdoor GPS »** dans Le Fil : nom interne.

**À corriger en priorité :** l'arrêt de la sortie qui ne répond pas, l'allure à afficher sur la fiche, et une seule durée et une seule allure de référence (active) partagées par l'écran de fin, Le Fil, la fiche et l'assistant.

**Comparaison avec une montre (Apple Watch Ultra 2 du propriétaire, lancée presque en même temps, arrêtée plus tard)**

Le propriétaire précise s'être arrêté environ 10 min sans appuyer sur Pause. Cela explique l'écart entre les 28 min totales et les 18 min actives.

| Mesure | Programme Sport | Watch Ultra 2 | Lecture |
|---|---|---|---|
| Distance | 1,73 km | 1,81 km | −4 % : acceptable pour le GPS d'un téléphone |
| Durée active | 18 min | 20:39 (« Durée entraînement ») | la montre a été arrêtée plus tard |
| Durée totale | 28 min 2 s | 34:54 | idem |
| Allure moyenne | 10:44/km | 11'24"/km (vitesse 5,2 km/h) | cohérente avec la durée active plus courte |
| **Dénivelé** | **100,57 m** | **11 m** (point bas 20 m, point haut 25 m) | **environ 9 fois trop** : le bruit d'altitude GPS n'est pas filtré |
| Allure selon l'assistant | 16 min 10/km | — | **faux** : il divise par la durée totale, arrêt compris |

**Conclusions mises à jour**
1. **Distance et allure active : fiables** (écart de 4 à 6 % avec la montre).
2. **Dénivelé : BLOQUANT pour un usage rando ou trail.** 100 m annoncés pour 11 m réels sur un parcours presque plat. Il faut lisser l'altitude, ou utiliser le baromètre ou le relief installé.
3. **Un arrêt sans Pause disqualifie la sortie :** « Données interrompues… Hors comparaison ». Un arrêt immobile devrait compter comme une pause automatique (la montre le traite ainsi), pas comme une interruption de trace.
4. **Assistant :** il doit utiliser la durée et l'allure actives (10:44/km), pas la durée totale. Il présente aujourd'hui une marche à 5,6 km/h comme « une allure de balade ».
5. **Absents chez nous, présents sur la montre :** vitesse moyenne et maximale, rythme maximal, pas, cadence, fréquence cardiaque moyenne et maximale, calories. Ce sont les pistes pour la future fiche de sortie (voir INSPIRATION-SAMSUNG, grille de cartes).

---

# Passe de clôture : 21-22/11/2026, nuit

Build `66fdc7dec` (en-tête Santé, journal du pont HealthBridge). Aucun code modifié. Mot de passe de test de la sauvegarde : `Recette-S21-test`. Localisation active. Journal complet : [`logcat-cloture.txt`](logcat-cloture.txt) (`SessionStart`, `AppOperation`, `Backup`, `HealthBridge`, `HealthImport`).

## Synthèse

| # | Test | Résultat |
|---|---|---|
| 1a | Séance du jour, « Commencer cette séance » | **PROBLÈME** : refusée, `START_PREVIEW_STALE` ; la tête changée est désormais `outdoor_activity_link=1, raw_activity=1` (la sortie du soir) ([01](device-captures/cloture/01-seance-jour.jpg)) |
| 1b | Séance du bouton Play | **Non testable** : le bouton central n'est plus « Voir la séance proposée » mais « Vérifier. Une décision t'attend. Un import attend ta vérification » ; il ouvre la fiche de la marche du soir |
| 2 | Sauvegarde avec le mot de passe de test | **PROBLÈME (BLOQUANT)** : deux champs remplis (16 caractères chacun, clavier fermé entre les deux), puis « Choisir le fichier » : la fenêtre se ferme, **aucun sélecteur** ne s'ouvre (`MainActivity` reste au premier plan), aucun fichier n'est créé |
| 3a | En-tête Santé | **Corrigé après synchronisation** : « Lecture à vérifier… » à l'ouverture, puis, après « Synchroniser maintenant », « 37 à valider. Mesures · 21 nov. 1 h 50. Synchronisé · 21 nov. 17 h 05 ». « 37 à valider » n'ouvre aucune liste d'éléments à valider. |
| 3b | Aperçu « activités sportives » | **Absent** : le pont ne propose rien (`offered=0`) |
| 3c | Distances dans Le Fil | **PROBLÈME** : les courses importées restent sans distance (`withoutDistance=11`) ; seule la marche GPS du soir a une distance (1,7 km) |
| 4 | Sortie de 1 min, puis « Terminer » | **OK** : 1 appui, fenêtre de confirmation en 2,4 s au plus ; 1 appui sur « Terminer » dans la fenêtre, résumé en 7,1 s au plus (mesures incluant environ 2 s de relecture d'écran par cycle). Résumé : « Marche · 18 m · 1 min 20 s », 18 m alors que le téléphone était **immobile** (bruit GPS compté comme distance). Sortie de test supprimée. |

## Toutes les lignes des journaux
```
11-21 23:43:25.172 W/SessionStart( 4884): preview stale: plan=true heads={outdoor_activity_link=1, raw_activity=1} day=2026-11-21/2026-11-21 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
11-21 23:43:25.173 W/AppOperation( 4884): operation failed: com.programmesport.adaptive.AppModel$PublicOperationRefusal: java.lang.IllegalArgumentException: START_PREVIEW_STALE
11-21 23:43:25.173 W/AppOperation( 4884): com.programmesport.adaptive.AppModel$PublicOperationRefusal: java.lang.IllegalArgumentException: START_PREVIEW_STALE
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.programmesport.adaptive.AppModel.requireSessionPreview(AppModel.kt:902)
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.programmesport.adaptive.AppModel.access$requireSessionPreview(AppModel.kt:210)
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.programmesport.adaptive.AppModel$start$3.invokeSuspend(AppModel.kt:2101)
11-21 23:43:25.173 W/AppOperation( 4884): 	at kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith(ContinuationImpl.kt:34)
11-21 23:43:25.173 W/AppOperation( 4884): 	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:100)
11-21 23:43:25.173 W/AppOperation( 4884): 	at android.os.Handler.handleCallback(Handler.java:959)
11-21 23:43:25.173 W/AppOperation( 4884): 	at android.os.Handler.dispatchMessage(Handler.java:100)
11-21 23:43:25.173 W/AppOperation( 4884): 	at android.os.Looper.loopOnce(Looper.java:257)
11-21 23:43:25.173 W/AppOperation( 4884): 	at android.os.Looper.loop(Looper.java:342)
11-21 23:43:25.173 W/AppOperation( 4884): 	at android.app.ActivityThread.main(ActivityThread.java:9634)
11-21 23:43:25.173 W/AppOperation( 4884): 	at java.lang.reflect.Method.invoke(Native Method)
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.android.internal.os.RuntimeInit$MethodAndArgsCaller.run(RuntimeInit.java:619)
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.android.internal.os.ZygoteInit.main(ZygoteInit.java:929)
11-21 23:43:25.173 W/AppOperation( 4884): Caused by: java.lang.IllegalArgumentException: START_PREVIEW_STALE
11-21 23:43:25.173 W/AppOperation( 4884): 	at com.programmesport.adaptive.AppModel.requireSessionPreview(AppModel.kt:903)
11-21 23:43:25.173 W/AppOperation( 4884): 	... 12 more
11-21 23:46:42.935 I/Backup  ( 4884): prepare export scope=BOTH activity=true
11-21 23:47:24.621 I/HealthBridge( 4884): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0
11-21 23:47:24.622 I/HealthBridge( 4884): offered=0
11-21 23:47:25.434 I/HealthBridge( 4884): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0
11-21 23:47:25.435 I/HealthBridge( 4884): offered=0
```
Aucune ligne `HealthImport` : aucun import manuel n'a été relancé.

## Lecture des journaux
- **Séances proposées :** l'aperçu est déclaré périmé dès qu'une autre « tête » du journal change (tour de l'Assistant en passe finale ; activité Outdoor ou brute ici). Toute activité nouvelle bloque donc la séance du jour, jusqu'à régénération de la proposition, qu'aucun bouton ne déclenche.
- **Sauvegarde :** le seul signe de vie est `prepare export scope=BOTH activity=true`. Le lancement du sélecteur de fichiers (création de document) ne suit pas.
- **Pont Santé vers journal :** 17 séances dans l'archive, 2 candidates déjà connues, **11 sans distance**, 0 ajout, 0 proposition. Les distances de Samsung Health (saisie manuelle, 10 km, 5,5 km…) ne sont pas rattachées aux séances.

## Autres constats
- **« Voir le bilan » bloque le départ d'une sortie :** après la sortie du soir, le menu « Partir » ne propose plus « Démarrer une sortie », seulement « Tracer un parcours » et « Voir le bilan », même après « Fermer ». Seul un arrêt forcé de l'appli rend le bouton. C'est probablement la cause des « plusieurs appuis » ressentis par le propriétaire.
- **Dénivelé de la marche du soir recalculé :** 19,12 m sur le bilan (100,57 m affichés le soir même ; 11 m mesurés par la montre).
- **Sortie immobile :** 18 m comptés en 1 min 20 s. Le bruit GPS à l'arrêt devient de la distance.

## État laissé
- Build `66fdc7dec`.
- Marche du soir gardée au journal (1,7 km).
- Sortie de test de 1 min supprimée.
- Aucune sauvegarde créée.
- Ambition « Faire 50 pompes d'affilée en mars » (créée pendant l'audit) toujours présente.

---

# Vérification avant APK : 22/11/2026, nuit

Build `a9c18b1cb` (sortie gardée qui ne masque plus « Démarrer une sortie », 243 zones de cartes pliables). Aucun code modifié. Mot de passe de test de la sauvegarde : `Recette-S21-test`. Journal : [`logcat-avant-apk.txt`](logcat-avant-apk.txt).

## Synthèse

| # | Test | Résultat |
|---|---|---|
| 1 | Séance du jour | **PROBLÈME** : toujours « L'aperçu, le budget, le matériel ou le programme a changé… » ; **aucun bouton « Revoir la séance à jour »** à l'écran (seul « Commencer cette séance » reste). Fermer et rouvrir l'aperçu ne change rien. 2 refus `preview stale` (`heads={outdoor_activity_link=1, raw_activity=1}`). |
| 2 | Sauvegarde | **Sélecteur : OK après 5 min 55 s** (préparation). **Fichier : PROBLÈME** : `Programme-Sport-2026-11-22.psbackup` créé dans Téléchargements mais de **0 octet**, toujours vide 1 min après ; aucune ligne `Backup` après le lancement du sélecteur. Pendant les 6 min d'attente, l'écran revient à « Sauvegarde et restauration » sans indicateur de progression. |
| 3 | Santé, synchroniser | Pas d'aperçu « activités sportives » (`offered=0`). En-tête : « Lecture à vérifier… » à l'ouverture, puis « 37 à valider · Synchronisé · 21 nov. 17 h 05 » après synchronisation. **Distances : rejetées comme « autre application »** (voir journal). |
| 4 | Sortie de 1 min, « Garder », menu « Partir » | **OK** : « Démarrer une sortie » est de nouveau proposé sans arrêt forcé. Pour une sortie trop courte, « Garder quand même » ouvre une feuille « Ajouter au journal » à confirmer, soit 2 gestes de plus. |
| 5 | Cartes téléchargées | **OK** : zones pliables (▲ / ▼) : France 27, Europe 46, Afrique 31, Amérique centrale 11, Amérique du Nord 66… **Les 50 États américains et le district de Columbia** (51 lignes) et **les 13 provinces et territoires du Canada** sont tous présents, plus le Groenland et le Mexique ([05](device-captures/avant-apk/05-cartes.jpg)). |

## Lignes SessionStart
```
11-22 01:17:49.260 W/SessionStart(16969): preview stale: plan=true heads={outdoor_activity_link=1, raw_activity=1} day=2026-11-22/2026-11-22 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
11-22 01:18:44.818 W/SessionStart(16969): preview stale: plan=true heads={outdoor_activity_link=1, raw_activity=1} day=2026-11-22/2026-11-22 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
```

## Lignes Backup
```
11-22 01:19:32.947 I/Backup  (16969): prepare export scope=BOTH activity=true
11-22 01:19:32.953 I/Backup  (16969): prepare: journal
11-22 01:19:35.741 I/Backup  (16969): prepare: health archive
11-22 01:21:47.729 I/Backup  (16969): prepare: bundle written, fingerprint
11-22 01:21:47.856 I/Backup  (16969): prepare: verification
11-22 01:25:25.721 I/Backup  (16969): prepare: ready
11-22 01:25:25.740 I/Backup  (16969): prepared step=EXPORT_READY
11-22 01:25:25.740 I/Backup  (16969): export picker requested step=EXPORT_READY sameOperation=true
11-22 01:25:25.774 I/Backup  (16969): picker launched
11-22 01:25:27.315 I/Backup  (17097): [GmsBackupAccountManager] Backup account not found in gmscore.
```
Lecture : la préparation dure 5 min 53 s (journal, puis archive Santé en 2 min 12 s, puis vérification en 3 min 38 s). Le sélecteur s'ouvre, le fichier est créé par le sélecteur, mais **son contenu n'est jamais écrit** : aucun journal après `picker launched`. La ligne `GmsBackupAccountManager` vient d'un autre processus (Google), sans rapport.

## Lignes HealthBridge
```
11-22 01:32:29.693 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:29.779 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:29.906 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:29.958 I/HealthBridge(16969): distance parts=15 kept=1 rejected={autre application=14}
11-22 01:32:30.023 I/HealthBridge(16969): distance parts=23 kept=1 rejected={autre application=22}
11-22 01:32:35.490 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:35.551 I/HealthBridge(16969): distance parts=10 kept=1 rejected={autre application=9}
11-22 01:32:35.595 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:35.680 I/HealthBridge(16969): distance parts=11 kept=1 rejected={autre application=10}
11-22 01:32:35.733 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:35.781 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:35.829 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:35.873 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:35.926 I/HealthBridge(16969): distance parts=11 kept=1 rejected={autre application=10}
11-22 01:32:35.974 I/HealthBridge(16969): distance parts=7 kept=1 rejected={autre application=6}
11-22 01:32:35.981 I/HealthBridge(16969): distance parts=1 kept=1 rejected={}
11-22 01:32:35.985 I/HealthBridge(16969): distance parts=1 kept=1 rejected={}
11-22 01:32:35.998 I/HealthBridge(16969): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0
11-22 01:32:35.999 I/HealthBridge(16969): offered=0
11-22 01:32:36.112 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.157 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.201 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.254 I/HealthBridge(16969): distance parts=15 kept=1 rejected={autre application=14}
11-22 01:32:36.301 I/HealthBridge(16969): distance parts=23 kept=1 rejected={autre application=22}
11-22 01:32:36.343 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:36.388 I/HealthBridge(16969): distance parts=10 kept=1 rejected={autre application=9}
11-22 01:32:36.433 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:36.513 I/HealthBridge(16969): distance parts=11 kept=1 rejected={autre application=10}
11-22 01:32:36.561 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.608 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.656 I/HealthBridge(16969): distance parts=8 kept=1 rejected={autre application=7}
11-22 01:32:36.707 I/HealthBridge(16969): distance parts=7 kept=0 rejected={autre application=7}
11-22 01:32:36.756 I/HealthBridge(16969): distance parts=11 kept=1 rejected={autre application=10}
11-22 01:32:36.799 I/HealthBridge(16969): distance parts=7 kept=1 rejected={autre application=6}
11-22 01:32:36.806 I/HealthBridge(16969): distance parts=1 kept=1 rejected={}
11-22 01:32:36.811 I/HealthBridge(16969): distance parts=1 kept=1 rejected={}
11-22 01:32:36.822 I/HealthBridge(16969): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0
11-22 01:32:36.822 I/HealthBridge(16969): offered=0
```
Lecture : pour chaque séance, la plupart des morceaux de distance Health Connect sont écartés avec le motif « autre application ». Sur ce téléphone, les distances de Samsung Health semblent attribuées à un autre paquet que la séance elle-même, ce qui laisse 11 séances sans distance et ne produit aucun ajout ni aucune proposition.

## État laissé
- Build `a9c18b1cb`.
- Une sortie de test d'environ 1 min (« trop courte ») ajoutée au journal.
- Un fichier vide `Programme-Sport-2026-11-22.psbackup` dans Téléchargements.

---

# Vérification finale : 22/11/2026, 5 h

Build `d7a60fbee` (ANR Santé, sauvegarde journalisée, refus de séance qui ferme l'aperçu, raisons d'écartement du pont). Aucun code modifié. Mot de passe de test : `Recette-S21-test`. Journal complet : [`logcat-verification-finale.txt`](logcat-verification-finale.txt).

## Synthèse

| # | Test | Résultat |
|---|---|---|
| 1 | Corps : Santé, Progrès, Santé, 3 fois, pendant une synchronisation | **OK** : 9 changements d'onglet, contenu présent à chaque fois (23 lignes pour Santé, 35 pour Progrès), **aucun écran blanc**, aucune fenêtre « ne répond pas », aucune ligne `AndroidRuntime` ni `ActivityManager` (E) |
| 2 | Sauvegarde | **PROBLÈME (BLOQUANT)** : sélecteur ouvert après **6 min 56 s** ; fichier choisi (`Programme-Sport-2026-11-22 (1).psbackup`, nom proposé en double car l'ancien fichier vide n'a pas été supprimé) ; **0 octet**. Aucune authentification demandée. Le journal s'arrête sur `target proof=false authAttempted=false authenticating=false`. |
| 3 | Séance du jour après la sortie | **PROBLÈME** : « Commencer cette séance » ferme l'aperçu et ramène à Entraîner, **sans aucun message visible** ; la même séance « Prise de repères » est reproposée à l'identique. Au deuxième essai, même résultat. Refus `preview stale` (`heads={outdoor_activity_link=2, raw_activity=2}`). ([03](device-captures/verification-finale/03-seance-essai1.jpg)) |
| 4 | Santé, synchroniser | Pas d'aperçu à valider accessible. En-tête : « 37 à valider · Synchronisé · 21 nov. 17 h 05 ». Le bouton central affiche « 2 imports attendent ta vérification », mais il ouvre la fiche de la sortie de test d'1 min, pas les 37 éléments. |

## Lignes Backup
```
11-22 05:13:56.755 I/Backup  ( 6339): prepare export scope=BOTH activity=true
11-22 05:13:56.757 I/Backup  ( 6339): prepare: journal
11-22 05:14:00.025 I/Backup  ( 6339): prepare: health archive
11-22 05:16:21.992 I/Backup  ( 6339): prepare: bundle written, fingerprint
11-22 05:16:22.128 I/Backup  ( 6339): prepare: verification
11-22 05:20:41.881 I/Backup  ( 6339): prepare: ready
11-22 05:20:41.904 I/Backup  ( 6339): prepared step=EXPORT_READY
11-22 05:20:41.904 I/Backup  ( 6339): export picker requested step=EXPORT_READY sameOperation=true
11-22 05:20:41.926 I/Backup  ( 6339): picker launched
11-22 05:20:43.361 I/Backup  (17097): [GmsBackupAccountManager] Backup account not found in gmscore.
11-22 05:21:09.615 I/Backup  ( 6339): picker returned uri=true step=EXPORT_CHOOSING sameOperation=true
11-22 05:21:09.672 I/Backup  ( 6339): target proof=false authAttempted=false authenticating=false
```
Lecture :
- Préparation : 6 min 45 s (archive Santé 2 min 22 s, vérification 4 min 20 s).
- Le sélecteur rend bien une URI (`picker returned uri=true`).
- Puis `target proof=false authAttempted=false` : aucune preuve ni authentification n'est obtenue, et rien n'est écrit.
- Le fichier vide n'est pas supprimé : `Programme-Sport-2026-11-22.psbackup` (0 octet, 01:25) et `Programme-Sport-2026-11-22 (1).psbackup` (0 octet, 05:21) sont dans Téléchargements.

## Lignes SessionStart
```
11-22 05:26:55.063 W/SessionStart( 6339): preview stale: plan=true heads={outdoor_activity_link=2, raw_activity=2} day=2026-11-22/2026-11-22 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
11-22 05:27:23.545 W/SessionStart( 6339): preview stale: plan=true heads={outdoor_activity_link=2, raw_activity=2} day=2026-11-22/2026-11-22 zone=Europe/Paris/Europe/Paris catalogue=true epoch=0/0
```

## Lignes HealthBridge (lignes répétées dédoublonnées)
```
11-22 05:27:53.137 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:53.254 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:53.383 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:53.438 I/HealthBridge( 6339): distance parts=15 kept=1 rejected={autre application=14}
11-22 05:27:53.503 I/HealthBridge( 6339): distance parts=23 kept=1 rejected={autre application=22}
11-22 05:27:58.965 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:27:59.018 I/HealthBridge( 6339): distance parts=10 kept=1 rejected={autre application=9}
11-22 05:27:59.075 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:27:59.157 I/HealthBridge( 6339): distance parts=11 kept=1 rejected={autre application=10}
11-22 05:27:59.204 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.252 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.301 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.349 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:27:59.397 I/HealthBridge( 6339): distance parts=11 kept=1 rejected={autre application=10}
11-22 05:27:59.441 I/HealthBridge( 6339): distance parts=7 kept=1 rejected={autre application=6}
11-22 05:27:59.445 I/HealthBridge( 6339): distance parts=1 kept=1 rejected={}
11-22 05:27:59.448 I/HealthBridge( 6339): distance parts=1 kept=1 rejected={}
11-22 05:27:59.453 I/HealthBridge( 6339): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0 unmapped=0 invalid=0 waitingInPreview=15 pendingRecords=37 selected=6
11-22 05:27:59.453 I/HealthBridge( 6339): offered=0
11-22 05:27:59.563 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.608 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.653 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:27:59.702 I/HealthBridge( 6339): distance parts=15 kept=1 rejected={autre application=14}
11-22 05:27:59.753 I/HealthBridge( 6339): distance parts=23 kept=1 rejected={autre application=22}
11-22 05:27:59.798 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:27:59.849 I/HealthBridge( 6339): distance parts=10 kept=1 rejected={autre application=9}
11-22 05:27:59.897 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:27:59.977 I/HealthBridge( 6339): distance parts=11 kept=1 rejected={autre application=10}
11-22 05:28:00.040 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:28:00.088 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:28:00.132 I/HealthBridge( 6339): distance parts=8 kept=1 rejected={autre application=7}
11-22 05:28:00.173 I/HealthBridge( 6339): distance parts=7 kept=0 rejected={autre application=7}
11-22 05:28:00.216 I/HealthBridge( 6339): distance parts=11 kept=1 rejected={autre application=10}
11-22 05:28:00.257 I/HealthBridge( 6339): distance parts=7 kept=1 rejected={autre application=6}
11-22 05:28:00.263 I/HealthBridge( 6339): distance parts=1 kept=1 rejected={}
11-22 05:28:00.267 I/HealthBridge( 6339): distance parts=1 kept=1 rejected={}
11-22 05:28:00.276 I/HealthBridge( 6339): archive sessions=17 candidates=2 known=2 alreadyOffered=0 withoutDistance=11 additions=0 unmapped=0 invalid=0 waitingInPreview=15 pendingRecords=37 selected=6
11-22 05:28:00.277 I/HealthBridge( 6339): offered=0
```
Lecture : `waitingInPreview=15 pendingRecords=37 selected=6`. 15 séances et 37 mesures attendent dans un aperçu qui n'est présenté nulle part à l'écran. Les distances restent écartées comme venant d'une « autre application » (11 séances sans distance), et rien n'est proposé (`offered=0`).

## AndroidRuntime et ActivityManager (E)
```
11-22 05:12:26.799 D/AndroidRuntime( 6316): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:26.807 I/AndroidRuntime( 6316): Using default boot image
11-22 05:12:26.807 I/AndroidRuntime( 6316): Leaving lock profiling enabled
11-22 05:12:26.810 D/AndroidRuntime( 6316): addProductProperty not brand or 7
11-22 05:12:26.967 D/AndroidRuntime( 6316): Calling main entry com.android.commands.monkey.Monkey
11-22 05:12:27.057 I/AndroidRuntime( 6316): VM exiting with result code 0.
11-22 05:12:35.721 D/AndroidRuntime( 6501): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:35.726 I/AndroidRuntime( 6501): Using default boot image
11-22 05:12:35.726 I/AndroidRuntime( 6501): Leaving lock profiling enabled
11-22 05:12:35.726 D/AndroidRuntime( 6501): addProductProperty not brand or 7
11-22 05:12:35.851 D/AndroidRuntime( 6501): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:37.030 D/AndroidRuntime( 6501): Shutting down VM
11-22 05:12:43.711 D/AndroidRuntime( 6636): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:43.716 I/AndroidRuntime( 6636): Using default boot image
11-22 05:12:43.716 I/AndroidRuntime( 6636): Leaving lock profiling enabled
11-22 05:12:43.716 D/AndroidRuntime( 6636): addProductProperty not brand or 7
11-22 05:12:43.824 D/AndroidRuntime( 6636): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:44.972 D/AndroidRuntime( 6636): Shutting down VM
11-22 05:12:47.315 D/AndroidRuntime( 6681): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:47.319 I/AndroidRuntime( 6681): Using default boot image
11-22 05:12:47.319 I/AndroidRuntime( 6681): Leaving lock profiling enabled
11-22 05:12:47.320 D/AndroidRuntime( 6681): addProductProperty not brand or 7
11-22 05:12:47.448 D/AndroidRuntime( 6681): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:48.586 D/AndroidRuntime( 6681): Shutting down VM
11-22 05:12:50.909 D/AndroidRuntime( 6734): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:50.914 I/AndroidRuntime( 6734): Using default boot image
11-22 05:12:50.914 I/AndroidRuntime( 6734): Leaving lock profiling enabled
11-22 05:12:50.915 D/AndroidRuntime( 6734): addProductProperty not brand or 7
11-22 05:12:51.036 D/AndroidRuntime( 6734): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:52.143 D/AndroidRuntime( 6734): Shutting down VM
11-22 05:12:54.485 D/AndroidRuntime( 6782): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:54.490 I/AndroidRuntime( 6782): Using default boot image
11-22 05:12:54.490 I/AndroidRuntime( 6782): Leaving lock profiling enabled
11-22 05:12:54.490 D/AndroidRuntime( 6782): addProductProperty not brand or 7
11-22 05:12:54.607 D/AndroidRuntime( 6782): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:55.736 D/AndroidRuntime( 6782): Shutting down VM
11-22 05:12:58.089 D/AndroidRuntime( 6828): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:12:58.094 I/AndroidRuntime( 6828): Using default boot image
11-22 05:12:58.094 I/AndroidRuntime( 6828): Leaving lock profiling enabled
11-22 05:12:58.094 D/AndroidRuntime( 6828): addProductProperty not brand or 7
11-22 05:12:58.216 D/AndroidRuntime( 6828): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:12:59.365 D/AndroidRuntime( 6828): Shutting down VM
11-22 05:13:01.687 D/AndroidRuntime( 6867): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:01.694 I/AndroidRuntime( 6867): Using default boot image
11-22 05:13:01.694 I/AndroidRuntime( 6867): Leaving lock profiling enabled
11-22 05:13:01.695 D/AndroidRuntime( 6867): addProductProperty not brand or 7
11-22 05:13:01.815 D/AndroidRuntime( 6867): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:02.934 D/AndroidRuntime( 6867): Shutting down VM
11-22 05:13:05.273 D/AndroidRuntime( 6927): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:05.277 I/AndroidRuntime( 6927): Using default boot image
11-22 05:13:05.277 I/AndroidRuntime( 6927): Leaving lock profiling enabled
11-22 05:13:05.278 D/AndroidRuntime( 6927): addProductProperty not brand or 7
11-22 05:13:05.395 D/AndroidRuntime( 6927): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:06.497 D/AndroidRuntime( 6927): Shutting down VM
11-22 05:13:08.832 D/AndroidRuntime( 6974): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:08.836 I/AndroidRuntime( 6974): Using default boot image
11-22 05:13:08.836 I/AndroidRuntime( 6974): Leaving lock profiling enabled
11-22 05:13:08.837 D/AndroidRuntime( 6974): addProductProperty not brand or 7
11-22 05:13:08.954 D/AndroidRuntime( 6974): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:10.062 D/AndroidRuntime( 6974): Shutting down VM
11-22 05:13:12.391 D/AndroidRuntime( 7048): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:12.396 I/AndroidRuntime( 7048): Using default boot image
11-22 05:13:12.396 I/AndroidRuntime( 7048): Leaving lock profiling enabled
11-22 05:13:12.397 D/AndroidRuntime( 7048): addProductProperty not brand or 7
11-22 05:13:12.518 D/AndroidRuntime( 7048): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:13.634 D/AndroidRuntime( 7048): Shutting down VM
11-22 05:13:31.620 D/AndroidRuntime( 7135): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:31.625 I/AndroidRuntime( 7135): Using default boot image
11-22 05:13:31.625 I/AndroidRuntime( 7135): Leaving lock profiling enabled
11-22 05:13:31.626 D/AndroidRuntime( 7135): addProductProperty not brand or 7
11-22 05:13:31.737 D/AndroidRuntime( 7135): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:32.820 D/AndroidRuntime( 7135): Shutting down VM
11-22 05:13:37.032 D/AndroidRuntime( 7171): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:37.037 I/AndroidRuntime( 7171): Using default boot image
11-22 05:13:37.037 I/AndroidRuntime( 7171): Leaving lock profiling enabled
11-22 05:13:37.038 D/AndroidRuntime( 7171): addProductProperty not brand or 7
11-22 05:13:37.158 D/AndroidRuntime( 7171): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:38.248 D/AndroidRuntime( 7171): Shutting down VM
11-22 05:13:42.459 D/AndroidRuntime( 7211): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:42.464 I/AndroidRuntime( 7211): Using default boot image
11-22 05:13:42.464 I/AndroidRuntime( 7211): Leaving lock profiling enabled
11-22 05:13:42.465 D/AndroidRuntime( 7211): addProductProperty not brand or 7
11-22 05:13:42.585 D/AndroidRuntime( 7211): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:43.636 D/AndroidRuntime( 7211): Shutting down VM
11-22 05:13:47.404 D/AndroidRuntime( 7374): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:47.409 I/AndroidRuntime( 7374): Using default boot image
11-22 05:13:47.409 I/AndroidRuntime( 7374): Leaving lock profiling enabled
11-22 05:13:47.410 D/AndroidRuntime( 7374): addProductProperty not brand or 7
11-22 05:13:47.522 D/AndroidRuntime( 7374): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:48.573 D/AndroidRuntime( 7374): Shutting down VM
11-22 05:13:52.293 D/AndroidRuntime( 7442): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:52.299 I/AndroidRuntime( 7442): Using default boot image
11-22 05:13:52.299 I/AndroidRuntime( 7442): Leaving lock profiling enabled
11-22 05:13:52.300 D/AndroidRuntime( 7442): addProductProperty not brand or 7
11-22 05:13:52.417 D/AndroidRuntime( 7442): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:53.466 D/AndroidRuntime( 7442): Shutting down VM
11-22 05:13:54.553 D/AndroidRuntime( 7463): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:13:54.558 I/AndroidRuntime( 7463): Using default boot image
11-22 05:13:54.558 I/AndroidRuntime( 7463): Leaving lock profiling enabled
11-22 05:13:54.559 D/AndroidRuntime( 7463): addProductProperty not brand or 7
11-22 05:13:54.672 D/AndroidRuntime( 7463): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:13:55.723 D/AndroidRuntime( 7463): Shutting down VM
11-22 05:20:53.279 D/AndroidRuntime( 8400): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:20:53.286 I/AndroidRuntime( 8400): Using default boot image
11-22 05:20:53.286 I/AndroidRuntime( 8400): Leaving lock profiling enabled
11-22 05:20:53.288 D/AndroidRuntime( 8400): addProductProperty not brand or 7
11-22 05:20:53.471 D/AndroidRuntime( 8400): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:20:54.621 D/AndroidRuntime( 8400): Shutting down VM
11-22 05:21:07.152 D/AndroidRuntime( 8426): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:21:07.156 I/AndroidRuntime( 8426): Using default boot image
11-22 05:21:07.156 I/AndroidRuntime( 8426): Leaving lock profiling enabled
11-22 05:21:07.157 D/AndroidRuntime( 8426): addProductProperty not brand or 7
11-22 05:21:07.260 D/AndroidRuntime( 8426): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:21:08.366 D/AndroidRuntime( 8426): Shutting down VM
11-22 05:21:13.615 D/AndroidRuntime( 8538): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:21:13.619 I/AndroidRuntime( 8538): Using default boot image
11-22 05:21:13.619 I/AndroidRuntime( 8538): Leaving lock profiling enabled
11-22 05:21:13.620 D/AndroidRuntime( 8538): addProductProperty not brand or 7
11-22 05:21:13.744 D/AndroidRuntime( 8538): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:21:14.855 D/AndroidRuntime( 8538): Shutting down VM
11-22 05:26:16.984 D/AndroidRuntime( 8783): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:16.989 I/AndroidRuntime( 8783): Using default boot image
11-22 05:26:16.989 I/AndroidRuntime( 8783): Leaving lock profiling enabled
11-22 05:26:16.989 D/AndroidRuntime( 8783): addProductProperty not brand or 7
11-22 05:26:17.104 D/AndroidRuntime( 8783): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:26:18.205 D/AndroidRuntime( 8783): Shutting down VM
11-22 05:26:37.526 D/AndroidRuntime( 8917): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:37.530 I/AndroidRuntime( 8917): Using default boot image
11-22 05:26:37.530 I/AndroidRuntime( 8917): Leaving lock profiling enabled
11-22 05:26:37.530 D/AndroidRuntime( 8917): addProductProperty not brand or 7
11-22 05:26:37.630 D/AndroidRuntime( 8917): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:26:38.738 D/AndroidRuntime( 8917): Shutting down VM
11-22 05:26:41.519 D/AndroidRuntime( 9007): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:41.525 I/AndroidRuntime( 9007): Using default boot image
11-22 05:26:41.525 I/AndroidRuntime( 9007): Leaving lock profiling enabled
11-22 05:26:41.525 D/AndroidRuntime( 9007): addProductProperty not brand or 7
11-22 05:26:41.648 D/AndroidRuntime( 9007): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:26:42.746 D/AndroidRuntime( 9007): Shutting down VM
11-22 05:26:45.441 D/AndroidRuntime( 9054): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:45.446 I/AndroidRuntime( 9054): Using default boot image
11-22 05:26:45.446 I/AndroidRuntime( 9054): Leaving lock profiling enabled
11-22 05:26:45.447 D/AndroidRuntime( 9054): addProductProperty not brand or 7
11-22 05:26:45.565 D/AndroidRuntime( 9054): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:26:46.710 D/AndroidRuntime( 9054): Shutting down VM
11-22 05:26:52.679 D/AndroidRuntime( 9163): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:52.683 I/AndroidRuntime( 9163): Using default boot image
11-22 05:26:52.683 I/AndroidRuntime( 9163): Leaving lock profiling enabled
11-22 05:26:52.683 D/AndroidRuntime( 9163): addProductProperty not brand or 7
11-22 05:26:52.783 D/AndroidRuntime( 9163): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:26:53.880 D/AndroidRuntime( 9163): Shutting down VM
11-22 05:26:59.188 D/AndroidRuntime( 9215): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:26:59.193 I/AndroidRuntime( 9215): Using default boot image
11-22 05:26:59.193 I/AndroidRuntime( 9215): Leaving lock profiling enabled
11-22 05:26:59.194 D/AndroidRuntime( 9215): addProductProperty not brand or 7
11-22 05:26:59.309 D/AndroidRuntime( 9215): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:00.427 D/AndroidRuntime( 9215): Shutting down VM
11-22 05:27:01.985 D/AndroidRuntime( 9259): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:01.989 I/AndroidRuntime( 9259): Using default boot image
11-22 05:27:01.989 I/AndroidRuntime( 9259): Leaving lock profiling enabled
11-22 05:27:01.990 D/AndroidRuntime( 9259): addProductProperty not brand or 7
11-22 05:27:02.100 D/AndroidRuntime( 9259): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:03.203 D/AndroidRuntime( 9259): Shutting down VM
11-22 05:27:06.007 D/AndroidRuntime( 9321): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:06.011 I/AndroidRuntime( 9321): Using default boot image
11-22 05:27:06.011 I/AndroidRuntime( 9321): Leaving lock profiling enabled
11-22 05:27:06.011 D/AndroidRuntime( 9321): addProductProperty not brand or 7
11-22 05:27:06.111 D/AndroidRuntime( 9321): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:07.208 D/AndroidRuntime( 9321): Shutting down VM
11-22 05:27:09.969 D/AndroidRuntime( 9374): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:09.974 I/AndroidRuntime( 9374): Using default boot image
11-22 05:27:09.974 I/AndroidRuntime( 9374): Leaving lock profiling enabled
11-22 05:27:09.975 D/AndroidRuntime( 9374): addProductProperty not brand or 7
11-22 05:27:10.091 D/AndroidRuntime( 9374): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:11.206 D/AndroidRuntime( 9374): Shutting down VM
11-22 05:27:13.904 D/AndroidRuntime( 9422): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:13.909 I/AndroidRuntime( 9422): Using default boot image
11-22 05:27:13.909 I/AndroidRuntime( 9422): Leaving lock profiling enabled
11-22 05:27:13.910 D/AndroidRuntime( 9422): addProductProperty not brand or 7
11-22 05:27:14.031 D/AndroidRuntime( 9422): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:15.140 D/AndroidRuntime( 9422): Shutting down VM
11-22 05:27:21.147 D/AndroidRuntime( 9529): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:21.152 I/AndroidRuntime( 9529): Using default boot image
11-22 05:27:21.152 I/AndroidRuntime( 9529): Leaving lock profiling enabled
11-22 05:27:21.152 D/AndroidRuntime( 9529): addProductProperty not brand or 7
11-22 05:27:21.264 D/AndroidRuntime( 9529): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:22.354 D/AndroidRuntime( 9529): Shutting down VM
11-22 05:27:27.679 D/AndroidRuntime( 9582): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:27.684 I/AndroidRuntime( 9582): Using default boot image
11-22 05:27:27.684 I/AndroidRuntime( 9582): Leaving lock profiling enabled
11-22 05:27:27.685 D/AndroidRuntime( 9582): addProductProperty not brand or 7
11-22 05:27:27.807 D/AndroidRuntime( 9582): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:28.949 D/AndroidRuntime( 9582): Shutting down VM
11-22 05:27:46.801 D/AndroidRuntime( 9648): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:27:46.806 I/AndroidRuntime( 9648): Using default boot image
11-22 05:27:46.806 I/AndroidRuntime( 9648): Leaving lock profiling enabled
11-22 05:27:46.806 D/AndroidRuntime( 9648): addProductProperty not brand or 7
11-22 05:27:46.922 D/AndroidRuntime( 9648): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:27:47.996 D/AndroidRuntime( 9648): Shutting down VM
11-22 05:28:34.477 D/AndroidRuntime( 9765): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:28:34.483 I/AndroidRuntime( 9765): Using default boot image
11-22 05:28:34.483 I/AndroidRuntime( 9765): Leaving lock profiling enabled
11-22 05:28:34.483 D/AndroidRuntime( 9765): addProductProperty not brand or 7
11-22 05:28:34.600 D/AndroidRuntime( 9765): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:28:35.690 D/AndroidRuntime( 9765): Shutting down VM
11-22 05:28:49.162 D/AndroidRuntime( 9821): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:28:49.168 I/AndroidRuntime( 9821): Using default boot image
11-22 05:28:49.168 I/AndroidRuntime( 9821): Leaving lock profiling enabled
11-22 05:28:49.168 D/AndroidRuntime( 9821): addProductProperty not brand or 7
11-22 05:28:49.287 D/AndroidRuntime( 9821): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:28:50.355 D/AndroidRuntime( 9821): Shutting down VM
11-22 05:28:53.057 D/AndroidRuntime( 9869): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:28:53.062 I/AndroidRuntime( 9869): Using default boot image
11-22 05:28:53.062 I/AndroidRuntime( 9869): Leaving lock profiling enabled
11-22 05:28:53.063 D/AndroidRuntime( 9869): addProductProperty not brand or 7
11-22 05:28:53.178 D/AndroidRuntime( 9869): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:28:54.249 D/AndroidRuntime( 9869): Shutting down VM
11-22 05:28:56.893 D/AndroidRuntime( 9930): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 05:28:56.899 I/AndroidRuntime( 9930): Using default boot image
11-22 05:28:56.899 I/AndroidRuntime( 9930): Leaving lock profiling enabled
11-22 05:28:56.899 D/AndroidRuntime( 9930): addProductProperty not brand or 7
11-22 05:28:57.023 D/AndroidRuntime( 9930): Calling main entry com.android.commands.uiautomator.Launcher
11-22 05:28:58.114 D/AndroidRuntime( 9930): Shutting down VM
```

## État laissé
- Build `d7a60fbee`.
- 2 fichiers de sauvegarde vides dans Téléchargements.
- Sortie de test d'1 min (01:33) au journal.
- Marche du 21/11 au journal.

---

# Clôture : 22/11/2026, 11 h

Build `cb038d50c`. Aucun code modifié. Mot de passe de test : `Recette-S21-test`. Journal : [`logcat-cloture-finale.txt`](logcat-cloture-finale.txt).

## Synthèse

| # | Test | Résultat |
|---|---|---|
| 0 | Suppression des deux `.psbackup` de 0 octet | **Fait** (`Programme-Sport-2026-11-22.psbackup` et `… (1).psbackup`) |
| 1 | Sauvegarde | **PROBLÈME (BLOQUANT)** : sélecteur ouvert après 5 min 54 s ; le journal indique `authentication requested=true`, mais **aucune confirmation du téléphone (empreinte ou code) n'apparaît**. Aucune fenêtre biométrique n'est présente dans le système (`dumpsys window` ou `biometric` : rien d'actif) ; l'écran revient à « Sauvegarde et restauration ». **Taille finale : 0 octet** (`Programme-Sport-2026-11-22.psbackup`, 11:04). |
| 2 | Séance du jour, « Commencer cette séance » | **OK** : « Séance en cours » affiché, aucun refus au journal. Séance arrêtée aussitôt avec « Arrêter sans rien compter ». |
| 3a | Santé, « 37 à valider » | **OK** : l'écran de revue s'ouvre (« Tes données sont prêtes · Aperçu de l'import · 37 éléments lus · 22 déjà présents ou associés · 0 écartés ») avec chaque élément et « Importer cet élément ». Il n'y a pas de bouton « Valider » distinct : on y accède en touchant la carte d'en-tête. |
| 3b | Confirmation | **OK** : « Confirmer la vérification (15 changements choisis) », puis « Import confirmé : 15 éléments enregistrés ou associés ». |
| 3c | Le Fil, distances | **OK** : « Depuis le 19 septembre 2026 · 20 activités · 4 familles » ; semaine en cours **15,9 km**. Course 52 min · **10 km** ; Course 27 min · **5,5 km** ; Marche 50 min · **4,2 km** ; Marche 45 min · 5,1 km ; Vélo 30 min · 6 km et 4 km. Les courses du 2 et du 14 octobre apparaissent dans l'aperçu (sans distance : « Distance et effort inconnus »). Une marche de 45 min affiche 0,1 km, ce qui est douteux. |
| 3d | Fiche de la course du 18 nov. | **OK sur le contenu** : Durée 52 min · 3120 s ; **Distance 10 km · 10000 m** ; **Allure moyenne 5'12" /km** (identique à Samsung Health) ; provenance Health Connect · Samsung Health. Présentation en deux colonnes avec libellés, **pas de grille de cartes colorées**. Écran protégé à la capture. |
| 3e | Assistant « À quelle allure je cours un 10 km ? » | **Partiel** : la réponse affichée commence par « C'était ta seule sortie de 10 km récente, donc c'est le meilleur repère actuel. Si tu veux viser un 10 km plus rapide, dis-moi ton objectif de temps… ». **La phrase qui donne l'allure manque** (début de réponse absent de l'écran et de l'arbre d'accessibilité). Il prend toutefois en compte la sortie de 10 km. |

## Toutes les lignes Backup
```
11-22 10:59:00.558 I/Backup  (18472): prepare export scope=BOTH activity=true
11-22 10:59:00.561 I/Backup  (18472): prepare: journal
11-22 10:59:03.386 I/Backup  (18472): prepare: health archive
11-22 11:01:14.662 I/Backup  (18472): prepare: bundle written, fingerprint
11-22 11:01:14.788 I/Backup  (18472): prepare: verification
11-22 11:04:46.771 I/Backup  (18472): prepare: ready
11-22 11:04:46.793 I/Backup  (18472): prepared step=EXPORT_READY
11-22 11:04:46.793 I/Backup  (18472): export picker requested step=EXPORT_READY sameOperation=true
11-22 11:04:46.812 I/Backup  (18472): picker launched
11-22 11:04:56.959 I/Backup  (18472): picker returned uri=true step=EXPORT_CHOOSING sameOperation=true
11-22 11:04:57.027 I/Backup  (18472): target proof=false authAttempted=false authenticating=false
11-22 11:04:57.031 I/Backup  (18472): authentication requested=true
```
Lecture : après `authentication requested=true`, plus rien. L'invite d'authentification n'est pas affichée (ou est refusée silencieusement) et le fichier choisi reste vide. L'écriture n'a jamais lieu.

## SessionStart et AndroidRuntime
```
11-22 10:58:24.743 D/AndroidRuntime(18453): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:24.756 I/AndroidRuntime(18453): Using default boot image
11-22 10:58:24.756 I/AndroidRuntime(18453): Leaving lock profiling enabled
11-22 10:58:24.757 D/AndroidRuntime(18453): addProductProperty not brand or 7
11-22 10:58:24.951 D/AndroidRuntime(18453): Calling main entry com.android.commands.monkey.Monkey
11-22 10:58:25.022 I/AndroidRuntime(18453): VM exiting with result code 0.
11-22 10:58:34.613 D/AndroidRuntime(18608): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:34.618 I/AndroidRuntime(18608): Using default boot image
11-22 10:58:34.618 I/AndroidRuntime(18608): Leaving lock profiling enabled
11-22 10:58:34.621 D/AndroidRuntime(18608): addProductProperty not brand or 7
11-22 10:58:34.725 D/AndroidRuntime(18608): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:35.914 D/AndroidRuntime(18608): Shutting down VM
11-22 10:58:40.246 D/AndroidRuntime(18657): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:40.251 I/AndroidRuntime(18657): Using default boot image
11-22 10:58:40.251 I/AndroidRuntime(18657): Leaving lock profiling enabled
11-22 10:58:40.251 D/AndroidRuntime(18657): addProductProperty not brand or 7
11-22 10:58:40.359 D/AndroidRuntime(18657): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:41.512 D/AndroidRuntime(18657): Shutting down VM
11-22 10:58:45.811 D/AndroidRuntime(18699): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:45.816 I/AndroidRuntime(18699): Using default boot image
11-22 10:58:45.816 I/AndroidRuntime(18699): Leaving lock profiling enabled
11-22 10:58:45.817 D/AndroidRuntime(18699): addProductProperty not brand or 7
11-22 10:58:45.929 D/AndroidRuntime(18699): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:46.998 D/AndroidRuntime(18699): Shutting down VM
11-22 10:58:50.959 D/AndroidRuntime(18864): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:50.963 I/AndroidRuntime(18864): Using default boot image
11-22 10:58:50.963 I/AndroidRuntime(18864): Leaving lock profiling enabled
11-22 10:58:50.963 D/AndroidRuntime(18864): addProductProperty not brand or 7
11-22 10:58:51.076 D/AndroidRuntime(18864): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:52.142 D/AndroidRuntime(18864): Shutting down VM
11-22 10:58:55.983 D/AndroidRuntime(18931): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:55.987 I/AndroidRuntime(18931): Using default boot image
11-22 10:58:55.987 I/AndroidRuntime(18931): Leaving lock profiling enabled
11-22 10:58:55.987 D/AndroidRuntime(18931): addProductProperty not brand or 7
11-22 10:58:56.104 D/AndroidRuntime(18931): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:57.174 D/AndroidRuntime(18931): Shutting down VM
11-22 10:58:58.308 D/AndroidRuntime(18953): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 10:58:58.313 I/AndroidRuntime(18953): Using default boot image
11-22 10:58:58.313 I/AndroidRuntime(18953): Leaving lock profiling enabled
11-22 10:58:58.314 D/AndroidRuntime(18953): addProductProperty not brand or 7
11-22 10:58:58.436 D/AndroidRuntime(18953): Calling main entry com.android.commands.uiautomator.Launcher
11-22 10:58:59.489 D/AndroidRuntime(18953): Shutting down VM
11-22 11:04:54.520 D/AndroidRuntime(19350): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:04:54.525 I/AndroidRuntime(19350): Using default boot image
11-22 11:04:54.525 I/AndroidRuntime(19350): Leaving lock profiling enabled
11-22 11:04:54.525 D/AndroidRuntime(19350): addProductProperty not brand or 7
11-22 11:04:54.639 D/AndroidRuntime(19350): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:04:55.734 D/AndroidRuntime(19350): Shutting down VM
11-22 11:05:02.076 D/AndroidRuntime(19440): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:05:02.081 I/AndroidRuntime(19440): Using default boot image
11-22 11:05:02.081 I/AndroidRuntime(19440): Leaving lock profiling enabled
11-22 11:05:02.081 D/AndroidRuntime(19440): addProductProperty not brand or 7
11-22 11:05:02.194 D/AndroidRuntime(19440): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:05:03.298 D/AndroidRuntime(19440): Shutting down VM
11-22 11:06:07.070 D/AndroidRuntime(19774): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:07.073 I/AndroidRuntime(19774): Using default boot image
11-22 11:06:07.074 I/AndroidRuntime(19774): Leaving lock profiling enabled
11-22 11:06:07.074 D/AndroidRuntime(19774): addProductProperty not brand or 7
11-22 11:06:07.181 D/AndroidRuntime(19774): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:08.308 D/AndroidRuntime(19774): Shutting down VM
11-22 11:06:10.947 D/AndroidRuntime(19839): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:10.951 I/AndroidRuntime(19839): Using default boot image
11-22 11:06:10.951 I/AndroidRuntime(19839): Leaving lock profiling enabled
11-22 11:06:10.952 D/AndroidRuntime(19839): addProductProperty not brand or 7
11-22 11:06:11.055 D/AndroidRuntime(19839): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:12.183 D/AndroidRuntime(19839): Shutting down VM
11-22 11:06:14.873 D/AndroidRuntime(19888): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:14.877 I/AndroidRuntime(19888): Using default boot image
11-22 11:06:14.877 I/AndroidRuntime(19888): Leaving lock profiling enabled
11-22 11:06:14.878 D/AndroidRuntime(19888): addProductProperty not brand or 7
11-22 11:06:14.996 D/AndroidRuntime(19888): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:16.118 D/AndroidRuntime(19888): Shutting down VM
11-22 11:06:22.108 D/AndroidRuntime(19998): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:22.113 I/AndroidRuntime(19998): Using default boot image
11-22 11:06:22.113 I/AndroidRuntime(19998): Leaving lock profiling enabled
11-22 11:06:22.113 D/AndroidRuntime(19998): addProductProperty not brand or 7
11-22 11:06:22.221 D/AndroidRuntime(19998): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:23.316 D/AndroidRuntime(19998): Shutting down VM
11-22 11:06:28.997 D/AndroidRuntime(20055): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:29.002 I/AndroidRuntime(20055): Using default boot image
11-22 11:06:29.002 I/AndroidRuntime(20055): Leaving lock profiling enabled
11-22 11:06:29.002 D/AndroidRuntime(20055): addProductProperty not brand or 7
11-22 11:06:29.125 D/AndroidRuntime(20055): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:30.214 D/AndroidRuntime(20055): Shutting down VM
11-22 11:06:42.122 D/AndroidRuntime(20081): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:42.126 I/AndroidRuntime(20081): Using default boot image
11-22 11:06:42.126 I/AndroidRuntime(20081): Leaving lock profiling enabled
11-22 11:06:42.127 D/AndroidRuntime(20081): addProductProperty not brand or 7
11-22 11:06:42.250 D/AndroidRuntime(20081): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:43.312 D/AndroidRuntime(20081): Shutting down VM
11-22 11:06:48.080 D/AndroidRuntime(20112): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:48.084 I/AndroidRuntime(20112): Using default boot image
11-22 11:06:48.084 I/AndroidRuntime(20112): Leaving lock profiling enabled
11-22 11:06:48.084 D/AndroidRuntime(20112): addProductProperty not brand or 7
11-22 11:06:48.190 D/AndroidRuntime(20112): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:49.276 D/AndroidRuntime(20112): Shutting down VM
11-22 11:06:57.848 D/AndroidRuntime(20206): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:06:57.852 I/AndroidRuntime(20206): Using default boot image
11-22 11:06:57.852 I/AndroidRuntime(20206): Leaving lock profiling enabled
11-22 11:06:57.853 D/AndroidRuntime(20206): addProductProperty not brand or 7
11-22 11:06:57.965 D/AndroidRuntime(20206): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:06:59.057 D/AndroidRuntime(20206): Shutting down VM
11-22 11:07:05.959 D/AndroidRuntime(20258): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:07:05.964 I/AndroidRuntime(20258): Using default boot image
11-22 11:07:05.964 I/AndroidRuntime(20258): Leaving lock profiling enabled
11-22 11:07:05.965 D/AndroidRuntime(20258): addProductProperty not brand or 7
11-22 11:07:06.078 D/AndroidRuntime(20258): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:07:07.162 D/AndroidRuntime(20258): Shutting down VM
11-22 11:07:16.472 D/AndroidRuntime(20307): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:07:16.476 I/AndroidRuntime(20307): Using default boot image
11-22 11:07:16.476 I/AndroidRuntime(20307): Leaving lock profiling enabled
11-22 11:07:16.477 D/AndroidRuntime(20307): addProductProperty not brand or 7
11-22 11:07:16.594 D/AndroidRuntime(20307): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:07:17.699 D/AndroidRuntime(20307): Shutting down VM
11-22 11:08:04.271 D/AndroidRuntime(20402): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:04.276 I/AndroidRuntime(20402): Using default boot image
11-22 11:08:04.276 I/AndroidRuntime(20402): Leaving lock profiling enabled
11-22 11:08:04.277 D/AndroidRuntime(20402): addProductProperty not brand or 7
11-22 11:08:04.398 D/AndroidRuntime(20402): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:05.511 D/AndroidRuntime(20402): Shutting down VM
11-22 11:08:14.149 D/AndroidRuntime(20420): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:14.153 I/AndroidRuntime(20420): Using default boot image
11-22 11:08:14.153 I/AndroidRuntime(20420): Leaving lock profiling enabled
11-22 11:08:14.154 D/AndroidRuntime(20420): addProductProperty not brand or 7
11-22 11:08:14.274 D/AndroidRuntime(20420): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:15.361 D/AndroidRuntime(20420): Shutting down VM
11-22 11:08:18.074 D/AndroidRuntime(20456): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:18.087 I/AndroidRuntime(20456): Using default boot image
11-22 11:08:18.087 I/AndroidRuntime(20456): Leaving lock profiling enabled
11-22 11:08:18.088 D/AndroidRuntime(20456): addProductProperty not brand or 7
11-22 11:08:18.214 D/AndroidRuntime(20456): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:19.300 D/AndroidRuntime(20456): Shutting down VM
11-22 11:08:22.045 D/AndroidRuntime(20505): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:22.050 I/AndroidRuntime(20505): Using default boot image
11-22 11:08:22.050 I/AndroidRuntime(20505): Leaving lock profiling enabled
11-22 11:08:22.051 D/AndroidRuntime(20505): addProductProperty not brand or 7
11-22 11:08:22.172 D/AndroidRuntime(20505): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:23.262 D/AndroidRuntime(20505): Shutting down VM
11-22 11:08:25.926 D/AndroidRuntime(20553): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:25.937 I/AndroidRuntime(20553): Using default boot image
11-22 11:08:25.937 I/AndroidRuntime(20553): Leaving lock profiling enabled
11-22 11:08:25.938 D/AndroidRuntime(20553): addProductProperty not brand or 7
11-22 11:08:26.058 D/AndroidRuntime(20553): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:27.132 D/AndroidRuntime(20553): Shutting down VM
11-22 11:08:38.175 D/AndroidRuntime(20645): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:38.179 I/AndroidRuntime(20645): Using default boot image
11-22 11:08:38.179 I/AndroidRuntime(20645): Leaving lock profiling enabled
11-22 11:08:38.179 D/AndroidRuntime(20645): addProductProperty not brand or 7
11-22 11:08:38.283 D/AndroidRuntime(20645): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:39.364 D/AndroidRuntime(20645): Shutting down VM
11-22 11:08:45.049 D/AndroidRuntime(20705): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:45.055 I/AndroidRuntime(20705): Using default boot image
11-22 11:08:45.055 I/AndroidRuntime(20705): Leaving lock profiling enabled
11-22 11:08:45.055 D/AndroidRuntime(20705): addProductProperty not brand or 7
11-22 11:08:45.177 D/AndroidRuntime(20705): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:46.221 D/AndroidRuntime(20705): Shutting down VM
11-22 11:08:48.844 D/AndroidRuntime(20748): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:48.848 I/AndroidRuntime(20748): Using default boot image
11-22 11:08:48.848 I/AndroidRuntime(20748): Leaving lock profiling enabled
11-22 11:08:48.849 D/AndroidRuntime(20748): addProductProperty not brand or 7
11-22 11:08:48.957 D/AndroidRuntime(20748): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:50.006 D/AndroidRuntime(20748): Shutting down VM
11-22 11:08:52.662 D/AndroidRuntime(20800): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:52.666 I/AndroidRuntime(20800): Using default boot image
11-22 11:08:52.666 I/AndroidRuntime(20800): Leaving lock profiling enabled
11-22 11:08:52.667 D/AndroidRuntime(20800): addProductProperty not brand or 7
11-22 11:08:52.773 D/AndroidRuntime(20800): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:53.827 D/AndroidRuntime(20800): Shutting down VM
11-22 11:08:56.476 D/AndroidRuntime(20848): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:08:56.484 I/AndroidRuntime(20848): Using default boot image
11-22 11:08:56.484 I/AndroidRuntime(20848): Leaving lock profiling enabled
11-22 11:08:56.485 D/AndroidRuntime(20848): addProductProperty not brand or 7
11-22 11:08:56.603 D/AndroidRuntime(20848): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:08:57.650 D/AndroidRuntime(20848): Shutting down VM
11-22 11:09:09.426 D/AndroidRuntime(20895): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:09.431 I/AndroidRuntime(20895): Using default boot image
11-22 11:09:09.431 I/AndroidRuntime(20895): Leaving lock profiling enabled
11-22 11:09:09.432 D/AndroidRuntime(20895): addProductProperty not brand or 7
11-22 11:09:09.550 D/AndroidRuntime(20895): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:10.595 D/AndroidRuntime(20895): Shutting down VM
11-22 11:09:13.204 D/AndroidRuntime(20934): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:13.209 I/AndroidRuntime(20934): Using default boot image
11-22 11:09:13.209 I/AndroidRuntime(20934): Leaving lock profiling enabled
11-22 11:09:13.209 D/AndroidRuntime(20934): addProductProperty not brand or 7
11-22 11:09:13.335 D/AndroidRuntime(20934): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:14.425 D/AndroidRuntime(20934): Shutting down VM
11-22 11:09:17.141 D/AndroidRuntime(20974): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:17.146 I/AndroidRuntime(20974): Using default boot image
11-22 11:09:17.146 I/AndroidRuntime(20974): Leaving lock profiling enabled
11-22 11:09:17.147 D/AndroidRuntime(20974): addProductProperty not brand or 7
11-22 11:09:17.267 D/AndroidRuntime(20974): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:18.336 D/AndroidRuntime(20974): Shutting down VM
11-22 11:09:21.044 D/AndroidRuntime(21026): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:21.049 I/AndroidRuntime(21026): Using default boot image
11-22 11:09:21.049 I/AndroidRuntime(21026): Leaving lock profiling enabled
11-22 11:09:21.049 D/AndroidRuntime(21026): addProductProperty not brand or 7
11-22 11:09:21.165 D/AndroidRuntime(21026): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:22.226 D/AndroidRuntime(21026): Shutting down VM
11-22 11:09:24.883 D/AndroidRuntime(21074): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:24.889 I/AndroidRuntime(21074): Using default boot image
11-22 11:09:24.889 I/AndroidRuntime(21074): Leaving lock profiling enabled
11-22 11:09:24.889 D/AndroidRuntime(21074): addProductProperty not brand or 7
11-22 11:09:25.006 D/AndroidRuntime(21074): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:26.091 D/AndroidRuntime(21074): Shutting down VM
11-22 11:09:28.796 D/AndroidRuntime(21121): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:28.801 I/AndroidRuntime(21121): Using default boot image
11-22 11:09:28.801 I/AndroidRuntime(21121): Leaving lock profiling enabled
11-22 11:09:28.801 D/AndroidRuntime(21121): addProductProperty not brand or 7
11-22 11:09:28.918 D/AndroidRuntime(21121): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:29.986 D/AndroidRuntime(21121): Shutting down VM
11-22 11:09:32.664 D/AndroidRuntime(21167): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:32.669 I/AndroidRuntime(21167): Using default boot image
11-22 11:09:32.669 I/AndroidRuntime(21167): Leaving lock profiling enabled
11-22 11:09:32.669 D/AndroidRuntime(21167): addProductProperty not brand or 7
11-22 11:09:32.790 D/AndroidRuntime(21167): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:33.837 D/AndroidRuntime(21167): Shutting down VM
11-22 11:09:36.546 D/AndroidRuntime(21214): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:36.551 I/AndroidRuntime(21214): Using default boot image
11-22 11:09:36.551 I/AndroidRuntime(21214): Leaving lock profiling enabled
11-22 11:09:36.551 D/AndroidRuntime(21214): addProductProperty not brand or 7
11-22 11:09:36.669 D/AndroidRuntime(21214): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:37.745 D/AndroidRuntime(21214): Shutting down VM
11-22 11:09:40.398 D/AndroidRuntime(21260): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:40.403 I/AndroidRuntime(21260): Using default boot image
11-22 11:09:40.403 I/AndroidRuntime(21260): Leaving lock profiling enabled
11-22 11:09:40.403 D/AndroidRuntime(21260): addProductProperty not brand or 7
11-22 11:09:40.520 D/AndroidRuntime(21260): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:41.587 D/AndroidRuntime(21260): Shutting down VM
11-22 11:09:44.332 D/AndroidRuntime(21308): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:44.338 I/AndroidRuntime(21308): Using default boot image
11-22 11:09:44.338 I/AndroidRuntime(21308): Leaving lock profiling enabled
11-22 11:09:44.338 D/AndroidRuntime(21308): addProductProperty not brand or 7
11-22 11:09:44.458 D/AndroidRuntime(21308): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:45.510 D/AndroidRuntime(21308): Shutting down VM
11-22 11:09:48.185 D/AndroidRuntime(21357): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:48.190 I/AndroidRuntime(21357): Using default boot image
11-22 11:09:48.190 I/AndroidRuntime(21357): Leaving lock profiling enabled
11-22 11:09:48.190 D/AndroidRuntime(21357): addProductProperty not brand or 7
11-22 11:09:48.310 D/AndroidRuntime(21357): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:49.380 D/AndroidRuntime(21357): Shutting down VM
11-22 11:09:52.068 D/AndroidRuntime(21403): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:52.073 I/AndroidRuntime(21403): Using default boot image
11-22 11:09:52.073 I/AndroidRuntime(21403): Leaving lock profiling enabled
11-22 11:09:52.073 D/AndroidRuntime(21403): addProductProperty not brand or 7
11-22 11:09:52.190 D/AndroidRuntime(21403): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:53.283 D/AndroidRuntime(21403): Shutting down VM
11-22 11:09:56.018 D/AndroidRuntime(21449): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:56.024 I/AndroidRuntime(21449): Using default boot image
11-22 11:09:56.024 I/AndroidRuntime(21449): Leaving lock profiling enabled
11-22 11:09:56.024 D/AndroidRuntime(21449): addProductProperty not brand or 7
11-22 11:09:56.148 D/AndroidRuntime(21449): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:09:57.209 D/AndroidRuntime(21449): Shutting down VM
11-22 11:09:59.853 D/AndroidRuntime(21497): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:09:59.857 I/AndroidRuntime(21497): Using default boot image
11-22 11:09:59.858 I/AndroidRuntime(21497): Leaving lock profiling enabled
11-22 11:09:59.858 D/AndroidRuntime(21497): addProductProperty not brand or 7
11-22 11:09:59.976 D/AndroidRuntime(21497): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:01.034 D/AndroidRuntime(21497): Shutting down VM
11-22 11:10:03.680 D/AndroidRuntime(21543): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:03.685 I/AndroidRuntime(21543): Using default boot image
11-22 11:10:03.685 I/AndroidRuntime(21543): Leaving lock profiling enabled
11-22 11:10:03.685 D/AndroidRuntime(21543): addProductProperty not brand or 7
11-22 11:10:03.811 D/AndroidRuntime(21543): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:04.872 D/AndroidRuntime(21543): Shutting down VM
11-22 11:10:07.570 D/AndroidRuntime(21593): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:07.575 I/AndroidRuntime(21593): Using default boot image
11-22 11:10:07.575 I/AndroidRuntime(21593): Leaving lock profiling enabled
11-22 11:10:07.576 D/AndroidRuntime(21593): addProductProperty not brand or 7
11-22 11:10:07.696 D/AndroidRuntime(21593): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:08.772 D/AndroidRuntime(21593): Shutting down VM
11-22 11:10:11.532 D/AndroidRuntime(21639): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:11.537 I/AndroidRuntime(21639): Using default boot image
11-22 11:10:11.537 I/AndroidRuntime(21639): Leaving lock profiling enabled
11-22 11:10:11.537 D/AndroidRuntime(21639): addProductProperty not brand or 7
11-22 11:10:11.664 D/AndroidRuntime(21639): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:12.733 D/AndroidRuntime(21639): Shutting down VM
11-22 11:10:15.419 D/AndroidRuntime(21685): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:15.424 I/AndroidRuntime(21685): Using default boot image
11-22 11:10:15.424 I/AndroidRuntime(21685): Leaving lock profiling enabled
11-22 11:10:15.424 D/AndroidRuntime(21685): addProductProperty not brand or 7
11-22 11:10:15.544 D/AndroidRuntime(21685): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:16.610 D/AndroidRuntime(21685): Shutting down VM
11-22 11:10:19.288 D/AndroidRuntime(21731): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:19.293 I/AndroidRuntime(21731): Using default boot image
11-22 11:10:19.293 I/AndroidRuntime(21731): Leaving lock profiling enabled
11-22 11:10:19.294 D/AndroidRuntime(21731): addProductProperty not brand or 7
11-22 11:10:19.411 D/AndroidRuntime(21731): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:20.494 D/AndroidRuntime(21731): Shutting down VM
11-22 11:10:23.265 D/AndroidRuntime(21778): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:23.270 I/AndroidRuntime(21778): Using default boot image
11-22 11:10:23.270 I/AndroidRuntime(21778): Leaving lock profiling enabled
11-22 11:10:23.271 D/AndroidRuntime(21778): addProductProperty not brand or 7
11-22 11:10:23.391 D/AndroidRuntime(21778): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:24.434 D/AndroidRuntime(21778): Shutting down VM
11-22 11:10:27.115 D/AndroidRuntime(21828): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:27.120 I/AndroidRuntime(21828): Using default boot image
11-22 11:10:27.120 I/AndroidRuntime(21828): Leaving lock profiling enabled
11-22 11:10:27.121 D/AndroidRuntime(21828): addProductProperty not brand or 7
11-22 11:10:27.246 D/AndroidRuntime(21828): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:28.309 D/AndroidRuntime(21828): Shutting down VM
11-22 11:10:31.025 D/AndroidRuntime(21868): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:31.047 I/AndroidRuntime(21868): Using default boot image
11-22 11:10:31.047 I/AndroidRuntime(21868): Leaving lock profiling enabled
11-22 11:10:31.048 D/AndroidRuntime(21868): addProductProperty not brand or 7
11-22 11:10:31.167 D/AndroidRuntime(21868): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:32.238 D/AndroidRuntime(21868): Shutting down VM
11-22 11:10:34.872 D/AndroidRuntime(21915): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:34.876 I/AndroidRuntime(21915): Using default boot image
11-22 11:10:34.876 I/AndroidRuntime(21915): Leaving lock profiling enabled
11-22 11:10:34.877 D/AndroidRuntime(21915): addProductProperty not brand or 7
11-22 11:10:34.996 D/AndroidRuntime(21915): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:36.081 D/AndroidRuntime(21915): Shutting down VM
11-22 11:10:38.752 D/AndroidRuntime(21961): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:38.758 I/AndroidRuntime(21961): Using default boot image
11-22 11:10:38.758 I/AndroidRuntime(21961): Leaving lock profiling enabled
11-22 11:10:38.758 D/AndroidRuntime(21961): addProductProperty not brand or 7
11-22 11:10:38.873 D/AndroidRuntime(21961): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:39.937 D/AndroidRuntime(21961): Shutting down VM
11-22 11:10:42.759 D/AndroidRuntime(22011): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:42.765 I/AndroidRuntime(22011): Using default boot image
11-22 11:10:42.765 I/AndroidRuntime(22011): Leaving lock profiling enabled
11-22 11:10:42.766 D/AndroidRuntime(22011): addProductProperty not brand or 7
11-22 11:10:42.888 D/AndroidRuntime(22011): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:43.960 D/AndroidRuntime(22011): Shutting down VM
11-22 11:10:55.151 D/AndroidRuntime(22059): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:10:55.156 I/AndroidRuntime(22059): Using default boot image
11-22 11:10:55.156 I/AndroidRuntime(22059): Leaving lock profiling enabled
11-22 11:10:55.157 D/AndroidRuntime(22059): addProductProperty not brand or 7
11-22 11:10:55.277 D/AndroidRuntime(22059): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:10:56.363 D/AndroidRuntime(22059): Shutting down VM
11-22 11:11:01.688 D/AndroidRuntime(22112): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:01.692 I/AndroidRuntime(22112): Using default boot image
11-22 11:11:01.692 I/AndroidRuntime(22112): Leaving lock profiling enabled
11-22 11:11:01.693 D/AndroidRuntime(22112): addProductProperty not brand or 7
11-22 11:11:01.809 D/AndroidRuntime(22112): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:02.858 D/AndroidRuntime(22112): Shutting down VM
11-22 11:11:18.710 D/AndroidRuntime(22296): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:18.714 I/AndroidRuntime(22296): Using default boot image
11-22 11:11:18.714 I/AndroidRuntime(22296): Leaving lock profiling enabled
11-22 11:11:18.714 D/AndroidRuntime(22296): addProductProperty not brand or 7
11-22 11:11:18.818 D/AndroidRuntime(22296): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:19.872 D/AndroidRuntime(22296): Shutting down VM
11-22 11:11:22.496 D/AndroidRuntime(22345): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:22.500 I/AndroidRuntime(22345): Using default boot image
11-22 11:11:22.500 I/AndroidRuntime(22345): Leaving lock profiling enabled
11-22 11:11:22.501 D/AndroidRuntime(22345): addProductProperty not brand or 7
11-22 11:11:22.620 D/AndroidRuntime(22345): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:23.671 D/AndroidRuntime(22345): Shutting down VM
11-22 11:11:26.332 D/AndroidRuntime(22406): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:26.345 I/AndroidRuntime(22406): Using default boot image
11-22 11:11:26.345 I/AndroidRuntime(22406): Leaving lock profiling enabled
11-22 11:11:26.347 D/AndroidRuntime(22406): addProductProperty not brand or 7
11-22 11:11:26.480 D/AndroidRuntime(22406): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:27.530 D/AndroidRuntime(22406): Shutting down VM
11-22 11:11:30.183 D/AndroidRuntime(22464): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:30.189 I/AndroidRuntime(22464): Using default boot image
11-22 11:11:30.189 I/AndroidRuntime(22464): Leaving lock profiling enabled
11-22 11:11:30.189 D/AndroidRuntime(22464): addProductProperty not brand or 7
11-22 11:11:30.311 D/AndroidRuntime(22464): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:31.358 D/AndroidRuntime(22464): Shutting down VM
11-22 11:11:42.403 D/AndroidRuntime(22522): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:42.409 I/AndroidRuntime(22522): Using default boot image
11-22 11:11:42.409 I/AndroidRuntime(22522): Leaving lock profiling enabled
11-22 11:11:42.410 D/AndroidRuntime(22522): addProductProperty not brand or 7
11-22 11:11:42.529 D/AndroidRuntime(22522): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:43.574 D/AndroidRuntime(22522): Shutting down VM
11-22 11:11:49.067 D/AndroidRuntime(22601): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:49.072 I/AndroidRuntime(22601): Using default boot image
11-22 11:11:49.072 I/AndroidRuntime(22601): Leaving lock profiling enabled
11-22 11:11:49.072 D/AndroidRuntime(22601): addProductProperty not brand or 7
11-22 11:11:49.194 D/AndroidRuntime(22601): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:50.292 D/AndroidRuntime(22601): Shutting down VM
11-22 11:11:54.531 D/AndroidRuntime(22649): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:54.537 I/AndroidRuntime(22649): Using default boot image
11-22 11:11:54.537 I/AndroidRuntime(22649): Leaving lock profiling enabled
11-22 11:11:54.537 D/AndroidRuntime(22649): addProductProperty not brand or 7
11-22 11:11:54.655 D/AndroidRuntime(22649): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:55.754 D/AndroidRuntime(22649): Shutting down VM
11-22 11:11:56.921 D/AndroidRuntime(22666): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:11:56.926 I/AndroidRuntime(22666): Using default boot image
11-22 11:11:56.926 I/AndroidRuntime(22666): Leaving lock profiling enabled
11-22 11:11:56.926 D/AndroidRuntime(22666): addProductProperty not brand or 7
11-22 11:11:57.044 D/AndroidRuntime(22666): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:11:58.141 D/AndroidRuntime(22666): Shutting down VM
11-22 11:12:02.353 D/AndroidRuntime(22699): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:02.358 I/AndroidRuntime(22699): Using default boot image
11-22 11:12:02.358 I/AndroidRuntime(22699): Leaving lock profiling enabled
11-22 11:12:02.358 D/AndroidRuntime(22699): addProductProperty not brand or 7
11-22 11:12:02.477 D/AndroidRuntime(22699): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:03.561 D/AndroidRuntime(22699): Shutting down VM
11-22 11:12:06.368 D/AndroidRuntime(22736): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:06.373 I/AndroidRuntime(22736): Using default boot image
11-22 11:12:06.373 I/AndroidRuntime(22736): Leaving lock profiling enabled
11-22 11:12:06.373 D/AndroidRuntime(22736): addProductProperty not brand or 7
11-22 11:12:06.500 D/AndroidRuntime(22736): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:07.584 D/AndroidRuntime(22736): Shutting down VM
11-22 11:12:10.449 D/AndroidRuntime(22787): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:10.453 I/AndroidRuntime(22787): Using default boot image
11-22 11:12:10.453 I/AndroidRuntime(22787): Leaving lock profiling enabled
11-22 11:12:10.454 D/AndroidRuntime(22787): addProductProperty not brand or 7
11-22 11:12:10.570 D/AndroidRuntime(22787): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:11.708 D/AndroidRuntime(22787): Shutting down VM
11-22 11:12:14.543 D/AndroidRuntime(22835): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:14.548 I/AndroidRuntime(22835): Using default boot image
11-22 11:12:14.548 I/AndroidRuntime(22835): Leaving lock profiling enabled
11-22 11:12:14.549 D/AndroidRuntime(22835): addProductProperty not brand or 7
11-22 11:12:14.665 D/AndroidRuntime(22835): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:15.762 D/AndroidRuntime(22835): Shutting down VM
11-22 11:12:18.580 D/AndroidRuntime(22879): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:18.585 I/AndroidRuntime(22879): Using default boot image
11-22 11:12:18.585 I/AndroidRuntime(22879): Leaving lock profiling enabled
11-22 11:12:18.586 D/AndroidRuntime(22879): addProductProperty not brand or 7
11-22 11:12:18.715 D/AndroidRuntime(22879): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:19.839 D/AndroidRuntime(22879): Shutting down VM
11-22 11:12:22.655 D/AndroidRuntime(22935): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:22.660 I/AndroidRuntime(22935): Using default boot image
11-22 11:12:22.660 I/AndroidRuntime(22935): Leaving lock profiling enabled
11-22 11:12:22.661 D/AndroidRuntime(22935): addProductProperty not brand or 7
11-22 11:12:22.781 D/AndroidRuntime(22935): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:23.849 D/AndroidRuntime(22935): Shutting down VM
11-22 11:12:26.667 D/AndroidRuntime(22982): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:26.672 I/AndroidRuntime(22982): Using default boot image
11-22 11:12:26.672 I/AndroidRuntime(22982): Leaving lock profiling enabled
11-22 11:12:26.673 D/AndroidRuntime(22982): addProductProperty not brand or 7
11-22 11:12:26.798 D/AndroidRuntime(22982): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:27.897 D/AndroidRuntime(22982): Shutting down VM
11-22 11:12:30.734 D/AndroidRuntime(23041): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:30.739 I/AndroidRuntime(23041): Using default boot image
11-22 11:12:30.739 I/AndroidRuntime(23041): Leaving lock profiling enabled
11-22 11:12:30.740 D/AndroidRuntime(23041): addProductProperty not brand or 7
11-22 11:12:30.862 D/AndroidRuntime(23041): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:31.945 D/AndroidRuntime(23041): Shutting down VM
11-22 11:12:46.680 D/AndroidRuntime(23177): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:46.684 I/AndroidRuntime(23177): Using default boot image
11-22 11:12:46.685 I/AndroidRuntime(23177): Leaving lock profiling enabled
11-22 11:12:46.685 D/AndroidRuntime(23177): addProductProperty not brand or 7
11-22 11:12:46.785 D/AndroidRuntime(23177): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:47.902 D/AndroidRuntime(23177): Shutting down VM
11-22 11:12:50.725 D/AndroidRuntime(23241): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:50.730 I/AndroidRuntime(23241): Using default boot image
11-22 11:12:50.730 I/AndroidRuntime(23241): Leaving lock profiling enabled
11-22 11:12:50.731 D/AndroidRuntime(23241): addProductProperty not brand or 7
11-22 11:12:50.850 D/AndroidRuntime(23241): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:51.969 D/AndroidRuntime(23241): Shutting down VM
11-22 11:12:54.760 D/AndroidRuntime(23302): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:54.765 I/AndroidRuntime(23302): Using default boot image
11-22 11:12:54.765 I/AndroidRuntime(23302): Leaving lock profiling enabled
11-22 11:12:54.765 D/AndroidRuntime(23302): addProductProperty not brand or 7
11-22 11:12:54.887 D/AndroidRuntime(23302): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:12:56.012 D/AndroidRuntime(23302): Shutting down VM
11-22 11:12:58.871 D/AndroidRuntime(23349): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:12:58.876 I/AndroidRuntime(23349): Using default boot image
11-22 11:12:58.876 I/AndroidRuntime(23349): Leaving lock profiling enabled
11-22 11:12:58.876 D/AndroidRuntime(23349): addProductProperty not brand or 7
11-22 11:12:59.000 D/AndroidRuntime(23349): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:00.135 D/AndroidRuntime(23349): Shutting down VM
11-22 11:13:02.909 D/AndroidRuntime(23409): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:02.914 I/AndroidRuntime(23409): Using default boot image
11-22 11:13:02.914 I/AndroidRuntime(23409): Leaving lock profiling enabled
11-22 11:13:02.915 D/AndroidRuntime(23409): addProductProperty not brand or 7
11-22 11:13:03.034 D/AndroidRuntime(23409): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:04.161 D/AndroidRuntime(23409): Shutting down VM
11-22 11:13:08.898 D/AndroidRuntime(23461): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:08.903 I/AndroidRuntime(23461): Using default boot image
11-22 11:13:08.904 I/AndroidRuntime(23461): Leaving lock profiling enabled
11-22 11:13:08.904 D/AndroidRuntime(23461): addProductProperty not brand or 7
11-22 11:13:09.030 D/AndroidRuntime(23461): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:10.123 D/AndroidRuntime(23461): Shutting down VM
11-22 11:13:12.796 D/AndroidRuntime(23511): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:12.801 I/AndroidRuntime(23511): Using default boot image
11-22 11:13:12.801 I/AndroidRuntime(23511): Leaving lock profiling enabled
11-22 11:13:12.801 D/AndroidRuntime(23511): addProductProperty not brand or 7
11-22 11:13:12.919 D/AndroidRuntime(23511): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:13.993 D/AndroidRuntime(23511): Shutting down VM
11-22 11:13:16.701 D/AndroidRuntime(23559): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:16.707 I/AndroidRuntime(23559): Using default boot image
11-22 11:13:16.707 I/AndroidRuntime(23559): Leaving lock profiling enabled
11-22 11:13:16.707 D/AndroidRuntime(23559): addProductProperty not brand or 7
11-22 11:13:16.825 D/AndroidRuntime(23559): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:17.901 D/AndroidRuntime(23559): Shutting down VM
11-22 11:13:36.619 D/AndroidRuntime(23624): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:36.624 I/AndroidRuntime(23624): Using default boot image
11-22 11:13:36.624 I/AndroidRuntime(23624): Leaving lock profiling enabled
11-22 11:13:36.625 D/AndroidRuntime(23624): addProductProperty not brand or 7
11-22 11:13:36.744 D/AndroidRuntime(23624): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:37.816 D/AndroidRuntime(23624): Shutting down VM
11-22 11:13:43.320 D/AndroidRuntime(23674): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:43.324 I/AndroidRuntime(23674): Using default boot image
11-22 11:13:43.324 I/AndroidRuntime(23674): Leaving lock profiling enabled
11-22 11:13:43.325 D/AndroidRuntime(23674): addProductProperty not brand or 7
11-22 11:13:43.441 D/AndroidRuntime(23674): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:44.544 D/AndroidRuntime(23674): Shutting down VM
11-22 11:13:47.824 D/AndroidRuntime(23710): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:47.829 I/AndroidRuntime(23710): Using default boot image
11-22 11:13:47.829 I/AndroidRuntime(23710): Leaving lock profiling enabled
11-22 11:13:47.830 D/AndroidRuntime(23710): addProductProperty not brand or 7
11-22 11:13:47.943 D/AndroidRuntime(23710): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:49.048 D/AndroidRuntime(23710): Shutting down VM
11-22 11:13:52.164 D/AndroidRuntime(23762): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:52.170 I/AndroidRuntime(23762): Using default boot image
11-22 11:13:52.170 I/AndroidRuntime(23762): Leaving lock profiling enabled
11-22 11:13:52.170 D/AndroidRuntime(23762): addProductProperty not brand or 7
11-22 11:13:52.287 D/AndroidRuntime(23762): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:53.335 D/AndroidRuntime(23762): Shutting down VM
11-22 11:13:57.696 D/AndroidRuntime(23809): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:13:57.700 I/AndroidRuntime(23809): Using default boot image
11-22 11:13:57.700 I/AndroidRuntime(23809): Leaving lock profiling enabled
11-22 11:13:57.701 D/AndroidRuntime(23809): addProductProperty not brand or 7
11-22 11:13:57.824 D/AndroidRuntime(23809): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:13:58.915 D/AndroidRuntime(23809): Shutting down VM
11-22 11:14:03.021 D/AndroidRuntime(23831): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:14:03.027 I/AndroidRuntime(23831): Using default boot image
11-22 11:14:03.027 I/AndroidRuntime(23831): Leaving lock profiling enabled
11-22 11:14:03.027 D/AndroidRuntime(23831): addProductProperty not brand or 7
11-22 11:14:03.141 D/AndroidRuntime(23831): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:14:04.261 D/AndroidRuntime(23831): Shutting down VM
11-22 11:14:06.542 D/AndroidRuntime(23855): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:14:06.547 I/AndroidRuntime(23855): Using default boot image
11-22 11:14:06.547 I/AndroidRuntime(23855): Leaving lock profiling enabled
11-22 11:14:06.548 D/AndroidRuntime(23855): addProductProperty not brand or 7
11-22 11:14:06.668 D/AndroidRuntime(23855): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:14:07.799 D/AndroidRuntime(23855): Shutting down VM
11-22 11:14:15.392 D/AndroidRuntime(23871): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:14:15.397 I/AndroidRuntime(23871): Using default boot image
11-22 11:14:15.397 I/AndroidRuntime(23871): Leaving lock profiling enabled
11-22 11:14:15.397 D/AndroidRuntime(23871): addProductProperty not brand or 7
11-22 11:14:15.514 D/AndroidRuntime(23871): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:14:16.615 D/AndroidRuntime(23871): Shutting down VM
11-22 11:14:28.018 D/AndroidRuntime(23921): >>>>>> START com.android.internal.os.RuntimeInit uid 2000 <<<<<<
11-22 11:14:28.022 I/AndroidRuntime(23921): Using default boot image
11-22 11:14:28.023 I/AndroidRuntime(23921): Leaving lock profiling enabled
11-22 11:14:28.023 D/AndroidRuntime(23921): addProductProperty not brand or 7
11-22 11:14:28.127 D/AndroidRuntime(23921): Calling main entry com.android.commands.uiautomator.Launcher
11-22 11:14:29.248 D/AndroidRuntime(23921): Shutting down VM
```

## État laissé
- Build `cb038d50c`.
- 15 éléments Health Connect confirmés au journal (20 activités).
- Une sauvegarde vide de 0 octet (11:04) dans Téléchargements.
- Une séance du jour démarrée puis arrêtée sans série.
