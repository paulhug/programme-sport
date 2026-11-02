# Raccord D20 GitHub → Windows — proposition non activable en l'état

Préparation de #347, distincte du développement dirigé par Work cloud dans #285.
Cette proposition réutilise le SDK Windows, le banc D20 et les recettes
`tools/native-durability`. Elle ne crée ni serveur, ni scheduler, ni deuxième
système de tests. Aucun runner, compte, clé, profil Android ou APK n'est installé.

## Voie officielle : disponibilité du compte non établie

Vérification du 02/11/2026 : la documentation officielle décrit Work Cloud →
Allow local computer access, une version desktop compatible et une nouvelle tâche.
Elle précise que la disponibilité dépend du workspace et du déploiement.
https://learn.chatgpt.com/docs/enterprise/cloud-local-access

L'accès web officiel essayé depuis le navigateur intégré montre **Se connecter** :
aucune session authentifiée n'y permet de lire Admin Console → Permissions.
Les outils desktop exposés ne fournissent pas cette permission effective. L'accès
existant de ce chat local ne prouve pas celui de Work cloud. Verdict exact :
**vérification bloquée pour ce compte**, pas « fonctionnalité absente ».
Aucune connexion, modification des permissions ou nouvelle tâche n'a été créée.
Work cloud en cours reste intact ; une ancienne tâche ne gagne pas cet accès
rétroactivement. La vérification administrateur reste une condition ouverte.

## Contenu et état réel

- `tools/native-durability/local_preflight.py` : recette ponctuelle Windows,
  exclusivement `adb devices`, `get-state`, cinq `getprop`, `git rev-parse HEAD`
  et présence des outils existants. Aucun build/wrapper candidat exécuté.
- `request.schema.json` : scénario unique et SHA complet ; aucun champ libre
  commande/script/classe/chemin/appareil.
- `policy.example.json` : emplacements fictifs à remplacer uniquement lors du
  provisioning revu ; aucune configuration personnelle, clé ou série copiée.
- `workflow.yml.disabled` : exemple hors `.github/workflows`, avec job
  littéralement désactivé et sans transport opérationnel. Aucun effet Actions.
- `evidence/physical-preflight-20261102.json` : observation physique antérieure,
  pas un résultat du code de cette PR. Le SHA de demande est une référence ;
  le HEAD du banc est rapporté séparément. Aucun code de candidate exécuté.
- Tests Python locaux ciblés : admission, absence de subprocess sur refus,
  idempotence, désactivation et filtrage de sortie. Aucun test Android/CI.

Le précontrôle physique antérieur a reconnu SM-G996B, Android15/API35, ARM64,
ADB `device`. Java25.0.4 et Gradle9.6.0 existants exécutés hors projet,
SDK platform-tools37.0.1, plateforme37.0 et build-tools36/37 présents.
La recette ponctuelle a ensuite été désactivée. La copie du reçu contient sa
date et sa clé ; ne pas lui attribuer le SHA de cette PR ni la date d'un rejeu.

## Admission locale et idempotence

Le script accepte un fichier demande, un fichier politique et un répertoire état
fournis par un **appelant local de confiance**. Ces chemins ne viennent jamais
d'une issue ou d'une PR. Le JSON rejette les champs inconnus et les clés dupliquées.
Le SHA doit être complet et présent dans une liste approuvée localement.

La clé SHA256 des quatre champs canoniques est réclamée par création exclusive
avant ADB. Un doublon ou un état incomplet après arrêt refuse le rejeu ; il faut
un examen local, pas supprimer la réclamation pour relancer automatiquement.
L'absence du fichier local `ENABLED` refuse toute nouvelle invocation.
Le retrait du fichier n'interrompt pas une invocation déjà admise : arrêter aussi
le processus contrôlé pour une révocation immédiate. Aucun processus permanent.

Ce script **n'authentifie pas GitHub** et n'est pas une frontière de sécurité
contre un runner exécutant déjà du code arbitraire. La politique, l'état et le
contrôleur doivent être hors checkout candidat, détenus par l'administrateur et
inaccessibles en écriture aux sources qualifiées. Les chemins de la politique
sont de confiance ; leur intégrité et celle des exécutables doivent être revues
avant toute activation. Aucun mécanisme de téléchargement ou d'exécution distante
n'est fourni par cette PR.

## Frontières obligatoires avant toute installation initiale

1. Compte Windows dédié **standard**, aucun droit administrateur. ACL testées
   sous cette identité : écriture banc/cache propres seulement ; lecture/exécution
   des seuls outils SDK/JDK/Gradle déjà présents nécessaires. Pas d'accès au compte
   personnel, GLM, clés SSH/ADB, credentials/API, keystores, sauvegardes ou secrets.
   Pas de copie des clés ADB personnelles ni réutilisation implicite du daemon
   personnel. La disponibilité USB/ADB et ses droits effectifs restent à éprouver.
2. Restriction **serveur** vérifiée aux seuls workflows/revisions admis : un autre
   workflow du dépôt ne doit pas pouvoir faire exécuter du code sur le PC.
   Les labels, `if`, `workflow_dispatch`, `contents: read`, un environnement
   protégé et un runner éphémère ne suffisent pas à garantir cette propriété.
   Le dépôt est personnel ; ne pas présumer disponibles les restrictions des
   runner groups d'organisation. Sans contrôle démontré : **aucun enregistrement**.
3. ADB donne un accès plus large qu'une fixture. Le compte Windows dédié ne
   garantit pas l'isolation des données du S21+ personnel. Aucun code de PR, script
   Gradle candidat ou job non fiable ne doit obtenir l'USB/ADB de ce téléphone.
   Si l'accès ne peut être borné, garder la recette locale contrôlée ou utiliser
   une isolation matérielle/VM réellement éprouvée ; ne pas prétendre qu'un profil
   secondaire constitue à lui seul une frontière contre ADB arbitraire.
4. Work envoie une demande structurée par une identité/workflow autorisé : vérifier
   origine et révision par l'API indépendante, pas par le texte de l'issue ou un
   champ `approved`. Contrôleur épinglé et revu distinct du SHA à qualifier ;
   un SHA exact n'atteste pas l'innocuité des scripts de build de ce SHA.
5. Exécuteur `contents: read`, aucun secret personnel. Publication filtrée côté
   cloud avec `issues: write` séparé si nécessaire ; pas de token de publication
   persistant sur Windows. Définir précisément enregistrement et révocation des
   credentials dédiés, sans les créer pendant cette préparation.
6. Pas de listener, tunnel, serveur, commande PowerShell libre ou interpolation
   de texte GitHub dans un shell. Un seul scénario initial. Délais bornés ; aucune
   installation/download par le précontrôle. Conserver seulement les champs de
   sortie admis ; jamais série, IMEI, AndroidID, chemins personnels, logcat global,
   bases, conversation, capture personnelle ou message brut d'erreur d'outil.
7. Revue de sécurité des contrôles précédents et **accord propriétaire pour
   l'installation initiale et ses privilèges exacts**, avant activation.

Références sécurité :
https://docs.github.com/en/actions/reference/security/secure-use
https://docs.github.com/en/actions/how-tos/manage-runners/self-hosted-runners/manage-access

## Réception du transport — reste à exécuter après revue

| Contrôle | Preuve disponible | Preuve encore nécessaire |
| --- | --- | --- |
| GitHub → Windows → GitHub | Issue lue, ADB physique, commentaire347 publié par le chat local | Demande cloud authentifiée déclenchant réellement le scénario borné |
| Doublon | Seconde invocation locale refusée avant ADB | Deux demandes du transport réel, y compris concurrence |
| Rejet | Champs/scénarios/SHAs invalides refusés localement | Identité non admise et autre workflow refusés avant exécution locale |
| Révocation | Recette locale désactivée puis refusée | Arrêt processus, retrait runner/credentials dédiés si créés, tentative réelle refusée |
| Données | Sortie bornée sans série, aucun APK | ACL/USB effectifs sous l'identité dédiée et environnement jetable validé |

Retour minimal : identifiant de demande, SHA de référence, SHA réellement
compilé/exécuté si applicable, niveau réel (précontrôle/JVM/ART/physique), appareil
non identifiant, scénario, verdict et raison bornée. Le code de retour Gradle ou
ADB seul ne prouve pas une instrumentation ; conserver les résultats JUnit réels.

Après réception du transport seulement : D10 → C10 → fuméeD40 → cinq ambitions
après assemblage, avec les tests existants et la liste de scénarios revue par Work.
Le précontrôle ne les autorise pas. C10 physique exige déjà un profil secondaire
explicitement jetable, package Debug, marqueur privé `fixture-only`, opt-in OSM et
`nativeMapDisposablePhysicalProfile=true`, avec refus user0. Ne pas créer de
marqueur dans une installation personnelle. Pas de clé/fournisseur payant, Santé,
GPS ou nouvelle permission implicites. Aucun de ces essais n'est rejoué ici.

## Désactivation / retour arrière

Avant installation : laisser le template hors workflows et son job à `false`.
Après éventuelle activation approuvée : désactiver les nouvelles demandes, arrêter
les processus contrôlés, retirer l'enregistrement runner et révoquer ses credentials
et son identité ADB dédiée si créés, préserver les reçus et les réclamations.
Ne pas toucher aux clés personnelles ni désinstaller/réinitialiser l'application.
La révocation complète ne sera revendiquée qu'après une tentative réelle refusée.
