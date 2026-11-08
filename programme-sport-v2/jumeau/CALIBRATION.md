# Calibration — le jumeau se mesure à la réalité, mot pour mot

*Transcription de `physiology-v2` (`CalibrationDemo`, rejeu sans regarder le futur).
Historique de test synthétique de 12 semaines pleines. Méthodes et bornes :
`METHODES.md` §8.*

Historique de test : 12 semaines, séances lundi/mercredi/vendredi de 60 min.
Mauvaises nuits les mardis (réveil mercredi : 5 h 40, cœur au repos à 60) ;
séances du mercredi vécues à l'effort 7,5, les autres à 6 ; deux séances du
mercredi abandonnées la dernière semaine.

## Ce que le jumeau annonçait, ce qui s'est passé (extraits)

```
2026-10-19 : annoncé « normal » → séance suivante à l'effort 6,0
2026-10-21 : annoncé « fatigué » → séance suivante à l'effort 7,5
2026-10-26 : annoncé « normal » → séance suivante à l'effort 6,0
2026-10-28 : annoncé « fatigué » → séance suivante non terminée
2026-11-02 : annoncé « normal » → séance suivante à l'effort 6,0
2026-11-04 : annoncé « fatigué » → séance suivante non terminée
```

## Mesures d'accord

```
Quand le jumeau disait « fatigué » (7 matins avec séance dans la semaine), l'effort ressenti de la séance suivante était en moyenne de 7,5 sur 10 ; quand il disait « normal » (49 matins), 6,2. Écart : 1,3 point(s).
Après 52 matins « normal », 2 séances suivante(s) non terminée(s).
Après 9 matins « fatigué », 2 séances suivante(s) non terminée(s).
```

## Ajustement

```
Historique suffisant (90 jours, 37 séances, 56 matins évaluables) : chaque signal est pesé selon ce qu'il annonçait vraiment.
Poids par défaut : sommeil 25 %, cœur au repos 25 %, variabilité 25 %, charge 25 %.
Poids ajustés : sommeil 28 %, cœur au repos 28 %, variabilité 22 %, charge 22 %.
```

## Ce que le jumeau apprend, mot pour mot

```
Ce que le jumeau apprend de toi, sur 61 matins rejoués :
— Sommeil : quand il pesait contre, l'effort de la séance suivante était en moyenne 1,3 point(s) plus haut que le reste de tes séances.
— Cœur au repos : quand il pesait contre, l'effort de la séance suivante était en moyenne 1,3 point(s) plus haut que le reste de tes séances.
— Variabilité cardiaque : pas assez de matins tranchés pour le juger, son poids ne change pas.
— Charge récente : pas assez de matins tranchés pour le juger, son poids ne change pas.
Poids ajustés dans les bornes (0,5 à 2 fois la valeur par défaut), puis renormalisés : sommeil 28 %, cœur au repos 28 %, variabilité 22 %, charge 22 %.
```

En dessous des seuils (84 jours d'historique, 24 séances à charge connue, 30 matins
évaluables), le jumeau le dit et garde les poids par défaut — jamais d'ajustement
sur trop peu.
