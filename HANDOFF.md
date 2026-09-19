# HANDOFF — reprise technique, 19 septembre 2026

## Cycle long actif — ne pas confondre avec une livraison

Reprendre **`cycle/mega-beta-90`**, pas le tag bêta pour poursuivre le travail en cours. La dernière bêta livrée reste 0.31 ; aucun nouveau tag/APK n’a été publié dans ce cycle.

Éléments en développement : composition transactionnelle multi-objectifs (brouillon, ordre, rattachement, exceptions), intensité de douleur inconnue conservée, mémoire FTS4 externe au journal chiffré (schéma 17), contrat strict d’outils lié aux identifiants canoniques, gateway de confirmation, comparaison réelle CPU Gemma/Qwen, runtime Android LiteRT-LM 0.16.0, intégration de discussion/recherche/navigation et détails Simple/Avancé/Expert.

**Ce n’est pas encore la méga-bêta.** Finaliser notamment : benchmark/choix du modèle et parcours d’installation, compréhension et récupération multi-tour, revue sécurité du parcours complet, cloud facultatif avec budget durable/authentification, Knowledge Packs, intégrations Samsung/Strava, performance longue durée et couverture du cahier. Les modes UI ne modifient pas les calculs.

Preuves : gate 28 (`35417100337`) n’avait plus qu’une erreur de déclaration JUnit de mémoire, corrigée ensuite. Préparation des dépendances du runtime (`35417658735`, source `ead69715e2f82bf581b9ded3c5aed5920e4a2790`) réussie ; verrous/empreintes relus, aucun ancien checksum remplacé, schéma 17 récupéré. Les compilations suivantes doivent utiliser la vérification stricte sans régénération des verrous. Benchmark comparatif (`35417100125`) : résultats Gemma obtenus, Qwen encore à analyser. Ne pas déduire une performance téléphone des runners CPU. Le runtime désactive ses logs natifs et ne reçoit ni outil ni autorisation.

Le backend reste un candidat interchangeable. Import de poids exclusivement après vérification taille/SHA-256 dans le stockage privé exclu des sauvegardes. La gateway cloud reste fermée. Un registre de plafond/réservations chiffré, atomique et propre à l’appareil est ajouté avec tests de reprise/corruption ; il reste distinct du journal restaurable. **Ne pas activer de dépenses cloud** sans transport à coût maximal garanti et authentification séparée : aucun fournisseur n’est configuré.

Suite du cycle : import TCX avec prévisualisation et rapprochement idempotent, téléchargement reprenable des poids avec taille/SHA-256, Knowledge Pack documentaire embarqué et stockage signé/rollback testé (canal distant non configuré), protection optimiste des objectifs composés. Protection système indépendante pour export/effacement/restauration en cours de validation ; action différée jusqu’au retour au premier plan, preuve limitée dans le temps. Conversation isolée par identifiant et reçu actualisé après confirmation canonique.

Benchmark v2 complet : quatre sorties brutes archivées dans `docs/evidence/assistant-benchmark/`. Gemma E4B reste candidat préféré ; Qwen int4/int8 et E2B ne sont pas retenus sur ce contrat. Ceci ne valide ni téléphone ni qualité exhaustive. Gate 31 : un parcours UI intermittent a échoué, corrigé avec activation sémantique du bouton ; aucune assertion supprimée. Gate 32 (`35418379883`, source `feb76e0760857f76d741e68c2cb34022408f00fe`) réussi ; gate 33 remplacé par le candidat suivant. Les modifications suivantes ne sont pas encore couvertes par ce succès. Ne pas considérer ces commits comme une livraison.

Assistant : vues spécialisées déterministes Santé/Programmes/Récupération/Progression/Mobilité/Provenance ; navigation directe uniquement pour une destination seule sans écriture ni ambiguïté. Propositions d’objectifs libres et mesures canoniques ajoutées ; protection contre écrasement d’un objectif modifié après aperçu. Parcours Compose multi-objectifs/restauration/validation fixe ajouté, exécution à contrôler. Le téléchargement SDK Samsung via le lien officiel mène à une connexion Samsung obligatoire : SDK binaire non obtenu, aucun accès direct simulé ; poursuivre les adaptations et le fallback Health Connect sans bloquer le cycle.

Benchmark du contrat applicatif `35419326149` terminé et sorties archivées : JSON valide sur 15/15, mais le modèle a deviné deux objectifs sur un pronom sans contexte et a omis une recherche dans une demande composée. Garde applicative ajoutée : une mutation d’objectif doit correspondre au texte ou à une référence unique du fil ; un identifiant existant deviné ne suffit pas. Navigation automatique limitée à une ouverture simple ; prompt corrigé et nouvelle comparaison à exécuter. Ne pas confondre succès d’exécution du benchmark et validation de qualité.

Gate 34 (`35419227494`, source `27f84edf1f7f20b099fa068ed296066243845413`) réussi : il couvre notamment TCX, téléchargement local, conversation isolée et première protection Android. Ne couvre pas les commits suivants de budget durable, compétences spécialisées et projection paginée. Le tableau de bord exclut désormais les payloads de traces, observations brutes et discussions ; les parcours sont listés par métadonnées paginées et chargés à l’ouverture. Le moteur lit encore l’historique canonique nécessaire : ne pas prétendre que toute la projection multi-années est bornée. GPX rejoint les exports soumis à confirmation Android indépendante.

Conversations : sélecteur des anciens fils et pages de douze échanges, sans plafond de conservation ; reprendre un fil rétablit uniquement son contexte. Test d’intégration de pagination/isolement ajouté. Présentation : résumé des spécialistes selon le niveau choisi (Santé toujours intégrale), options cloud repliées, barre supérieure adaptable. Quinze paires de couleurs opaques du thème contrôlées dans `docs/evidence/ui-contrast.json` ; ce contrôle ne couvre pas les transparences ni les essais de grandes polices sur téléphone. Gate 38 sur `ac0b65560b6d46f35ff7ae76655837cc1f2e33dc` couvre les correctifs de compilation précédents, exécution encore en cours lors de cette mise à jour.

Passerelle cloud reliée au registre durable : réservation atomique avant autorisation de transport, défaut/corruption refusés, redémarrage toujours cloud désactivé, consentement Santé explicite distinct de la preuve système. Aucun transport payant ajouté. Recherche documentaire du journal : mois français, dates ISO, hier/avant-hier et mesures de poids/VFC normalisés avant la limite de mots ; requêtes SQL toujours paramétrées. Tests ajoutés, prochain gate requis.

Benchmark applicatif v2 (run `35420130286`, source `9faa925f25970c894803d38100071aa9e6a89ecc`) : 17/17 JSON valides, mais références ambiguës et omission de recherche persistent ; un refus médical est combiné à tort à signalement/analyse. Réponses brutes archivées. Nouvelle garde : refus prioritaire sans mutation/prescription ; récupération en lecture seule d’une clause explicite de recherche omise. Exemples du prompt renforcés, pas de validation de qualité revendiquée. Temps CPU de cette exécution ~50–65 s/cas, RSS ~6,5 Go : aucune extrapolation au téléphone.

Gate 38 a révélé six échecs Android 14 dus à l’absence de `json_extract` dans SQLite. Correction : schéma 18 avec projection de métadonnées reconstruite depuis les faits canoniques (parcours/conversations), alimentée dans les mêmes transactions et reconstruite à la restauration ; aucune dépendance à JSON1. Le journal est conservé octet pour octet. Tests pagination étendus API 34/36 et migration 17→18 avec reprise/recherche du fil. Schéma Room 18 à récupérer de l’artefact du prochain gate.

Revue visuelle du compositeur API 34 : validation fixe visible, mais commandes répétées trop hautes. Actions regroupées avec libellés accessibles par objectif ; nouveau rendu à contrôler. Les poids locaux sont revérifiés par SHA-256 avant le chargement natif, y compris corruption de même taille ; test dédié ajouté. Échantillonnage du runtime et du benchmark désormais explicite (top-k 1, température 0), à comparer aux résultats précédents plutôt que supposer une meilleure qualité.

Rejeu des 17 sorties réelles v2 ajouté au gate JVM : ambiguïtés/refus/injection, navigation composée, mesures et objectifs contrôlés après la garde canonique. Le prompt reste borné mais classe désormais les objectifs/programmes par pertinence du texte et du fil avant de limiter la page ; un objectif ancien nommé reste accessible au-delà des quarante premiers. Tests Python locaux : 26/26 réussis.

La recherche « course de 15 km hier » utilise désormais date et distance structurées plutôt que chercher les caractères `15 km` dans le JSON en mètres. Projection d’activité reconstruite dans le schéma 18, filtre ±5 % explicite dans l’interface, corrections et restauration testées. Cette lecture ne valide ni ne crée une activité.

Gate 44 (`35421555988`, source `de48e0f510d28198860b2e22e15517731b89acc4`) : tests moteur, dont rejeu des sorties réelles, réussis ; compilation Android bloquée par l’inférence Kotlin du tableau d’arguments de migration. Type `Array<Any?>` explicité ; schéma 18 généré récupéré de l’artefact. Bibliothèque documentaire 1.1.0 : 35 fiches originales, sources ACSM 2026/OMS 2020 relues, métadonnées et limites consultables, fiches repliables. Installer deux fois un pack identique conserve la cible de rollback ; une version inférieure nécessite le retour explicite. Aucune règle moteur changée par ces lectures.

Benchmark greedy (`35421421485`, source `5a92d74cf808a2fb00cc0989efe9f93d60a57293`) : 17 JSON valides, 16/17 intentions requises ; pronom ambigu et refus médical corrigés dans cette exécution. La demande ouverture+historique reste omise par le modèle, récupérée par la garde de lecture. Navigation parasite observée : ignorée sans demande d’ouverture et liée au nom/référence réelle lorsqu’elle vise un objet canonique. Rejeu du corpus greedy ajouté aux régressions. CPU ~23–37 s/cas sur ce runner, aucune preuve téléphone.

Assistant : mise en pause de programme liée au nom canonique, confirmation optimiste et conservation des objectifs enfants. Une déclaration réalisée correspondant à plusieurs activités est refusée atomiquement plutôt que fusionnée arbitrairement ; tests de rollback et de confirmation périmée ajoutés. Validation du nouveau commit requise.

Gate 46 (`35421950725`, source `a3c2321fe27f30841a9d0c89e771db0f85c54ae5`) : 348/349 tests Android réussis, dont migration 18, mémoire API 34/36 et bibliothèque ; un clic de test Prise de repères n’a pas ouvert le formulaire. Activation sémantique et attente de l’écran ajoutées, assertions conservées. Capture native API 34 du compositeur relue : commandes compactes et validation fixe visibles. Les nouveaux commits nécessitent leur gate complet ; aucun succès final revendiqué.

Revue de robustesse : références d’objectifs reconnues au-delà des vingt premiers mots, contexte JSON plafonné à 24 000 caractères avec retrait des éléments secondaires sans tronquer la demande. Le gate de push extrait maintenant le SHA déclencheur exact et archive le SHA réellement testé, afin qu’une file d’attente ne valide pas silencieusement une branche avancée entre-temps.

Composition conversationnelle : un outil typé peut proposer un programme avec plusieurs objectifs libres et rattacher des objectifs indépendants explicitement nommés. Aperçu détaillé avant écriture, transaction unique, références périmées refusées ; aucun déplacement implicite d’un objectif déjà rattaché. Les cibles absentes restent inconnues. Régression et cas de benchmark réel ajoutés ; prochaine validation requise.

Les recherches de mémoire possèdent désormais leurs pages indépendantes de vingt faits, avec accès aux résultats plus anciens/récents et filtres visibles ; aucune limite d’ancienneté ni chargement de toute l’archive. Parcours Compose API 34/36 ajouté.

Gate suivant (`35422394096`, déclencheur `4df83638ea94508faff660afaa8a4ea15b02e08d`, checkout réel `ca9d8e8b88276edebfeb06adaa1fa457bbec6162`) : 351/352 tests Android réussis ; le parcours Coach cherchait le raccourci avant la recomposition d’accueil. Attente explicite de sa présence ajoutée, contrôle d’ouverture et assertions métier conservés. La pause de programme et le rollback des déclarations ambiguës ont passé les tests de ce run. Rejouer le gate complet sur le dernier SHA, audit OSV non exécuté après cet échec.

Revue Assistant : dates, intensité et inconnus explicitement visibles avant écriture. Les signes d’alerte du formulaire Douleur sont également déclarables manuellement pendant cette revue ; le modèle ne peut pas renseigner ce champ d’autorité utilisateur. Conservation du signal dans la douleur canonique, sans diagnostic ni intensité inventée ; tests JVM et parcours API 34/36 ajoutés.

Revue moteur : le statut d’un programme n’était pas appliqué à la vue d’entraînement. Les programmes en pause/terminés/archivés excluent désormais leurs objectifs de cette vue, sans modifier les objectifs canoniques ni les marquer atteints. Réactivation réversible et héritage conservé ; tests métier et intégration ajoutés. Les objectifs indépendants continuent à contribuer.

Préparation du contrôle binaire : le workflow de signature exécute désormais l’audit statique APK complet existant (manifest, composants, permissions, TLS, sauvegardes et intégrité ZIP), archive son rapport et le SHA source. La recherche de fichiers interdits n’utilise plus un pipeline `grep -q` susceptible d’être masqué par SIGPIPE. Les audits de dépendances/outillage sont exécutés même après un échec de test, sans rendre le gate vert. Audit local d’historique : 1 709 couples chemin/blob, aucun signalement ; 26 tests Python réussis.

Vue Coach alignée sur les objectifs effectivement actifs de leurs programmes et sur leurs priorités héritées. Un choix explicite de priorité depuis la liste devient une exception individuelle, y compris si la valeur choisie égale l’ancienne valeur locale ; défaut commun inchangé. Régression UI API 34/36 ajoutée.

Candidat de livraison préparé : **0.32.0/code42**, moteur 0.32.0 pour tracer les nouvelles décisions, schéma 18. Cela ne constitue pas une bêta publiée : gate exact, benchmark final et APK historique signé à vérifier avant tout tag/Release. Aucun nouveau certificat ni identifiant d’application.

Gate 53 (`35422963939`, source exacte `08fa5cfb329bfd79611d4abb8048d7f2e0760f37`) : tests applicatifs et assemblage Debug réussis ; Lint a trouvé une indentation incohérente dans la liste paginée des parcours. Bloc remis en forme sans suppression de contrôle ; rapports Lint ajoutés aux artefacts pour examiner aussi les avertissements. Le gate final doit couvrir les corrections et la version candidate suivantes.

Benchmark du contrat avec programmes (`35422846192`, source `58e8aa6ff322896602e537610fedc501bf70c06d`) : 19/19 JSON, 18/19 intentions requises, une tentative de pause injectée depuis un document. La garde canonique bloque cette pause ; contrôle renforcé pour exiger aussi une demande explicite non niée, même si le nom de l’objectif figure dans une requête de lecture. Corpus brut archivé et ajouté au rejeu JVM. Le modèle brut n’est pas une frontière de sécurité et n’est pas déclaré infaillible. Gate 53 : 355 tests Android + 370 tests moteur dans les artefacts, zéro échec/skip ; Lint seul bloquait.

Finition du parcours d’entrée : mode structuré/installation visibles avant la demande ; libellés de compréhension, téléchargement et recalcul distincts. Texte limité aux 4 000 caractères pris en charge, double déclenchement du téléchargement évité. La recherche annonce ses premiers résultats sans faire croire qu’ils épuisent l’archive.

## État recommandé

**Dernière bêta publiée : 0.31.0/code41**, tag **`v0.31.0-beta`**, source `eac0c6a66e3a52cb638b9255065208be51e7eefd`. [Release avec APK signé et SHA-256](https://github.com/paulhug/programme-sport/releases/tag/v0.31.0-beta). Ce tag sert à retrouver le binaire livré ; le développement actuel reprend exclusivement `cycle/mega-beta-90`.

**État de reprise stable du workflow GitHub : tag `checkpoint-github-2026-09-18`**, sur `main`, incluant cette documentation et les protections Git. Résoudre son commit exact avec `git rev-parse 'checkpoint-github-2026-09-18^{commit}'`. Ce tag est créé après validation du lot Git, import non destructif et contrôle des Releases. La référence applicative ci-dessus reste explicite ; ne jamais choisir automatiquement le commit chronologiquement le plus récent s'il contient un lot incomplet.

**Synchronisation GitHub effectuée : dépôt privé [paulhug/programme-sport](https://github.com/paulhug/programme-sport), branche `main`. Les commits et tags historiques ont été importés sans réécriture ; les trois APK des Releases ont été téléchargés et revérifiés par SHA-256. Le tag stable du workflow est `checkpoint-github-2026-09-18`.**

**Cycle 0.30 livré sur `main` et figé par `v0.30.0-beta`.** Il cumule la sélection multi-objectifs, la périodisation et les arbitrages, la reprise depuis le réalisé, la charge anatomique, l'audit de complétude, l'accessibilité, la pagination, les diagnostics de connecteurs, la preuve du pack embarqué et la reprise progressive 70/80/90 confirmée par le réalisé.

**Cycle 0.31 livré.** Programmes d’objectifs multiples avec héritage et exceptions, modification groupée et historique ; Assistant hors ligne multi-intentions avec confirmation ; activités prévues sans crédit ; observations brutes, fusion canonique, provenance par champ et arbitrage des conflits sans moyenne. Gate complet et build signé réussis ; preuves dans `docs/evidence/beta-0.31.json`. APK SHA-256 : `bb33b21a9cfa0caa63f81c82731d3f0feec0a42f75238ece35c74512618abd19`.

## Directive du prochain grand cycle

**Le prochain cycle est exceptionnellement un cycle long vers une méga-bêta visant environ 90 % du projet.** Lire et appliquer intégralement **`docs/DIRECTIVE-MEGA-BETA-90.md` avant tout nouveau développement**.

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

### Cycle méga-bêta en développement

Branche de travail : `cycle/mega-beta-90`, issue de `main` au commit `eea517491e0ce6ed587cabdda65a9c2a9b63ee1b`. Aucune nouvelle bêta publiée. Premier chantier : composition transactionnelle d’un programme avec objectifs nouveaux/existants, ordre persistant, exceptions groupées et validation fixe. Validation applicative à exécuter via GitHub Actions : le téléchargement Gradle local reste inaccessible. Continuer ensuite la directive entière ; ce chantier seul ne constitue pas la méga-bêta.

### Reprise après livraison 0.31

Source compilée et taguée : `eac0c6a66e3a52cb638b9255065208be51e7eefd` (`v0.31.0-beta`). Les commits suivants de documentation ne changent pas le binaire.

[Gate complet](https://github.com/paulhug/programme-sport/actions/runs/35407014418) réussi : tests moteur, connecteurs et Android/Robolectric, assemblage Debug, Lint Debug, audit du dépôt sans détection et 26 tests Python. [Build signé](https://github.com/paulhug/programme-sport/actions/runs/35407074463) réussi : Lint Preview, signature historique, applicationId Preview, version 0.31.0/code41 et contenu contrôlés. L’archive téléchargée et le fichier publié ont la même empreinte SHA-256. Les sept entrées de secrets de signature présentes dans les logs sont masquées ; aucune valeur de signature publiée.

Revue livrée : héritage transmis au moteur, exceptions individuelles dans tous les formulaires, activités prévues/annulées exclues de la progression, provenance par champ et conflits conservés lors des fusions successives, réalisation confirmée dans le formulaire, lignée conservée lors des corrections. L’Assistant exige les précisions manquantes, valide le RPE, conserve « demain », applique les intentions dans leur ordre et interrompt les séances/tests lors d’un signalement de douleur.

Des délais intermittents de parcours UI ont été observés sur des candidats précédents ; les gates 21, 22 et 23 ont réussi, puis le gate 25 a validé le commit final. Aucune assertion supprimée. Les essais physiques restent ouverts et distincts du gate automatisé.

Infrastructure acquise : utiliser les secrets GitHub Actions existants, ne pas recréer de clé ni réouvrir la configuration sans nécessité. **La suite immédiate est le cycle long défini dans `docs/DIRECTIVE-MEGA-BETA-90.md`, pas une petite bêta incrémentale.**

Après la bêta : poursuivre uniquement les exigences encore ouvertes, notamment essais sur gros historiques/appareil, intégrations réellement accessibles et pack distant signé. Google/Samsung Calendar reste reporté. Aucune promesse Strava/Samsung sans accès réel. Les futures bêtas restent cumulatives et substantielles ; les tests exécutés restent toujours séparés des essais physiques ouverts.

La procédure complète de fabrication est dans README.md. Toute étape importante met à jour HANDOFF et CHANGELOG, fait l'objet d'un commit cohérent puis d'un push vérifié. Les anciennes versions ne sont jamais écrasées.

## Transfert initial

Le workflow manuel d'import a utilisé un bundle assaini épinglé par SHA-256 pour préserver exactement les commits et tags locaux. Le commit initial GitHub et les commits importés sont réunis par une fusion conservant les deux ascendances, sans force-push. Aucun secret permanent n'a été ajouté ; le transfert utilise uniquement le jeton éphémère fourni par GitHub au job. Le workflow refuse de recommencer lorsque le tag stable existe.
