# D20 — observation du niveau des clés Keystore existantes

Ce cas complète la qualification physique sans ouvrir de dépôt ni appeler une
factory pouvant créer une clé. Il lit `KeyInfo` sur les alias exacts déjà utilisés
par les factories produit, dans l'UID du paquet D20 admis. Aucune clé de fixture
ne remplace une clé absente. Aucune clé, passphrase, donnée de santé, identité
d'appareil ou information de compte n'est exportée.

## Admission et périmètre

Le banc local utilise seulement la prochaine paire D20 app/androidTest intégrant
ce cas, construite et reçue au même SHA source avec la signature existante. La
source16 ne contient pas ce cas. Ce document n'autorise aucune installation,
nouvelle signature, initialisation, migration de marqueur ni réinitialisation.
Les procédures déjà admises du banc restent applicables.

L'instrumentation exige successivement :

1. La classe **et** la méthode exactes, le sélecteur complet sans autre cas,
   l'opt-in dédié ci-dessous, un SHA40 minuscule et un UUID v4 canonique.
2. `requireNativeD20Fixture()` inchangé : véritables identités app/test et cible,
   SHA compilés/installé/argument concordants, signature, UID, opt-in D20 et
   marqueur privé déjà conforme. Aucun repli Debug.
3. Le journal chiffré existant et son enveloppe `journal-key-v1.bin` ou sa sauvegarde
   AtomicFile `.bak`, sans lien symbolique sur ces fichiers ni sur `no_backup`.
4. L'alias existant de la clé d'enveloppement du journal dans AndroidKeyStore.

Un refus n'initialise ni ne répare l'état. Il n'y a ni `clear`, suppression,
remplacement d'alias, création de clé ni nettoyage après le test. Les getters
Android de répertoires peuvent assurer leurs dossiers ; aucune écriture de fichier
applicatif n'est demandée par ce cas. Le marqueur d'admission est seulement lu.

## Sélection unique pour Codex Test Local

Après réception de la paire et des préconditions, fournir au runner D20 existant :

| Argument | Valeur exacte |
| --- | --- |
| `class` | `com.programmesport.adaptive.NativeKeystoreSecurityDeviceTest#reportsExistingFactoryKeySecurityWithoutCreatingOrExportingKeys` |
| `nativePlatformFixture` | `true` |
| `nativeD20IsolatedFixture` | `true` |
| `nativeSourceSha` | SHA40 exact de la paire reçue |
| `nativeD20KeystoreSecurityFixture` | `existing-production-keyinfo-v2` |
| `nativeKeystoreSecurityRun` | nouvel UUID v4 minuscule consigné pour cette observation |

Runner :
`com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner`.
Ne pas sélectionner la suite entière, ajouter un autre test ou utiliser le runner
personnel Debug. Aucun accès réseau, autorisation Santé/GPS ni fournisseur IA
n'est nécessaire. Ne pas rejouer AppModel, Five, archives volumineuses ou carte
pour obtenir cette mesure indépendante.

## Reçu et portée exacte

Conserver le statut `native_keystore_security` avec la sortie JUnit. Le JSON porte
`contract`, `source`, `run`, `sdk`, `measurement_api`, `observation_completed`,
les huit valeurs de `levels` et les huit valeurs correspondantes de `details`.
Il ne contient pas d'alias ni de secret. Le contrat v1 est refusé : il ne conservait
pas les métadonnées précises à côté des niveaux agrégés.

| Rôle du reçu | Factory existante observée |
| --- | --- |
| `journal_enveloppement` | `DatabaseKeyStore` |
| `sante_archive_enveloppement` | `HealthDataFiles` |
| `sante_import_attente` | `HealthSyncCipher` |
| `outdoor_et_atelier` | `EncryptedOutingPersistence`, clé également réutilisée par le brouillon Atelier |
| `assistant_identifiants` | `EncryptedCloudKeyStore` |
| `assistant_budget` | `EncryptedCloudBudgetStore` |
| `cartes_hors_ligne` | `OfflineMapFiles` |
| `samsung_archive_confirmee` | `SamsungArchiveFiles` |

Les valeurs sont strictement `MATERIEL`, `LOGICIEL` ou `INCONNU` :

| Métadonnée de la clé réelle | Valeur du reçu |
| --- | --- |
| API31+ : `TRUSTED_ENVIRONMENT`, `STRONGBOX` ou `UNKNOWN_SECURE` | `MATERIEL` |
| API31+ : `SOFTWARE` | `LOGICIEL` |
| API31+ : `UNKNOWN`, valeur non reconnue ou lecture indisponible | `INCONNU` |
| API23–30 : `isInsideSecureHardware == true` / `false` | `MATERIEL` / `LOGICIEL` |
| Alias facultatif absent, clé non AES/SecretKey, métadonnée non concordante ou lecture refusée | `INCONNU` |

Sur API31+, une valeur inconnue ou une erreur ne déclenche jamais de repli vers
l'ancien booléen. Android garantit `UNKNOWN_SECURE` au moins équivalent au TEE ;
la valeur agrégée `MATERIEL` ne prouve **jamais StrongBox spécifiquement**.

`details` conserve le nom Android exact contrôlé :
`SECURITY_LEVEL_TRUSTED_ENVIRONMENT`, `SECURITY_LEVEL_STRONGBOX`,
`SECURITY_LEVEL_UNKNOWN_SECURE`, `SECURITY_LEVEL_SOFTWARE` ou
`SECURITY_LEVEL_UNKNOWN`. Une future valeur non reconnue est
`SECURITY_LEVEL_UNRECOGNIZED`. Le booléen historique est explicitement
`LEGACY_INSIDE_SECURE_HARDWARE_TRUE` ou `LEGACY_INSIDE_SECURE_HARDWARE_FALSE`.
Les observations indisponibles sont distinguées par `ALIAS_ABSENT`,
`NOT_SECRET_KEY`, `KEYINFO_ALIAS_MISMATCH`, `KEYINFO_UNAVAILABLE`,
`GENERAL_SECURITY_EXCEPTION`, `PROVIDER_EXCEPTION` ou `SECURITY_EXCEPTION`.
Ce sont des valeurs fermées, jamais du texte d'exception ou une donnée du fournisseur.

Un résultat JUnit réussi signifie que l'observation s'est achevée. Il ne signifie
pas que toutes les clés sont matérielles. Un alias facultatif absent reste
`INCONNU` sans génération. `LOGICIEL` ou `INCONNU` interdit de revendiquer une
garantie matérielle pour ce rôle ; cela ne crée pas un nouveau refus produit ou
une exigence StrongBox sans contrat correspondant.

Pour le journal et l'archive santé, la mesure porte sur **la clé d'enveloppement
de la passphrase**, pas sur l'exécution du chiffrement SQLCipher dans le TEE.
Elle ne qualifie ni biométrie, invalidation OEM, restauration, mort du processus,
écran verrouillé ni un autre appareil, UID, paquet ou alias. Aucun acquit de
chiffrement antérieur ne remplace ce reçu.

Références Android officielles :
[KeyInfo.getSecurityLevel](https://developer.android.com/reference/android/security/keystore/KeyInfo#getSecurityLevel()),
[UNKNOWN_SECURE](https://developer.android.com/reference/android/security/keystore/KeyProperties#SECURITY_LEVEL_UNKNOWN_SECURE),
[isInsideSecureHardware](https://developer.android.com/reference/android/security/keystore/KeyInfo#isInsideSecureHardware()).

## Vérifications avant intégration

- Politique initiale d'admission et classification v1 : **4/4 PASS hôte**, runtime source
  `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre
  `ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`, avec overlay explicite des deux
  nouvelles sources. Ce n'est pas une exécution des clés Android.
- Révision v2 : distinction TEE/StrongBox/UNKNOWN_SECURE, booléen legacy et causes
  d'indisponibilité conservées ; tests et compilation additionnels dans le dossier
  de preuves `v2`. Les traces v1 restent historiques et ne qualifient pas ce delta.
- Relecture indépendante des huit correspondances factory/alias, des admissions
  et de l'absence de génération, déchiffrement ou export : aucune réserve bloquante.
- Compilation Kotlin du cas AndroidTest et de sa politique : **PASS**, sur le
  classpath AndroidTest réel du même runtime16, avec classes de garde existantes
  et BuildConfig de test Debug réel. Aucun stub, DEX, APK ou accès appareil.
  Cette compilation ne transforme pas le profil Debug en D20.
- Les traces de compilation et tests sont conservées dans
  `docs/evidence/keystore-security-observation-20261103/`.
- **Aucune observation physique ni garantie matérielle n'est acquise dans ce lot.**
  La compilation consolidée puis la mesure unique sur le banc D20 restent à recevoir.
