# Programme Sport — passation bêta 0.22.0

**17 septembre 2026. Le banc est réparé, la progression course/ruck est terminée et l’APK bêta groupé est construit et contrôlé.** Ne pas repartir de zéro. Aucune donnée du téléphone n’a été modifiée ; aucun travail ne se poursuit en arrière-plan après la remise.

## 1. État actuel

| Élément | État |
| --- | --- |
| Application / moteur | **0.22.0 / code Android 30**, moteur 0.22.0 |
| Room / contenu | Schéma 16 ; pack 1.6.0, 201 fiches, 15 protocoles dont 14 guidés |
| Android | Minimum API 34 ; compilation/cible API 37 ; Build Tools 36.0.0 |
| Variante | Programme Sport · essai 2, `com.programmesport.adaptive.preview` |
| Certificat SHA-256 | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Bêta groupée | 0.22.0 préparée pour remise, regroupant 0.16–0.22 ; précédente bêta envoyée 0.15.0 |
| Téléphone | Installation 0.22 non confirmée ; Galaxy S25+/Android 16 à recetter |
| Contrôle complet | **592 tests applicatifs**, 14 tests d’outils, 22 contrôles APK ; zéro échec/erreur/test ignoré ; lint zéro erreur et trois avertissements existants |
| Preuve native | 0.21 : 11/11 cas séparés puis 11/11 groupés ; sources inchangées, pas de nouvelle instrumentation 0.22 |
| Publication | `release_go=false` ; aucune V1 certifiée ni publication publique |

Sources compilées : `fc42e686e18cbfe78613b03b87e31fd08b5cf25248d2b7018ae6a44010eaac9b`.

APK 0.22 : `289ad10f8d3060788555e587ff2d8edf2375d0d12043646519f1ef682e5cf897`.

L’empreinte des sources compilées exclut la documentation ; ce n’est pas le SHA-256 du ZIP. Les tests natifs historiques correspondent à l’APK d’instrumentation `2ce079bf1df0d16a5b0ac9c3b81ab9d1e1909bd089c64345e8708d8ff4dba52a`, pas au nouvel APK bêta. Le champ `apk_sent_to_user=false` de la preuve de conditionnement décrit l’état avant remise et ne prouve ni l’envoi ni l’installation.

## 2. Travail terminé dans ce lot

- Outils Gradle 9.6.0, Corretto 17/21, plateforme Android 37.0 r2, Build Tools 36 et Platform Tools 37.0.1 récupérés auprès des éditeurs et vérifiés. Restaurateur épinglé : `tools/restore_android_toolchain.py`.
- Vue **Progrès → Course / ruck** : dernière activité même incomplète, volume par période, distance historique connue, repères d’allure comparables et tendance descriptive. Charge ruck connue/identique et même contexte requis ; aucune capacité projetée.
- Dix nouveaux tests moteur et quatre invocations de parcours UI sur API 34/36 ; captures course/ruck inspectées. Total : 255 moteur + 66 connecteurs + 271 Android locaux.
- Test de remise à zéro réparé : la notification recouvrait le bouton sur le petit écran simulé ; attente de son expiration avant le toucher, assertions du formulaire fermé/vide conservées. Aucun changement de la logique applicative d’effacement.
- Construction complète forcée en 333,55 s, dépendances strictes, signature habituelle ; 124 coordonnées runtime interrogées dans OSV à 14:09 UTC sans avis connu ; SQLCipher fournisseur, licence, alignements ELF/ZIP 16 Kio conformes.
- Recette regroupant les ajouts depuis 0.15.0, sans petite bêta pour chaque correctif.

Détails : `docs/LOT-0.22.0.md`, `docs/BILAN.md`, `docs/RECETTE.md`. Anciennes tentatives et preuves conservées, jamais requalifiées en succès.

## 3. Prochaine reprise exacte

1. Lire ce fichier, `docs/BILAN.md`, `docs/RECETTE-BETA-0.22.md` et `docs/COUVERTURE.md`.
2. Pour la bêta, exporter et vérifier une sauvegarde récupérable de l’application installée ; installer par-dessus l’essai 2 **sans désinstallation ni effacement**. Arrêter si Android refuse la signature. Laisser Play Protect analyser ; ne pas contourner une alerte.
3. Faire le retour physique groupé : historique/migration, sauvegarde protégée et aperçu, reprise/verrou, santé Samsung réelle via Health Connect, carte, son au repos, nouvelle progression. Ne jamais simuler une perte de clé sur le journal personnel.
4. Sur données d’essai isolées : restauration complète, arrêt de processus, Doze, permissions révoquées pendant une lecture, gros historiques/imports et interruptions audio. Aucune de ces validations physiques n’est déclarée faite.
5. Corriger les défauts reproduits, puis relancer les cinq tâches, dépendances et contrôles APK. Refaire la suite native si le chiffrement, Room/SQLCipher ou leurs tests changent.
6. Reprendre ensuite une fonction ouverte de la matrice, sans considérer la V1 complète.

Ne pas relancer le dépannage d’émulateur pour le seul changement course/ruck : huit fichiers de sécurité/configuration sont identiques au checkpoint natif validé, preuve dans `docs/evidence/endurance-0.22.0-dev/unchanged-encryption-sources.json`.

## 4. Restauration du banc

Suivre `docs/RESTAURATION-BANC-0.22.md`. Utiliser les nouveaux scripts de la racine, et non les chemins absolus historiques sous `docs/handoff-support/toolchain/`. Compiler dans un répertoire privé réel, avec un seul Gradle à la fois ; les sorties synchronisées avaient causé la disparition de fichiers temporaires.

Configurer `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN` et `SPORT_PREVIEW_KEYSTORE`. Aucune clé n’est générée par le restaurateur.

```bash
python tools/build_isolated.py :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview --no-build-cache --rerun-tasks
python tools/audit_dependencies.py --output docs/evidence/dependency-advisories
python tools/package_delivery.py
```

Ne pas filtrer les tests, désactiver la vérification des dépendances, modifier leurs sommes pour contourner une erreur ni régénérer une clé de signature. Le conditionnement ne remplace jamais une preuve native ou physique.

## 5. Décisions conservées

1. Cahier 1.9.1, prompt initial, PDF Android 14 et ajouts utilisateur cumulatifs. Une précision récente ne remplace que le point qu’elle corrige.
2. Android natif français, noyau hors ligne, journal auditable. Aucune performance inventée depuis les programmes Word, photos ou anciens records.
3. Prévu, réalisé, score et contexte séparés ; minuteur/navigation/audio ne valident rien. Suggestions expliquées, modifiables et confirmées ; RIR cible distinct du RIR réel, aide tempo.
4. Machines : bornes minimale/maximale puis charge exacte. Aucun incrément déduit de la seule amplitude.
5. Health Connect conservé ; Samsung prioritaire pour les doublons forts, pesage excepté. Données uniques, faits bruts, corrections et choix de séparation protégés.
6. Lectures automatiques désactivées par défaut, permissions/catégories choisies, horaires approximatifs, aperçu puis confirmation ; aucune écriture spontanée du journal.
7. Course : six distances exactes 5/10/15/21/30/42 km, Cooper 12 minutes et Luc Léger 20 m. Pas de conversion silencieuse de 21/42 ni ajout de distances de catalogue inférieures à 5 km.
8. Maintenir la signature essai 2, sauvegarder régulièrement ; aucune réinitialisation pour contourner un problème.
9. Regrouper les ajouts substantiels et leur recette ; pas de petite bêta pour chaque correctif invisible. Le souhait récent d’une bêta rapide est traité par 0.22.
10. « ?? » : donner immédiatement l’état réel puis poursuivre, sans réussite inventée ni reprise à zéro.
11. Sécurité contrôlée à chaque lot ; aucun contournement Play Protect. Les conclusions restent limitées aux contrôles effectivement exécutés.

## 6. Fonctions encore ouvertes et limites

La référence est `docs/COUVERTURE.md`. Restent notamment : recette physique, gros historiques et accessibilité complète ; connecteurs Samsung direct/Strava OAuth-backend ; KnowledgePack distant signé ; couverture exhaustive HYROX/FS/matériel ; anatomie fine, asymétries et fatigue par zone ; calibrations/prescription spécialisées course/ruck et variantes ; planification d’échéance et projections de toutes les qualités ; certains blocs commencés et adaptations de prérequis ; tests réglementaires et audio Luc Léger de fond ; identité de production et publication.

CSV/GPX et anciennes sauvegardes JSON externes restent lisibles. Les nouvelles sauvegardes `.psbackup` sont chiffrées par mot de passe ; sa perte rend la sauvegarde irrécupérable. Le journal utilise SQLCipher/Keystore sans remise à zéro automatique d’une base inaccessible. OSV et les contrôles APK ne sont ni un audit indépendant ni un verdict Google.

## 7. Fichiers et sauvegardes

| Fichier | Usage |
| --- | --- |
| `docs/evidence/current-build/`, `verification.json` | Construction et contrôles finaux 0.22 |
| `docs/evidence/endurance-0.22.0-dev/` | Nom historique conservé : diagnostic initial, restauration, tests d’outils et contrôles spécifiques finaux |
| `docs/evidence/encryption-0.21.0/` | Preuve native complète historique ; ancienne interruption dans `previous-incomplete-run/` |
| `docs/specification/`, `ADDITIONS_UTILISATEUR.md`, `COUVERTURE.md` | Exigences, décisions et écarts |
| `docs/handoff-support/` | Originaux utilisateur, capture et outils historiques ; inventaire des copies |
| `docs/releases/` | Bilans historiques et passation avant cette bêta |
| `Programme-Sport-0.22.0-essai2.apk` | APK bêta réel, pas un APK 0.21 renommé |
| `Programme-Sport-0.22.0-beta-2026-09-17.zip` | Snapshot versionné final recommandé |
| `Programme-Sport-sources.zip` | Archive centrale, mise à jour en préservant son historique |
| `HANDOFF-Programme-Sport-0.22.0.md`, `Bilan-Programme-Sport-0.22.0.md` | Passation et bilan autonomes |
| `Programme-Sport-0.21.0-correctif-natif-2026-09-17.zip` | Référence native précédente, conservée |
| `/Programme-Sport-cle-essai-preview.keystore` | Clé privée séparée, jamais incluse dans les archives |

Les sources n’ont pas de dépôt Git externe. Les fichiers du projet sont conservés dans le dossier persistant `/programme sport` ; rechercher les noms exacts si le workspace temporaire a disparu. La clé historique séparée a l’identité `[référence privée conservée hors Git]`. Ce n’est pas la clé de déchiffrement du téléphone.

Caches Gradle, SDK et disques d’émulateur ne sont pas inclus ; leur reconstitution est documentée. Les seize originaux présents dans la passation sont conservés sans modifier leurs octets. Les autres images anciennes absentes ne sont pas déclarées récupérées ; elles ne sont pas nécessaires à cette bêta.

**Correctif du banc terminé ; bêta prête pour recette sous sauvegarde. Pas de certification physique Galaxy, Play Protect ou V1.**
