# Itinéraires de montagne — G46-MAP-01

Branche `grok1/mountain-route-20261019`, issue de `grok1/outdoor-notification-20261019` @ `64de7b1833dcfa1c403f711ebaf53c2289578bd4`.
#118 (`d39430b7`), #121 (`c3a24526`) et #126 (`64de7b18`) ne sont pas réécrites. #112 a avancé pendant ce lot (`5caf6916a6ff80ad71c9e564d61d919c8c3da46e`) et n'est pas écrite. Pas de second moteur, pas de second GPS, pas de modification des traces enregistrées ni des archives.

Ce document ne valide pas la praticabilité. Les tests sont des lectures JVM de corps déjà archivés ou de géométries synthétiques. Aucun téléphone, aucun appel IGN, aucune sortie réelle.

## Cause

Le service est IGN Géoplateforme `bdtopo-pgr`, profil `pedestrian`, optimisation `shortest`, géométrie GeoJSON. GetCapabilities lu le 12 octobre 2026. `nature` n'accepte que `banned` : un `prefer nature=sentier` répond HTTP 400 et n'est pas envoyé. La seule préférence documentée pour les tronçons non carrossables est `prefer importance=6`. Les routes ne sont pas interdites. L'importance 6 n'est pas un sentier : elle peut être un escalier, une piste cyclable ou un bac, et le service peut renvoyer la même géométrie.

Chaîne réelle :

1. L'écran part sur Course, Mixte/facile (`EASY`) et boucle générée. `footConstraints` est vide. La demande est le plus court piéton. Dans une vallée, c'est la route départementale. Le triangle des points de recherche n'est pas le tracé conservé : seule la géométrie du service l'est. Ce n'est pas un trail raté. Le défaut de l'écran n'est pas changé : le changer enverrait l'importance 6 aux courses urbaines.
2. Marche ou Trail, d'un point à un autre, au plus 4 tronçons : deux sondes. L'ordinaire est le plus court sans contrainte. La seconde envoie l'importance 6. `RouteNetworkRank` met devant la variante qui a réellement plus de sentier, si le détour reste sous `max(400 m, 35 %)` et qu'aucun accès restreint n'est indiqué. `substitutes` reste faux. Ce cas marchait déjà quand les deux corps reviennent.
3. Le faux bon parcours était ailleurs. En mode Trail, si la seule géométrie reçue (seconde sonde absente, identique, ou trop longue pour passer devant) a pour nature la plus longue une route carrossable, elle était quand même le tracé affiché. Les notes le disaient, l'itinéraire était quand même publié.
4. Une boucle générée Trail ne fait pas la paire, mais `routeUrl` envoie déjà l'importance 6. La route reçue était publiée comme boucle.
5. Au-delà de 4 tronçons, une seule demande par tronçon. Pour la marche et le trail, cette demande est déjà l'importance 6. Le plafond n'est pas relevé : le doubler referait l'appel que le test de borne interdit.

## Corps archivés (12 octobre 2026, aucun réseau dans les tests)

| Corridor | Demande | Distance | Sentier | Chemin | Voirie | Piste | Lecture |
|---|---|---:|---:|---:|---:|---:|---|
| Guillestre → Ceillac | plus court, sans contrainte | 12 558,1 m | 185,4 m | 281,6 m | 11 656,3 m | 434,9 m | route carrossable |
| Guillestre → Ceillac | importance 6 | 12 976,8 m | 7 027,0 m | 1 836,5 m | 2 844,3 m | 1 269,3 m | sentier le plus long, accès restreint 0 |
| Ceillac, sens unique | plus court | 7 406,4 m | | | 2 817,8 m | | déjà classé par le test existant |
| Ceillac, sens unique | importance 6 | 7 607,5 m | | | 1 146,6 m | | déjà classé, mis devant |
| Guillestre → Mont-Dauphin → Guillestre | un seul corps | 8 434,3 m | 3 693,4 m | 1 542,4 m | 2 932,2 m | 266,2 m | sentier le plus long |

Guillestre → Ceillac, les deux corps : l'importance 6 reste devant (détour d'environ 419 m, 3,3 %, sous le plafond). La voirie restante de 2 844,3 m est dite. Ce n'est pas un sentier continu et ce n'est pas une autorisation de passage.

Le plus court seul, en Trail : la géométrie de 12 558,1 m reste dans `kept`, n'est pas affichée, l'ordre est vide, rien n'est substitué. Phrase :

> La nature la plus longue est une route carrossable. Ce tracé n'est pas présenté comme un parcours de trail. Importez un tracé vérifié ; aucune ligne droite n'est ajoutée.

Mont-Dauphin : un seul corps. Le sentier (3 693,4 m) dépasse la voirie (2 932,2 m). Il reste affiché, avec la note de voirie. Aucune seconde géométrie n'est inventée. La part de route n'est pas une praticabilité.

## Correctif

`RouteVariantSearch.withholdCarriageTrail`, après le classement déjà fait. Seulement si `mode == TRAIL`, `travel != BIKE`, et la pertinence du tracé qui serait affiché est `CARRIAGE_LEADING`. `display` devient nul, `order` devient vide, le titre « sentier » est retiré. `kept` conserve la géométrie reçue. `computeItinerary` publie `display` : l'absence devient l'erreur déjà prévue, dont le texte est cette limite.

`RouteService`, boucles générées seulement : la même condition lève `IllegalArgumentException` avant d'ajouter la boucle. L'orientation est rejetée par le chemin déjà existant. Si les cinq orientations sont des routes, la recherche échoue avec cette phrase. L'accès à un terrain (demande facile forcée) n'est pas concerné.

Pas d'interdiction de `route_a_1_chaussee`. L'essai d'interdiction des chaussées reste hors produit (`KNOWN_ISSUES`).

## Ce qui ne change pas

- Course + Mixte, y compris la boucle par défaut : le plus court routier continue d'être affiché.
- Marche + Mixte, même si la nature la plus longue est une route : toujours affiché. Refuser toute randonnée sur voirie casserait les marches urbaines.
- Vélo, route, côtes : pas ce refus.
- Chemin, route empierrée, nature inconnue, escalier : pas ce refus. Un chemin n'est pas présenté comme un sentier, comme avant.
- Détour au-delà de `max(400 m, 35 %)` : ni la route ni le sentier trop long ne sont choisis. Les deux géométries restent dans `kept`. Aucune n'est dessinée.
- Trek de plus de 4 tronçons : une sonde. L'importance 6 qui revient en sentier est affichée. La route seule ne l'est pas, en Trail seulement.
- Coupures de trace mesurée, export GPX, notification, tuiles hors ligne : fichiers non touchés.

## Preuve JVM, et ce qu'elle n'est pas

`:engine-core:test` en hors-ligne, dépendances strictes, sans daemon. `MountainRouteLimitTest` 4/4, `RouteVariantSearchTest` 6/6, `IgnFootPreferenceTest` 4/4, `RouteNetworkRankTest` 10/10. Aucun échec.

`RouteVariantTransportTest` décrit la boucle Trail (route refusée, sentier, chemin et piste gardés, course facile et marche facile gardées). `:connectors:testDebugUnitTest` n'a pas tourné : pas de SDK Android (`ANDROID_HOME` vide). Ce test n'est pas une preuve d'exécution.

Aucun test ici ne dit qu'un sentier est ouvert, balisé, ou praticable. G46-MAP-01 sur Galaxy reste ouvert.

## Réception Codex

Point d'entrée : `RouteVariantSearch.interpret` puis `RouteService` au moment d'ajouter une boucle générée. Ne pas relâcher `RouteMath.valid`. Ne pas tracer de droite entre les étapes. Ne pas bannir les routes. Ne pas relever `MAX_LEGS_FOR_PAIR`. Ne pas changer le défaut Course / Mixte. Ne pas traiter l'importance 6, ni ce refus, comme une preuve de sentier praticable. G46-MAP-01 physique reste ouvert.
