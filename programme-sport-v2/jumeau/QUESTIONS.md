# Décisions prudentes (information manquante → choix le plus prudent)

*Une ligne par décision, comme demandé par la mission (PROMPT-GLM §1).*

1. TRIMP écarté : le journal n'a ni FC max, ni FC de repos déclarées, ni sexe — TRIMP serait toujours inconnu ; sRPE seule (METHODES §1).
2. RPE de séance absent → charge inconnue ; pas de dérivation depuis les RPE/RIR de séries (méthode non sourcée).
3. Durée de séance = durée d'effort mesurée si présente, sinon durée déclarée ; aucune des deux → charge inconnue.
4. Séances comptées pour la charge : terminées et partielles ; planifiées, proposées, annulées, abandonnées et en cours exclues.
5. Un jour sans séance compte comme charge 0 (hypothèse du journal complet) ; un jour avec séance à charge inconnue n'est ni 0 ni deviné : EWMA sans impulsion, jour marqué inconnu, confiance réduite.
6. Fenêtres 7/42 jours demandées par la mission ; EWMA (Murray 2017) plutôt que moyenne fenêtrée ; forme publiée seulement avec ≥ 28 jours d'historique et ≥ 5 séances connues sur 42 jours.
7. La veille du jour évalué est le dernier jour de charge (lecture du matin, avant la séance du jour).
8. Équilibre relatif publié seulement si la forme dépasse 50 UA (Impellizzeri 2020 : ratio trompeur à faible volume).
9. Références santé : 28 jours excluant le jour même, exploitables à partir de 14 jours distincts ; HRV en ln(ms).
10. Une seule mesure santé le matin ne suffit pas pour un état du jour : il en faut au moins deux (une seule est citée sans conclure).
11. Bornes d'admission : FCR 30–150 bpm, RMSSD 5–300 ms, sommeil 10 min–24 h, RPE 0–10, durée ≤ 24 h (hors bornes = écartée, jamais remplacée).
12. La FC moyenne de séance est acceptée en entrée mais non utilisée par sRPE ; réservée à un futur TRIMP documenté.
13. Pas d'adaptateur journal → moteur dans ce lot : le moteur définit ses entrées propres (branchement applicatif futur, PROMPT-GLM §3).
14. Plusieurs nuits le même jour de réveil : la plus longue est retenue (la nuit principale).
15. Plusieurs mesures Santé le même matin : moyenne des valeurs valides du jour.
16. Le verdict « alléger » sur la charge (équilibre > +50 %) exige que la charge habituelle dépasse 50 UA : à plus faible volume, seule la différence en UA est publiée (Impellizzeri 2020).

## Mission 2

17. Sommeil du journal V1 : agrégats journaliers découpés à minuit (`sleep`, heures) — une nuit complète indexée par son réveil n'en est pas reconstruisible de façon sûre (sieste, coucher après minuit) ; ignoré et listé, jamais reconstruit.
18. Résultats de tests (`test`) : le score ne se traduit pas en charge (durée absente ; la séance de test enregistrée porte déjà la charge quand elle existe) ; ignorés et listés.
19. Jour civil des activités : règle du journal, reprise telle quelle via `ActivityCivilTime` (sorties Outdoor historiques sans fuseau connu : fuseau d'affichage fourni par l'appelant).
20. Deux activités du même effort (séance guidée + import Health Connect gardés séparés par choix) : les deux comptent — le journal visible est la vérité de l'utilisateur, l'adaptateur ne déduplique pas à sa place.
21. Dépendance à `engine-core` ajoutée pour lire le journal (`Journal.visible`, `ActivityCivilTime`), lecture seule, autorisée par PROMPT-GLM §4.2.

## Mission 2, partie B (atelier des futurs)

22. Fourchette d'adhérence : optimiste = toutes les séances ; prudente = trois séances sur quatre (une sur quatre sautée) — règle du prototype expliquée, pas une probabilité sourcée.
23. Horizon : 4 à 16 semaines ; hors bornes ou équilibre de départ inconnu, aucune projection.
24. Confiance d'une projection : celle de l'équilibre de départ, −1 cran par tranche de 4 semaines au-delà de 4, plancher « basse ».
25. Semaines « au-dessus de +50 % » comptées sur les jours (une semaine compte dès qu'un jour dépasse) : les points hebdomadaires tombent au creux de l'aiguë et sous-estimeraient les pics.
26. Le rebond après semaine allégée (l'aiguë remonte plus vite que la chronique) est un comportement du modèle EWMA, montré tel quel, jamais corrigé pour raconter autre chose.

## Mission 3

27. Température et saturation : aucun writer du journal V1 ne les produit (sleep/rhr/hrv/steps/weight seulement) → non intégrées, notées ici.
28. Pas : mesurés avec zone habituelle personnelle, mais hors de la fusion — ils mesurent l'activité quotidienne globale, pas la récupération ; ils contextualisent.
29. Nuits multiples pour le même réveil : la plus longue est la nuit principale ; segment < 3 h = sieste écartée ; deux mesures à < 30 % d'écart = probable doublon de sources (montre/téléphone), la plus longue fait foi.
30. Heure de mesure inhabituelle : > 3 h de l'heure habituelle (médiane des heures de référence) → mesure écartée et listée ; heure inconnue acceptée.
31. VFC : moyenne 7 jours de ln(RMSSD), exigence ≥ 5 jours mesurés sur 7 (Plews 2014), contre zone 28 jours (dans la fourchette 28–60).
32. Fusion : poids égaux par défaut (25 % chacun), vote de la charge = équilibre relatif borné (fitness − fatigue, Morton 1990), seuils d'état ±0,35 ; ajustement personnel borné [0,5 ; 2]× par la calibration.
33. Vote de charge à pente large (vote plein à ±100 % d'écart, pas ±50 %) : l'équilibre quotidien oscille au rythme des séances et une veille de séance n'est pas de la fatigue.
34. Calibration, seuils : ≥ 84 jours d'historique, ≥ 24 séances à charge connue, ≥ 30 matins évaluables ; en dessous, défauts gardés et dits.
35. Discrimination d'un signal : effort vécu après les matins « contre » vs tous les autres (≥ 5 de chaque côté) ; 1 point d'écart = +25 % de poids, bornes [0,5 ; 2]× défaut, renormalisation à total constant.
36. La réalité du rejeu inclut les séances abandonnées (terminée/écourtée/abandonnée) ; l'annonce, elle, ne compte que les séances réalisées.
37. Propositions : une seule option par séance ; en semaine clé (≤ 14 jours avant une échéance déclarée), échanger et décaler sont interdits et remplacés par raccourcir/baisser, avec mention explicite.
38. Message prudent exact du prompt dès 3 jours consécutifs hors zone ; il accompagne toute option sans en changer le sens.
39. « Raccourcir » = raccourcir d'un tiers ; « baisser l'intensité » ne quantifie pas l'effort (le jumeau ne connaît pas toujours le RPE prévu).
40. Une donnée du jour écartée par la qualité (heure inhabituelle) ne vote pas dans la fusion, même si la lecture du matin (mission 1) aurait pu l'utiliser.
41. Seuils de robustesse mesurés sur le banc JVM (voir ETAT.md) : évaluation complète d'une journée sur trois ans ≈ 6–8 ms ; calibration complète (rejeu d'un an) ≈ 7 s. Le moteur lui-même reste sans horloge : la mesure vit dans les tests.
