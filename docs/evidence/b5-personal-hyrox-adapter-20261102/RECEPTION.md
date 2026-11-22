# B5 — une vraie chaîne personnelle HYROX depuis sa source canonique

Base assemblée : convergence `00604e9b9a5b9fd5dc9fc685d44011b29a00622a` (#343 reçu), puis
source B5 finale `ffbff414f11cf5a546dc4e5965df1ff508a6d9b7` (#314). Merge local `0e3a1460f`.
Après réception de #314 dans la convergence, le merge d'ascendance `41c9ee83f` ne change
**aucun fichier** : son arbre de base est identique à l'assemblage qualifié (diff vérifié).

## Défaut observé avant correction

Une source `ambition_configuration` valide décrit `run→burpee→run`. Le vrai solveur accepte
cette séquence, mais l'ancien adaptateur appelait le parcours par défaut puis rejetait l'ordre
différent. La [contre-épreuve rouge](red/TEST-com.programmesport.chemin.c5.PersonalHyroxDeclarationAdapterTest.xml)
atteint exactement l'assertion : plan personnel valide attendu, offre vide réelle et raison
« Le vrai solveur ne produit pas exactement la chaîne… ». Aucune qualité hybride n'a été
ajoutée : le paramètre Goal local reste neutre, avec la prudence existante (deux séries au
poids du corps sans exposition pertinente).

La même passe avant patch a **réellement produit et capturé un Held v1 valide**, avec ses
cinquante têtes de référence. Le générateur préchangement est conservé dans
[prechange-test-source.txt](red/prechange-test-source.txt) ; l'adaptateur avant modification
est également archivé. La fixture de compatibilité `engine-core/src/test/resources/chemin/hyrox-held-v1.json`
est identique à la capture originale : 112 040 octets, SHA-256
`538fd730d8152f92eed19b4154ac593e1f2ef3f7da180334cfbf76269753ea80`.
Aucun champ `methodVersion` n'a été fabriqué ou remplacé pour simuler le passé.

## Raccord et version bornés

- Seul HYROX passe désormais `sequence` à l'API Copilot qualifiée. La vérification de l'ordre
  rendu reste en place. Aucun plan n'est raccourci, réécrit ou substitué.
- Méthode HYROX : `d35-c5-personal-hyrox-v2`, constante distincte. Les autres méthodes D35
  restent `d35-c5-declarations-v1`, vérifiées sur les véritables offres BRICK, BURPEE et SCHOOL.
- La déclaration et sa référence restent en **version 1** : forme, identité et sens inchangés,
  aucune migration de source ou de Held.
- `heads`, `resolve`, `inputsAdmitted` et `options` restent **byte-identiques** à C3 finale
  (`66b8c43de349bdda5afd796a79c4565d456d0263ef211042fee46ba16fdc9123`).
  [FROZEN-SOURCE.json](FROZEN-SOURCE.json) fixe cette preuve.
- Deux oracles existants utilisent la véritable API personnelle parce que les IDs de plan
  changent. Le test nommé du périmètre porte maintenant la vraie séquence personnelle.
  L'ancien refus de cette séquence est remplacé par SkiErg réellement non pris en charge,
  vérifié aussi dans le vrai solveur et le validateur de déclaration.

## Qualification de l'adaptateur

**17 méthodes distinctes vertes, zéro ignoré** : 12 de `D35CanonicalDeclarationsTest` et 5
nouvelles de `PersonalHyroxDeclarationAdapterTest`. Ce sont les tests de l'adaptateur :
**les dix-sept méthodes Copilot de #343 ne sont pas rejouées ou additionnées ici**.
[RESULTAT.json](RESULTAT.json) énumère chaque succès et son XML exact.

La première passe après correction termine en 58 s avec seize succès et un échec de fixture :
le journal refuse correctement un budget de 1 min (minimum canonique : 5 min). Le produit
reste inchangé ; ce seul fixture passe à 5 min et ce seul cas est rejoué vert en **42 s**.
Les XML mixtes sont conservés intacts dans `run01/`, le dernier succès dans `run02/`.

Les cas vérifient :

- source canonique validée par Journal, choix exact depuis le catalogue, offre authentique,
  puis Plan complet **et JSON identiques** à `HyroxPrograms.build(..., sequence)` ;
- vraie référence structurée dans le Goal adopté, source metadata seule (aucun Goal parasite),
  C4 réel, candidats sans date, critiques de prescription/structure, Held et facts roundtrip exacts ;
- récupération : chaîne chargée refusée sans exposition pertinente malgré haltères confirmés
  à 12 kg ; douleur active : refus ; budget canonique 5 min : refus du plan entier, sans réduction ;
- amendement et tombstone canoniques : ancienne référence du Goal inchangée, sélection périmée
  refusée, aucune résolution silencieuse vers une nouvelle source ;
- ancien Held v1 lisible et inchangé, refusé comme prescription fraîche ; nouvelle projection v2,
  proposition C7 **RECOMPOSE**, ancien document conservé, `needsConfirmation=true`, `writes=false`.
  Aucun fait sportif ni progrès de capacité n'est créé.

Source production qualifiée : `7c5f6a37c4d3578359eab46680a3bed0b709353c`.
Dernier delta de test seul : `54c2f5d2ec451ae40a32eca3291f76310822d0cd`.
Les [empreintes source](SOURCE-SHA256SUMS) et [XML](XML-SHA256SUMS) sont jointes.

## Commandes et limites

Chaque script est exécuté par `flock /tmp/experience2027-gradle.lock`, avec préflight 1,5 GiB
sous verrou, un worker/fork, dépendances strictes, SDK officiel exigé, Gradle 1,5 GiB / test
1 GiB, Java 17 / tests Java 21. Les scripts et terminaux exacts sont joints à chaque étape :

```sh
flock /tmp/experience2027-gradle.lock bash /tmp/b5-personal-hyrox-red-run.sh
flock /tmp/experience2027-gradle.lock bash /tmp/b5-personal-hyrox-green-run.sh
flock /tmp/experience2027-gradle.lock bash /tmp/b5-personal-hyrox-budget-run.sh
```

Aucun solveur HYROX/Brick, PathMethods, Composer, Critic, Main/AppModel, pack, C2 ou règle
BURPEE/natation modifié. Les dépendances de #314 sont reçues authentiquement ; la PR fonctionnelle
ne porte que l'adaptateur HYROX, sa version spécifique, les tests et preuves.
Qualification moteur JVM ; aucun parcours matériel, APK, permission, modèle IA, écriture P4
ou lecture Santé ajouté. Le stockage et les hôtes B5 restent ceux déjà qualifiés de C3.
