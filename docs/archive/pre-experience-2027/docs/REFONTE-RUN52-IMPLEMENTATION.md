> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/REFONTE-RUN52-IMPLEMENTATION.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `8cac44ea2e3a1974daa5ab823a7db30014565070`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/REFONTE-RUN52-IMPLEMENTATION.md), pas depuis ce dossier d’archive.

---

# Run52 — matrice de reprise de l’implémentation

Mandat : [REFONTE-TOTALE-RUN52](REFONTE-TOTALE-RUN52.md). Source finale de la bêta :
`05d18d33dc2baf83b0e67009f6b9211836bd8191`. Refonte intégrée, **1772 cas locaux puis
1772 tests CI verts, dont 644 UI, sans échec/erreur/ignoré**. Unique Run52 `37238080713`
réussi dès la tentative 1 ; APK 0.45.0 / 55 signé, téléchargé et vérifié. SDK réinstallé après
accord explicite ; pointeur Samsung neutralisé après lecture. Aucune micro-bêta.

La matrice ci-dessous conserve les axes de validation qui ont guidé le gate : les suites JVM,
Android/Robolectric et rendus synthétiques ont été exécutés. Leur validation physique reste
ouverte. Voir [gate final](samsung-health/GATE-FINAL-RUN52.md) et
[recette utilisateur](samsung-health/RECETTE-RUN52.md). Les checkpoints en fin de document sont historiques.

| Surface | État réel | Validation restant à consolider |
|---|---|---|
| Navigation | Cinq espaces ; destinations anciennes par hubs/recherche, 19 parcours ciblés passent | Suite historique complète, retour/rotation et grands caractères |
| Aujourd’hui | Résumé compact, détails de semaine tactiles, séance moteur, récent/cap et personnalisation | Contrôle final de la hiérarchie sur écran peuplé et vide |
| Entraînement | Séance, pourquoi, quatre suivantes, programmes/Outdoor/exercices/historique | Pause/reprise, charges/PDC/RPE-RIR/allures dans le gate |
| Santé | Familles à partir des sources réelles ; favoris ordonnés ; recherche dans toute l’archive et dates explicites | Grandes archives, tous les types non scalaires via le lecteur détaillé, erreurs/reprise |
| Détail | Périodes, comparaison explicable, abscisse source, rendu réduit, valeurs exactes et source du point touché | Contrôle transversal des exclusions, unités et sources ; pas de faux score |
| Progrès | Synthèse, endurance comparable, force, objectifs, corps, tests, calendrier, distribution, journal filtré | Parcours comparatifs et corrections historiques dans le gate |
| Outdoor | Boucle/A→B/Trek ; ordre/poignée/inversion ; tronçons validés/cache borné/reprise ; relief segmenté | Boucles avec et sans retours volontaires, profils, GPX, cartes hors ligne dans le gate |
| Assistant | Choix facultatif objectif/activité/période ; preuve moteur et citation ; recherche/reprise/partage | Multitour général, capacité Samsung, mémoire et confirmations dans le gate |
| Design | Thèmes partagés, chiffres/hiérarchie, anneau/barres/courbes/calendrier/distributions et tableaux ; transitions 240 ms avec réduction système | Derniers rendus 360/411 dp, grands caractères et contrat complet des dix missions |

## Missions et preuves

1. Semaine : anneau des jours enregistrés, durées connues et barres quotidiennes ; accès aux valeurs
   exactes, absence de durée distincte de zéro. Rendu réel clair/sombre.
2. Sommeil sur trois mois : test `HealthProductJourneyTest`, durée fournie par la source,
   point tactile, comparaison et source ; aucune enveloppe temporelle transformée en sommeil.
3. Vélo de mars : le même test retrouve mars 2024 alors que l’import date d’octobre 2026.
   Date source avec année, recherche avant pagination ; l’enregistrement brut est comparé inchangé.
4. Course récente/meilleure : la nouvelle synthèse utilise `EnduranceProgress` existant et sa
   comparabilité ±5 % et contexte ; consolider dans les suites historiques.
5. Trek public demandé : cinq réponses IGN collectées le 4 octobre 2026, contrôlées par le code
   du produit : 51796 m / 5339 points. Test `RoutePublicTrekTest`, même géométrie, ordre, cinq appels
   puis zéro rappel des bons tronçons. Altitudes non collectées dans ce probe et non inventées.
6. Boucles : tests existants de `RouteQuality` conservés ; critères physiques Run51 restent ouverts.
7. Force : accès direct au comparateur existant, charge/matériel/convention conservés séparément.
8. Pourquoi cette séance : bouton explicite et raisons du moteur, testé via le vrai hub.
9. Capacité Samsung : réponse déterministe courte préexistante Run52 conservée ; test moteur à
   garder dans le gate, pas une preuve d’accès aux données privées de l’appareil.
10. Général multitour : socle Run52 sélectif conservé. Aucun contexte joint par défaut ; un contexte
    choisi est enregistré dans le seul tour concerné et ne constitue pas une écriture métier.

## Intégrité et limites

- `health-browse-4` reste un index dérivé SQLCipher, réindexé par page, sans réécriture des octets
  sources ; le test de migration ancien index → nouveaux résumés compare les originaux.
- Lecture annulable et bornée. Au plafond (2000 résumés/jour, 20000 valeurs, 10000 épisodes), aucun
  total partiel rassurant. Le lecteur complet reste joignable, y compris après une erreur.
- Recherche source/appareil/date/sport à tous les âges ; dates explicites réduisent la fenêtre
  SQL. Une date d’import n’est jamais une date d’observation.
- Valeurs et comparaisons séparées par métrique/unité/canal/application/appareil. Les exclusions
  réutilisent les mêmes identités de points que le détail existant.
- Réduction graphique : 320 sommets au maximum, extrêmes et lacunes conservés ; tableau et
  calculs emploient les observations exactes. Les graphiques ne remplacent aucune donnée absente.
- Les résultats et captures sont des preuves locales sur données SYNTHETIC ou cartographie
  publique. Pas de CI Run52, APK signé, Galaxy ou validation utilisateur à ce stade.

## Gate local final

Les 1772 cas consolidés couvrent toutes les suites (644 UI) ; aucune suite/cas ignoré. Les échecs
initiaux, corrections et résultat composé sont conservés dans `docs/evidence/run52-product/`.
Les dix missions ont leur couverture locale décrite ci-dessus et leur recette physique en
[RECETTE-RUN52](samsung-health/RECETTE-RUN52.md). Le dernier contrôle conserve aussi une période
historique vide et le volet Sources après recréation. Les colonnes de consolidation du tableau
ci-dessus décrivent les risques contrôlés dans ce gate ; leurs dimensions matérielles restent
à recetter sur Galaxy.

## Suite exacte

1. Revue 360 dp / 130 % passée : résumé d’accueil compact et navigation complète en deux rangées.
   Les captures et assertions des glyphes sont dans `Run52ProductShellTest`. Consolider les dix missions.
2. Gate local terminé : passage complet, corrections groupées et contrôles concernés verts.
   Ne pas le recommencer pour la documentation.
3. Inclure les nouvelles suites Run52 dans le gate CI, version cohérente, push et unique
   `build-preview.yml` SHA exact / `publish_release=false`. Signature et contrôles historiques,
   SDK privé seulement pendant l’action, neutralisation du pointeur après vérification.

Commandes et runtime sont en tête de HANDOFF. Preuves ciblées : `docs/evidence/run52-product/`.
