# Extension préparatoire de #349 — transport PRECHECK / #347

**Désactivée, non installée, non qualifiée sur Windows.** Les sept fichiers de
la livraison locale `79e8bb2f3e65aec7f7b6dc2ac6f8b5193750efab` restent inchangés.
Cette extension réutilise `local_preflight.observe`, sans recopier ses appels
ADB/git. Les tests Python utilisent des réponses simulées ; ils ne prouvent
aucune exécution physique ni qualification Android.

Le résultat physique antérieur transmis par le propriétaire décrit un S21+
SM-G996B Android 15/API 35, un seul utilisateur (user0), Debug v58 déjà installé
sans marqueur jetable. Zéro test applicatif exécuté. Ce téléphone ne permet
**aucune installation/remplacement** dans ce lot. Ne créer ni profil ni marqueur.
D10/C10 restent indisponibles ; l'AVD jetable éventuel relève d'un autre mandat.

## Transport fermé, pas un runner

Les deux nouveaux `.yml.disabled` restent hors `.github/workflows`, contiennent
un garde littéral `false` et n'ont aucun job self-hosted. Les workflows actifs
existants ne sont pas modifiés. Le workflow inactif initial de #349 n'est pas une
recette d'activation et ne doit pas être copié comme runner personnel.

Une approbation originale et non éditée du propriétaire `paulhug`/330796707 sur
l'issue **347** a exactement cette forme (les valeurs ci-dessous sont fictives) :

```
/d20 approve precheck aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa pr=349
```

Son ID, son empreinte de corps, le SHA40, le scénario et la PR doivent aussi être
épinglés dans la politique locale protégée. Ce prototype assume donc une mise
à jour explicite de l'allowlist pour chaque nouveau SHA approuvé ; il ne réalise
pas encore l'autorisation autonome de tous les futurs SHAs. L'exécution demande
ensuite un commentaire distinct `/d20 run <ID-approbation>` du même propriétaire.
Aucun commentaire de PR, ref libre, shell, tâche Gradle, chemin ou serial n'est
accepté. Le producteur hébergé crée seulement `request.json`. La politique hébergée vient
exclusivement de la variable Actions `D20_APPROVED_POLICY_JSON`, bornée à 8192
octets, passée par `step.env` puis décodée comme données ; aucune interpolation
dans `run`. Son `controllerSha` doit égaler `github.workflow_sha`. Cette variable
est renseignée par le propriétaire **après** le commit de contrôle final : pas
d'auto-référence dans ce commit. La copie locale et son empreinte restent
indépendamment épinglées. Un changement de variable seul ne peut autoriser le PC.
Aucune variable Actions n'a été créée ici.

Le client Windows s'invoque **une fois manuellement** :

```
pwsh -NoProfile -File C:\D20-control\Receive-D20Request.ps1 -ConfigPath C:\D20-control\local-config.json -RunId 123
```

Cette ligne est une recette non exécutée. Le script vérifie les empreintes des
contrôles installés ; Python isolé charge seulement ce dossier, jamais le cwd.
Le worker relit les métadonnées API du run (workflow ID/path, SHA de contrôle,
main, event issue_comment, propriétaire et titre lié à l'ID du commentaire),
l'artefact lié au même run, puis les deux commentaires originaux. Le SHA testé
reste une donnée : aucun checkout, wrapper Gradle ou code de ce SHA n'est lancé.
Il utilise le précontrôle local existant, épinglé hors checkout. Les claims
exclusifs PR+SHA+scénario empêchent la réexécution, y compris après crash ; aucun
retry automatique n'efface un claim. Les erreurs ne deviennent jamais vertes.

Le retrait/édition de l'approbation ou du commentaire d'exécution, le retrait de
`ENABLED`, ou un changement de politique bloque avant chaque commande native et
avant publication. Une commande read-only déjà commencée peut terminer ; cette
vérification n'est pas une révocation atomique distante. Un claim reste conservé.

Le JSON contient seulement identité SHA/scénario/run/PR, alias fixe
`s21-precheck`, API, checks booléens, exit/status et code d'erreur fermé. Aucun
serial, chemin, stdout, logcat, URL privée ou exception brute n'est publié.
`source_code_executed=false`, `apk_installed=false` et
`application_tests_executed=0` sont obligatoires. Le receveur hébergé vérifie de
nouveau les autorités puis génère JUnit lui-même. Le résultat décrit un rapport
worker/propriétaire authentifié, pas une preuve cryptographique du matériel.
Un job hébergé séparé peut commenter la PR, après dépôt des artefacts privés,
avec déduplication. Aucun résultat n'alimente le journal sportif.

## Initialisation unique propriétaire — encore nécessaire après revue

Une installation revue sous compte Windows non administrateur doit réunir en
une seule initialisation : contrôles et politiques protégés par ACL hors clone
et HOME personnel, chemins existants Python/SDK/ADB/git/Studio/Gradle D20,
empreintes exactes des fichiers, workflow ID/SHA de contrôle approuvé, approbation
précise/allowlist, état local et alias fixe. Aucun chemin exemple n'est valide.
Ne pas créer de clé, copier adbkey, exporter un token ou installer un runner.
Les commandes gh imposent github.com et le dossier d'auth dédié revu ; les tokens
hérités et GH_HOST sont ignorés. Les droits globaux P4/Android ne sont pas affectés.

**Blocages d'activation persistants :**

- Le serveur ADB doit être explicitement préexistant sur une socket localhost
  approuvée. Le test TCP ne prouve pas sa propriété ni n'élimine une course avec
  son arrêt et un éventuel auto-start interne d'ADB. Aucun serveur personnel
  implicite ne peut être considéré autorisé. Une garantie locale vérifiée est
  requise avant toute activation.
- `allowResultComment=false` reste obligatoire : le retour par `gh` avec un
  credential Windows persistant capable de publier ne satisfait pas, à lui seul,
  la frontière §5 du README initial. Auth locale dédiée et canal de retour
  éphémère/approuvé restent à valider ; aucun nouveau secret n'est créé ici.
- Les ACL et la séparation effective du compte ne peuvent pas être vérifiées
  depuis cette session. Le même principal capable de changer contrôles et pins
  n'est pas contenu par des hashes. Aucun sandbox Gradle n'est revendiqué.
- Les contrôles publiés devront être revus et épinglés sur main avant toute
  installation des modèles ; une branche arbitraire ou un artefact homonyme est
  refusé. Le dépôt privé est obligatoire pour ce transport.

Révocation locale immédiate : retirer `ENABLED`, remettre `disabled=true` et/ou
retirer l'entrée d'approbation. Révocation GitHub : supprimer l'approbation ou
l'exécution ; ne pas modifier un commentaire pour le réutiliser. Garder les
claims/receipts minimisés pour l'audit. Aucun polling, service, tâche Windows,
surveillance PR, activation workflow ou accès PC n'est installé par cette PR.

## Complément borné — admission locale et serveur ADB existant

Le worker vérifie maintenant, en lecture seule via les API Windows, le SID d'un
exécuteur explicitement distinct du propriétaire des contrôles, son absence de
droits administrateur (y compris un jeton UAC filtré), les ACL des contrôles,
politiques, outils et ancêtres, et l'absence de reparse points. Une ACL inconnue,
modifiable par l'exécuteur ou un groupe non approuvé, ou une sonde inaccessible
refuse l'exécution. Les contrôles restent hors du clone candidat.

Le serveur ADB doit déjà exister : PID, SID propriétaire explicitement épinglé,
instant de création, chemin SDK exact et SHA-256 de l'image sont épinglés, puis
relus avant chaque transaction. Le PID de la connexion loopback établie est
également vérifié. Le client fermé utilise directement le protocole smart socket
pour `devices`, `get-state` et les quatre `getprop` déjà utilisés ; **il ne lance
jamais adb.exe**. Absence, remplacement ou arrêt du serveur entraîne un refus,
sans démarrage implicite. Aucune commande Android libre, installation ou lecture
du journal n'est admise. Les sept fichiers du précontrôle original sont intacts.

La configuration désactivée reste désactivée. Une installation locale revue
devra épingler `localSecuritySha256` et le bloc `localSecurity` : `executorSid`,
`controllerOwnerSid`, `adbServerOwnerSid`, `adbServerPid`, `adbServerStartedFiletime`,
`adbServerImageSha256`. Aucune valeur ne s'apprend automatiquement du PC. Le
fichier de configuration réellement lu est lui-même contrôlé ; les chemins et
empreintes doivent provenir de cette initialisation locale, jamais d'une PR.

**Preuve cloud : 21 nouveaux cas unitaires hors ligne verts, capteurs et sockets simulés.**
Le nouveau raccord de test a aussi reproduit puis corrigé un défaut réel du
worker : la restauration d'environnement écrasait la clé du claim et provoquait
`AUTHORITY_CHANGED` après l'observation. Les 23 cas des classes worker/contrat
directement modifiées sont aussi rejoués verts ; les autres preuves précédentes
sont conservées, sans les recompter. Sorties, XML dérivés et empreintes :
`evidence/transport-precheck/local-security*` et `local-worker-contract23*`.

**Toujours non activable sans preuve locale :** ACL et API Windows réellement
exécutées, séparation effective des comptes, serveur existant conforme et
initialisation des pins. Le canal de retour authentifié reste ouvert à résoudre ;
`allowResultComment=false` est maintenant exigé par le code. Aucun workflow,
runner, credential, service ou automatisme PC n'est activé par ce complément.

Correction de réutilisation : `adbServerOwnerSid` est obligatoire et doit être
exactement l'un des deux comptes déjà approuvés (`controllerOwnerSid` ou
`executorSid`). Le serveur existant du compte A peut donc être conservé pendant
le précontrôle du compte non-admin B ; un même PID dont le SID réel diffère du
pin est refusé. Aucun compte tiers ni découverte automatique. Deux contre-épreuves
initialement rouges, puis 46 cas ciblés verts (23 sécurité, 11 worker, 12 contrat) ;
sortie, XML dérivé et empreintes : `evidence/transport-precheck/local-ownerpin*`.
Les mesures Windows, l'initialisation locale et le retour authentifié restent
non qualifiés ; aucune configuration désactivée ou commande ADB n'est élargie.
