# P10 — Chapitres, Galerie et Coup d'œil (27 octobre 2026)

Branche `claude/ux-entrainement-20261026`, PR brouillon paulhug/programme-sport#165. HEAD de départ vérifié : `0a3e6ee1`.

P10 donne une profondeur nouvelle à l'histoire sportive personnelle :
- faire apparaître les périodes significatives ;
- retrouver les accomplissements réels ;
- revenir sur ses souvenirs ;
- prolonger l'expérience hors de l'écran principal.

Tout est composé depuis le journal réel ; rien n'est extrapolé pour remplir une page.

## 1. Où

**Jour → « Chapitres »**, troisième sous-onglet après Aujourd'hui et Le Fil. Une rangée de puces mène à trois vues :
- **Chapitres** ;
- **Galerie** ;
- **Coup d'œil**.

La vue et le chapitre ouvert survivent à l'ouverture d'un bilan, d'une activité ou d'un test. Ils survivent aussi au retour Android : le retour referme d'abord le chapitre, puis quitte l'onglet.

## 2. Les Chapitres (fonctionnel, données réelles)

### Le livre
- **« Ton histoire, depuis le … » :** la date de la première activité enregistrée.
- **« Ce jour-là » :** les souvenirs du même jour, il y a un mois (date exacte), puis il y a un an, deux ans… Pour les années, une tolérance de trois jours s'applique et elle est **dite** (« à 2 jours près »). Il y a au plus un souvenir par écart, et aucun s'il n'y a rien ce jour-là.
- **Une couverture par année**, avec :
  - le millésime en grand ;
  - les chiffres : activités, jours actifs, distance, effort connu, et le nombre d'activités **sans durée connue** quand il y en a ;
  - le **relief des mois** : une colonne par mois du journal, de hauteur égale au nombre d'activités ; un mois vide reste un trait pointillé, et un mois marqué par une période significative est doré ;
  - le récit, puis les trois moments les plus rares.
- **Toucher un mois** ouvre son chapitre ; « Lire l'année » ouvre le chapitre de l'année.

### Un chapitre
- **La couverture :**
  - la période significative qui le marque (Régularité, Reprise, Le début, Pause), sinon « Chapitre » ; aucun titre n'est inventé ;
  - le titre (« Septembre 2026 ») ;
  - le récit en une phrase, composée seulement de nombres du chapitre et de moments réels ;
  - la comparaison au mois d'avant (« 2 activités de plus qu'en août »).
- **Les chiffres, et le relief des semaines ISO** (une barre par semaine, aucun lissage) ; puis la répartition par famille.
- **« Ce qui s'est passé » :** chaque moment est daté, sourcé et touchable, et mène à son objet :
  - une charge ouvre le bilan de la séance ;
  - une sortie ouvre l'activité ;
  - un test ouvre les tests ;
  - un objectif ouvre la feuille de route.

  Les premières fois tiennent sur une ligne.
- **Les périodes du chapitre.**
- **« Le corps de ce chapitre · estimation » :** la figure hachurée et les trois régions les plus sollicitées, avec leur unité (« séries pondérées »). C'est une estimation, ni une fatigue, ni une récupération.
- **Les signatures des séances closes,** qui ouvrent leur bilan, et « Toute la galerie ».
- **« Voir dans le Fil »** ouvre le Fil à la date du chapitre ; **« Montrer ce chapitre »**, voir §5.

### Ce qui compte comme moment

| Moment | Règle | Source dite |
| --- | --- | --- |
| Le début | La première activité observée du journal | Journal |
| Première fois | La première série enregistrée d'un exercice | Journal de séance |
| Charge record | Par exercice et par mois : la série la plus lourde **déclarée**, si elle dépasse toutes les séries antérieures du même exercice. Il en faut au moins une : une première série n'est pas un record | Journal de séance · charge déclarée |
| Plus longue sortie | Par famille (course, marche, vélo, nage) : une distance enregistrée supérieure à toutes les précédentes | Distance enregistrée |
| Test record | Un résultat au **protocole respecté**, meilleur que tous les précédents du même protocole (selon le sens du test). Un test hors protocole ne compte pas | Test enregistré |
| Objectif atteint | Un objectif au statut « atteint », daté du **changement de statut** (et dit comme tel) | Objectif |
| Reprise | La première activité après une pause | Journal |

### Les périodes significatives : des faits de calendrier
- **Régularité :** au moins 4 semaines d'affilée à 2 activités ou plus.
- **Pause :** au moins 21 jours sans activité, entre deux activités. Une pause en cours n'est pas annoncée, et l'écran dit « Le journal ne dit pas pourquoi ».

## 3. La Galerie des signatures

Elle forme le mur de toutes les œuvres génératives des séances guidées closes, groupées par mois, de la plus récente à la plus ancienne.

- **Les œuvres :** ce sont les mêmes rayons, perles et fils que dans le bilan. `SignatureArt` a été extrait de la signature du bilan ; ses traits suivent sa taille, pour que la vignette garde les proportions de l'original.
- **Le filtre « Avec un record » :** il ne garde que les séances qui portent une charge record, marquées d'un point doré.
- **Toucher** une vignette ouvre le bilan, et la fermeture ramène à la galerie. **Appui long** : « Demander » (P1).
- **Pour TalkBack,** chaque vignette dit sa séance, sa date, ses séries et son record.
- **Vide :** « chaque bilan ajoute ici sa signature ».

## 4. Le Coup d'œil (expérience livrée, rendu Android à intégrer)

**Ce que l'écran d'accueil montrera hors de l'application.** L'aperçu est **exact** et calculé maintenant depuis le journal par `Glance.snapshot`, la source unique du futur widget. Il existe en deux tailles :
- **Petit (carré) :** le corps des 7 derniers jours et le nombre d'activités de la semaine en grand.
- **Large :**
  - la séance en cours, avec l'exercice courant et l'avancement (« 3 séries sur 9 » et une barre) ;
  - sinon, la prochaine intention du planning réel (prévu ou proposé) et sa date ;
  - sinon, « Aucune séance au planning » ;
  - puis la semaine et la page du mois.

  Le corps est noté « 7 j · estimé ».
- **Notification de séance en cours** (si une séance est ouverte) : l'avancement, rien d'autre.
- **Confidentialité :** un écran d'accueil est visible de tous. **Aucune douleur, aucune mesure de santé, aucune note** n'y figure, et l'écran le dit.

Le widget Android (deux tailles) et la notification de séance sont raccordés (C-15, C-16, §8). L'écran propose « Ajouter le petit / le grand » quand le lanceur permet l'épinglage, sinon il dit le geste du téléphone.

## 5. Montrer un chapitre

« Montrer ce chapitre » ouvre d'abord **« Ce qui sera montré »** : le texte exact qui partira.

- **Ce qui part :** le titre, le récit **recomposé sans le corps**, au plus quatre moments (sans les premières fois) et « Composé par Programme Sport depuis mon journal. ».
- **Ce qui reste privé, et c'est dit :** le corps estimé, les douleurs, la santé et les notes.
- **Le bouton :** « Partager le texte » ouvre le partage du téléphone (`ACTION_SEND` en texte, sans permission ni fichier). Rien ne part sans le choix de la personne dans ce partage.

**Défaut trouvé par le parcours de test et corrigé :** la première version reprenait le récit de l'écran, qui contenait « jambe en tête de la sollicitation estimée ». Le partage recompose désormais son récit sans le corps, et c'est testé (modèle et parcours).

« Partager l'image » envoie la carte 4:5 rendue depuis ce même texte (C-17, §8) ; l'aperçu est ce bitmap exact.

## 6. Tests et captures

| Suite | Résultat | Ce qu'elle prouve |
| --- | --- | --- |
| `ChaptersTest` (pur) | 7/7 | Journal vide sans chapitre ; mois et années comptés depuis le journal (durées inconnues restées inconnues) ; records qui battent seulement l'antérieur, test hors protocole ignoré, objectif daté du changement de statut ; régularité, pause et reprise ; souvenirs avec leur tolérance dite ; coup d'œil (séance en cours ou prochaine intention, jamais de santé) ; partage sans corps |
| `ChaptersJourneyTest` (application réelle) | 5/5 | Deux ans de journal en clair, sombre et 200 % : le livre ; le mois ; un record qui ouvre son bilan et y ramène ; le partage (aucune douleur ni sollicitation, sélecteur Android ouvert) ; l'année ; la galerie (filtre records, une vignette qui ouvre son bilan et y ramène) ; le coup d'œil. Journal vide ; mouvement réduit |
| Suite complète | experience-2027 428/428 ; app-ui 1798/1812 | Sur les 14 échecs d'app-ui, 12 échouent à l'identique sur `0a3e6ee1`, avant P10 : pédagogie et illustrations, fiche exercice, Multisport49, phrase du jour, Outdoor, archivage santé. Les 2 autres (PhantomSession, HealthCorrection) passent seuls sur la tête P10 ; ils n'ont échoué que sous la charge de la suite complète (échéance d'affichage, handler hors du fil principal). Ce sont des tests sensibles au minutage, pas une régression de P10 |
| Non-régression | IntelligenceJourney 8/8, LifeThreadJourney 5/5, TrainingTourCapture 6/6, NavigationRoutes 19/19, UiJourney 36/36, DigitalBodyJourney 5/5, TodayFunctionalConvergence 3/3 | La signature du bilan extraite et les onglets de Jour ne cassent rien |

**Captures** (Robolectric, 360 dp, clair, sombre, 200 %) : `docs/contracts/previews/ux-refonte-totale-20261026/10-chapitres-galerie-coup-d-oeil-{clair,sombre,grand}.png`.

Les données des captures sont une **fixture de test** chargée dans le vrai journal, puis lue par les vrais moteurs. Les charges y sont arbitraires : un exercice au poids du corps peut y porter des kilos.

Constats corrigés grâce aux captures :
- les initiales des mois sont seules à 200 % (le nom entier reste dans la description TalkBack) ;
- le petit widget n'est plus tronqué en grand texte ;
- la figure du coup d'œil est calculée une fois pour les deux tailles ;
- l'unité « séries pondérées » est affichée sous les régions.

## 7. Contrats pour Codex (relais CW-UX27-008)

Ce sont des demandes de capacité, pas des décisions produit. Aucune ne demande de permission sensible.

- **C-15, widget d'écran d'accueil :**
  - un `AppWidgetProvider` (RemoteViews, ou Glance si Work l'admet) en deux tailles, rendu depuis `Glance.snapshot(world, live)` seulement ;
  - mise à jour au changement du journal, au début et à la fin d'une séance, et au moins toutes les 30 minutes sans réveil forcé ;
  - un toucher ouvre Jour, ou la séance en cours ;
  - jamais de donnée de santé, de douleur ni de note ; sur un appareil verrouillé, le même contenu ;
  - la figure est rendue en bitmap à partir de `compileHolo`.
- **C-16, notification de séance en cours :** l'avancement de `GlanceLive` (exercice courant, « N séries sur M », barre), sur le canal de la séance existant si Work en a un. Elle doit être sans son et se retirer à la clôture.
- **C-17, partage en image :** une carte du chapitre rendue hors écran (même contenu que `Chapters.shareFr`) et partagée par `FileProvider`, avec un fichier temporaire effacé après le partage. Elle n'est jamais enregistrée dans la galerie du téléphone sans le choix de la personne.
- **C-18, lectures longues et mesures S21+ :**
  - `Chapters.book` sur 5 ans, hors du fil principal : cible < 250 ms ;
  - galerie de 300 signatures : défilement à 60 images/s ;
  - si nécessaire, un cache des rapports de séance invalidé par révision du journal.
- **C-19, sorties dans les chapitres :** quand Atlas (C-12) sera branché, la plus longue sortie pourra porter sa trace. Rien n'est demandé tant que la trace n'est pas qualifiée.

## 8. Réalisation Android de C-15, C-16 et C-17 (Copilot, 27/10/2026)

Base : convergence #209 `3de7db8b`. Rien n'est recalculé : le widget et la notification lisent `Glance.snapshot` / `Glance.live`, le partage lit `Chapters.shareFr`.

- **C-15 — widget.** `GlanceSmallWidget` (2×2 : activités de la semaine, figure 7 j) et `GlanceWideWidget` (4×2 : séance en cours et barre, sinon prochaine intention réelle, semaine, chapitre), `RemoteViews` dans les couleurs et polices de la bible. Le monde lu par le widget est construit **sans douleurs ni observations Santé**, avec la même lecture du planning que l'écran (`plannedFuture`). Mise à jour : à chaque changement du journal tant qu'un widget est posé (début de séance, série, clôture), et une alarme `RTC` inexacte toutes les 30 min (`updatePeriodMillis=0`) ; le téléphone n'est jamais réveillé pour le widget. Toucher : la séance en cours, sinon Jour au présent. Verrou de l'application actif : une invitation neutre, aucune donnée. À 200 % : le chapitre et la légende de la figure s'effacent, la séance et la semaine restent.
- **C-16 — notification.** Le service et le canal existants (`ActiveSessionService`, sans son) ajoutent l'exercice courant, « N séries sur M » et la barre. Ils sont rafraîchis à chaque état durable publié et retirés à la clôture. Le nom de plan (saisi par la personne) n'y figure pas ; l'exercice n'est nommé que s'il vient du catalogue, et pas du tout sous verrou d'application. L'écran verrouillé garde la version publique « Séance en cours ».
- **C-17 — image.** Bitmap 1080 × 1350 rendu hors écran depuis `Chapters.shareFr` exact (taille de texte ajustée pour que tout tienne, thème et taille de texte du téléphone sans effet). L'aperçu de « Ce qui sera montré » est ce bitmap ; TalkBack en lit le texte. Partage par `FileProvider` (sous-dossier `cache/partage-chapitres` seul exposé, nom aléatoire, lecture temporaire accordée au seul URI). Sélecteur annulé : fichier effacé et autorisation révoquée ; cible choisie : effacé après 10 min, au partage suivant ou au redémarrage. Jamais dans la galerie. Le partage texte est conservé.

Écart pour Claude : la carte de partage ne montre plus la rangée de signatures de séance, absente du texte partageable ; elle reprend le dégradé et l'encre de l'univers Jour.

