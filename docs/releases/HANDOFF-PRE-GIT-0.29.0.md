# HANDOFF — Programme Sport — passation finale du 18 septembre 2026

## 1. Autorité, arrêt du fil et lecture initiale

Cette passation clôt le fil Work actuel. Aucun développement, nouveau lot, changement d’architecture ou réinitialisation n’est autorisé dans ce fil après sa remise. La seule modification de cette passation porte sur la documentation et l’emballage des fichiers : le code et l’APK 0.29 restent inchangés.

**Instructions impératives pour la prochaine conversation Work :**

- Application Android native Kotlin/Compose ; offline/local-first ; Android 14 minimum.
- Pas de régression, pas de semaine fixe ni de remise à zéro calendaire des besoins, pas de dette de séances à rattraper.
- Moteur adaptatif par qualités/zones ; dose réellement effectuée, récupération, restrictions et matériel priment.
- Sauvegarde des données, continuité des versions et bêtas cumulatives après plusieurs lots (environ dix cohérents), pas une bêta par micro-modification.
- Ne jamais inventer une mesure, un réalisé, une capacité, un parcours, une preuve de test ni une réponse de fournisseur.
- Fallback manuel si connecteur/API indisponible ; confirmations explicites pour les imports.
- Respecter les contraintes de sécurité ; ne pas réécrire l’architecture sans raison démontrée.
- Ne supprimer ni remplacer les checkpoints ; conserver la clé de signature séparément.
- Les annexes Coach complètent le cahier des charges, elles ne le remplacent pas. Google/Samsung Calendar reste explicitement reporté.

Lire ce fichier, `docs/BILAN.md`, `docs/AUDIT-SECURITE-0.29.0.md`, `docs/COUVERTURE.md`, `CHANGELOG.md`, puis les directives complètes dans `docs/specification/`. Les mentions anciennes de version dans les ADR et bilans sont historiques : ce HANDOFF et les preuves finales 0.29 prévalent pour l’état courant. L’ancien HANDOFF est conservé dans `docs/releases/AVANT-PASSATION-2026-09-18-HANDOFF.md`.

## 2. Identité exacte et état du code

| Élément | État figé |
| --- | --- |
| Application | Programme Sport · essai 2, 0.29.0, versionCode 38 |
| Identifiant installé | `com.programmesport.adaptive.preview` |
| Dernière bêta | `artefacts/Programme-Sport-0.29.0-essai2.apk` dans ce checkpoint |
| APK SHA-256 | `263164500d15a17045b5292265576ac7f9479e74f7ea3151ab54e941f9abde66` |
| Taille APK | 39 652 862 octets |
| Empreinte des sources compilées | `85f0ab9fcbb48c2d4230565b055626902592897754b74297a0bb952ee7d7fb2f` |
| Certificat SHA-256 | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Base / pack | Room schéma 16 ; pack embarqué 1.6.0 |
| Commit Git | Aucun dépôt/commit Git livré : l’état de référence est l’archive originale et ses empreintes, pas un commit inventé |
| Production | Bêta de développement ; `release_go=false`, V1 complète non déclarée |

Le dossier `programme-sport/` est directement exploitable et contient ce HANDOFF. L’archive originale des sources 0.29, intacte, reste dans `artefacts/`. Les preuves de compilation sont celles du 17 septembre ; aucune nouvelle compilation n’a été nécessaire pour cette passation documentaire. Les chemins `/tmp/...` et anciens chemins de runtime consignés dans les preuves sont historiques et ne désignent pas des fichiers garantis présents dans une nouvelle conversation.

## 3. Changelog cumulatif et dix derniers lots terminés

`CHANGELOG.md` conserve l’historique complet ; `docs/CYCLE-0.29.md` et la dernière section de `docs/COUVERTURE.md` détaillent les dix lots. Ils sont tous intégrés à la même bêta :

1. Choix séparé des séries d’analyse : tests guidés, travail et provenances de mesures comparables.
2. Historique des objectifs, révisions datées, écart à la cible et progrès observé.
3. Tableau des besoins par qualité et contributions multisports réelles.
4. Raisons explicites d’abstention et accès aux repères manquants.
5. Assistant hors ligne de phrases : grammaire restreinte, propositions relues puis création atomique confirmée.
6. Préférence de prochaine séance/qualité, persistée, expirant après 24 h ou activité ultérieure ; restrictions prioritaires.
7. Budget de temps filtrant des séances entières, sans supprimer des blocs.
8. Recherche, statuts, échéances et pagination des objectifs.
9. Explication factuelle des changements depuis la décision appliquée, sans causalité inventée.
10. Décodage partagé, calcul hors interface, publication sur fil principal et refus des résultats devenus obsolètes.

Les corrections de ce cycle incluent l’horloge de calcul qui excluait temporairement une mesure nouvellement saisie et le rattachement explicite des continuations au fil principal, révélé par Robolectric. Les tests de navigation attendent désormais les résultats/notifications réellement disponibles ; leurs assertions ont été conservées.

## 4. Fonctionnalités, écrans et séance

L’application possède Aujourd’hui/séance, Progrès/historique, bibliothèque d’exercices, carte/parcours et Profil ; Coach, programmes course, tests, carte corporelle, matériel et recherche de fonctions sont accessibles depuis les écrans. Navigation et retours vers séance/exercice sont couverts par les suites locales. Thèmes clair/sombre disponibles ; ergonomie Galaxy, TalkBack, grands caractères et usage à une main restent à recetter.

La séance conserve états, validation idempotente, pause, repos/exercice/transition, occupation, saut/retour, fin partielle et corrections. Une douleur active peut imposer pause/interdiction ; le démarrage revalide la prescription et la révision dans `AppModel.start`. L’édition du travail restant protège ce qui a déjà été réalisé et les prérequis. Les minuteurs reposent sur le temps monotone, avec reprise bornée après redémarrage. Un brouillon non validé n’a pas la même garantie de conservation qu’un événement enregistré.

Graphiques et analyses : historique des mesures et séries, progression course/ruck, repères datés, dernier/meilleur et comparaisons compatibles ; e1RM historique conditionnelle, sans prescription automatique. Projections conditionnelles à partir de données comparables suffisantes, jamais une date promise. La 0.29 permet le choix explicite de provenance ; pas de mélange de balances/protocoles/unités. Couverture de toutes qualités/protocoles encore partielle.

Le pack 1.6.0 réellement présent contient 201 exercices, 104 termes, 6 modèles de séance, 10 qualités, 8 sports, 46 entrées matériel et 15 protocoles. Cela ne signifie pas que toutes les annexes sportives sont intégralement implémentées. Tests course/Cooper/distances/Luc Léger et tests de force/endurance internes présents ; cadence sonore au premier plan seulement, pas de validation de barèmes officiels.

Carte : requêtes IGN explicites et tuiles visibles, boucles selon mode dont longues distances vélo, plusieurs propositions, couches, import/export GPX, tracés multi-segments. Aucun itinéraire inventé si l’API échoue ; distances approximatives affichées. Cache de tuiles déjà vues, pas de région hors ligne complète. Les parcours prévus ne créent aucune activité réalisée. Les preuves de fournisseurs enregistrées/rejouées restent datées, pas des nouveaux appels réels.

## 5. Moteur adaptatif et architecture à conserver

Modules séparés : `domain-model` contrats sérialisés ; `engine-core` calcul pur ; `content` pack ; `data-local` journal/stockage ; `connectors` accès Android/HTTP ; `app-ui` Compose. Pas de WebView, backend obligatoire ni modèle génératif distant requis.

Journal immuable de créations/corrections/tombstones, table de têtes courantes et écritures transactionnelles sérialisées. L’historique brut est conservé. Absence = `null`, jamais zéro fictif. Charges : haltère par main, barre selon tare confirmée, machine propre, poids de corps explicite. Les objectifs ne sont pas des capacités actuelles. L’horloge est injectée dans le moteur ; événements futurs ignorés.

Couverture/fatigue décroissent dans le temps, par qualités ; dose plafonnée et fraction réellement effectuée. Restrictions, récupération, matériel, références et espacement filtrent avant classement. Les préférences et budgets ne contournent jamais ces contrôles. Refuser une proposition ne constitue pas une séance effectuée ni une dette. Progression chargée : un palier matériel confirmé avec expositions comparables suffisantes, technique et RIR réels. Les transferts multisports sont des hypothèses transparentes à calibrer, pas une équivalence physiologique démontrée.

Reste partiel : périodisation complète jusqu’à échéance/compétition, fatigue anatomique fine/asymétries, calibrations spécialisées, progression course/ruck prescriptive complète, progression de variantes et validation exhaustive contre starvation. Le suivi descriptif course/ruck existe ; ne pas le confondre avec ces modules futurs.

## 6. Base, migrations, sauvegardes et rollback

Room 16 : `journal`, `heads`, checkpoint de suivi santé ; migrations successives 1→16 déclarées dans `LocalStore.kt`, schémas exportés dans `data-local/schemas/`. Les dernières migrations protègent les contrats JSON, notamment navettes pour 15→16. Aucun schéma ou nouvelle migration en 0.29 ; nouveaux réglages JSON facultatifs rétrocompatibles. Aucune base personnelle du téléphone n’est accessible dans ce checkpoint ; il contient le code, les schémas et fixtures, pas les données privées du journal installé.

SQLCipher 4.19.0 ; clé aléatoire enveloppée par Android Keystore. Migration du clair par candidat vérifié et promotion atomique ; clé absente/corrompue = échec explicite, jamais base vide substituée. Ne pas ajouter de migration destructive.

Sauvegarde portable `.psbackup` v1 : AES-256-GCM, PBKDF2-HMAC-SHA256 600 000 itérations, contenu borné à 50 Mio, vérification et aperçu avant remplacement transactionnel. JSON historique importable. CSV/GPX sont volontairement lisibles après action explicite ; certains caches carte sont en clair. Sauvegarde/transfert automatique Android désactivés. Curseurs/aperçus santé et consentements ont leurs propres règles locales ; le checkpoint santé n’est pas exporté comme autorisation réutilisable.

Pas de synchronisation cloud/multi-appareils complète ; pas de fusion automatique de conflits. Fallback saisie/import manuels. Retour d’APK = conserver ancienne version et sauvegarde compatible ; **ne pas supposer qu’Android autorise un downgrade ni qu’une base plus récente est lisible par une ancienne version**. Tester le retour dans un environnement isolé ; ne pas désinstaller sur le téléphone pour contourner une erreur.

## 7. Connecteurs et simulations

| Connecteur | Implémenté | Limites / fallback |
| --- | --- | --- |
| Health Connect 1.1.0 | Adaptateur réel Android, permissions de lecture granulaires, exercices/poids/pas/sommeil/FC repos/HRV ; fenêtres 7/14/28 jours, incrémental, aperçu chiffré, suppressions à revoir ; WorkManager facultatif | Fournisseur réel et Doze non recettés pour cette bêta ; confirmation du journal manuelle ; token expiré sans reconstruction inventée ; saisie/import manuels |
| Samsung Health via Health Connect | Origine Samsung privilégiée pour doublons forts d’exercice/cardiaque ; couverture Samsung puis compléments sans chevauchement pour pas/sommeil | Pas de priorité appliquée au poids de balance ; accès effectif dépend des données partagées et permissions |
| Samsung direct | Non implémenté | Intégration partenaire manquante ; ne pas présenter une simulation comme connexion |
| Strava | Non implémenté | Backend OAuth/identifiants et jetons non configurés ; aucun secret inventé ; fallback manuel |
| Autres sources / Google Fit | Pas de connexion directe supplémentaire revendiquée | Ne pas confondre une origine visible dans Health Connect avec un connecteur direct |

Tests locaux : Robolectric, base en mémoire, jeux de données et réponses de fournisseurs simulés/rejoués. Ce sont des moyens de test, pas des fournisseurs de production. Assistant d’objectifs = parseur local limité (4000 caractères, 10 objectifs), pas une IA générative mockée. Pack distant signé/actualisation atomique/rollback de pack encore non implémentés : seul le pack embarqué avec empreinte est chargé.

## 8. Options et feature flags

Pas de service distant de feature flags identifié. État de compilation : Preview non debuggable et JNI non debuggable ; variante `.preview` distincte de `.debug` ; pas une livraison release de production. `release_go=false` est un indicateur de validation, pas un interrupteur d’interface.

Valeurs par défaut du code, **pas une lecture des réglages du téléphone** : thème système, écran maintenu et haptique activés ; allure facile/départ/budget/préférence Coach absents ; fenêtres 15:00/23:00. `HealthAutoConfig.enabled=false`, `background=false`, catégories vides, 7 jours ; activation et permissions nécessaires. Verrou biométrique/code système facultatif, désactivé par défaut (échec de lecture traité prudemment). Son des protocoles facultatif, au premier plan. Chiffrement de la base actif ; backup Android désactivé ; import automatique définitif dans le journal désactivé. Aucun état personnel actif/inactif ne doit être inventé.

## 9. Tests réellement exécutés et limites de preuve

Dernier gate complet du 17 septembre : **696 tests**, 312 moteur + 69 connecteurs + 315 Android ; zéro échec/erreur/ignoré. Cinq tâches réussies, strict dependency verification, sans filtre ni réécriture de lockfiles, `--no-build-cache`, 404,39 s. **14 tests Python** (9 barrières de sécurité + 5 restauration outils), **22 contrôles APK**, certificat/version vérifiés, 8 bibliothèques natives comparées aux AAR épinglés, alignement ZIP/ELF 16 Ko et protections contrôlés. Lint : zéro erreur, trois warnings (EmptySuperCall et UseKtx ×2).

Preuves : `docs/evidence/verification.json`, `current-build/`, `coach-0.29.0/final-summary.json`, XML `TEST-*.xml`, rapports APK, signature, native et logs Python. Les échecs intermédiaires restent conservés et ne sont pas le résultat final. Audit OSV des 124 coordonnées d’exécution du 17 septembre à 22:05 UTC : aucun avis renvoyé à cette date, pas une garantie d’absence de faille.

La présente passation vérifie intégrité des archives, conformité des empreintes, absence de perte de fichiers et cohérence des preuves ; elle **ne relance pas les 696 tests**. Onze tests natifs SQLCipher/Keystore de 0.21 sont historiques, pas rejoués en 0.29. Retour Play Protect utilisateur pour 0.27 uniquement ; aucun succès 0.28/0.29 revendiqué.

## 10. Bugs connus, suspects et sécurité ouverte

- Sept coordonnées d’outillage signalées : Commons Lang 3.16.0, HttpClient 4.5.6 (lint), Bouncy Castle bcpkix/bcprov 1.80.2, jose4j 0.9.5, JDOM 2.0.6, Kotlin Gradle Plugin 2.3.21. Avis et conditions dans les audits 0.27.1/0.28/0.29. KSP sans KAPT et absence de cache de build ne corrigent pas ces composants. Mise à jour coordonnée à préparer, sans modifier les verrous pour masquer les erreurs.
- Petit défaut de libellé confirmé à la passation : `CoachScreen.kt` dit « Priorité puis statut » alors que le tri classe d’abord les objectifs actifs puis la priorité. Non corrigé, conformément à l’arrêt du développement ; à traiter dans le prochain lot UI.
- Mémoire : historique et restauration encore chargés en collections ; 3000 activités testées ne garantissent pas une latence ou une capacité maximale. Pagination complète du journal à poursuivre. Une boucle CPU déjà lancée peut continuer, bien que son résultat obsolète ne soit plus publié.
- Limites affichage : 100 révisions d’objectif et 20 contributions récentes, sans suppression du journal ; budget de durée hors transitions ; grammaire volontairement restreinte.
- Modifications de séries externes sans séance guidée, échauffements spécialisés/prérequis et étapes déjà partiellement réalisées restent incomplets ; ne pas écraser le réalisé.
- Sécurité et ergonomie sur Galaxy, fournisseur santé réel, Doze et arrêt forcé non démontrés pour 0.29. Aucun autre crash non reproduit n’est déclaré comme confirmé. Les audits ne sont pas une certification exhaustive.

## 11. Recette restante sur appareil réel

Utiliser `docs/RECETTE-BETA-0.29.md` quand l’utilisateur pourra tester ; son problème de synchronisation ChatGPT PC/mobile n’est pas un bug démontré de l’application sport.

1. Sauvegarde chiffrée avant mise à jour ; installation 0.29 par-dessus essai 2, journal/séance/réglages conservés, sans désinstallation.
2. Trois parcours regroupés : création/gestion objectifs ; préférence/budget/séance réelle ; analyses puis export/restauration.
3. Permissions/retraits et fournisseur Health Connect réel, origine Samsung, doublons, suppressions, token expiré, lecture planifiée, Doze et arrêt forcé.
4. Reprise après kill/redémarrage/changement d’heure, minuteurs et audio au premier plan, verrou/captures/Keystore Galaxy.
5. SQLCipher natif/migrations sur appareil et, si disponible, Android pages 16 Ko ; grands historiques et restauration volumineuse.
6. Navigation, clavier, grands caractères, TalkBack, thèmes, cartes/réseau absent et Play Protect de l’APK exact.

## 12. Dépendances et outils épinglés

| Composant | Version |
| --- | --- |
| Gradle / Android Gradle Plugin | 9.6.0 / 9.4.0 |
| Kotlin / KSP | 2.3.21 / 2.3.12 |
| Java compilation / tests Android locaux | Corretto 17.0.20.10.1 / 21.0.12.9.1 |
| Android | minSdk 34 application, compile/target 37 ; plateforme 37.0 r02 ; Build Tools 36.0.0 ; Platform Tools 37.0.1 |
| Compose BOM / Activity | 2026.09.00 / 1.13.0 |
| Lifecycle / WorkManager | 2.11.0 / 2.11.2 |
| Room / SQLCipher | 2.8.5 / 4.19.0 |
| Health Connect / Guava Android | 1.1.0 / 33.7.1-android |
| Coroutines / Serialization JSON | 1.10.2 / 1.9.0 |
| Robolectric / JUnit | 4.17 / 4.13.2 |

Graphe exact : `*/gradle.lockfile`, `gradle/verification-metadata.xml`, scripts Gradle. Les bibliothèques peuvent avoir minSdk 28, mais l’application est bien minSdk 34. Pas de montée de version implicite à la reprise.

## 13. Paramètres et secrets — ne pas exposer

La clé privée `Programme-Sport-cle-essai-preview.keystore` est conservée séparément (référence Library `[référence privée conservée hors Git]`, existence vérifiée le 18 septembre). Elle est exclue de ce checkpoint. La récupérer uniquement dans l’environnement privé pour signer, jamais dans le dépôt, un log, une réponse ou une archive distribuable. Ne pas générer une autre clé pour contourner son absence : les mises à jour installées perdraient leur continuité. Certificat public attendu dans `docs/preview-signing.json`. La configuration de signature reste celle d’une clé d’essai, pas une politique de signature production.

Secrets/états utilisateur : clé Keystore locale, mots de passe de sauvegarde, jetons/curseurs santé chiffrés et futurs OAuth doivent rester privés. Aucun token Strava/secret Samsung/clé privée IGN n’est configuré à inventer. Paramètres de build nécessaires : `JAVA_HOME`, `SPORT_TEST_JAVA_HOME`, `ANDROID_HOME`, `SPORT_GRADLE_BIN`, `SPORT_BUILD_DIR` privé, `SPORT_PREVIEW_KEYSTORE` ; `SPORT_DELIVERY_DIR` pour les nouveaux artefacts. Leurs chemins doivent être adaptés, pas copiés aveuglément depuis les logs.

## 14. Fichiers principaux et reprise technique

| Fichier/dossier | Rôle |
| --- | --- |
| `HANDOFF.md` | État présent et contraintes de reprise |
| `CHANGELOG.md`, `docs/COUVERTURE.md` | Historique complet, couverture et restes |
| `docs/specification/`, `docs/handoff-support/sources-utilisateur/` | Cahier des charges, extensions, 11 documents initiaux et 5 photos déjà archivés ; les anciens messages d’erreur d’image ne signifient pas leur perte dans cette archive |
| `domain-model/.../Model.kt`, `HealthAutoModel.kt` | Contrats, versions, options et consentements |
| `engine-core/.../Coach.kt`, `CoachPreferences.kt`, `CoachInsights.kt` | Classement, contraintes, besoins/explications |
| `engine-core/.../GoalProgress.kt`, `GoalDrafts.kt`, `Journal.kt` | Analyses, parseur local, journal |
| `data-local/.../LocalStore.kt`, `EncryptedDatabase.kt`, `EncryptedHealthSyncStore.kt` | Transactions, migrations, chiffrement, aperçu santé |
| `app-ui/.../AppModel.kt`, `MainActivity.kt`, `CoachScreen.kt`, `CoachCyclePanels.kt` | Orchestration, navigation, Coach, calcul asynchrone |
| `app-ui/.../AppLock.kt`, `RoutePlanner.kt`, `Screens.kt` | Verrou, carte et écrans transverses |
| `connectors/src/main/` | Adaptateurs réels santé et réseau, bornes/validation |
| `content/src/main/resources/base-fr.json` et `.sha256` | Pack embarqué et intégrité |
| `*/src/test/`, `*/src/androidTest/`, `docs/evidence/` | Tests locaux/natifs et résultats datés |
| `tools/restore_android_toolchain.py` | Reconstitution du banc avec URL/empreintes épinglées |
| `tools/build_isolated.py`, `tools/package_delivery.py` | Copie isolée, preuve source, gate complet et emballage |
| `docs/RESTAURATION-BANC-0.22.md` | Procédure restaurateur, valable avec les pins présents |

Les `...` du tableau désignent les packages sous `src/main/kotlin/com/programmesport/` (UI sous `adaptive/`, stockage sous `datalocal/`) ; retrouver par nom avec `rg --files`, sans inventer un second fichier.

En nouvelle conversation : extraire le checkpoint dans un dossier neuf puis exécuter `python3 verifier_checkpoint.py` depuis sa racine. Lire les docs, conserver les artefacts d’origine. Restaurer les outils dans un répertoire neuf avec `tools/restore_android_toolchain.py` (réseau éditeurs et dépôts nécessaires si caches absents). Les SDK/JDK/caches exécutables ne sont pas inclus dans cette passation ; leurs versions, empreintes et restauration le sont. Une indisponibilité réseau doit être signalée, pas contournée en désactivant la vérification.

Depuis `programme-sport/`, après configuration des variables :

```bash
python3 tools/build_isolated.py :engine-core:test :connectors:testDebugUnitTest :app-ui:testDebugUnitTest :app-ui:assemblePreview :app-ui:lintPreview --no-build-cache
```

Avant toute nouvelle livraison : gate strict complet sans filtre/skip/réécriture des locks, rapport d’avis actualisé, tests d’outils, audit APK/signature/native exacts, empreinte source identique puis `tools/package_delivery.py`. Ce n’est pas une commande à lancer dans le fil clôturé.

## 15. Checkpoints et reprise fonctionnelle exacte

Ce checkpoint contient l’APK et les sources originales 0.29 sous `artefacts/`, plus le projet documenté prêt à reprendre. Sous `checkpoints/`, la 0.28 code 37 complète et son complément de reconstruction exacte sont conservés sans modification. L’APK 0.28 a pour SHA-256 `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc` ; l’archive figée `c2747ff4247bfd229f767887527e4d1720a0859d6e2e9db1087d3f4ddc558e84`. Le complément vérifie tous les octets hors bloc de signature avant de réappliquer le bloc public original ; il refuse divergence et écrasement. Ce résultat ne garantit pas qu’une signature fraîche de 0.29 sera bit-identique : conserver l’APK original livré.

Les checkpoints de travail 0.29 intermédiaires restent enregistrés séparément mais ne sont pas des bêtas valides ; la 0.29 finale les remplace comme point de départ, sans les supprimer. Aucun lot commencé après la 0.29. **Point exact : reprendre à partir de la 0.29/code38 validée, avant toute modification du cycle suivant.** Aucun numéro de future bêta ni dix nouveaux lots ne sont déclarés déjà réalisés.

Priorités déjà identifiées, à organiser en lots cohérents dans le nouveau fil : (1) remédiation coordonnée des sept dépendances d’outillage, (2) couverture normative/périodisation, (3) fatigue musculaire/asymétries, (4) intégrations réellement accessibles/pack signé, (5) accessibilité et mémoire/gros historiques. Corriger le libellé de tri dans un lot UI adapté. Respecter les prérequis et les accès manquants ; ne pas promettre Samsung/Strava sans intégration réelle. Les retours téléphone pourront être incorporés quand disponibles, sans exiger une recette de chaque micro-lot.

**Passation terminée : arrêt du développement dans l’ancien fil.**
