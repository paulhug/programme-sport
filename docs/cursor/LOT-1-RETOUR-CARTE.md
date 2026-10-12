# Lot 1 — retour de l’onglet Carte

Branche : `cursor/android-convergence-2027`.
Base vérifiée : `main` `b468ff3edd1947f2838dcbdac5544bd78143cb71` (compilation et suites JVM/Robolectric du diagnostic précédent).
Aucune APK n’est produite, signée ou publiée. Aucune fusion.

## Frontières au moment du lot

HEAD lus le 12 octobre 2026 vers 01:30 Europe/Paris :

| Branche | HEAD | Rôle observé |
| --- | --- | --- |
| `main` | `b468ff3edd1947f2838dcbdac5544bd78143cb71` | Référence stable compilée ici |
| `chatgpt/samsung-health-android-043` | `7d17ffb8e83ac078634bcbdeaae1d2bbddf3d17a` | Work, chantier encore ouvert (nouveau commit pendant ce lot) |
| `claude/v2-specialized-systems` | `023b59080614570f4e13e55ec57191ec62b5cd80` | Experience 2027, chantier annoncé terminé |
| `grokbot/android-integration-pilot-2027` | `198a8e72c04aa8435fb106e0d55f45552ca96356` | Pilote instrumenté isolé `grokbot-pilot` |
| `coordination/inventaire-experience-2027` | `433c5dbd6563495739628779f2509d6db6914648` | Référentiel des 16 familles |

`mistral/sport-2027` et `grok/outdoor-2027` ne sont pas des branches de `paulhug/programme-sport`. Le registre de Work les situe dans `paulhug/programme-sport-lab`, illisible avec le jeton de cet environnement. Leurs assemblages ne sont pas recopiés.

Work modifie notamment `MainActivity.kt`, `UiJourneyTest.kt` et `CoachCyclePanels.kt` sur sa branche, et a retiré `dedicatedMapTabShowsIgnLayersAndGpxWithoutOpeningASession`. Ce lot ne touche pas sa branche. Il ne modifie pas le composant de production `computed()` : la fonction reste identique sur `main` et sur le HEAD Work lu avant `7d17ffb8`.

Grok Bot 3 signale un KVM instable sur la box partagée et l’absence d’émulateur fiable. Ce lot n’a pas lancé d’émulateur. Le SDK local n’a ni binaire `emulator` ni image système.

## Cause retenue

`UiJourneyTest.dedicatedMapTabShowsIgnLayersAndGpxWithoutOpeningASession` a échoué une fois dans `:app-ui:testDebugUnitTest` (359 tests, 1 échec), sur l’API 36. Robolectric n’ajoute pas le suffixe `[36]` au dernier SDK de `@Config(sdk = [34, 35, 36])`. Les variantes 34 et 35 du même essai ont réussi dans cette passe. La classe seule, puis la méthode seule, ont réussi avant correction.

Le message était : l’arbre fusionné ne contient pas « Voir la séance complète », l’arbre non fusionné en contient un nœud. L’échec est à l’assertion qui suit le retour sur Aujourd’hui, pas pendant l’affichage IGN/GPX.

Ce n’est pas un libellé absent de l’interface, ni un échec stable de l’API 36, ni un ordre interne à la classe : la classe relancée seule passe, y compris l’API 36.

Mécanisme : ouvrir Carte met `routeOpen` et sort `Today` de la composition. `computed()` repart de `null` et publie le résultat dans `Dispatchers.Default`. `assertExists` ne fait qu’une passe d’inactivité. `ready()` attend déjà le nœud dans l’arbre fusionné ; le retour de l’onglet ne le faisait pas.

## Correction

Dans `UiJourneyTest` uniquement :

- `awaitTodaySessionInMergedTree()` attend le libellé dans l’arbre fusionné, avec la même condition que `ready()`.
- Le test d’origine l’appelle après le clic sur Aujourd’hui.
- `returnFromDedicatedMapPublishesSessionInMergedTree` rejoue le retour et exige le bouton fusionné et affiché.

Aucun test n’a été supprimé.

## Vérification exécutée

```sh
/opt/sport-banc/gradle-9.6.0/bin/gradle :app-ui:testDebugUnitTest \
  --tests 'com.programmesport.adaptive.UiJourneyTest' \
  --dependency-verification=strict --max-workers=1 --console=plain
```

Résultat : **BUILD SUCCESSFUL** en 45 s. `UiJourneyTest` : 45 tests, 0 échec, 0 erreur, 0 ignoré. Les deux parcours carte sont verts sur API 34, 35 et 36. Journal : exécution de ce lot, pas une APK.

## Reprise

Au HANDOFF final de Work, rejouer ce contrat sur son `UiJourneyTest` : son arbre a déjà retiré l’essai d’origine. Ne pas recopier ce correctif par-dessus sa réécriture. Les familles 01–06 restent chez Mistral et Grok Outdoor ; la famille 16 reste le chantier ouvert de Work.
