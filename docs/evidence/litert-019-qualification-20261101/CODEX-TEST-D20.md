# Relais Codex Test — génération Gemma réelle sur LiteRT-LM 0.19

**Statut : non exécuté dans Codex Cloud.** Une compilation, le test JNI sans poids et les tests Robolectric ne qualifient pas une génération. Utiliser uniquement le clone Windows isolé D-20 et l’AVD jetable `GLM_API34` (API 34), jamais une installation personnelle. La PR expérimentale cible #263 ; ne la fusionner qu’après réception d’un résultat natif suffisant.

## 1. Identifier et construire le code exact

Réutiliser les JDK/SDK et le wrapper Gradle du banc Windows déjà fonctionnel. Créer un clone court distinct, par exemple `C:\rt\r019`. Depuis ce clone propre, sélectionner **le HEAD exact de la PR expérimentale**, communiqué dans son compte rendu, puis vérifier :

```powershell
$qualificationSha = '<HEAD exact de la PR expérimentale>'
git fetch origin codex/litert-019-qualification-20261101
git checkout --detach $qualificationSha
git rev-parse HEAD
git status --short
.\gradlew.bat :app-ui:dependencyInsight --configuration debugRuntimeClasspath --dependency litertlm-android --dependency-verification=strict --no-daemon
.\gradlew.bat :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --dependency-verification=strict --no-build-cache --no-daemon --max-workers=2
```

Arrêter si le SHA diffère, si le checkout est sale ou si une dépendance n’est pas vérifiée. La résolution doit sélectionner `litertlm-android:0.19.0`. Ne réécrire aucun lock/checksum sur le banc de qualification. Ne construire ni Preview ni Release. Les APK restent dans le banc, sans distribution ; aucune clé de signature de production n’est utilisée.

## 2. Préparer exclusivement la fixture jetable existante

Choisir explicitement le numéro de série dont `adb -s <serial> emu avd name` donne `GLM_API34` et `getprop ro.build.version.sdk` donne `34`. Conserver API, ABI, RAM disponible, versions d’émulateur/adb et SHA-256 des deux APK réellement installés.

Le wrapper existant refuse une application préexistante sans marqueur de fixture. **Ne pas contourner ce refus, réinitialiser une installation personnelle ni copier un marqueur pour la faire accepter.** Sur l’AVD jetable, initialiser la fixture avec ce seul scénario existant :

```powershell
python tools/native-durability/ui_platform.py --serial <serial-GLM_API34> --disposable-install --output C:\rt\proof019-jni --classes com.programmesport.adaptive.NativePlatformDurabilityTest#embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim
```

Ce cas charge le JNI embarqué, sans ouvrir de poids. Son succès doit rester séparé de celui de Gemma. Ne pas lancer toute la classe et ne pas rejouer les tests MapLibre.

## 3. Installer seulement le Gemma 4 E4B déjà vérifié

Aucun poids n’est inclus dans le dépôt ou l’APK. Réutiliser le fichier E4B disponible sur le banc ; ne pas télécharger un autre modèle pour contourner une erreur. Identité inchangée du catalogue :

- ID : `gemma4-e4b` ; fichier `gemma-4-E4B-it.litertlm` ; **3 659 530 240 octets**.
- SHA-256 : `0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0`.
- Révision source : `2eee7ac325f20eb8c9ac1d0e972f7c84663062da`, dépôt `litert-community/gemma-4-E4B-it-litert-lm`.

Vérifier taille et `Get-FileHash -Algorithm SHA256` sur le fichier disponible. Dans l’application Debug jetable : Paramètres → Assistant / IA → sélectionner E4B → **Importer un fichier .litertlm déjà téléchargé** (fichier rendu accessible au sélecteur Android), puis attendre la vérification complète et « Reçu SHA-256 actuel ». Ne pas fabriquer le reçu ni déposer les poids directement à leur emplacement privé. Réutiliser une installation déjà vérifiée dans cette même fixture si présente.

Activer l’inférence locale et les diagnostics développeur ; laisser l’Assistant en ligne et les deux consentements Santé désactivés, sans aucune clé fournisseur. Choisir le processeur central pour ce premier passage et noter le profil mémoire réel. Ne pas contourner un refus mémoire/thermique ni réduire silencieusement le modèle ; un refus est un blocage à rapporter. Le test ne nécessite aucun import de données personnelles.

## 4. Exécuter une seule continuité réelle

Créer un nouveau fil vide, sans contexte personnel. Pour chaque étape, conserver le texte synthétique, le premier fragment **effectivement affiché**, son délai, le résultat et le diagnostic du tour (« Copier le diagnostic », dans le fil avec diagnostics activés). Le diagnostic existant expose modèle, backend, premier mot, durée, ouverture et conversation reprise/construite. Il ne donne pas les frontières exactes des callbacks JNI : ne pas les inventer à partir d’une capture.

| Étape | Action et observation exigée |
| --- | --- |
| Ouverture / premier tour | Envoyer « Pourquoi le ciel est-il bleu ? Pour cet échange, retiens le mot FALAISE. ». Exiger une réponse réellement générée : diagnostic `LOCAL_MODEL`, ID E4B, backend CPU réellement annoncé, texte non vide et absence de repli déterministe/cloud. Conserver le premier fragment observé, le délai et la durée. |
| Contexte | Même fil, envoyer « Quel est le mot que je t’ai demandé de retenir ? ». Exiger FALAISE dans la réponse, ID/backend cohérents et « Conversation du modèle : reprise ». Une bonne réponse obtenue par reconstruction ne prouve pas la réutilisation native : distinguer ce cas. |
| Interruption | Envoyer « Explique en détail, avec une longue liste, comment se forment les différents types de nuages. ». Dès le premier texte progressif, appuyer sur **Arrêter**, noter l’heure et le délai de fin. Exiger une interruption visible, pas une génération silencieusement achevée avant l’appui, un timeout ou une erreur présentée comme un succès. |
| Reprise | Après la fin de l’arrêt, une seule nouvelle demande : « Quel est le mot que je t’ai demandé de retenir ? ». Exiger FALAISE, une réponse complète, sans fragments tardifs de la liste interrompue, ni requêtes concurrentes. Le diagnostic doit rendre la reconstruction après interruption observable ; conserver toute erreur. |
| Fermeture / réouverture | Avant chargement, après génération et après libération, relever les PID UI / `:inference`, PSS et descripteurs. Depuis adb : `shell am send-trim-memory com.programmesport.adaptive.debug RUNNING_LOW` déclenche le chemin existant `SportApplication → LocalAssistantRuntime.releaseEngine → unbind / InferenceService.onDestroy → close`. Attendre la stabilisation, relever mémoire/erreurs et l’état « modèle non chargé », puis poser une nouvelle question simple. Vérifier une vraie réouverture et une réponse ; libérer à nouveau et comparer les relevés. |

Commandes de relevé ciblées, en remplaçant le PID par celui du processus **de la fixture** : `adb -s <serial> shell pidof com.programmesport.adaptive.debug:inference`, `adb -s <serial> shell dumpsys meminfo <PID>`, et comptage des FD via `run-as com.programmesport.adaptive.debug` si Android l’autorise. Consigner un relevé indisponible, ne pas le remplacer par zéro. Le PID peut rester en cache après fermeture : sa seule présence n’est pas une fuite ; le seul drapeau UI « déchargé » ne prouve pas non plus une libération JNI. Chercher une rétention manifeste des allocations/descripteurs après les deux fermetures, sans seuil de réussite inventé. Un bref relevé mémoire n’exclut pas toute fuite à long terme.

Si l’arrêt a déjà terminé sans intervention, l’étape est **non démontrée**. Si le moteur échoue, conserver le premier défaut exact (classe/cause native, raison du runtime, étape, délai, backend) et arrêter le scénario ; pas de remplacement de modèle, de modification du code pour masquer le résultat ou de campagne générale de compensation.

## 5. Reçu à transmettre

Rapporter le SHA testé, AVD/API/ABI, RAM, APK/poids/runtime identifiés, chaque étape réellement exécutée, premier fragment/délai, backend, réutilisation, arrêt/reprise, fermeture/PSS/FD et première erreur éventuelle. Les seuls textes exportables sont ceux de cette fixture synthétique ; pas de log global ni journal utilisateur. Une capture ou diagnostic de modèle indisponible ne constitue pas un résultat Gemma vert. Conserver séparément le succès éventuel du JNI seul.

**Réception dans #263 : en attente de cette preuve native.** Réseau cloud, GPU Galaxy, S25+ et données/clés personnelles restent hors de ce scénario. Les 97 preuves de la candidate stable et les trois preuves MapLibre acquises restent préservées.
