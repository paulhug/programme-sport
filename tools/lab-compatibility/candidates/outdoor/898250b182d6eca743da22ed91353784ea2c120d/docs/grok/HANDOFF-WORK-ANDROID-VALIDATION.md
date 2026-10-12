# Passation à Work — exécution instrumentée de `outdoor-android-probe`

Décision propriétaire (11/10/2026) : le chantier 8 est **clos au niveau de preuve 3** (Robolectric). L'exécution instrumentée
(niveaux 4 à 7) est **confiée à Work**. Grok n'active aucune workflow, ne modifie pas `main`, ne lance aucune exécution
facturable et ne retente pas l'émulation sur sa machine (KVM défaillant).

## 1. Prérequis

| Élément | Version exigée | Remarque |
|---|---|---|
| JDK pour Gradle | **21** (Temurin) | Robolectric SDK 36 exige Java 21 ; sous JDK 17 seul SDK 34 tourne |
| JDK toolchain | 17 | modules JVM `jvmToolchain(17)` ; le désigner via `-Porg.gradle.java.installations.paths=<jdk17>` |
| Gradle | 9.6.0 | pas de wrapper dans le labo |
| Android SDK | `platforms;android-37.0`, `build-tools;37.0.0`, `platform-tools` | `ANDROID_HOME` exporté ; `local.properties` non versionné |
| Émulateur | `emulator` ≥ 37.2.12, `system-images;android-34;default;x86_64` (minSdk) puis 36/37 | **accélération matérielle obligatoire** (KVM Linux fonctionnel, HVF/WHPX) : l'image x86_64 ne démarre pas sans |
| Appareil | Android 14+ (API 34+), options développeur + débogage USB | Galaxy du propriétaire = niveau 6, sur décision du propriétaire |

Vérifier l'accélération **avant** : `emulator -accel-check` doit répondre « KVM … usable » ET un démarrage doit atteindre
`sys.boot_completed=1` en < 5 min. Sur la machine Grok, `-accel-check` disait « usable » mais la création du vCPU a fait planter
le noyau hôte (`kernel BUG at arch/x86/kvm/x86.c:702`) — `-accel-check` seul ne suffit pas.

## 2. Commandes

```bash
export JAVA_HOME=<jdk21> ANDROID_HOME=<sdk>
G="gradle --dependency-verification=strict -Porg.gradle.java.installations.paths=<jdk17>"
$G test                                                       # niveau 1 (+ Robolectric)
$G :outdoor-android-probe:testDebugUnitTest                   # niveau 3 : attendu 11 tests × SDK 34 et 36 = 22, 0 échec
$G :outdoor-android-probe:assembleDebugAndroidTest            # niveau 2 : APK de TEST com.programmesport.outdoorprobe.test
emulator -avd <avd34> -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -memory 2048 &
adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
adb logcat -c
$G :outdoor-android-probe:connectedDebugAndroidTest           # niveau 4 (émulateur) ou 5 (appareil branché)
adb logcat -d -s OutdoorProbe:I > probe-logcat.txt
```

Démarrer `adb start-server` **avant** l'émulateur (sinon « Unable to connect to adb daemon », appareil `offline`).

## 3. Sorties attendues

- `outdoor-android-probe/build/outputs/androidTest-results/connected/**/TEST-*.xml` : `OutdoorProbeTest` (7) +
  `RouteHostContractTest` (4) = **11 tests, 0 échec**.
- logcat tag **`OutdoorProbe`** : une ligne `environnement : Android <version> API <n> <fabricant> <modèle>` puis des lignes
  `PROBE-PERF [Android …] <opération> : <ms> ms, tas avant … Ko, tas fin … Ko` (import 20 000 points, profil/pentes,
  ElevationQuality, pipeline run52, vélo 210 km, corridor, comparaison, matcher 300×6 000) et `tas avant/après 30 pipelines`.
  Une étiquette `Robolectric/JVM hôte` dans un résultat d'appareil = erreur de collecte.
- Repères **non comparables** (JVM hôte, Robolectric) : `ANDROID-PROBE.md`. Ne jamais les reporter comme mesures Android.

## 4. CI éventuelle — contrôles AVANT toute activation

Candidat **inactif** : `docs/grok/ci/android-emulator-probe.yml.candidate`. Avant de le copier sous `.github/workflows/` :
1. décision du propriétaire (dépôt **privé** : minutes facturables au-delà du quota) ; consulter la facturation Actions du compte ;
2. `workflow_dispatch` n'est déclenchable que si le fichier est sur la branche par défaut → modification de `main` = décision du propriétaire ;
3. sécurité : `permissions: contents: read`, aucun secret, actions épinglées (idéalement par SHA), `timeout-minutes: 30`,
   `concurrency` avec annulation, artefacts 7 jours ;
4. exécuteur Linux standard avec KVM (règle udev du candidat) ; aucune exécution sur exécuteur auto-hébergé non maîtrisé.

## 5. Limites connues

1. **KVM de la machine Grok** : plantage noyau → niveau 4 jamais atteint par Grok (preuve : `evidence/android-probe/`).
2. **Robolectric 4.17** : SDK 37 non pris en charge → tests sur SDK 34 et 36 seulement ; le SDK 37 n'est couvert qu'en instrumentation.
3. **`GpxImport` → mode `RUN` par défaut** : un GPX ne porte pas le mode ; sans choix explicite, une randonnée importée est évaluée
   comme une course (et une restriction vélo peut disparaître). Work doit demander/fixer le mode.
4. **Altitude exportée arrondie à 0,1 m** (`route-export-v2`), non écrit au contrat ; écart ≤ 5 cm ; `exportRoundTripStable`
   prouve l'idempotence, pas la conservation des décimales sources.
5. `RouteHostContractTest` est un **contrat** (implémentation de référence) : il ne valide pas RouteController tant que Work n'y
   branche pas son adaptateur.

## 6. Niveaux de preuve

1 JVM ✅ · 2 compilation Android ✅ · 3 Robolectric ✅ · 4 émulateur instrumenté → **Work** · 5 appareil physique → **Work** ·
6 Galaxy du propriétaire → **propriétaire/Work** · 7 intégré produit → **Work**. Un test instrumenté compilé n'est pas un test exécuté.

## 7. À exécuter en plus côté produit
Sélecteur SAF réel et fournisseurs distants ; mort de processus/restauration ; `onTrimMemory` ; changement de configuration avec le
vrai ViewModel ; contrat hôte avec l'adaptateur RouteController ; MapLibre hors ligne ; GPS réel ; R8/Baseline Profile.

## Mise à jour 11/10/2026 (revue Work F)
Work signale que le mode d'émulation recommandé ci-dessus est obsolète : son runner utilise l'accélération logicielle
officielle avec un démarrage préalable (`.github/workflows/work-native-2027.yml` côté produit). **Le runner Work fait foi** ;
ce document n'est plus une recommandation de configuration d'émulateur, seulement la liste des cas à exécuter.
