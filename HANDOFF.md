# HANDOFF — reprise technique, 18 septembre 2026

## État recommandé

**Base applicative stable recommandée pour reprise : 0.29.1/code39, checkpoint interne vérifié**, import Git `953db084eefef7ef75b3177086533ab88238c634`, tag **`checkpoint-v0.29.1-code39`**. Dernière bêta utilisateur reconnue : **0.29.0/code38**, tag `v0.29.0-beta`.

**État de reprise stable du workflow GitHub : tag `checkpoint-github-2026-09-18`**, sur `main`, incluant cette documentation et les protections Git. Résoudre son commit exact avec `git rev-parse 'checkpoint-github-2026-09-18^{commit}'`. Ce tag est créé après validation du lot Git, import non destructif et contrôle des Releases. La référence applicative ci-dessus reste explicite ; ne jamais choisir automatiquement le commit chronologiquement le plus récent s'il contient un lot incomplet.

**Synchronisation GitHub effectuée : dépôt privé [paulhug/programme-sport](https://github.com/paulhug/programme-sport), branche `main`. Les commits et tags historiques ont été importés sans réécriture ; les trois APK des Releases ont été téléchargés et revérifiés par SHA-256. Le tag stable du workflow est `checkpoint-github-2026-09-18`.**

**Cycle courant validé, non publié en bêta : branche `lot/coach-multi-objectifs-periodisation`, point applicatif `b8be5fa`.** Il contient le focus persistant sur plusieurs objectifs simultanés (`65a66a8`), la première périodisation continue par échéance (`be312cc`), la stabilisation des parcours (`c6f88ed`) et l'arbitrage explicable entre échéances concurrentes (`b2f6c74`). `main` et le tag `checkpoint-github-2026-09-18` restent la base stable distribuable tant que le cycle cumulatif n'est pas fusionné. Ne pas confondre ce point de travail validé avec une nouvelle bêta.

## Lecture autonome et cahier de référence

Lire dans l'ordre `README.md`, ce fichier, `CHANGELOG.md`, `DECISIONS.md`, `KNOWN_ISSUES.md`, `docs/GIT-WORKFLOW.md`, `docs/BILAN.md`, `docs/OUTILLAGE-REPRISE-2026-09-18.md`, `docs/COUVERTURE.md` et `docs/ARCHITECTURE.md` (ADR).

Référence : **Cahier_des_charges_V1_9_1_FINAL_CERTIFIE_ChatGPT_Work.docx**, complet dans `docs/specification/`, avec complément **Directives-complementaires-Coach-multisport.md**, extension analytique Coach et directive Android 14 minimum. Les instructions actuelles de l'utilisateur priment. Les documents historiques restent dans `docs/releases/`; leurs mentions d'absence de Git ou leurs anciens points de reprise ne remplacent pas ce fichier. Le fil de conversation n'est pas nécessaire pour comprendre l'état technique, les décisions, les limites et la suite.

## Historique récupérable et provenance

| État importé | Commit | Tag | Nature |
| --- | --- | --- | --- |
| 0.28.0/code37 | `a9956cd0cf4b8ec2511b751af1d9527a555a8638` | `v0.28.0-beta` | Bêta historique |
| 0.29.0/code38 | `ca9be0bdeca13c9b7ebc34b3f9df17658790f096` | `v0.29.0-beta` | Dernière bêta reconnue |
| 0.29.1/code39 | `953db084eefef7ef75b3177086533ab88238c634` | `checkpoint-v0.29.1-code39` | Maintenance interne validée |

Les commits sont créés lors de l'import, sans antédatation. Aucun dépôt Git préexistant n'a été livré. Les archives originales et les APK sont conservés séparément et intacts. Les imports excluent les secrets et annexes personnelles ; la configuration de signature est externalisée. Ils ne prétendent donc pas être les archives compilées originales octet pour octet. Voir `docs/releases/ARTIFACTS.json` pour les empreintes originales.

## Tests exécutés et preuves archivées

Récupération : `verifier_checkpoint.py` a réussi pour 0.29.0 (1 911 fichiers/280 sources) et 0.29.1 (1 941 fichiers/281 sources), sans relancer les tests applicatifs. Sources originales : 0.29.0 `85f0ab9fcbb48c2d4230565b055626902592897754b74297a0bb952ee7d7fb2f` ; 0.29.1 `5ce9798ad7431e122bdb6b812ffe44e93fa6564dda1ced52909822379bbc2b93`.

Gate **archivé** de 0.29.1 : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android/Robolectric), 20 tests Python, 22 contrôles APK, assemblage et Lint réussis (0 erreur, 3 avertissements historiques). OSV au contrôle archivé : 124 coordonnées runtime/134 outillage, aucun avis retourné. Ces résultats décrivent le checkpoint original.

Pour la **mise en place Git historique** : 26 tests Python réussis (20 existants et 6 régressions de sécurité Git), audit index/historique et archives documentaires, configuration Gradle `:app-ui:tasks --offline --dependency-verification=strict` réussie sans secrets de signature. Le code Kotlin applicatif, les ressources, schémas, verrous et empreintes Gradle restaient identiques au checkpoint interne. Seuls signature, outillage Git/export et documentation changeaient. Aucun build APK complet, audit OSV en ligne ni essai physique n'avait alors été exécuté. Ne jamais recycler le digest historique pour une future livraison.

Pour les **lots 1–2 du cycle après 0.29** : 703 tests applicatifs réussis (317 moteur, 69 connecteurs, 317 Android/Robolectric), 26 tests Python, audit de l'index et de l'historique, assemblage Debug local, Lint Debug et inventaire réussis avec dépendances vérifiées strictement hors ligne. Lint : zéro erreur, trois avertissements historiques. Deux intermittences de parcours étrangères au lot, observées dans une exécution concurrente avec rapport Gradle tronqué, ont réussi à la reproduction ciblée ; la suite Android complète a ensuite réussi en série. L'APK Debug n'est pas une bêta, n'utilise pas la signature historique et n'est pas distribué.

Pour le **lot 3** : porte GitHub réussie en 18 min 34 s avec 705 tests applicatifs (319 moteur, 69 connecteurs, 317 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La branche et son bundle ont été contrôlés sans secret avant synchronisation. Aucun APK utilisateur ni essai physique.

**Essais physiques encore ouverts** : Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect de la version courante. Les 11 scénarios natifs 0.21 et retours téléphone antérieurs restent historiques. `release_go=false`, V1 non déclarée complète.

## Données, identité et secrets

Android natif Kotlin/Compose, offline/local-first, moteur déterministe 0.29.0, Room16, pack1.6.0, application installée `com.programmesport.adaptive.preview`. Certificat SHA-256 attendu : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. Journal et données du téléphone hors dépôt. Ne jamais désinstaller, réinitialiser, migrer destructivement ou remplacer la clé historique. Aucune semaine fixe, dette ou donnée inventée.

Signature privée : `SPORT_PREVIEW_KEYSTORE`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS`, `SPORT_PREVIEW_KEY_PASSWORD`, sans valeur dans Git. Les keystores, valeurs OAuth/API/Strava, mots de passe et sauvegardes utilisateur restent hors GitHub. GitHub suffit pour reprendre le code et les tests ; la signature d'une mise à jour nécessite en plus la clé privée sauvegardée séparément, pas l'ancien fil de conversation. Aucun secret ne doit être publié pour rendre la reprise artificiellement autonome.

## Prochain point de reprise exact

**GitHub est la source de vérité technique. Reprendre depuis `lot/coach-multi-objectifs-periodisation` et le point applicatif validé `b8be5fa`, puis le checkpoint documentaire qui le suit, jamais depuis un commit incomplet choisi seulement parce qu'il est le plus récent.** La base stable de `main` reste `checkpoint-github-2026-09-18` jusqu'à fusion validée du cycle.

Prochain lot : **lot 4, reprise prudente après interruption à partir du réalisé**, en confrontant le cahier V1.9.1 et le complément Coach aux fonctions déjà livrées. Continuer ensuite les lots décrits dans `docs/CYCLE-APRES-0.29.md`, sans semaine fixe, dette de séance ni performances inventées. Regrouper environ dix lots ou davantage avant d'envisager une bêta, et réserver celle-ci à un ensemble substantiel de grosses fonctionnalités à recetter.

Ensuite : fatigue anatomique/asymétries ; intégrations réellement accessibles et pack distant signé ; accessibilité et mémoire/gros historiques. Google/Samsung Calendar reporté. Aucune promesse Strava/Samsung sans accès réel. Bêtas futures cumulatives et substantielles, tests exécutés toujours séparés des essais physiques ouverts.

La procédure complète de fabrication est dans README.md. Toute étape importante met à jour HANDOFF et CHANGELOG, fait l'objet d'un commit cohérent puis d'un push vérifié. Les anciennes versions ne sont jamais écrasées.

## Transfert initial

Le workflow manuel d'import a utilisé un bundle assaini épinglé par SHA-256 pour préserver exactement les commits et tags locaux. Le commit initial GitHub et les commits importés sont réunis par une fusion conservant les deux ascendances, sans force-push. Aucun secret permanent n'a été ajouté ; le transfert utilise uniquement le jeton éphémère fourni par GitHub au job. Le workflow refuse de recommencer lorsque le tag stable existe.
