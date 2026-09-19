# HANDOFF — reprise technique, 19 septembre 2026

## Cycle long — candidat final, publication non encore effectuée

Branche **`cycle/mega-beta-90`**. Candidat **0.32.0/code42**, moteur **0.32.0**, Room **18**, Knowledge Library **1.1.0**. La dernière bêta publiée reste 0.31 tant que les preuves de livraison ci-dessous ne sont pas complétées. Aucun tag intermédiaire à créer.

Le cycle intègre désormais :
- compositeur transactionnel multi-objectifs avec brouillon, ordre, rattachements, exceptions et validation fixe ; pause/réactivation propagées à la vue d’entraînement sans altérer les enfants ;
- Assistant principal local LiteRT-LM, propositions JSON typées, neuf compétences, contexte borné, navigation canonique, création et pause de programmes, revue explicite des inconnus et des dates ;
- mémoire FTS4 du journal chiffré, métadonnées portables Android 14, pages de faits et d’anciens fils, recherche de dates et distances, migrations/reconstruction depuis les sauvegardes ;
- confirmation Android indépendante pour export/restauration/effacement/GPX, gardes contre injections et références devinées, registre cloud chiffré et atomique fermé par défaut ;
- import TCX réel avec aperçu, idempotence, fusion et provenance, refus transactionnel des rapprochements ambigus ;
- bibliothèque documentaire de 35 fiches sourcées, versionnées et séparées des règles moteur ; stockage signé/rollback testé ;
- niveaux de présentation Simple/Avancé/Expert, accès Assistant et informations repliables, contrastes contrôlés.

### Preuves actuelles et prochaine opération

Gate `35423819430`, source exacte `86d885ffdcf7ce8011fc7a7244ada7104c1caa36` : succès complet, tests/Debug/Lint, audit de l’historique sans signalement, 26 tests Python, OSV runtime 127 coordonnées sans avis. Lint : zéro erreur, huit avertissements examinés (conventions Kotlin, espace allouable conservateur, disponibilité d’une version plus récente du runtime épinglé). Ce succès ne couvre pas les derniers correctifs de garde/UI.

Le candidat source **`19bac9f1f989e46eb0341402223de9b30a614fe0`** ajoute ces correctifs et l’audit OSV du graphe d’outillage réellement résolu, avec archivage de toutes les suites. **Gate complet `35424661998` à contrôler avant livraison.** Le build signé préliminaire `35424564770` porte le commit précédent `a5aa932a50f06c6c510096735b635cd85aeccbfb` ; refaire le build signé sur le candidat exact avant tag, même si le code applicatif est identique.

Benchmark CPU réel : quatre candidats comparés ; Gemma 4 E4B retenu pour la recette locale. Contrat étendu `35422846192` : 19 JSON valides, 18/19 intentions requises. Une recherche composée omise est récupérée en lecture seule ; la pause injectée depuis un document est bloquée par la garde applicative. Les trois corpus réels sont rejoués par les tests JVM. Poids épinglés de 3,66 Go, téléchargement/import et hash avant chargement, aucun outil réseau ni autorisation transmis au modèle. Latence/RAM/chauffe/batterie Galaxy non mesurées.

Terminer automatiquement : contrôler le gate exact, corriger si nécessaire, compiler/signature historique, examiner audit APK et logs masqués, publier uniquement la livraison substantielle, compléter les preuves et avancer `main` sans force. Les scripts ne régénèrent ni verrous ni empreintes pendant les gates.

### Limites explicites

Cloud payant sans transport/fournisseur ; Samsung direct sans SDK obtenu (connexion externe obligatoire) ; OAuth Strava non configuré, TCX utilisable ; éditeur/canal documentaire distant non configuré ; synchronisation multi-appareils non livrée. Ces limites ne sont pas des fonctionnalités réussies. Health Connect reste le chemin réel. Les essais physiques sont listés dans `docs/RECETTE-MEGA-BETA.md`. Aucun pourcentage de conformité n’est calculé à partir des commits/tests ; les exigences V1 ouvertes restent applicables.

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

Branche de travail : `cycle/mega-beta-90`, issue de `main` au commit `eea517491e0ce6ed587cabdda65a9c2a9b63ee1b`. Aucune nouvelle bêta publiée. Les fonctions et la reprise exacte sont décrites en tête de ce document. Le téléchargement Gradle local reste inaccessible ; les validations sont exécutées via GitHub Actions.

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
