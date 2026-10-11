# Lot 2 — remplacement d’une entrée du cache carte

Branche : `cursor/android-convergence-2027`.
Parent : `37a4adbbdf0284c302ca27ffe0f92921683ad21e` (lot 1).
Base produit : `main` `b468ff3edd1947f2838dcbdac5544bd78143cb71`.
Aucune APK n’est produite, signée ou publiée. Aucune fusion vers `main` ni vers Work.

## Frontières au moment du lot

HEAD lus le 12 octobre 2026 après fetch :

| Branche | HEAD | Rôle observé |
| --- | --- | --- |
| `main` | `b468ff3edd1947f2838dcbdac5544bd78143cb71` | Ancêtre de Work, en retard de 466 commits. Pas la référence 2027. |
| `chatgpt/samsung-health-android-043` | `0c9bf72c54fba812db460fa4c82b9bccfb100bea` | Work, chantier encore ouvert |
| `claude/v2-specialized-systems` | `023b59080614570f4e13e55ec57191ec62b5cd80` | Experience 2027, source déjà intégrée sélectivement par Work |
| `grokbot/android-integration-pilot-2027` | `198a8e72c04aa8435fb106e0d55f45552ca96356` | Pilote instrumenté isolé |
| `coordination/inventaire-experience-2027` | `433c5dbd6563495739628779f2509d6db6914648` | Référentiel des 16 familles |

`paulhug/programme-sport-lab` reste illisible : `gh repo view` répond `Could not resolve to a Repository`, `git ls-remote` répond `Repository not found`. `mistral/sport-2027` et `grok/outdoor-2027` ne sont pas des branches de ce dépôt. Leurs correctifs ne sont pas intégrés ici.

`MapDiskCache.kt` sur Work `0c9bf72c` est le fichier d’avant ce correctif : le diff se limite à l’éviction. `MapResourceAuditTest.kt` diverge déjà sur Work par deux essais HTTP (ETag/304 et HTTP 429). Les deux essais de ce lot s’ajoutent à la copie de `main` ; les rejouer sur Work, sans remplacer ses essais HTTP.

Work possède MapLibre, le GPS, le consentement et la campagne native. Ce lot ne touche ni ces fichiers, ni `HANDOFF.md`, ni `MainActivity.kt`, ni `UiJourneyTest.kt`.

## Défaut

`MapDiskCache.write` réservait une place pour le fichier temporaire tout en comptant encore l’entrée remplacée. Sur un cache déjà plein, remplacer une tuile dont l’état stable tient encore dans `maxBytes` et `maxEntries` évince le voisin le plus ancien.

Contre-épreuve rouge, avant correction, sur `replacingAFullCacheEntryKeepsItsNeighboursWhenTheBytesStillFit` : `write` renvoie vrai et le dossier ne contient plus les trois clés. L’assertion de l’ensemble `{a, b, c}` échoue.

## Correction

L’entrée remplacée n’est plus une place supplémentaire. Le quota d’octets de l’état stable est `taille courante - octets remplacés + octets nouveaux`. Une clé neuve continue d’exiger `count + 1`. Si cet état stable dépasse le quota, les voisins les plus anciens sont encore évincés. Le fichier temporaire d’un remplacement peut exister un instant au-delà du nombre d’entrées ; `renameTo` puis le `finally` le retirent. Les essais existants vérifient l’état stable, sans fichier `.tmp`.

## Vérification exécutée

Tests JVM du module `connectors` (pas Robolectric, pas de test instrumenté) :

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :connectors:testDebugUnitTest \
  --tests 'com.programmesport.MapResourceAuditTest' \
  --dependency-verification=strict --max-workers=1 --console=plain

/opt/sport-banc/gradle-9.6.0/bin/gradle :connectors:test \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Résultats lus dans `connectors/build/test-results/testDebugUnitTest` :

- `MapResourceAuditTest` : 10 tests, 0 échec, 0 erreur, 0 ignoré.
- `:connectors:test` : 12 classes, 74 tests, 0 échec, 0 erreur, 0 ignoré. BUILD SUCCESSFUL.

Les deux nouveaux cas sont dans ces 10 : le remplacement qui tient conserve `a`, `b` et `c` ; le remplacement qui dépasse 30 octets évince `a` et conserve `b` et `c`. `repeatedNavigationCannotGrowTheCachePastEitherLimit` et `cacheEntryCountIsBoundedEvenForTinyResponses` restent verts.

## Reprise et blocages

Le correctif est rejouable sur Work tant que `MapDiskCache.kt` n’a pas divergé. Ne pas écraser les essais HTTP déjà publiés dans `MapResourceAuditTest.kt`.

SPORT-S-01, SPORT-S-02 et GEO-S-01 restent les blocages d’adoption cités par le HANDOFF Work au checkpoint S. Leurs sources sont dans le lab, inaccessible ici. Aucune seconde implémentation n’est ajoutée. Aucun émulateur n’est lancé.
