# Qualification native consolidée c60 — INCOMPLET, PAS VERT

Deux essais sauvegarde natifs : premier arrêté pour diagnostic, deuxième incomplet au délai3600s inchangé. Aucun troisième run. C6 GUI consolidé non exécuté ; source publiée backup only.

Base exacte `c60ea135ca76db6c484c58eae8233bec653fcd2d`. Aucune production hôte/domaine modifiée dans ce banc. Seuls le test C6 expérimental existant, le nouveau test sauvegarde reçu de `08128e710835351e4baf417874981d99d2dd1ecc` (empreinte source f191ea96…), et le runner de qualification sont ajoutés.

Le WIP rouge précédent `a4ecb59b88602e3327b7da924f4c2d9a791f2f24` est préservé sur la branche distante `codex/native-c6-counterproof-wip-20261102`, sans PR ni réception verte.

## Build et gate

Debug + AndroidTest stricts, SDK Samsung officiel 1.1.0, clé Debug existante, 1 worker : BUILD SUCCESSFUL en 4m08, 134 tâches exécutées. APK192970292octets SHA256 `9c1b6b40ac3c5d9ec56d2a094d47392b0e489cc3cb13ee7d2dfc28d0484ed4d4`, test `82438ac1e16740b864f604dbf182b53c08322ee06996d924123b4754e29d0a2d`.

Les définitions de classes réelles Samsung/transport et bibliothèques natives sont vérifiées séparément, de même que les flags BuildConfig Debug/private/Samsung=true. Le checker pédagogique complet INCHANGÉ reste rouge «Pedagogy coverage differs from the real catalogue» : hamstring_stretch, adductor_straddle_stretch, couch_stretch, downhill_walk manquent toujours. Aucune admission ou illustration inventée. Aucune lecture Samsung autorisée ou signature Samsung adaptée n'est prouvée. Aucun APK propriétaire livré.

## Interface : préflight refusé, zéro cas C6 consolidé exécuté

Banc AOSP API34 x86_64 officiel, SwiftShader/Vulkan logiciel, TCG sans KVM. Reboot2vCPU sous flock exclusif : boot87.45s puis ANR SystemUI KeyguardService. Le diagnostic système montre CPU pressure avg10=86.11%, CPU total99%, mémoire pressure0. Le cold boot4vCPU autorisé a une identité de boot réellement différente, mais reproduit l'ANR SystemUI après boot86.71s. Aucun watchdog Android ni délai produit n'a été modifié.

Un premier lancement4CPU avait été refusé car `adb emu kill` n'avait pas arrêté le précédent processus : il ne compte pas comme préflight4CPU. Fermeture SIGTERM du seul QEMU synthétique identifié, attente de sa sortie et vérification du boot_id ont corrigé ce défaut d'orchestration. Les logs complets restent dans /workspace/sport-native-consolidated.

**C6 UI suspendu, jamais présenté vert.** La carte b8 reste une preuve réutilisée distincte de rendu PNG synthétique ; ses sources/bibliothèques n'ont pas changé. Aucun réseau IGN/OSM réel, aucun Galaxy physique, aucun Windows/CodexTest lancé.

## Sauvegarde native headless : premier run incomplet diagnostique

Mode headless limité à l'unique méthode `NativeAmbitionBackupRoundTripDeviceTest#encryptedOver50MiBRetainsDurablePathAndRejectsBrokenArchivesWithoutPartialWrites`, émulateur jetable uniquement. Boot, ActivityManager, Keystore2, utilisateur déverrouillé et marker fixture tous vérifiés avant exécution. Les ANR d'interface sont conservés explicitement ; ce mode ne qualifie pas l'interface et refuse toujours les erreurs de l'app cible. Deux contrôles négatifs prouvent que C6 et une sélection de classe sans méthode sont refusés avant ADB.

Archive réellement produite : 54111809octets JSON (>50MiB), 54111870octets chiffrés, 416événements, tas maximal201326592octets. Le petit journal C7 initial et les deux refus tronqué/corrompu avec journal inchangé sont franchis. Le libellé canonical-insert-rollback est posé avant inspect : il NE prouve PAS que l'insertion SQL ait commencé.

La trace courante et finale montre `NativeConverter_decode → CharsetDecoderICU → StreamDecoder.read0/read → StreamingBackup.JsonValues.advance/value → StreamingBackup.inspect → BackupImportFile.inspect`. Le runner2836 est RUNNABLE et avance259ticks en2.615s (~un CPU entier). Le relevé initial top-p2798 à0CPU ne concernait que Main et ne prouve aucun blocage global. Le code StagedBackup.kt utilise un InputStreamReader non tamponné avec reader.read par caractère. Aucune attente SQLite/Keystore/Room n'est établie.

Arrêt diagnostic explicitement autorisé root le2novembre à10:19:33UTC, métriques/backtraces finales conservées, puis force-stop du SEUL processus synthétique. Le wrapper a terminé exit1 et libéré flock. **ABORTED_INCOMPLETE_NOT_GREEN**, pas de JUnit complet et aucun rollback/restauration/relecture final qualifié. Le délai3600s n'a pas été prolongé.

Ce constat a conduit au correctif backend borné8192 et aux3JVM ciblés décrits ci-dessous. La reprise2 a gardé le scénario/assertions natifs exacts ; aucun GUI tant que SystemUI reste en ANR.

## Reprise2 après correctif qualifié : terminal INCOMPLET, PAS VERT

Correctif auteur `d05a957e1aabf6fb5a7f5962a992dc299e2f3a4c`, reçu sélectivement sur c60 en `1e662253e2f48d5d00693be220ebc563866cb210` (blob StagedBackup.kt7223d5f77dd098d45913d5bf94df112113b9c64c identique). Seule production modifiée : InputStreamReader.buffered8192. Les3StreamingBackupTest JVM de l'auteur sont verts ; aucun nouveau test global de notre côté. Le test Android08128/f191 reste byte-identique.

Rebuild unique Debug+AndroidTest strict/officiel vert2m23,134tâches18exécutées. APK216017644octets SHA256 `684c8ca0248ceb3fe39a294b3f0a1aec6847bf3b0e8b6b4d2388572d1287e6ed`, test4863638octets `3655a563e772f1ec3c5e16a6a1b964ea608d0f074ab090dd229257f391bd2ebf`. Fichiers déplacés sans duplication dans /tmp/native-consolidated-run2-fixtures et protégés en lecture seule propriétaire. Le layout ZIP incrémental est plus gros, sans nouvelle entrée : somme de payload compressé +16octets ; aucune reconstitution/manipulation de l'APK. SDK réel/classes/flags vérifiés ; gate pédagogique complet toujours refusé.

Le préflight backend passe à nouveau. Le seul test sauvegarde a été exécuté, sous flock durant toute l'instrumentation, sans modification de scénario ni du délai3600s. L'inspection UTF8 initiale est franchie ; les traces ultérieures montrent un workerIO actif dans Entry.serializer.deserialize→StagedEntries.get, et non le précédent hotspot ICU. Le caller parent de get ne peut pas être identifié : l'unwind JIT s'arrête sur des frames anonymes. Aucun wait SQLite ou Keystore n'est démontré par cette trace. Cela n'établit PAS que le coût résiduel est exclusivement environnemental : TCG4CPU/cgroup16GiB sont observés, la part du runtime et de l'algorithme reste incertaine sans comparaison accélérée.

Assertions réellement franchies : archive54111809octets/416événements, deux refus tronqué/corrompu avec égalité du journal, trigger après205insertions SQLCipher provoquant un rollback, journal initial exact après rollback puis DROP du trigger. Le premier restore normal est retourné ; le dernier marqueur est encrypted-database-reopen-and-idempotence.

**Timeout3600s inchangé, exit1, complete=false.** Le runner a demandé le force-stop de la seule fixture et confirmé son PID absent, puis libéré flock. Aucun JUnit complet vert. exactEventsAndReferences, reopenAndRetryExact et stagingClean ne sont pas atteints : la relecture finale/idempotence/intégrité complète restent NON QUALIFIÉES. AUCUNE troisième tentative.

La source publiée pour un autre banc est BACKUP ONLY : nouveau NativeAmbitionBackupRoundTripDeviceTest et runner strict. Le test C6 expérimental présent mais non sélectionné dans les APK historiques est retiré de la source candidate ; sa provenance reste dans le WIPa4 distant séparé. Ni ce changement de source harness ni les compilations vertes ne constituent une validation native globale. La production candidate root ne doit recevoir sélectivement que d05 et conserver la réserve Android.
