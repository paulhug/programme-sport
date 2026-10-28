# Fiabilité sauvegarde / restauration — livraison GrokBot (#199)

Base vérifiée : `codex/integration-experience-190-20261027` @ `364ecc1a6abf1bed370e5bc1215be68045f9cd6e`  
Branche : `grokbot/backup-restore-reliability-199`  
Environnement d’exécution des tests : JVM Temurin 21, Robolectric Framework SQLite — **pas** une preuve Samsung / SQLCipher appareil.

## Cartographie (inchangée)

**Couvert par les archives existantes**
- Journal sportif chiffré (`EncryptedBackup` / restauration `LocalStore.restore`)
- Snapshot Santé portable (`HealthPortableStore` + `PortableHealthBackup`) : révisions, heads/tombstones, liens, corrections personnelles
- Traces Outdoor portables (`OutdoorTraceBackup`)

**Exclus volontairement** (contrats déjà documentés dans le code) : clés, permissions / consentements auto (`auto_choice`, `hc_auto_choice`), imports non terminés, caches volatils, keystore Android.

## Correctif de production

`HealthPortableStore.restore` : nettoyage de `portable_restore_seen` en `try/finally` avec `DROP TABLE IF EXISTS`.
- En cas d’échec de restauration, l’exception primaire (mot de passe, corruption, annulation) reste visible ; un échec de DROP est `addSuppressed`, jamais avalé silencieusement.
- En cas de succès, un échec de DROP remonte.

Aucun nouveau format, KDF, schéma ou mécanisme crypto.

## Bilan PR Jules #229

| Élément Jules | Décision | Motif |
|---|---|---|
| Intention try/finally autour du restore | **Conservée / réécrite** | Nettoyage systématique utile |
| `catch (Throwable) {}` silencieux | **Rejeté** | Masque les vrais défauts de cleanup |
| Fichiers `.orig` | **Rejeté** | Parasites |
| `patch_*.diff` | **Rejeté** | Parasites |
| Test chronométré `< 10000 ms` | **Rejeté** | Seuil machine-dépendant |
| Volume structurel archive chiffrée (cursor + replay, sans chrono) | **Ajouté ici** | Remplace le test chronométré |
| Régressions atomicité / multi-années / consentement | **Absentes chez Jules → ajoutées** | Campagne A–E |

Pas de cherry-pick de #229.

## Matrice scénarios

| ID | Scénario | Preuve exécutée |
|---|---|---|
| A | Aller-retour multi-années, révisions, suppressions, fuseaux DST, corrections, idempotence | `BackupRestoreReliabilityCampaignTest.multiYear…` + RoundTrip existant |
| B | Mauvais mot de passe, troncature, corruption, annulation mid-restore ; données antérieures intactes ; cause primaire non masquée | `…transactionalRefusals…` + Recovery / OutdoorTrace |
| C | Tête locale plus récente conservée ; historique auditable | `…localNewerHead…` |
| D | Consentements non restaurés | assertions `auto_choice` / `hc_auto_choice` dans A et C |
| E | Volume structurel sans seuil de temps | `EncryptedArchiveTest.largeScaleHistoricalArchiveKeepsCursorAndEveryPageReadable` (40×50) ; volume 20k SamsungTest **non** exécuté ici (source set Samsung) |

## Commandes réellement exécutées

```bash
JAVA_HOME=…/jdk21 ./gradlew :engine-core:test \
  --tests com.programmesport.EncryptedBackupTest \
  --tests com.programmesport.PortableHealthBackupTest

JAVA_HOME=…/jdk21 ./gradlew :data-local:testDebugUnitTest \
  --tests com.programmesport.healtharchive.EncryptedArchiveTest

JAVA_HOME=…/jdk21 ./gradlew :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.BackupRestoreReliabilityCampaignTest \
  --tests com.programmesport.adaptive.HealthPortableRecoveryTest \
  --tests com.programmesport.adaptive.HealthPortableRoundTripTest \
  --tests com.programmesport.adaptive.RepositoryRestoreSafetyTest \
  --tests com.programmesport.adaptive.RestoreSafetyAuditTest \
  --tests com.programmesport.adaptive.OutdoorTraceBackupTest \
  --tests com.programmesport.adaptive.EncryptedBackupIntegrationTest
```

Résultat app-ui pertinent : **32 tests, 0 échec** (JDK 21).  
Sous JDK 17, les classes annotées `@Config(sdk=[34,36])` échouent à l’initialisation Robolectric SDK 36 (`Android SDK 36 requires Java 21`) — limitation d’hôte, pas un défaut produit.

## Non exécuté / réserves

- `HealthBackupVolumeTest` (20k, source set Samsung) : non lancé sans AAR Samsung.
- Aucun test instrumenté appareil / SQLCipher Galaxy / restauration Samsung réelle.
- Pas de modification des runtimes de séance active, C0/C1/C2, ni formats crypto.
