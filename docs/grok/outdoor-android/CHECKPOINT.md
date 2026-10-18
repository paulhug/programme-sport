# CHECKPOINT Outdoor Android (Grok)

Mis à jour le 18/10/2026 à 20:10 (heure de Paris).

- Branche : `grok/outdoor-android-2027`. Base `ec3874e8` (22b3f3ab + 53a675ec + reçu de la #101). PR brouillon #102.
- Dernier SHA poussé : `9c2d25af201ba755944c98ace219451097147fa7`.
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
Voir `docs/evidence/grok/outdoor-android-2027/RECU.md`. Résumé :
- `:outdoor-follow:test` 52/52.
- Guidage Robolectric 8/8, `OutdoorRoute2027JourneyTest` 13/13, `V2InteractionsTest` 2/2.
- Échecs hérités de la base 53a675ec : 2 engine-core et 12 app-ui, identiques sur la base. Ils sont réglés comme hors périmètre.
- Émulateur grok-ps34 (TCG) : `journal` 6/6 ; `guidance` 2/2 après correctif (le run 1 a révélé le bogue TTS). La voix est `UNAVAILABLE` sur l'image AOSP : aucun moteur, rien n'est lu. Aucun test sur un Galaxy.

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
- Voix réellement lue non prouvée : il faudrait un appareil ou une image avec un moteur TTS.
- Les 14 échecs hérités relèvent de la branche de Codex (catalogue, sports, manifeste, libellé « extraits »).

## Prochaine étape exacte
1. Mettre à jour la description de la PR #102 (`/workspace/q99/oa/pr102.md`).
2. Domaines restants de l'inventaire, tous P (déjà dans le produit) :
   - FAIT (OutdoorGuidanceGpxTest 2/2) : guidage sur tracé GPX importé, segments non raccordés ;
   - FAIT : un parcours conservé est relu avec la même clé ; le retirer efface son roadbook (`AppModel.delete`, `forgetStored`) ;
   - la phase `service` du banc avec le guidage (même position via le fournisseur de test).
