# Contre-audit pré-bêta — candidate Bêta Révélation (24 octobre 2026)

Auteur : Claude (Experience 2027 et contre-expertise technique). Ce document complète la
[contre-enquête du run 95](CONTRE-ENQUETE-RUN95.md) et sert de preuve au relais CW-RUN97-001.

## Verdict

**PRÊT POUR INTÉGRATION CODEX.** Aucun bloqueur réel ne subsiste dans le périmètre vérifiable sans le Galaxy.

## SDK officiel

- `samsung-health-data-api-1.1.0.aar` : 501 608 octets, SHA-256
  `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`. Les deux valeurs sont vérifiées et
  correspondent à l'épinglage de `tools/prepare_samsung_ci_sdk.py`.
- Le SDK est branché localement par `-PsamsungSdkAar`, hors dépôt. Aucun fichier du SDK n'est versionné, publié
  ou capturé, et aucune bibliothèque de substitution n'est utilisée.

## Runs 93 à 97

| Run | Cause | Classement | État |
| --- | --- | --- | --- |
| 93, 94 | scanner de secrets sur des fixtures synthétiques | outillage CI | corrigé par Codex (`4824acb4`) |
| 95 | 4 tests périmés, 2 lectures `StateFlow` (lint) | assertions périmées et lint de production | corrigé (CW-RUN95-001) |
| 96 | mois attendu sans majuscule (`Health2027JourneyTest`) | assertion périmée | corrigé par Codex (`4d0e18f3`) |
| 97 | confirmation de correction Santé jamais affichée | **véritable défaut produit** | corrigé ici |
| masqué par `failFast` | `theRealHomeDatesItsSilence…` lit la source avant sa lecture | assertion périmée (lot B) | corrigé ici |

### Défaut du run 97

Depuis `457e67a4`, `HealthEpisodeBrowser` relit la fiche entière après un choix enregistré. Ce comportement est voulu :
il garantit qu'aucune mesure périmée n'est présentée comme actuelle. Pendant cette relecture, le panneau de
corrections était détruit, et deux pertes en découlaient :

1. son ouverture et son message de confirmation (état local) ;
2. selon l'ordonnancement, sa coroutine d'enregistrement elle-même, annulée avant d'afficher la confirmation.

La correction était bien enregistrée, mais la personne ne recevait aucun retour. La campagne complète a révélé le
second point, alors que le test isolé passait.

La correction déplace ces trois éléments vers l'hôte `HealthEpisodeBrowser`, via `HealthCorrectionPanel`, sauvegardé
par épisode. La relecture cohérente, les données, les écritures Santé et le SDK sont inchangés. Le test conserve
toutes ses assertions. Seule l'attente change : `awaitOrDump` fait avancer le fil principal sous Robolectric, là où
`waitUntil` ne le faisait pas. Le délai de 20 s reste identique.

## Campagne consolidée avec SDK (code `798fffb3`)

Les 9 modules du gate complet CI ont été exécutés avec `--continue` :

- **Tests :** 4 248 tests, 0 échec, 0 erreur, 0 test ignoré. `app-ui` en compte 1 731, dont les 48 classes
  `samsungTest`.
- **Lint :** `lintPreview` ne relève aucune erreur (54 avertissements et 7 indices).
- **Assemblage :** `assemblePreview` réussit avec le SDK réel. L'APK fait 160 928 557 octets : `com.programmesport.adaptive.preview`,
  versionCode 58, versionName 0.48.0, targetSdk 37, non débogable.
  - **Signature :** effectuée par une clé locale jetable (`CN=local-audit`), puis l'APK et la clé ont été supprimés.
    Le certificat Preview officiel n'est donc pas vérifié ici.
  - **Classes conservées :** les classes du SDK (`HealthDataService`) et du correctif (`HealthCorrectionPanel`) sont
    présentes dans les DEX.
  - **Composants exportés du manifeste fusionné :** `MainActivity`, l'alias Health Connect
    (`START_VIEW_PERMISSION_USAGE`), `SystemJobService` (`BIND_JOB_SERVICE`) et `ProfileInstallReceiver` (`DUMP`).
    Tous sauf le lanceur sont protégés par une permission système.
  - **Visibilité des paquets :** les `queries` Samsung Health sont fusionnées depuis le SDK.
  - **Permissions ajoutées par les bibliothèques :** `ACCESS_NETWORK_STATE`, `WAKE_LOCK` et `RECEIVE_BOOT_COMPLETED`
    (WorkManager). Ce sont des permissions normales, déjà présentes dans les versions précédentes.

## Sécurité et confidentialité (examen proportionné)

Aucun défaut démontré n'a été trouvé. Les contrôles existants sont conservés tels quels.

- **Composants exposés :** seuls `MainActivity` (lanceur) et l'alias `ViewHealthPermissionsActivity` sont
  exportés. Ce dernier est protégé par `START_VIEW_PERMISSION_USAGE`. Les services (inférence isolée, Outdoor,
  séance) ne sont pas exportés. Les services SDK superflus de Health Connect et WorkManager sont retirés.
  `MainActivity` ne lit qu'un identifiant de sortie borné pour naviguer en interne.
- **Permissions :** la localisation en arrière-plan est retirée. Seule la lecture Santé est demandée, par famille
  choisie.
- **Sauvegarde :** `allowBackup=false`, et les règles d'extraction excluent toutes les données (cloud et transfert
  entre appareils). Aucun stockage externe ni protégé par l'appareil n'est utilisé.
- **Réseau :** le trafic en clair est interdit et seules les autorités système sont reconnues.
- **Chiffrement :**
  - Bases : SQLCipher, avec une clé aléatoire de 32 octets enveloppée par Android Keystore (AES-GCM, AAD) et
    stockée dans `noBackupFilesDir`. Une clé absente ou endommagée provoque un refus explicite, sans effacement.
  - Sauvegardes portables : PBKDF2 à 600 000 itérations, AES-GCM, manifeste chiffré authentifiant la longueur,
    l'ordre et le SHA-256 de chaque partie. Le spool est chiffré et la restauration est vérifiée en transaction.
- **Journaux :** le code de production des applications n'écrit aucun journal (`Log`, `println`). Seul l'outil CLI
  régional en écrit, hors APK.
- **Modèle local :** les poids sont publiés seulement après vérification de la taille et du SHA-256 épinglé.
  L'inférence tourne dans un processus isolé.

## Réserves pour la recette Galaxy (non bloquantes)

- **Consentements réels :** consentement Samsung Health, révocation et changement de compte sur l'appareil.
  Le SDK permet de compiler et de simuler, il ne prouve pas ces comportements.
- **Position de défilement :** après une correction confirmée, la fiche relue revient en haut. La confirmation
  reste dans le panneau ouvert et la valeur corrigée est visible en tête de fiche. Le retour en position d'origine
  reste une amélioration secondaire.
- **Signature :** la vérification du certificat Preview reste à faire dans le workflow Codex. Le contrôle local
  a utilisé une clé jetable, sans aucun secret.
