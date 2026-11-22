# C7 dans Jour et Fil — réception ciblée

Jour propose de relire un chemin depuis un fait actuel sourcé ou une mise en sécurité. Le Fil montre les décisions réellement confirmées : première adoption, chemin révisé, conservé ou relu. « Voir le chemin » ouvre la vraie carte C7 de cette ambition ; fermer la carte conserve l’onglet et la période.

Les lignes sont reconstruites depuis `Repository.readAmbitionPath` et son historique canonique survivant. Une édition de notes ne les duplique pas ; une annulation retire la décision annulée. Aucun événement `Activity`, volume sportif, consentement, stockage ou appel IA supplémentaire. Une adoption ancienne reste sélectionnable sans être attribuée au sport ou à une archive Santé antérieure à son origine réelle.

## Source et visa

- Projection initiale : `ba10b8b17a71774faebfa84538ead70650aafe93`.
- Hunk Main/AppModel propriétaire C3 : `769aad16691c8c0f459914160ffa026493904ca8`, reçu en `6aa9d9fa0`.
- Raccord utilisateur : `1c88ede1e7311ddbe15109aacf482dcf0066e6a3`.
- Treize reformulations CW045 : `fb61ea3402e96a5db54b6797f6f9cf4854ef5243` ; état et sources internes conservés, ligne sans source consultable masquée uniquement dans la présentation.
- Run réussi sur `135d3e6933c27fc72dc9e48a05557e92337ae9a0`. La convergence documentaire `359942ae8b49a37d4b5c2f8c83630f9c80fa428a` a ensuite été reçue intégralement ; les sources Kotlin sont identiques au run réussi.
- Visa Claude accordé avec reformulations, toutes appliquées : CW045, `0e42f4da7f5a669484ad4641b308868f2f261a89`. Aucun code ou appel à CheminVoice importé. Revue readonly C3 des hunks de présentation : aucun blocker logique identifié.

## Vérification exécutée

**10 cas distincts verts, zéro échec, erreur ou ignoré**, vérification stricte, SDK Samsung officiel obligatoire, Java 17 / tests Java 21, Gradle 9.6, un worker, verrou `flock /tmp/experience2027-gradle.lock`. Durée du run : 2 min 40 s. Commande exacte dans [WIP.md](WIP.md).

| Classe | Cas | Résultat |
| --- | ---: | --- |
| AmbitionPathTimelineTest | 3 | Origine ancienne accessible ; volumes et origine Santé inchangés ; frontières exactes et dates invalides/futures |
| AmbitionPathFeedScenesTest | 3 | Ordre canonique, idempotence, historique survivant |
| AmbitionPathFeed2027Test | 2 | Textes CW045 à 360 dp / 200 %, erreur interne conservée sans ligne visible, vraie destination |
| AmbitionPathTimeline2027Test | 1 | Vraie lentille Fil à 360 dp / 200 %, décision ancienne sans activité inventée |
| AmbitionPathFeedApplicationJourneyTest | 1 | MainActivity réelle, deux ambitions, adoption P4 → Fil → Voir l’ambition exacte → retour → notice Jour liée au budget → P4 révision → Fil → annulation |

Le parcours Main vérifie l’absence d’écriture lors de la préparation, la disparition de la décision annulée, la conservation des activités/tests/sessions/douleurs et des conversations, ainsi que le budget actuel après annulation du seul chemin. SQLite et gestes UI réels sous Robolectric ; seules les données de départ sont SYNTHETIC.

Les cinq XML exacts, leurs empreintes, les sources Kotlin et le terminal sont dans `cw045-green/`. Les dix preuves initiales restent conservées dans `components-reused/` comme historique ; leurs cinq cas de présentation/scènes ont été requalifiés après CW045. Aucun double comptage de ces exécutions.

## Contre-épreuve et blocage conservés

- `origin-red/` : échec réel initial, une adoption ancienne seule n’est pas sélectionnable. Le même test passe après le hunk d’origine documentaire. Aucun autre rouge produit revendiqué.
- `cw045-configuration-failure/` : premier essai bloqué avant les tests, création du probe Java impossible avec 144 Mo disponibles. Après récupération d’espace et probe réussi, la même sélection a passé. Cet essai n’est ni un test rouge produit ni un vert.

Aucune suite générale, APK utilisateur, fusion dans main ou qualification Android physique. Le raccord des nouvelles références de #314 reste une réception distincte après qualification et adoption de cette phase ; l’API actuelle les refuse sans remplacer leurs références.
