# U — partition utilisateur explicitement possédée

Le CLI-partition-size utilisé par le banc désigne une partition système ; le paramètre userdata est disk.dataPartition.size. Références primaires : https://developer.android.com/studio/run/emulator-commandline et https://android.googlesource.com/platform/prebuilts/android-emulator/+/master/linux-x86_64/lib/hardware-properties.ini ; Android Test configure le nombre d'octets dans config.ini : https://github.com/android/android-test/blob/main/tools/android/emulator/emulated_device.py .

Work retire ce drapeau ambigu et configure userdata2147483648octets avec son chemin dans l'AVD possédé. Valeur précédente, valeur configurée et taille de l'image initiale sont mesurées (aucun path dans les reçus). TMPDIR des seuls sous-processus SDK/émulateur reste aussi dans la racine possédée. Le SDK garde ses images officielles, aucune suppression hors du dossier ; seuil6Gio, KVM, mémoire3Gio, deuxCPU et limites inchangés.

Ce défaut de configuration est identifié par lecture ; la partition réellement choisie auparavant n'était pas enregistrée et la cause complète de la consommation disque reste non attribuée. U doit produire son propre reçu.17tests accélérateur et4progression verts (21Python). Propriétés SDK non concernées conservées ; lien config refusé sans toucher au témoin extérieur. Aucun ART local.

Nouvelle campagne : compilation des fixtures seulement puis deux cartes pending-Q. Les6JUnit T acquis ne sont pas rejoués ; aucune bibliothèque, service, Santé, million de points ou lecteur acquis rejoué. Aucun APK utilisateur/clé/permission/Release.
