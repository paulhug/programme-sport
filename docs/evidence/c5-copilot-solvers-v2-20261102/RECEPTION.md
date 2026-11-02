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

## Qualification : une seule passe

**16 méthodes distinctes vertes, zéro échec/erreur/ignoré**, BUILD SUCCESSFUL en **1 min 7 s** :

- PersonalHyroxChainTest : 7 ;
- BrickProgramsBudgetTest : 8 ;
- BrickUnequalBudgetReceptionTest : 1.

[RESULTAT.json](RESULTAT.json) énumère les méthodes et les trois XML exacts ;
[XML-SHA256SUMS](XML-SHA256SUMS) et [SOURCE-SHA256SUMS](SOURCE-SHA256SUMS) fixent les artefacts
et cinq fichiers source. Aucun autre test, suite générale ou ancien replay n'a été exécuté.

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

HYROX `8ffe07476` corrige ses fixtures : trois activités HYROX réelles fournissent l'exposition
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
Les PR d'origine #324/#326 restent les sources à recevoir ; aucune PR doublon ni merge concurrent.
