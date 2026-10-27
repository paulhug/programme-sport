# Contrat Atlas P9 — chaîne de bout en bout

Destinataires : Codex pour le raccord Android, Claude pour l'Explorer.
Cette branche part de P9 v4 `grok/atlas-p9-choix-20261027` @ `6aab3d43`. Elle ne réécrit pas `AtlasChoice`.

Aucun écran n'est modifié. Aucune carte, aucune clé et aucun fournisseur ne sont ajoutés. Le journal n'est pas écrit.

## Chaîne

```kotlin
val id = controller.inquire(intention, geometryOrigin, elevationSource)
// ou, sans Android, le même bureau :
val publication = AtlasRun.Desk().pursue(intention, geometryOrigin, elevationSource) { request ->
    // Une seule fois. RouteService.compute ou RouteVariantSearch, pas un autre routeur.
}
val view = publication.experience
val copilot = publication.copilot
```

`AtlasChoice.project` reste le seul passage vers `RouteRequest`. Si `searchable` est faux, `RouteService` n'est pas appelé.

`RouteController.inquire` passe ensuite par `calculate`, donc par `RouteService` déjà en place. `RouteVariantSearch` garde son plafond : 2 sondes, 12 s, 20 s. Les boucles générées gardent leurs cinq orientations existantes. Atlas n'en ajoute pas.

## Ce que Codex peut lire sans recalculer

| Champ | Usage |
|---|---|
| `Publication.id` | Identité de la demande. Une réponse d'un autre id est écartée. |
| `phase` | `SEARCHING`, `PUBLISHED`, `REFUSED`, `INCOMPLETE`, `CANCELLED`, `SUPERSEDED` |
| `finished` | Faux tant que la recherche est partielle, annulée, interrompue ou illisible. |
| `selectedId` | Renseigné seulement si `finished` et décision `CHOSEN`. |
| `stop`, `stopFr` | Raison d'arrêt conservée. |
| `report` | Le `AtlasChoice.Report` inchangé. Pas un second classement. |
| `experience` | Le contrat v4, pour l'écran. |
| `copilot.routeIds` | Identifiants reçus. |
| `copilot.asked`, `satisfied`, `missed`, `unknown` | Critères. `DIFFICULTY` n'est jamais satisfait. |
| `copilot.refusals`, `causes` | Motif et code. |
| `copilot.differences` | Compromis déjà écrits. Pas un score. |
| `copilot.estimates` | Durées estimées et leur formule. Jamais un temps mesuré. |
| `copilot.history` | Sorties fournies, nombre retenu, dates, limites. |
| `copilot.provenance` | Source d'altitude et origine de la géométrie. |
| `copilot.climbsFr` | Réponse à « laquelle pour les montées ? ». |
| `copilot.refusedFr` | Réponse à « pourquoi refusée ? ». |
| `copilot.historyFr` | Réponse à « compare à mes sorties ». |
| `routes` | Géométries reçues, mêmes listes de points. |
| `probesOpened` | Compte annoncé par l'appelant. AtlasRun n'ouvre rien. |
| `writesJournal`, `geometryInvented` | Toujours faux. |

`Publication.retainedBytes` et les millisecondes de `report.costs` viennent de l'hôte du test. Ce n'est pas un S21+.

Le `selected` du planificateur peut bouger pendant le calcul. `selectedId` d'Atlas reste nul tant que `finished` est faux. Ne pas les confondre.

## Ce qu'il ne faut pas faire

- Ne pas lancer une troisième sonde, un second routeur, ni une autre clé.
- Ne pas relier deux étapes par un segment créé ici.
- Ne pas traiter un accès restreint comme un passage disponible.
- Ne pas prendre un nom de fichier, `RunningRoute.source`, ou la géométrie pour une altitude.
- Ne pas publier une réponse ancienne à la place d'une demande plus récente.
- Ne pas présenter un lot partiel, annulé ou indécodable comme une recherche terminée.
- Ne pas inventer une VO2max, une puissance ou une heure d'arrivée à partir de l'historique.
- Ne pas écrire le journal.

## Limites

- `RouteController` ne compte pas les sondes HTTP. `probesOpened` vaut 0 sur ce raccord. Le plafond reste celui du service appelé.
- L'arrêt `COMPLETE` côté contrôleur signifie que `RouteService.compute` a rendu la main, pas que chaque orientation a réussi. Les `RouteAttempt` du planificateur gardent le détail.
- Les tests du contrôleur Android ne sont pas rejoués ici : le SDK Android n'est pas disponible dans cet environnement. La chaîne est couverte par `AtlasRunTest` sur la JVM.
- Pas d'écran, pas d'APK.
