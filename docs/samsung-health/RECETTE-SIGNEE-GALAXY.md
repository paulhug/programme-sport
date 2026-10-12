# APK Samsung signé : build privé et recette Galaxy

## Priorité actuelle — remplacer le run 45 régressif

**Le run 45 est non validé sur Galaxy / régression observée** : ouverture indisponible,
import désactivé et navigation perdue. Le run 44 reste la référence physique pour les
17 éléments. Les indications antérieures « prêt pour recette » ci-dessous sont historiques.
**Ne plus installer le run 45 et ne pas poursuivre épisodes/contextualisation/analyses.**

Branche `chatgpt/samsung-health-android-043`, base `84b4a4a1509d73ad72f97a1f251014c5c3c3a9a7`.
Correction de l’ouverture SQLite native, découplage du lecteur direct, restauration par
références chiffrées et tests avec MainActivity. Aucun Assistant, version ou clé changé.
[Diagnostic précis, preuves, limites et recette corrective](REGRESSION-RUN45.md).

**Correctif livré : run 47 / 37127793434 réussi**, source exacte
`0cfaa633be7e1da91e57dcbe53bc7e93b52e7166` ; un seul APK correctif,
`Programme-Sport-0.43.0-Samsung-correctif-run47.apk` (0.43.0 / 53, clé Preview historique inchangée).
Codé ; **105 tests locaux distincts réussis** ; compilé et lint réussi ; **20 tests ciblés
passés en CI** ; APK signé, identité/source/DEX et audit **22/22** revérifiés après téléchargement.
SHA-256 APK : `e114616fd1e328c5f4c0339a3963a067078d5e0c3fc58346d5bc4eec6222ee56`.
Clé/AAR temporaires nettoyés par le runner ; seul pointeur SDK neutralisé, « Secret updated » constaté.
**Physiquement sur Galaxy : correctif non validé ; run 45 régression observée.**
Prochaine action : installer le correctif en mise à jour sans effacer les données et exécuter
la recette liée ci-dessus. **Attendre le retour positif utilisateur avant tout chantier élargi.**

---


## Historique — run 45 retiré de la recette après régression

**Historique : APK du run 45 retiré de la recette après régression physique.** L’utilisateur a validé les
17 éléments du run 44 contre Samsung Health. Ce lot ajoute le stockage indexé chiffré,
l’import de toutes les pages avec une confirmation globale, pause/reprise, révisions,
épisodes sommeil/activité et courbes contextualisées. Les records bruts restent séparés et auditables.

[Run 45 / 37122256935](https://github.com/paulhug/programme-sport/actions/runs/37122256935) **réussi**, démarré `2026-10-03T12:15:04Z`,
terminé `2026-10-03T12:25:47Z`. Source exacte : **`0ad454efb3b5b23708387dc9cdd95c5b74499479`** ;
branche `chatgpt/samsung-health-android-043`. Un build pour ce lot, aucune Release ni tag.
Artefact privé `programme-sport-samsung-recette`, ID **11273607415**, expiration **2026-10-17T12:25:40Z**.

| Vérification du téléchargement | Résultat |
| --- | --- |
| APK | `Programme-Sport-0.43.0-Samsung-recette-episodes.apk` |
| Taille | 93008397 octets |
| SHA-256 APK | `5f3599043235a27c6059f340f8cea74432b15ef0b0ef3e849d4577cc6475e0f2` |
| SHA-256 ZIP | `3574292aa89fe1a84a515ec6bf019f5816fa3233de4d60deb0350791898c4799` |
| Certificat Preview historique | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` ; signature APK v3 vérifiée |
| Identité | `com.programmesport.adaptive.preview`, 0.43.0 / 53, minSdk 34 / targetSdk 37 |
| Code empaqueté | Source SHA interne concordante ; classes épisodes/import/stockage/vues et SDK réel présentes |
| Audit APK | 22/22, relancé sur le fichier téléchargé |
| Tests locaux | 115 ciblés réussis ; deux formats téléphone 411×891 et 360×640 avec police 130 % inspectés |
| Galaxy | Nouveau lot à recetter ; seule la lecture/présentation antérieure des 17 sources est validée |

**Nettoyage vérifié :** clé et SDK temporaires du runner effacés ; pointeur SDK neutralisé à
`DISABLED_AFTER_SDK_FETCH_RUN_37122256935` ; GitHub a affiché **« Secret updated »**.
Les quatre secrets Preview historiques et `RELEASE_TOKEN` restent inchangés. La neutralisation
du pointeur ne supprime pas le blob SDK privé déjà décrit dans les limites historiques.

### Parcours de recette du nouveau lot

1. **Plus → Synchronisation → Samsung Health direct** : les 17 anciennes sources confirmées
   sont migrées localement sans nouvelle lecture Samsung. Choisir leur période puis
   **Afficher cette période locale** si les dates visibles ne les incluent pas.
2. **Vos épisodes → activité → Sources et audit** : comparer le sport, les heures locales
   avec fuseau, durée, mesures et raw JSON. Basculer vers Samsung Health puis revenir :
   fiche et défilement conservés. L’aperçu des applications récentes reste volontairement protégé.
3. **Importer / choisir la période** : courte fenêtre contenant une nuit et une séance.
   Choisir séances/sommeil/FC et SpO₂/température si disponibles ; GPS facultatif.
   Laisser la synchronisation automatique décochée pour cette première vérification.
   **Autoriser la sélection → Lire toute la période**.
4. Vérifier l’avancement automatique des pages. **Mettre en pause**, quitter/rouvrir,
   **Reprendre toutes les pages restantes**. En fin de lecture, consulter bilan et détail,
   puis **Importer et conserver** une fois. Les lectures en attente ne sont pas encore confirmées.
5. Comparer une nuit (stades/durée/score effectivement reçus) et une activité (courbes et
   mesures disponibles). Les calculs locaux sont signalés ; trous et valeurs absentes restent inconnus.
6. Relire la même fenêtre : identifiants/révisions identiques déjà connus ; les véritables
   mises à jour ou conflits restent distincts et auditables. Pas de fusion par simple ressemblance.
7. Facultatif après comparaison : consentir à la synchronisation automatique, puis la
   désactiver. Elle ne tourne qu’à l’ouverture de cet écran, au plus toutes les quinze minutes.

Ne pas utiliser l’effacement global sur l’unique copie utile. Aucun raccordement Assistant,
aucun nouvel upload de données. Bornes et limites : [EPISODES-ET-IMPORT.md](EPISODES-ET-IMPORT.md).

## Historique — run 44 : données lisibles et conversions vérifiables

**Le run 44 demeure la référence physique antérieure ; le correctif à installer est le run 47.** La lecture réelle et l’archive de **17 éléments** du run 43
ont été confirmées par l’utilisateur sur Galaxy. Ce nouveau lot permet de parcourir chacun
de ces éléments, avec sport français, dates locales/fuseau, mesures présentes et détails
des séries. Le JSON complet reste sous **Données techniques brutes** ; **Vérifier · …**
expose la valeur/unité source et la règle de conversion. Les archives existantes ne sont
ni converties ni réécrites. Voir [PRESENTATION-FIABLE.md](PRESENTATION-FIABLE.md).

Le [run n°44 / 37099507715](https://github.com/paulhug/programme-sport/actions/runs/37099507715)
a réussi, du **3 octobre 05:20:24 à 05:35:49 UTC**, source exacte
**`79d3443d0c47487a424490664c143535f7f0ab5c`**, même branche Samsung.
Artefact privé [`programme-sport-samsung-recette`, ID 11265409367](https://github.com/paulhug/programme-sport/actions/runs/37099507715/artifacts/11265409367),
expiration **17 octobre 2026 à 05:35:41 UTC**. Un seul nouveau build, aucune Release ni tag.

| Vérification du fichier téléchargé | Résultat |
| --- | --- |
| APK livré | `Programme-Sport-0.43.0-Samsung-recette-donnees-lisibles.apk` |
| Taille | **92 664 333 octets** |
| SHA-256 APK | `e174b6ddf05fb71d85bfa028993f8c4e659b5c619ba3fa9cfb555975d79a5c38` |
| SHA-256 ZIP Actions | `60c1185cb10df5e953071d5fb301a2a714ae2973334ee9a775b24e3b257ce98b` |
| Signature locale `apksigner` | APK v3 valide, certificat Preview historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Identité inchangée | `com.programmesport.adaptive.preview`, **0.43.0 / 53**, minSdk 34 / targetSdk 37 |
| Code livré | `source-sha.txt` et métadonnée APK concordants ; définitions DEX du SDK réel, de la route, de `TrustedHealthDisplay` et `SamsungRecordViewsKt` présentes |
| Vérifications locales | **73 tests réussis**, 12 contrôles statiques ; rendus natifs 411 × 891 et 360 × 640 à 130 % de police inspectés |
| CI | Contrôles statiques, Lint Preview, assemblage/signature, identité et livraison réussis |
| Audit APK | **22/22**, revérifié sur le téléchargement |
| Galaxy | Lecture précédente confirmée ; **nouvelle présentation à comparer physiquement** |

**Nettoyage :** le pas runner « Effacer la clé et le SDK éphémères » a réussi. Les secrets
Preview historiques n’ont pas changé. La neutralisation du seul pointeur temporaire
`SAMSUNG_HEALTH_SDK_AAR_URL` a déclenché **Confirm access** dans GitHub, puis la session web
a expiré sans confirmation « Secret updated ». Elle est donc **non vérifiée, à terminer**.
Le propriétaire doit ouvrir Settings → Secrets and variables → Actions →
`SAMSUNG_HEALTH_SDK_AAR_URL` → Update et remplacer sa valeur par
`DISABLED_AFTER_SDK_FETCH_RUN_37099507715`, en effectuant personnellement la vérification
d’identité demandée par GitHub. Ne modifier aucun `SPORT_PREVIEW_*` ni `RELEASE_TOKEN`.
Cela n’empêche pas d’installer l’APK déjà signé. La rétention du blob SDK privé reste une
limite distincte, décrite plus bas.

### Comparer les 17 éléments déjà archivés

1. Installer cet APK **comme mise à jour**, sans désinstaller la Preview ni effacer ses données.
2. Ouvrir **Plus → Synchronisation → Samsung Health direct → Archives confirmées →
   Voir les 17 éléments**. Aucun besoin de relire Samsung, de réimporter ou de redonner les
   autorisations pour consulter cette archive locale.
3. Ouvrir chaque ligne, puis utiliser **Donnée suivante / Donnée précédente**. Comparer
   le sport, les heures, durée et mesures présentes avec Samsung Health. Le fuseau est
   celui du téléphone, avec identifiant et offset effectif ; l’instant UTC original reste intact.
4. Pour une durée telle que `PT10M11.64S`, vérifier **10 min 11,64 s**, puis
   **Vérifier · Durée** pour retrouver la source exacte et la règle `health-display-1`.
   Les valeurs absentes sont masquées ; une unité inconnue est signalée non interprétée.
5. Ouvrir les segments/séries disponibles, puis **Données techniques brutes** pour l’audit
   complet. Tous les blocs sont accessibles, sans l’ancienne troncature à 16 000 caractères.
6. Fermer, quitter et revenir à l’archive : les 17 éléments doivent rester présents.
   Signaler un écart par numéro d’élément/champ et description anonymisée, sans envoyer
   l’archive entière, un UID, un trajet GPS ou un logcat personnel.

Le commit documentaire après build ne change aucun octet de cet APK. L’Assistant demeure
inchangé ; aucun envoi des données à un LLM n’est ajouté.

## Historique — run 43 : UI corrigée, puis lecture réelle confirmée sur Galaxy

**Utiliser le nouvel APK du run 43.** Le premier essai Galaxy a révélé le chevauchement
Samsung/Aujourd’hui du run 42 ; il est corrigé, ainsi que le même défaut sur l’import TCX.
Cause, correction, **24 tests locaux réussis** et rendus natifs téléphone :
[UI-RECETTE-GALAXY.md](UI-RECETTE-GALAXY.md).

Le [run n°43 / 37081166597](https://github.com/paulhug/programme-sport/actions/runs/37081166597)
a réussi en **16 min 30 s**, source exacte **`0f808f0b43de1d9d3d7948e68eb6b2d7b669cf95`**,
branche `chatgpt/samsung-health-android-043`. Un seul build déclenché pour ce correctif.
Artefact privé [`programme-sport-samsung-recette`, ID 11258858511](https://github.com/paulhug/programme-sport/actions/runs/37081166597/artifacts/11258858511),
expiration **17 octobre 2026 à 00:30 UTC**. Aucune Release ni tag.

| Vérification du nouvel APK téléchargé | Résultat |
| --- | --- |
| Nom fourni dans la conversation | `Programme-Sport-0.43.0-Samsung-recette-UI-corrigee.apk` |
| Nom dans le ZIP Actions | `Programme-Sport-0.43.0-Samsung-recette.apk` — mêmes octets, seul le nom de livraison distingue le correctif |
| Taille | **92 582 413 octets** |
| SHA-256 APK | `2b923a2558307aebaeeda0ffa18ba3f31f0f5818ae1af7b386ed8271692924e7` |
| SHA-256 ZIP Actions | `a098c90e581c9fe7f73bdd4a28443ed06e48008d17dc97015e097393d758b507` |
| Signature locale `apksigner` | APK v3 valide, certificat Preview historique `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` |
| Identité | `com.programmesport.adaptive.preview`, **0.43.0 / 53**, minSdk 34 / targetSdk 37 inchangés |
| Source | `source-sha.txt` et métadonnée interne de l’APK concordent avec `0f808f0…` |
| Correction réellement empaquetée | définition DEX `SyncPage` présente ; SDK 1.1.0, transport et session réels vérifiés |
| CI | 12 contrôles statiques, 11 tests Python, Lint Preview, assemblage/signature et livraison réussis |
| Audit APK | **22/22**, revérifié sur les octets téléchargés |
| Recette physique à la livraison | Initialement à valider ; **lecture réelle et archive de 17 éléments confirmées ensuite par l’utilisateur** |

Après succès, le pointeur `SAMSUNG_HEALTH_SDK_AAR_URL` a été neutralisé à
`DISABLED_AFTER_SUCCESSFUL_RUN_37081166597` ; GitHub a confirmé « Secret updated ».
Le nettoyage de l’AAR et de la clé sur le runner a réussi. Les quatre secrets Preview
historiques et `RELEASE_TOKEN` n’ont pas été modifiés. Limites de rétention serveur ci-dessous.

Installer **comme mise à jour**, sans désinstaller la Preview. Ouvrir Plus → Synchronisation
→ Samsung Health direct ; vérifier la page opaque, le scroll, les dates avec clavier, puis
les retours. Reprendre ensuite Autoriser cette famille → Lire une page, GPS désactivé au début.
Les étapes détaillées plus bas restent applicables ; ne pas recommencer le Developer Mode
s’il est déjà activé. Le commit documentaire suivant le build ne change pas son code.

## Historique — premier APK du 2 octobre, bloqué à l’ouverture sur Galaxy

**Compilation et signature réussies ; UI invalidée ensuite sur Galaxy.** Le [run n°42 / 37073524561](https://github.com/paulhug/programme-sport/actions/runs/37073524561)
a réussi en **17 min 10 s**, sur `7602b15ef60eb4337967cd7ef5fb71a97765fd7e`, branche
`chatgpt/samsung-health-android-043`. L’artefact privé est
[`programme-sport-samsung-recette`, ID 11255099100](https://github.com/paulhug/programme-sport/actions/runs/37073524561/artifacts/11255099100),
disponible dans Actions jusqu’au **16 octobre 2026 à 22:55 UTC**. Aucune Release créée.
Le commit de passation qui suit ne change pas les sources de cet APK.

| Vérification effective | Résultat |
| --- | --- |
| APK téléchargé | `Programme-Sport-0.43.0-Samsung-recette.apk`, **92 582 413 octets** |
| SHA-256 APK signé | `f8f47f236c1031a0dd882bb66736ca850c20bbe8b11c2a9d2a19f8c692273533` |
| SHA-256 archive Actions | `bf8e32bbafef29312769f755d1fd3d02c67104362b21824716e3403309211469` |
| Certificat Preview historique | empreinte ci-dessous concordante, signature APK v3 valide ; revérifiée par `apksigner` local |
| Identité Android | `com.programmesport.adaptive.preview`, **0.43.0 / 53**, minSdk 34 / targetSdk 37 |
| Source réelle | `source-sha.txt` et `META-INF/version-control-info.textproto` concordent avec `7602b15…` |
| SDK et adaptateur | AAR 1.1.0 taille/SHA vérifiés sur runner ; classes réelles dans les DEX, revérifiées localement |
| Contrôles CI | 12 contrôles statiques, 11 tests Python, Lint Preview et assemblage réussis ; dépendances vérifiées strictement |
| Audit de l’APK livré | **22/22**, dans Actions puis sur le fichier téléchargé |
| Galaxy | **UI bloquante confirmée par photos utilisateur** ; permissions, lecture et AndroidKeyStore physiques non validés |

Le nettoyage de la clé et de l’AAR sur le runner a réussi. Le 2 octobre à la clôture du build,
`SAMSUNG_HEALTH_SDK_AAR_URL` a été **neutralisé** avec la valeur non-URL
`DISABLED_AFTER_SUCCESSFUL_RUN_37073524561` ; GitHub a confirmé « Secret updated ».
Tout nouveau dispatch exige donc un réapprovisionnement explicite et échouerait sinon avant
Gradle/la clé. La neutralisation n’est pas une suppression garantie des copies serveur du SDK.
Les quatre secrets Preview historiques et `RELEASE_TOKEN` sont inchangés.

## Chaîne de signature et périmètre

- Workflow existant réutilisé : `.github/workflows/build-preview.yml`, dispatch manuel uniquement.
- Branche du workflow et commit extrait contrôlés avant compilation ; `publish_release=false` obligatoire.
- Les quatre secrets `SPORT_PREVIEW_*` historiques sont conservés. Aucune nouvelle clé.
- Certificat SHA-256 exigé :
  `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Package `com.programmesport.adaptive.preview`, version **0.43.0 / code 53**, inchangés.
- `contents: read` seulement ; aucune opération Release/tag ni référence à `RELEASE_TOKEN`.
- Livraison uniquement par l’artefact privé `programme-sport-samsung-recette`, rétention 14 jours.
- Main et la branche historique de Claude ne sont pas modifiés.

## Approvisionnement du SDK : résultat mesuré et limites

Le propriétaire a autorisé l’interface GitHub pour ce transfert privé temporaire et le dispatch.
L’AAR fourni officiellement est `1.1.0/libs/samsung-health-data-api-1.1.0.aar` : **501 608 octets**,
SHA-256 `f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.

Le run [n°41 / 37072154001](https://github.com/paulhug/programme-sport/actions/runs/37072154001),
source `3e8c6d97a656cf76ea6606a000b33958cf5adb1c`, s’est arrêté en 11 secondes :
**HTTP 404 de la pièce jointe privée avec GITHUB_TOKEN**, avant Java, Gradle et la clé.
Aucun ticket/commentaire n’a été publié. Ne pas réutiliser cette voie ni relancer cet ancien run.

Le SDK a ensuite été transmis par l’API GitHub comme **blob privé non référencé**
`cc5663cca21cae8b2acf1f0558b98d3bb574bbb8`. Aucun arbre, commit, branche ou tag ne référence
ce blob : le binaire n’est pas dans l’historique source. Ce transit utilise cependant bien le
stockage d’objets GitHub ; les anciennes expressions « toujours hors Git » étaient trop larges.
L’API ne fournit pas de suppression individuelle vérifiable. La rétention serveur de ce blob
et de la pièce jointe ne doit pas être présentée comme un effacement garanti après le job.

Seul `SAMSUNG_HEALTH_SDK_AAR_URL`, pointeur sans identifiant de connexion, a été ajouté/modifié.
Le jeton éphémère du runner est envoyé uniquement à l’endpoint API des blobs de ce dépôt privé,
avec lecture seule et réponse brute. Aucun PAT ni droit élargi. Redirections interdites,
lecture bornée, taille/SHA vérifiés avant toute compilation. Aucun lien ou jeton dans les logs.
Les secrets Preview et `RELEASE_TOKEN` sont intacts. Le nouveau transport a réussi dans le run 42.

Le cache Gradle Actions est désactivé pour ne pas y conserver les transformations du SDK.
La clé et l’AAR sont supprimés du runner par un pas `always()`. Ce nettoyage des fichiers
ne promet pas l’effacement des copies côté GitHub.

## Contrôles du livrable

L’artefact contient un seul APK : **`Programme-Sport-0.43.0-Samsung-recette.apk`**, plus
`SHA256SUMS.txt`, `source-sha.txt`, `signature.txt`, `apk-security.json` et `samsung-sdk.json`.
Ne pas utiliser l’empreinte de l’ancien APK non signé.

Le workflow vérifie la signature historique, package/version, les 22 contrôles de l’audit APK
et les **définitions** de `HealthDataStore`, `SdkSamsungReadTransport`, `SamsungReadSession`
dans les DEX. Une simple mention de leur nom ne suffit pas. `galaxyReadVerified` reste `false`.
Le build ciblé avec Lint ne remplace ni le gate Android complet futur, ni la recette physique.
Les avertissements CI concernent les versions historiques des actions Node/setup-java et
la future image Ubuntu ; ils ne sont pas masqués et n’ont pas empêché le build. Aucune mise
à jour transversale de workflows n’a été mêlée à cette recette.

Tests locaux de la préparation CI : 11 tests Python SDK/DEX (données synthétiques identifiées),
24 tests existants des contrôles workflow, contrôles refs/self-trigger sur les 12 workflows,
syntaxe YAML/bash, refus release/autre branche/réf vide, taille/SHA de l’AAR fourni et inspection
de l’APK local réel. Les tests Android antérieurs sont dans [INTEGRATION-043.md](INTEGRATION-043.md).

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
   Choisir **Famille → Mesures → Séances sportives** (ou **Fréquence cardiaque**),
   pour une famille réellement présente dans Samsung Health, puis une fenêtre récente de 1 à 7 jours.
   **Jusqu’au** est une date exclue : pour inclure aujourd’hui, choisir demain comme fin.
5. Laisser **Inclure la localisation GPS** désactivé pour ce premier test. Appuyer sur
   **Autoriser cette famille**, autoriser sa lecture dans le dialogue Samsung, puis **Lire une page**.
   Une autorisation Health Connect ne remplace pas cette autorisation directe Samsung.
6. Comparer dans Samsung Health les dates, le nombre d’éléments, les unités, la source et les
   séries disponibles. Ouvrir une ligne pour le détail. Une réponse vide peut être réelle et
   ne prouve pas l’absence de prise en charge ; relever séparément refus, erreur et zéro donnée.
7. Choisir **Écarter l’aperçu** une première fois et vérifier qu’aucune archive n’est créée.
   Relire, puis **Confirmer et conserver cette page**. Quitter et relancer Programme Sport,
   ouvrir **Archives confirmées → Voir les N éléments** et vérifier les données conservées.
   Poursuivre avec **Lire la page suivante** si nécessaire. Aucune séance canonique n’est encore
   ajoutée au journal par ce chemin.
8. Tester ensuite une seconde famille, puis une révocation d’autorisation Samsung. Une lecture
   révoquée doit s’arrêter ; les archives déjà confirmées restent disponibles. Tester le GPS
   seulement avec l’opt-in et l’autorisation distincte. La matrice complète de recette reste dans
   [INTEGRATION-043.md](INTEGRATION-043.md).

Pour le retour : version Samsung Health/Android, SHA APK/run, famille, période, compte et message
d’erreur anonymisé suffisent. Ne pas envoyer valeurs de santé, UID, coordonnées ou logcat complet.

## Reprise technique après livraison

Reprendre les résultats Galaxy avant toute extension fonctionnelle. L’archive de cette recette
est bornée et séparée du journal principal ; aucune séance canonique ou analyse Assistant
n’est alimentée automatiquement par ces pages. Les limites sont dans INTEGRATION-043.md.

Ne pas reconstruire le même APK pour le publier ailleurs. Si un nouveau build devient nécessaire,
réapprovisionner explicitement le SDK officiel privé, sélectionner la branche Samsung comme
branche du workflow et son HEAD exact comme `source_ref`, garder `publish_release=false`.
Les blocs historiques « pas de dispatch par connecteur » et « signature extérieure à effectuer »
sont dépassés : le chemin web autorisé fournit désormais ces opérations.

Lors d’un futur merge général, revoir explicitement `.github/workflows/build-preview.yml` : sa
variante est réservée à cette recette et ne doit pas remplacer sans examen la publication générale.
Aucun conflit ne doit être résolu en écrasant le travail de Claude.

Sources officielles consultées le 2 octobre 2026 :
[API GitHub des blobs](https://docs.github.com/en/rest/git/blobs),
[déclenchement manuel GitHub](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow),
[Developer Mode Data SDK](https://developer.samsung.com/health/data/guide/developer-mode.html).
