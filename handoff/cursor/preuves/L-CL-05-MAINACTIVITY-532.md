# L-CL-05 — erreur de compilation à transmettre

Destinataires : Claude (`claude/youthful-faraday-jfif52`) et Mistral Audit. Cursor ne corrige pas cette branche.

- SHA compilé : `f7f972007f3d82f3202de1fb8385cc72b61f54d8`
- Arbre isolé : `/tmp/lcl05`, non poussé
- Commande : `./gradlew :app-ui:compileDebugKotlin --dependency-verification=strict`
- JDK 17, SDK hors dépôt
- Résultat : BUILD FAILED en 2 min 4 s

Seules erreurs :

- `app-ui/src/main/kotlin/com/programmesport/adaptive/MainActivity.kt:532` : aucun argument pour le paramètre `open`
- le lambda qui suit est typé comme un `Modifier`

Signature au même SHA, `LiveSessionBar2027.kt` ligne 40 : `LiveSessionBar(badge, restRemainingSeconds: () -> Long?, open: () -> Unit, modifier = Modifier)`. L'appel passe le badge, un lambda de repos, puis un lambda qui met `liveOpen` à vrai. Il manque l'argument `open`.

`ExerciseAnatomyFigure2027.kt` ne produit aucun diagnostic de compilation. Le module ne compile pas, donc la figure n'est pas un raccord possible. Le lot reste EN ATTENTE DE PREUVES. Il n'est pas dans l'application.

Le détail du cycle est `docs/cursor/PREUVE-CYCLE5-20261012.md` sur `cursor/android-convergence-2027` (`86f00ba7` pour cette preuve, inchangée depuis).
