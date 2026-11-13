# C-18 — collecteur natif, qualification encore à recevoir

Le besoin de C-18 est `Chapters.book` sur cinq ans hors Main (< 250 ms), puis une galerie de 300 signatures fluide à 60 images/s. Les benchmarks `ChaptersBenchmarkTest`/`ChaptersLongJournalTest` existants sont JVM. `NativeOutsideAppTest` concerne C-15 à C-17 ; il ne mesure pas C-18.

Le nouveau sélecteur est :

`com.programmesport.adaptive.NativeChaptersPerformanceDeviceTest#collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification`

Il faut une **nouvelle paire D20 app/test** contenant cette méthode, reçue avec son SHA source exact, ses empreintes et le certificat D20 historique. Aucun changement de signature ni nouvelle clé. La candidate16 ne contient pas cette méthode et ses acquis ne sont pas rejoués. L'admission D20 existante (identité app/test, même source, même certificat, UID et marqueur jetable) reste obligatoire avant le scénario. Pas de `pm clear`, aucun reset/import de journal par ce collecteur.

Codex Test Local peut exécuter, après admission de cette paire, en remplaçant seulement les deux valeurs :

```sh
adb shell am instrument -w -r \
  -e class com.programmesport.adaptive.NativeChaptersPerformanceDeviceTest#collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification \
  -e nativePlatformFixture true \
  -e nativeD20IsolatedFixture true \
  -e nativeSourceSha SHA40_DE_LA_PAIRE_ADMISE \
  -e nativeChaptersPerformanceFixture c18-v1 \
  -e nativeChaptersPerformanceRun c18-IDENTIFIANT_UNIQUE \
  com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner
```

L'identifiant de passage doit respecter `[a-z0-9][a-z0-9-]{7,39}` (par exemple `c18-20261104-01`). Aucun opt-in réseau : ce scénario n'en utilise pas. Le collecteur n'installe pas de paquet ni de marqueur.

Conserver la sortie instrumentation complète, le XML produit par le banc Test Local s'il en produit un, et la valeur JSON de `INSTRUMENTATION_STATUS: native_chapters_c18=`. Le JSON porte SHA source, identifiant, dates UTC, modèle commercial (`Build.MODEL`), niveau SDK, dimensions de la fenêtre en pixels, densité Android et fréquence déclarée par son Display, mesures monotoniques, phase et échec éventuel. Aucun numéro de série, identifiant matériel ou compte. La fréquence déclarée du Display est un contexte, jamais un FPS observé ; `physical_display_fps` reste nul. Absence de JSON, refus d'admission ou échec JUnit ne valent jamais collecte acquise. Le scénario ne fabrique aucun XML de réussite.

## Périmètre exact

- La galerie utilise son monde **en mémoire et synthétique**, distinct des profils de lecture : 300 séances closes/activités, trois séries par séance, cinq signatures dans chacun des 60 mois de 2021–2025. Le « maintenant » du monde galerie est fixé au 1er janvier 2026 : le livre inclut donc aussi le chapitre courant 2026 et son mois `m-2026-01` vide (zéro activité et aucune signature). L’oracle CW078 exige **6 chapitres dans l’ordre 2026 → 2021, 61 mois et toujours 300 signatures** ; les cinq années de séances ne sont ni étendues ni complétées par des faits inventés. Les identifiants et mois sont vérifiés, et `back_squat` doit exister une seule fois dans le vrai ContentPack avant le rendu des signatures (aucun repli vers un exercice inconnu). Ce n'est ni une lecture Room, ni un journal réel de cinq ans, ni une preuve de performance d'import/chargement des faits. `repository_read_time_ns=null` le rappelle.
- Les trois profils `book_profiles` reprennent **sans modification** `ChaptersBenchmarkTest.denseWorld` de la source `d3defdcf29b347bed92b2243aee7c6474d0901da` : 36, 2 000 puis 10 000 activités déterministes (`Random(n)`), départ le 27/10/2021 et répartition sur 1 826 jours, « maintenant » fixé au 27/10/2026 midi Europe/Paris. Le générateur choisit cinq sports ; chaque activité de force produit une séance close de trois séries. Le nombre réel de séances/séries est rapporté, jamais approximé comme un nombre garanti. Les dates effectives minimale/maximale sont rapportées : la petite échelle est clairsemée, elle n'invente pas 60 mois remplis.
- Ces trois mondes et `AnatomyV2.default.exercises` sont préparés **hors des fenêtres de mesure**. Leur préparation a sa propre durée `book_profile_preparation_ns`. Chaque profil rapporte activités/faits observés, séances closes/séries, anatomie, zone et horizon ; puis première lecture `Chapters.book` et 5 lectures répétées pour 36/2 000 ou 3 pour 10 000. Les durées sont en nanosecondes monotones et le critère `< 250 ms` est rapporté séparément pour chacune, sans fabriquer de visa.
- L'ordre est fixe 36 → 2 000 → 10 000 → monde galerie. Tout se déroule dans le même processus d'instrumentation, hors Main : les lectures précédentes peuvent réchauffer JIT/caches. « Première lecture » signifie première de ce monde, **pas** processus froid. Aucun oracle historique ni mesure avant/après n'est exécuté ; l'égalité des livres répétés protège seulement la stabilité de la même implémentation. Le chemin, SHA source et SHA256 du corps exact du générateur sont dans le JSON.
- Le monde galerie garde ses mesures séparées `gallery_world_first_book_read_ns` / `gallery_world_repeat_book_reads_ns` (3 répétitions) : elles ne sont pas substituées aux profils 36/2 000/10 000.
- La vraie `Story2027` et sa galerie sont montées dans l'`androidx.activity.ComponentActivity` déjà fournie par `ui-test-manifest` en debug/D20. `MainActivity` et son accueil éditorial ne sont pas ouverts ; aucun journal, préférence ou archive de l'application n'est écrit/effacé par le scénario.
- Douze glissements sont injectés comme vrais événements Android, avec intervalles réels de 16 ms, au moyen du pilote de toucher existant. La galerie doit être atteinte, contenir 300 œuvres et changer de signatures visibles. Aucun déplacement de caméra, saut programmatique de liste ou renderer substitué.
- `FrameMetrics` natifs de la fenêtre sont conservés bruts : VSYNC prévu et durée totale, uniquement dans la fenêtre monotone des gestes, avec compte des notifications perdues. Zéro geste, moins de deux frames exploitables, durée invalide, galerie immobile ou notification perdue font échouer la collecte. Aucun seuil FPS n'est inventé. Ces callbacks ne sont **pas** une mesure de présentation physique de l'écran : `physical_display_fps=null`. Pour le verdict 60 images/s, Test Local doit compléter par sa mesure système/Perfetto et sa revue selon les critères Claude.
- Les écouteurs sont retirés, le HandlerThread arrêté/joint et l'ActivityScenario fermé, y compris en échec. `collection_complete=true` n'est émis qu'après ce nettoyage ; `performance_qualified=false` reste toujours explicite. Un JUnit réussi qualifie seulement le protocole de collecte, jamais C-18 complet.

Aucune exécution native, compilation, mesure appareil ou qualification performance n'est acquise par l'ajout de ces fichiers. Une éventuelle mesure Room des faits reste séparée : ce collecteur ne la remplace pas.

Réception de compilation Debug officielle et Lint : source `8fc99ce0`, [preuves](../evidence/native-c14-c18-20261104). Aucun JUnit/appareil exécuté ; la variante D20, son admission et ses mesures restent à recevoir.
