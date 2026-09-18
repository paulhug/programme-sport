# État du projet — bêta groupée 0.22.0 contrôlée

**17 septembre 2026 : commencer par `../HANDOFF.md`.** Le banc est restauré et la progression descriptive course/ruck terminée. APK essai 2 construit avec la signature existante : 0.22.0/code 30, moteur 0.22.0, Room 16, pack 1.6.0.

- 592 tests applicatifs réussis : 255 moteur, 66 connecteurs, 271 Android locaux ; zéro échec, erreur ou test ignoré.
- 14 tests des outils (9 sécurité + 5 restauration), 22 contrôles APK, zéro erreur lint et trois avertissements existants.
- OSV : 124 coordonnées runtime, aucun avis connu renvoyé ; bibliothèques SQLCipher, licence et alignements 16 Kio conformes.
- Preuve native 0.21 conservée : 11/11 cas séparés puis 11/11 groupés. Pas de nouvelle instrumentation 0.22 : sources de chiffrement inchangées et comparées octet à octet.
- Nouvelle vue **Progrès → Course / ruck**, sans modification du schéma ni invention des données manquantes.

Sources compilées : `fc42e686e18cbfe78613b03b87e31fd08b5cf25248d2b7018ae6a44010eaac9b`.

APK : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.

La bêta 0.22 regroupe les lots depuis la précédente version envoyée 0.15.0. L’installation sur le téléphone n’est pas confirmée. Suivre `RECETTE-BETA-0.22.md` : sauvegarde récupérable, mise à jour sans désinstallation, analyse Play Protect et essais groupés.

`release_go=false` : Galaxy S25+/Android 16, journal personnel, Keystore matériel, gros historiques, santé réelle, Doze et Play Protect restent à recetter. Aucune V1 complète ni publication publique n’est déclarée.

Prochaine reprise : retour de recette groupé, puis une fonction ouverte choisie dans `COUVERTURE.md`. Ne pas recommencer SQLCipher ni le banc depuis zéro. Restaurateur : `tools/restore_android_toolchain.py` ; guide : `RESTAURATION-BANC-0.22.md`.

« ?? » demande un état réel immédiat, pas une réussite inventée. Aucun travail ne se poursuit en arrière-plan après la remise.
