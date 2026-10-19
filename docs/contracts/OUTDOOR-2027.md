# Outdoor 2027 — le parcours comme objet lisible et manipulable

> Contrat Experience (Claude). Moteur : `experience-2027/…/experience/outdoor/OutdoorRoute.kt`
> (`OutdoorScenes`). Écran : `app-ui/…/OutdoorRoute2027.kt` (`OutdoorRoute2027`, `RouteProfile2027`),
> monté dans `RoutePlannerScreen` à la place de l'ancien panneau du parcours choisi et de la liste des
> tronçons. Carte native, gestes, GPS, hors ligne, import/export : plateforme Work, inchangés.
> Données d'entrée : kit Work non normatif `0292901` (32 capacités, limites, preuves).

## 1. Ce que voit la personne

- **L'objet** : type (course, marche, vélo) et forme (boucle, par étapes, aller-retour…), nom.
- **Faits vrais** (CV-OUTDOOR-6 : `RouteFigures`, d'après la lecture G49 `planReading`) : distance
  « 12,4 km », ou « ≈ 12,4 km » avec « une portion est tracée en ligne droite : la distance réelle peut
  être plus longue », et l'écart à la distance demandée au-delà de 5 % ; dénivelé positif calculé **sur
  le relief reçu** — « au moins 210 m · relief connu sur 77 % » quand des tronçons manquent ; la valeur
  de la source ne sert que sans profil (« 245 m · estimé par la source, sans profil détaillé »),
  « inconnu » sinon ; durée justifiée « ≈ 3 h 10 · marche : 4 km/h et 1 min par 10 m de montée, pauses
  non comprises », incertaine « ≈ 1 h 05 · d'après votre allure, sans la montée », non calculable
  « non estimée » et sa cause (§7) ; durées arrondies à 5 min, jamais en secondes ; sans lecture,
  aucune durée n'est dite justifiée. Part de chemins connue ; distance parcourue deux fois. Ne
  s'affichent jamais : « hystérésis », « corde », « levé », « bannit », « géométrie trop lâche ». La
  phrase de mode sous les puces est supprimée ; les notes « Durée indicative… » et « Repère… » passent
  au diagnostic (`OutdoorRouteScene.notesFr`).
- **États** : calcul en cours ; itinéraire à recalculer après modification ; `n/m` tronçons
  calculés, les manquants « restent des trous, jamais des lignes droites » ; tracé importé ;
  paquet hors ligne présent, **périmé** (couvre l'ancien tracé), en cours, interrompu, absent.
- **Suivi** (CV-OUTDOOR-4) : « Au km 2,1 du tracé · reste 4,3 km » et la prochaine étape **seulement**
  si la position est fiable ; reste inconnu : « Au km 2,1 du tracé · reste inconnu (tracé interrompu
  plus loin) », jamais zéro. Une position projetée sur le tracé n'est pas une distance faite : **« Fait »
  est réservé à une distance mesurée par un enregistrement.** Sinon la raison (position refusée,
  approximative, précision insuffisante avec sa valeur, hors du tracé avec la distance, plusieurs
  passages possibles, position trop ancienne). Aucun recalcul automatique. WC-OUTDOOR-POSITION-001
  (position ≠ distance enregistrée ; reste absent ≠ zéro) : correction Work adoptée, relais répondu.
- **Profil-instrument** : suites de relief jamais reliées d'un tronçon à l'autre, lacune grisée et
  dite (« Relief indisponible · tronçon 2 ») ; toucher, glisser, boutons visibles « Point précédent /
  suivant » et actions TalkBack ; lecture annoncée (« 1,5 km · 1306 m · tronçon 1 »). **Le curseur
  est partagé avec la carte** (`inspectedRoutePoint`) : toucher la carte place le curseur au point de
  profil le plus proche, et inversement. L'axe dit la même distance que le parcours.
- **Tronçon par tronçon** : chaque tronçon, son état ; « Voir » pour un tronçon calculé, « Revoir les
  étapes » pour un tronçon manquant.
- Détail du terrain et pentes (composants existants), prudence d'accès, enregistrer, exporter le
  tracé GPX, source et date du calcul, crédits OpenStreetMap.

## 2. Vérité

Aucune altitude interpolée entre tronçons ni synthétisée depuis le GPS ; un tronçon absent n'est
jamais joint ; un paquet hors ligne périmé ne couvre pas le tracé courant ; une progression
incertaine n'est pas affichée comme une progression. Le profil est calculé hors du fil principal
(un GPX importé peut compter 20 000 points) et dessiné décimé ; la lecture reste exacte.

## 3. Arbitrage du kit Outdoor (Work `0292901`)

| Relais | Arbitrage |
| --- | --- |
| **WC-OUTDOOR-C01** — modules V2 candidats | `map-v2`, `navigation-v2`, `route-export-v2` **restent candidats** : le suivi produit est un suivi de progression sur tracé, pas un guidage tour par tour. **`route-safety-v2` est raccordé depuis la recette 0.46** (§7) : sa présentation est conçue. |
| **WC-OUTDOOR-C02** — signalements | Aucun signalement exposé dans ce lot ⇒ aucune persistance demandée. Fermé tant qu'aucune surface ne les montre. |
| **WC-OUTDOOR-C03** — alternatives et JSON | Décision Experience : au plus **12 alternatives** gardées par jeu de paramètres, les plus anciennes retirées **et dit** (« les 12 plus récentes sont gardées ») ; jamais de troncature silencieuse. Préparation JSON native et imbrication : performance, à Work. Relais CW-OUTDOOR-002. |

## 4. Preuves

- `OutdoorRouteTest` (8) : relief non relié et lacune, dénivelé « au moins » et couverture, inconnu
  ou estimé par la source, états périmé / partiel / hors ligne, suivi seulement fiable, curseur
  partagé carte ↔ profil ; position sur le tracé jamais « Fait », reste inconnu jamais zéro ; faits
  selon leur nature d'après G49, sans mot de laboratoire ni seconde ; notes de durée au diagnostic.
- `RouteFiguresTest` (5) : chaque phrase de durée du moteur reconnue et sa cause, phrase inconnue
  citée sans cause devinée, mot de laboratoire jamais cité ; nature et cause de chaque durée (marche
  justifiée et sa base, course et vélo sans la montée, marche incertaine) ; sans lecture, aucune durée
  justifiée ; distance en ligne droite jamais mesurée.
- `OutdoorRoute2027JourneyTest` (4, banc desktop) : faits et manques, tronçons « Voir » / « Revoir
  les étapes », export, profil par boutons visibles et action TalkBack, toucher et glisser sur le
  profil, suivi approximatif sans progression. Rendus relus clair/sombre.
- **Non compilé ici** : le raccord dans `RoutePlanner.kt` (relu ligne à ligne) — CW-OUTDOOR-001.

## 5. Limites et suite

P46-01 (pincement), P46-02 (sensibilité du défilement) et P46-03 (édition des étapes) restent
**ouverts physiquement** (Galaxy) ; ce lot ne touche ni la carte native ni ses gestes. Suite : la page
« sortie » est conçue (§6) et attend son montage (CW-OUTDOOR-003) ; édition des étapes au même standard
que la séance vivante, confiance par segment (`route-safety-v2`) quand sa présentation sera conçue.

## 6. La sortie en cours (plein écran)

Pendant le suivi, l'écran devient une page « sortie » : la carte de la plateforme en haut (slot —
instance native, gestes et caméra inchangés), puis un panneau (`OutdoorOuting2027`, scène
`OutdoorOuting`) :

- **Titre** : « Reste 5,1 km » si la position est fiable ; reste inconnu : « Au km 2,1 du tracé · reste
  inconnu (tracé interrompu plus loin) » ; sinon la raison (hors du tracé à 340 m, précision
  insuffisante, position refusée…) et son détail. Une position « fiable » avec une position refusée
  n'est jamais montrée.
- **Position** (CV-OUTDOOR-4) : la barre (`ProgressBarRangeInfo`, TalkBack « Position dans le tracé,
  33 % »), **Repère** « km 2,1 du tracé », **Prochaine étape** et sa distance — seulement si fiable.
  Ni « Fait », ni « Avancement », ni « Position relative » : suivre le tracé ne mesure rien. Sans
  enregistrement : « Votre position sur le tracé. Cette sortie n'est pas enregistrée. » ; avec
  enregistrement, pas de phrase (CV-OUTDOOR-2).
- **Ce qui vient** : relief du prochain kilomètre (ou « d'ici l'arrivée »), lu **sur le relief reçu** :
  « +84 m », « au moins +40 m, relief connu sur 50 % de cette partie », « relief inconnu sur cette
  partie du tracé » dans une lacune. Rien n'est comblé, rien n'est relié d'un tronçon à l'autre.
- **Profil compact** avec un trait « vous » à la position sur l'axe (position dans le tracé × longueur
  du profil) — un trait, jamais une altitude déduite du GPS ; le profil reste inspectable au toucher.
- **Ce qui change la confiance dehors** : itinéraire modifié depuis le calcul, tronçons non calculés,
  pas de carte hors ligne (ou périmée) : « sans réseau, le fond de carte peut manquer ».
- « Arrêter le suivi », « Voir le parcours », prudence d'accès.

Montage : **CW-OUTDOOR-003** (Work) — la page n'est pas raccordée par Claude, parce qu'elle déplace
la carte native dans une autre mise en page (cycle de vie de la vue, gestes, caméra : plateforme).
Preuves : `OutdoorOutingTest` (6, dont le contre-exemple moteur de Work `040da2c3` — premier point au
milieu du tracé, rupture de géométrie — avec les mots décidés), deux parcours de banc dans
`OutdoorRoute2027JourneyTest`, rendus clair/sombre relus (`t21-outing`).

## 7. Carte au centre, relief, praticabilité, préparation (recette Galaxy 0.46, WC-G46-MAP-01)

État : **conçu et codé par Claude** (branche Claude), **intégration et validation à faire par Work**
(CW-OUTDOOR-004). Rien n'est validé sur Galaxy.

**Ordre de la page « Carte et parcours »** (décision Experience) : en-tête → **carte** (celle de
Work, inchangée : instance, gestes, caméra, consentement des fonds) → parcours proposés → **le parcours
choisi** (faits, états, relief et passages, praticabilité, « Avant de partir », tronçons, terrain,
export) → **Préparer un parcours** (étapes, départ, quelle sortie, terrain d'entraînement, calcul) →
mes parcours → hors ligne. Un parcours choisi, calculé ou rouvert ramène en haut, sur la carte ; une
recherche d'étape ou de départ ramène à « Préparer un parcours » ; poser un point sur la carte reste en
haut.

**Relief** (`OutdoorRelief`, sur les suites reçues du profil) : montées qui comptent (≥ 25 m et ≥ 3 %
de moyenne, hystérésis de 10 m, médiane glissante sur 3 points — un pic isolé ne fabrique ni montée ni
pente), descentes, pente la plus raide en montée et en descente (fenêtres ≥ 100 m, comme la confiance par
segment). Une montée ne traverse jamais une lacune ; un profil clairsemé (> 150 m entre deux points) le
dit. Sur l'écran : bandes des montées sur le profil, puces « Montée 1 · +161 m » qui **agrandissent la
portion** (et placent le curseur au sommet), pincer pour agrandir ou revenir, « Tout le parcours » ; en
portion agrandie, l'échelle verticale suit la portion visible.

**Praticabilité** (`OutdoorConfidence`, sur `route-safety-v2` avec le résumé de terrain déjà reçu
avec l'itinéraire) :
- **Ruban** sous l'axe du profil, sur la même échelle : vert « sans obstacle connu », **gris hachuré
  « inconnu »** (ni vert ni rouge), terre « difficile ou atypique », rouge « restreint ou interdit » ;
  légende des seuls tons présents ; la lecture du curseur ajoute le ton du point (« 1,4 km · 1811 m ·
  sans obstacle connu »).
- **Une phrase honnête** : « Aucun obstacle connu dans les données — ce n'est pas une garantie », « 1
  passage restreint… à regarder avant de partir », « Praticabilité surtout inconnue… », « Aucune donnée
  de voie pour ce tracé : on ne sait pas s'il est praticable » (GPX), « Données de voie non situées… :
  seules des proportions sont connues » (pas de ruban dans ce cas).
- **Répartition** : barre et longueurs exactes par ton.
- **Passages à regarder** (difficile, incompatible, restreint) : où (« km 4,1 → 4,5 · 379 m »),
  pourquoi (raisons de la source, attributs bruts relégués en preuve), quoi vérifier sur place (« renoncez
  au gué si l'eau est haute ou rapide »), d'après quoi ; **toucher un passage place le même point sur le
  profil et sur la carte** (curseur partagé ; sans profil, l'hôte situe la distance sur le tracé).
- **Ce que les données ne disent pas**, cumulé par longueur : difficulté de sentier non cotée, trafic et
  trottoir inconnus, ouverture d'un portail, aucune donnée de voie.
- Avertissement de la source (`DISCLAIMER_FR`) toujours visible.

Doctrine (WC-G46-MAP-01) : le mieux qu'on dise est « sans obstacle connu » — jamais « sûr ». **Un
sentier n'est jamais présumé sûr** : sa cotation absente est dite, une cotation T3+ rend « difficile »,
T5/T6 et via ferrata « incompatible ». **Une route n'est jamais présumée impraticable** : trafic et
trottoir inconnus sont dits, pas punis ; seules une voie rapide, une route principale sans trottoir,
une interdiction de la source changent le verdict. **Sans donnée, inconnu — pas dangereux.** Une pente
issue d'un modèle de relief rend au plus « difficile », est **située** (ses bornes découpent le segment,
voir ROUTE-SAFETY-V2 §3) et reste « à confirmer ».

Décisions inclinaison/relief : la carte reste à plat par défaut (orientation et retour au nord : Work) ;
**le relief se lit sur le profil**, seule surface où les nombres sont sourcés et exacts. Une inclinaison
3D n'est proposée que si le moteur natif dispose d'un vrai relief (MNT) pour la zone, comme geste
volontaire, sans nombre lu dessus. Hiérarchie du risque : restreint > incompatible > difficile >
inconnu > sans obstacle connu ; l'inconnu n'est jamais fondu dans le vert.

**Avant de partir** (`OutdoorPreparation`) : carte sans réseau (prête / à préparer / périmée →
« Préparer la carte » mène au panneau hors ligne), itinéraire à jour (si modifié ou interrompu),
passages (« Voir le premier »), relief (« Voir la plus raide »), **durée et lumière** (CV-OUTDOOR-5 :
coucher du soleil astronomique calculé sur le téléphone au point de départ ; la durée arrive avec sa
nature et sa cause ; « partez avant 16:16 pour finir de jour » **seulement sur une durée justifiée** ;
durée incertaine, attention : « Durée approximative (≈ 8 h, sans la montée) : impossible de dire à quelle
heure vous finirez. Coucher du soleil à 18:52. », jamais « partez avant » ; non estimée, selon la
cause : allure absente « renseignez votre allure » et « Renseigner l'allure », montée trop forte « la
montée compte trop pour une allure de plat. » et « Estimer en marche » (l'hôte passe en Marche et
recalcule), relief inconnu ou tracé discontinu « relief inconnu sur ce tracé. », sans action ; sortie
de nuit dite), **conditions du jour
toujours inconnues** (météo, neige, crue, travaux, fermetures : jamais consultées, jamais présumées
favorables), retour (arrivée loin du départ), prévenir un proche (export GPX). Chaque état est dit par
un signe **et** des mots (vérifié, à faire, attention, inconnu).

**Sortie en cours** : le profil compact porte le ruban ; depuis une position fiable seulement,
« Dans 380 m — Gué : impraticable en crue. » / « Passage en cours jusqu'à km 1,3 — … ».

**Preuves (banc, JVM de développement — pas Android, pas Galaxy)** : `OutdoorConfidenceTest` (6 :
sentier jamais « sûr », route jamais impraticable, passages où/pourquoi/vérifier/preuve, ruban continu,
sans donnée = inconnu, données non placées = proportions sans ruban, passage dehors), `OutdoorReliefTest`
(3), `OutdoorPreparationTest` (5, dont coucher du soleil à ±4 min et jour polaire ; jamais « partez
avant » hors durée justifiée ou mesurée, chaque cause de durée absente et son action), route-safety
`aSteepPitchIsLocatedNotSpreadOverTheWholeRoute` ; `OutdoorRoute2027JourneyTest` (7, banc desktop :
passage → même point, montée → portion agrandie puis « Tout le parcours », actions « Avant de
partir »). Rendus clair/sombre relus (`OutdoorRender`). **Non compilé ici** : `RoutePlanner.kt`
(réordonné et raccordé, relu ligne à ligne, équilibre syntaxique vérifié).

Limites : signalements de la personne non exposés (WC-OUTDOOR-C02 reste fermé) ; topologie OSM
candidate de Work (`OsmTopologyEvidence`) non branchée : elle entrera par `OutdoorConfidence.scene(extra
= …)` si Work l'adapte (CW-OUTDOOR-004) ; aucune météo ; le ruban n'est pas dessiné sur la carte native
(décision : la carte garde le tracé ; le point touché y est montré).

