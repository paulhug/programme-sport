# CW076 — style CORE et libellés régionaux

Baseffb9302c714ae5708345c86f8cfc417c72671416 ; spécification Claude64fca74c01349f1e51b87e3361a739004bec9c77.
Patch cw076-core-style.patch :1688c8f9ac85c00c755d9a15a023f5419b6d3fa36984e659b9799e342517f5b3.
11fichiers :5production CORE,6tests/support. Aucun fichier app, journal, sauvegarde, dépendance ou verrou modifié.

Palette CW076 exacte, surfaces OMT distinctes, eau1à3px, bâti zoom14/60%, routes moins présentes et sans contour sous11/en sombre, sentiers/cycleways au-dessus des routes dès12, largeur1.6 au15 et tirets4-2. Noms de rue après15, sommets et cote réelle seulement, eau en italique, refuges/abris/eau sans commerces. Noms français vides reviennent au vrai nom source. Les archives OMT reprennent les mêmes couches géométriques, sans glyphes distants. Les libellés locaux conservent Role jusqu’au renderer ; plafonds MVT/PMTiles et nombre de libellés restent bornés.

Vérifications CLI finales :compilation Kotlin0 ;5classes JUnit/15cas,0échec/erreur/ignoré. Quatre documents de style (online/régional OMT, clair/sombre) validés par MapLibre style-spec26.5.1 sans erreur. Les filtres/expression de nom ont aussi été évalués réellement en deux thèmes. Le premier essai CLI avait un module Kotlin incorrect pour les symboles internal : son log est conservé, puis la compilation avec module-name ProgrammeSport_engine_core a réussi. Ceci n’est pas la qualification Gradle de tout le module.

Fonts : preuve GitHub des sources OFM dans ofm-font-source-proof.json (openfreemap-styles006ea579…). La distribution copie trois familles Noto depuis demotiles, pas les polices d’application ni un Noto Semibold. L’allowlist est limitée à ces trois familles et aux mêmes plages/taille de glyphes. Les endpoints glyphes actifs n’ont pas été vérifiés ici (assetsHTTP403). Root relaie cette substitution à Claude.

Aucun DEM/contour absent inventé, aucune affirmation de contraste des calques produit, de pixels S21+, de temps réel SDK ou de visa visuel. Health possède le renderer/fade/produit ; Journeys prépare les32captures. L’ancien helper RegionalMapStyle.json garde ses overlays privés hors de ce lot, l’app utilisant fragments/routeMapStyle.

received-source.json épingle chaque fichier. SUMMARY.json et logs/scripts/exportJSON gardent la preuve étroite. Aucun Gradle, CI, APK, appel payé ou ADB lancé. Le worktree reste /workspace/cw076-core-style ; intégration parent seule.
