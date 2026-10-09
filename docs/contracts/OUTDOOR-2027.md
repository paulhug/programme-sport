# Outdoor 2027 — le parcours comme objet lisible et manipulable

> Contrat Experience (Claude). Moteur : `experience-2027/…/experience/outdoor/OutdoorRoute.kt`
> (`OutdoorScenes`). Écran : `app-ui/…/OutdoorRoute2027.kt` (`OutdoorRoute2027`, `RouteProfile2027`),
> monté dans `RoutePlannerScreen` à la place de l'ancien panneau du parcours choisi et de la liste des
> tronçons. Carte native, gestes, GPS, hors ligne, import/export : plateforme Work, inchangés.
> Données d'entrée : kit Work non normatif `0292901` (32 capacités, limites, preuves).

## 1. Ce que voit la personne

- **L'objet** : type (course, marche, vélo) et forme (boucle, par étapes, aller-retour…), nom.
- **Faits vrais** : distance (avec l'écart à la distance demandée au-delà de 5 %) ; dénivelé positif
  calculé **sur le relief reçu** — « au moins 210 m · relief connu sur 77 % » quand des tronçons
  manquent, « estimé par la source » sans profil, « inconnu » sinon ; durée « estimée d'après
  l'allure » ou « non estimée » ; part de chemins connue ; distance parcourue deux fois.
- **États** : calcul en cours ; itinéraire à recalculer après modification ; `n/m` tronçons
  calculés, les manquants « restent des trous, jamais des lignes droites » ; tracé importé ;
  paquet hors ligne présent, **périmé** (couvre l'ancien tracé), en cours, interrompu, absent.
- **Suivi** : « Fait 2,1 km · reste 4,3 km · prochaine étape » **seulement** si la position est
  fiable ; sinon la raison (position refusée, approximative, précision insuffisante avec sa valeur,
  hors du tracé avec la distance, plusieurs passages possibles, position trop ancienne). Aucun
  recalcul automatique.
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
| **WC-OUTDOOR-C01** — modules V2 candidats | `map-v2`, `navigation-v2`, `route-safety-v2`, `route-export-v2` **restent candidats, non raccordés dans ce lot** : le suivi produit est un suivi de progression sur tracé, pas un guidage tour par tour ; la confiance par segment et le transfert vers une montre seront repris avec une conception dédiée. Aucune demande de raccord à Work. |
| **WC-OUTDOOR-C02** — signalements | Aucun signalement exposé dans ce lot ⇒ aucune persistance demandée. Fermé tant qu'aucune surface ne les montre. |
| **WC-OUTDOOR-C03** — alternatives et JSON | Décision Experience : au plus **12 alternatives** gardées par jeu de paramètres, les plus anciennes retirées **et dit** (« les 12 plus récentes sont gardées ») ; jamais de troncature silencieuse. Préparation JSON native et imbrication : performance, à Work. Relais CW-OUTDOOR-002. |

## 4. Preuves

- `OutdoorRouteTest` (5) : relief non relié et lacune, dénivelé « au moins » et couverture, inconnu
  ou estimé par la source, états périmé / partiel / hors ligne, suivi seulement fiable, curseur
  partagé carte ↔ profil.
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

- **Titre** : « Reste 5,1 km » si la position est fiable ; sinon la raison (hors du tracé à 340 m,
  précision insuffisante, position refusée…) et son détail. Une progression « fiable » avec une
  position refusée n'est jamais montrée.
- **Avancement** (barre, `ProgressBarRangeInfo`), **Fait**, **Prochaine étape** et sa distance —
  seulement si fiable.
- **Ce qui vient** : relief du prochain kilomètre (ou « d'ici l'arrivée »), lu **sur le relief reçu** :
  « +84 m », « au moins +40 m, relief connu sur 50 % de cette partie », « relief inconnu sur cette
  partie du tracé » dans une lacune. Rien n'est comblé, rien n'est relié d'un tronçon à l'autre.
- **Profil compact** avec un trait « vous » à la position sur l'axe (fraction de progression × longueur
  du profil) — un trait, jamais une altitude déduite du GPS ; le profil reste inspectable au toucher.
- **Ce qui change la confiance dehors** : itinéraire modifié depuis le calcul, tronçons non calculés,
  pas de carte hors ligne (ou périmée) : « sans réseau, le fond de carte peut manquer ».
- « Arrêter le suivi », « Voir le parcours », prudence d'accès.

Montage : **CW-OUTDOOR-003** (Work) — la page n'est pas raccordée par Claude, parce qu'elle déplace
la carte native dans une autre mise en page (cycle de vie de la vue, gestes, caméra : plateforme).
Preuves : `OutdoorOutingTest` (4), deux parcours de banc dans `OutdoorRoute2027JourneyTest`, rendus
clair/sombre relus (`t21-outing`).
