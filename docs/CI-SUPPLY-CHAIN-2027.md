# Checkpoint Work — CI, supply-chain et gate reproductible

9 octobre 2026. Base exclusive `45d73aa3b199a8c20694b370d5b98b96ab6d1f6a`,
branche `chatgpt/samsung-health-android-043`. Le checkpoint est le commit contenant ce rapport.
L’[audit sécurité précédent](SECURITY-2027-AUDIT.md) reste acquis ; il n’est pas recommencé.
Aucune modification produit, version, clé, signature ou dépendance Android ; aucune APK,
Release, compilation Android ou CI déclenchée. Preuves :
[tests locaux](evidence/ci-supply-chain-2027/local-tests.json),
[provenance des actions et frontière Claude](evidence/ci-supply-chain-2027/provenance-review.json).

## Workflows réellement relus

Tous les fichiers de `.github/workflows` au SHA de base ont été relus, ainsi que leurs
scripts de checkout, build, signature, import/restauration et téléchargements de banc.

| Workflow | Déclencheurs | GITHUB_TOKEN | Actions / rétention | État ou limite |
| --- | --- | --- | --- | --- |
| `build-preview.yml` | manuel, branche Work imposée | contents: read | 4 pins / 3 jours | Source immuable, historique avant secrets, cache désactivé, livraison obligatoire |
| `validate-cycle.yml` | manuel ; push lot/** et cycle/mega-beta-90, chemins bornés | contents: read | 4 pins / 14 jours | Historique avant Gradle ; preuves upload non bloquant mais absence annoncée |
| `prepare-local-runtime.yml` | manuel ; push cycle/mega-beta-90 sur son fichier | contents: read | 4 pins / 3 jours | Réécriture explicite des locks/checksums pour revue, jamais verdict de gate |
| `banc-assistant.yml` | manuel ; push claude/** sur banc/workflow | contents: read | 2 pins / aucun upload | JAR/POM hors vérification Gradle ; mesure facultative |
| `banc-litertlm.yml` | manuel ; push claude/** sur script/workflow | contents: read | 1 pin / aucun upload | PyPI et modèles : limites décrites ci-dessous |
| `benchmark-assistant-contract.yml` | manuel ; push cycle/mega-beta-90, chemins bornés | contents: read | 3 pins / 3 jours | Poids attendus par SHA-256, runtime PyPI non verrouillé transitivement |
| `benchmark-local-models.yml` | manuel ; push cycle/mega-beta-90, chemins bornés | contents: read | 3 pins / 3 jours | Révision et hash des poids consignés, pas checksum indépendant imposé |
| `diagnostic-modeles.yml` | manuel ; push claude/**, chemins bornés | contents: read | 1 pin / aucun upload | Requêtes anonymes de disponibilité, aucune signature |
| `mesure-modele.yml` | manuel ; push claude/**, chemins bornés | contents: read | 1 pin / aucun upload | llama.cpp non immuable, risque résiduel établi |
| `diagnostic-droits.yml` | manuel ; push claude/** sur son fichier | contents: write | aucune action | Création/suppression de tags de sonde ; PAT RELEASE_TOKEN au seul pas de sonde |
| `import-checkpoint.yml` | manuel, import historique unique | contents: write | aucune action | Bundle/APK historiques SHA-256 fixes, import non destructif, tag d’idempotence |
| `restore-lot-bundle.yml` | manuel | contents: write | aucune action | Bundle SHA-256 obligatoire, lot/*, ascendance vérifiée, push sans force |

Neuf workflows ont seulement `contents: read`; les trois writers ont besoin de
`contents: write` pour leurs opérations existantes. Aucune autorisation actions/packages/
id-token/pull-requests n’est demandée. Aucun pull_request/pull_request_target/workflow_run,
workflow réutilisable, action composite/locale, download-artifact ou cache Actions explicite.
Pas de voie de secrets pour les PR de forks dans les déclencheurs actuels. Cela ne prouve
pas les permissions des PAT ni les réglages d’administration du dépôt, non lus ici.
Les writers manuels importent du code choisi par un opérateur de confiance ; leurs hashes
ne constituent pas une sandbox contre cet opérateur. Ils ne sont pas exécutés pendant ce lot.
Les neuf push restent bornés ; aucun déclencheur ajouté à Work, aucun auto-trigger de gate.

## Constats corrigés et observations

| ID / gravité | Statut | Preuve et correction |
| --- | --- | --- |
| CI-01 — HAUTE, intégrité | CORRIGÉ | source_ref interpolé dans le shell de validation. Une branche Git valide `$(>unexpected-execution)` crée un marqueur temporaire sur l’ancien script ; contre-test rouge avant, vert après passage par env et expansion citée. Les matrices des bancs passent aussi par env. |
| CI-02 — HAUTE, sécurité du gate | CORRIGÉ | Six contre-tests échouent sur le scanner de 45d73aa : replace/grafts masquent l’ascendance ; clone partiel déclaré complet ; tags blob/arbre ignorés, dont le ZIP corrompu sous un autre chemin. Refus explicite des historiques substitués/partiels et scan des tags non commit. |
| CI-03 — HAUTE, absence de contrôle | CORRIGÉ ; exécution réelle à prouver | Le workflow signé n’appelait pas --history et son checkout était shallow par défaut. Les deux gates ont checkout complet sans filtre, contrôle des objets et scan obligatoire avant Gradle ; signé avant SDK/clé. |
| CI-04 — MOYENNE, supply-chain | CORRIGÉ | 23 références mutables, cinq familles, épinglées sur les commits officiels effectivement observés. Aucun changement de major ni campagne de versions. |
| CI-05 — MOYENNE, provenance | Risque statique corrigé ; chaîne réelle à prouver | find -print -quit choisissait arbitrairement une APK parmi plusieurs. Désormais un fichier régulier unique, checkout propre, absence de sorties anciennes, même source/workflow/run/tentative, hash et preuves exigés. Lecture des vrais champs statiques BuildConfig du DEX, pas recherche d’une chaîne quelconque. |
| CI-06 — FAIBLE, outillage | CORRIGÉ | Rétentions implicites des trois workflows de revue/benchmark ramenées à trois jours. Publication signée sérialisée sans annuler une publication active ; nom source/run/tentative et manifeste de provenance. |
| CI-O1 — MOYENNE, supply-chain | RISQUE DÉMONTRÉ, laissé explicite | mesure-modele télécharge un exécutable des trois dernières Releases llama.cpp sans checksum obligatoire, ou clone sa branche par défaut. Aucun compromis observé. Pas de version arbitrairement choisie ; choisir un runtime connu et ses empreintes avant de traiter ces mesures comme reproductibles. |
| CI-O2 — MOYENNE, supply-chain | OBSERVATION / limite prouvée de verrouillage | Bancs : pip fixe litert-lm-api mais pas toutes les transitives/hashs ; assistant-bench télécharge JAR/POM depuis Google/Maven sans verification-metadata. Hors chaîne APK signée. Les scripts de mesure ne sont pas modifiés en concurrence avec Claude. |
| CI-O3 — FAIBLE, reproductibilité | OBSERVATION | ubuntu-latest, Temurin 21/Python 3.12 et sélection des derniers outils Android installés restent variables par patch/image. Aucune preuve de build octet pour octet identique ; figer davantage demande une revue fonctionnelle ultérieure. |
| CI-O4 — FAIBLE, maintenance | OBSERVATION | Les pins conservent Node20 ; setup-java v4 est désormais annoncé déprécié par son dépôt officiel. Migration de major candidate, non effectuée dans ce lot. |

## Provenance des pins et outils

| Dépôt officiel / action | Version conservée | Commit immuable |
| --- | --- | --- |
| actions/checkout | v4 observé | `11d5960a326750d5838078e36cf38b85af677262` |
| actions/setup-java | v4 observé | `cf277c60eb25467037889841efdb72551f06f6c3` |
| actions/setup-python | v5 observé | `a26af69be951a213d495a4c3e4e4022e16d87065` |
| actions/upload-artifact | v4 observé | `ea165f8d65b6e75b540449e92b4886f43607fa02` |
| gradle/actions/setup-gradle | v4 → v4.4.3 | `ed408507eac070d1f99cc633dbcf757c94c7933a` |

Refs, manifests à ces commits et métadonnées officiels lus via GitHub. Les deux tags annotés
Gradle ont été pelés jusqu’au commit, jamais utilisés comme SHA de commit. Leur signature
est marquée vérifiée par GitHub ; cela ne remplace pas une revue intégrale du code des actions.
Registre maintenable : `tools/ci-action-pins.json`; commentaires humains conservés dans YAML.
`check_ci_supply_chain.py` impose les pins approuvés, droits, absence d’expression shell,
checkout complet, cache et rétention. C’est un garde conservateur sur les formes YAML
actuelles, pas un analyseur YAML universel ni une preuve de tous les réglages GitHub.

Gradle reste **9.6.0**, via `./gradlew` et son `distributionSha256Sum` existant
`bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01`.
Les gates ne restaurent ni n’écrivent de cache Gradle ; le workflow préparatoire utilise
un cache en lecture seule et produit seulement des locks/checksums à relire. Suppression du
double cache setup-java/Gradle. Vérification Gradle stricte et --no-build-cache conservés.
Repos Maven, dépendances Android, SDK/JDK et versions applicatives inchangés.

## Historique complet : état exact et preuve attendue

Clone et fetch Git natifs tentés : authentification Git indisponible. Connexion GitHub utilisée
pour restaurer **le commit, les arbres et l’index Work exacts**, avec seulement les blobs utiles
à ce lot ; les fichiers non téléchargés sont marqués skip-worktree. Aucun travail local antérieur
n’était présent dans le dossier courant. Ce snapshot n’est pas un clone historique complet.
Tentative réelle de --history : **complete=false**, 1 870 paires de l’index de base,
1 history-incomplete et 1 819 blob-unavailable ; le parent immédiat add13efe n’est pas restauré.
Ce sont des limites du checkout local, pas une affirmation d’objets manquants sur GitHub.
L’ancien audit s’arrêtait plus loin dans l’ascendance sur 8fd0a2d ; aucune de ces limites
ne vaut succès du scan. **Full-history réel NON VALIDÉ.**

Le checkout épinglé, avec fetch-depth: 0, récupère toutes les branches et tous les tags ;
son implémentation officielle a été vérifiée. fetch-tags: true reste explicite ; aucun filtre
blob:none ou sparse checkout. Le workflow ne checkout que la source demandée/immuable,
pas les sources Claude. `verify_ci_checkout.py` refuse source attendue différente, checkout
sale, shallow/partial/promisor, replace/grafts et objets absents/corrompus : rev-list --objects
--all --missing=error puis fsck --full --strict. Il consigne refs/SHAs, arbre, nombre de commits,
SHA du workflow et du run. Son rapport distingue objets complets et **scan pas encore passé**.
Ensuite --history inspecte commits fusionnés, histories tag-only et tags vers arbres/blobs,
archives incluses ; toute erreur est bloquante. Portée : toutes les refs effectivement récupérées
à cet instant, sans prétendre inspecter objets distants inaccessibles ou futurs pushes.

La prochaine vraie CI doit produire checkout.json + repository-history.json complet sans
constat, et conserver les exceptions exactes. Aucune CI « juste pour voir » n’a été lancée.
Un upload de preuves refusé reste visible ; ce refus ne transforme jamais un scan incomplet
en succès. Les primitives de parsing DEX et la chaîne signée réelle doivent aussi être
confirmées lors de ce prochain gate consolidé.

## Exception ZIP historique inchangée

Introduction `b77170725bca1198281431e742ede1fe4397c86a`, chemin exact
`docs/design-v2/samsung-health-reference-originals.zip`, blob
`2e9bd540312c2b9fcf2af884f186275debcec298`, SHA-256
`1d7f9a940a1b1ad23cb3bad937e55d92dd88b022d33a90b515d0401df1bb87d0`.
Les 7 506 octets ont été récupérés comme fixture binaire exacte et rehashés ; ils ne sont
pas réintroduits dans le HEAD. Exception historique uniquement, triple identité exacte,
jamais HEAD/index ; scan brut de secrets et préfixe JPEG maintenus, octets perdus non auditables.
Les quinze tests originaux passent : même chemin/hash différent, autre ZIP corrompu,
corruption au HEAD, suppression seulement staged, ZIP valide réellement inspecté.
Nouveau contre-test : tag direct vers le même blob sous `refs/tags/corrupt.zip` **refusé**,
aucune exception transférée par identité de blob seule. Aucune réécriture d’historique.

## Chaîne d’artefacts et limites des preuves

Le build signé checkout le SHA immuable de l’événement. La référence demandée peut être
branche courte/complète, tag ou SHA, mais doit résoudre vers ce SHA ; aliases contre-testés.
Avant les secrets : checkout propre, historique et absence de sorties module périmées.
Tests et build utilisent le wrapper vérifié, sans cache. SDK Samsung privé : taille/hash fixes,
requête sans redirection ni URL loggée, fichier exclusif privé ; aucun changement de clé.
Signature/certificat attendu, applicationId et version/code restent contrôlés sur le binaire.
La provenance exige également SHA/run/version/code/applicationId dans **les champs statiques
de la classe BuildConfig définie**. Une chaîne ailleurs dans le DEX ne suffit pas.
Formats DEX standard 035–040 seulement ; autre format ou classe absente échoue franchement.

Un seul installer, SHA-256, rapports signataire/tests/sécurité/Samsung/checkout/historique et
leurs hashes dans provenance.json ; nom incluant source/run/tentative, rétention trois jours.
L’upload signé doit réussir ; contrôle final bloque sinon. Clé et SDK retirés par always().
Pas de secret ajouté aux manifests de provenance : seulement identités, hashes et version.
Ce manifeste n’est **pas une attestation SLSA signée**, ni une garantie contre un runner ou
un outil déjà compromis. Logs de tests futurs restent à inspecter sur fixtures synthétiques ;
aucune donnée privée ni log de signature réel n’a été produit ou lu ici.

**83 tests ciblés verts** : 31 nouveaux tests CI, 15 scanner/ZIP, 24 guards workflows,
13 Samsung CI. Sept contre-épreuves rouges sur la base (six historique, une shell).
Douze YAML et 32 scripts shell analysés ; PyYAML uniquement pour cette vérification locale,
aucune dépendance ajoutée au gate. Tests négatifs : source/workflow différents, workspace sale,
anciens outputs, zéro/multiples APK, symlink, ancien timestamp, changement de tentative,
historique incomplet, champs DEX trompeurs/tronqués et tables excessives, permissions/caches/
pins/rétention/trigger privilégié. DEX : tables synthétiques et transport ZIP mocké ; fichier
de provenance positif teste les hashes avec validateur binaire mocké. **Aucune vraie APK**
construite, signée ou exécutée ; aucune preuve Galaxy, Keystore/SQLCipher natif ou mort OS.

## Claude et arrêt

HEAD initial `0ee598d734f13f5f437d3172a50b12bbe3929b23` ; dernier observé
`37c7f39a266e30c6c6ccbf32d889bdbe1a5a0cce`. Trois commits, huit chemins de
Santé/Assistant/contrats/prototypes : seuls HEAD et noms de fichiers comparés pour les
chevauchements, aucun contenu de ces nouveaux commits importé, modifié ou compilé.
Aucun chevauchement avec les fichiers de ce lot. Aucun problème Experience supplémentaire
transmis ni solution imposée ; les observations sécurité précédentes restent ouvertes.
Toute préparation destinée à Claude reste candidate non normative selon HANDOFF.
Lot arrêté après ce checkpoint unique poussé. Prochaine preuve : vrai gate consolidé complet,
sans réactiver cet audit ni reconstruire Run57 pour sa documentation.
