# Outdoor 2027 : N5, N6, N9

Branche `grokbot/outdoor-n5-n6-n9-2027`. Base Codex au moment des premiers commits Outdoor : `261ae6d8`, puis fusion `d02e6d0b` dans `638b46c6`. Commits moteurs et parcours : `ce787a78`, `6ed4a315`. La copie chiffrée à l'écran, la date civile et ce dossier suivent `638b46c6`. PR brouillon #145, base `codex/beta-convergence-20261019`. Pas de fusion.

## Existant, laissé en place

Parcours longs, étapes, roadbook, GPX (y compris multiparties et LongGpx), cartes hors ligne par sections, enregistrement GPS, journal Outdoor et export de trace chiffré existent déjà. Ils ne sont pas réécrits.

Le relief déjà honnête est un profil le long du parcours : `RouteService.withElevation` interroge `ign_rge_alti_wld` quand l'appel en ligne a déjà eu lieu, ou les altitudes GPX, ou les courbes BD TOPO déjà dans un paquet `.omap`. Ce n'est pas une grille MNT. L'altitude des échantillons GPS n'est pas un relief.

`OutdoorRoadbookStore` et les traces vivent dans des dossiers chiffrés séparés. Le journal publie une activité canonique `outdoor-$id` avec l'observation `outdoor:$id`. Aucune deuxième base de sorties n'est créée.

## Ajouté

Un univers partagé, dossier `noBackupFilesDir/outdoor-universe`, même alias Keystore que le journal Outdoor (`programme-sport-outdoor-journal-v1`), aucun alias nouveau.

| Fonction | État |
| --- | --- |
| N5 créer, renommer le modèle, réordonner, états, parcours, trace, activité, notes, arrêts déclarés, proposition, carnet de route | Fait dans le moteur et l'écran |
| N5 survit à la fermeture | Fait : réouverture du dossier chiffré |
| N5 annulation d'une modification | Fait : un niveau, écran et moteur |
| N5 sauvegarde portable et restauration additive | Fait. Moteur `EncryptedBackup`, et écran : mot de passe de 12 à 256 caractères, fichier choisi avec `CreateDocument` ou `OpenDocument`. Pas de permission de stockage. L'archive n'embarque pas les traces GPS. Un contenu différent déjà présent n'est pas écrasé. Le mot de passe est effacé, il n'est pas journalisé |
| N5 activité créée parce qu'une journée est planifiée | Non. Le texte de l'écran et la proposition le disent |
| N6 tracé en relief si des altitudes sourcées existent | Fait, Canvas Compose, sans dépendance nouvelle |
| N6 maille de zone | Seulement si des courbes déjà ouvertes forment une surface assez épaisse. Un profil seul reste un tracé, pas un MNT |
| N6 zone sans altitude | 2D conservée, bouton 3D fermé, explication affichée |
| N6 mêmes parcours et même repère entre 2D et 3D | Fait |
| N9 chronologie vécue et expédition seulement planifiée | Fait, projection du journal |
| N9 note, correction du modèle, suppression | Fait. La suppression n'efface ni la trace ni l'activité |
| N9 photo | Sélecteur Android `PickVisualMedia` ImageOnly, copie JPEG privée, côté le plus long 1600 px, source refusée au-delà de 20 Mo, copie refusée au-delà de 1 200 000 octets. Pas de `READ_MEDIA_IMAGES`. Pas de journal de l'URI ni de l'EXIF |
| N9 trace source absente | Géométrie nulle. Le parcours prévu ne la remplace pas |

Entrée utilisateur : bouton « Expéditions et carnet » dans le corps du planificateur. « Préparer la carte hors ligne » ferme l'univers, sélectionne le parcours dans `OfflineRouteController` et ouvre la feuille déjà existante. « Voir sur la carte » réutilise `showSavedRoute`.

## Limites honnêtes

- Aucune grille RGE ALTI ou BD ALTI n'est embarquée. L'écran ne déclenche pas un nouvel appel d'altitude. Il lit ce qui est déjà sur le parcours ou dans le viewport hors ligne ouvert.
- Une courbe sans `altitudeM`, ou un paquet non ouvert, ne fabrique pas de relief.
- La 3D est un maillage Canvas. Elle n'a pas été exécutée sur un GPU, un émulateur ou un Galaxy. Robolectric ne prouve ni le tactile réel, ni la fluidité, ni la batterie.
- Le sélecteur de photos n'est pas ouvert dans Robolectric. Seule la recopie JPEG est exécutée : un JPEG suivi de `GPSLatitude=48.858` ne conserve pas cette chaîne.
- La restauration portable n'a pas d'écran. Elle n'est pas branchée sur l'archive santé.
- `coverage2027()` n'est lu comme courant, périmé ou en échec que si le manifeste ouvert porte le même identifiant de parcours. Sinon un résumé existant reste « paquet présent, adéquation non revérifiée ».
- Pas de GPS second, pas de remplacement silencieux d'une trace, pas de permission nouvelle. Une permission large ou un envoi de données privées resterait une décision du propriétaire : elle n'est pas demandée ici.
- Variante Samsung non modifiée, aucun AAR de substitution.

## Licences et données

Reprise de `docs/OUTDOOR-2027-WORK-SOURCES.md`, sans extension :

- Altitude le long du parcours : API IGN `ign_rge_alti_wld`, ressource RGE ALTI, déjà appelée par le service de parcours. Ce n'est pas une mesure exacte ni une grille de zone.
- Courbes du paquet hors ligne : BD TOPO, métadonnées IGN / Licence Ouverte 2.0. Seulement les objets déjà extraits dans le rectangle du parcours.
- Fonds WMTS : attribution IGN dans le shell existant. Cette livraison n'ajoute pas de couche.
- Aucune source payante, aucune clé nouvelle.

## Gate intégré du SHA `6ed4a315`

Une seule invocation Gradle, code de sortie 1, durée 14 min 46 s, le 20 octobre 2026. Commande : `./gradlew --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :experience-2027:test :app-ui:testDebugUnitTest`. JDK 17 pour Gradle, `SPORT_TEST_JAVA_HOME` JDK 21. Base parente `261ae6d8`. Ce SHA ne contient pas encore la copie chiffrée à l'écran ni la date civile.

- `:app-ui:assembleDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 175 432 208 octets, horodatage fichier 2026-10-20 13:32:27 UTC. Signature debug de la machine, pas une signature Preview ni Release, pas un APK utilisateur.
- `:experience-2027:test` : 57 classes, 358 tests, 0 échec, 0 erreur, 0 ignoré. Horodatages XML de 2026-10-20T13:31:52.471Z à 2026-10-20T13:31:58.482Z.
- `:app-ui:testDebugUnitTest` : 299 fichiers XML, 1 394 tests, 1 échec, 0 erreur, 0 ignoré. Échec : `ExtendedRunningJourneyTest.FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity` sur SDK 34. Exception : `Le journal a changé. Vérifiez à nouveau le test.` dans `Repository.startBenchmark`. Ce test ne touche pas l'univers Outdoor. Relance isolée de la classe, code de sortie 0, `BUILD SUCCESSFUL` en 42 s, variantes 34 et 36. La suite complète n'a pas été relancée.

## Parcours Robolectric après l'écran de copie

`:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.OutdoorUniverseJourneyTest` sur les sources de la copie chiffrée et de la date civile, avant leur commit. 3 tests, 0 échec, 0 erreur, 0 ignoré, 6,937 s. XML 2026-10-20T13:50:28.011Z. Copie dans `docs/outdoor-2027/preuves/`.

Non exécuté : test instrumenté, GPS réel, GPU, Galaxy, sélecteur de photos ouvert, sélecteur de document ouvert. Robolectric ne les remplace pas.

La base Codex a ensuite avancé jusqu'à `d02e6d0b` (documents PHANTOM-02 seulement). Cette branche la reçoit par fusion, sans relancer le gate.
