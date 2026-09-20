# Diagnostic du runtime IA local — cycle 0.37

> Méthode reprise de `docs/DIAGNOSTIC-RECETTE-0.33.md` : ramener les symptômes à un petit
> nombre de défauts structurels, chacun avec une cause racine **vérifiée dans le code**, avant
> d'écrire quoi que ce soit.

## 1. Ce que la recette 0.36 a réellement établi

Constats rapportés après essai Galaxy de la bêta 0.36.0/code46 :

- Assistant, conversation simple → repli déterministe ;
- « comment ça va ? » → délai dépassé ;
- questions sportives conversationnelles → même comportement ;
- IA locale désactivée → le moteur déterministe fonctionne comme prévu, mais n'est pas
  conversationnel ;
- **le test brut du modèle, qui contourne le moteur sportif et accorde 90 s, échoue aussi** ;
- message observé : *« le processus d'inférence local s'est arrêté / n'a pas répondu, avec
  suspicion mémoire ou système »* ;
- **l'échec intervient parfois avant même les 90 s.**

### Le message observé identifie sa propre origine

La formulation rapportée n'existe qu'à un seul endroit du code :
`RemoteInferenceClient.onServiceDisconnected` / `onBindingDied` →
`failAllPending(ENGINE_PROCESS_LOST, "Le moteur d'inférence local s'est arrêté (mémoire ou
système). Nouvel essai possible.")`.

Ce n'est donc **ni un dépassement de délai du modèle, ni une erreur du modèle** : c'est la mort
du processus `:inference`. Le fait que l'échec survienne *avant* les 90 s le confirme — un
budget de 90 s ne peut pas expirer à 40 s.

### Conséquence : la règle de décision du HANDOFF 0.36 était trop grossière

Le point de reprise A prévoyait deux issues : « COMPLETED avec une réponse cohérente ⇒ problème
de pipeline » et « TIMEOUT ou ERROR même isolé ⇒ le modèle est en cause ». La recette a produit
une **troisième** issue que cette règle n'anticipait pas : le processus meurt avant de conclure,
donc `rawInfer` ne rend jamais ses mesures — l'appelant reçoit une exception IPC à la place.

Le test brut a donc bien tranché quelque chose, mais pas ce qu'on lui demandait : il a montré
que **le modèle n'a jamais eu l'occasion de répondre.** Tant que la cause de la mort du
processus n'est pas connue, accuser Gemma E4B serait une conclusion non étayée.

## 2. Six défauts structurels, cause racine vérifiée dans le code

### Défaut A — le processus qui porte le modèle est lié avec la priorité la plus basse utile

`RemoteInferenceClient.ensureBound` :

```kotlin
context.bindService(Intent(context, InferenceService::class.java), connection, Context.BIND_AUTO_CREATE)
```

`BIND_AUTO_CREATE` seul crée le processus mais ne relève pas son importance au niveau du client.
Le processus `:inference` reste donc classé comme un processus de *service* pendant que
l'activité qui l'utilise est au premier plan. Or ce processus détient la plus grosse empreinte
mémoire de l'appareil (poids mmap'és du modèle). Pour le *low-memory killer* d'Android, qui
choisit sa cible en croisant `oom_score_adj` et l'empreinte réelle, c'est le candidat idéal.

**`BIND_IMPORTANT` existe précisément pour ce cas** : il aligne l'importance du processus lié
sur celle du client. C'est l'hypothèse la mieux étayée pour « moteur interrompu ».

> Statut : hypothèse avec mécanisme, **pas** une cause démontrée. Le défaut D ci-dessous fournit
> l'instrument qui la confirmera ou la réfutera sur appareil.

### Défaut B — le délai d'attente du test brut ne peut pas expirer

`NativeInferenceEngine.rawInfer` :

```kotlin
val outcome = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
    engine.createConversation(convConfig).use { conversation ->
        val text = conversation.sendMessage(prompt).toString()
        ...
    }
}
```

`conversation.sendMessage(...)` est un appel JNI **bloquant**. L'annulation de coroutine est
coopérative : elle ne peut pas interrompre un appel natif en cours. `withTimeoutOrNull` annule
son enfant puis **attend qu'il se termine** (concurrence structurée) — il ne peut donc pas
rendre la main à 90 s si l'appel natif est bloqué.

Trois conséquences enchaînées, toutes vérifiables dans le code :

1. Le budget de 90 s est inopérant côté service. Ce qui expire réellement, c'est le
   `withTimeout(timeoutMs + 15_000L)` **côté client**, qui attend un `Deferred` et est donc,
   lui, annulable.
2. `rawInfer` est enveloppé dans `mutex.withLock { … }`. Le `finally` qui libère le mutex ne peut
   pas s'exécuter tant que l'appel natif n'est pas revenu. **Le mutex reste pris.**
3. Le travail natif s'exécute sur `Dispatchers.Default`, dont le pool est dimensionné au nombre
   de cœurs. Un appel bloqué immobilise définitivement un de ces threads.

**Donc : après un premier échec, toute tentative suivante est condamnée**, quel que soit le
modèle — elle se bloque sur un mutex jamais relâché. C'est exactement la séquence observée en
0.34 (« moteur interrompu » puis « délai dépassé ») et de nouveau en 0.36. Un moteur enlisé qui
continue de consommer CPU et mémoire alimente par ailleurs le défaut A.

### Défaut C — le cache de graphe est désactivé

`NativeInferenceEngine.getOrInitEngine` :

```kotlin
val config = EngineConfig(modelPath = …, backend = Backend.CPU(), maxNumTokens = 1536, cacheDir = ":nocache")
```

Chaque démarrage à froid repaie donc l'intégralité de la préparation du graphe pour un fichier
de 3,66 Go. C'est un candidat de premier plan pour la durée de chargement, et donc pour la
fenêtre pendant laquelle le processus est gros, actif et vulnérable au défaut A.

### Défaut D — aucune autopsie du processus mort

Quand `:inference` meurt, rien ne demande à Android **pourquoi**. L'information existe pourtant :
`ActivityManager.getHistoricalProcessExitReasons()` (API 30 ; `minSdk` du projet : 34) rend,
pour chaque processus de l'application, le motif exact — `REASON_LOW_MEMORY`,
`REASON_CRASH_NATIVE`, `REASON_SIGNALED`, `REASON_EXCESSIVE_RESOURCE_USAGE`, `REASON_ANR` … —
avec le PSS et le RSS **au moment de la mort**, l'importance du processus et une description
fournie par le système.

C'est l'instrument qui sépare les hypothèses que trois cycles n'ont pas su départager :
« tué par le système » et « planté nativement » produisent aujourd'hui le même
`ENGINE_PROCESS_LOST`.

### Défaut E — les journaux natifs sont supprimés

```kotlin
Engine.setNativeMinLogSeverity(LogSeverity.INFINITY)
```

Toute trace native est réduite au silence. Quand le côté natif échoue, il ne reste littéralement
aucune preuve. C'est une raison directe pour laquelle la cause racine n'a pas pu être établie
depuis la 0.33.

### Défaut F — un échec IPC ne produit aucune mesure

`rawInfer` est documenté comme « ne lève jamais » ; c'est vrai **côté service**. Mais si le
processus meurt, c'est `RemoteInferenceClient` qui lève, et l'écran de test n'affiche alors
qu'un message d'erreur — pas un rapport. Le cas le plus intéressant pour le diagnostic est donc
précisément celui qui ne produit aucune donnée.

## 3. Ce que le cycle 0.37 change

| Défaut | Correction |
| --- | --- |
| A | `BIND_IMPORTANT` ajouté à la liaison ; importance du processus relevée au niveau du client. |
| B | L'appel natif quitte `Dispatchers.Default` pour un exécuteur dédié à un seul thread, et le budget est appliqué **autour** du `Deferred`, pas autour de l'appel bloquant. Un dépassement rend immédiatement un verdict `TIMEOUT` et marque le moteur comme inutilisable au lieu de laisser le mutex pris. |
| C | Répertoire de cache réel ; sa présence et sa taille sont mesurées et rapportées. |
| D | `getHistoricalProcessExitReasons` intégré au rapport : motif, description, PSS/RSS à la mort, importance, horodatage. |
| E | Sévérité des journaux natifs configurable ; extrait de journal joint au rapport. |
| F | Une mort du processus produit désormais un rapport complet, pas une exception nue. |

Et, au-dessus des mesures, une fonction pure testée
(`InferenceDiagnosis.classify`, engine-core) qui traduit les faits recueillis en un verdict parmi
les hypothèses explicitement listées par la recette : modèle trop gros, runtime, configuration,
fichier/format, processus tué par Android, consommation mémoire native, bug IPC/cycle de vie,
incompatibilité matérielle/backend, lenteur réelle d'inférence.

Le verdict est calculé à partir des mesures, jamais écrit à la main : ce que la recette lit est
ce qui a été mesuré.
