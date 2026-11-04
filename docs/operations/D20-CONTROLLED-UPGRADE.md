# D20 — mise à jour contrôlée du banc S21+ existant

Cette recette concerne le banc jetable D20 déjà qualifié sur le S21+ SM-G996B,
utilisateur Android 0. Les deux C10 réussis restent acquis au SHA ci-dessous.
Elle prépare la qualification des documents, de la restauration et des parcours
sport intégrés. Elle ne qualifie pas ces nouveaux parcours par sa seule exécution.

La recette de [première installation](D20-ISOLATED-VARIANT.md) reste inchangée :
elle refuse toujours une présence D20 existante. Elle n'est pas une recette de
mise à jour. Les restrictions historiques concernant le Debug personnel restent
applicables. Le pont automatique #349 n'est pas nécessaire et n'est pas activé.

## Départ fermé

| Élément | Valeur attendue |
|---|---|
| App | `com.programmesport.adaptive.d20` |
| Runner | `com.programmesport.adaptive.d20.test` |
| Certificat SHA-256 de tous les APK | `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd` |
| Marqueur privé | `no_backup/native-d20-isolated-fixture-v1` |

Huit départs seulement sont reconnus, par leurs **deux empreintes complètes** :

| Départ | Source app et test | SHA-256 app | SHA-256 test | Provider documentaire test |
|---|---|---|---|---|
| f17 | `f17f51a6dfbcd10558c6a387091f1cc541a9ea7c` | `eacee800fced7197712c27b4375a6997b5c8af4451ad02f1b48cc39f3455cbc8` | `e91244b4c995cd599e7485d1befd991162771bbbb49093b334c1c126f57c3f09` | Absent |
| c55 | `c55d8c08fa3c24552ec1cc6873c8f28cea64dc5d` | `dfef0a3f78715477cba258666c5903199458768c00bd6b5dc161bd193682f0c2` | `755040e467e47c4afed10029667663ca768987d7d5f4099f565cae4651a13d56` | Provider D20 exact décrit ci-dessous, déjà présent |
| source8 | `aa3e0f75e6092e66c8d43332d246cd3c28e5f3c0` | `0873bbe2033446bf06cc9feeb77017032a5a561a10fd5a273c00986fa5ed958c` | `395e6422e22918f6b96de817bde5ec8a12f84326b1041ff3f2ca47925a5b6509` | Provider D20 exact décrit ci-dessous, déjà présent |
| source11 | `3f45889b255f51c0a8bb9a5b5be43a23b8641f45` | `204c1ba6336f1a0bb482a3f184cac07aac5e369994d14c7b813877a7c2774122` | `df19411c56818ce1d557e8b4eccc9e0b3fc398373f3d814820c33c0179d78090` | Provider D20 exact, déjà présent |
| source12 | `7450307f2a78dc783652025de4e8be057cbc01ad` | `ac475427cd39dfa1a2a63b3b1c8e6176b2731e0666747affe6f0231f6b29f0b8` | `387543ea1e3786f0b74c2fc44b42624a3cf21ed1c0474077a5506dd47bf88270` | Provider D20 exact, déjà présent |
| source16 | `9df4092461a2496aa23cfeb12f6dea148ebe00b6` | `50077d1369a2998baf578fa63c35fc170841efd2f816baa6e9ae745c7866611e` | `047e8ab02884a1938d5376019a8c43b5c28a919c4abc06796b7094f43e89e090` | Provider D20 exact, paire historique conservée |
| source7a | `7a434f8f5808093b8e28a5d55e3da5f7b967a6f4` | `6707ebd41bb172bdfd56f595e7753bb3c17483765f10f98fc0388058c8aa373b` | `8b6c9d96f9b965b2f71c019b556a8ab108e5f4c1e39508f64933015e35f2f2e3` | Provider D20 exact, déjà présent selon reçu physique Test Local |
| source360 | `360724beba80846e8218faf033e9fc95668f2eac` | `efb3b7670116e4fc1d2ed76afecbb92a138f03d8ad30ffbd58aa9178a1ca4274` | `9d2a6697ba8f890991640f7f8528d1a87d8aeee4ab25ef6a13170a8c3bc66983` | Provider D20 exact, déjà présent selon reçu physique session5 |
| source834 | `83415aad58f67e2031fcca7975827b9fa2c6917f` | `8f4fda68fc184ec8ee94ab6982e085d75d941ad750e06a081e86a3e67037555c` | `7dbc68caa19eb92ad98d17e591580c45c3f71916d11efba8b30b9e515c5524ed` | Même provider D20 exact selon reçu physique CW080 |
| source980 | `980fd149f591acd345a5bdc1fe7d1f59c6942fea` | `1d77a12059440e2436f022ee9e1ee08b9d845ee83f6d0af13e622c84ce4873f7` | `e917a11bf7e88cbc7c5cf9f7fbf539e617524c33b371154f63af634a8487e29a` | Même provider D20 exact selon reçu6638580731 |
| source02a | `02a9f791cd0153d42258afa4032842a6c8d0e43a` | `f9e207dae6dd49cc1f29b959377554aac644705755d96f3842fcde41281fed1a` | `ac5f33746023f1bb22dce2fe2cc30260c37b85ca81770500abdb5f380f71efd0` | Même provider D20 exact selon reçu6640275158 |
| sourcef220 | `f220864f5f3cea81e64e2f42c48843a61ff28fa2` | `85979957557dc97a8352bb9ce05b3bd1ec589990ed8562fd28299ca1e3852558` | `3256039c33f04bfe0782bbfa298cef50ec8ce2868caa3e9163ec3d0a51b3b628` | Même provider D20 exact selon reçu6643049378 |

Le marqueur doit contenir exactement `d20-fixture-v1:<source de la paire fixée>`,
en UTF-8 sans BOM ni retour ligne. La paire de SHA fixe sa source attendue ; aucun
argument ne remplace cette sélection. Un mélange app/test, une source inconnue ou
un marqueur d'une autre paire sont refusés, même si chaque APK est connu séparément.
Les C10 physiques f17 restent acquis. Les APK c55 et source8 conservés et leur relais ne prouvent
pas que leur paire est installée : le départ réel reste à relire sur le banc local.

Les douze couples d'empreintes et le certificat sont fixés dans le précontrôle,
sans argument permettant de les remplacer. Une déclaration de SHA source ne
remplace jamais la lecture des constantes DEX et du manifeste réels.

### Paire source7a reçue — pas un visa des scénarios rouges

[Reçu Test Local PR285/6624898653](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6624898653), puis [demande de rejeu6627341493](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6627341493) : assemblage Windows, préflight source/signatures/manifestes/Room18 et supplément KeyInfo v2/C14/C18/CW076 reçus PASS ; source16→7a installée sans effacement, UID/permissions/autorités et marqueur conservés. App195355686octets ; AndroidTest4482125octets ; arbre source `6d2b7ada414193098754fc309c03b5c54005debc`.

Ces faits sont **rapportés par le banc**, pas une inspection d'APK ni une opération physique exécutée par Work ici. L'ajout fixe uniquement cette paire complète comme départ connu ; il ne dispense d'aucune lecture réelle des fichiers/installations/UID/marqueur lors de la prochaine mise à niveau. Aucun autre couple connu mélangé, certificat Preview ou override de hash/source n'est accepté.

KeyInfo v2 est acquis sur7a et ne doit pas être rejoué inutilement. Les cinq échecs P4/carte/C14/C18/CW076 restent des échecs à corriger puis rejouer sur la nouvelle source exacte communiquée par Work ; la présence dans KNOWN_BASELINES ne les transforme jamais en PASS. Le banc Windows réassemble uniquement après réception de ces corrections. Aucun clear, reset du téléphone ou nouveau certificat n'est demandé. Les gardes de signature, marqueur, provider documentaire, permissions, manifestes et compatibilité Room restent intégralement inchangées.

### Paire source360 reçue — deux scénarios encore à reprendre

[Reçu physique session5 PR285/6629307563](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6629307563), puis [demande de nouvelle paire6629358846](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6629358846) : source `360724beba80846e8218faf033e9fc95668f2eac`, arbre `710b8cd994373dd5c3996354c7ce32c16bb13d74`, app197237554octets, AndroidTest4510161octets. Le banc rapporte l'assemblage Windows, le préflight/DEX/30PBF/3TTF, le certificat historique commun, Room18 et la mise à niveau7a→360 sans effacement, empreintes installées/UID/permissions/autorités/marqueur conformes. Work n'a pas inspecté ces APK ici.

La paire complète360 est le nouveau départ connu avec le **même** propriétaire documentaire D20. Les sept départs antérieurs restent admis, aucun mélange de leurs empreintes n'est permis. Les contrôles de signature, source compilée, manifeste, Room18, permissions, autorités et marqueur sont inchangés ; le prochain préflight doit toujours lire les vrais fichiers et le banc l'état réellement installé.

La session5 rapporte6JUnit :4PASS,2FAIL,0ignoré. Suivi carte acquis à973ms ; P4 acquis ; collecte C14 et32captures CW076 acquises, sans visa de latence/esthétique automatique. La baseline carte et C18 restent rouges. Le prochain rejeu demandé porte uniquement sur baseline/reader après **vraie mort** et C18 corrigés ; pas de reprise des acquis, notamment KeyInfo v2 source7a. Aucun clear, purge cache, nouvelle clé ou changement de certificat n'est autorisé par cet ajout de baseline.

## 1. Préparer et contrôler les fichiers, sans appareil

Construire le nouveau couple app/test depuis le même SHA de convergence #285
revu, committé et propre, avec la variante D20 existante et sa signature Debug
existante. Ne pas créer, lire, exporter ou copier une clé. Conserver le SDK Samsung
officiel et la vérification stricte des dépendances. La construction D20 refuse
elle-même une source sale ou un SHA imposé par argument.

```text
gradle :app-ui:assembleD20 :app-ui:assembleD20AndroidTest -Pd20Qualification=true -Pd20TestBuildType=d20 --dependency-verification=strict
```

Depuis le dépôt, utiliser Python 3.11+ et les outils officiels du SDK déjà installé :

```text
python tools/native-durability/d20_upgrade.py --old-app <APK-app-de-la-paire-connue> --old-test <APK-test-de-la-meme-paire> --new-app <nouvel-APK-app-D20> --new-test <nouvel-APK-test-D20> --source <SHA40-revu> --sdk <SDK-existant> --java <java-existant>
```

Le contrôle lit les octets ZIP, vérifie la signature V2 et son unique certificat,
désassemble les véritables BuildConfig avec `apkanalyzer`, puis compare le
manifeste complet. Le seul nouveau provider permis est celui du runner D20 :

| Champ | Valeur autorisée |
|---|---|
| Authority | `com.programmesport.adaptive.d20.test.native-test-documents` |
| Classe | `com.programmesport.adaptive.NativeDocumentProvider` |
| Exporté | `true`, avec contrôle compilé de l'appelant D20, signature, source et URI synthétique |
| Métadonnée | `com.programmesport.d20.documents=isolated-documents-v1` |

Le runner f17 n'avait aucun provider ; cette addition précise est attendue en
partant de f17. Les runners c55, source8, source11 et source12 possèdent déjà exactement ce provider : il doit rester
identique, sans addition ni retrait. L'authority documentaire Debug historique est toujours interdite dans
D20.test. Les trois authorities app restent exactement `D20.partage`,
`D20.mlkitinitprovider`, `D20.androidx-startup`, avec `D20` remplacé par le package
app ci-dessus, toutes non exportées. Aucune autre composante, permission ou
surface de manifeste nouvelle n'est admise. Aucun partage d'UID n'est admis.

Le schéma Room 18 est conservé : les définitions DEX réelles de
`LocalDatabase_Impl` et de toutes ses classes imbriquées doivent correspondre
exactement à l'APK ancien cryptographiquement fixé, après exclusion des seules
lignes de débogage/commentaires. Toute différence SQL, constante, instruction ou
classe bloque la procédure et demande une qualification de migration distincte.
Un numéro de schéma fourni par argument ou trouvé dans une simple chaîne n'est
pas accepté comme preuve.

Le rapport reste `OFFLINE_ARTIFACT_PREFLIGHT_ONLY`, avec
`live_installed_pair_verified=false` et `installation_performed=false`.
Un succès n'autorise pas à sauter les contrôles installés suivants.
Le rapport précise `old_source`, les deux empreintes anciennes et
`old_marker_expected`, uniquement depuis les APK locaux reconnus. Il ne valide
aucun UID numérique installé ni les octets du marqueur privé : ces contrôles live
restent obligatoires, avant écriture, et ne disposent d'aucune valeur de repli.


## 2. Vérifier le départ réel sur le banc local existant

Codex Test Local utilise son accès ADB habituel et un numéro de série
explicitement sélectionné. Avant toute écriture :

1. Relire `get-state`, le modèle réel `SM-G996B` et l'utilisateur courant 0.
   Énumérer tous les utilisateurs et l'état des deux packages sur chacun :
   remplacer un APK modifie son code pour tous les utilisateurs. N'admettre
   que le banc D20 attendu sur user0, sans seconde installation utilisateur.
2. Lire les deux chemins de code installés et calculer les SHA-256 des APK
   réellement installés, au besoin après copie des seuls APK dans le répertoire
   de reçus du banc. Exiger un seul des cinq couples complets fixés ci-dessus, sans mélanger les paires.
   Refuser les splits ou chemins supplémentaires inattendus. Ne jamais lire une
   base, une préférence, une archive ou une clé pour cette preuve de code.
3. Lire PackageManager : UIDs distincts app/test, cible effective de
   l'instrumentation, certificat, manifeste et source de la paire fixée concordants.
   Conserver les deux UIDs, les permissions déclarées/accordées et les données
   de package utiles au reçu, sans exporter de données applicatives.
4. Lire, via le `run-as` du seul package D20, le marqueur privé exact correspondant à la paire de SHA réellement lue.
   Un marqueur absent, mauvais, trop long, terminé par un retour ligne ou associé
   à une autre source bloque. Ne pas l'initialiser ou le réparer ici.
5. Résoudre les authorities avec PackageManager et l'inventaire des providers
   de tous les packages/utilisateurs. Les trois authorities app doivent être
   possédées par D20. Pour f17, l'authority documentaire doit être absente avant
   cette mise à jour. Pour c55, source8, source11 ou source12, elle doit déjà appartenir au seul runner D20.test,
   avec son UID relu, sa signature, sa classe et ses métadonnées exacts. Toute autre
   autorité, propriétaire ou déclaration bloque la procédure.
   Le provider documentaire Debug personnel peut rester installé : il n'est
   jamais une cible ou une solution de repli.

Si un contrôle échoue, conserver le reçu de refus et arrêter cette mise à jour.
Aucune désinstallation, `pm clear`, effacement de cache/données, changement de
profil, re-signature, nouvelle clé, downgrade ou réparation de marqueur.
Les paquets personnels ne sont jamais une cible.

## 3. Mettre à jour le couple vérifié, en préservant ses données

Seulement après réussite complète des étapes 1 et 2, arrêter les processus du
seul banc D20 puis remplacer ses deux APK avec l'option de conservation des
données (`adb -s <série-vérifiée> install -r <APK-vérifié>` pour chaque fichier).
Ne pas utiliser `-d`, `-g`, `-t` ajouté opportunément, ni désinstaller pour
contourner un refus. Aucune invocation instrumentée entre les deux remplacements.

En cas de mise à jour partielle ou de résultat ambigu, arrêter les tests et
conserver l'ancien marqueur. Ne pas tenter automatiquement un retour arrière.
Un état partiel reste explicitement non qualifié.

Après les deux succès, relire les APK effectivement installés et exiger leurs
SHA-256 nouveaux exacts, le certificat fixé, les constantes app/test et la
métadonnée source au SHA nouveau revu. Vérifier à nouveau cible instrumentation,
providers et propriétaires, UIDs app/test **inchangés**, permissions accordées
non augmentées et absence de nouveau partage d'UID. Le marqueur doit encore
contenir la valeur ancienne exacte. Aucun test applicatif ne précède ces preuves.

Alors seulement, dans le répertoire privé `no_backup` du seul package D20,
préparer un fichier temporaire contenant exactement `d20-fixture-v1:<SHA40-nouveau>`
en UTF-8 sans BOM ni retour ligne ; relire ses octets puis remplacer le marqueur
par renommage atomique dans le même répertoire. Relire et comparer la valeur
finale exacte. Ne jamais créer le marqueur Debug `native-durability-disposable`
dans D20 ou dans une application personnelle. Ce changement de marqueur
n'effectue aucun reset de la base et ne donne aucune permission.

## 4. Qualifier les parcours explicitement admis

Le lancement ciblé utilise le runner D20, `nativePlatformFixture=true`,
`nativeD20IsolatedFixture=true`, et `nativeSourceSha=<SHA40-nouveau-vérifié>`.
Les sauvegardes et smoke exigent **en plus** `nativeD20DataFixture=true`,
désactivé par défaut : ces scénarios réinitialisent la fixture D20 synthétique
après admission complète. Ne pas lancer la classe entière ou inventer un suffixe
de méthode. Les gardes sont vérifiées à chaque invocation, avant le premier reset.

| Classe | Méthode exacte | Contrôle spécifique |
|---|---|---|
| `NativeFunctionalConvergenceTest` | `contentResolverTcxPreviewSurvivesActivityRecreationAndFailedReplacementWithoutImplicitImport` | Identité réelle du provider documentaire D20, UID/signature/métadonnée ; aucun repli Debug |
| `NativePlatformDurabilityTest` | `aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts` | Opt-in données ; sauvegarde/restauration réelle, provenance et seconde restauration sans doublon |
| `NativeFunctionalConvergenceTest` | `sessionNavigationNotificationActivityRecreationAndActualFinish` | Opt-in données ; vraie navigation, notification, recréation Activity, fin de séance |
| `NativeFunctionalConvergenceTest` | `weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity` | Opt-in données ; adoption et départ guidé sans activité canonique doublonnée |

Les FQN des classes ont le préfixe `com.programmesport.adaptive.`. Le paramètre
instrumentation `class` doit inclure `FQN#méthode`. Conserver la sortie complète,
le nombre de tests effectivement exécutés et leur identité ; zéro test, skip,
timeout ou échec ne constitue pas un PASS. Le marqueur/source et les empreintes
du couple restent attachés à chaque reçu.

Aucune nouvelle permission Santé ou GPS n'est accordée. La notification demande
le consentement existant approprié sur cette fixture ; un refus n'est pas
contourné par une permission globale ou dirigée vers le package personnel.
Les cartes et leur opt-in réseau OSM existant restent indépendants. La grande
sauvegarde, la mort du processus, les cinq ambitions natives et les lectures
Santé ne sont pas déclarées qualifiées par les quatre méthodes ci-dessus.

## Preuves host et absence d'écriture après refus

```text
python -m unittest discover -s tools/native-durability -p test_d20_upgrade.py
```

La matrice Python conserve les refus f17 et les applique aussi aux départs c55, source8, source11 et source12 :
paire mélangée, variante Debug, admission incomplète, autre source manifeste,
partage d'UID, provider manquant/générique/extra exporté restent refusés. Elle ne
simule pas une lecture PackageManager ou du marqueur privé sur l'appareil.

`NativeFixtureAdmissionTest` exerce les véritables statements JUnit `@Before` et
`@After` : un refus entraîne zéro reset initial, zéro corps de test et zéro
cleanup. Une fixture admise conserve son cleanup même après échec du corps.
Les contre-épreuves utilisent des fichiers réels pour les marqueurs manquants,
invalides et le refus Debug physique user0 ; les gardes ne les créent/réparent pas.
Ce sont des preuves host de sécurité d'admission, pas des résultats Android.

### Paire source834 reçue — C18 acquis, carte non acquise

[Reçu physique CW080 PR285/6633950724](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6633950724) : source `83415aad58f67e2031fcca7975827b9fa2c6917f`, arbre `858d53f3eeaa1a760fe49f8e209efafb61326e15`, app197303094octets et AndroidTest4530001octets. Le banc rapporte la vérification stricte, le certificat historique commun, Room18, le même provider documentaire et la mise à niveau360→834 sans effacement ; empreintes installées, UID, permissions, autorités et marqueur conformes. Les huit paires antérieures restent admises ; aucun mélange d’empreintes n’est admis. Work n’a pas inspecté les APK localement.

Deux JUnit terminés : C18 PASS, carte baseline FAIL. C18 rapporte6années/61mois/300signatures,12gestes,430rapports FrameMetrics,0perte, nettoyage complet ; lecture brute10000activités163,4ms et trois répétitions143,6–155,0ms. Ce résultat acquis n’appelle pas de rejeu C18 et ne mesure pas de FPS physique.

La baseline carte reste refusée : première demande PixelCopy1088ms contre1000ms maximum, malgré une fenêtre murale10008ms ; aucune baseline chiffrée admise et reader après mort réelle NON EXÉCUTÉ. Ni le seuil ni l’ancienne baseline ne sont substitués. Les contrôles réels d’admission et de compatibilité restent obligatoires pour la prochaine paire.

### Paire source980 reçue — froid et caméra exacte acquis, réouverture hors cible

Reçu [6638580731](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6638580731) : app197319478octets SHA256 `1d77a12059440e2436f022ee9e1ee08b9d845ee83f6d0af13e622c84ce4873f7`, test4552289octets SHA256 `e917a11bf7e88cbc7c5cf9f7fbf539e617524c33b371154f63af634a8487e29a`. Signature historique, provider documentaire, Room18, UID, permissions, autorités et marqueur admis par le banc Windows ; mise à niveau834→980 sans effacement. Work n’a pas inspecté ces APK. Les neuf anciennes paires restent admises, mélanges interdits.

Froid PASS847ms, référence10s complète et caméra authentifiée exacte. Reader réellement dans un nouveau processus : pose exacte, lecture31ms, MapView327ms, première PixelCopy490ms et fond998ms ; FAIL strict300ms.34HTTP200/0HTTP304 ne prouvent ni succès ni absence de cache à eux seuls. Les critères et seuils restent inchangés ; la prochaine paire doit subir tous les contrôles réels avant téléphone. C18 acquis n’est pas rejoué.

### Paire source02a installée — relecture hors ligne seule à reprendre

[Reçu6640275158](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640275158) et [demande6640301166](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640301166) : source `02a9f791cd0153d42258afa4032842a6c8d0e43a`, arbre `1f96a0b01fc83f35e417c9cc97ca8d3d5a11d8ec`, app197335858octets et test4568169octets. Certificat commun historique `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd`. Le banc rapporte le préflight980→02a, supplément DEX D50, Room18 et installation sans effacement conformes. Les dix anciennes paires restent admises, aucun mélange permis ; signature/source/UID/permissions/provider/autorités/marqueur/données/caches restent contrôlés. Work n’a pas inspecté les APK ici.

Acquis physiques rapportés : froid915ms, réouverture en ligne868ms, chaud89ms PASS. Hors ligne FAIL :0géographie/44témoins/10008ms,0hitcache et0tentativeSDK valide, aucun réseau actif. Pas de FPS déduit ; aucun rejeu des cas acquis demandé.

Prochaine procédure minimale après nouveau SHA/arbre qualifiés et GO root : mise à niveau admise depuis cette paire exacte ; une nouvelle référence indispensable sur ce même SHA/run, puis mort réelle du processus et seulement `reopenAfterActualProcessDeathOfflineWithPixels` en mode avion. Conserver caméra authentifiée, vraie géographie du cache<1s, fenêtre10s, zéro tentative HTTP et règles de fraîcheur. Aucun ancien fichier baseline substitué, aucun nettoyage de données/caches. Les pins de la nouvelle source restent en attente ; cette admission ne vaut ni GO ni succès hors ligne.

### Paire sourcef220 installée — préparation bloquée, cache non qualifié

[Reçu6643049378](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6643049378), [demande6643071957](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6643071957) : source `f220864f5f3cea81e64e2f42c48843a61ff28fa2`, arbre `269be7a83cb3309a49aa027e701030f321323c1b`, app197417782octets et test4580321octets. Certificat historique commun `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd`. Le banc rapporte checkout Windows complet, préflight02a→f220, Room18, DEX D50, glyphes/polices et installation sans effacement conformes ; UID, permissions, autorités et marqueur vérifiés. Work n’a pas inspecté les APK localement. Les onze anciennes paires restent admises, mélanges interdits, gardes données/caches/provider/source/signature inchangées.

Préparation :1JUnit FAIL après66,774s, `CW065_TIMEOUT: native map creation` ; setContent+27ms, MapView trouvée+313ms, `map_async_ready=0`, aucun PixelCopy. Reader avion NON EXÉCUTÉ faute de référence admissible ; aucun verdict cache, PNG, métrique de fenêtre ou sidecar post-writer. Aucun succès physique déduit des tests hôte.

Après nouveau SHA/arbre qualifiés et GO root seulement : admettre la future paire depuis f220 exacte, puis uniquement la référence indispensable et, si elle est admissible, mort du seul paquet D20/mode avion/reader hors ligne du même SHA/run. Conserver caméra authentifiée, géographie réelle<1s, fenêtre10s et zéro tentativeHTTP SDK ; aucun clear, purge, changement de signature ou rejeu des acquis02a en ligne/chaud. Cette admission n’est ni un GO ni la correction du blocage natif.
