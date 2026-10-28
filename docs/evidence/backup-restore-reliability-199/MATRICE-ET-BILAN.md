# Fiabilité sauvegarde / restauration — livraison GrokBot (#199)

Base vérifiée : `codex/integration-experience-190-20261027` @ `364ecc1a6abf1bed370e5bc1215be68045f9cd6e`  
Branche : `grokbot/backup-restore-reliability-199`  
Environnement d’exécution des tests : JVM Temurin 21, Robolectric Framework SQLite — **pas** une preuve Samsung / SQLCipher appareil.

## Cartographie (lots A–F issue #199)

| Lot | Contenu issue | Statut |
|---|---|---|
| **A** Cartographie des contrats | Journal chiffré, Santé portable, Outdoor distincts ; exclus : clés, consentements auto, caches | **préexistante** + doc ci-dessous |
| **B** Round-trip fidèle pluriannuel | Journal sportif multi-années encrypt→restore→reopen ; Santé multi-années ; Outdoor segments | **preuve nouvelle** journal + **préexistante** Santé/Outdoor |
| **C** Refus transactionnels | mdp, troncature, corruption, annulation, schema, version crypto, collision id, tête plus récente | **preuve nouvelle** + **préexistante** |
| **D** Cohérence imports / clés / consentements | tête locale, corrections personnelles, `HEALTH_CORRECTION_ID_CONFLICT`, consentements non restaurés | **preuve nouvelle** (assertion discriminante + conflit id) |
| **E** Gros historiques | hôte ≥10 000 ; Samsung 20 000 exécuté avec AAR ; mémoire échantillonnée sans seuil chrono | **preuve nouvelle** 10k + **exécuté** 20k (hôte JVM, pas Galaxy) |
| **F** Livrable | PR #231 draft, matrices, SHA, limites, recette physique documentée | **cette livraison** |

## Correctifs de production réellement nécessaires

| Correctif | Statut |
|---|---|
| `HealthPortableStore.restore` : cleanup `portable_restore_seen` en `try/finally` (`DROP TABLE IF EXISTS`) ; primaire préservée ; DROP en `addSuppressed` ; DROP en succès propagé | **déjà livré** (HEAD précédent `17700a8e`) — non recommencé |
| Nouveau format / schéma / KDF / clé / protocole crypto | **aucun** |
| Refonte UI / séance active / C0–C2 / signatures / APK | **aucun** |
| Hook d’injection DROP concurrent à une erreur primaire | **non ajouté** (risque / surface) → cas **non démontré** (cleanup après échec primaire déjà prouvé via annulation mid-restore + table absente) |

## Matrice scénarios (preuve nouvelle | préexistante | non exécuté | non démontré)

### Journal sportif (EncryptedBackup + Repository.restore)

| Scénario | Preuve |
|---|---|
| Round-trip pluriannuel (activités 2022–2026, objectifs, GoalProgram, changements P4 pause/reprise, révision cible, suppression, observations, conversations) encrypt→decrypt→restore→reopen | **nouvelle** `SportJournalBackupReliabilityCampaignTest.multiYearEncryptedRoundTrip…` |
| Schema hors plage (`Versions.DB+1`) | **nouvelle** (campagne journal) ; aussi **préexistante** `RepositoryRestoreSafetyTest` |
| `RESTORE_EVENT_ID_CONFLICT` | **nouvelle** + **préexistante** `RestoreSafetyAuditTest` / `RepositoryRestoreSafetyTest` |
| `RESTORE_NEWER_REVISION_CONFLICT` (objectif local plus récent) | **nouvelle** + **préexistante** `BackupConvergenceSafetyTest` |
| Version EncryptedBackup ≠ 1 | **nouvelle** (campagne journal) + **préexistante** `EncryptedBackupTest` |
| Mauvais mot de passe / journal intact | **nouvelle** + **préexistante** `EncryptedBackupIntegrationTest` / `EncryptedBackupTest` |
| Taille excessive plaintext | **préexistante** `EncryptedBackupTest.refusesWeakOrUnboundedPasswordAndOversizedPayload` |
| Résurrection suppression locale | **préexistante** `RepositoryRestoreSafetyTest` / `RestoreSafetyAuditTest` |
| UI export/import chiffré | **préexistante** `EncryptedBackupIntegrationTest` |

### Santé portable (HealthPortableStore)

| Scénario | Preuve |
|---|---|
| Multi-années / révisions / suppressions / DST / corrections / idempotence / consentements absents de l’archive | **préexistante** (cette PR) `BackupRestoreReliabilityCampaignTest.multiYear…` — **échantillon**, pas un stress 10k journal |
| Refus transactionnels (mdp, troncature, corruption, annulation) + compteurs SQL | **préexistante** `…transactionalRefusals…` |
| Tête locale plus récente **et** correction personnelle locale prioritaire ; consentements `auto_choice` / `hc_auto_choice` inchangés ; `retainedLocalHeads >= 1` **sans** terme vacueux | **nouvelle** (renfort) `…localNewerHeadAndPersonalDecisionWin…` |
| `HEALTH_CORRECTION_ID_CONFLICT` (même id, contenu différent) → restore refusée, local intact, pas de reçu | **nouvelle** `…conflictingCorrectionId…` |
| Volume hôte ≥10 000 : restitution (échantillon + counts), cancel → 0 partial, heap échantillonné **sans** seuil chrono | **nouvelle** `…tenThousandHostRecords…` |
| Volume 20 000 SamsungTest | **exécuté** ici avec `-PsamsungSdkAar=…` : `HealthBackupVolumeTest` vert (JVM Framework SQLite — **pas** SQLCipher Galaxy) |
| DROP cleanup en échec **concurrent** à erreur primaire (suppressed) | **non démontré** (pas de hook d’injection) ; cleanup après primaire **prouvé** (table absente après cancel/mdp) |
| Concurrence multi-thread restore | **non démontré** (contrat mono-transactionnel ; pas de changement de contrat) |

### Outdoor (archive distincte)

| Scénario | Preuve |
|---|---|
| Segments GPS, pauses/reprise, identité, doublons, mauvais mdp, autre clé appareil | **préexistante** `OutdoorTraceBackupTest` / `OutdoorTraceRestoreJourneyTest` |
| Continuité notebook (pauses, gaps, points isolés) | **préexistante** `OutdoorTraceContinuityTest` |
| Transaction globale Outdoor+journal+Santé | **volontairement non créée** (archives distinctes) |

### Archive chiffrée pages (data-local)

| Scénario | Preuve |
|---|---|
| Volume structurel 40×50 sans chrono | **préexistante** `EncryptedArchiveTest.largeScaleHistoricalArchive…` |
| Corruption / mauvaise clé / limites | **préexistante** `EncryptedArchiveTest` |

## Commandes réellement exécutées (JDK 21)

```bash
export JAVA_HOME=/home/box/jdk21
AAR=/workspace/samsung-sdk/1.1.0/libs/samsung-health-data-api-1.1.0.aar

./gradlew :app-ui:testDebugUnitTest -PsamsungSdkAar=$AAR \
  --tests com.programmesport.adaptive.BackupRestoreReliabilityCampaignTest \
  --tests com.programmesport.adaptive.SportJournalBackupReliabilityCampaignTest \
  --tests com.programmesport.adaptive.HealthPortableRecoveryTest \
  --tests com.programmesport.adaptive.HealthPortableRoundTripTest \
  --tests com.programmesport.adaptive.RepositoryRestoreSafetyTest \
  --tests com.programmesport.adaptive.RestoreSafetyAuditTest \
  --tests com.programmesport.adaptive.OutdoorTraceBackupTest \
  --tests com.programmesport.adaptive.OutdoorTraceRestoreJourneyTest \
  --tests com.programmesport.adaptive.OutdoorTraceContinuityTest \
  --tests com.programmesport.adaptive.BackupConvergenceSafetyTest \
  --tests com.programmesport.adaptive.EncryptedBackupIntegrationTest \
  --tests com.programmesport.adaptive.HealthBackupVolumeTest \
  :engine-core:test --tests com.programmesport.EncryptedBackupTest \
  --tests com.programmesport.PortableHealthBackupTest \
  :data-local:testDebugUnitTest --tests com.programmesport.healtharchive.EncryptedArchiveTest
```

### Résultats

| Suite | Tests | Échecs |
|---|---:|---:|
| app-ui ciblée (ci-dessus) | **45** | **0** |
| engine-core EncryptedBackup + PortableHealthBackup | **14** | **0** |
| data-local EncryptedArchiveTest | **17** | **0** |

Preuve volume 20k (extrait `app-ui/build/reports/health-backup-volume.json`) : 20 000 records, ~16,8 Mo chiffrés, heap échantillonné ; environnement déclaré « JVM / Robolectric native SQLite ; not SQLCipher Galaxy ».

## Procédure de recette physique SQLCipher / Galaxy (non exécutée ici)

1. Installer un build **debug/preview** signé hors CI sur Galaxy (SQLCipher réel, pas Framework SQLite).
2. Créer un historique sportif pluriannuel + décisions Santé + une trace Outdoor (données personnelles de test uniquement).
3. Exporter sauvegarde journal chiffrée + archive Santé portable + trace Outdoor (trois flux distincts).
4. Modifier localement (nouvelle révision, suppression, correction personnelle, consentement).
5. Restaurer chaque archive : vérifier refus (mdp, collision, tête plus récente) puis succès ; relancer l’app (process death) et relire.
6. Confirmer que `auto_choice` / `hc_auto_choice` n’ont pas été réécrits par une restauration Santé.
7. Conserver captures / reçus hors dépôt public ; ne pas exporter de secrets ni keystore.

**Cette livraison ne qualifie pas l’appareil.** Seuls les tests hôte JVM ont été exécutés.

## Hors scope confirmé

Pas de modification des runtimes de séance active, C0/C1/C2, branches Claude, `main`, Release, APK, signatures.
