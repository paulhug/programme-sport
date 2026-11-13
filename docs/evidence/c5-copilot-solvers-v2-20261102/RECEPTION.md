# Réception ciblée des composants Copilot HYROX / Brick — seconde source

Base centrale : `8ca027c3b9e69be1e3edd549d568e7ca93cced64` (inclut #339).
HEADs originaux vérifiés avant assemblage :

- #324 : `8ffe0747654bc7c98ead7aa043a712c1e32b512d`.
- #326 : `42b2ece25983c1110e859bbc32be0cc4a855e1ba`.

Source testée : `000a6c080`, branche isolée `codex/c5-copilot-solvers-reception-v2-20261102`.
Les six commits source authentiques sont reçus en `b3c2fadf7`, `e2926a893`, `ad6e5246d`,
`23b464701`, `f13466747`, `a95867f29`. Les deux solveurs et leurs deux classes de test sont
**byte-identiques** aux HEADs originaux respectifs (`git diff --exit-code` vérifié).
Aucun fichier propriétaire n'a été corrigé par Codex.

**Qualification finale : 17 méthodes distinctes vertes, zéro ignoré** : seize dans la première passe ci-dessous, puis un seul contrôle exact de transport demandé par Root. Aucun rejeu des seize premiers. [Manifeste final](QUALIFIED-METHODS.json).

## Première qualification : seize cas, une seule passe

**16 méthodes distinctes vertes, zéro échec/erreur/ignoré**, BUILD SUCCESSFUL en **1 min 7 s** :

- PersonalHyroxChainTest : 7 ;
- BrickProgramsBudgetTest : 8 ;
- BrickUnequalBudgetReceptionTest : 1.

[RESULTAT.json](RESULTAT.json) énumère les méthodes et les trois XML exacts ;
[XML-SHA256SUMS](XML-SHA256SUMS) et [SOURCE-SHA256SUMS](SOURCE-SHA256SUMS) fixent les artefacts
et cinq fichiers source. Cette première passe ne contient aucun autre test, suite générale ou ancien replay.

Commande :

```sh
flock /tmp/experience2027-gradle.lock bash /tmp/c5-copilot-solvers-v2-run.sh
```

Le [script ciblé](run-targeted.sh), [wrapper exact](gradle-wrapper.sh),
[réglage mémoire](test-memory.init.gradle) et [terminal intégral](run01/gradle-output.txt)
sont conservés. Préflight disque sous le même verrou : **2 680 315 904 octets libres**,
seuil 1,5 GiB franchi ; Gradle 1,5 GiB, test 1 GiB, un worker/fork, Java 17 / tests Java 21,
vérification stricte et configuration exigeant le SDK Samsung officiel.

## Ce que la nouvelle source corrige

HYROX `8ffe07476` corrige ses fixtures : trois activités HYROX observées du fixture fournissent l'exposition
hybride attendue, sans séries/charges réalisées inventées. Les prescriptions restent celles du
solveur et du validateur existants. Le nouveau cas vérifie expressément que la station chargée
reste refusée sans exposition pertinente. Aucune garde de récupération n'est affaiblie.
L'API `HyroxPrograms.build/explain(..., sequence: List<String>? = null)` garde sa compatibilité
par défaut et respecte l'ordre demandé, avec refus des stations/matériels/charges non admissibles.
Les transitions restent inconnues ; aucune équivalence HYROX officielle n'est revendiquée.

Brick `42b2ece25` refuse explicitement la chaîne entière si l'allocation finale descend sous
300 secondes pour une phase. Cela lève le défaut réel précédent **950 s vélo / 190 s course**.
Le solveur n'a pas été remplacé par un autre allocateur.

La contre-épreuve indépendante historique est conservée avec une seule adaptation contractuelle :
**un plan doit garder toutes les phases, le budget complet et au moins 300 s par phase, ou
retourner le refus explicite sans plan ni session**. L'ancien test exigeait un plan non nul
pour exposer le défaut ; le refus est une issue autorisée dès le relais initial. Ce même refus
est couvert par la nouvelle méthode du propriétaire, également verte. Aucun autre blocage
ou retrait silencieux de phase ne rend la contre-épreuve verte.

## Continuité des preuves et limites

Les sept artefacts de la quarantaine `614af0d497359b5fd1f94619db4203bc8244d7ef` sont réutilisés
**sans modification** sous `previous/` : ancienne réception, 4 rouges HYROX de fixtures, ancien
Brick sept passes et rouge indépendant 950/190. [PREVIOUS.json](PREVIOUS.json) fixe leurs SHA-256.
Leur ancien verdict est historique : leurs passes ne s'ajoutent pas aux seize méthodes actuelles.

Réception de composants moteur seulement. Aucun fichier Methods, Route, partagé ou pack modifié ;
aucune nouvelle activation C4/D35, révision de journal, C3, hôte, permission, Santé ou IA revendiquée.
En particulier, le Goal temporaire neutre des profils déclaratifs n'est pas enrichi d'une qualité
hybride pour faire apparaître une prescription chargée. Le futur raccord doit conserver ses
refus et la provenance réelle. Aucun test Android physique, APK, mort de processus ou Galaxy.
Réception finale groupée en une seule PR : quatre fichiers Copilot exacts, deux contre-épreuves
Codex et les dix-sept preuves, base centrale 8ca. Les branches source #324/#326 restent préservées ;
Root garde la réception et la fermeture des PR originales après contrôle. Aucun merge concurrent.

## Contrôle supplémentaire demandé : les doses exactes ne sont pas remplacées par Validator

Le remplacement des anciennes assertions numériques par `UNSPECIFIED` / `Validator` ne
prouvait pas, à lui seul, le transport des doses. La lecture de la production donne précisément :

- `sets = if (recovery.blocksHardWork) 2 else 3` ;
- répétitions = dernière exposition fiable, sinon **10** hors carry ;
- durée carry = dernière exposition fiable, sinon **45 s** ;
- repos = **75 s**.

Aucun `applyCaps`, `applyTime` ou plafonnement `coachMaxMinutes` n'intervient dans cette
frontière `HyroxPrograms.explain`. Dans l'ancien fixture, seule l'attente **3 séries** était
fausse : l'absence d'exposition hybride imposait **2**. Les stations chargées farmer et wall-ball
étaient refusées avant d'atteindre leurs assertions de dose. Les valeurs 10 répétitions,
45 secondes et 75 secondes n'étaient donc pas devenues fausses. Après correction du fixture,
les valeurs exactes restent attendues : les trois activités HYROX observées n'ont aucune série
de station, donc aucune dose de station réalisée ni progression n'est fabriquée.

Une méthode indépendante **PersonalHyroxPrescriptionReceptionTest** ancre désormais ces
valeurs pour les trois stations, puis compare explicitement chaque champ dose, durée, repos,
charge, distance, côté, tempo, RIR et allure du Plan à sa Prescription. HyroxChain ne stocke pas
de nouvelles doses : ses IDs résolvent exactement la liste entière des Steps d'origine, dans
l'ordre, et ses allures de course conservent leurs bases typées. Le JSON du Plan reste identique
après ces lectures et les transitions restent sans durée inventée.

**Un seul cas supplémentaire vert, 0 échec/erreur/ignoré, BUILD SUCCESSFUL en 40 s**, source
`82960914eb72ad4c9503d5ac21c2b986eaa907bf` (test seul, aucun solveur modifié). Il contient trois
variantes de station, comptées comme **une méthode**, non trois. Les seize précédentes ne sont
pas rejouées. [XML exact](transport/TEST-com.programmesport.PersonalHyroxPrescriptionReceptionTest.xml),
[terminal](transport/gradle-output.txt), [source](transport/SOURCE-SHA256SUMS) et
[commande sous le même flock](transport/run-targeted.sh) sont conservés.
