# P0 — budget du test de sauvegarde chiffrée

Parent : `cc56fc68bfe359e274aee6f554e0e440783c0020`. Reçu indépendant consulté : branche `grok/qualif-codex-pr105-f10768ff`, commit `56d88a26635aee095e290d38a6fb5172971815ea`, `docs/evidence/grok/qualif-codex-pr105-f10768ff/RECU.md` §3–4. Diagnostic `679d313f` : 97,6 s encrypt + 60,0 s decrypt sous TCG ; scénario 5/5 sur ce diagnostic, pas sur notre SHA.

Seul test modifié : `NativeSportJournalTest.engagementsExceptionsZoneAndEncryptedRestoreSurviveReopenWithoutCreatingActivities`. Deux blocs `withTimeout(120_000)` bornent la préparation/lecture du dépôt puis la restauration/réouverture et ses vérifications. Le chiffrement et le déchiffrement sont entre ces blocs, comme le principe du test existant `NativeJournalRecoveryTest.encryptedBackupRestoreRejectsTamperWrongPasswordAndCollisionsAtomically` ; aucune réduction PBKDF2. Le mot de passe de fixture est effacé dans un `finally`, même si une assertion ou le déchiffrement échoue.

Toutes les assertions antérieures sont conservées : enregistrement idempotent, refus d'une modification périmée, occurrences déplacées, absence d'activité, sauvegarde restaurée identique, deux engagements, absence de tests, chiffrement et absence de fichiers en clair.

Exécuté : `git diff --check` ; comparaison statique des appels d'assertion avant/après ; vérification que `EncryptedBackup.kt` est inchangé. Aucun test Kotlin/ART exécuté ici, environnement Gradle connu incomplet. À qualifier sur le SHA publié (commentaire PR), jamais par réattribution des 5/5 du diagnostic : exécuter la classe native entière, vérification stricte ; le lanceur d'instrumentation doit prévoir le coût PBKDF2 (>158 s sur le TCG témoin) et conserver une borne globale du processus indépendante des assertions fonctionnelles.

Aucune clé, itération, algorithme ou garantie de sécurité modifiés. Suite : DST #27 et compatibilité #107. Pas d'APK utilisateur, fusion ou Release.
