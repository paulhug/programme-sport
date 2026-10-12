# Lot 4 — fichier temporaire abandonné dans le cache carte

Branche : `cursor/android-convergence-2027`.
Parent : `97a1c45fc0543f4658594e5d2284623a44326873` (lot 3).
Work lu : `chatgpt/samsung-health-android-043` `8067b7dce871ca5a723c4ed000cacc1e749b0a9d`.
Aucune APK n’est produite, signée ou publiée. Aucune fusion.

## Défaut

`MapDiskCache.write` crée `cache-*.tmp` puis le renomme. Un arrêt entre les deux laisse ce fichier. Il n’est pas une tuile : les clés sont un SHA-256 ou `couche-z-x-y.png`. Au remplacement suivant, il compte dans `maxEntries`. Sur un cache plein, le voisin le plus ancien est évincé.

Contre-épreuve rouge, avant correction, `anAbandonedTemporaryFileDoesNotEvictANeighbour` : l’assertion d’ensemble échoue à `MapResourceAuditTest.kt:199`. Le temporaire est le plus récent, donc l’éviction retire une tuile réelle.

## Correction

Avant le décompte, les `cache-*.tmp` autres que la destination sont supprimés. Les appelants sérialisent un répertoire (`MapHttp`, cache de tuiles). Cette classe ne partage pas une écriture avec un autre fil. Le quota d’état stable du lot 2 est inchangé.

## Vérification exécutée

Tests JVM `connectors` (pas Robolectric, pas de test instrumenté) :

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :connectors:test \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Résultat : **BUILD SUCCESSFUL** en 4 s. 12 classes, 75 tests, 0 échec, 0 erreur, 0 ignoré. `MapResourceAuditTest` : 11 tests.

## Reprise

`MapDiskCache.kt` sur Work `8067b7dc` n’a pas encore ces deux corrections de cache. Les rejouer ensemble. Ne pas écraser les essais HTTP déjà ajoutés par Work dans `MapResourceAuditTest.kt`.
