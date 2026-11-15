# HELPER-OUTDOOR-FIXES — corrections produit B1 à B4 (document tenu à jour au fil de l'eau)

- Branche : `helper/outdoor-fixes` (aucune PR)
- Base : `c8abc98b5` (origin/claude/sharp-knuth-ox64hf, « chore(tests): fins de ligne Unix », 2026-11-15 01:26 Europe/Paris)
- Source des bugs : `docs/handoff/HELPER-OUTDOOR.md`
- Ordre : B1, B3, B2, B4.
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Périmètre : uniquement les fichiers produit app-ui NativeMap*, OutdoorRecording*, OutdoorCamera*, OutdoorAttribution* (et RoutePlanner.kt si indispensable). Aucun test modifié. Aucun stockage chiffré, sauvegarde, schéma, permission ou signature.

## Référence sur la base c8abc98b5 (avant correction)
| Classe | Résultat base |
|---|---|
| OutdoorRecordingServiceTest | 6/8 : `realAndroidProviderFeedsService…` échoue (SDK 34 et 36) |
| OutdoorUserJourneyTest | 0/1 (bloc pause, B1) |
| NativeMapGestureStyleCameraJourneyTest | 0/3 (B3) |
| NativeMapCachedStyleJourneyTest | 2/4 (B2) |
| MapCreditsWidthJourneyTest | 0/1 (B4 : « No clipped credits at width=120 scale=1.0 ») |

## B1 : GPS continu après PAUSE (corrigé)
- Cause réelle : `OutdoorRecordingRuntime.pauseWithTicket` publie `PAUSED` depuis son thread IO (`withContext(Dispatchers.IO)`), et le service ne retirait l'abonnement continu (`unsubscribe()`) qu'au retour sur le thread principal. Tout observateur de `PAUSED` (UI, notification, test) voyait donc encore `requestLocationUpdates` actif pendant cette fenêtre, d'autant plus longue que des `getCurrentLocation` armés par le watch occupaient la file principale. Même course pour STOP/`FINISHED`. Par ailleurs `subscribe()` ne vérifiait pas la phase ; seul `beginAcquisition` le faisait, après `unsubscribe()`.
- Correction (`OutdoorRecordingService.kt` uniquement) :
  - PAUSE et STOP appellent `unsubscribe()` (abonnement continu, demandes ponctuelles et watch) AVANT de publier la nouvelle phase.
  - Si la commande expire (`OutdoorRecordingCommandExpired`, sortie inchangée et toujours RECORDING), l'acquisition est relancée.
  - `subscribe()` refuse toute phase autre que RECORDING, donc un redémarrage différé (watch, fournisseur, demande ponctuelle) ne peut plus rien recréer.
- Vérification : OutdoorRecordingServiceTest 8/8, OutdoorUserJourneyTest 1/1.

## B3 : geste manuel contre caméra programmée (NON corrigé, voir l'analyse en fin de document)

## B2 : style équivalent reçu en cache, hôte RESUMED (corrigé)
- Cause réelle : `NativeMapStyleEffect` (et `NativeMapSourceDelivery`, qui l'appelle) étaient des composables *skippables*. Compose compare un paramètre stable avec `equals()`. Un style « port » à égalité structurelle (ici `data class StylePort`) qui arrive comme nouvelle instance équivalente fait donc sauter l'appel entier : le `LaunchedEffect` n'est jamais recomposé et sa clé référentielle `NativeMapIdentityKey(style)` n'est jamais réévaluée. Le contenu (point choisi, libellés, sources) n'est pas réinstallé dans la nouvelle instance de style, même après pause/reprise.
- Correction : `@NonSkippableComposable` sur `NativeMapStyleEffect` et `NativeMapSourceDelivery`. Les clés sont réévaluées à chaque recomposition, et l'identité référentielle prévue par le KDoc s'applique enfin. Aucun autre changement de comportement : mêmes clés, mêmes gardes `admitted`/`foreground`/`currentStyle`.
- Vérification : NativeMapCachedStyleJourneyTest 4/4.

## B4 : crédits clippés à 120 dp (corrigé)
- Fichier : `OutdoorMap2027.kt`, fonction `OutdoorAttribution2027`/`AttributionText` uniquement. Aucun fichier `OutdoorAttribution*.kt` n'existe ; c'est la seule modification hors des préfixes de fichier listés, limitée à la fonction désignée par la consigne.
- Cause réelle, en deux parties :
  1. Le choix rangée/colonne reposait sur une mesure séparée (`TextMeasurer`, softWrap=false), jamais confrontée au texte réellement rendu. Sous Robolectric elle donne 14 px pour « © IGN · © OSM » : la rangée est retenue à 120 dp, avec 60 px pour le libellé.
  2. Le libellé était un `Text` sans `onTextLayout`, donc le nœud texte « simple » de Compose. Sa sémantique `GetTextLayoutResult` reconstruit un paragraphe à la largeur de contrainte (60 px) et le compare à la largeur du nœud (14 px, slot `weight(fill=false)`) : `didOverflowWidth=true`. La mention légale est alors déclarée débordante et coupée pour l'accessibilité comme pour la vérification.
- Correction : le libellé passe par `onTextLayout`. La décision repose sur la mise en page réellement rendue, et la sémantique expose ce même résultat. Si le libellé rendu dans la rangée déborde ou passe à la ligne, l'attribution bascule sur le repli vertical (`Column`, libellé multi-lignes pleine largeur), et l'état est réinitialisé quand la largeur, l'échelle de police ou le texte changent. La mesure préalable reste une première estimation.
- Vérification : MapCreditsWidthJourneyTest 1/1 (120, 160 et 360 dp × polices 1, 2 et 3).
