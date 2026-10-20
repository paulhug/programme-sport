# Pré-réception Outdoor #145 — 20 octobre 2026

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
