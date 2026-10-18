# Tests Android instrumentés réellement exécutés — Outdoor (Grok, 18 octobre 2026)

Branche `grok/android-instrumented-20261018`, partie du HEAD de la PR #95
(`1e126ae860140425baacab6d27b05bee7e13ea1e`, branche Work `work/substantial-convergence-20261017`).
Aucun APK utilisateur, aucune signature Preview, aucune Release, aucune fusion. Work intègre
sélectivement. Claude conserve l'Experience : aucune interface modifiée.

## Environnement réellement utilisé

- Hôte partagé x86_64, 8 cœurs, 16 Gio. **KVM non utilisé** : il a provoqué
  `kernel BUG at arch/x86/kvm/x86.c:702` puis `kvm_spurious_fault` lors de sessions précédentes.
- Émulateur Android 37.2.12, AVD **propre** `grok-ps34` (aucun AVD d'un autre agent réutilisé),
  série `emulator-5580`, `-accel off` (TCG), `-gpu swiftshader_indirect`, `-no-snapshot`,
  `-wipe-data`, 4 vCPU, 3 Gio.
- Image `system-images;android-34;default;x86_64`, empreinte
  `Android/sdk_phone64_x86_64/emu64x:14/UE1A.230829.036.A1/11228894:userdebug/test-keys`,
  SELinux Enforcing, `/data` en ext4 (dm-38).
- Profil d'affichage proche du Galaxy S25+ en FHD+ : 1080 × 2340, 450 dpi. **Ce n'est pas un
  Samsung** : ni One UI, ni Samsung Health, ni KeyMint TEE/StrongBox, ni capteurs, ni Doze/énergie Samsung.
- Banc : animations à 0, pile Bluetooth du banc coupée (boucle de démarrage sous TCG).
- Démarrage à froid ≈ 10 min ; un cas avec PBKDF2 600 000 itérations ≈ 3 à 12 min sous TCG.

Procédure et limites : [tools/grok-instrumented/README.md](../../tools/grok-instrumented/README.md).

## Défauts trouvés sur Android et corrigés

| # | Reproduction instrumentée (avant) | Cause | Correction | Régression |
| --- | --- | --- | --- | --- |
| GK-I-01 | `portableBackupRestoresIntoAppPrivateStorageUnderAppSelinux` échoue : `AccessDeniedException` ; `avc: denied { link } … untrusted_app … app_data_file` ([preuve](../evidence/grok-instrumented-20261018/01-avant-correction/selinux-avc-link.txt)) | `importAbsent` publiait par `Files.createLink` ; la politique SELinux Android n'accorde jamais `link` aux applications : **toute restauration de trace chiffrée échouait sur tout appareil**. Robolectric (ext4 hôte) ne pouvait pas le voir. | Publication par `rename(2)` atomique ; vérification sans suivi de lien et renommage sous un moniteur par racine que prend aussi chaque `append` (aucun remplacement d'identité, aucune troncature par une fin périmée). | Instrumenté 6/6 vert ; `OutdoorRestorePublicationTest` (concurrence 4 instances, lien symbolique en destination) |
| GK-I-02 | `OutdoorLocationDeniedDeviceTest` : `ForegroundServiceDidNotStartInTimeException`, **processus de l'application tué** ([preuve](../evidence/grok-instrumented-20261018/01-avant-correction/denied.instrument.txt)) | Sans permission, `command()` appelait `startForegroundService()` puis le service s'arrêtait sans `startForeground()` : Android tue alors l'application. Robolectric n'applique pas ce contrat. | Refus **avant** `startForegroundService()` dans `command()` (message existant conservé) ; refus Android du démarrage capturé sans crash. | Instrumenté vert (2 passes) ; `OutdoorRecordingCommandGuardTest` |

## Tests instrumentés exécutés (AVD grok-ps34, API 34, TCG)

| Classe#cas | Résultat | Preuve |
| --- | --- | --- |
| `OutdoorJournalDeviceTest` (6 cas : Keystore réel et réouverture, trame finale déchirée, chiffré altéré, clé Keystore perdue, restauration SELinux, non-remplacement) | 6/6 PASSED après correction (1 échec avant) | `03-emulateur-journal/` |
| `OutdoorLocationDeniedDeviceTest#startWithoutLocationPermission…` | PASSED (crash avant correction) | `04-…`, `05-…` |
| `OutdoorLocationServiceDeviceTest#duplicateStartWhileRecordingCreatesNoSecondRecording` | PASSED | `05-…`, `08-…` |
| `OutdoorLocationServiceDeviceTest#recordingContinuesInBackgroundAndScreenOff…` (premier plan, HOME, écran éteint, pause avec libération GPS, reprise, fin, aucune requête après la fin, persistance, suppression) | PASSED (passe 5, 2/2 dans la classe) | `08-emulateur-service-vert/` |
| `OutdoorProcessDeathDeviceTest` writer → `kill -9` du PID (run-as) → reader | reader PASSED : aucun service relancé, aucune requête GPS, trace persistée INTERRUPTED, fin explicite sans point inventé | `05-…` |
| `OutdoorProcessDeathDeviceTest` writer → `pm revoke` localisation → reader | reader PASSED (Android tue le processus à la révocation) | `05-…` |

Les tests JVM/Robolectric ciblés (41 cas, 7 classes) sont verts après correction :
`02-jvm-apres-correction/`.

## Non exécuté / non couvert

- **SAF** (`CreateDocument`/`OpenDocument` de `OutdoorRecordingPanel`) : les écritures sont dans des
  lambdas Compose ; un test instrumenté n'exercerait que `ContentResolver`, pas le code produit, et
  piloter DocumentsUI sous TCG n'est pas fiable. À faire par Work : extraire l'écriture/lecture
  (`openOutputStream(uri,"wt")`, `InputLimits.read`) dans une fonction testable, puis un
  `DocumentsProvider` de test (révocation → `SecurityException`, ENOSPC → `IOException`).
- Rotation / recréation d'Activity : non exécutée sur l'émulateur (`ActivityScenario` perd son Activity après écran éteint sous TCG) ; couverte seulement par Robolectric. `ActivityScenario.close()` est toléré dans ce scénario, jamais ses assertions.
- Doze profond, App Standby, restrictions d'énergie Samsung, GPS réel, perte de signal réelle,
  coupure électrique, reboot, KeyMint matériel : **Galaxy physique requis**.
- Suites Work existantes (`tools/native-durability`) non relancées : hors périmètre de ce lot.

## Pour Work / Galaxy S25+

1. Intégrer sélectivement `7934d270` (deux correctifs produit + deux classes de régression JVM).
2. Galaxy : démarrer une sortie, écran éteint 20 min puis 2 h, vérifier positions continues et
   notification ; symptôme d'échec : trou de trace sans marque d'interruption.
3. Galaxy : restaurer une trace `.psoutdoor` exportée ; symptôme d'échec (ancien code) :
   « restauration refusée » systématique.
4. Galaxy : refuser la localisation au premier démarrage ; symptôme d'échec : fermeture de l'application.
