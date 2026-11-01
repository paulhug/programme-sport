# LiteRT-LM 0.19 : arrêt volontaire — réception suspendue à D-20

Base expérimentale #270 : `dacc9b45ba41cf53d92dfd277327782976f33546`.
Code compilé et assemblé : `f05c0b74bcfe9c8930c5b3d59ad43c1592293e29` ; les commits suivants ajoutent uniquement les preuves.
Branche corrective : `codex/litert019-native-stop-20261101`, PR empilée sur #270, sans fusion.
La candidate #263 `881ba7507da077e8fdf06113d9bee74c7f7593b5` reste inchangée.

## Défaut démontré avant correction

Le test IPC réel (Service, Messenger et client ; moteur natif simulé seulement) reproduit l'arrêt après fragment sur le code initial : `LocalInferenceUnavailable: LazyStandaloneCoroutine was cancelled`. Voir [before.xml](before.xml).
`MSG_CANCEL` appelait l'annulation native puis annulait immédiatement la coroutine de requête ; son résultat interrompu ne pouvait plus parvenir normalement au client.
Le bytecode officiel 0.19 distingue le retour d'annulation (code 1, `CancellationException`) des autres erreurs JNI : [extrait](litert019-cancel-callback.txt).

## Delta reçu dans cette proposition

Six fichiers de production : Service, client IPC, moteur natif, LiteRtChat, runtime local et nouveau jeton/collecteur `NativeChatStop`. Trois fichiers de tests, dont une seule nouvelle classe ciblée.
L'arrêt explicite est mémorisé avant l'entrée dans le moteur et ne détruit plus la coroutine IPC. Il restitue le texte réellement accumulé, `stopped=true` et l'identité du modèle ; sans fragment il restitue un résultat vide interrompu, sans inventer une génération réussie.
Les fragments sont fermés à la publication dès l'arrêt et à la terminaison. La conversation interrompue est invalidée pour reconstruction au prochain tour. L'abandon de propriétaire utilise `MSG_ABANDON` et reste une annulation ; timeout, mort du service, erreurs JNI et échec de l'API d'annulation restent des erreurs.
La fin native est attendue sur le propriétaire existant avant fermeture. Si elle ne vient pas, le délai public existant produit un timeout et la quarantaine interdit un second appel ; aucun thread de récupération ou fermeture JNI concurrente n'est ajouté. `NativeTaskWorker` de production et les valeurs des délais restent inchangés.
Aucun changement de dépendances/verrous, modèles, données, cloud D-28/D-29, C2, planning ou Santé.

## Preuves cloud

`compileDebugKotlin`, `assembleDebug` et tests ciblés avec `--dependency-verification=strict` : **36 tests distincts réussis, aucun échec ni ignoré**. Voir [tests.json](tests.json), XML dans `tests/` et [commandes](COMMANDES.txt).
Sept classes : NativeStopReceptionTest (10), NativeTaskWorkerTest (5), InferencePreparationRaceTest (5), RemoteInferenceBindingTest (6), InferenceIdentityBindingTest (4), LocalAssistantRuntimeTest (4), ModelFileIntegrityTest (2).
La dernière passe recompte uniquement les 15 tests de Stop et du propriétaire après la dernière adaptation ; les autres résultats inchangés sont réutilisés. Les totaux ne cumulent pas les réexécutions.
Couverture : arrêt partiel, arrêt avant entrée, fermeture des fragments, erreurs réelles, abandon, mort du service, demandes successives, préparation en cours et libération différée/quarantaine sur le même propriétaire.
L'APK Debug a été assemblé, pas exécuté ici ni publié : [identité APK et JNI](apk.json), [empreintes des sources](source-sha256.json), [tâches](debug-tasks.txt).

## Réserve native et relais

Les deux succès transmis par Codex Test (21,7 s puis rappel de FALAISE, conversation réutilisée) sont conservés dans [native-prior.json](native-prior.json). L'échec d'arrêt initial y reste explicite.
**Nouvelle interruption, reprise et fermeture/réouverture : non exécutées dans le cloud.** Les tests IPC simulent les callbacks du moteur et ne prouvent aucune génération JNI réelle.
Suivre uniquement le [relais D-20](CODEX-TEST-D20.md). La réception reste conditionnée à l'arrêt et à la reprise réellement démontrés sur GLM_API34. Aucune fusion dans #270, #263 ou main.
