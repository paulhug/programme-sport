# Pré-réception Outdoor #145 — 20 octobre 2026

**Actualisation : lire le relevé sur `9db65752` ci-dessous. Les constats du premier HEAD sont historiques et ne décrivent pas tous le code courant.**

Revue statique du HEAD `a13937fa891f9d94061b378480ed904d563dc994`, base `3011d900face23e233b144ac6d8334563cd377b4`. Aucun fichier de la branche GrokBot modifié, aucune incorporation ni fusion. Ce document n’est pas une qualification exécutée.

## Raccords compatibles constatés

Les nouveaux magasins `outdoor-universe` et `offline-altitude` utilisent le chiffrement Outdoor existant, dans des dossiers distincts des traces GPS. Les journées référencent `RunningRoute.id`, les traces et activités canoniques. L’univers Outdoor ne crée pas un second réalisé sportif. Les changements partagés d’AppModel portent sur SportApplication et le contrôleur de cartes ; le Studio intervient dans les méthodes de brouillon/modèle/départ, sans recouvrement direct de ces portions.

Pour N2, reprendre les identifiants de parcours et les traces admissibles. Une note d’expédition n’est pas une géométrie mesurée. La photographie est recopiée en JPEG privé, sans conservation des EXIF dans l’implémentation examinée ; aucune preuve matérielle ajoutée par cette revue.

## Défauts à corriger avant réception

### P1 — publication destructive d’une nouvelle version

[OutdoorUniverseStore.kt, lignes133–141](https://github.com/paulhug/programme-sport/blob/a13937fa891f9d94061b378480ed904d563dc994/experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorUniverseStore.kt#L133) : `replace` sauvegarde l’ancienne version sous un identifiant d’annulation, supprime le document courant, puis appelle `importAbsent` pour écrire le nouveau. Si l’écriture échoue ou si le processus s’arrête entre suppression et publication, le document courant disparaît. `index()` ignore les identifiants d’annulation et `exportEncrypted()` les exclut : l’ancienne version encore présente n’est pas restaurée automatiquement ni incluse dans la copie exportée.

La primitive Android `EncryptedOutingPersistence.importAbsent` publie atomiquement son seul fichier temporaire ; elle ne rend pas atomique la séquence delete + import de son appelant. Même séquence dans `undo`, et [OfflineAltitudeStore.kt, lignes18–19](https://github.com/paulhug/programme-sport/blob/a13937fa891f9d94061b378480ed904d563dc994/experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OfflineAltitudeStore.kt#L18), sans copie d’annulation pour l’altitude.

Réception attendue : remplacement atomique préservant la version courante jusqu’à publication durable, ou journal de versions avec récupération déterministe. Contre-épreuves : panne injectée avant publication et réouverture, ancienne version toujours consultable/exportable ; annulation soumise à la même garantie. Ne pas modifier les assertions existantes pour accepter un document disparu.

### P2 — grille d’altitude acceptée pour une autre géométrie

[AltitudeCorridor2027.kt, lignes54–58](https://github.com/paulhug/programme-sport/blob/a13937fa891f9d94061b378480ed904d563dc994/experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/AltitudeCorridor2027.kt#L54) : `stamp` ne prend que nombre de points, premier/dernier point, distance annoncée et nombre de segments. Il ignore les coordonnées intermédiaires et le contenu des segments.

Deux tracés de même identité, mêmes extrémités, même nombre de points et même longueur, avec des détours intermédiaires différents, obtiennent donc exactement la même empreinte. `matching` accepte alors la grille précédente alors que les sondes appartiennent à l’ancien corridor. Aucun besoin de collision cryptographique : les entrées du hash sont identiques par construction.

Réception attendue : empreinte canonique de toute la géométrie effectivement sondée, incluant les coupures de segments. Contre-épreuve avec seuls points intermédiaires modifiés, puis seules coupures modifiées ; la grille ancienne doit être refusée, sans inventer de nouvelles altitudes.

## Limites et suite

Les deux constats résultent de la lecture du code et de ses contrats ; aucune injection de panne Kotlin/Android ni recette terrain exécutée ici. Ces corrections doivent être reçues avec les ciblés de données et les gestes concernés avant toute fusion. Les trois échecs Robolectric variables rapportés par GrokBot restent un sujet distinct : ils ne prouvent ni la cause des défauts ci-dessus ni une régression déterministe d’Outdoor.


## Actualisation sur `9db65752ef58ae4e7db92c734f53709bfce63fd6`

HEAD distant relu le 20 octobre vers 18:30 UTC, après `09549223`. Le nouveau commit ajoute notamment des sources de relief mondiales et une recherche OpenStreetMap volontaire. Cette revue ne qualifie pas ces services ni leurs nouveaux parseurs ; elle ne transpose pas le verdict de l’ancien HEAD. La branche Studio n’incorpore aucun de ces changements.

Le défaut d’empreinte intermédiaire décrit plus haut est corrigé dans le code : `AltitudeCorridor2027.stamp` alimente SHA-256 avec tous les points des segments, leurs tailles et toutes les coordonnées du tracé, en bits exacts. La grille ne réutilise donc plus uniquement les extrémités et le nombre de points. La qualification de ses contre-épreuves appartient au lot Outdoor.

La publication dispose maintenant de `AtomicOutdoorDocuments` : elle écrit un secours chiffré avant de retirer le document visible, et `index`/export récupèrent un secours orphelin. Ce progrès remplace le constat initial d’absence de récupération. Deux réserves statiques précises restent ouvertes :

- Dans [AtomicOutdoorDocuments.publish](https://github.com/paulhug/programme-sport/blob/9db65752ef58ae4e7db92c734f53709bfce63fd6/experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/AtomicOutdoorDocuments.kt#L32), un secours préexistant est supprimé avant le nouvel `importAbsent`. Après une première panne entre retrait du visible et publication, un second `saveExpedition`/`saveAdventure` sans `index` intermédiaire peut donc supprimer ce secours ; si le second import échoue, il n’y a plus de version visible ni de secours à récupérer. Une ancienne annulation peut subsister : cela n’établit pas une perte de tous les octets. Les méthodes de sauvegarde du magasin n’appellent pas `recover` avant `publish`. Recevoir une double panne injectée et la récupération/consultation/export avant de lever la réserve.
- Les sauvegardes des [gestes d’expédition](https://github.com/paulhug/programme-sport/blob/9db65752ef58ae4e7db92c734f53709bfce63fd6/app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorUniverse2027.kt#L269) et des notes appellent directement le magasin depuis les callbacks Compose ; leurs exceptions d’écriture ne sont pas converties en état récupérable. La recherche OSM a désormais son propre try/catch, mais cela ne couvre pas les autres gestes. Recevoir une erreur de stockage depuis ces gestes, avec brouillon conservé et réessai utile.

Ces réserves viennent de la lecture du nouveau code, sans injection exécutée ici et sans modification du domaine GrokBot. Elles sont distinctes des résultats de ses campagnes et des preuves Studio.

## Relecture sur `eba2b4a6e8c4192ce3a8e91492ec554049277a9d`

Delta depuis `9db65752` relu le 20 octobre 2026 vers 19:30 UTC : anneau France élargi pour conserver Saint-Véran et le Queyras dans la lecture IGN, fixtures Copernicus Fuji/Grand Canyon/Taveuni et côté W180 de la couture, réponses Overpass supplémentaires et documents de qualification. Aucun changement d’`AtomicOutdoorDocuments` ni des chemins de sauvegarde signalés ci-dessus : leurs réserves statiques restent ouvertes, sans prétendre les avoir reproduites.

La branche fournit désormais les résultats de sa campagne `b74a07ed` et une comparaison ciblée avec la base `3011d900`. Selon les XML et comptes publiés, sa campagne conserve quatre échecs : deux connectors reproduits sur la base, deux parcours UI réussis lorsqu’ils sont isolés des deux côtés. Les deux connectors correspondent aux corrections déjà reçues dans notre premier ciblé de 216 tests ; cela ne qualifie pas automatiquement leur future intégration à Outdoor. Les deux échecs UI de suite complète restent historiques, non effacés par les exécutions isolées. Les nouvelles fixtures de `eba2b4a6` attendent encore leur propre verdict dans les documents lus. Aucune nouvelle campagne Outdoor exécutée ici, aucune fusion.

## Dernier reçu documentaire `770bc03b1a3a936e3271c2e7b5ab6171d984361f`

Le delta depuis `eba2b4a6` est uniquement documentaire. Le XML ajouté `eba2b4a6-OpenDataReplayTest.xml` a été lu : 15 tests, zéro échec/erreur/ignoré, incluant Asie, Amérique, couture et réponses Overpass. Les documents rapportent pour la campagne `eba2b4a6` 1 646 tests engine réussis, 1 398 tests UI réussis et les deux mêmes échecs connectors déjà reproduits sur la base ; experience est explicitement UP-TO-DATE avec son XML antérieur. Il ne s’agit donc pas d’un nouveau verdict général vert ni d’une campagne exécutée par cette branche Studio. Aucun nouveau changement produit ne lève les réserves statiques de sauvegarde. Le code n’a pas été incorporé.
