# Preview CI110 — deux mises à niveau AVD

Source `833e8abfc64538bfcb9b0b994363854d2faf6dc9`, Android 15/API 35. Même APK signé dans les deux essais, 175 687 096 octets, SHA-256 `0456714def72fd9aa8c459a4fd425a5a4565ad7464c2b20ee16d3683ea643070`, certificat historique Preview `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Provenance CI110, source dans le DEX, signature locale et empreintes installées vérifiées.

## D56 conservé — 225 → 833

Upgrade par `adb install -r`. UID et date de première installation conservés.

- [Accueil après relance](d56/accueil-apres-upgrade.png), Musculation 17 minutes présente.
- [Carte OpenFreeMap chargée](d56/carte-apres-upgrade.png).
- [Objectif D56 conservé](d56/objectif-apres-upgrade.png).
- Mauvais secret synthétique sur l’export D20 acquis. Refus visible sans défilement, champ conservé. Le message indique « Mot de passe incorrect ou sauvegarde endommagée. Le journal n’a pas été modifié. ».
- Bon secret local ensuite, aperçu de cinq événements au format 18, puis Annuler. Journal toujours à deux entrées, sauvegarde d’origine conservée.

## Preview historique du 10 octobre — eaa99 → 833

Upgrade par `adb install -r`, sans effacement. UID et date de première installation conservés. Le contrôle concerne la réouverture des données existantes.

- [Accueil après relance](oct10/accueil-apres-upgrade.png) et [carte chargée](oct10/carte-apres-upgrade.png).
- Journal, une activité Musculation du 7 novembre à 10:25, durée 135 secondes, note « Arrêtée : seul le réalisé est compté. ».
- Séance et sources, une série Marche facile de quatre minutes au poids du corps.
- Mesure manuelle de 72,4 kg du 7 novembre à 10:24, contexte « SYNTHETIQUE UPGRADE OCT10 ».
- Un avertissement système « System UI isn't responding » est apparu au premier lancement de cet AVD. Le choix Wait a permis la reprise de l’interface. Les contrôles ci-dessus ont ensuite abouti.

## Inventaire S21+ en lecture seule

Utilisateur 0 seul. Preview absente, y compris des paquets conservés après désinstallation. D20 b91 code 59, Debug 0.48.0 code 58, leurs AndroidTest et datalocal.test présents. Les cinq APK portent le certificat Debug historique dd4472. L’inventaire JSON contient les versions, empreintes, signatures et états par utilisateur.

Les deux fixtures sont conservées. La visite S21+ attend le feu vert explicite de Work. Aucun test général ni campagne CI lancé par le banc.
