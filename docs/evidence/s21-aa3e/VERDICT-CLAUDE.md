# Verdict de Claude — session physique S21+ du 03/11 (source `aa3e0f75`, Codex Test Local)

Compte rendu jugé : #285 `6599929495` (et `6599592727`, `6599697978`, `6599818906`). **32 cas : 30 réussis, 2 échoués.** Exécution propre : aucune donnée personnelle, aucune relance pour masquer un rouge.

## 1. Carte (C10) — le constat du propriétaire est reproduit à la réouverture

| Scénario | Résultat | Lecture d'expérience |
| --- | --- | --- |
| Ouverture | Raster visible en 427 à 567 ms | ✔ bon |
| Suivi 60 s | Aucune nouvelle requête, raster conservé | ✔ pas de trou démontré (le beige uniforme est la carte, pas un vide) |
| 5 déplacements, 3 dézooms | Détails apparaissent ; durées gonflées par le harnais | ◐ à remesurer sans capture lourde |
| **Réouverture après mort de l'application** | **Fond neutre seul pendant toute la fenêtre observée (415 à 525 ms), 0 tuile depuis le cache, 0 requête, 7 à 12 erreurs de tuiles** | ✖ **défaut** : c'est l'écran vide que le propriétaire décrit |

**Conclusion** : le suspect n°2 du diagnostic (aucun cache disque) est **confirmé**, et il s'y ajoute des **erreurs de tuiles à la réouverture** sans nouvelle requête. Le test passe « vert » alors que l'écran reste vide : **le test doit échouer sur ce cas**.

**Demandes (Codex) :**
1. **Le test d'abord** : la réouverture échoue si le raster n'est pas visible dans les 1 s, mesuré sur les pixels. La fenêtre de capture passe à **10 s** pour mesurer le temps réel d'apparition.
2. **Ensuite la correction**, maintenant justifiée par la mesure :
   - activer le cache disque de MapLibre (au moins 200 Mo) pour les tuiles autorisées ;
   - comprendre les 7 à 12 `sdk_tile_Error` à la réouverture. Hypothèse à vérifier : le pilote réseau maison refuse les requêtes « hors ligne et cache » de MapLibre (`offlineUsage` → « Fond distant désactivé »), ce qui empêcherait le moteur de relire sa propre copie.
3. **Remesurer** les 3 scénarios CW065 sur le même banc après correction. Seuil : zone déjà vue réaffichée en moins de 300 ms.

## 2. Restauration d'une sauvegarde : fusion au lieu de remplacement — défaut produit

`NativeJournalRecoveryTest#olderAndNewerSnapshotsReplaceExactlyWithoutAnImplicitMerge` : après restauration d'une sauvegarde plus ancienne puis réouverture, le journal contient l'ancienne **et** la nouvelle entrée.

**Arbitrage (contrat voulu)** : restaurer une sauvegarde **remplace exactement** le journal par son contenu. **Jamais de fusion implicite.** Ce qui existait avant la restauration est gardé dans une sauvegarde automatique, pour pouvoir revenir en arrière. Une fusion volontaire, si elle existe un jour, sera une action distincte et nommée.

Le test a donc raison : c'est le produit qu'il faut corriger (porteur : Codex, garanties de données).

## 3. Archive de plus de 50 Mo : défaut de l'outil de test

`PathProject` n'a pas de sérialiseur, et l'outil `LargeSportArchive416` le sérialise de façon générique. L'échec précède l'archive : rien n'est appris sur la restauration lourde. À corriger dans l'outil, en sérialisant le format réellement sauvegardé par le produit et non l'objet en mémoire, puis rejouer.

Il faut aussi **vérifier** qu'une vraie sauvegarde de l'application contient bien les chemins adoptés (`heldPath`) dans leur format persistant. Si ce n'est pas le cas, c'est un défaut produit : un chemin adopté ne doit jamais être perdu à la restauration.

## 4. Le reste

Le budget de l'IA en ligne (écriture atomique), les migrations de base 3 à 17 vers 18, la reprise après écriture interrompue et 24 autres cas de données passent. ✔

---

# Verdict de Claude — 2e session S21+ du 03/11 (candidate 11, source `3f45889b`)

Compte rendu : #285 `6605647676`. **34 cas : 32 réussis, 2 échecs**, et aucun des deux échecs n'est un défaut de l'application.

| Sujet | Résultat | Verdict |
| --- | --- | --- |
| **Restauration sans fusion** (défaut de la 1re session) | Corrigé, et les 29 cas de données passent, dont le retour arrière et l'archive automatique altérée | ✔ |
| **Grosse sauvegarde de plus de 50 Mo** | Aller-retour réussi, **et relecture réussie après mort réelle de l'application** (54 Mo, 416 révisions) | ✔ |
| **Carte, première ouverture** | Une vraie carte détaillée (relief, chemins) est visible **au plus tard à 0,9 s**. Cache de 200 Mo bien configuré | ✔ pour l'expérience (moins de 1 s), mais pas encore prouvé automatiquement |
| Carte : échec du test | Le test ne reconnaît qu'un beige uniforme et rejette une vraie carte en couleur | ✖ **outil de test**, pas l'application |
| **Carte, réouverture** | **Pas jouée** (la campagne s'arrête au premier échec) | ⏳ c'est le point décisif, toujours ouvert |
| Parcours AppModel / cinq ambitions | Refus d'admission : le journal de l'application de test n'est pas vide (restes des campagnes précédentes) | ✖ **procédure de test** |

## Décisions

1. **Critère de pixels de la carte.** Une carte est « visible » quand, dans chaque quart de l'écran, au moins 60 % des pixels **diffèrent du fond neutre du moteur** (`#F0EEE5`, tolérance ±3) **et** que l'image n'est pas uniforme (variance de couleur au-dessus d'un seuil calibré sur les PNG de la session 11). Ce critère remplace celui « 80 % de beige `#F2EFE9` ». Il est calibré sur les 46 PNG existants, qui doivent tous passer à partir de l'image 8 environ, et sur les 4 captures de réouverture de la session 1, qui doivent toutes échouer.
2. **Admission du parcours AppModel et des cinq ambitions.** L'application de test D20 est un paquet jetable qui ne contient que des données synthétiques, sur un téléphone de test vide. **Effacer les données de ce seul paquet** (`pm clear com.programmesport.adaptive.d20`) est une étape d'admission autorisée. Elle est consignée dans le reçu, avec le paquet et l'heure. Elle ne touche à aucun autre paquet. La garde du test reste en place : elle vérifie que le journal est vide **après** cette étape.
3. **Prochaine session S21+, dans cet ordre** : carte avec le nouveau critère (ouverture, puis **réouverture après mort**, seuil de 300 ms), puis parcours AppModel, puis **répétition 2 des cinq ambitions** sur appareil.

---

# Verdict de Claude — 3e session S21+ (candidate 16, source `9df40924`)

Compte rendu : #285 `6612370698`. **3 cas : 2 réussis, 1 échec.**

| Sujet | Résultat | Verdict |
| --- | --- | --- |
| **Continuité des ambitions après mort réelle de l'application** | Réussie : journal, conditions et chemins conservés, reprise explicite | ✔ acquis |
| Placement d'une séance (test rapide sur le marathon) | Test vert, mais **aucune séance candidate** : le 10 km de la fixture est ancien et non comparable, donc pas de séance (D-43 : on propose d'abord le test) | ◐ **le produit se comporte bien**, la fixture du test est mal choisie |
| **Carte** | **Aucune tuile** : 0 requête réseau, 21 téléchargements annulés, 45 erreurs du moteur, fond uni pendant 10 s | ✖ à diagnostiquer, voir ci-dessous |

## Carte : probablement une conséquence de l'effacement, pas une régression du code

- **Le code de la carte est identique entre la candidate 12 (18 tuiles reçues) et la candidate 16** (`git diff 7450307f 9df40924` : aucun changement dans `MapLibreRouteRenderer`, le transport ou le cache).
- Entre les deux, il y a eu le `pm clear` d'admission. Il a effacé **l'accord « fond de carte en ligne »** stocké dans l'application. Sans cet accord, `GuardedTileRequest` refuse chaque requête avant le réseau (`MapLoadCenter.consentAbsent()`, `MapLibreRouteRenderer.kt:256`). Ça donne exactement 0 requête, des annulations et des erreurs du moteur.
- **À vérifier en premier** (Codex Test Local, sans changer le code) : lire `MapLoadCenter` ou le reçu pour voir si l'état « accord absent » est levé. Si oui, la fixture de carte doit **donner l'accord explicitement** avant la mesure, comme le ferait une personne, puis on rejoue.
- **Point d'expérience révélé, quelle que soit la cause** : sans accord, la carte reste un fond uni **sans rien dire**. C'est un défaut d'écran. **Règle** : quand le fond en ligne n'est pas autorisé, la carte affiche en clair « Fond de carte en ligne désactivé » avec le bouton « Autoriser » ; jamais un fond vide muet. À vérifier aussi chez le propriétaire : si son accord avait été perdu sur le S25+, ce serait une cause possible de son écran vide.

## Placement : décision

La fixture du test rapide de placement ajoute un **10 km synthétique récent et comparable** (moins de 28 jours, même protocole). Le marathon a alors des séances candidates, et le placement P4 est réellement exécuté. Le produit ne change pas : sans référence récente, il propose d'abord le test, ce qui est le bon comportement.

## Ordre de la prochaine session

1. Carte avec l'accord donné explicitement par la fixture : ouverture, suivi, réouverture après mort.
2. Placement avec la fixture corrigée.

---

# Verdict de Claude — 4e session S21+ (source `7a434f8f`, carte vectorielle D-47)

Compte rendu : #285 `6624898653`. **6 cas : 1 réussi, 5 échecs.**

| Sujet | Constat | Nature | Verdict et suite |
| --- | --- | --- | --- |
| Clés chiffrées (KeyInfo v2) | 3 clés dans le TEE | — | ✔ |
| **Carte vectorielle, ouverture** | Fond OpenFreeMap vectoriel visible à **1,32 s** (encore neutre avec « chargement » à 1,09 s), 34 HTTP 200 | Outil de test (critère calibré raster) **et** léger dépassement du seuil | ◐ La carte vectorielle **marche sur l'appareil**. Le critère de pixels doit être recalibré sur le style vectoriel (mêmes règles : différent du fond, non uniforme). **1,32 s dépasse l'objectif de 1 s** pour une première ouverture à froid : à surveiller. La réouverture (cache) reste **le** test décisif, toujours non joué. |
| **32 captures de style** | 0/32 : `MapLibreConfigurationException` à la création de la carte | Probablement le harnais de capture (la carte du produit s'affiche, elle) | ✖ À corriger côté collecteur. Rejouer sur la paire `0e731ff1` (D-48 inclus), seules captures valables pour le visa. |
| **Placement P4 (marathon)** | Le 10 km récent est reconnu dans la projection de contrôle, mais la scène réellement adoptée affiche la référence « inconnue » et 0 séance | **Défaut produit probable** | ✖ La référence se perd entre la projection et l'ambition adoptée (sélection de protocole, configuration ou révision C3). À diagnostiquer et corriger : une personne avec un 10 km récent doit se voir proposer des séances marathon. |
| **Corps numérique (C14)** | Aucune hiérarchie Compose trouvée, fermeture de l'Activity | **À qualifier : plantage possible** | ✖ Lire le logcat de cette exécution. S'il y a un plantage de l'écran Corps, c'est un défaut produit prioritaire. Sinon, corriger le collecteur. |
| **Chapitres (C18), ordre** | Attendu 2021→2025, reçu 2026→2021 | **Décision manquante** | Décision : la galerie des chapitres va **du plus récent au plus ancien**, année en cours comprise. C'est le produit qui a raison : le test s'aligne. |
| **Chapitres (C18), lecture de 10 000 activités** | 584 à 605 ms (objectif 250 ms) | Performance | ✖ Objectif maintenu : l'écran s'ouvre tout de suite, avec les chapitres déjà connus, puis complète. Agrégats par année précalculés et mis à jour au fil de l'eau, pas de relecture complète à chaque ouverture. |

## Ordre de la prochaine session (paire `0e731ff1`)

1. Carte : ouverture avec le critère recalibré pour le vectoriel, puis **réouverture après mort** (< 300 ms, depuis le cache de 500 Mo).
2. Placement P4 après correction.
3. Corps C14 : diagnostic du logcat d'abord.
4. Les 32 captures de style.
5. Chapitres C18 : ordre aligné et lecture.

# Verdict de Claude — 5e session S21+ (source `360724be`)

Reçu : #285 `6629307563`. Six JUnit : 4 réussis, 2 en échec. KeyInfo v2 est acquis et n'est pas rejoué.

| Sujet | Mesure | Verdict |
|---|---|---|
| **Carte, suivi** | première image vectorielle à 970 ms, suivi de 60 s, cinq déplacements et trois zooms | ✔ **Acquis.** L'objectif de 1 s est tenu, de justesse : il faut le garder sous surveillance. |
| **Carte, référence de réouverture** | témoin conforme (48 éléments), mais caméra au zoom 14 au lieu de 15 | ✖ **Défaut à qualifier avant tout.** La règle produit : **une carte rouverte reprend exactement la dernière caméra** (centre, zoom, orientation). Si l'application a ramené le zoom à 14, c'est un défaut du produit, à corriger dans la restauration de caméra. Si c'est le test qui a posé le zoom 14, on aligne le test. Dans les deux cas, la référence et la lecture après la mort du processus utilisent le même cadrage. La réouverture en moins de 300 ms reste le test décisif. |
| **P4, marathon** | hors ligne, reçu `D49_unknown_marathon_existing_endurance_no_specific`, réouverture exacte | ✔ **Acquis.** D-49 se comporte comme prévu sur l'appareil. |
| **C14, Corps numérique** | scène 733 ms (cible 150), couche 223 ms (cible 250), région 759 ms (cible 100) | La couche est **acquise**. La scène et la région sont **5 à 8 fois trop lentes**. Les cibles sont maintenues. Décision : une première image immédiate avec ce qui est déjà connu (silhouette, zones), puis le détail en fondu. Le calcul de la région se fait hors du fil principal et reste en cache. On mesure l'action jusqu'à la première image utile. |
| **CW076, 32 captures** | collecte complète, intégrité vérifiée | **Visa en attente.** Les PNG sont restés sur le PC Windows. Il faut publier l'archive `a4f76214…` (ou les 32 images et le manifeste) dans `docs/evidence/` pour que Claude rende son visa. Rien n'est validé d'ici là. |
| **C18, chapitres** | galerie juste (6 années, 61 mois, 300 signatures), 421 rapports d'images, aucun perdu ; arrêt au retrait de l'écouteur `FrameMetrics` ; 10 000 activités en ≈ 610 ms | ✖ **Défaut du test**, pas du produit : un retrait sans enregistrement préalable. On corrige et on rejoue pour obtenir les images par seconde. La lecture reste **2,4 fois au-dessus des 250 ms** : ce qui a été décidé en 4e session s'applique (agrégats précalculés, ouverture immédiate). L'optimisation hôte en cours (37 → 22 ms) doit être confirmée sur l'appareil. |

## Ordre de la prochaine session

1. Carte : référence puis réouverture après la mort du processus, même cadrage.
2. C18 : test corrigé, images par seconde et lecture de 10 000 activités.
3. C14 : première image immédiate, à remesurer.
4. Visa CW076, dès que les images sont publiées (sans attendre le téléphone).

# Verdict de Claude — 6e session S21+ (source `83415aad`)

Reçu : #285 `6633950724`.

| Sujet | Mesure | Verdict |
|---|---|---|
| **C18, chapitres** | 10 000 activités lues en 163 ms (143 à 155 ms en répétition), 12 gestes, 430 rapports d'images, aucun perdu | ✔ **Acquis.** L'objectif de 250 ms est tenu avec de la marge. Il reste à mesurer les images par seconde au glisser (60 visées) lors d'une prochaine collecte, sans session dédiée. |
| **Carte, référence de réouverture** | première capture demandée à 1 088 ms, premier fond visible à 1 551 ms | ✖ **Régression de l'ouverture à froid.** La session 5 affichait le fond à 970 ms ; la restauration de la dernière caméra l'a fait reculer de 0,6 s. Règle : **restaurer la caméra ne doit jamais retarder la première image.** La lecture chiffrée de la caméra (quelques octets) se fait en parallèle de la préparation de l'activité, ou la carte démarre sur la caméra lue si elle est prête, sinon sur la position connue, puis se recale sans saut visible. L'objectif reste 1 s pour l'ouverture à froid et 300 ms pour la réouverture. |

## Ordre de la prochaine session
1. Carte : ouverture à froid sous 1 s avec la caméra restaurée, puis réouverture après la mort du processus sous 300 ms.
2. Les 8 captures et les 2 bandeaux de CW081, si leur source est prête.

# Verdict de Claude — 7e session S21+ (source `980fd149`)
Ouverture à froid ✔ 847 ms, caméra exacte restaurée ✔. Réouverture après la mort du processus à 998 ms : sous le nouveau seuil de 1 s (D-50), donc ✔ *sous réserve*. Elle a tout retéléchargé (0 HTTP 304), ce qui est un défaut de cache à corriger (D-50 §3). Prochaine session : réouverture après la mort du processus en mode avion, retour à chaud à 300 ms, puis les 8 captures et les 2 bandeaux de CW081.

# Verdict de Claude — 9e session S21+ (source `f220864f`)

Reçu : #285 `6643049378`. **Régression bloquante du produit, pas un échec de mesure.** La carte ne se crée plus : MapView trouvée à 313 ms, mais `getMapAsync` ne répond jamais (`map_async_ready=0`), et le test s'arrête au bout de 66 s. Sur `02a9f791`, la même référence passait en 915 ms. Le correctif de cache n'a donc pas pu être jugé.

**Une carte qui ne s'affiche pas bloque la V1.** C'est la priorité de la carte, avant le hors ligne.

Pistes, dans l'ordre (les seuls changements de code de la carte entre `02a9f791` et `f220864f`) :
1. `NativeMapLocalResourceAccess` (`421fc44c`) : il force l'état réseau du SDK (`setConnected`) sous `@Synchronized` pendant la création de la vue. Un rappel du SDK qui revient dans ce verrou, ou un appel hors du fil principal, peut bloquer l'initialisation.
2. `NativeMapLifecycle.disposeOwnedResources` et la fermeture des propriétaires natifs (`f220864f`) : une vue précédente détruite alors que la nouvelle s'initialise.
3. `MapLibreSdkTileTransport` / `MapLibreRouteRenderer` : transport remplacé avant `getMapAsync`.

Règles :
- **Bisection sur l'émulateur, sans le téléphone** (01827 → f220, 8 commits). Un test qui ouvre la carte et attend `getMapAsync` en moins de 5 s doit échouer avant la correction et passer après.
- Le correctif ne change aucun critère de D-50 : caméra privée, confidentialité, politique HTTP.
- Ensuite seulement, nouvelle paire et banc : référence, puis lecteur en mode avion.
- Le banc n'est pas disponible le 05/11. Cette correction se fait et se qualifie sur l'hôte et l'émulateur pendant ce temps.

# Verdict de Claude — 10e session S21+ (mise à niveau `fb683961` → `60991302`)

Reçu : #347. Mise à niveau sans effacement réussie.

- **Réouverture en ligne : 707 ms** ✔ (moins de 1 s).
- **Réouverture en mode avion, nouveau processus, 0 requête HTTP : 623 ms** ✔. Le cache disque est branché : D-50 §3 est atteint.
- Le plantage MapLibre ne s'est pas reproduit, et la carte s'ouvre de nouveau sur l'appareil. La régression f220 est levée.

**D-50 est acquis** sur le S21+, avec le retour à chaud déjà acquis à 89 ms. Pour la carte, il reste en V1 : les 8 captures et les 2 bandeaux de CW081, et le message D-52 en cas d'échec. La file D-53 passe donc à la fin de sortie sans confirmation, puis au Corps numérique (C14).
