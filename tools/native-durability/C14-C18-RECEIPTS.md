# Réception hôte des JSON C14 / C18

Python 3.9+, bibliothèque standard, lecture seule. Aucun outil exact n'a été trouvé dans `tools/native-durability` avant cet ajout. Contrat lu dans les deux collecteurs centraux à `0d563e4055e755179016c2ff5bf0a2ca6112f095` :

- `NativeDigitalBodyC14DeviceTest.kt` : SHA256 `56eeff5c52e16da17dbec6203d1a0682f041834f2b21b323f2bc1811e089a7ab`.
- `NativeChaptersPerformanceDeviceTest.kt` : SHA256 `8d2f71c983cfbfa190d2b9f7272c0c0efeb00a63ae65f9b49a4eb22e2ce2f229`.

Exporter **la valeur JSON** du statut instrumentation `nativeBodyC14Receipt` ou `native_chapters_c18` dans un fichier, sans enveloppe texte `INSTRUMENTATION_STATUS`. Fournir indépendamment le SHA de la paire D20 admise et l'identifiant exact passé au banc :

```sh
python3 tools/native-durability/c14_c18_receipt.py c14 body.json --source SHA40 --run RUN_ID
python3 tools/native-durability/c14_c18_receipt.py c18 chapters.json --source SHA40 --run RUN_ID
```

Code 0 signifie une collection déclarée complète/cohérente ; code 1 refuse le reçu (partiel, source différente, types/valeurs ou contrat incohérents). Le JSON source et son SHA sont conservés ; l'outil ne le réécrit pas. Fichier régulier, pas de symlink dans le chemin, maximum 4 Mio, clés JSON dupliquées refusées. Source/run attendus ne sont jamais inférés du reçu. Conserver l'admission D20 et stdout/XML séparément : **cet outil n'authentifie aucun appareil, APK ou origine physique**.

C14 : trois étapes exactement `scene` (150 ms), `layer` (250 ms), `region` (100 ms), dans cet ordre ; horloge `SystemClock.elapsedRealtimeNanos` ; délai **appel d'action → disponibilité sémantique Compose, surcharge de harnais incluse**. Ni rendu d'écran ni GPU. `sceneColdStart=false`, monde de 74 activités/74 séances, fin/nettoyage, UTC et contexte cohérents. Le booléen de budget doit représenter strictement `elapsedNs < targetMs × 1_000_000`.

C18 : profils canoniques ordonnés 36/2000/10000 avec identité du générateur, date/zone et comptes/dates exacts reproduits par son algorithme Java Random déterministe ; nombre de répétitions exact (5/5/3), temps nanosecondes entiers et booléens du budget 250 ms cohérents. Le code ne réexécute pas le générateur Java ni ne certifie la provenance des faits déclarés. Galerie cinq ans/60 mois/300 signatures, exercice produit, 12 gestes, changement déclaré de signatures visibles, au moins deux vrais enregistrements **déclarés** FrameMetrics positifs dans la fenêtre de gestes, aucun callback perdu. Le reçu reste sans mesure Room, sans FPS physique, sans oracle historique ni comparaison avant/après. Les lectures utilisent `elapsedRealtimeNanos`, la fenêtre de gestes `System.nanoTime`, les frames `FrameMetrics.INTENDED_VSYNC_TIMESTAMP`, conformément au collecteur ; aucune conversion inventée ni FPS déduit des compteurs.

**Un budget dépassé n'est pas une incohérence** si son booléen vaut false : cette collection reste lisible pour revue. À l'inverse, une collection incomplète ou des callbacks perdus ne deviennent pas recevables. Toute sortie positive conserve `performance_qualified=false`, `physical_origin_authenticated=false`, `claude_style_visa=false`. Aucun visa C14/C18, esthétique ou performance ne découle du code de sortie.

```sh
python3 -m unittest discover -s tools/native-durability -p test_c14_c18_receipt.py -v
```

Les neuf tests emploient uniquement des JSON **synthétiques**, `SYNTHETIC-NOT-A-DEVICE` / `synthetic-host-only`, en répertoire temporaire : source/run/nettoyage, horloge/UTC/types/étapes, profils/budgets, galerie/frames/drops et absence de visa même au-dessus des budgets. Ces tests n'exécutent ni Android, Gradle, ADB, activité, réseau ni code application. Ils ne produisent aucune preuve physique.
