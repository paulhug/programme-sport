# D47 — style régional local et profils explicites

Base `eaacc6d4` avec fondation vectorielle `bfa19912`. Aucun fichier renderer/NativeMap/transport/catalogue modifié.
La palette du fond online est désormais partagée avec le style régional : clair/sombre, routes avec liseré, sentiers et eau. Les fichiers PMTiles existants et leurs données restent intacts.
API `RegionalMapStyle.fragments(path, metadataJson, attribution, dark)` : sources/layers/attribution locaux, identifiants `regional-*`. Aucun `glyphs`, `sprite` ou symbole texte : noms existants via `RegionalLabels` et bitmaps de la police du téléphone.
Le JSON historique `RegionalMapStyle.json` garde sa signature compatible et accepte `dark` optionnel ; cette ancienne API reste expressément dédiée au schéma régional historique.
Détection metadata bornée : 1 Mio, profondeur16, 64 couches/64 champs ; IDs uniques et champs legacy vérifiés. Instructions de ressources distantes interdites.
OpenMapTiles et schéma mixte : refus explicite avant publication par `RegionalAtlas.fromArchive`, aucun emprunt des couches `water` au lecteur legacy. Le lecteur OpenMapTiles et ses libellés locaux compatibles restent un contrat à développer, pas une capacité annoncée.
Styles locaux et online ont exactement les mêmes couleurs de fond/sentiers ; absence de végétation/bâtiments/relief dans l'extrait legacy reste absence. Aucun détail cartographique inventé.
Parcours synthétiques réels PMTiles : publication, réouverture, noms locaux, deux thèmes, octets/tailles/provenance conservés ; tentative d'import incompatible garde l'ancien paquet prêt.
Qualification :17 cas uniques reçus. Initialement16PASS/1échec de banc (helper de mort JVM omis) ; après ajout du helper source inchangé, le seul cas concerné est PASS. Aucun rejeu global ni effacement de l'échec initial.
Compilation Kotlin2.4.20 avec plugin serialization et vraies classes régionales ; runtime et empreintes joints. Les deux JSON passent le validateur officiel MapLibre26.5.1 sans erreur.
Aucune requête de tuile/police, aucun téléchargement, aucune APK, aucun Android/PixelCopy/FPS/S21+ qualifié. Le raccord du renderer constitue un lot séparé après la qualification actuellement figée.
