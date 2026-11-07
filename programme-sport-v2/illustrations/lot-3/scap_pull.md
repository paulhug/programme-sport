# scap_pull

**Guide animé — scap_pull.** Statut : *fait* (lot 3).

- **Modèle copié** : Traction scapulaire — modèle : `PullUp` (même suspension à la barre, mais les bras ne plient pas).
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/scap_pull.json`
- **Planches** : `scap_pull-clair.png`, `scap_pull-sombre.png`, `scap_pull-vignette.png`

## Source

- **Prinold JAI, Bull AMJ — *J Sci Med Sport* 2016;19(8):629–635** — https://pmc.ncbi.nlm.nih.gov/articles/PMC4916995/ — course scapulaire de 22° en prise pronation à largeur d'épaules (17° en supination, 10° en prise large) ; une prise large place le bras à 90° d'abduction avec 45° de rotation externe.
- **Exel J, et al. — *Front Sports Act Living* 2023;5:1251089** — https://pubmed.ncbi.nlm.nih.gov/37927449/ — l'extension complète du coude (0°) minimise le moment de flexion d'épaule par rapport à un coude fléchi à 90° ou 135°.
- **Ganderton C & Warby S — *The Conversation*, 21 avril 2023** — https://www.swinburne.edu.au/news/2023/04/what-are-dead-hangs-what-are-the-shoulder-pain-risks-and-how-do-i-do-them-safely/ — commencer par des prises de 10 s, ne pas se laisser trop fatiguer, garder un tonus actif des épaules.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Suspension active** | Bras presque tendus, épaules engagées, corps immobile sous la barre. | tronc 0,4° de la verticale ; coude 180° (extension complète) ; genou 168° ; cheville à 286 mm du sol ; corps aligné sur 1,7 mm |
| **0,35 — Épaules abaissées** | Les épaules s'éloignent des oreilles, le corps monte de quelques centimètres. | le corps monte de 12 mm ; le coude reste tendu (160°) |
| **0,70 — Bas** | Omoplates basses, coudes toujours tendus. | le corps monte de 25 mm ; coude 142° ; l'amplitude reste sous 35 mm de course |
| **1,00 — Retour** | Les épaules remontent sous contrôle, sans chute. | coude 125° ; corps revenu à la hauteur de départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | bras presque tendus sur tout le mouvement ; corps aligné sous la barre ; pieds suspendus (cheville à 286 mm du sol) |
| Le mouvement progresse | 3 images : le corps monte puis redescend de 34 mm, les épaules baissent et remontent |
| Matériel | barre fixe murale, entièrement dans le cadre ; le sol dessiné plus bas sert de repère |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « suspension active » → corps aligné à 1,7 mm ; « pieds hors sol » → cheville à 225 mm ; « coudes tendus » → coude 180° |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Épaules passives remontées sous la barre (`HEAD_DROPPED`) : posture dessinée en rouge, la tête et les épaules changent de place.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les tests d'admission passent : `Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues` (les trois
consignes mesurées de ce guide sont dans leurs bornes), `candidateDeclaredFaultsAreDrawableAndDiffer`
(l'erreur dessinée est déplacée de plus de 12 unités), `CandidateGuides3DTest` (os, symétrie,
amplitude des articulations sur toute la répétition) et `Lcl46GuidesTest` (cohérence des candidats).

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> <id>`
