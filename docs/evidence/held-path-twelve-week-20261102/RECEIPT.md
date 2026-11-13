# C7 — parcours canonique de douze semaines

Base exacte : `3478dd0b20a63b5e904339363135039acb3888ae`.
Source unique : `app-ui/src/test/kotlin/com/programmesport/adaptive/HeldPathTwelveWeekJourneyTest.kt`.
SHA256 source : `a6cee3415cca767902735ee3ed4311f9ec581b7266075607fbc470d6a8c65acc`.

Commande réelle :
```sh
flock /tmp/experience2027-gradle.lock bash /tmp/held-path-twelve-week-run.sh > /tmp/held-path-twelve-week-tests.log 2>&1
```
Les deux scripts exacts sont conservés dans ce dossier. Le wrapper ne filtre que `com.programmesport.adaptive.HeldPathTwelveWeekJourneyTest`, avec SDK Samsung officiel requis, dépendances strictes, un worker et Java17/21.

Résultat : BUILD SUCCESSFUL en 2m54 ; XML 1 test, 0 échec, 0 erreur, 0 ignoré, suite 6.951s. Room/Robolectric API34 SQLite natif ; aucune qualification Android appareil.

Un seul journal traverse douze semaines datées : mesure initiale standardisée 40s, activité observée isolée sans gain fabriqué, douleur initiale puis correction du même ID, safety hold immédiat et refs canoniques, résolution, huit changements explicites de disponibilité. Trois KEEP et neuf ADOPT confirmés P4, dont un ADOPT annulé sous8s. Chaque préparation et assessment est sans écriture ; un seul vrai déplacement observé reste identique et aucune séance/activité réalisée/mesure supplémentaire n'est créée par le chemin.

Les anciennes Entry restent octet/modèle exactes ; le document adopté initial reste figé. Phrase, cible et configuration Goal sont conservées. Réouverture Room puis restauration du backup canonique vérifient l'égalité complète du journal, du chemin, de sa baseline, des références et de l'historique. Un pack ultérieur ne réécrit pas l'ancien document : la configuration stale est explicitement refusée.

Limites : journal synthétique, un parcours et une ambition ; ce résultat ne qualifie ni UI, ni Santé, ni sauvegarde volumineuse chiffrée native. Le round-trip natif >50Mio reste incomplet après timeout3600s, avec cause exclusive TCG non prouvée (PR301).

L'essai antérieur de1s n'avait exécuté aucun test : absence d'espace pour créer .gradle/fileHashes. Il est conservé séparément comme échec infrastructure, jamais compté dans ce résultat.
