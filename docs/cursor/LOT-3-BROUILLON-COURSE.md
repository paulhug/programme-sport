# Lot 3 — temps de course sans unité dans un brouillon

Branche : `cursor/android-convergence-2027`.
Parent : `e44c30481e7dac3bd1d308645756767e172dd5db` (lot 2).
Aucune APK n’est produite, signée ou publiée. Aucune fusion.

## Frontières

HEAD lus le 12 octobre 2026 après fetch :

| Branche | HEAD | Observation |
| --- | --- | --- |
| `main` | `b468ff3edd1947f2838dcbdac5544bd78143cb71` | Ancêtre de Work, pas la référence 2027 |
| `chatgpt/samsung-health-android-043` | `8067b7dce871ca5a723c4ed000cacc1e749b0a9d` | Work U, handoff. Le code cité par Work est `cb3cb9124aee0dfdcd4f32b741fc04a41e399c4a`. Le commit U ne touche pas le moteur. |
| `claude/v2-specialized-systems` | `023b59080614570f4e13e55ec57191ec62b5cd80` | Inchangé |
| `grokbot/android-integration-pilot-2027` | `198a8e72c04aa8435fb106e0d55f45552ca96356` | Inchangé |
| `coordination/inventaire-experience-2027` | `433c5dbd6563495739628779f2509d6db6914648` | Inchangé |

`paulhug/programme-sport-lab` reste introuvable (`Could not resolve to a Repository`, `Repository not found`). Le HANDOFF U confirme les PR brouillon du lab et les digests SPORT plus le `.lock` GEO comme non adoptés. Ils ne sont pas recopiés.

`GoalDrafts.kt` sur Work `8067b7dc` ne diffère de cette branche que par la ligne de ce lot.

## Défaut

`GoalDrafts` accepte « 5 km en 50 ». L’unité est absente et il n’y a pas de `:`. `RunningBenchmark.parseTime` lit alors 50 secondes. La phrase active un objectif `run_5k_seconds` de cible 50,0.

Contre-épreuve rouge, avant correction, `DraftParserRejectsAmbiguityUnknownConditionsAndOverflow` :

`AssertionError: 5 km en 50 expected null, but was:<Goal(... metric=run_5k_seconds, target=50.0, unit=s ...)>`

« 5 km en 18:00 », « 5 km en 25 min » et « 5 km en 90 s » restent des cibles explicites.

## Correction

Sans unité et sans `:`, l’analyse s’arrête et le brouillon porte l’erreur « Indiquez les minutes, les secondes, ou un temps mm:ss. » Aucun objectif n’est créé. Les minutes explicites et les secondes explicites ne changent pas.

## Vérification exécutée

Tests JVM du module `engine-core` (pas Robolectric, pas de test instrumenté) :

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :engine-core:test \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Résultat : **BUILD SUCCESSFUL** en 11 s. 43 classes, 373 tests, 0 échec, 0 erreur, 0 ignoré.

## Reprise

Le correctif est rejouable sur Work tant que `GoalDrafts.kt` n’a pas divergé. Les familles 01–06 et la campagne native U restent chez leurs propriétaires.
