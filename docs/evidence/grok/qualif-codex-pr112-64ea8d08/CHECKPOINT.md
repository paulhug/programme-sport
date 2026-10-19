# CHECKPOINT — qualification PR #112 (Oki)

- 02:19 (heure de Paris) : HEAD distant vérifié `74c4b8c75af20abcf0ee789b57ed03e2f4d8bb47`, verrou `/workspace/QUALIF-LOCK` pris.
- 02:22 : compilation stricte à 74c4b8c7 : **ÉCHEC** `:experience-2027:compileKotlin`, `ProgressUniverse.kt:147:46 Unresolved reference 'from'` (voir `depasse-74c4b8c7-P1-compilation/`).
- 02:25 : la tête passe à `64ea8d084c8b7e008070da59a50b505564996315` (docs et `tools/beta-convergence/` seulement : code identique). Résultat 74c4b8c7 **marqué dépassé**, qualification reprise sur 64ea8d08.
- Conservation des preuves antérieures : `conservation/CONSERVATION.txt` (blobs #110/#111 identiques, Outdoor #102, DST #27, empreinte du pack).
- Correctif diagnostique : `grok/fix-codex-pr112-64ea8d08-progression` @ `24f471a6` (ne qualifie pas le SHA Codex).
- En cours : compilation exacte 64ea8d08, puis campagne ciblée sur la branche diagnostique.
- 02:30 : compilation exacte 64ea8d08 : même échec (`codex-64ea8d08/P1-compilation`).
- 02:33–02:44 : branche diagnostique 24f471a6 : compilation OK ; JVM 403/406 ; Robolectric planning+tractions 47/47 ; Santé/Outdoor/communs 95/98 ; hérités/noms 93/99 ; tractions 3 répétitions 12/12 ; APK de test construites.
- 02:45 : correctifs de tests 6932b26a (`grok/fix-codex-pr112-64ea8d08-tests`) : 21/21. Témoins de base 91521b3c et 8eab4968 : les 3 échecs Experience y existent déjà.
- PR draft #114 (compilation) et #115 (tests, empilée).
- En cours : instrumenté sur grok-ps34 (TCG, -accel off).
- 02:55 : RECU.md publié (sans l'instrumenté) ; émulateur grok-ps34 en démarrage TCG depuis 02:44, script /workspace/q112-out/run-instr.sh en attente du boot.
- 03:00 : instrumenté essai 1 interrompu (émulateur arrêté par le chien de garde QEMU à 02:52 sous charge hôte, aucun cas exécuté). Essai 2 lancé (pid émulateur 542340, TCG). Le script /workspace/q112-out/finalize.sh publie instr-24f471a6/, arrête l'émulateur et libère le verrou.
- 03:01 : tête 57461b2c (02:50, Codex reçoit #115 et corrige D-112-01) ; reçu 64ea8d08 marqué dépassé ; campagne exacte 57461b2c lancée (/workspace/q112-out/run-5746.sh, publication automatique sur grok/qualif-codex-pr112-57461b2c).
