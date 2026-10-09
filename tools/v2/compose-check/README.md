# Banc Compose local (Claude)

Un environnement sans SDK Android ni Google Maven ne peut pas compiler `:app-ui`. Ce banc réduit
l'écart **sans le prétendre comblé** : il utilise Compose Multiplatform *desktop*, publié en entier
sur Maven Central, et des stubs Android minimaux. Rien n'est téléchargé depuis Google Maven ; aucune
règle réseau n'est contournée.

```sh
tools/v2/compose-check/compose-check.sh fetch            # une fois : jars CMP desktop + plugin Compose 2.4.20
tools/v2/compose-check/compose-check.sh types            # types des sources Santé 2027 (CMP 1.7.3)
tools/v2/compose-check/compose-check.sh journeys         # Health2027JourneyTest sur Compose desktop
tools/v2/compose-check/compose-check.sh render <dossier> [light|dark]   # captures des vrais écrans
```

## Ce que chaque commande prouve

| Commande | Prouve | Ne prouve pas |
| --- | --- | --- |
| `types` | Les sources Compose compilent contre l'API Compose (CMP 1.7.3) : noms, paramètres, types, portées, imports. | La compilation Android réelle (BOM 2026.09, Material3 récent, AGP, R8), les ressources. |
| `journeys` | Les parcours `Health2027JourneyTest` passent sur le vrai code Compose et les **vrais lecteurs de Work** (`readDashboard`, fenêtres fines, agrégats) au-dessus d'une archive en mémoire. | Robolectric, SQLCipher, le schéma réel, Galaxy. Work exécute ces parcours sur la vraie base de test. |
| `render` | Rendu Skia des vrais écrans Santé 2027 (thèmes clair et sombre) sur une archive **SYNTHÉTIQUE** au format Health Connect / Samsung. | Polices, densité et rendu d'un téléphone ; performance (JVM de développement). |

## Limites connues, assumées

- `journeys` et `render` utilisent CMP **1.5.12** : c'est la dernière version desktop dont tout le
  graphe est sur Maven Central (à partir de 1.6, `androidx.collection` vient de Google Maven).
  Deux cales s'y ajoutent (`stubs15/`) : `HorizontalDivider` (Material3 1.2) et un propriétaire de
  cycle de vie jamais au premier plan ; `SportColors` y est copié sans les rôles `surfaceContainer*`.
- `stubs/AppUi.kt` reprend **les signatures exactes** de composants d'app-ui non compilables ici
  (`Page`, `FormDialog`, couverture, épisodes, enregistrement original). Une signature qui change dans
  app-ui doit y être reportée ; le banc échoue alors bruyamment plutôt que de mentir.
- `stubs/DataLocal.kt` est une archive **en mémoire** avec les mêmes règles de fenêtre que les
  requêtes réelles et la projection compacte des vues de synthèse (`HealthBrowseProjection.compact`).
  Ce n'est ni SQLCipher, ni le schéma, ni ses limites de pages.
- `tstubs/` remplace Robolectric par JUnit et les fixtures samsungTest par leur équivalent en
  mémoire (mêmes signatures, `EpisodeFixtures.record` recopié).
- Aucun résultat de ce banc n'est une mesure Galaxy, ni une validation de gate, d'APK ou de CI.
