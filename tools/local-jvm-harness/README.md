# Banc local JVM — modules Kotlin purs, sans Gradle ni SDK Android

Cet environnement de développement ne peut pas exécuter le gate Gradle : `dl.google.com`
(artefacts AGP/androidx) et `downloads.gradle.org` (distribution Gradle 9.6.0) sont refusés par
la politique d'égress. Maven Central, lui, est accessible.

`domain-model`, `content` et `engine-core` étant du Kotlin/JVM pur (kotlinx-serialization +
JUnit uniquement), ils se compilent et s'exécutent hors Gradle avec `kotlin-compiler-embeddable`.
Cela donne une boucle de vérification locale d'une dizaine de secondes sur toute la couche
moteur, au lieu d'attendre un run CI par hypothèse.

```sh
./fetch.sh   # télécharge les jars depuis Maven Central (une fois)
./build.sh   # compile les 3 modules + leurs tests, avec les mêmes frontières de module que Gradle
./test.sh    # exécute les suites JUnit
```

Le classpath reproduit **exactement** ce que chaque module déclare dans son `build.gradle.kts`
— kotlin-stdlib et kotlinx-serialization, rien d'autre. Ne jamais y ajouter une bibliothèque « pour
que ça compile » : une version antérieure incluait kotlinx-coroutines, ce qui a laissé passer une
référence non déclarée que le build signé a rejetée (run 35510192339). Le banc doit être au moins
aussi strict que Gradle, jamais plus permissif.

Limites, à ne jamais présenter autrement :
- **`app-ui` n'est pas couvert** : Compose/Robolectric exigent le SDK Android. Le gate CI reste
  la seule validation de cette couche.
- Ce banc ne remplace ni `validate-cycle.yml`, ni Lint, ni les audits de dépendances, ni la
  recette physique.
- Les frontières de module et `-Xfriend-paths` reproduisent le découpage Gradle, pour que la
  visibilité `internal` et les règles de smart-cast se comportent comme en CI.
