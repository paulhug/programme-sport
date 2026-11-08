# Trois journées types — sortie exacte du moteur

*Transcription mot pour mot de `physiology-v2` (`ExamplesDemo`, verrouillée par
`ExamplesLockTest`). Données synthétiques, déterministes ; samedi 7 novembre 2026.
Méthodes et sources : `METHODES.md`.*

## 1. Jour frais

Entraînement régulier depuis huit semaines (4 séances/semaine de 60 min à l'effort 6),
santé stable. Ce matin : fréquence au repos 50 bpm (habitude 54), variabilité
cardiaque 60 ms (habitude 48), nuit de 8 h 15 (habitude 7 h 30).

```
État de récupération : frais (confiance haute)
Charge récente (7 jours) : 258 UA ; habituelle (42 jours) : 228 UA ; équilibre : 31 UA.
Recommandation : possible de pousser
Raisons de l'état :
  - Ta fréquence au repos : 50 bpm, contre 54 en moyenne : plus basse que d'habitude.
  - Ta variabilité cardiaque : 60 ms, contre 48 en moyenne : plus haute que d'habitude.
  - Ta nuit a été plus longue que d'habitude : 8 h 15, contre 7 h 30 en moyenne.
Raisons de la recommandation :
  - Tu peux pousser aujourd'hui : ton état de récupération est frais et ta charge récente reste proche de ton niveau habituel (+13 %).
Données utilisées :
  - 24 séances à charge connue sur 42 jours.
  - 54 jours d'historique de charge.
  - Fréquence au repos : référence de 28 jours.
  - Variabilité cardiaque : référence de 28 jours.
  - Sommeil : référence de 28 nuits.
```

## 2. Jour fatigué

Même entraînement régulier. Ce matin : nuit courte (5 h 40), fréquence au repos 59 bpm
(habitude 54), variabilité cardiaque 34 ms (habitude 48) — les trois signaux du même
sens ; il en faut deux pour conclure.

```
État de récupération : fatigué (confiance haute)
Charge récente (7 jours) : 258 UA ; habituelle (42 jours) : 228 UA ; équilibre : 31 UA.
Recommandation : alléger
Raisons de l'état :
  - Ta fréquence au repos : 59 bpm, contre 54 en moyenne sur tes 28 derniers jours : plus haute que d'habitude.
  - Ta variabilité cardiaque : 34 ms, contre 48 en moyenne sur tes 28 derniers jours : plus basse que d'habitude.
  - Ta nuit a été courte : 5 h 40, contre 7 h 30 en moyenne.
Raisons de la recommandation :
  - Aujourd'hui, allège la séance : ton état de récupération est fatigué.
  - Ta fréquence au repos : 59 bpm, contre 54 en moyenne sur tes 28 derniers jours : plus haute que d'habitude.
  - Ta variabilité cardiaque : 34 ms, contre 48 en moyenne sur tes 28 derniers jours : plus basse que d'habitude.
  - Ta nuit a été courte : 5 h 40, contre 7 h 30 en moyenne.
Données utilisées :
  - 24 séances à charge connue sur 42 jours.
  - 54 jours d'historique de charge.
  - Fréquence au repos : référence de 28 jours.
  - Variabilité cardiaque : référence de 28 jours.
  - Sommeil : référence de 28 nuits.
```

## 3. Jour inconnu

Rien dans le journal : premier lancement, ou aucune donnée récente. Le moteur ne
devine rien.

```
État de récupération : inconnu (confiance insuffisante)
Recommandation : inconnu
Raisons de l'état :
  - Pas assez de mesures ce matin : ton état de récupération est inconnu.
Raisons de la recommandation :
  - Recommandation inconnue : ton état de récupération et ton équilibre de charge sont inconnus.
Données manquantes :
  - Aucune séance réalisée dans le journal.
  - Pas de fréquence au repos ce matin.
  - Pas de variabilité cardiaque ce matin.
  - Pas de sommeil enregistré pour cette nuit.
```

## 4. Journée réelle (journal de test)

Calculée à partir d'un journal réel de test : entrées du journal V1 construites avec
les vrais types (`domain-model`), traduites par l'adaptateur lecture seule. Huit
semaines de séances guidées de 60 min à l'effort 6, import Health Connect quotidien
(FC au repos, VFC, sommeil agrégé). Ce matin : FC au repos 50 bpm, VFC 60 ms.

```
État de récupération : frais (confiance moyenne)
Charge récente (7 jours) : 258 UA ; habituelle (42 jours) : 228 UA ; équilibre : 31 UA.
Recommandation : possible de pousser
Raisons de l'état :
  - Ta fréquence au repos : 50 bpm, contre 54 en moyenne : plus basse que d'habitude.
  - Ta variabilité cardiaque : 60 ms, contre 48 en moyenne : plus haute que d'habitude.
Raisons de la recommandation :
  - Tu peux pousser aujourd'hui : ton état de récupération est frais et ta charge récente reste proche de ton niveau habituel (+13 %).
Données utilisées :
  - 24 séances à charge connue sur 42 jours.
  - 54 jours d'historique de charge.
  - Fréquence au repos : référence de 28 jours.
  - Variabilité cardiaque : référence de 28 jours.
Données manquantes :
  - Pas de sommeil enregistré pour cette nuit.
  - Sommeil du journal : 56 agrégats quotidiens découpés à minuit ; une nuit complète n'est pas reconstruisible de façon sûre — ignorés, jamais devinés.
```

## 5. Signaux du corps à la baisse

Huit semaines régulières ; ce matin : nuit de 5 h 20 (habitude 7 h 05 à 7 h 35),
cœur au repos à 60 bpm (zone 53 à 55), VFC des 7 derniers jours autour de 34 ms
(habitude ~45 ms), 3 200 pas (zone 8 500 à 9 500). La fusion pèse chaque signal,
les pas restent un contexte.

```
État de récupération (fusion) : fatigué (score -0,77 sur -1 à +1).
Ta nuit : 5 h 20, sous ta zone habituelle (7 h 05 à 7 h 35).
Ton cœur au repos : 60 bpm, au-dessus de ta zone habituelle (53 à 55 bpm).
Ta variabilité cardiaque des 7 derniers jours : environ 34 ms, sous ta zone habituelle (autour de 45 ms).
Ton total de pas : 3200 pas, sous ta zone habituelle (8500 à 9500 pas).
Fusion :
- Ton cœur au repos pèse contre (poids 25 %).
- Ta variabilité cardiaque pèse contre (poids 25 %).
- Ton sommeil pèse contre (poids 25 %).
- Ta charge récente reste neutre (poids 25 %, vote -0,10).
Proposition : raccourcir d'un tiers
- Garde ta séance, mais raccourcis-la d'un tiers.
- Ta nuit : 5 h 20, sous ta zone habituelle (7 h 05 à 7 h 35).
- Ton cœur au repos : 60 bpm, au-dessus de ta zone habituelle (53 à 55 bpm).
```

## 6. Tout dans la zone, mais la qualité de donnée travaille

Même historique régulier. Ce matin : deux mesures de la même nuit (montre et
téléphone, 15 min d'écart), une sieste de 40 min, et une mesure de cœur au repos
prise à 22 h — très loin de l'heure habituelle (6 h). Chaque règle s'affiche, la
mesure tardive ne vote pas.

```
État de récupération (fusion) : normal (score -0,03 sur -1 à +1).
Ta nuit : 7 h 30, dans ta zone habituelle (7 h 05 à 7 h 35).
Ta variabilité cardiaque des 7 derniers jours : environ 48 ms, dans ta zone habituelle (autour de 48 ms).
Qualité de la donnée :
- Sommeil du 2026-11-07 : deux mesures proches de la même nuit (montre et téléphone ?), la plus longue fait foi.
- Sommeil du 2026-11-07 : une sieste de 40 min n'entre pas dans la nuit principale.
- Fréquence au repos du 2026-11-07 mesurée à 22 h, très loin de ton heure habituelle (6 h) : mesure écartée.
Fusion :
- Ta variabilité cardiaque reste neutre (poids 25 %).
- Ton sommeil reste neutre (poids 25 %).
- Ta charge récente reste neutre (poids 25 %, vote -0,10).
Proposition : garder telle quelle
- Garde ta séance telle quelle : tes signaux du matin sont dans ta zone habituelle.
```
