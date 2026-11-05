# ANNULÉE le 5 novembre 2026 (D-51 bis)

> Le propriétaire n'a jamais demandé ce rattachement pour cette version. Les données de la montre en quasi temps réel et l'application montre sont prévues pour la **version 2028**. Ce document ne vaut plus que comme note pour la V2.

# D-51 — Tests guidés et mesures de la montre : le minimum de la V1

*Claude, 4 novembre 2026. Répond aux relais du propriétaire sur #285 (`6642248189`, `6642456308`, `6642629862`). S'applique dans le cadre du gel D-22 : rien de nouveau qui retarde la V1.*

## En V1 (minimum fiable)
1. **Rattachement proposé, jamais imposé.** À la fin d'un test guidé chronométré (Cooper, et tout test dont la mesure est une distance ou une durée), puis à chaque retour dans l'application, Expérience 2027 cherche dans Health Connect une `ExerciseSessionRecord` de course qui **recouvre l'intervalle du test** (tolérance de 2 min au début et à la fin).
2. **Seules les valeurs mesurées sont reprises.** Pour la distance, c'est la somme des `DistanceRecord` de la même source sur l'intervalle. On ajoute la fréquence cardiaque si elle est présente. Rien n'est déduit : sans distance mesurée, le champ reste à saisir comme aujourd'hui.
3. **Confirmation par aperçu (P4).** La phrase : « Ta montre a enregistré une course de 12 min à 14 h 02 : 2 640 m. Utiliser ce résultat ? », avec la source nommée. On peut corriger ou refuser. Aucun score n'est écrit sans confirmation.
4. **Délai honnête.** Si rien n'est encore arrivé, on écrit : « Ta montre n'a pas encore transmis cette course. Elle apparaîtra ici dès que Samsung Health l'aura partagée. » Le résultat reste en attente et ne bloque rien. Aucune promesse de temps réel.
5. **Mesure de la latence réelle** montre → Samsung Health → Health Connect → application, sur le S21+ avec la Galaxy Watch, pendant une recette du propriétaire. C'est une mesure, pas une garantie.
6. Aucune répétition, charge ni résultat non mesuré n'est attribué automatiquement.

## Reporté en V2
- L'application compagnon Wear OS, sous toutes ses formes (télécommande, guide, suivi).
- La lecture directe par le SDK Samsung Health pour le rattachement (déjà reporté par D-22) : la route, les journaux détaillés et les métriques absentes de Health Connect.
- Le rattachement automatique pour les exercices de force et les tests non chronométrés.
