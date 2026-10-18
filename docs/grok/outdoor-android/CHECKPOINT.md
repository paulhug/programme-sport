# CHECKPOINT Outdoor Android (Grok)

Mis à jour le 18/10/2026 à 22:10 (heure de Paris). **État : livré pour revue (brouillon), qualification finale faite au SHA exact.**

- Branche : `grok/outdoor-android-2027`. Base `ec3874e8` (22b3f3ab + 53a675ec + reçu de la #101). PR brouillon #102.
- **SHA testé exact : `318cb3eeacc795ffaacbeafee3f8141271193fba`**. Après lui, seulement des documents (preuves, reçu, checkpoint).
- Laboratoire consommé : `grok/g55-chaine-outdoor` @ 381f4a59. Le code est 75a1eb37 ; après lui, le laboratoire n'a ajouté que des documents (vérifié le 18/10 à 17:58).

## Fait
| Commit | Contenu |
|---|---|
| 64604796 | `INVENTAIRE.md`, premier checkpoint |
| 4c2364c3 | Module pur `:outdoor-follow` : G52 à G55 copiés du laboratoire (`PROVENANCE.md`), `OutdoorGuidanceUse` à côté de l'`OutdoorUse` du produit |
| b6391f64 | `OutdoorGuidanceRuntime` (reprise `resume.json` sans coordonnées, purge à 7 jours), `AndroidGuidanceOutput` (TTS fr-FR, haptique de vue), crochet `guidance?.onFix` après `current.accept`, `hold` en pause, `close` à la fin |
| 9c2d25af | `OutdoorGuidancePanel` (écran fonctionnel dans le panneau d'enregistrement d'une sortie préparée), `OutdoorRoadbookStore` (roadbook déclaré chiffré, persistance existante, effaçable), doublon `OutdoorKind` retiré de la copie (bogue d'exécution `NoSuchFieldError`), import explicite dans `OutdoorRoute2027JourneyTest` |

Commit suivant (ce checkpoint) :
- Voix honnête (`AndroidGuidanceOutput.voice`), échec TTS synchrone corrigé, `<queries>` TTS_SERVICE dans le manifeste.
- `OutdoorGuidanceDeviceTest` et phase `guidance` du banc.
- Reçu `docs/evidence/grok/outdoor-android-2027/RECU.md`.

## Tests exécutés
Le détail et les commandes sont dans `docs/evidence/grok/outdoor-android-2027/RECU.md`.
- **grok-ps34, run10 au SHA exact 318cb3ee** (APK d’un arbre propre, debug `8de76714…`, test `1660ade6…`) : **8/8**.

  | Phase | Résultat |
  |---|---|
  | `guidance` | 3/3 |
  | `guidance-service` | 1/1 (vibration WARN créée pendant le test, écran éteint) |
  | `service` | 2/2 |
  | `death-kill` | rédacteur tué, lecteur 1/1 |

- **JVM** : production et tests inchangés depuis d9862edf.
  - `:outdoor-follow` 52/52 ; tests Outdoor de app-ui tous réussis.
  - Large : engine-core 1313 tests, 2 échecs ; app-ui 1197 tests, 14 échecs.
  - **14 hérités**, identiques sur la base 53a675ec.
  - 2 instables rejoués seuls avec succès : `SessionChangeGuardSheetTest` 7/7, `V2InteractionsTest` 2/2.
- `duplicateStart…` (runs 6 et 8) : démarrage à froid sous TCG après installation neuve. Hypothèses de la charge et du verrou réfutées (`instrumented/LISEZMOI.md`). Ce n’est pas la logique produit.

## Décision du propriétaire (18/10/2026, 19:38 puis 19:42)
Périmètre : `android.permission.VIBRATE` **uniquement** pour le guidage Outdoor activé volontairement. Aucune autre permission, aucun service indépendant. But : guidage utilisable téléphone en poche (randonnée, trail, vélo).

1. **Même chaîne** : service de localisation existant puis `CourseCues`. Pas de second GPS, journal ou moteur d’annonce. `AndroidGuidanceOutput.haptic` n’est appelé que par `OutdoorGuidanceRuntime.say`, pendant un guidage actif dont les annonces sont lancées.
2. **Formes** brèves et distinctes, `VibrationEffect.createWaveform(…, -1)`, jamais répétées, au plus 1,4 s : TICK 60 ms ; CONFIRM 2×120 ms ; WARN (hors tracé) 3×300 ms ; ARRIVE (arrivée) 2×600 ms. Le dédoublonnage reste celui de `CourseCues` (une clé n’est jamais redite, y compris après la reprise).
3. **Préférence** « Vibrations du guidage (téléphone en poche) », indépendante de la voix.
   - C’est un interrupteur `guidance-vibration` dans l’écran de guidage.
   - Elle est persistée dans les réglages existants : `Settings.guidanceVibration`, défaut vrai, journal chiffré via `vm.save("settings","preferences",…)`.
   - `MainActivity` la transmet à la sortie, ainsi que `Settings.haptics` (retour haptique de la vue écran allumé).
4. **Système** :
   - attributs `VibrationAttributes.USAGE_NOTIFICATION`, jamais d’alarme ;
   - **mode de sonnerie** : appliqué par le service vibreur d’Android aux vibrations de notification **et** vérifié par l’application (`RINGER_MODE_SILENT` : rien) ;
   - **Ne pas déranger** : le service vibreur ne l’applique pas aux appels directs, donc l’application le vérifie (`currentInterruptionFilter` différent de `ALL` : rien). Aucune permission d’accès à la politique n’est demandée : la lecture du filtre n’en exige pas.
5. **Annulation** à l’arrêt du guidage, à la fin de sortie et quand le guidage n’est plus actif (`silence()` appelle `cancel`).
   - **Pause de l’enregistrement ≠ arrêt des annonces** (sémantique `hold`) : la vibration en cours est interrompue et les annonces restent lancées.
   - Aucune position n’arrive pendant la pause, donc rien n’est dit ni vibré.
   - À la reprise, les annonces continuent sans répéter de clé.
6. **Preuves** : voir ci-dessous. **Un émulateur n’a pas de moteur de vibration** : la preuve logicielle (appel au vibreur, historique `vibrator_manager`) n’est pas une validation physique, qui reste à faire sur un Galaxy.

## Ouvert
- Validation physique sur un Galaxy : ressenti des vibrations en poche, Ne pas déranger et mode silencieux réels, voix française.
- Pause du guidage et reprise du guidage après mort du processus : sur l’appareil, non jouées (prouvées en JVM).
- Premier lancement à froid sous TCG : à comparer avec la base en installation neuve. Piste de banc : un lancement d’échauffement chronométré.
- #105 (Codex, d3e3ef11) qualifiée : compilation KO au SHA exact ; diagnostic JVM 90/90, natif 4/5 ; commentaire publié. À requalifier sur le prochain SHA de Codex.

## Prochaine étape exacte
1. Revue du propriétaire sur la PR #102 (brouillon ; pas de fusion automatique). Pas de nouveau code prévu de mon côté.
2. Dès que Codex publie un SHA corrigé de #105 : la requalifier dans un clone propre (`grok/qualif-codex-pr105-<sha>`), avec les mêmes commandes.
3. Si le propriétaire fournit un Galaxy : jouer la validation physique de la section « Ouvert ».
