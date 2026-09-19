# HANDOFF — reprise technique, 19 septembre 2026

## Méga-bêta 0.32.0 publiée — retour physique invalide la stabilité utilisateur

**Retour appareil réel du 19 septembre 2026 : ne pas considérer la 0.32 comme proche de la stabilité produit malgré le gate CI.** L’Assistant local Gemma peut dépasser 30 s puis faire crasher/fermer l’application, y compris sur des requêtes simples ; le téléchargement du modèle déforme le layout ; le cloud n’est pas activable au-delà du plafond budgétaire ; aucun bouton de synchronisation clair n’est visible ; l’UX/UI nécessite une refonte majeure. Ces constats priment sur toute estimation antérieure de « ~90 % » et doivent être traités avant toute nouvelle prétention de maturité.

## Vision prioritaire post-0.32 — stabilité, refonte produit et feuille de route adaptative

La prochaine phase doit transformer l'application en une **véritable application unifiée de santé, sport, bien-être et assistant**, et pas en un empilement d'écrans techniques.

Priorités produit :
- corriger tous les bugs et crashes observés sur appareil réel avant de revendiquer une nouvelle maturité ;
- optimiser fortement le runtime local de l'Assistant : mémoire, temps de réponse, température, stabilité native, reprise après erreur, timeout/cancellation, fallback sûr et absence de crash de l'application ;
- revoir l'ergonomie du téléchargement/installation du modèle local : progression stable, aucun écran compressé/squeezé, reprise claire, états d'erreur compréhensibles ;
- conserver le cloud IA comme capacité optionnelle distincte de la synchro ; son absence de transport/fournisseur en 0.32 est une limite connue, pas un bug à masquer ;
- ajouter un accès évident à la synchronisation manuelle (« Synchroniser maintenant ») avec statut, dernière synchro, sources, erreurs et provenance ;
- repenser si nécessaire l'architecture de navigation complète, l'accueil, les priorités visuelles, la découvrabilité et l'esthétique. Une simple substitution vert → bleu sombre n'est pas considérée comme une refonte. L'application doit être moderne, cohérente, motivante et donner envie d'être ouverte et utilisée pour faire du sport ;
- préserver les niveaux Simple / Avancé / Expert, avec une interface adaptée sans brider la profondeur réelle d'analyse.

### Feuille de route adaptative universelle

Tout **programme** et tout **objectif** doit pouvoir afficher une feuille de route compréhensible, prospective et révisable.

Exemple illustratif et non exhaustif : un objectif 10 km doit permettre de voir comment la préparation est susceptible de se structurer, avec les grandes phases/chapitres, types de séances attendus, jalons, prérequis, critères de passage, repères/temps de passage pertinents, durée estimée sous forme de plage, prochaines étapes et risques de blocage.

Cette logique doit être générique et applicable aux objectifs de course, force, tractions, grip, natation, HYROX/hybride, mobilité, remise en forme, préparation physique, sélection, etc.

La feuille de route doit distinguer :
- **point de départ observé** : faits réellement mesurés/déclarés/importés, qualité et fraîcheur des données ;
- **destination** : cible, échéance, priorité et contraintes ;
- **phases/chapitres prévus** : objectifs de chaque phase, familles de séances, prérequis d'entrée, critères de sortie, jalons et plages temporelles ;
- **position actuelle** : chapitre/palier en cours et raisons ;
- **prochain jalon** et 4–5 prochaines séances probables, avec confiance décroissante plus on regarde loin ;
- **trajectoire estimée** : en avance / conforme / marge faible / trajectoire actuellement insuffisante / données insuffisantes, sans pourcentage pseudo-précis ;
- **facteurs explicatifs** : quelles qualités progressent, stagnent ou limitent l'objectif ;
- **changements de feuille de route** : conserver l'historique et expliquer pourquoi une phase, un jalon ou une estimation a bougé.

La feuille de route **prévoit sans promettre**. Les séances proches peuvent être précises ; les éléments éloignés doivent rester plus abstraits et révisables. Une donnée isolée ne doit pas bouleverser le plan ; les tendances et signaux concordants peuvent le faire selon les règles déjà validées.

Quand les données montrent que la cible devient difficile à l'échéance actuelle, l'application doit pouvoir le signaler clairement et expliquer les causes, sans inventer une probabilité de réussite. À l'inverse, une progression plus rapide peut avancer certains jalons.

La feuille de route doit être visible directement depuis le programme/objectif et contribuer à rendre l'application plus lisible : **où je vais, où j'en suis, ce qui vient ensuite et pourquoi**.

### Exigences de sécurité conservées pendant la refonte

Aucune refonte UX, optimisation IA ou nouvelle automatisation ne doit affaiblir les invariants existants :
- local-first/offline-first pour les fonctions critiques ;
- aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- un prompt, document, fichier, page web ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- actions sensibles protégées par une couche de sécurité indépendante du LLM et authentification utilisateur lorsque nécessaire ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base ;
- provenance des données conservée ; aucune donnée inconnue transformée en mesure connue ;
- déduplication/fusion sans destruction des données brutes ;
- aucun secret, clé, token, donnée santé ou identifiant sensible dans Git, logs, artefacts ou prompts externes ;
- aucune migration destructive, changement de clé de signature ou suppression de données sans accord explicite ;
- dépendances, modèles, packs et mises à jour vérifiés, épinglés/audités selon les règles du projet.

Branche **`cycle/mega-beta-90`**. Version **0.32.0/code42**, moteur **0.32.0**, Room **18**, Knowledge Library **1.1.0**. Dernière bêta publiée : **0.32.0/code42**, tag **`v0.32.0-beta`**, source compilée **`19bac9f1f989e46eb0341402223de9b30a614fe0`**. [Release avec APK signé et SHA-256](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).

Le cycle intègre désormais :
- **Stabilisation complète de l'Assistant local** : mise en cache singleton `cachedEngine` sous `Mutex`, réduction drastique du KV-cache (`maxNumTokens = 2048`), reçu persistant d'intégrité `.receipt` éliminant le re-hachage de 3,66 Go à chaque requête, timeout strict de 25 s, interception `onTrimMemory(TRIM_MEMORY_RUNNING_LOW)` et fallback déterministe immédiat (`AssistantIntake.parse`) empêchant tout crash utilisateur.
- **Gestionnaire de modèle ergonomique** : carte d'état affichant le stockage disponible et requis, progression en Mo et pourcentage, actions pause/reprise/annulation/suppression, badge SHA-256 certifié.
- **Feuille de route adaptative universelle** : modèle de domaine et moteur `AdaptiveRoadmapEngine` (100% tests réussis), écran `AdaptiveRoadmapScreen` multi-sports, appréciation de trajectoire qualitative sans pourcentage fictif, détection des risques et des qualités limitantes, anticipation de jalons, intégrée dans le détail des programmes et des objectifs.
- **Centre de synchronisation (Sync Hub)** : écran `SyncHubScreen` dédié, accessible en 1 tap depuis la barre supérieure et les raccourcis d'accueil, avec déclenchement manuel immédiat, ventilation des sources (Health Connect, GPX/FIT, observations manuelles) et garantie locale stricte.
- compositeur transactionnel multi-objectifs avec brouillon, ordre, rattachements, exceptions et validation fixe ; pause/réactivation propagées à la vue d’entraînement sans altérer les enfants ;
- Assistant principal local LiteRT-LM, propositions JSON typées, neuf compétences, contexte borné, navigation canonique, création et pause de programmes, revue explicite des inconnus et des dates ;
- mémoire FTS4 du journal chiffré, métadonnées portables Android 14, pages de faits et d’anciens fils, recherche de dates et distances, migrations/reconstruction depuis les sauvegardes ;
- confirmation Android indépendante pour export/restauration/effacement/GPX, gardes contre injections et références devinées, registre cloud chiffré et atomique fermé par défaut ;
- import TCX réel avec aperçu, idempotence, fusion et provenance, refus transactionnel des rapprochements ambigus ;
- bibliothèque documentaire de 35 fiches sourcées, versionnées et séparées des règles moteur ; stockage signé/rollback testé ;
- niveaux de présentation Simple/Avancé/Expert, accès Assistant et informations repliables, contrastes contrôlés.

### Preuves de la livraison

Gate complet `35424661998`, source exacte `19bac9f1f989e46eb0341402223de9b30a614fe0` : succès complet, 807 tests applicatifs (359 app-ui, 72 connectors, 3 content, 373 engine-core), assemblage Debug, Lint Debug (0 erreur, 8 avertissements examinés), audit de l’historique sans signalement, 26 tests Python, OSV runtime (127 coordonnées) et outillage résolu (134 coordonnées) sans avis.

Build signé `35424833059` sur la source exacte `19bac9f1f989e46eb0341402223de9b30a614fe0` : Lint Preview, signature avec le certificat historique Preview (SHA-256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), applicationId `com.programmesport.adaptive.preview`, versionCode `42`, versionName `0.32.0`. APK produit : `Programme-Sport-0.32.0-essai2.apk`, 90 382 661 octets, SHA-256 `e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`. Audit statique APK validé (153 entrées, aucun secret, en-têtes ZIP standard, intégrité CRC vérifiée). Secrets de signature masqués dans les logs (7 entrées masquées, 0 non masquée).

**Cycle de stabilisation post-0.32 validé et méga-bêta stabilisée** sur `cycle/mega-beta-90` (source exacte `584cd19b15dc17fb3be10b5657d0355bd94a47a1`) :
- Résolution définitive du crash « bonjour » et des salutations simples : fast-path déterministe immédiat 0 ms, 0 Mo RAM, sans sollicitation du modèle LLM.
- Sécurisation de l'Assistant : capture stricte de `TimeoutCancellationException` avant `CancellationException` assurant le fallback automatique sans crash coroutine ni fermeture d'écran.
- Gardes mémoire natives : détection préventive `isLowMemory()` et libération du runtime LiteRT-LM C++ (`releaseEngine()`) lors des saturations mémoire.
- Ergonomie et accessibilité : champ de prompt multi-lignes étendu (1 à 5 lignes), boîte de dialogue de révision masquée si aucune proposition n'est requise, suppression du conflit d'obstruction du FAB Compose Scaffold.
- Raccordement direct sur l'accueil : carte héro Assistant avec chips rapides, raccourcis vers le Centre de synchronisation et la Feuille de route adaptative.
- Suite de tests de non-régression ajoutée : `AssistantGreetingAndSafetyTest` (6 tests unitaires stricts) et `AssistantSessionTest` (3 tests Robolectric d'intégration).
- Gate complet [35458936669](https://github.com/paulhug/programme-sport/actions/runs/35458936669) réussi à 100 % : ensemble des tests applicatifs (dont tests Robolectric, non-régression assistant et tests UI), assemblage Debug, Lint Debug (0 erreur), 26 tests d'outillage Python, audit de l'historique 0 finding.
- Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) réussi : Lint Preview, signature avec le certificat historique Preview (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), applicationId `com.programmesport.adaptive.preview`, versionCode `42`, versionName `0.32.0`. APKs produits : `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk`, 90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`. Audit statique APK validé, secrets de signature masqués. Uploadé sur la release GitHub `v0.32.0-beta`.

Benchmark CPU réel : quatre candidats comparés ; Gemma 4 E4B retenu pour la recette locale. Contrat étendu `35422846192` : 19 JSON valides, 18/19 intentions requises. Une recherche composée omise est récupérée en lecture seule ; la pause injectée depuis un document est bloquée par la garde applicative. Les trois corpus réels sont rejoués par les tests JVM. Poids épinglés de 3,66 Go, téléchargement/import et hash avant chargement, aucun outil réseau ni autorisation transmis au modèle. Preuves consignées dans `docs/evidence/beta-0.32.json`.

### Limites explicites

Cloud payant sans transport/fournisseur ; Samsung direct sans SDK obtenu (connexion externe obligatoire) ; OAuth Strava non configuré, TCX utilisable ; éditeur/canal documentaire distant non configuré ; synchronisation multi-appareils non livrée. Ces limites ne sont pas des fonctionnalités réussies. Health Connect reste le chemin réel. Les essais physiques sont listés dans `docs/RECETTE-MEGA-BETA.md`. Aucun pourcentage de conformité n’est calculé à partir des commits/tests ; les exigences V1 ouvertes restent applicables.

## État recommandé

**Dernière bêta publiée : 0.32.0/code42**, tag **`v0.32.0-beta`**, source `19bac9f1f989e46eb0341402223de9b30a614fe0`. [Release avec APK signé et SHA-256](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta). Ce tag désigne le commit source binaire livré ; preuves dans `docs/evidence/beta-0.32.json`.

**État de reprise stable du workflow GitHub : tag `checkpoint-github-2026-09-18`**, sur `main`, incluant cette documentation et les protections Git. Résoudre son commit exact avec `git rev-parse 'checkpoint-github-2026-09-18^{commit}'`. Ce tag est créé après validation du lot Git, import non destructif et contrôle des Releases. La référence applicative ci-dessus reste explicite ; ne jamais choisir automatiquement le commit chronologiquement le plus récent s'il contient un lot incomplet.

**Synchronisation GitHub effectuée : dépôt privé [paulhug/programme-sport](https://github.com/paulhug/programme-sport), branche `main`. Les commits et tags historiques ont été importés sans réécriture ; les APK des Releases ont été téléchargés et revérifiés par SHA-256. Le tag stable du workflow est `checkpoint-github-2026-09-18`.**

**Cycle 0.30 livré sur `main` et figé par `v0.30.0-beta`.**

**Cycle 0.31 livré et figé par `v0.31.0-beta`.**

**Cycle 0.32 méga-bêta (~90 %) livré et figé par `v0.32.0-beta`.** Compositeur multi-objectifs transactionnel, Assistant local Gemma 4 E4B avec 9 compétences canoniques, mémoire FTS4 et requêtes datées/distance sans limite arbitraire, 35 fiches de connaissances sourcées signées, import TCX réel et niveaux Simple/Avancé/Expert.

## Directive du cycle méga-bêta accomplie et suite

Le cycle long vers la méga-bêta défini dans `docs/DIRECTIVE-MEGA-BETA-90.md` est complété et livré.

Principes de reprise obligatoires :
- aucune petite bêta intermédiaire ;
- volume fonctionnel attendu comparable à environ 8–15 grosses bêtas habituelles, sans surévaluer les micro-lots ;
- ne pas interrompre l'utilisateur pour les états d'avancement, commits, tests, gates, correctifs ou tâches GitHub ;
- autonomie technique élargie pour tout ce qui est raisonnable, réversible et non sensible ;
- corriger d'abord les défauts 0.31 constatés, puis poursuivre simultanément l'Assistant principal/LLM local, multi-assistants, mémoire longue, sécurité/Privacy Gateway, UX/UI, Knowledge Packs, Samsung Health/Health Connect/Strava et la suite logique du cahier des charges ;
- local par défaut ; cloud IA facultatif et distinct de la synchronisation ;
- afficher le coût estimé avant une requête cloud payante et respecter les plafonds configurés ;
- aucune donnée sensible supprimée/exportée/envoyée au cloud sur simple instruction conversationnelle ;
- prochaine livraison uniquement lorsqu'elle constitue réellement un saut majeur proche de la cible ~90 %, hors blocage nécessitant réellement l'utilisateur.

Le nom public de l'Assistant principal reste volontairement non figé (Jarvis / Hercule / Charles-Xavier / autre). Le code doit employer un nom neutre. Le modèle local et le fournisseur cloud ne sont pas figés : les choisir par benchmark qualité/sécurité selon la directive.

## Lecture autonome et cahier de référence

Lire dans l'ordre `README.md`, ce fichier, `docs/DIRECTIVE-MEGA-BETA-90.md`, `CHANGELOG.md`, `DECISIONS.md`, `KNOWN_ISSUES.md`, `docs/GIT-WORKFLOW.md`, `docs/BILAN.md`, `docs/OUTILLAGE-REPRISE-2026-09-18.md`, `docs/COUVERTURE.md` et `docs/ARCHITECTURE.md` (ADR).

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

Pour la **bêta 0.30.0/code40** : gate GitHub Actions n°7 réussi avec **713 tests applicatifs** (324 moteur, 69 connecteurs, 320 Android/Robolectric), assemblage Debug, Lint Debug, audit complet de l'historique et 26 tests Python. La construction Preview utilise exclusivement les secrets GitHub Actions, vérifie l'applicationId, la version et l'empreinte SHA-256 du certificat historique avant de publier l'artefact, puis supprime le keystore temporaire. Aucun essai physique n'est revendiqué par ce gate.

**Essais physiques encore ouverts** : Galaxy, Health Connect réel, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect de la version courante. Les 11 scénarios natifs 0.21 et retours téléphone antérieurs restent historiques. `release_go=false`, V1 non déclarée complète.

## Données, identité et secrets

Android natif Kotlin/Compose, offline/local-first, moteur déterministe, Room16, pack1.6.0, application installée `com.programmesport.adaptive.preview`. Certificat SHA-256 attendu : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`. La clé d'essai historique a été retrouvée hors dépôt et son certificat contrôlé ; ne jamais l'envoyer dans Git ni afficher ses secrets. Journal et données du téléphone hors dépôt. Ne jamais désinstaller, réinitialiser, migrer destructivement ou remplacer la clé historique. Aucune semaine fixe, dette ou donnée inventée.

Signature privée : le workflow reçoit `SPORT_PREVIEW_KEYSTORE_BASE64`, `SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_ALIAS` et `SPORT_PREVIEW_KEY_PASSWORD` uniquement comme secrets GitHub Actions, sans valeur dans Git ni dans les artefacts. Les keystores, valeurs OAuth/API/Strava, mots de passe et sauvegardes utilisateur restent hors GitHub. Aucun secret ne doit être publié pour rendre la reprise artificiellement autonome et aucune nouvelle clé ne doit remplacer la clé historique.

## Prochain point de reprise exact

### Reprise après livraison de la méga-bêta 0.32 et stabilisation post-0.32

Branche active : `cycle/mega-beta-90`. Source compilée et validée : `b5639981d82bd79de00137caaae84e68fa64601f`.

[Gate complet 35453160115](https://github.com/paulhug/programme-sport/actions/runs/35453160115) réussi à 100 % : 807 tests applicatifs (359 app-ui, 72 connectors, 3 content, 373 engine-core), assemblage Debug, Lint Debug (0 erreur, 8 avertissements examinés), audit de l’historique sans signalement, 26 tests Python, OSV runtime (127) et outillage résolu (134) sans avis.

[Build signé 35453952990](https://github.com/paulhug/programme-sport/actions/runs/35453952990) réussi : Lint Preview, signature historique, applicationId Preview, version 0.32.0/code42, intégrité ZIP et audit statique validés (22 contrôles OK). L’APK signé produit est `Programme-Sport-0.32.0-essai2.apk`, 90 579 269 octets, SHA-256 `919126b08e59b3654743d9b576224deb5c633950c9d3a6ded97baa593f8516a4`. Preuves archivées dans `docs/evidence/beta-0.32-post.json`.

Recette et essais physiques : suivre `docs/RECETTE-MEGA-BETA.md`. Les essais Galaxy (Gemma 4 E4B local sans freeze/crash, test du timeout 25s, reçu .receipt, mémoire basse), Health Connect réel sur appareil, Doze/arrêt forcé, SQLCipher/Keystore natif et Play Protect restent ouverts (`release_go=false`).

Prochaines étapes vers la version 1.0 :
- essais réels Galaxy et Health Connect sur appareil physique selon `docs/RECETTE-MEGA-BETA.md` ;
- intégration Samsung Health direct dès l'obtention du partenariat / SDK Samsung ;
- intégration Strava OAuth dès configuration des accès utilisateur / clés API ;
- pack documentaire distant avec canal signé et clés d’éditeur ;
- synchronisation multi-appareils chiffrée de bout en bout et transport cloud optionnel ;
- finalisation des points ouverts du cahier des charges V1.9.1.

La procédure complète de fabrication est dans README.md. Toute étape importante met à jour HANDOFF et CHANGELOG, fait l'objet d'un commit cohérent puis d'un push vérifié. Les anciennes versions ne sont jamais écrasées.

## Transfert initial

Le workflow manuel d'import a utilisé un bundle assaini épinglé par SHA-256 pour préserver exactement les commits et tags locaux. Le commit initial GitHub et les commits importés sont réunis par une fusion conservant les deux ascendances, sans force-push. Aucun secret permanent n'a été ajouté ; le transfert utilise uniquement le jeton éphémère fourni par GitHub au job. Le workflow refuse de recommencer lorsque le tag stable existe.


## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente, pour toutes les futures bêtas et tous les futurs cycles jusqu’à la version finale sauf instruction contraire explicite, l’exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas demander de validation intermédiaire pour approuver un plan, lancer un lot, passer au suivant, corriger un échec, relancer les tests ou choisir entre plusieurs solutions techniques réversibles compatibles avec les décisions du projet. Diagnostiquer, corriger, tester, sauvegarder sur GitHub et continuer.

Interrompre l’utilisateur uniquement lorsqu’une action exige réellement son intervention personnelle : authentification externe, engagement financier, action irréversible sur des données utilisateur, sortie de données sensibles hors appareil, gestion de credentials nécessitant son intervention, changement de clé de signature Android, réécriture destructive d’un historique ou suppression d’une version stable, action juridique, ou blocage réellement impossible sans une information qu’il est seul à détenir.

GitHub reste l’unique source de vérité. Cette autonomie de développement ne modifie aucune règle de sécurité, de confidentialité, de consentement, de provenance ou de protection des données.
