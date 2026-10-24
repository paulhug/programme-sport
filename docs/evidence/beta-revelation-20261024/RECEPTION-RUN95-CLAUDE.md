# Réception du relais Claude CW-RUN95-001

Autorisation propriétaire explicite reçue dans la conversation et [relais Claude](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6386805766). Base Codex vérifiée : c4b3a6b5639f2ac11d2b038cf994bf8574cf071d. HEAD Claude lu : c35973ee6e69f2d731b5ef6579524b9a42146b0f, corrections fonctionnelles 632b3cb14460965d535e3d0dac7854839d3a5872.

## Code reçu exactement

Intégration c0ddb44eb5e171dcd9edf5aad253e2bc87eccd58 : la comparaison depuis c4b3a6b5 contient exactement cinq fichiers, avec leurs blobs et SHA256 publiés dans le relais. Aucun historique Claude fusionné, aucune autre modification Kotlin.

- NativeMap.kt : sélection hors ligne calculée depuis l'état régional déjà observé, cohérente avec le rendu.
- Screens.kt : bilan de natation du Studio calculé depuis le Snapshot déjà transmis à l'écran.
- AssistantRuntimeEvidenceTest.kt : reçu synthétique au format sha256-v2, sans annoncer une inférence réelle.
- OutdoorNotificationServiceTest.kt : position livrée à tous les écouteurs GPS comme Android, assertions de résultat conservées ; le dédoublonnage du produit reste exercé.
- HealthPlatformPerformanceTest.kt : jours mesurés obligatoirement visités, autres repères uniquement au début de tranche, au plus 60 visites sur quatre ans ; agrégats exacts et nanosecondes toujours vérifiés.

Le correctif Codex antérieur AssistantFileIdentityRecipeTest (c4b3a6b5) est conservé. Il n'est pas recréé ni affaibli.

## Visa authentique et correspondance de source

Le [visa étendu de Claude](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6386805766), précédé de sa [contre-enquête](https://github.com/paulhug/programme-sport/pull/146#issuecomment-6386765742), couvre explicitement ces cinq fichiers et étend ce2dadaa. Le reçu claude-review.json référence l'intégration exacte c0ddb44, sa base c4b3a6b5 et les cinq blobs/SHA256 ; le reçu précédent est conservé dans prior_review. Le commit de reçu ne change ensuite que documents/workflow.

Le garde de source reste actif. Le reçu de fixture Assistant déjà corrigé est épinglé contre le nouveau SHA revu, dont son blob est désormais 090d18ad ; l'ancien blob ayant échoué reste documenté séparément. Les quatre outils techniques et la liste synthétique gardent leurs empreintes exactes. Aucun fichier de production supplémentaire n'est admis par une exception technique.

## Vérifications et limites

Les cinq SHA Git et SHA256 sont recalculés et correspondent au relais. Contrôles Codex sur les fichiers reçus : imports (656 fichiers), exhaustivité, gate visuel strict et politique de chaîne CI verts. Aucun nouveau test ni banc ajouté.

Claude rapporte localement app-ui complet **1479/1479** et lintPreview **0 erreur**, sans SDK Samsung officiel ni signature ; [preuve Claude conservée](../../contracts/CONTRE-ENQUETE-RUN95.md). Ces résultats ne sont pas réattribués à Codex et ne remplacent pas le run final. Le run95 demeure rouge/partiel, sans APK. Les échecs déterministes masqués par son arrêt anticipé sont traités dans les trois fichiers de tests reçus.

La chaîne build-preview.yml doit valider la source finale exacte avec le SDK officiel 1.1.0 (blob cc5663cca21cae8b2acf1f0558b98d3bb574bbb8, 501608 octets, SHA256 f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654), version 0.48.0/58, package Preview et certificat df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f. Les gardes et vérifications avant signature sont conservés ; aucune Release, clé, secret, permission ou politique de sauvegarde modifiée. Les validations Galaxy/Gemma réels et les autres réserves connues restent distinctes.
