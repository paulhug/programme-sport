# Relais Codex Test — sauvegarde native, capacité accélérée demandée

**Demande concrète, aucune session distante/Windows/Codex Test lancée.** Verdict actuel : INCOMPLET, PAS VERT. Aucun troisième run sur le banc cloud actuel.

Production exacte : `c60ea135ca76db6c484c58eae8233bec653fcd2d` + `d05a957e1aabf6fb5a7f5962a992dc299e2f3a4c`, reçus en `1e662253e2f48d5d00693be220ebc563866cb210`. Seul changement de production : tampon UTF8 borné8192,3JVMverts. Test nouveau reçu de `08128e710835351e4baf417874981d99d2dd1ecc`, fichier SHA256 `f191ea96f62e5946fc35718bb81bed6f119c382ad1f40c4adf8d346549cbe1d8`, byte-identique aux deux tentatives natives.

Capacité demandée : banc Android API34 dédié avec accélération matérielle si émulateur, ADB explicite, utilisateur déverrouillé, ActivityManager/Keystore disponibles. Un téléphone jetable convient également au runner normal ; aucune permission Santé/Samsung ou nouvelle clé n'est nécessaire au scénario. Les coûts observés sur TCG4CPU/16GiB ne suffisent pas à attribuer le timeout au seul environnement : une comparaison accélérée est requise.

Source harness BACKUP ONLY, sans le nouveau test C6 rouge :

```sh
git clone --single-branch --branch codex/native-backup-qualification-wip-20261102 \
  https://github.com/paulhug/programme-sport.git native-backup-disposable
```

Figer le SHA source communiqué avec le relais et vérifier l'empreinte du fichier de test. Construire dans ce clone isolé avec SDK Samsung officiel1.1.0 autorisé (empreinte vérifiée par Gradle), clé Debug autorisée EXISTANTE, vérification stricte et1worker. Aucune clé ou AAR propriétaire dans la branche. Ne pas transformer une compilation verte en qualification native. Les hashes des APK historiques et la commande de build sont conservés dans les preuves ; toute nouvelle compilation doit produire son propre manifeste APK/source.

Sélection exécutable UNIQUE :

```sh
flock /tmp/experience2027-gradle.lock python3 tools/native-durability/ui_platform.py \
  --serial SERIAL_JETABLE_EXPLICITE --adb /chemin/vers/adb \
  --disposable-install \
  --apk /chemin/vers/app-ui-debug.apk \
  --test-apk /chemin/vers/app-ui-debug-androidTest.apk \
  --classes 'com.programmesport.adaptive.NativeAmbitionBackupRoundTripDeviceTest#encryptedOver50MiBRetainsDurablePathAndRejectsBrokenArchivesWithoutPartialWrites' \
  --timeout 3600 --output /tmp/native-backup-authorized
```

Sur émulateur explicitement possédé, le mode `--headless-backend` est disponible pour cette méthode exacte seulement ; il consigne les erreurs d'interface et ne les qualifie pas. Il refuse les erreurs de l'app cible et tout autre test. Sur téléphone, utiliser le runner normal. Refuser tout journal existant sans marker `fixture-only` : installation/profil neuf ou fixture déjà attestée uniquement, jamais pm clear ou ajout manuel de marker pour contourner la garde. Le test prépare lui-même ses bases nommées SYNTHETIC et les supprime ; aucune purge globale ni écriture dans un journal utilisateur.

Preuves partielles acquises : archive54111809octets (>50MiB),416événements, tas192MiB ; refus tronqué/corrompu sans modification ; rollback réel après205insertions SQLCipher et journal initial intact ; premier restore normal retourné. **Non acquis** : comparaison finale des événements/références, réouverture/idempotence/intégrité complète, stagingClean et JUnit complet. Le deuxième run a atteint3600s inchangées puis arrêté la seule fixture, PID absent confirmé.

Attendre1casJUnit complet,0failure/error/skip, puis `exactEventsAndReferences`, `reopenAndRetryExact`, `stagingClean`, `complete` vrais avant toute réception native verte. Conserver les artefacts et leurs hashes, le JSON `files/native-ambition-backup-roundtrip.json`, le timeout éventuel et le scope backend. Aucune attente de production ni assertion de données ne doit être modifiée pour obtenir un vert. C6 GUI/Galaxy/réseau réel demeurent hors de ce relais.
