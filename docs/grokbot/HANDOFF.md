# HANDOFF — Grok Bot 3, pilote d'intégration Android (point de reprise)

Branche : `grokbot/android-integration-pilot-2027` (paulhug/programme-sport). Ne jamais pousser ailleurs.
Base : `e680d0c7d072df055b42f04a9afb6b9e589a3ce5` (HEAD publié de Work `chatgpt/samsung-health-android-043`, 11/10 22:12).
Base visée initialement : `ce9270b` (dernier run CI Work vert). La création par `git push` a été refusée (jeton sans scope
`workflow`) ; la création via l'outil GitHub connecté a pris le HEAD de Work (`e680d0c`, dernier run CI Work **rouge**).
`e680d0c` contient `ce9270b` + 1 commit Work (P). Branche jamais réécrite (pas de force-push).

## Contenu
- `grokbot-pilot/` : application debug isolée (`com.programmesport.grokbotpilot`), retirable (1 ligne dans settings.gradle.kts).
  - `vendor/StructuredAvailability.kt` : composant Mistral vendorisé sans changement de logique
    (lab `mistral/sport-2027` @ `431af47`, sha256 source `dee1b6c5…9a38`). Branche Mistral non modifiée.
  - `AvailabilityAdapter` (correction fuseau D1), `AvailabilityStore` (atomique, corruption, migration v1→v2), `GpxTrack`, `PilotActivity`.
  - Tests JVM : `src/test` (4). Tests instrumentés : `src/androidTest` (12). Scénarios hôte ADB : `tools/grokbot-pilot/host_scenarios.sh` (7).
- `.github/workflows/grokbot-pilot-2027.yml` : émulateur API 34 KVM sur runner GitHub (reactivecircus/android-emulator-runner v2.38.0 épinglé SHA),
  déclenché sur push de cette branche (chemins pilote) ou manuellement ; artefact `grokbot-pilot-reports`.

## Reproduire
Box : JDK 21 + JDK 17 (toolchain, `org.gradle.java.installations.paths`), SDK `platforms;android-37.0`, `build-tools;36.0.0`.
`./gradlew :grokbot-pilot:testDebugUnitTest :grokbot-pilot:assembleDebug :grokbot-pilot:assembleDebugAndroidTest`
Émulateur : **uniquement via GitHub Actions** (voir limites). `gh workflow run grokbot-pilot-2027.yml -r grokbot/android-integration-pilot-2027`.

## Défauts
- D1 (Mistral, non corrigé dans sa branche) : `StructuredAvailability.dayOfWeek` calcule le jour en UTC ; lundi 00:30 Paris → dimanche.
  Reproduit par `AdapterJvmTest.d1_*` et `sport_packCoachEtAdaptateurSurArt`. Contourné dans l'adaptateur. Proposition : paramètre `zone: ZoneId`.
- D2 (mon test, corrigé) : position GPS simulée lue avant publication asynchrone → null sur émulateur lent. Corrigé par attente bornée 20 s.
- D3 (mon test, corrigé) : `pm revoke` depuis l'instrumentation tue le processus de test → suite interrompue après 7/12. Retrait déplacé côté hôte.
- D4 (politique CI) : `tools/check_ci_supply_chain.py` signale `unreviewed-or-mutable-action` pour reactivecircus (action non revue).
  Non contourné, politique non modifiée : revue humaine requise pour l'ajouter à la liste autorisée ou remplacer par sdkmanager/emulator directs.
- D5 (gradle verification-metadata) : androidx.test:core 1.7.0 tire coroutines 1.7.3/1.8.1 et annotation-jvm 1.7.0 non vérifiés.
  Résolu sans toucher `verification-metadata.xml`, par contraintes strictes vers versions vérifiées (coroutines 1.10.2, annotation 1.9.1).

## Limites
- Box partagée : /dev/kvm présent ; un démarrage pilot34 avec KVM a coïncidé avec une faute noyau `kvm_spurious_fault`
  (kvm_arch_vcpu_create, dmesg 30862 s). KVM interdit sur la box depuis. Émulation logicielle (-accel off) : boot 700 s, système en ANR permanent,
  inutilisable pour une recette fiable. Autre AVD `probe34` d'un autre agent : jamais touché (un premier run de tests Mistral s'y est exécuté
  par erreur via le serveur adb partagé, voir rapport).
- Aucune validation physique Galaxy. Aucune APK utilisateur, Release, signature ou secret.

## Résultats
Voir `docs/grokbot/RESULTS.md` (mis à jour à chaque run).

## Proposition assembleur / testeur / auditeur (faisabilité évaluée, rien créé)
- **Assembleur** (Work aujourd'hui ; candidat Grok Bot 3) : seul à écrire dans la branche d'intégration
  (`chatgpt/samsung-health-android-043` ou successeur). Vendorise/raccorde les composants du lab par SHA explicite, adaptateurs côté Android.
- **Testeur** : branche `grokbot/android-integration-pilot-2027` puis `test/<campagne>` ; ne modifie que `**/androidTest`, `tools/<agent>/`,
  son workflow dédié (déclenché sur SA branche uniquement, groupe de concurrence distinct). Rend des rapports (artefacts CI), jamais de code produit.
- **Auditeur** : lecture seule ; commente PR/issues ; exécute les gardes existantes (`tools/check_*.py`, verification-metadata) et les contre-exemples.
- Règles anti-conflit : une branche par rôle ; aucun push sur la branche d'un autre ; références par SHA ; workflows filtrés par `github.ref`
  (déjà le cas pour `work-native-2027.yml` et `grokbot-pilot-2027.yml`) ; aucun émulateur sur la box partagée (KVM instable, ressources communes) :
  émulateurs uniquement sur runners GitHub ; HANDOFF par agent dans `docs/<agent>/`.
- Prérequis humain : jeton avec scope `workflow` ou revue de l'action reactivecircus dans `check_ci_supply_chain.py` (D4).
