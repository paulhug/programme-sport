# Proposition — ordre des objectifs par `Goal.priority` (non appliquée)

19 octobre 2026. Cette note ne change pas le moteur. `SportPlanner.plan` continue de parcourir `Coach.focusedGoals` : objectifs `ACTIVE` ou `MAINTAIN`, filtre `Settings.coachGoalIds`, **tri par identifiant**. `Goal.priority` est stockée et n'ordonne pas. Le commentaire historique du planificateur disait « par priorité » ; le code n'a jamais fait ce tri. L'ordre réellement appliqué est maintenant `Plan.examinedGoalIds`.

## Ce qui changerait si l'on triait par priorité décroissante

Un seul créneau, le mardi 17 novembre 2026 à 15:00 (fenêtre 15:00–15:30, Europe/Paris, horizon d'un jour, budget 45 min ramené au créneau de 30 min). Deux objectifs actifs :

| Id | Nom | Qualité | `priority` | Aujourd'hui | Si la priorité l'emportait |
| --- | --- | --- | --- | --- | --- |
| `aaa` | Aaa | `strength` | 0,1 | Séance placée à 15:00 (`placedForGoalId = aaa`, renforcement, durée estimée 23 min) | Refusée : le jour est pris |
| `zzz` | Zed | `run` | 9,0 | Refus `NO_USABLE_SLOT`, jour tenu par `aaa` | Séance placée à 15:00 (course, autre dose, autres allures) |

La priorité numérique et l'ordre des identifiants se contredisent. Passer à `priority` changerait **quelle** séance existe, sa discipline, sa dose et ses allures. Ce n'est pas un affichage.

Même effet dès que deux objectifs se partagent un jour : le premier de la liste obtient le créneau, le suivant est écarté ou reporté au jour d'après. L'ordre alphabétique des identifiants n'est pas une préférence sportive. Il est stable et déjà couvert par les tests de non-régression.

## Pourquoi ce n'est pas appliqué

- Le propriétaire a demandé d'exposer l'ordre réel et de ne pas changer le nombre de séances, leur position ni leur dose.
- `Goal.priority` n'a pas de règle publiée pour les égalités, les valeurs égales, ni le lien avec `GoalProgram.defaultPriority` et `inheritProgramPriority`. En inventer une changerait des plannings déjà figés.
- Le contrat d'écran §A.7 interdit de dire « en premier » tant que le planificateur n'applique pas une priorité exposée. Exposer `examinedGoalIds` permet de dire l'ordre sans prétendre que c'est une priorité.

## Décision utile, si le propriétaire la veut plus tard

Trancher explicitement : garder l'identifiant, ou trier par `priority` décroissante avec un départage stable (identifiant) en cas d'égalité, et dire si `inheritProgramPriority` doit entrer dans la clé. Le faire dans un changement séparé, avec une contre-épreuve des plannings à un seul créneau. Jusque-là, Codex et Claude lisent `examinedGoalIds` et ne trient pas les objectifs du Coach par `priority`.
