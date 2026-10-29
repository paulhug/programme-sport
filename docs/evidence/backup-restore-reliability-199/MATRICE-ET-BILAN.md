# Réception sélective #231 → convergence #209 — sauvegarde / restauration

**Nature** : portage qualifié des correctifs et campagnes de la PR [#231](https://github.com/paulhug/programme-sport/pull/231) sur la tête actuelle de la convergence Android [#209](https://github.com/paulhug/programme-sport/pull/209).  
**Pas** une nouvelle conception de sauvegarde, **pas** un rejeu de l’audit L-CL-49 (#233), **pas** un cherry-pick de Jules [#229](https://github.com/paulhug/programme-sport/pull/229).

## Provenance

| Élément | Valeur |
|---|---|
| Base (#209) | `codex/integration-experience-190-20261027` @ `9592afcb5ed125e94dd8a72c5a078764586968d3` |
| Source (#231) | `grokbot/backup-restore-reliability-199` @ `67224b923c3e3e201b5ca3788a56418936c993a4` |
| Commits source | `17700a8e` (fix restore cleanup) · `67224b92` (campagnes + volume archive) |
| Branche de réception | `grokbot/receive-231-on-209-backup-restore` |
| Merge-base historique 209∩231 | `364ecc1a` (#209 a avancé depuis : Copilot IME / P4 — **préservés**, non touchés) |
| Environnement tests | JVM Temurin 21.0.13, Robolectric Framework SQLite — **pas** SQLCipher / Galaxy |

## Fichiers réellement portés

| Fichier | Action | Contenu |
|---|---|---|
| `data-local/.../HealthPortableStore.kt` | hunk #231 uniquement | `try/finally` + `DROP TABLE IF EXISTS portable_restore_seen` ; primaire préservée ; DROP en `addSuppressed` ; DROP en succès propagé |
| `data-local/.../EncryptedArchiveTest.kt` | +20 lignes #231 | `largeScaleHistoricalArchiveKeepsCursorAndEveryPageReadable` (40×50, sans seuil chrono) |
| `app-ui/.../BackupRestoreReliabilityCampaignTest.kt` | nouveau depuis #231 | campagne Santé portable A–E (Framework SQLite) |
| `app-ui/.../SportJournalBackupReliabilityCampaignTest.kt` | nouveau depuis #231 | round-trip journal pluriannuel + refus |
| `docs/evidence/backup-restore-reliability-199/MATRICE-ET-BILAN.md` | **réécrit** pour cette réception | ce document |

`git diff 9592afcb --` = uniquement ces chemins (zéro churn Copilot IME / P4 / UI / permissions).

## Garanties ciblées (inchangées de contrat)

- Restauration refusée ou en échec → données antérieures conservées ; table `portable_restore_seen` toujours nettoyée.
- Contrôles : archives corrompues / tronquées, mauvais mot de passe, révisions, suppressions, conflits d’identifiants, corrections personnelles, consentements Santé non restaurés.
- Aucune permission / autorisation révoquée recréée par restore.
- Archives **Santé**, **journal sportif**, **Outdoor** distinctes — **aucune** transaction globale fictive.
- Aucun changement de format, KDF, schéma, crypto, clés ou protocole.

## Matrice de preuve (sur **cette** base #209)

Légende : **exécuté** = réellement rejoué sur `grokbot/receive-231-on-209-backup-restore` · **préexistant** = déjà sur #209, rejoué ici · **absent #209** = présent seulement sur #231 historique · **non exécuté** = hors hôte local · **non démontré** = pas de hook d’injection.

### Santé portable

| Scénario | Preuve |
|---|---|
| Multi-années / révisions / suppressions / DST / corrections / consentements absents | **exécuté** `BackupRestoreReliabilityCampaignTest.multiYear…` |
| Refus transactionnels (mdp, troncature, corruption, annulation) + cleanup table | **exécuté** `…transactionalRefusals…` |
| Tête locale + correction personnelle ; consentements `auto_choice` / `hc_auto_choice` inchangés | **exécuté** `…localNewerHeadAndPersonalDecisionWin…` |
| `HEALTH_CORRECTION_ID_CONFLICT` → refus, local intact | **exécuté** `…conflictingCorrectionId…` |
| Volume hôte ≥10 000 (échantillon, cancel→0, heap sans seuil chrono) | **exécuté** `…tenThousandHostRecords…` |
| Volume 20 000 `HealthBackupVolumeTest` | **absent #209** (non porté ; reste sur #231 historique si besoin ultérieur) |
| DROP cleanup concurrent à erreur primaire (suppressed) | **non démontré** (pas de hook) ; cleanup après primaire **prouvé** |
| Round-trip / recovery préexistants | **préexistant exécuté** `HealthPortableRoundTripTest`, `HealthPortableRecoveryTest` |

### Journal sportif

| Scénario | Preuve |
|---|---|
| Round-trip pluriannuel encrypt→restore→reopen | **exécuté** `SportJournalBackupReliabilityCampaignTest.multiYearEncryptedRoundTrip…` |
| Schema hors plage / collision id / tête plus récente / mauvais mdp | **exécuté** campagne + **préexistant exécuté** `RepositoryRestoreSafetyTest`, `RestoreSafetyAuditTest`, `BackupConvergenceSafetyTest`, `EncryptedBackupIntegrationTest` |

### Outdoor (distinct)

| Scénario | Preuve |
|---|---|
| Segments / continuité / restore journey | **préexistant exécuté** `OutdoorTraceBackupTest`, `OutdoorTraceRestoreJourneyTest`, `OutdoorTraceContinuityTest` |
| Transaction globale Outdoor+journal+Santé | **volontairement non créée** |

### Archive pages chiffrées (data-local)

| Scénario | Preuve |
|---|---|
| Volume structurel 40×50 + corruption / mauvaise clé | **exécuté** `EncryptedArchiveTest` (17) |

## Commandes réellement exécutées (cette réception)

```bash
export JAVA_HOME=/usr/lib/jvm/jdk-21.0.13+9
AAR=/workspace/samsung-sdk/1.1.0/libs/samsung-health-data-api-1.1.0.aar

./gradlew :data-local:testDebugUnitTest --tests 'com.programmesport.healtharchive.EncryptedArchiveTest' \
  :engine-core:test --tests 'com.programmesport.EncryptedBackupTest' --tests 'com.programmesport.PortableHealthBackupTest' \
  :app-ui:testDebugUnitTest -PsamsungSdkAar=$AAR \
  --tests 'com.programmesport.adaptive.BackupRestoreReliabilityCampaignTest' \
  --tests 'com.programmesport.adaptive.SportJournalBackupReliabilityCampaignTest' \
  --rerun-tasks

./gradlew :app-ui:testDebugUnitTest -PsamsungSdkAar=$AAR \
  --tests 'com.programmesport.adaptive.BackupRestoreReliabilityCampaignTest' \
  --tests 'com.programmesport.adaptive.SportJournalBackupReliabilityCampaignTest' \
  --tests 'com.programmesport.adaptive.HealthPortableRecoveryTest' \
  --tests 'com.programmesport.adaptive.HealthPortableRoundTripTest' \
  --tests 'com.programmesport.adaptive.RepositoryRestoreSafetyTest' \
  --tests 'com.programmesport.adaptive.RestoreSafetyAuditTest' \
  --tests 'com.programmesport.adaptive.OutdoorTraceBackupTest' \
  --tests 'com.programmesport.adaptive.OutdoorTraceRestoreJourneyTest' \
  --tests 'com.programmesport.adaptive.OutdoorTraceContinuityTest' \
  --tests 'com.programmesport.adaptive.BackupConvergenceSafetyTest' \
  --tests 'com.programmesport.adaptive.EncryptedBackupIntegrationTest'

./gradlew :data-local:testDebugUnitTest
```

### Résultats (hôte JVM — **pas** Galaxy)

| Suite | Tests | Échecs |
|---|---:|---:|
| app-ui ciblée (campagnes + safety listées) | **44** | **0** |
| dont campagnes #231 portées | **7** (5 Santé + 2 journal) | **0** |
| engine-core EncryptedBackup + PortableHealthBackup | **14** | **0** |
| data-local `EncryptedArchiveTest` | **17** | **0** |
| data-local `testDebugUnitTest` complet | **37** | **0** |

## Différences de comportement vs #209 avant réception

- Sur échec **ou** succès de `HealthPortableStore.restore`, `portable_restore_seen` est toujours droppée (`IF EXISTS`) ; un échec de DROP ne masque plus l’exception primaire.
- Nouvelles campagnes de non-régression (Santé + journal) exécutables sur Framework SQLite.
- **Aucun** changement observable du clavier Copilote ni des transactions P4 (fichiers non touchés).

## Non exécuté / réserves physiques

1. Recette **SQLCipher / Galaxy** : **non exécutée** — procédure :
   - build debug/preview hors CI sur Galaxy (SQLCipher réel) ;
   - historique pluriannuel + décisions Santé + trace Outdoor de test ;
   - export des **trois** flux distincts ; mutations locales ; restore refus puis succès ; process death ;
   - confirmer que `auto_choice` / `hc_auto_choice` ne sont pas réécrits.
2. `HealthBackupVolumeTest` 20k : **absent** de #209, non porté dans cette réception.
3. DROP concurrent à primaire (suppressed) / restore multi-thread : **non démontrés**.
4. **Ne jamais** annoncer une qualification Galaxy à partir de Robolectric.

## Hors scope confirmé

Pas de modification de #209 / #226 / branches Claude / branche source #231 / Jules #229.  
Pas de C0/C1/C2, refonte UI, nouvelle permission, APK, signature, Release, fusion `main` ou convergence.
