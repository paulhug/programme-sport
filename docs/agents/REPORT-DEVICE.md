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
