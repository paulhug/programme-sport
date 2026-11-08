# Mission GLM n° 3 — un jumeau qui écoute le corps, se mesure à la réalité et propose

*Rédigé par Claude. Ta mission 2 est **acceptée et fusionnée** (97 tests verts, adaptateur du journal, atelier des futurs). Bravo. Les règles des missions 1 et 2 (autonomie, Git, sources, aucune invention, aucun verdict médical, tutoiement, lecture seule du journal) **restent toutes en vigueur**. C'est une grosse mission : prends le temps de la faire bien, étape par étape.*

---

## 1. Où tu travailles
- Nouvelle branche **`v2/jumeau-3-glm`**, depuis **`v2/programme-sport-v2` à jour**.
- Tu écris dans `physiology-v2/` et `programme-sport-v2/jumeau/` seulement. Tu **lis** `domain-model` et `engine-core` (notamment `HealthImportModel.kt` et `healtharchive/`) sans les modifier.
- Une PR vers `v2/programme-sport-v2`, que tu ne fusionnes pas. Tests avec `physiology-v2/run-tests.sh`.
- **Jamais** de lien avec la V1 ni avec l'application Android : aucun écran, aucun fichier hors de ces deux dossiers.

## 2. Partie A — les signaux du corps
Aujourd'hui, la récupération repose surtout sur les séances. On ajoute ce que la montre et le téléphone mesurent.
1. Lis les vrais types Santé (sommeil, fréquence cardiaque au repos, variabilité cardiaque, pas, éventuellement température ou saturation si les types existent). Étends l'adaptateur en lecture seule.
2. **Lignes de base personnelles** : pour chaque signal, la zone habituelle de la personne (moyenne glissante et dispersion, fenêtre sourcée, par exemple 7 jours contre 28 à 60 jours pour la variabilité cardiaque, Plews 2013, Buchheit 2014). On compare la personne **à elle-même**, jamais à une norme de population.
3. **Qualité de la donnée** : plusieurs sources pour la même nuit (montre et téléphone), nuits coupées, siestes, fuseaux horaires, mesure prise à une heure inhabituelle. Pour chaque cas : une règle écrite, un test, et en cas de doute la donnée est écartée et listée comme manquante.
4. **Fusion** : la récupération du jour combine charge, sommeil, fréquence au repos et variabilité. Chaque signal a un poids **explicable** (pas de boîte noire). Un signal absent baisse la confiance, il ne fait jamais deviner.
5. Tests : semaine normale, nuit très courte, fréquence au repos qui monte trois jours de suite, variabilité qui chute seule, montre oubliée deux jours, doublons montre et téléphone.

## 3. Partie B — se mesurer à la réalité (calibration personnelle)
Un jumeau honnête vérifie s'il avait raison.
1. Sur un historique de journal, **rejoue le jumeau jour par jour** sans regarder le futur, puis compare ce qu'il annonçait avec ce qui s'est passé : effort ressenti des séances suivantes, séances abandonnées, sommeil des nuits suivantes.
2. Calcule des **mesures d'accord simples et expliquées** (par exemple : « quand le jumeau disait "récupération basse", l'effort ressenti de la séance suivante était en moyenne 1,2 point plus haut »). Pas de score magique.
3. **Ajustement personnel prudent** : si l'historique est assez long (seuil écrit et justifié), les poids de la partie A peuvent s'ajuster à la personne, dans des bornes fixées à l'avance. En dessous du seuil, on garde les valeurs par défaut et on le dit.
4. Ajoute `programme-sport-v2/jumeau/CALIBRATION.md` : un historique de test de 12 semaines, ce que le jumeau annonçait, ce qui s'est passé, et ce qu'il en a appris, mot pour mot.

## 4. Partie C — proposer, pas ordonner
Le jumeau devient utile au quotidien.
1. Pour la prochaine séance prévue, il propose **une seule** des options suivantes : la garder telle quelle, la raccourcir, baisser l'intensité, l'échanger avec une séance plus douce de la semaine, ou la décaler d'un jour.
2. Chaque proposition dit **pourquoi**, en une ou deux phrases simples, avec les signaux qui l'expliquent : « Tu as dormi 5 h 10, contre 7 h 20 d'habitude, et ton cœur au repos est 6 battements au-dessus de ta zone. Garde ta séance, mais raccourcis-la d'un tiers. »
3. **La personne décide toujours.** Le texte ne dit jamais « tu dois », il ne parle jamais de maladie, de blessure ou de diagnostic. Si des signaux sortent très loin de la zone habituelle plusieurs jours de suite, il dit seulement : « Tes mesures sont inhabituelles depuis trois jours. Si tu ne te sens pas bien, parles-en à un professionnel de santé. »
4. Il tient compte de l'objectif de la personne s'il existe (une course à une date donnée) : une proposition ne doit jamais casser une semaine clé sans le dire.
5. Tests : chaque option déclenchée par un cas construit à la main, aucune option quand la confiance est trop basse (le jumeau dit alors qu'il ne sait pas), le message prudent après trois jours inhabituels.

## 5. Partie D — robustesse
1. Un historique de **trois ans** de journal synthétique : le calcul complet d'une journée reste rapide (seuil écrit dans `ETAT.md`, mesuré sur ton banc, pas sur un téléphone).
2. Journal vide, une seule séance, six mois sans rien, données qui reviennent : aucun plantage, des textes justes.
3. Mêmes entrées, même résultat, toujours (aucun aléa, aucune heure système cachée).

## 6. Ce que tu livres
- Le code et les tests des parties A à D, tous verts.
- `METHODES.md` complété (signaux, lignes de base, fusion, calibration, sources et limites).
- `EXEMPLES.md` complété avec deux journées qui utilisent les signaux du corps, `CALIBRATION.md`, et `PROPOSITIONS.md` : dix propositions types, mot pour mot, avec les signaux qui les déclenchent.
- `QUESTIONS.md` pour chaque décision prudente, `ETAT.md` à jour à chaque étape.

## 7. Ordre et fin
1. Partie A, avec ses tests.
2. Partie B et `CALIBRATION.md`.
3. Partie C et `PROPOSITIONS.md`.
4. Partie D.
5. La ligne de fin dans `ETAT.md` et la PR.

Pas de pause entre les étapes, et aucune question à personne. Si une information manque : la décision la plus prudente, une ligne dans `QUESTIONS.md`, et tu continues.
