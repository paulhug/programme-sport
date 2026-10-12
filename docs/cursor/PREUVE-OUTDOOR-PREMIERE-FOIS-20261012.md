# Routage montagne et première utilisation — 12 octobre 2026

Assemblage `cursor/android-convergence-2027`. Départ vérifié : `7568295a8b657197f9234216c693b1120e20bc6f`, égal au distant, arbre propre. Le HEAD de cette preuve se lit avec `git rev-parse HEAD`.

## Sport — réserve, pas un second correctif

`525746d286df6ce9e21462ed87dfc2e57f9972c1` reste intégré. Ses preuves JVM 7/7 et Robolectric 6/6 ne sont pas rejouées ici et ne sont pas retirées.

L-CL-13 (`b688db1`, PR #42) décrit un défaut confirmé de `SportHistory.volume()`, `SportHistory.weeklyVolumes()` et `JournalScenes.journal()` : une `PARTIAL` peut augmenter un compteur de séances terminées ou apparaître comme réalisée. Ces classes ne sont pas dans le produit. Elles ne sont pas corrigées, ni remplacées, ni supprimées. L-ML-11 est le correctif en cours chez Mistral Sport. Les statistiques de l'assemblage ne sont pas validées pour la bêta.

## Outdoor — un seul SHA

Référence qualifiée, cycle 13, PR #41 : `15d8b15ecab08b74e5a512d438eb3be7996a05d4`. Tip documentaire `73820a5cdb052669fedb4fa4831c632126c580b1`, même Kotlin. L-GK-14 à L-GK-17 y sont déjà consolidés. `5bafb27`, `5510c2d` et `1adc3c2` ne sont pas réintégrés l'un après l'autre.

Ce qui est raccordé, parce que le produit ne l'avait pas :

- `RouteMath.footConstraints`. Marche et trail envoient `{"constraintType":"prefer","key":"importance","operator":"=","value":6}`. Course sur route : `banned` sur sentier, chemin et escalier. Course facile : aucune contrainte piétonne. Vélo : BRouter, avant cette fonction.
- `RouteNetworkRank`. La route empierrée n'est plus un sentier. Une variante déjà reçue, plus à pied, peut passer devant sans que les autres soient retirées. `substitutes` reste faux.
- La phrase sur le tracé : la préférence n'exclut pas les routes, le service peut renvoyer la même géométrie, ce n'est pas une appréciation de sécurité.

Le calcul de l'écran passe par `RoutePlannerScreen` → `RouteController.calculate` → `RouteService` → `RouteMath.routeUrl`. Les notes sont dessinées dans `RoutePlanner.kt`. Aucune géométrie n'est fabriquée. Aucun appel IGN n'est lancé depuis cet hôte : les corps sont les réponses archivées du 12 octobre 2026, Licence Ouverte 2.0, rejouées par URL exacte.

| Fixture | Fait verrouillé |
| --- | --- |
| Guillestre → Ceillac | L'URL produite est celle du fichier `.url` archivé. Plus court 12 558,1 m, voirie > 11 000 m. Préférence 12 976,8 m, voirie < 3 000 m, sentier ou chemin > 8 000 m. Géométries distinctes |
| Ceillac | L'URL `importance=6` est celle archivée. 7 406,4 m contre 7 607,5 m. Voirie 2 817,8 m contre 1 146,6 m. La variante à pied passe devant sans substitution |
| Guillestre → Mont-Dauphin | L'URL est celle archivée. Elle ne contient ni `chemin_rural` ni un ban de `route_a_1_chaussee`. Le corps sans contrainte du 11 octobre contient 8 434,3 m. Aucune autre géométrie n'est inventée |

## Fidélité et progression

`PositionFidelity` du laboratoire n'est pas recopié comme second moteur. Le diagnostic déjà ouvert depuis Outdoor dit que le rayon Android n'est pas une position réelle. Il ajoute : une précision absente n'est pas un écart de zéro ; un écart de marqueur plus grand que le rayon annoncé n'est pas expliqué par ce rayon ; une inversion latitude/longitude du marqueur ne crée pas de point de remplacement.

`TrackAlignment` n'est pas recopié. Le suivi réel appelle `OutdoorProgress.calculate` depuis `RoutePlannerScreen`. Ce calcul refuse déjà un départ de boucle ou un aller-retour ambigu (`AMBIGUOUS`) et ne projette pas à travers une coupure. `OutdoorProgressTest` : 22/22, rejoué. Ce n'est pas le rattachement au 3e tour par continuité d'une trace horodatée. Cette garantie reste dans le laboratoire.

## Première utilisation

SHA `ae7b4e7ed2cb10b345c3c5121e45428dabf2bad7`. Règle `FirstUse` et bloc `FirstUseHint2027` sur Aujourd'hui, sous l'en-tête, dans la colonne, pas dans une fenêtre. Mémoire : `PreferencesFirstUseMemory`, fichier privé `first-use-2027`. Ce n'est pas une donnée personnelle, ce n'est pas dans le journal chiffré, ce n'est pas exporté.

L'indication n'apparaît que si aucune activité `COMPLETED` n'est enregistrée, si aucune séance ni test n'est ouvert, et si la première proposition a `calibration`. Elle disparaît d'elle-même quand l'une de ces conditions tombe. « Compris » retient l'identifiant. Le texte ne contient aucun chiffre personnel. Police 200 % : le bouton reste à 48 dp, le titre est un en-tête TalkBack.

Le parcours Robolectric qui ouvre `MainActivity` sur une installation vierge n'est pas repris. Il exige que la première proposition soit toujours une prise de repères. Le produit ne force pas le coach dans ce sens.

## Tests exécutés

JDK 17, `./gradlew --offline --dependency-verification=strict`.

| Suite | Résultat | Nature |
| --- | --- | --- |
| `IgnFootPreferenceTest` | 4/4 | JVM. Fixtures IGN, aucun réseau |
| `RouteMathTest` | 11/11 | JVM |
| `TravelModeTest` | 9/9 | JVM |
| `RouteTerrainUnknownRecipeTest` | 1/1 | JVM |
| `OutdoorProgressTest` | 22/22 | JVM |
| `FirstUseTest` | 7/7 | JVM |
| `FirstUse2027JourneyTest` | 5/5 | Robolectric SDK 34, police 200 %, clair et sombre |
| `:connectors:compileDebugKotlin` et `:app-ui:compileDebugKotlin` | BUILD SUCCESSFUL | compilation Android, pas un appareil |

`:connectors:testDebugUnitTest` n'a pas tourné. Le verrou demande `androidx.core:core-ktx:1.12.0` et d'autres artefacts absents du cache hors ligne. Le test `aWalkTrailItinerarySendsTheSupportedImportanceConstraint` est dans le source. Il n'est pas une preuve exécutée. L'URL réellement comparée aux fichiers archivés est celle de `RouteMath.routeUrl`, la fonction que `RouteService.computeItinerary` appelle.

Pas de test instrumenté. Pas de GPS. Pas de Galaxy. L'émulateur n'est pas relancé. SQLCipher n'est pas chargé.

## Encore ouvert avant une APK Preview

- Autorisation du propriétaire. Signature Preview historique. Aucune clé nouvelle. Aucune Release. Aucune fusion vers `main`.
- L-ML-11 qualifié, puis le seul différentiel appliqué, puis les compteurs relus de bout en bout. Sans cela, pas de validation finale du journal sportif.
- Relecture d'audit du Host `TooDense` / `Refused` avant L-CL-12. L-CL-13 non intégré.
- G46-AI-01 ouvert. Le diagnostic sans textes personnels et le protocole Galaxy restent ceux déjà écrits. Aucune génération ici.
- Sessions Galaxy A à J, SQLCipher, Health Connect sur téléphone, instrumentés Outdoor : non exécutés.
