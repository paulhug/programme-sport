# HEALTH-2027 — l'univers Santé, de la synthèse à la preuve

> Branche `claude/v2-specialized-systems`, ouvert le 9 octobre 2026 (HEAD Work `5f28f61`).
> Doctrine, architecture et contrat du moteur `:experience-2027` paquet `health`. Les garanties de
> données (archive chiffrée, révisions, corrections, couverture, lectures bornées) sont celles de
> Work et ne changent pas ; l'expérience précédente (accueil à tuiles, listes) est jetable.

## 1. Ce qui existe réellement (inventaire du 9 octobre)

**Archive.** Chaque enregistrement source (`RawHealthRecord`) garde sa clé opaque
(fournisseur · type · identifiant), son intervalle de mesure (`start`/`end`, décalages horaires
s'ils sont fournis), sa provenance (application productrice, appareil, fabricant, modèle, méthode
d'enregistrement), son instant d'import, ses champs SDK projetés. Les versions successives sont des
**révisions** (`history`, `historyRevisions`) ; une suppression source est une révision datée.
Mesure, modification source, détection et import sont quatre instants distincts.

**Valeurs scalaires** (`HealthDashboard.values`) — une valeur par champ reconnu, jamais un total
inter-sources ; regroupées en séries par *(métrique, unité, source)* :

| Famille | Métriques (unité) | Nature |
| --- | --- | --- |
| Sommeil | durée fournie (s) ; score Samsung (score Samsung) ; fenêtre coucher→réveil (s, **calcul**) | par nuit |
| Cardio | FC fournie (bpm) ; FC au repos (bpm, repos **déclaré par la source**) ; SpO₂ (%) ; pression systolique / diastolique (mmHg) | échantillons, quotidien, ponctuel |
| Récupération | VFC RMSSD (ms) ; température cutanée (°C, min/max source) ; température corporelle (°C) ; fréquence respiratoire (resp/min) ; score d'énergie Samsung | quotidien / ponctuel |
| Activité | pas (intervalle source) ; énergie active / totale (kcal, intervalle source) | intervalles |
| Corps | poids (kg) ; masse grasse (%) ; muscle squelettique, masse maigre, eau corporelle (kg / L) | ponctuel |
| Nutrition | eau (L) ; énergie alimentaire (kcal) | enregistrements |

**Séries fines** : FC, vitesse, puissance, cadence, température cutanée, altitude dans les
enregistrements à échantillons (`samples`, `SERIES_DATA`) ; lues seulement par fenêtres ≤ 25 h
(`readHealthMetricWindow`) ou agrégées par jour en flux (`readHealthMetricAggregation` : nombre,
somme, vrais extrêmes, dernière valeur — jours vides **absents**, jamais zéro).

**Épisodes** (`HealthEpisodes.build`) : nuits et activités issues des enregistrements de sommeil et
d'exercice ; **identité multi-source** (`EventIdentityResolver` : une sortie vue par la montre et
par Health Connect est *un* événement, observations conservées, décision personnelle possible) ;
métriques canoniques choisies sans moyenne (`EventMetricResolver`, alternatives et conflits
gardés) ; mesures rattachées par inclusion temporelle (association, jamais causalité).
**Sommeil** (`HealthEpisodes.sleep`) : phases reçues (éveil, paradoxal, léger, profond, sommeil,
hors du lit), une seule chronologie source choisie par couverture cohérente, totaux seulement si
les phases ne se chevauchent pas, réveils comptés comme transitions, avertissements (phase
inconnue, chronologie partielle, plusieurs chronologies).

**Corrections personnelles** (`HealthCorrections`) : exclusion d'une mesure, choix de source par
métrique, rapprochement d'événements ; elles suivent les révisions et ne transfèrent jamais un
choix à une autre source. **Couverture** (`HealthCoverage`) : jours et familles réellement reçus
par canal et producteur, état de lecture (aucune, en cours, partielle, erreur, exhaustivité non
vérifiable) ; une limite invalide les absences et les totaux.

**Lectures existantes** : tableau de bord par jour (`readDashboard`, valeurs, épisodes,
descripteurs, `limited`), fenêtre fine, agrégation journalière, signaux du jour
(`readTodayHealthSignals`), couverture, source brute (`source(revision)`), historique des
révisions, corrections, recherche globale (dates source). Confidentialité : `HealthWindowPrivacy`.

## 2. Doctrine

1. **Absence ≠ zéro ; inconnu ≠ mauvais.** Un jour sans mesure n'a pas de barre ; il a une place
   vide marquée. Une valeur non interprétable n'est ni zéro ni « faible ».
2. **Chaque valeur montrée est une observation réelle ou un calcul nommé.** Un calcul dit sa
   règle (« moyenne des 12 mesures reçues ») et garde l'accès à ses observations.
3. **Une source par série.** Jamais de moyenne entre producteurs ; plusieurs sources sont des
   séries distinctes, comparables côte à côte, et un événement vu deux fois compte une fois.
4. **Précision de la source, pas plus.** Aucune décimale inventée ; un calcul a au plus une
   décimale de plus que ses mesures, et le dit.
5. **Pas de score, pas de diagnostic.** Les scores fournis par une source sont attribués (« score
   Samsung ») ; Programme Sport n'en fabrique aucun. Une valeur peut être **inhabituelle par
   rapport à vos observations** seulement si c'est démontrable, et la phrase le démontre
   (« plus haute que 27 de vos 30 mesures précédentes »). Aucune cause, aucune alerte clinique.
6. **De la synthèse à la preuve en quatre gestes au plus** : accueil → famille → métrique/période →
   point → source originale (et ses révisions, ses corrections).
7. **Le graphe est un instrument.** Toucher, glisser, changer d'échelle, comparer, inspecter ;
   chaque geste a un équivalent accessible ; le mouvement explique un changement, jamais
   permanent ; en mouvement réduit, état final immédiat et même information.
8. **Lire peu, calculer hors du fil principal.** Aucune lecture de plusieurs années pour dessiner
   six pixels : agrégats journaliers, fenêtres bornées, niveaux de détail, résultat « limité »
   affiché comme tel plutôt qu'un total partiel.

## 3. Grammaire graphique (une seule pour toute la Santé)

| État | Marque | Mot |
| --- | --- | --- |
| **Observé** | point plein ; segment plein entre deux observations rapprochées | — |
| **Absent** | rien n'est tracé ; bande neutre sur la durée, emplacement vide pour un jour | « aucune mesure » |
| **Partiel** | contour sans remplissage (jour en cours, nuit sans phases complètes, lecture limitée) | « en cours », « partiel » |
| **Calculé** | trait plus fin, teinte atténuée, suffixe | « · calcul » |
| **Résumé source** | crochet / pastille carrée | « résumé fourni par … » |
| **Corrigé (exclu)** | non tracé, compté en note, accès aux corrections | « exclue par vous » |
| **Révisé** | anneau au point inspecté, versions listées | « révisée le … » |
| **Autre source** | autre forme de marque (cercle / carré / losange), légende nommée | nom du producteur |
| **Inhabituel** | rien de rouge : un repère neutre et la phrase de comptage | « inhabituel pour vous » |

La couleur n'est jamais seule porteuse : forme, contour et texte disent l'état ; TalkBack lit le mot.

## 4. Architecture de navigation

```
Santé (accueil vivant) ───────────────────────────────────────────────
│ En-tête : date, dernière réception, état de lecture des sources
│ Objets du jour (seulement s'ils existent) : Nuit · Cœur · Mouvement · Corps · Récupération
│ Ce qui a changé (inhabituel démontrable, nouvelles mesures reçues)
│ Ce qui manque (familles silencieuses depuis N jours, lecture partielle/erreur)
│ Familles · Toutes mes données · Sources et couverture
├─ Sommeil : nuits (balayage), hypnogramme reçu, durée fournie vs fenêtre, régularité, tendance
├─ Cardio : FC au repos (journalier + plage habituelle), FC d'une journée (courbe + répartition
│           des observations), SpO₂, tension (paires sys/dia), VFC
├─ Activité : pas par jour (jours absents, jour en cours partiel), séances dédoublonnées, énergie
├─ Corps : poids et composition, unités séparées
├─ Récupération / Nutrition : si présentes
└─ Métrique (universelle) : période ‹ › et échelle (jour, semaine, mois, 3 mois, année, tout),
   graphe propre à la nature, inspection d'un point, comparaison à la période précédente,
   plage habituelle, observations → source brute → révisions → corrections
```

Le retour conserve le contexte (famille, période, point inspecté). L'Assistant reçoit le contexte
explicite d'une métrique sur demande (« Comprendre avec l'Assistant »), jamais implicitement.

## 5. Moteur (`com.programmesport.experience.health`)

Voir §7 (rempli au fil du chantier) : catalogue des natures de métriques, grammaire, scènes
(accueil, série, barres journalières, sommeil, cardio, activité, corps), inspection, comparaison,
inhabituel démontrable, états difficiles et tests.
