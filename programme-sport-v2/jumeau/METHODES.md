# Méthodes du jumeau physiologique — `physiology-v2`

*Chaque méthode est sourcée, avec ses paramètres et ses limites connues. Les règles
marquées « règle du prototype » sont des choix prudents qui encadrent l'application des
méthodes sourcées ; elles ne sont jamais présentées comme des publications.*

## 1. Charge interne d'une séance — sRPE

**Formule.** `charge (UA) = durée de la séance (minutes) × effort ressenti (RPE 0–10)`.

- Durée retenue : la durée d'effort mesurée si la source l'atteste (`activeDuration`),
  sinon la durée déclarée de la séance. Si aucune des deux n'existe : charge inconnue.
- Effort ressenti : le RPE déclaré pour la séance (échelle 0–10 de l'application).
  Si absent : charge inconnue. Jamais estimé depuis les RPE de séries.

**Source.** Foster, C., et al. (2001). « A new approach to monitoring exercise
training ». *Journal of Strength and Conditioning Research*, 15(1), 109–115. La méthode
sRPE (durée × RPE) y est proposée comme mesure de charge interne ; elle est corrélée aux
méthodes objectives (fréquence cardiaque, VO₂) quand celles-ci sont disponibles.

**Limites connues.**
- Subjective : le RPE varie avec l'humeur, la familiarité avec l'échelle. Foster
  recommande un relevé ~30 minutes après la séance.
- La validité suppose un RPE cohérent dans le temps pour une même personne.
- Une séance sans RPE n'est jamais estimée : sa charge est inconnue, et l'incertitude
  de la journée le mentionne.

**Méthode écartée : TRIMP (Banister).** Le TRIMP
(`durée × ΔFC × 0,64·e^(1,92·ΔFC)`, pondéré par le sexe) exige la fréquence cardiaque
moyenne de la séance, la FC max et la FC de repos personnelles et le sexe. Le journal
actuel ne contient ni FC max, ni FC de repos déclarées, ni sexe : le TRIMP serait
toujours inconnu. Mélanger sRPE et TRIMP dans une même série rendrait en outre les
valeurs non comparables. Source du modèle : Morton, R. H., Fitz-Clarke, J. R., &
Banister, E. W. (1990). « Modeling human performance in running ». *Journal of Applied
Physiology*, 69(3), 1171–1177.

**Bornes d'admission (règle du prototype).** RPE ∈ [0, 10] ; durée ∈ ]0, 24 h]. Une
valeur hors bornes est écartée (comptée comme « valeur écartée », jamais remplacée).
Seules les séances réalisées comptent (terminées ou partielles) ; les séances planifiées,
proposées, annulées ou abandonnées sont exclues de la charge.

## 2. Forme, fatigue et équilibre — EWMA aiguë / chronique

**Modèle.** Modèle impulsion-réponse : chaque journée de charge est une impulsion, la
réponse décroît exponentiellement. Implémentation en moyenne mobile pondérée
exponentiellement (EWMA), calculée jour par jour jusqu'à la veille du jour évalué :

```
ewma(jour) = λ · charge(jour) + (1 − λ) · ewma(veille)     ewma(premier jour) = charge(premier jour)
λ_aigu    = 2 / (7 + 1)  = 0,25        (constante 7 jours)
λ_chronique = 2 / (42 + 1) ≈ 0,0465    (constante 42 jours)
```

- **Forme** = EWMA chronique (42 jours), en UA. C'est le niveau habituel de charge.
- **Fatigue** = EWMA aiguë (7 jours), en UA. C'est la charge récente.
- **Équilibre** = fatigue − forme, en UA, et en relatif : `fatigue / forme − 1`.

**Sources.**
- Implémentation EWMA discrète et choix λ = 2/(N+1) : Murray, N. B., Gabbett, T. J.,
  Townshend, A. D., & Blanch, P. (2017). « Calculating acute:chronic workload ratios
  using exponentially weighted moving averages provides a more sensitive indicator of
  injury likelihood than rolling averages ». *British Journal of Sports Medicine*,
  51(9), 749–754.
- Famille impulsion-réponse (fitness–fatigue) : Morton, Fitz-Clarke & Banister (1990),
  op. cit.
- Fenêtres aiguë/chronique et interprétation d'une montée rapide : Hulin, B. T., et al.
  (2016). « Spikes in acute workload are associated with increased injury risk in elite
  cricket fast bowlers ». *British Journal of Sports Medicine*, 50(16), 910–914 ;
  Gabbett, T. J. (2016). « The training-injury prevention paradox: should athletes be
  training smarter and harder? ». *British Journal of Sports Medicine*, 50(5), 273–280.
- Présentation comme différence plutôt que comme ratio seul : Impellizzeri, F. M.,
  Tenan, M. S., Kempton, T., & Novak, A. R. (2020). « Acute:chronic workload ratio:
  conceptual issues and fundamental pitfalls ». *British Journal of Sports Medicine*,
  54(15), 927–933.
- Fenêtres 7 jours (aiguë) et 42 jours (chronique) : demandées par la mission
  (PROMPT-GLM §5.2) ; la littérature citée utilise le plus souvent 7/28, l'EWMA à
  constante 42 jours reste dans la même famille de modèles.

**Limites connues.**
- L'EWMA démarre biaisée vers la première valeur ; la forme n'est publiée que si la
  première séance date d'au moins 28 jours et si au moins 5 séances à charge connue
  existent dans la fenêtre des 42 jours (règle du prototype, alignée sur le minimum de
  4 semaines d'historique recommandé par Gabbett 2016 avant d'interpréter un ratio).
- Le ratio seul est trompeur à faible volume (Impellizzeri 2020) : l'équilibre relatif
  n'est publié que si la forme dépasse 50 UA (règle du prototype).
- Un jour sans séance compte comme charge 0 (repos au sens du journal). Une séance
  présente mais à charge inconnue n'est ni 0 ni devinée : l'EWMA décroît ce jour-là
  sans impulsion, et le jour est compté inconnu (confiance réduite).
- Après plus de 28 jours sans aucune séance, la forme et la fatigue deviennent
  inconnues : le signal de la dernière impulsion est éteint (demi-vie de l'EWMA 42
  jours ≈ 29 jours). Entre 14 et 28 jours : confiance basse (règle du prototype).
- Un trou de données (≥ 7 jours sans séance ni mesure Santé) dans la fenêtre des 42
  jours ne bloque pas le calcul, mais dégrade la confiance et est cité dans les
  raisons (règle du prototype : le moteur ne peut pas distinguer un repos réel de
  données perdues).

## 3. Récupération du jour — comparaison à la référence personnelle

**Principe.** La fréquence cardiaque au repos (FCR) et la variabilité cardiaque
(RMSSD) du matin sont comparées à la référence personnelle des 28 derniers jours
(excluant le jour même), par score z ; le sommeil de la nuit (durée) est comparé à la
référence des nuits des 28 derniers jours.

**Sources.**
- ln RMSSD et référence glissante (baseline roulante, idéalement ~4 semaines) :
  Plews, D. J., Laursen, P. B., Stanley, J., Kilding, A. E., & Buchheit, M. (2013).
  « Training adaptation and heart rate variability in elite endurance athletes:
  opening the door to effective monitoring ». *Sports Medicine*, 43(9), 773–781.
- Mesure matinale, régularité et effet des données manquantes : Plews, D. J.,
  Laursen, P. B., Le Meur, Y., Hausswirth, C., Kilding, A. E., & Buchheit, M.
  (2014). « Monitoring training with heart-rate-variability: how much compliance
  is needed for valid assessment? ». *International Journal of Sports Physiology
  and Performance*, 9(5), 783–790.
- Durée de sommeil recommandée chez l'adulte (7 à 9 h) : Hirshkowitz, M., et al.
  (2015). « National Sleep Foundation's sleep time duration recommendations:
  methodology and results summary ». *Sleep Health*, 1(1), 40–43.

**Paramètres (règles du prototype encadrant les sources).**
- Référence : moyenne et écart-type des mesures des 28 jours précédant le jour
  évalué ; exploitables à partir de 14 jours distincts de mesures, sinon inconnu.
  (Plews 2013 recommande une moyenne glissante d'au moins une semaine, idéalement
  quatre ; l'étude de compliance de Plews 2014 fixe la zone utile autour d'une
  semaine de données.)
- HRV transformée en ln(ms) avant la référence et le score z (Plews 2013).
- Signaux : FCR z ≥ +1 défavorable, z ≤ −1 favorable ; RMSSD z ≤ −1 défavorable,
  z ≥ +1 favorable ; |z| < 1 normal. Planchers de dispersion (anti division par
  zéro) : 1 bpm pour la FCR, 0,1 en ln(ms) pour la RMSSD.
- Sommeil : nuit défavorable si (durée < 7 h ET écart à la référence ≤ −30 min) ou
  écart ≤ −60 min ; favorable si écart ≥ +45 min ; normale sinon. La borne de 7 h
  vient de Hirshkowitz 2015 ; les écarts à la référence personnelle sont une règle du
  prototype.
- État du jour : *fatigué* si ≥ 2 signaux défavorables ; *frais* si ≥ 2 signaux
  favorables et aucun défavorable ; *normal* si ≥ 2 signaux connus sans majorité ;
  *inconnu* si moins de 2 signaux exploitables (une seule mesure ne suffit pas à un
  état ; elle est citée dans les raisons sans conclure).

**Bornes d'admission (règle du prototype).** FCR ∈ [30, 150] bpm ; RMSSD ∈ [5, 300] ms ;
sommeil ∈ [10 min, 24 h]. Hors bornes : valeur écartée (citée comme telle), jamais
utilisée ni remplacée. 0 ou 250 bpm pour une FCR « au repos » ne sont pas des valeurs
de repos plausibles pour un adulte (plages usuelles de repos : ~30–100 bpm ; au-delà
de ~150 bpm une mesure n'est plus un repos).

**Limites connues.**
- Le score z suppose une dispersion à peu près stable ; le ln de RMSSD réduit mais ne
  supprime pas l'asymétrie (Plews 2013).
- La FCR et la RMSSD d'un matin peuvent manquer (montre non portée) : le signal est
  alors inconnu, jamais interpolé (Plews 2014, compliance).
- Le sommeil seul ne donne jamais un état : au moins deux signaux sont requis.
- Pas de diagnostic : les états décrivent une récupération, jamais une santé.

## 4. Recommandation d'intensité

**Règle (règle du prototype, fondée sur les sorties ci-dessus).**
- *Inconnu* si l'état du jour est inconnu et que l'équilibre est inconnu.
- *Alléger* si l'état du jour est *fatigué*, ou si l'équilibre relatif dépasse +0,5
  (la charge des 7 derniers jours dépasse de plus de la moitié le niveau habituel ;
  cohérent avec les « pics » de Hulin 2016, formulés sans langage médical).
- *Possible de pousser* si l'état du jour est *frais* et que l'équilibre relatif est
  ≤ +0,25.
- *Maintenir* dans les autres cas.
- Chaque recommandation cite ses raisons (état du jour, équilibre, signaux).

**Limites.** La correspondance entre ces seuils et un résultat d'entraînement n'est pas
établie individuellement ; c'est un encadrement prudent, révisable avec le recul de
l'application. Aucun verdict médical : ni blessure, ni surentraînement.

## 5. Incertitude et données utilisées

**Règle (règle du prototype).** Chaque sortie porte :
- un niveau de confiance : *haute*, *moyenne*, *basse* ou *insuffisante* (sortie
  inconnue) ;
- la liste des données utilisées (comptées : séances à charge connue, jours de FCR, de
  RMSSD, nuits de référence) ;
- la liste des données manquantes (séances sans RPE, mesures du jour absentes,
  références trop courtes, valeurs écartées, trous).

Facteurs : quantité (≥ 12 séances connues sur 42 jours : bon ; 5–11 : moyen ;
< 5 : insuffisant pour la forme), historique (≥ 28 jours requis), fraîcheur (dernière
séance ≤ 3 jours : bon ; ≤ 13 : moyen ; ≤ 28 : bas ; > 28 : insuffisant), séances à
charge inconnue et valeurs écartées (dégradent), références santé (≥ 14 jours
exploitables). La confiance d'ensemble est la plus basse des composantes publiées.

**Purity.** Le moteur est déterministe et pur : mêmes entrées, mêmes sorties ; le
moment du calcul est un paramètre ; aucun réseau, aucune horloge, aucune écriture.

## 6. Atelier des futurs (simulation)

**Principe.** Depuis l'équilibre actuel connu (EWMA aiguë et chronique à la veille,
METHODES §2), le simulateur itère les mêmes EWMA jour par jour sur un plan
hypothétique (4 à 16 semaines) et projette forme, fatigue et équilibre — rien
d'autre. Interdits tenus : aucune performance prédite (temps, charge maximale),
aucune blessure, aucune date, aucun « niveau » ; les textes comparent sans classer.

**Deux versions par plan (la fourchette).**
- *Optimiste* : toutes les séances du plan réalisées.
- *Prudente* : trois séances sur quatre réalisées (une séance sur quatre sautée).
  Règle du prototype, expliquée plutôt que sourcée : l'adhérence réelle à un plan
  varie trop selon les personnes pour être prédite ; cette règle simple encadre
  l'avenir avec la version complète, sans annoncer de probabilité (R6 du
  brainstorm : « ni destin ni probabilité fabriquée »).

**Paramètres (règles du prototype encadrant Murray 2017).**
- Charge de chaque séance prévue : sRPE (durée × effort, METHODES §1).
- Positions des séances dans la semaine du plan : répartition régulière (0–6 jours) ;
  les EWMA lissent la semaine, la position exacte pèse peu.
- Semaines du plan : constantes, avec semaine allégée toutes les N, ou avec arrêt
  en tête ; au-delà de la dernière semaine définie, plus de charge.
- Confiance : celle de l'équilibre de départ, moins un cran par tranche de quatre
  semaines d'horizon au-delà de quatre, sans descendre sous « basse » ; horizon
  hors 4–16 semaines : projection refusée.
- Point de départ inconnu (équilibre inconnu) : aucune projection.

**Limites.**
- Le modèle EWMA est une simplification documentée (Murray 2017 ; Impellizzeri 2020
  pour ses limites) : une projection à 16 semaines dit ce que le modèle *calculerait*
  si le plan était suivi, pas ce qui arrivera.
- L'adhérence réelle, la vie (maladie, motivation, contraintes) et l'état de
  récupération futur ne sont pas simulés : la version prudente n'est qu'un encadrement.
- Effet visible et assumé du modèle : après une semaine allégée, la reprise
  rebondit au-dessus de l'habitude (l'aiguë remonte plus vite que la chronique ne
  descend) — l'atelier montre les deux faces de chaque plan sans en choisir.
- Les compteurs « semaines au-dessus de +50 % » reprennent le seuil de la
  recommandation (METHODES §4) sans sa portée : ici c'est une comparaison entre
  futurs, pas un conseil.

## 7. Signaux du corps : lignes de base personnelles, qualité, fusion (mission 3)

**Principe.** Chaque signal du corps est comparé à la **zone habituelle de la
personne** — moyenne glissante et dispersion de ses propres mesures — jamais à une
norme de population. Sans référence exploitable, tout est inconnu.

**Fenêtres (sources et règles du prototype).**
- Sommeil : la nuit du jour contre les 28 nuits précédentes (une nuit principale
  par réveil, la plus longue), zone = moyenne ± 1 écart-type (plancher 15 min).
- Fréquence au repos : la mesure du matin contre les 28 jours précédents, zone =
  moyenne ± 1 écart-type (plancher 1 bpm, METHODES §3).
- Variabilité cardiaque : la **moyenne des 7 derniers jours** de ln(RMSSD) — au
  moins 5 jours mesurés sur 7 (compliance, Plews et al. 2014) — contre la zone des
  28 jours précédents (dans la fourchette 28–60 jours de la littérature, Plews et
  al. 2013). La moyenne hebdomadaire lisse le bruit quotidien de la VFC.
- Pas : la journée contre les 28 jours précédents (plancher 500 pas). Les pas
  mesurent l'activité quotidienne globale, pas la récupération : ils sont un
  **contexte**, hors de la fusion (règle du prototype).
- Température et saturation : absentes du journal V1 (aucun writer), non intégrées.

**Qualité de la donnée (règles écrites ; au doute, la donnée est écartée et listée,
jamais remplacée).**
- Plusieurs mesures de la même nuit (montre et téléphone) : la plus longue fait
  foi ; deux mesures à moins de 30 % d'écart sont dites comme un probable doublon
  de sources.
- Segments d'un même réveil : un segment de moins de 3 h est nommé sieste et
  écarté de la nuit principale ; un autre segment long est écarté, la nuit
  principale fait foi.
- Heure de mesure inhabituelle : une mesure du matin à plus de 3 h de l'heure
  habituelle (médiane des heures de référence) est écartée et listée — la mesure
  au réveil se compare à des mesures au réveil (Plews et al. 2013). Une heure
  inconnue est acceptée.
- Fuseaux horaires : chaque mesure appartient au jour civil de son propre fuseau,
  calculé par l'adaptateur ; le moteur ne manipule que des jours civils.
- Montre oubliée : jour sans mesure → signal inconnu ce jour-là ; la moyenne VFC
  sur 7 jours exige 5 jours mesurés, sinon inconnue.

**Fusion (PROMPT-GLM-3 §2.A.4).** La récupération fusionnée combine sommeil,
fréquence au repos et variabilité du matin (METHODES §3) et l'équilibre de charge
(METHODES §2). Chaque signal connu vote −1, 0 ou +1 ; un signal inconnu est exclu,
jamais deviné ; au moins deux signaux connus sont requis. Poids par défaut :
**égaux (25 % chacun)** — le plus explicable ; la charge vote par son équilibre
relatif (fitness − fatigue, Morton 1990), +100 % d'écart donnant un vote plein (QUESTIONS 33).
Score pondéré dans [−1 ; +1] : ≤ −0,35 fatigué, ≥ +0,35 frais, sinon normal —
entre « un signal défavorable » (−0,25 à poids égaux) et « deux » (−0,5). Les poids
peuvent être ajustés par la calibration personnelle (METHODES §8), chacun borné à
[0,5 ; 2] fois sa valeur par défaut, puis renormalisés.

**Limites.** Les zones à ± 1 écart-type laissent dehors ~1 jour sur 3 en loi
normale : la zone est une habitude, pas une borne ; les séries de jours hors zone
(unusualDaysStreak) comptent les jours consécutifs hors zone en remontant depuis
le jour évalué. La fusion est une lecture mécanique explicite de signaux, pas un
modèle entraîné : elle ne dit que ce que ses votes disent.

## 8. Calibration personnelle (mission 3, partie B)

**Principe.** Le jumeau rejoue l'historique jour par jour **sans regarder le
futur** (chaque évaluation n'utilise, par construction, que les données
antérieures ou du matin même), puis compare ses annonces à la réalité : effort
ressenti de la première séance vécue dans les 7 jours suivants (terminée,
 écourtée ou abandonnée), séance terminée ou non, nuit du lendemain.

**Mesures d'accord (simples, expliquées).** Par état annoncé : nombre de matins,
effort ressenti moyen de la séance suivante, séances suivantes non terminées.
Aucun score global, aucune métrique composite : des différences moyennes avec
leurs tailles d'échantillon, en clair.

**Ajustement prudent des poids de fusion.**
- Seuils, écrits : au moins 84 jours d'historique (12 semaines pleines), 24
  séances à charge connue, 30 matins évaluables ; en dessous, les poids par
  défaut restent et le jumeau le dit.
- Discrimination d'un signal : écart d'effort vécu entre les matins où il pesait
  contre (vote ≤ −0,5) et tous les autres matins avec séance ; mesurable à partir
  de 5 matins « contre » et 5 autres. Cette comparaison unilatérale est la seule
  qu'un journal réel alimente assez souvent (les matins tout-favorables sont rares).
- Poids ajusté = défaut × (1 + discrimination × 0,25) — un point d'écart de RPE
  annoncé vaut 25 % de poids en plus — borné à [0,5 ; 2] fois le défaut, puis
  renormalisé (total constant). Règle du prototype, expliquée : elle suit ce que
  chaque signal annonçait vraiment, sans jamais le laisser dominer.

**Limites.** Le rejeu mesure des corrélations locales, pas une causalité : si la
personne s'entraîne plus dur les jours qui suivent une mauvaise nuit pour toute
autre raison, la calibration le voit comme une discrimination. Les séances
abandonnées entrent dans la réalité mais rarement dans les moyennes (pas d'effort
ressenti) : elles se comptent à part. L'ajustement reste borné : même un signal
très discriminant ne dépasse jamais le double de son poids par défaut.

## 9. Propositions de séance (mission 3, partie C)

**Principe.** Pour la prochaine séance prévue, le jumeau propose **une seule**
option : garder, raccourcir d'un tiers, baisser l'intensité, échanger avec une
séance plus douce de la semaine, ou décaler d'un jour. La personne décide
toujours : jamais « tu dois », aucun mot médical, aucun classement de futurs.

**Règles (ordre d'évaluation, une option par séance).**
- Confiance insuffisante ou fusion inconnue : **aucune proposition**, le jumeau
  dit ce qui lui manque.
- Récupération fatiguée avec trois jours ou plus de mesures hors zone :
  **décaler d'un jour** (sauf semaine clé → raccourcir).
- Récupération fatiguée dominée par la charge (équilibre > +50 %) : **baisser
  l'intensité**.
- Récupération fatiguée par les signaux du matin (sommeil court, cœur haut) :
  **raccourcir d'un tiers**.
- Récupération normale avec charge nettement au-dessus de l'habitude : **baisser
  un peu l'intensité**.
- Récupération normale tirée vers le bas (score < −0,15) avec une séance plus
  douce prévue plus tard dans la semaine : **échanger**.
- Sinon : **garder telle quelle**.
- **Objectif proche** (séance à moins de deux semaines d'une échéance déclarée) :
  échanger et décaler sont interdits — remplacés par raccourcir ou baisser — et
  le jumeau le dit explicitement (« semaine clé »).
- **Message prudent** : au moins trois jours consécutifs de mesures hors zone
  donnent exactement : « Tes mesures sont inhabituelles depuis trois jours. Si tu
  ne te sens pas bien, parles-en à un professionnel de santé. » — une information,
  jamais un diagnostic ; il accompagne n'importe quelle option.

**Limites.** Les seuils (tiers de séance, +50 % de charge, −0,15 de score, deux
semaines avant l'échéance) sont des règles du prototype lisibles et bornées, pas
des optima : elles disent ce que le jumeau voit, pas ce qui est bon. Le jumeau ne
connaît ni l'humeur, ni la motivation, ni le reste de la vie : la proposition
regarde les signaux mesurés, rien d'autre.
