# Séance active Android — checkpoint Work, 9 octobre 2026

Branche `chatgpt/samsung-health-android-043`, base `1947eac57ea3696c3811ba6d10c796fdc262690d`.
Capacité de production raccordée à la séance Work existante. Pas de nouveau moteur,
d’écran, de prescription, de corpus, de version, d’APK, de Release ou de CI complète.
Les audits sécurité/CI précédents et l’exception ZIP ne sont pas repris ni modifiés.

## Frontière vérifiée avant construction

`Session`, `Action.id`, réalisé, corrections, édition live et timers étaient déjà sérialisés
dans le journal chiffré. `Repository.act` utilisait mutex + transaction Room et le
`SessionReducer` pur. L’Activity/ViewModel fabriquait/envoyait les actions ; la frame
Compose actualisait une lecture du timer toutes les 500 ms. Aucun service de séance.
Une nouvelle Activity pouvait relire le snapshot, sans disposer d’un protocole plateforme
ou d’un contrôleur vivant hors ViewModel. Les timers contenaient wall/mono/boot, mais
le reboot revenait à l’heure civile. Le total d’activité utilisait finished − started.
Les fractions de seconde étaient perdues au gel/redépart d’un timer.

## Capacité implémentée

- Runtime détenu par l’Application, UI-agnostique dans `data-local`. Owners opaques,
  attach/detach, état RESTORING/IDLE/ACTIVE/INVALID_DATA/STORE_UNAVAILABLE. Aucun
  objet Activity/View/Context dans le coordinateur métier. Le raccord Android conserve
  seulement l’Application. Observation dédiée des révisions de séances, lecture par
  pages de 100 sous transaction ; aucun décodage de l’historique Assistant/Santé.
- Un seul writer : `Repository.act` → `SessionReducer`. Écran et notification passent
  par `SessionCommand` ; empreinte dérivée des IDs d’actions existants, contrôlée dans
  la transaction. Rejeu, état déjà demandé, révision périmée et séance close sont
  distingués. Résultat/activité/snapshot restent dans la transaction existante.
- Restrictions existantes extraites dans `SessionActionSafety`, vérifiées avec les
  douleurs actuelles dans la transaction, y compris reprise depuis notification.
  Les anciennes API du store restent compatibles ; le raccord Work utilise les gardes.
- Une commande acceptée est exécutée dans le scope Application. Détruire le caller
  n’annule pas son commit ; un ancien owner ne peut envoyer une nouvelle commande.
  Les callbacks UI sont conditionnés par l’owner. Cues volatils, sans replay, claim
  unique partagé entre owners ; expiration bornée abandonne un signal et ne le rejoue pas.
- Édition live délègue intégralement à `LiveSessionEditing` avec les révisions du journal.
  Aucun double reducer d’ADD/REPLACE/REMOVE/REORDER/undo. Les notifications relisent
  le plan/snapshot réel ; remplacement courant et timers suivent le contrat existant.

## Temps et reprise durable

`Session.timing` est un champ JSON optionnel du snapshot existant : origine
`BenchmarkClock`, durées mesurées par stage, issue éventuelle, schéma de payload 1.
Les timestamps monotones n’étaient pas déductibles des anciens stamps muraux : ce
champ est nécessaire pour un total exact après disparition du processus. `Timer`
conserve désormais durée/gel en ms et une éventuelle incohérence. Aucune nouvelle
table, préférence personnelle, migration destructive ou nouvelle source de vérité.
Les anciens payloads restent lisibles ; leur total n’est pas déclaré mesuré.

`elapsedRealtime` inclut l’écran éteint. Le changement d’heure/fuseau/DST ne change
pas la durée. Accumulation une seule fois à chaque action puis projection depuis
l’ancre ; pause, repos, travail, échauffement, transition et retour au calme restent
distincts. Une fin ferme l’accumulation. Une incertitude reste durable ; les durées
mesurées constituent alors une borne partielle, jamais un total complet. L’activité
finale a une durée absente si le total ne peut être prouvé ou ne contient aucune seconde
entière positive (contrat Activity). Le fait exact en ms reste conservé dans Session. Reboot/origine différente,
BOOT_COUNT indisponible, régression et overflow sont explicites. Aucun wall fallback.
Un timer incertain ne redémarre pas implicitement : READY peut quitter explicitement
le repos ; RESET_TIMER peut réinitialiser explicitement le travail. Aucun résultat
automatique, ni rattrapage d’animation. Aucun tick durable nécessaire.

## Background Android et confidentialité

Projet : minSdk 34, compile/target 37, versions et dépendances inchangées.
Service explicite `specialUse` pour le contrôleur/minuteur volontaire, sans capteur
ni collecte fitness/GPS. Sous-type motivé dans le manifeste. Permissions normales
FOREGROUND_SERVICE + FOREGROUND_SERVICE_SPECIAL_USE et POST_NOTIFICATIONS.
Le type health exige des prérequis capteur/permissions qui ne sont pas nécessaires
à ce minuteur ; aucune permission de capteur ajoutée pour satisfaire artificiellement
un type. [Référence Android](https://developer.android.com/develop/background-work/services/fgs/service-types).
Le classement spécial reste à confirmer en distribution Play si elle est envisagée.

Promotion générique immédiate avant Room/SQLCipher ; restauration durable ensuite.
Aucune séance/mauvaise identité/données invalides : arrêt. START_NOT_STICKY, aucun
receiver de boot, pas de relance automatique, pas de service permanent. Travail/repos :
service vivant, chronomètre système et au plus une échéance opportuniste. Pause :
arrêt du service, notification ordinaire conservant Reprendre. Cette action peut
redémarrer le service, contrôle la même révision et attend le snapshot engagé avant
de quitter l’état transitoire ; elle n’utilise pas un ancien snapshot PAUSED pour arrêter
un service qui vient de reprendre. Une fin/purge observée retire notification/service.
Échec de lancement/promotion : état BLOCKED explicite, séance durable conservée.

Pas de wake lock ni d’alarme exacte. La mise à jour d’affichage à l’échéance peut être
retardée par le sommeil ; le temps et le réalisé restent exacts. Screen-on et changements
d’horloge recalculent l’affichage. Aucun son/vibration de fin décidé par Work.
Le ticker Compose devient une présentation 1 Hz uniquement lorsque le lifecycle
est STARTED ; le background n’en dépend pas.

Notification privée, version publique générique sans actions/personnel sur verrouillage.
Ni nom de plan, exercice, Santé, GPS, transcript, note ni diagnostic exposés. Intents
explicites, service non exporté, PendingIntent immuables, révision dans Intent.data
afin qu’un ancien intent ne soit pas réécrit en nouvelle commande. Le gate de manifeste
exige ces trois permissions, ce seul service/type et sa justification exacte ; les
contre-tests refusent export, autre type, autre service FGS et justification supprimée. Ouverture via
MainActivity et son verrou existant. L’autorisation notification est demandée uniquement
avec une séance active ; son refus ne détruit pas la séance. Recette réelle nécessaire
pour tiroir/lockscreen/Task Manager et révocation.

## Preuves et limites

Compilation Android ciblée et manifeste fusionné, sans assemble/sign/APK. Tests du
moteur et tests Room/Robolectric ciblés : compte/résultats exacts dans
[preuves locales](evidence/active-session-runtime-2027/local-tests.json).
Scénarios : 50 commandes simultanées sur deux runtime/repository, double validation
avec IDs différents, écran + notification, replay de pause/reprise/fin/abandon,
owner détruit, caller annulé pendant commande acceptée, reconstruction pendant écriture,
fin périmée après dernier réalisé, pause + étape au même instant, correction répétée,
édition live et undo, ancienne/future donnée, horloges invalides, cold SQLite reopen,
notification/reprise froide, anciens callbacks du service et aucune séance active.

Le banc local sélectif compile les sources Work exactes. Son filtre externe ne sélectionne
que les tests de ce lot et désactive les ressources APK du banc ; tests sources inchangés.
Java 17 pour le bytecode/toolchain métier, Java 21 nécessaire à Robolectric API 36.
Gradle 9.6.0/checksum existant, vérification/lockfiles conservés. SDK 37.0 et build-tools
36 téléchargés avec checksums du dépôt Android ; métadonnées locales d’installation,
aucune acceptation de licence par script. Aucun émulateur/KVM disponible.

**Robolectric/SQLite JVM ≠ mort OS ≠ Galaxy ≠ SQLCipher/Keystore natif.** La réouverture
de base et la reconstruction d’objets prouvent le protocole local, pas une vraie mort
du processus. Les horloges injectées/simulées ne prouvent ni Doze ni consommation batterie.
Les mesures sont des compteurs de jobs/écritures et de heap JVM approximatif, pas une
mesure d’énergie. L’app ne promet pas de wakeup/audio ponctuel au timer à zéro.

Recette Galaxy préparée : verrouiller pendant travail/repos ; plusieurs minutes écran
éteint ; revenir par notification/icône ; rotation/nouvelle Activity ; pause/reprise froide ;
double action notification/écran ; tuer le processus et rouvrir ; reboot ; changer heure,
fuseau et DST ; révoquer notifications ; fin pendant écriture ; vérifier disparition du
service. Diagnostic local existant augmenté seulement de compteurs/categories : start,
stop, attach/detach, restauration, origine cohérente/inconnue, commandes reçues/engagées,
service vivant, mises à jour et anomalies. Aucun identifiant ni fait personnel ajouté aux logs.
SQLCipher/Keystore : répéter le protocole sur base chiffrée réelle, clé inaccessible,
fermeture/reopen JNI et restauration après arrêt OS. Rien de cela n’est déclaré validé.

## Claude

[Contrat court non normatif](contracts/ACTIVE-SESSION-RUNTIME-2027.md).
HEAD initial `988cbdc95942db39157caa4a130b3810e56b6fee`, changements Santé uniquement.
HEAD final `8d7bdb32ee3f60441d346e858ab05e5294340935` : trois commits, six chemins
Santé/contrat Santé/banc de démonstration, aucun chevauchement runtime/service/horloges.
Noms/statistiques seulement, aucune lecture de leur implémentation. Aucun nouveau commit
Claude intégré, compilé ou modifié ; aucune décision Experience adoptée par défaut.
