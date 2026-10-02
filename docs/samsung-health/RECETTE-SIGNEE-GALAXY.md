# APK Samsung signé : build privé et recette Galaxy

## Reprise autorisée par interface GitHub — 3 octobre 2026

Le propriétaire a autorisé le transfert privé temporaire et le déclenchement web du workflow.
Le run [37072154001](https://github.com/paulhug/programme-sport/actions/runs/37072154001), source
`3e8c6d97a656cf76ea6606a000b33958cf5adb1c`, s'est arrêté en 11 secondes : le téléchargement de la
pièce jointe privée GitHub retourne **HTTP 404 avec le GITHUB_TOKEN**. Les étapes de compilation,
matérialisation de clé et signature ont été sautées. Cette voie n'est donc pas utilisable ici.
L'envoi de la pièce jointe n'a publié aucun ticket/commentaire ; aucun accès anonyme n'est permis.

Le SDK officiel a ensuite été transféré comme **objet Git blob privé non référencé**, via l'API
GitHub dédiée. Aucun arbre, commit, branche ou tag ne référence cet objet. Il n'est pas un fichier
versionné et n'est pas ajouté à l'historique source. Le nom « hors Git » des premières notes
désignait l'absence de fichier versionné : ce transit utilise bien maintenant le stockage d'objets
GitHub. L'API ne fournit pas de suppression individuelle vérifiable ; sa rétention côté GitHub
ne doit pas être présentée comme un effacement garanti après le job.

Le seul secret ajouté/modifié est `SAMSUNG_HEALTH_SDK_AAR_URL`, un pointeur privé sans identifiant
de connexion. L'API blob accepte le jeton éphémère du runner avec `contents: read`, contrairement
à la pièce jointe web. Le code envoie ce jeton exclusivement à l'endpoint de blobs de
`paulhug/programme-sport`, demande les octets bruts, interdit toute redirection, puis vérifie
taille et SHA-256. Les secrets Preview et `RELEASE_TOKEN` sont intacts ; aucun nouveau jeton
personnel, certificat ou droit élargi n'est demandé. 11 tests Python ciblés passent.

Le constat antérieur et la procédure Galaxy suivent ; le résultat du build utilisant cette voie
sera consigné après exécution. L'ancien blocage « pas de dispatch par connecteur » est levé par
l'interface web autorisée. [API officielle des blobs](https://docs.github.com/en/rest/git/blobs).

---

État du 2 octobre 2026, après demande explicite d’utiliser GitHub Actions et la clé Preview
historique. **Workflow préparé et testé localement ; aucun run Samsung lancé, aucun APK Samsung
signé livré à ce stade.** Aucune lecture physique Samsung n’est revendiquée.

## Sources et chaîne de signature

- Branche exclusive : `chatgpt/samsung-health-android-043`.
- HEAD initial vérifié : `b0905c1b2a4d5c62137f4260106a9dbcee618f48`.
- Préparation CI : `ce10fa324986eefe56b8fd92ce9c99541a98a2f6` ; documentation dans le commit suivant.
- Workflow existant réutilisé : `.github/workflows/build-preview.yml`.
- Les quatre secrets Preview historiques et les commandes de signature sont conservés.
- Certificat SHA-256 exigé :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Package `com.programmesport.adaptive.preview`, version **0.43.0 / code 53**, inchangés.
- Le workflow de cette branche exige la branche Samsung et un checkout égal au SHA du run.
  Il refuse `publish_release=true`, a seulement `contents: read`, ne contient plus d’opération
  Release/tag ni de référence au `RELEASE_TOKEN`. Les workflows de main et de Claude sont inchangés.
- Livraison uniquement par l’artefact privé `programme-sport-samsung-recette` (14 jours).

## Blocage mesuré et action extérieure

Le SDK officiel fourni est disponible localement. Le workflow historique ne l’acheminait pas
au runner : il aurait construit le source set « SDK absent ». Le nouveau workflow exige le
véritable AAR **avant** Gradle et la matérialisation de la clé de signature.

Les outils GitHub disponibles ici savent lire les runs et modifier la branche, mais n’exposent
ni `workflow_dispatch`, ni gestion des secrets, ni téléversement d’un fichier binaire privé vers
Actions. Aucun jeton CLI GitHub n’est présent dans cet environnement. L’existence ou le contenu
des secrets Actions n’a donc pas été lu ; aucune clé manquante ou défectueuse n’est alléguée.
Le dernier build historique observé, `37042780244`, avait réussi. Il ne contient pas ce chantier.

Le chemin préparé accepte **un lien HTTPS privé temporaire direct vers l’AAR**, conservé dans le
secret Actions `SAMSUNG_HEALTH_SDK_AAR_URL`. Ce n’est pas un nouveau secret de signature.
Si un approvisionnement privé équivalent existe déjà, le réutiliser plutôt que multiplier les
copies. Aucun SDK ou lien d’accès n’est à placer dans Git, un input de workflow ou les logs.

1. Extraire `1.1.0/libs/samsung-health-data-api-1.1.0.aar` du ZIP officiel déjà fourni.
   Taille **501 608 octets** ; SHA-256
   `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.
2. Rendre ce fichier accessible par un lien HTTPS privé direct à durée limitée sur un stockage
   sous le contrôle du propriétaire, puis renseigner ce lien dans
   [Settings → Secrets and variables → Actions](https://github.com/paulhug/programme-sport/settings/secrets/actions)
   sous `SAMSUNG_HEALTH_SDK_AAR_URL`. Prévoir sa validité pendant l’attente et le téléchargement
   initial du job. Une page de connexion, une page de partage, le ZIP et les redirections sont refusés.
   Ne modifier aucun secret `SPORT_PREVIEW_*`. Ne pas publier le fichier sur un miroir public.
3. Ouvrir [le workflow existant](https://github.com/paulhug/programme-sport/actions/workflows/build-preview.yml)
   puis **Run workflow**. Sélectionner **chatgpt/samsung-health-android-043** dans « Use workflow from »,
   et saisir cette même branche dans `source_ref`. Garder `publish_release` **décoché / false**.
   Le nom affiché dans la liste peut encore être celui de main, « Construire la bêta signée ».
   Choisir main comme branche du workflow utiliserait sa définition historique : ne pas le faire.
4. Attendre un run réussi ; vérifier son SHA source et télécharger l’artefact
   `programme-sport-samsung-recette`. Un run échoué ou sans artefact n’est pas une livraison.
   Aucun remplacement de clé, tag ou Release ne doit être tenté pour contourner un échec.
5. Après livraison et vérification, révoquer le lien temporaire et retirer ce secret SDK s’il
   a été créé uniquement pour cette recette. Conserver les secrets Preview historiques.

Alternative CLI pour le déclenchement, sur une machine déjà authentifiée à GitHub :

```sh
gh workflow run build-preview.yml --repo paulhug/programme-sport \
  --ref chatgpt/samsung-health-android-043 \
  -f source_ref=chatgpt/samsung-health-android-043 -F publish_release=false
```

Le téléchargement du SDK est borné et n’affiche jamais l’URL ni les exceptions HTTP.
La taille et le SHA sont contrôlés par Python puis par Gradle. Le cache Gradle Actions est
désactivé pour éviter d’y stocker des transformations du SDK. Clé et AAR sont nettoyés en fin
de job. Aucune extraction de clé historique hors du runner n’est demandée.

## Contrôles avant installation

L’artefact attendu contient un seul APK : **`Programme-Sport-0.43.0-Samsung-recette.apk`**, plus
`SHA256SUMS.txt`, `source-sha.txt`, `signature.txt`, `apk-security.json` et `samsung-sdk.json`.
Le SHA de l’APK signé sera celui du fichier livré ; ne pas utiliser celui de l’ancien APK non signé.

Le workflow vérifie la signature historique, le package, la version, l’audit APK existant et les
**définitions** des classes `HealthDataStore`, `SdkSamsungReadTransport`, `SamsungReadSession`
dans les DEX. Une simple mention de leur nom ne suffit pas. `galaxyReadVerified` reste `false` :
une compilation/signature ne prouve pas que Samsung Health autorise une lecture sur le téléphone.

## Étapes exactes sur le Galaxy de développement

1. Conserver une sauvegarde chiffrée habituelle du journal Programme Sport. Ne pas désinstaller
   la Preview existante. Les nouvelles archives Samsung sont exclues des sauvegardes générales.
2. Vérifier Android ≥14 et Samsung Health ≥6.30.2. Dans Samsung Health : **⋮ → Paramètres →
   À propos de Samsung Health → toucher rapidement la ligne de version au moins dix fois →
   Developer mode (Samsung Health Data SDK)**. Lire/accepter personnellement la notice, puis activer
   **Developer Mode for Data Read**. Ne pas activer l’écriture. Cette procédure concerne la recette
   du propriétaire-développeur, pas une distribution publique.
3. Extraire le ZIP d’artefact dans **Mes fichiers**, ouvrir uniquement l’APK signé et accepter
   son installation **comme mise à jour** de Programme Sport Preview. Si Android demande une
   autorisation d’installation pour Mes fichiers, l’accorder à cette application pour l’opération.
   Si une incompatibilité de signature ou de package apparaît, arrêter et relever le message ;
   ne pas désinstaller la Preview pour forcer l’installation.
4. Dans Programme Sport : **Plus → Synchronisation → Samsung Health direct**.
   Choisir **Famille**, commencer par une famille réellement présente dans Samsung Health
   (exercices ou fréquence cardiaque), puis une fenêtre récente de 1 à 7 jours.
   **Jusqu’au** est une date exclue : pour inclure aujourd’hui, choisir demain comme fin.
5. Laisser **Inclure la localisation GPS** désactivé pour ce premier test. Appuyer sur
   **Autoriser cette famille**, autoriser sa lecture dans le dialogue Samsung, puis **Lire une page**.
   Une autorisation Health Connect ne remplace pas cette autorisation directe Samsung.
6. Comparer dans Samsung Health les dates, le nombre d’éléments, les unités, la source et les
   séries disponibles. Ouvrir une ligne pour le détail. Une réponse vide peut être réelle et
   ne prouve pas l’absence de prise en charge ; relever séparément refus, erreur et zéro donnée.
7. Choisir **Écarter l’aperçu** une première fois et vérifier qu’aucune archive n’est créée.
   Relire, puis **Confirmer et conserver cette page**. Quitter et relancer Programme Sport,
   ouvrir **Archives confirmées → Relire / reprendre** et vérifier les données conservées.
   Poursuivre avec **Lire la page suivante** si nécessaire. Aucune séance canonique n’est encore
   ajoutée au journal par ce chemin.
8. Tester ensuite une seconde famille, puis une révocation d’autorisation Samsung. Une lecture
   révoquée doit s’arrêter ; les archives déjà confirmées restent disponibles. Tester le GPS
   seulement avec l’opt-in et l’autorisation distincte. La matrice complète de recette reste dans
   [INTEGRATION-043.md](INTEGRATION-043.md).

Pour le retour : version Samsung Health/Android, SHA APK/run, famille, période, compte et message
d’erreur anonymisé suffisent. Ne pas envoyer valeurs de santé, UID, coordonnées ou logcat complet.

## Validation de cette préparation

- 9 tests Python ciblés : transport synthétique, erreur/absence/altération, borne de lecture,
  non-divulgation d’URL, DEX synthétiques avec noms seuls versus classes réellement définies.
- 24 tests existants des contrôles workflow ; contrôles refs/self-trigger sur les 12 workflows.
- YAML et syntaxe bash de tous les pas ; essais locaux des refus release/autre branche/réf vide.
- Taille/SHA contre l’AAR officiel fourni ; nouveau contrôle des classes contre l’APK local réel.
- `git diff --check` : OK. Tests Android antérieurs consignés dans INTEGRATION-043.md.
- **Non exécutés** : téléchargement HTTPS privé réel depuis Actions, build/signature CI Samsung,
  téléchargement d’artefact signé, installation et lecture Galaxy.

Lors d’un futur merge général, revoir explicitement `.github/workflows/build-preview.yml` : sa
variante présente est volontairement réservée à cette recette et ne doit pas remplacer sans
examen le workflow de publication général. Aucun conflit n’a été résolu en écrasant Claude.

Sources officielles consultées le 2 octobre 2026 :
[déclenchement manuel GitHub](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow),
[Developer Mode Data SDK](https://developer.samsung.com/health/data/guide/developer-mode.html),
[processus Samsung](https://developer.samsung.com/health/data/process.html).
