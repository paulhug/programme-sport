# scap_pushup

**Guide animé — Pompes d'omoplates sur les genoux.** Statut : *fait* (lot L-CL-55).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/scap_pushup.json`
- **Cinématique** : `Lcl55GuideMotions.ScapPushup` / `rig3d.Lcl55Motions3D.ScapPushup3D`
- **Planches** : `scap_pushup-clair.png`, `scap_pushup-sombre.png`, `scap_pushup-vignette.png`

## Source

- **A Human Web — *Scapular Push-Ups (Push-Up Plus)*** — https://www.ahumanweb.com/training/how-to-do-scapular-push-ups — « keep your elbows straight and let your chest sink a little between your shoulder blades so they come towards each other », « push the floor away: spread your shoulder blades around your ribs so your upper back rises a few centimetres », « **Your elbows never bend** », « move to your knees ».
- **Life in Motion Livonia — *Scapular Push-Up | Serratus Anterior Activation*** — https://lifeinmotionlivonia.com/rehab-library/scapular-push-up/ — « Quadruped Scapular Push-Up: move to a hands-and-knees position with hands directly under the shoulders. Keep the elbows straight and allow the chest to drop as the shoulder blades come together, then press up and drive the blades apart », « Any elbow bend shifts the work away from the scapular stabilizers and toward the triceps and chest ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | À quatre pattes, mains sous les épaules, genoux au sol, bras tendus. | coude à **179,7°** — le bras est tendu ; épaule à 609 mm du sol ; genou à 83 mm du sol ; cheville à 67 mm |
| **0,45 — Descente** | Le thorax descend à peine entre les épaules, les bras restent tendus. | coude toujours à 179,7° ; épaule à 582 mm — le thorax descend de 27 mm ; bras à **18,9°** de la verticale (5..45) ; genou à 79 mm du sol |
| **0,75 — Poussée** | Le sol est repoussé, les omoplates s'écartent. | épaule à 567 mm (descente totale de 42 mm) ; poitrine à **477,6 mm** du sol (420..700) ; coude à 179,7° |
| **1,00 — Retour** | Le thorax remonte, les bras restent tendus. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | à quatre pattes, mains sous les épaules, genoux et tibias sur le tapis, bras tendus, le corps pivote autour des mains plantées |
| Le mouvement progresse | 4 images : l'épaule descend de 609 mm à 567 mm du sol (42 mm), les hanches suivent, les genoux glissent sur le tapis |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les bras ne plient pas » → coude à 179,7° et bras à 18,9° de la verticale ; « le thorax descend à peine » → poitrine à 477,6 mm ; « les genoux restent au sol » → 79,2 mm du sol |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : on fait une pompe, les coudes plient et le corps descend en bloc — déplacement maximal de **123,4** unités.
- `SAGGING_HIPS` : le bassin s'affaisse entre les mains et les genoux — déplacement maximal de **98,1** unités.
- `HEAD_FORWARD_CHIN` : le menton part, la nuque prend le relais — déplacement maximal de **19,4** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> scap_pushup`
