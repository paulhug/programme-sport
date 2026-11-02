# Qualification Android native — 2 novembre 2026

## Périmètre et verdict

Banc Android réellement démarré : AOSP API 34 x86_64, emulator 37.2.13 officiel Google, TCG sans KVM, SwiftShader/Vulkan CPU. Les archives officielles ont été vérifiées avant extraction (voir google-artifacts.json). Deux corrections de banc seulement : Vulkan logiciel activé après erreur native renderer, animations à zéro sur cet émulateur jetable. Aucun changement du délai de production ni du domaine/hôte.

**Carte : 1/1 vert. C6 complet : toujours rouge, non qualifié.** Aucun résultat Galaxy S25 physique, aucun Health Samsung autorisé, aucune mesure de fluidité native sur téléphone. Le SDK Samsung officiel 1.1.0 est inclus avec contrôle strict ; sa signature applicative autorisée n'est pas disponible.

## Sources et artefacts immuables

Base production `0dea7886f769bd7f0673958c0323e9fce002e3ad`. Correction de packaging seule `b8b8aebe8e375321500a5a165c81737864645c47`, documentation `83d20c94fdd9e2e186f7b8f08a6c11892d287e11` (PR #290 distincte).

APK production du dernier parcours et de la carte : SHA-256 `f1bcdff68fdcc7ec3d67db91b9438dd809789c3a4c058ac331e27b847fe34b7c`. APK test de la dernière contre-épreuve : `1c66e0b1950667498085e0e18a6b35117b04fb65ece3ee4019c007b2fe6071b4`. Les reçus inputs conservent les versions précédentes et les empreintes exactes ; aucun binaire ni clé dans ce lot. Les artefacts locaux sont sous `/workspace/sport-native-qualification/fixtures-*`.

## Résultats effectifs

- Carte initiale : erreur `No Vulkan compatible GPU found`, configuration initiale conservée. Après activation et vérification du Vulkan logiciel invité : `nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation`, 1 cas, zéro échec, 147837.92151 ms. Pixels PNG synthétiques effectivement affichés, caméra pendant requêtes retenues, annulation/reprise de consentement. Ne prouve ni premières vraies tuiles IGN/OSM, ni gestes tactiles pan/pinch, ni performance S25.
- C6 initial : 1 cas rouge, 500447.54398 ms. Phrase→confirmation→chemin→P4→Goal libre canonique→relecture SQLCipher/Keystore par second lecteur→réouverture→placement explicite→une PLANNED aux doses JSON identiques et absence de Session étaient franchis avant le timeout Compose sur Annuler. La relecture n'est pas une mort de processus.
- C6 mesuré, assertions de données déplacées après le geste sans suppression : 1 cas rouge, 407240.87798 ms. Reçu observé à +551 ms, première recherche du bouton seulement à +12280 ms pour une fenêtre de 8000 ms ; aucune injection. Cette mesure établit le retard du harnais Compose, pas un défaut du bouton pendant sa fenêtre. Les assertions après annulation ne sont pas atteintes.
- Contre-épreuve Android UiAutomation + MotionEvent réels : 1 cas rouge, 410651.30982 ms, `ANDROID_P4_CONFIRM_NOT_FOUND`. Aucun reçu créé, toutes les horloges reçus/undo à zéro ; aucun geste effectué. Le refus survient avant la validation P4, donc n'évalue pas la fenêtre d'annulation. Le XML capturé après terminal montre un dialogue système `System UI isn't responding` de package `android`. Le pilote refuse une fenêtre hors package fixture. La présence du dialogue pendant les 30 secondes critiques n'est pas établie ; ce XML après coup n'est pas une preuve de causalité.

Toutes les assertions d'origine sont conservées dans le test. Aucun appel direct à undo, aucune extension du délai de production et aucune nouvelle dépendance. Trois rouges C6 conservés, pas de quatrième relance.

## Reprise concrète sur banc natif sain

Demande de capacité Codex Test/GitHub : exécuter exactement `com.programmesport.adaptive.NativeFunctionalConvergenceTest#ambitionPhraseReviewReopenAndExplicitPlacementStayCanonical` sur AVD API34 ou téléphone jetable, avec le test de ce lot et le même APK cible ; vérifier avant la tentative que la fenêtre active est celle de la fixture, et conserver sa capture si le pilote échoue avant P4. Ne pas considérer cette demande comme une session lancée. Aucun outil de déclenchement de session n'a été utilisé.

Commande locale exécutable (installation explicitement jetable, SDK/test runner existants) :

```sh
python3 tools/native-durability/ui_platform.py \
  --serial emulator-5580 \
  --adb /workspace/sport-sdk/android-sdk/platform-tools/adb \
  --disposable-install \
  --apk /workspace/sport-native-qualification/fixtures-b8b8-measured/app-ui-debug.apk \
  --test-apk /workspace/sport-native-qualification/fixtures-android-touch/app-ui-debug-androidTest.apk \
  --classes 'com.programmesport.adaptive.NativeFunctionalConvergenceTest#ambitionPhraseReviewReopenAndExplicitPlacementStayCanonical' \
  --timeout 1800 --output /tmp/native-c6-new-authorized-run
```

Tout nouveau build doit employer `flock /tmp/experience2027-gradle.lock` autour de la commande Gradle complète, SDK Samsung officiel, `--offline --dependency-verification=strict --max-workers=1 -PrequireSamsungSdk=true`, et la clé Debug existante. Aucune nouvelle reprise n'a été lancée après ce verdict.
