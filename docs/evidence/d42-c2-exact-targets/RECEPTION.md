# D42 — compréhension exacte, lot C2

Base : `d09f5c2d9655e51305a366b4c208616d150b6c5c`, HEAD distant vérifié avant
correction. Décision lue : Claude `e9038a721b7c398244516dde243ea69192b700e3`,
`VERDICT-REPETITION-1.md` / CW062. Les sources C2 seules sont modifiées :
AmbitionUnderstanding, AmbitionMagnitudes et commentaire de provenance
AmbitionSpec. Aucun corpus, première mesure aveugle, RunGoals, journal canonique,
adaptateur C4, modèle/transport IA, hôte ou moteur n'est modifié.

« Une minute » et « une minute trente » sont des durées explicites lexicalisées,
pas un niveau mesuré. Les écritures numériques compactes étaient déjà lues.
La garde de l'apnée reste inchangée. Le kitesurf demande l'endurance de préhension,
et conserve équilibre, école, sécurité et technique accompagnée.

Les noms 5k/10k/semi-marathon/marathon portent exactement 5/10/21.1/42.195 km,
avec leur citation originale. Les valeurs numériques dites restent prioritaires :
21 et 42 km ne sont pas arrondis vers un format officiel. Les distances à point
ou virgule sont reconnues comme route. Un chrono explicite reste le chrono visé.
Les usages non routiers testés (natation/danse/films), les mots composés sans
rapport et les durées lexicales non prises en charge gardent l'inconnu.

## Contre-épreuves conservées

- `red/` : 8 tests, 7 échecs. Un échec de fixture associait « qualifié » au motif
  de classement historique `qualif` ; ce défaut distinct n'a pas été corrigé.
- `red-isolated/` : même classe, « apnée encadrée » sans ce mot parasite,
  **8 tests, 6 échecs réels** avant toute correction de production. Les écritures
  compactes sont vertes avant correction ; leur lecture n'est pas revendiquée
  comme un nouveau gain.
- `green10/` : dix cas verts après correction (dont garde de refus et contexte
  fermé). Une frontière supplémentaire d'unité non reconnue est ensuite vérifiée
  avant finalisation ; ce premier vert n'est pas présenté comme preuve du final.

Toutes commandes Gradle passent sous `flock /tmp/experience2027-gradle.lock`,
Java17/Gradle9.6, testJava21 existant, vérification de dépendances stricte,
un worker. Commande de classe :

```
flock /tmp/experience2027-gradle.lock /tmp/d42-c2-gradle.sh :engine-core:test --tests com.programmesport.chemin.AmbitionD42UnderstandingTest
```

Le wrapper local ne fait que fixer les chemins existants du toolchain/SDK/cache
et l'init-script de test. Le premier essai sandbox n'a pas démarré Gradle
(wildcard IP local indisponible) ; les runs effectifs utilisent les sockets locales
autorisées. Aucun test Android, corpus général, IA, PC Windows ou dispositif
physique n'est exécuté. L'ancien invariant textuel de corpus sur les chiffres
n'est pas réécrit ni rejoué : D42 autorise désormais ces normalisations nommées.

## Qualification finale

- `red-unknown-unit/` : une contre-épreuve ciblée échoue réellement avant le
  dernier fix : « marathon de 30 miles » recevait 42.195 km. La quantité explicite
  avec unité non reconnue après « de » bloque désormais le défaut nommé ; aucune
  conversion d'unité n'est improvisée.
- `final/` : **11/11 tests verts**, 0 ignoré, 0 erreur, 43 s. Même commande de
  classe ci-dessus ; `run-gradle.sh` conserve le wrapper exact. Il n'y a pas
  d'addition des cas répétés. Sources/test/rapport XML finaux épinglés par
  `SHA256SUMS.json`.

Limites : aucun gain de capacité personnelle, dose ou sceau C4 n'est revendiqué
par cette qualification C2. Le raccord C4 D42 et la répétition applicative des cinq
ambitions sont des livraisons distinctes. Le détecteur historique `qualif` n'est
pas modifié ; le corpus historique/aveugle n'est ni réécrit ni rejoué.
