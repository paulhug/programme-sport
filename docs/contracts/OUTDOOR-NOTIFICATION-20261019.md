# Notification de sortie — CV-OUTDOOR-9

Branche `grok1/outdoor-notification-20261019`, issue de `grok1/recorded-gpx-export-20261019` @ `c3a245261f7af460a54f21d942cd8b146f5482cf`.
Ni #118, ni #121, ni la PR #112 (`086d0ff3a1b985d163b5d8933026fe02c23f0d05`) ne sont réécrites.
Pas de seconde barre : `LiveOutingBar` reste à Claude. Pas de second GPS, pas de journal parallèle, pas de permission nouvelle.

## Texte

`OutingNotification.card` lit des faits déjà en mémoire. La distance vient du compteur de l'enregistrement (`retainedSamples >= 2`, `movingMs > 0`, distance finie et positive). `plannedM` et le titre de la sortie ne sont jamais écrits. Aucune coordonnée.

| État | Titre | Texte | Actions |
|---|---|---|---|
| En cours, mesure connue, fuseau relevé | Sortie en cours | `2,4 km mesurés · départ 07:42` | Pause, Ouvrir |
| En cours, mesure inconnue | Sortie en cours | départ seul si le fuseau a été relevé, sinon rien | Pause, Ouvrir |
| Pause | Sortie en pause | Ouvrez l'application pour reprendre. | Ouvrir |
| Silence > 60 s | Sortie en cours | Signal GPS perdu : la trace aura un trou | Pause, Ouvrir |
| Dernière position en `LOW_ACCURACY`, silence ≤ 60 s | Sortie en cours | Précision insuffisante : ces positions ne sont pas ajoutées à la trace. | Pause, Ouvrir |
| Autorisation retirée | la notification est retirée | message : Autorisation retirée : suivi interrompu. | aucune reprise |
| Service arrêté | la notification est retirée | message : Service interrompu ; reprise volontaire nécessaire. | Reprendre ou Terminer dans l'écran, pas dans la notification |

30 s de silence gardent la ligne mesurée. 60 s pile aussi. Le trou n'est dit qu'après 60 s. Aucun échantillon n'est inventé pour combler le trou. Le retour d'une position suit `ActivityRecorder` : un trou reste une coupure.

Le fuseau est `ZoneId.systemDefault()` au moment de `start()`, gardé dans le processus. `load` l'efface. `OutingMetadata` n'a pas de fuseau : après la mort du processus, l'heure de départ n'est pas affichée. L'export GPX de #121 reste en UTC explicite.

L'écran verrouillé reçoit la même phrase, via `VISIBILITY_PRIVATE` et une version publique identique. Pas de lieu, pas de coordonnée, pas d'identifiant visible.

## Actions

« Terminer » n'est plus dans la notification. La fin reste le dialogue déjà présent dans `OutdoorRecordingPanel`. Pas de second dialogue. « Pause » reste une action du service. « Reprendre » n'est pas une action de notification : le consentement visible existant reste obligatoire. Le service n'est pas relancé au démarrage du téléphone (`START_NOT_STICKY`).

« Ouvrir » envoie `OutingNotification.OPEN_ACTION` et `EXTRA_ID` à `MainActivity`, avec `FLAG_ACTIVITY_SINGLE_TOP` et `FLAG_ACTIVITY_CLEAR_TOP`, sur le modèle de la séance active. Point de réception, sans remplacer `SignatureNavigation` ni `OPEN_SESSION` :

1. `MainActivity.takeOutingIntent` (`onCreate` si pas de restauration, et `onNewIntent`).
2. `SportApp` : `openOutingRequest` / `openOutingId` ouvrent le `RoutePlanner` existant. L'identifiant est `rememberSaveable`.
3. `RoutePlannerScreen(openRecordingId)` rappelle `refresh` puis, s'il le faut, `inspect`. Si le service est attaché, il ne relit pas. Aucun `start` ni `resume`.

Si Android a tué le service, la sortie persistée revient en phase interrompue. L'écran propose Reprendre et Terminer. Le GPS ne repart pas seul.

`OutdoorRecordingRuntime.notice` publie la même `Card` pour la barre de Claude. Ce n'est pas un composant.

## Fréquence

La boucle d'une seconde du service existait déjà. Elle n'est pas doublée. `NotificationManager.notify` n'est appelé que si `shouldPublish` : changement d'état, première distance, ou 30 s depuis la dernière publication. La vibration est un front : une fois par épisode de perte, 40 ms, amplitude 50, usage notification. Elle ne part pas en mode silencieux, en Ne pas déranger, ou sans vibreur. Le canal `outdoor_recording` n'est pas recréé sous un autre identifiant ; un canal déjà installé garde les réglages qu'Android a figés.

`notificationFacts` n'appelle pas `OutingStore`.

## Mesure

JVM, une passe, 20 000 constructions de carte sur le même fait (pas un journal de 20 000 points) :

`NOTIFICATION_COST cards=20000 ms=275.946772`

Ce n'est pas une batterie de Galaxy, ni un coût GPU. La relecture du journal chiffré n'est pas dans ce chemin.

## Preuve

Exécuté : `OutingNotificationTest` 7/7, `MeasuredTraceTest` 9/9. Pas de SDK Android ici.

Non exécuté, écrit pour Oki1 dans `OutdoorNotificationServiceTest` :

- distance mesurée, sans le lieu ni les 15 km prévus, actions Pause et Ouvrir ;
- pause sans Pause ni Terminer ;
- 30 s sans « trou », 61 s avec une vibration, pas une deuxième avant le retour, une nouvelle après un second épisode ;
- mode silencieux : pas de vibration ; précision 80 m : phrase de précision, pas le trou ;
- autorisation retirée : message d'autorisation, une seule sortie ;
- destruction du service : message de service, pas de GPS relancé, une seule sortie ;
- notifications refusées : l'enregistrement continue.

## Relais Codex

Intégrer `takeOutingIntent` tel quel. Ne pas rouvrir « Terminer » dans la notification. Ne pas reprendre depuis la notification. Ne pas afficher le titre de sortie ni `plannedM`. Ne pas inventer un fuseau au rechargement. Ne pas souder les segments. La barre de Claude lit `runtime.notice` et réutilise `OPEN_ACTION`.
