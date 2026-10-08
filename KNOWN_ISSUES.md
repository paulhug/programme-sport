# Défauts et validations ouvertes — 8 octobre 2026

Source : **retour physique 0.46 fourni par le propriétaire dans la demande de réorganisation**. Ce registre ne prétend ni connaître les causes ni disposer de traces privées détaillées. Les corrections ultérieures exigent des contre-épreuves sur le chemin réel ; CI verte ≠ défaut physique réfuté.

| ID / constat ouvert | Garantie de résolution / prochaine preuve |
| --- | --- |
| P46-01 · Pinch Outdoor à restaurer | Zoom dans les deux sens sur MapLibre réel, offline/online, carte intégrée/plein écran ; pas de point ajouté ni scroll parent absorbant les deux doigts. Le `MapGestureTest` actuel utilise le secours Robolectric, pas le GPU natif. |
| P46-02 · Scroll excessivement sensible | Arbitrage scroll/pan/drag/pinch, seuils et inertie utilisables à une main ; pas de sélection accidentelle. Mesurer les surfaces touchées avant attribution à un composant. |
| P46-03 · Étapes Outdoor à modifier/supprimer/réordonner | Actions visibles et alternatives accessibles au drag ; ordre/IDs conservés, recalcul annoncé, géométrie périmée non présentée comme valide, annulation sûre. Des tests existent ; cela ne prouve pas la praticabilité du parcours physique. |
| P46-04 · Reprise Assistant après plusieurs jours | Même fil, historique et contexte pertinent, nouveau jour traité comme nouveau contexte temporel ; cold start/process death/runtime relancé sans perte ni réponses anciennes présentées comme actuelles. |
| P46-05 · Assistant encore trop sports-first | Questions ordinaires, reprise de sujet non sportif, contexte volontaire ; aucun détour automatique vers santé/entraînement ni action non demandée. Mesurer avec le modèle réel. |
| P46-06 · Durées non humaines/globalement incohérentes | Formatter commun contextualisé : `1 h 05 min`, `45 s`, allure `5:30/km`, absence explicite ; aucune altération de précision stockée ou des calculs. Auditer toutes surfaces. |
| P46-07 · Portée `FLAG_SECURE` à auditer | Matrice verrou/santé/conversation/écran ordinaire/dialogue/retour/process death ; vérifier capture réelle. Maintenir confidentialité et révocation des propriétaires de fenêtre ; ne pas bloquer tout par défaut. |
| P46-08 · Santé trop lente | Temps ouverture/filtrage/drill-down/retour, mémoire et coût recalcul sur archive réelle volumineuse ; pas de lecture bloquante, pas de réduction d’historique ni faux total pour masquer la lenteur. |
| P46-09 · Refonte trop proche de l’ancienne | Reconstruction des interactions/hiérarchie/navigation ; comparer parcours complets, pas seulement une nouvelle palette. |
| P46-10 · Manque d’interactivité, animation, profondeur, « wow » | Prototype vivant puis comportement réel ; transitions continues, états actifs, haptique utile, réduction des animations et accessibilité. Aucun embellissement trompeur de données. |

## Garanties anciennes encore à confirmer physiquement

Run50 a validé physiquement inspection de points et pause/reprise ; elles sont des non-régressions, pas une validation physique globale de la 0.46. Archives privées/dates source, IPC Samsung/HC, restauration additive/Keystore/WAL, mort réelle du processus, GPS/batterie/GPU, lisibilité offline et praticabilité sur terrain restent ouverts lorsqu’aucune nouvelle observation ne les confirme. Ne pas transférer une validation de fixture à une archive privée.

Références Figma/Samsung dans `docs/design-v2` : corruption/troncature déjà constatée avant ce lot, pas réparée ici. Les chemins joints à la conversation sont absents du runtime ; aucune image nouvelle inspectée ou reconstituée. [Direction textuelle durable](docs/VISUAL-DIRECTION-2027.md), sans blocage Figma. Le défaut demeure une limite de preuves, pas une excuse pour figer la refonte.

Claude `738cb488` : cinq exercices 2027 seulement, illustrations non relues professionnellement, coût Compose/Galaxy inconnu, confiance terrain fondée sur sources inégales et seuils à calibrer, persistance des signalements non livrée. Ses corrections index/navigation et chiffres sont rapportés, pas revérifiés ni intégrés ici.

## Résolu ou historique

**SUPERSEDED** comme blocages actuels : transfert APK Run57, licence SDK déjà autorisée, ancien quota Free, incidents Run53/55/56 corrigés pour Run57. Les preuves restent dans [l’archive intégrale](docs/archive/pre-experience-2027/KNOWN_ISSUES.md) et `docs/evidence/`. Le lot actuel ne ferme aucun défaut produit ; aucune nouvelle APK, aucun test applicatif ni gate CI.
