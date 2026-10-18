# Reçu final : guidage Outdoor Android (PR #102, Grok), 18/10/2026

Heures en Europe/Paris (CEST). Gradle 9.6.0, `--dependency-verification=strict --no-daemon`, JDK 17 (Robolectric sous JDK 21). Aucune version, dépendance, empreinte, clé ou signature changée. APK debug et de test du banc seulement : pas d’APK utilisateur, pas de signature Preview, pas de Release.

## SHA testé exact

**`318cb3eeacc795ffaacbeafee3f8141271193fba`**. Les commits suivants ne touchent que `docs/` (preuves et ce reçu).

| Couche | Code mesuré | Pourquoi c’est le même code que 318cb3ee |
|---|---|---|
| Instrumenté (grok-ps34) | APK construits depuis un **arbre propre à 318cb3ee** ; `results.json` : `git_head` = 318cb3ee | identique |
| JVM / Robolectric | d9862edf | `git diff d9862edf 318cb3ee -- . ':!docs' ':!app-ui/src/androidTest'` est **vide** : production et tests JVM inchangés |
| `:outdoor-follow:test` | 9c2d25af | module inchangé depuis 9c2d25af |

APK du run final (`instrumented/run10-318cb3ee/results.json`) :
- `app-ui-debug.apk` : `8de767140241609dc33722e709a826982dd0f53fc243db6ad7fc48499bfe0d34` ;
- `app-ui-debug-androidTest.apk` : `1660ade62c9430630fdb2cd1ec1148f9753277c12e30c517f4e81d5010201ee6`.

## Résultats par suite

### JVM et Robolectric
- `:outdoor-follow:test` : **52/52**, dont `SingleDeclarationTest` (garde contre le doublon `OutdoorKind`).
- Tests Outdoor de `:app-ui` (dans la non-régression large ci-dessous, tous réussis) :
  - `OutdoorGuidanceChainTest` **6/6**, dont `aFailingVoiceNeverStops…` et `pauseKeepsAnnouncementsResumeContinuesAndFinishCancels` ;
  - `AndroidGuidanceOutputTest` **5/5** : préférence indépendante de la voix, Ne pas déranger et mode silencieux, vue visible, formes d’onde, chemin vibreur réel avec annulation et `VIBRATE` au manifeste ;
  - `OutdoorGuidancePanelTest` 1/1, `OutdoorRoadbookStoreTest` 3/3, `OutdoorRoadbookRouteDeletionTest` 1/1, `OutdoorGuidanceGpxTest` 2/2, `OutdoorRoute2027JourneyTest` 13/13.
- Non-régression large à d9862edf :
  - `:engine-core:test` : 1313 tests, **2 échecs**, tous hérités ;
  - `:app-ui:testDebugUnitTest` : 1197 tests, **14 échecs** : 12 hérités et 2 instables.
- Les 2 instables, rejoués seuls à 701c9b8a, même code (XML dans `jvm-rejeu-701c9b8a/`) :
  - `SessionChangeGuardSheetTest` **7/7** : `closingTheSheetCancels…` avait expiré à 10 s pendant que l’émulateur tournait en parallèle ;
  - `V2InteractionsTest` **2/2** : délai de 5 s sous charge, déjà observé et réussi sur la base.
- `:app-ui:compileDebugAndroidTestKotlin` : OK.

### Les 14 échecs hérités (non masqués, non supprimés, non sautés)
Ils sont rejoués sur la **base 53a675ec** (code de ec3874e8 hors docs, clone séparé `/workspace/q99-22b3`, mêmes commandes) et y **échouent à l’identique**. Ils ne sont pas attribués à cette branche et ne sont pas corrigés ici.

- `:engine-core` (2) :
  - `EnduranceProgressTest.knownDistanceRemainsAValidDistanceRecordWhenDurationIsUnknown` ;
  - `EngineTest.contentIntegrityAndCompleteness`.
- `:app-ui` (12) :

| Classe | Échecs |
|---|---|
| `CapacitiesJourneyTest` | 1 |
| `HealthMappingTest` | 1 |
| `OfflineMapJourneyTest` | 1 |
| `PedagogyInventoryPlatformTest` | 2 |
| `PedagogyResources2027Test` | 1 |
| `PerformanceReviewJourneyTest` | 2 |
| `SessionChangeTest` | 1 |
| `UiJourneyTest` | 3 |

### Instrumenté : émulateur grok-ps34 (ce n’est pas un Galaxy)
Environnement : AOSP API 34 x86_64, émulation logicielle TCG (`-accel off`, jamais KVM), SELinux Enforcing, KeyMint logiciel, sans audio ni moteur TTS. Banc : `tools/grok-instrumented/run.py`, installation neuve.

Run final `run10-318cb3ee` (21:42–21:55) : **8/8 réussis, EXIT 0**.

| Phase | Cas | Ce qui est prouvé |
|---|---|---|
| `guidance` | 3/3 | Roadbook scellé par l’AndroidKeyStore réel, relu par un nouveau runtime puis effacé. Voix déclarée `UNAVAILABLE` (aucun moteur sur l’image). `VIBRATE` accordée ; le chemin écran éteint ne lève jamais. |
| `guidance-service` | 1/1 | Vrai service `location` au premier plan, fournisseur GPS de test, **écran éteint**. Le guidage reçoit les positions du journal, sans second abonnement : `ON_ROUTE`, plus de 30 m sur le tracé, au moins 3 positions, enregistrement toujours RECORDING. Hors tracé forcé : `dumpsys vibrator_manager` montre une vibration **créée pendant le test** (21:45:37) avec la forme WARN 3 × 300 ms, `repeat=-1`, `Usage=NOTIFICATION`, aucune alarme, état `finished`. STOP ferme le guidage, efface `resume.json` et rend la localisation. |
| `service` | 2/2 | Enregistrement en arrière-plan puis écran éteint, pause, reprise et arrêt qui rend la localisation ; un START en double ne crée pas de second enregistrement. |
| `death-kill` | rédacteur tué, puis lecteur 1/1 | Mort réelle du processus (`kill`) pendant l’enregistrement, service disparu, puis relecture sans perte. |

Historique des runs et étiquetage : `instrumented/LISEZMOI.md`. Les runs 1 à 7 ne prouvent pas un SHA exact. Le run8 (SHA exact 701c9b8a) avait 1 échec, `duplicateStart…`. Ce test est hérité ; son échec vient du premier lancement à froid sous TCG après installation neuve (démonstration et hypothèses réfutées dans `LISEZMOI.md`). Il n’y a pas d’erreur de logique produit, mais la mesure n’a pas été refaite sur la base.

## Couverture des situations demandées
| Situation | JVM / Robolectric | Appareil (grok-ps34) |
|---|---|---|
| Écran allumé | panneau, haptique de vue | `guidance` |
| Écran éteint | chemin vibreur | `guidance-service` (vibration WARN), `service` |
| Arrière-plan | — | `service` (`KEYCODE_HOME`) ; le guidage suit le même service |
| Pause et reprise | `pauseKeepsAnnouncementsResumeContinuesAndFinishCancels` | pause et reprise de l’enregistrement dans `service` ; la pause du guidage n’est **pas** jouée sur l’appareil |
| Arrêt | arrêt silencieux, annulation | `guidance-service` (STOP) |
| Mort du processus | reprise sans répétition d’annonce (`OutdoorGuidanceChainTest`) | `death-kill` pour l’enregistrement ; pour le guidage, seulement le roadbook relu par un nouveau runtime. La reprise du guidage après mort n’est **pas** jouée sur l’appareil. |

## Preuve logicielle et validation physique
- **Prouvé par logiciel** : décisions de l’application, appels au service vibreur avec les bons attributs et formes (historique système), chiffrement Keystore, cycle de vie du service sur un vrai Android 14.
- **Non validé physiquement** :
  - l’émulateur n’a **pas de moteur** (`hasVibrator=true` y est un vibreur virtuel) ;
  - aucune voix n’a été lue (pas de moteur TTS) ;
  - aucun test sur un Galaxy ni sur un téléphone physique ;
  - aucune mesure de batterie ni de GPS réel.
- À faire sur un Galaxy : ressenti des 4 formes en poche, Ne pas déranger et mode silencieux du système, voix française Samsung ou Google, une sortie réelle écran éteint.

## Conditions VIBRATE du propriétaire, et comment chacune est tenue
Périmètre : `android.permission.VIBRATE` seulement, pour le guidage Outdoor activé volontairement. Aucune autre permission, aucun service indépendant.

1. **Même chaîne.** Service de localisation existant, puis `OutdoorRecordingRuntime.accept`, puis `OutdoorGuidanceRuntime.onFix`, puis `CourseCues`. `AndroidGuidanceOutput.haptic` n’est appelé que par `OutdoorGuidanceRuntime.say`, pendant un guidage actif. Preuve : `guidance-service`, aucun abonnement GPS ajouté.
2. **Formes brèves et distinctes**, `createWaveform(…, -1)`, jamais répétées, dédoublonnées par `CourseCues` (une clé n’est jamais redite, même après reprise) :

   | Forme | Usage | Motif |
   |---|---|---|
   | TICK | — | 60 ms |
   | CONFIRM | — | 2 × 120 ms |
   | WARN | hors tracé | 3 × 300 ms |
   | ARRIVE | arrivée | 2 × 600 ms |

   Preuves : `AndroidGuidanceOutputTest` et `vibrator_manager`.
3. **Préférence indépendante de la voix.** Interrupteur `guidance-vibration` dans le panneau, enregistré dans `Settings.guidanceVibration` (vrai par défaut) du journal chiffré existant. Preuves : `AndroidGuidanceOutputTest`, `OutdoorGuidancePanelTest`.
4. **Réglages du système.** Attributs `USAGE_NOTIFICATION`, jamais d’alarme (vérifié sur l’appareil).
   - **Mode silencieux** : Android l’applique aux vibrations de notification, et l’application le vérifie aussi.
   - **Ne pas déranger** : Android ne l’applique pas aux appels directs du vibreur, donc l’application lit `currentInterruptionFilter` et ne vibre pas s’il n’est pas `ALL` (aucune permission d’accès à la politique demandée).
   - Preuve : Robolectric. Non vérifié physiquement.
5. **Annulation** à l’arrêt du guidage, à la fin de la sortie et quand le guidage est inactif (`silence()` appelle `defaultVibrator.cancel()`).
   - **Pause = maintien** (`hold`) : la vibration en cours est interrompue et les annonces restent lancées ; aucune position, donc rien n’est dit ni vibré. À la reprise, les annonces continuent sans répéter de clé.
   - Preuve : JVM (`pauseKeeps…`) ; sur l’appareil, STOP seulement.
6. **Tests.** Robolectric, plus grok-ps34 par le service de localisation avec fournisseur fictif et vibration vérifiée écran éteint (`dumpsys vibrator_manager`). Logiciel et physique sont séparés ci-dessus.

## Limites restantes
- Voix réellement lue non prouvée : l’image n’a pas de moteur TTS ; seule l’indisponibilité déclarée l’est.
- Pause du guidage et reprise après mort du processus prouvées en JVM seulement.
- Pas de reprise automatique du guidage après la mort du processus : il faut relancer le guidage. Choix de confidentialité.
- Premier lancement à froid lourd sous TCG (fil principal saturé environ 2 min), observé mais non comparé à la base.
- Le banc désinstalle l’app avant chaque run complet ; aucune donnée utilisateur réelle n’est concernée.
