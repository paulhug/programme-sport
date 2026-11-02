# C10 / #336 — qualification code partielle, natif NON EXÉCUTÉ

Base candidate et HEAD distant vérifiés : `5c8f3a61f9b8eb610d8e71200b5f79ed352bff9a`.
Source Copilot distante revérifiée après exécution : `d79017fc9df37dba01ec6c34dda0905903595d0d` ; merge-base réel source↔candidate : `46744d53538a806575235b3cdf3aa9a939971615`.
Réception sélective inchangée : quatre fichiers seulement, source `14a83ab90ab18685ccc6e72ab9a119e2c7cfdfec` ; hashes exacts dans SOURCE-SHA256SUMS.
L'arbre propre de #337 a été réutilisé ; ses refs et preuves restent conservées, aucun code CW044 n'est dans cette branche.
Aucun correctif parallèle aux composants Copilot, aucune dépendance/SDK/signature/GPS/cache/réseau/permission/Main/AppModel/IA modifié.

**8/8 NativeRenderWitnessTest verts**, 0 échec/erreur/ignoré, 0,020s, exécutés UNE fois ici : le delta auteur ne livrait pas d'artefact XML fiable à réutiliser.
**compileDebugAndroidTestKotlin réussie** : classe NativeMapPerformanceDeviceTest.class réellement produite, hash conservé ; BUILD SUCCESSFUL2m39.
Commande : `flock /tmp/experience2027-gradle.lock bash /tmp/c10-maplibre-qualification-run.sh`.
Scripts exacts conservés : Java17/test21, Gradle9.6, SDK Samsung officiel requis, vérification stricte, un worker, garde disque1,5GiB. Log et hash brut conservés (espaces terminaux retirés seulement).
SDK MapLibre réel13.6.1 verrouillé : AAR SHA256 `3863ef506991b590270e1418129a44b98d73da31251c011dc440ea6121fb01aa`, identique à la vérification ; aucun faux SDK.
Signatures javap conservées : tile7arguments, 9opérations exactes, frame3arguments et add/remove listeners disponibles.

Inspection : opt-in begin/end ; tableaux/agrégats de taille constante, compteurs saturants, purge des métriques à end et close/onDispose existants du diagnostic.
Les deux listeners de rendu/tuiles du delta sont retirés explicitement à dispose ; contrôle statique et API réelle, pas une preuve de lifecycle natif exécuté.
Le scénario exige le clone debug jetable marqué et le flag nativePlatformFixture ; reprend NativeMapScene/OutdoorPositionProbe et le fetch raster synthétique existants.
Statuts : uniquement métriques/compteurs et type de fournisseur synthétique ; aucun nom de trajet, URL, identifiant de source ou coordonnée retenu/publié par le témoin.
Style prêt, premier callback post-style, premier callback SDK complet et premier chargement SDK de tuile sont séparés ; un événement absent reste null.
Cadence de callbacks≠FPS affichage/GPU, ni temps d'exécution d'une frame ; pixels visibles et FPS GPU sont explicitement non_mesure dans les statuts.

**Réserves ouvertes : aucune exécution native/AVD/S21+/S25+, aucune mesure de fluidité ou de délai physique, aucune optimisation ni APK propriétaire.**
Le fournisseur de la future instrumentation est synthétique et sans réseau : il ne qualifie pas le chargement IGN/réseau réel ni la cause des saccades S25+.
Pas de campagne native avant candidate consolidée ; #336 reste l'unique PR auteur, aucun doublon ou fusion n'est produit par cette qualification.
