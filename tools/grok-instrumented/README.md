# Banc instrumenté Outdoor (Grok)

Exécution **réelle** des tests `androidTest` Outdoor sur un émulateur jetable en émulation
logicielle. Aucun APK utilisateur, aucune signature Preview, aucune Release : APK debug et APK de
test construits localement, clé debug Android par défaut. Complète le banc Work
`tools/native-durability` sans le remplacer (classes et phases distinctes).

## Procédure

```sh
export ANDROID_HOME=/chemin/sdk JAVA_HOME=/chemin/jdk17
./gradlew :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --dependency-verification=strict
tools/grok-instrumented/avd.sh grok-ps34 5580          # TCG -accel off, jamais KVM, -wipe-data
python3 tools/grok-instrumented/run.py --serial emulator-5580 --output build/reports/grok-instrumented
# ou une partie : --phases journal,denied,service,death-kill,death-revoke   (--no-install pour réutiliser)
```

Le script refuse un appareil non émulé (`ro.kernel.qemu`/`ranchu`), désinstalle puis réinstalle la
seule fixture debug, coupe les animations et la pile Bluetooth du banc (boucle de démarrage AOSP sous
TCG), et consigne environnement, empreintes des APK et HEAD Git dans `results.json`.

`am instrument -w -r` est lancé **détaché sur l'appareil** (`setsid nohup`, sortie dans
`/data/local/tmp`) : sous TCG une coupure adb (redémarrage d'adbd, hôte chargé) ne perd plus
l'exécution ; l'hôte relit le fichier jusqu'à `INSTRUMENTATION_CODE`. Les lignes `TestRunner`
(début/fin/échec par cas) sont conservées à côté. Un cas ignoré, une hypothèse non satisfaite, un
crash ou une instrumentation incomplète ne sont jamais comptés réussis (code de sortie 1).

| Phase | Classe | Préconditions posées par le script |
| --- | --- | --- |
| `journal` | `OutdoorJournalDeviceTest` | aucune |
| `denied` | `OutdoorLocationDeniedDeviceTest` | installation neuve, aucune localisation accordée |
| `service` | `OutdoorLocationServiceDeviceTest` | `pm grant` localisation + notifications, appop `mock_location`, localisation système active |
| `death-kill` | `OutdoorProcessDeathDeviceTest` writer → `kill -9` (run-as) → reader | idem |
| `death-revoke` | writer → `pm revoke` localisation → reader | idem |
| `guidance` | `OutdoorGuidanceDeviceTest` (roadbook chiffré par l'AndroidKeyStore réel, voix française réelle ou absence déclarée) | aucune |
| `guidance-service` | `OutdoorGuidanceServiceDeviceTest` (service location réel, écran éteint, mêmes positions pour le guidage) | idem `service` |

## Limites

Émulateur AOSP API 34 x86_64, KeyMint logiciel (pas TEE/StrongBox), ext4 sur `/data` de l'invité,
GPS par fournisseur de test (`addTestProvider`), pas de Doze profond ni de politique d'énergie
Samsung, pas de One UI. Sous TCG les durées sont 30 à 100 fois celles d'un appareil : elles
servent d'ordre de grandeur relatif, jamais de mesure Galaxy.
