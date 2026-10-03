# Correctif de la régression physique du run 45

> **État courant :** le méga-cycle multi-sources est autorisé par la directive utilisateur du
> 3 octobre. Le gel antérieur est historique, pas une interdiction actuelle. Voir
> [architecture, limites et validation](MEGA-CYCLE-MULTI-SOURCES.md) et
> [recette du nouveau lot](RECETTE-MULTI-SOURCES-GALAXY.md). Run 44 reste la référence
> physique des 17 éléments ; aucune validation générale nouvelle n’est revendiquée.

## Contrat de reprise — 3 octobre 2026

**Run 45 : non validé sur Galaxy / régression observée.** Le retour utilisateur prime sur
les tests précédents. Le chantier épisodes/contextualisation/analyses est suspendu, ainsi
que tout raccordement à l’Assistant, jusqu’au retour positif sur le correctif.
Le run 44 reste la référence physique : lecture réelle, une archive de **17 éléments**,
présentation comparée à Samsung Health. Les fixtures de ce correctif sont synthétiques,
pas une copie des données personnelles du Galaxy.

Branche : `chatgpt/samsung-health-android-043`. Base du correctif :
`84b4a4a1509d73ad72f97a1f251014c5c3c3a9a7`.
Version 0.43.0 / 53 et certificat Preview historique inchangés. Aucun merge, tag ou Release.

## Comparaison précise

- Run 44 : `37099507715`, source `79d3443d0c47487a424490664c143535f7f0ab5c`.
- Run 45 : `37122256935`, source `0ad454efb3b5b23708387dc9cdd95c5b74499479`.
- Diff : 28 fichiers, 2 107 insertions / 43 suppressions, dont le magasin/index SQLCipher,
  l’import global et la nouvelle entrée Samsung. `MainActivity`, `AppModel`, manifeste,
  version et dépendance SQLCipher 4.19.0 ne changent pas entre ces runs.

| Point examiné | Run 44 → 45, défaut et correction |
| --- | --- |
| Ouverture du magasin | Nouveau `HealthDataFiles.onConfigure` utilise `execSQL("PRAGMA secure_delete=ON")`. Cette commande retourne une ligne. Reproduction avec SQLite **natif** : `Queries can be performed using SQLiteDatabase query or rawQuery methods only`. Correction : `query`, lecture et contrôle du résultat 1, fermeture du curseur. |
| Confirmation du mécanisme | L’AAR SQLCipher 4.19.0 employé contient exactement ce message dans sa bibliothèque ARM64 ; son bytecode fait passer `execSQL` par `executeUpdateDelete`. Cela établit le défaut du code. La trace d’exception du Galaxy n’a pas été extraite : ne pas prétendre l’avoir lue. |
| Mise à jour existante | L’échec arrive avant publication de `data`, avant la copie des anciennes archives. Le fichier nouvellement créé peut rester en version 0 ; réouverture non destructive testée. Ni nouvelle clé ni effacement des fichiers pour faire disparaître l’erreur. |
| Archives anciennes | Le format, emplacement et alias de lecture run 44 sont inchangés. Le bridge copie les sources déjà confirmées, ne supprime pas les originaux. Test d’une copie interrompue, reprise après réouverture, identité des 17 records et octets chiffrés originaux inchangés ; marqueur seulement après confirmation. Copies sérialisées pour éviter deux migrations concurrentes lors d’une reprise. |
| Bouton import | Le run 45 exige `data != null` pour ouvrir le formulaire, donc une panne locale bloque aussi le lecteur SDK. Le bouton reste désormais utilisable après l’échec et ouvre le lecteur direct éprouvé. L’erreur locale reste visible avec le code `HEALTH_LOCAL_OPEN`. |
| Erreur de migration | Isolée de l’ouverture et signalée `HEALTH_LEGACY_COPY`. Import nouveau disponible ; archives originales consultables. Pas de réussite silencieuse et pas de suppression/réimport imposée. |
| Ouverture interrompue | Le job d’ouverture était annulé en `onStop`, mais le `LaunchedEffect(Unit)` ne réessayait pas au retour : `data` pouvait rester null. Réessai borné par passage au premier plan, y compris si l’annulation précédente se termine après `onResume`. |
| Fiche d’import | Le run 45 efface `pendingPage` à chaque `onStop`, même pour un import confirmé. Conservation des références de navigation, puis relecture de la page chiffrée après recréation/verrouillage. |
| Ancien lecteur | Famille, période, page, archive et record ouvert n’étaient que des `remember`. Sauvegarde des paramètres/identifiants/index ; aucune donnée brute/GPS en Bundle. Un callback de reprise sans session pouvait aussi prendre le job avant le chargement initial des archives : supprimé, chargement déclenché par la reprise. |
| Épisode et liste | Réglages de période/épisode déjà sauvegardables ; suppression de la remise à zéro systématique de la pagination au chargement. Liste de sources de l’épisode et liste d’archives sauvegardables. Aucun changement du moteur de contextualisation. |
| Activity et verrou | Tests via **MainActivity / ActivityScenario** : `CREATED` puis `RESUMED`, verrouillage/déverrouillage, `recreate`, fermeture et nouveau lancement avec stockage conservé. Le précédent LifecycleRegistry isolé ne couvrait pas la destruction de la composition par le verrou. |

## Vérifications et portée

Avant correction : échec de configuration SQLite natif, perte de fiche d’import après
verrouillage et chargement initial d’archives manqué reproduits. Le nouveau test natif
échoue contre l’instruction du run 45 ; il n’emploie pas le shadow SQLite permissif.

Les tests ajoutés couvrent : migration de 17 sources, échec et reprise de copie, ouverture
et import après migration, repli sans magasin, migration indisponible, arrêt pendant
l’ouverture, fiche/épisode/période après arrière-plan et recréation, relance complète avec
données existantes, état vide. Tests et rendus aux dimensions téléphone ; fixtures nommées
`SYNTHETIC` / `TEST`.

**Limite importante :** le banc JVM utilise le format AES-GCM réel des anciennes archives,
mais un remplacement explicite de la frontière SQLCipher/Android Keystore dans les parcours
UI. Le test de configuration exécute SQLite natif. Cela ne constitue ni une lecture Samsung
réelle ni une recette du nouveau magasin SQLCipher sur Galaxy. Le SDK Samsung officiel
1.1.0 reste celui compilé ; son transport n’a pas été modifié par ce correctif.

Un test de navigation général resté sur l’accès direct du run 44 a aussi été actualisé :
il ouvre maintenant l’entrée normale puis le bouton d’import et vérifie le lecteur réellement
accessible en l’absence de SQLCipher dans le banc JVM. Les 18 tests de ce groupe passent.

Commandes locales : `:app-ui:testDebugUnitTest` filtré sur Samsung, magasin, configuration,
verrou et synchronisation ; `NavigationRoutesTest` complet ; `:app-ui:lintPreview` et
`:app-ui:compilePreviewKotlin`, avec l’AAR officiel. Après la dernière garde d’affichage
(ne pas annoncer « 0 épisodes » quand le magasin est inaccessible), les 20 tests ciblés,
le lint et la compilation sont relancés sur le lot final. Aucun build signé local.

Le workflow de recette conserve branche/source exacte, clé historique, refus des Releases,
audit APK et nettoyage. Seul ajout : le gate de 20 tests ciblés stockage/cycle de vie avant
l’assemblage, dans le même run. Pas de workflow supplémentaire ni déclencheur automatique.

## État de validation

### Premier essai CI du correctif — run 46 sans APK

Run `37126954957`, source `6cad14c1480fa2f2a099c991fafbac64da1cdf7d` :
19 des 20 tests ciblés réussissent ; arrêt **avant assemblage/signature**, aucun artefact APK.
Les annotations et le journal établissent un échec d’assertion du test
`migration17AndImportRemainAvailableAfterActivityRecreation`, ligne 132, **avant** sa recréation.
Ce n’est pas une erreur de quota : compilation et tests ont été exécutés ; le nettoyage
clé/AAR a réussi. Les avertissements de versions d’Actions sont distincts de cet échec.

Le test attendait « 17 épisodes », déjà affiché dans la période initiale, puis vérifiait
le bouton pendant le rafraîchissement IO. `waitForIdle` de Compose n’attend pas ce dispatcher.
Correction **du test seulement** : attendre l’absence de l’état occupé, au maximum 20 secondes,
avant de vérifier le même bouton et les mêmes données. Aucune assertion supprimée, aucun
test désactivé, aucune nouvelle modification du produit. Le build suivant doit repasser
les 20 tests ; il restera le seul APK correctif livré.

| Niveau | État |
| --- | --- |
| Codé | Correctifs ci-dessus ; aucun changement Assistant/contextualisation |
| Testé localement | 105 tests distincts réussis, dont 20 stockage/cycle de vie ; 11 contrôles statiques et 11 tests Python ; rendus 360×640 et 411×891 inspectés |
| Compilé | Debug des tests et Preview avec SDK officiel 1.1.0 : réussis ; lint Preview réussi |
| Testé en CI | Run 47 réussi : 20 tests ciblés stockage/cycle de vie, contrôles statiques, lint et audit APK ; aucun gate complet tous modules revendiqué |
| Construit/signé | Un APK run 47, certificat Preview historique APK v3, source exacte et audit 22/22 revérifiés après téléchargement |
| Testé physiquement sur Galaxy | **Non validé ; régression du run 45 observée**, correctif à recetter |
| Suite autorisée | Un seul APK correctif, puis attente du retour positif utilisateur |

## Livraison corrective unique — run 47

[Run 47 / 37127793434](https://github.com/paulhug/programme-sport/actions/runs/37127793434), du `2026-10-03T13:54:38Z` au `2026-10-03T14:05:51Z`.
Source compilée : `0cfaa633be7e1da91e57dcbe53bc7e93b52e7166`. Le commit de passation suivant ne modifie que la documentation.
Artefact privé `programme-sport-samsung-recette`, ID `11274724385`, expiration `2026-10-17T14:05:43Z`.
Aucune Release, aucun tag, aucune écriture sur la branche Claude.

| Preuve sur l’APK téléchargé | Résultat |
| --- | --- |
| Fichier | `Programme-Sport-0.43.0-Samsung-correctif-run47.apk` |
| Taille | 93024781 octets |
| SHA-256 APK | `e114616fd1e328c5f4c0339a3963a067078d5e0c3fc58346d5bc4eec6222ee56` |
| SHA-256 ZIP GitHub | `a9c130ffd71a262093c0121dbcee585f13f38ba34f26855d9beb7e8055d09c49` |
| Certificat Preview historique | `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f` ; APK v3 valide |
| Identité | `com.programmesport.adaptive.preview`, 0.43.0 / 53, minSdk 34 / targetSdk 37 |
| Sources et SDK | SHA source interne concordante ; classes du correctif et du SDK Samsung réel présentes |
| Audit | 22/22, exécuté sur le fichier téléchargé |
| CI ciblée | 20 tests réussis avant assemblage, dans le même run ; compilation/lint/audit réussis |
| Galaxy | **Non validé pour ce correctif** ; run 45 physiquement régressif |

Nettoyage : clé et AAR temporaires effacés par le runner ; le seul pointeur
`SAMSUNG_HEALTH_SDK_AAR_URL` a été neutralisé à `DISABLED_AFTER_SDK_FETCH_RUN_37127793434`.
GitHub a confirmé « Secret updated ». Aucun secret Preview changé ; le blob SDK privé
préexistant n’est pas supprimé par cette neutralisation.

## Recette du correctif

1. Mettre à jour l’installation existante **sans désinstaller ni effacer les données**.
2. Plus → Synchronisation → Samsung Health direct. L’ouverture doit finir sans le message
   générique bloquant ; **Importer / choisir la période** doit être actif.
3. Consulter les sources de l’import de 17 éléments et une fiche. Vérifier aussi **Mode recette /
   diagnostic → Archives confirmées → Voir les 17 éléments** : l’archive originale reste lisible.
4. Depuis une fiche, passer dans Samsung Health, puis revenir par les applications récentes.
   Même fiche attendue ; si le verrou est activé, déverrouiller puis vérifier la fiche.
5. Choisir une période, ouvrir un épisode/une source, répéter l’aller-retour. Vérifier la période.
6. Sur une petite période, autoriser la sélection puis lancer une nouvelle lecture et confirmer.
   Laisser la synchronisation automatique décochée pour cette recette ciblée.
7. Fermer complètement et relancer Programme Sport : données précédentes présentes, lecteur
   accessible. Un lancement neuf sans tâche Android restaurable n’est pas promis sur la même
   fiche ; les données doivent rester disponibles.
8. Si un code local apparaît, le communiquer avec l’étape (sans JSON personnel). Aucun effacement
   n’est requis pour le diagnostic. Le lecteur direct doit rester accessible en cas de panne du magasin.

**Ne pas reprendre le chantier élargi avant le retour positif de l’utilisateur.**
