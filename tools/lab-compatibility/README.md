# Banc d'intégration des candidats

Hors produit : aucun snapshot candidat ne participe à un sourceSet de l'application.
Les fichiers de `candidates.json` sont des copies exactes de blobs GitHub du laboratoire.
`review.py` les vérifie, compile séparément SPORT/Outdoor et collecte les invariants/JUnit.

Sur un checkout Work **complet**, outillage et SDK déjà préparés :

```sh
./gradlew -I tools/lab-compatibility/review.init.gradle :engine-core:reviewLabContracts --dependency-verification=strict --max-workers=2 --no-daemon --no-build-cache --console=plain
```

Cette entrée Gradle est préparée, **non exécutée dans la reprise J** faute de SDK local.
J a utilisé directement K2JVMCompiler 2.4.20 et son plugin sérialisation sur les sources
Work exactes (174 fichiers au manifeste, 164 Kotlin), puis fourni leurs classpaths à
`review.py`. Les jars et POM compiler sont vérifiés par le metadata courant, sans nouvelle
dépendance ni écriture de locks. [Compilation et reçus](../../docs/evidence/resume-2027-20261011/J-LAB-REVIEW.md).

Le runner réalise une collecte : **exit 0 ≠ adoption**. Lire le JSON, notamment
`groups.sport.fixture.violations` et les failures JUnit. Les 23 violations J restent visibles.
Aucune CI nouvelle ni micro-APK pour ce banc.

`run.py` conserve le banc D historique. Sa fixture Outdoor compte maintenant les défauts
effectivement présents ; elle ne force plus « 4 défauts » lorsqu'un correctif les résout.
Ne pas refaire les anciennes sources déjà prouvées pour produire un nouveau compte.

Pour un nouveau candidat : revérifier HEAD/PR, lire son contrat, actualiser les copies exactes
et leurs blobs, puis exécuter seulement la qualification nécessaire. Conserver les anciens reçus.
Un résultat JVM ne devient jamais un résultat Robolectric/ART/appareil/Galaxy.

## Stockage des lieux — L

`place-candidates.json` fixe les 25 blobs Grok 241a983 et ressources publiques.
`review_place.py` compile séparément les candidats et collecte les quatre invariants / suites JUnit.
Fournir `--java`, `--compiler-classpath`, `--runtime-classpath` (classes Work incluses),
`--junit-classpath`, `--work-compiled-sha`, `--output`. Tous les jars sont vérifiés par le metadata.
Sans `--retry-failures`, il exécute les deux suites entières ; avec ce paramètre, il rejoue
uniquement les méthodes échouées du reçu initial au même SHA, garde les invariants acquis et
trace le reçu. Il ne faut pas utiliser le mode de reprise pour un candidat différent.
Le répertoire module et les ressources sont fixés explicitement ; les données IGN/OSM/GeoNames
sont les fixtures publiques déjà publiées au laboratoire, aucun réseau demandé par le banc.
[Reçus L](../../docs/evidence/resume-2027-20261011/L-PLACE-REVIEW.md) : 15 cas distincts verts,
mais trois violations de stockage bloquent l’adoption. Un collecteur terminé n’est pas un gate vert.
