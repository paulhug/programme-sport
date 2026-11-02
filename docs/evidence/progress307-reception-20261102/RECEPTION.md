# PR307 — réception REFUSÉE sur ad74, contre-preuves WIP

Source GLM inchangée : `ad74bcedbe9f50ed6000724b1accacbad5408dfb`, parent `81c517784b1d69eee677d49dfa925ea463b1e561`. Delta exact6fichiers/+657 reçu sans conflit dans UN arbre candidat `359942ae8b49a37d4b5c2f8c83630f9c80fa428a`. Aucun MainActivity/AppModel ni moteur GLM corrigé. SOURCE-RECEIPT.json donne les blobs/empreintes de chaque fichier reçu ; la branche d'auteur n'a pas été modifiée.

## Contrat et résultat

Mandat réel : https://github.com/paulhug/programme-sport/issues/299. A demande une projection des vérités canoniques C3/SelfModel, sans créer une nouvelle éligibilité ; B impose preuves sources ouvrables ou indisponibilité précise, direction/unité exactes, et conservation à la navigation ; C demande un parcours réel après retour, pas un callback booléen.

Le raccord visible annoncé est effectivement minimal : Progress2027 ajoute l'entrée et ExerciseProgressScreen ajoute la section. Toutefois la projection ne lit pas C3 : factsFor redéfinit version/conditions/respect, réétiquette la métrique du test et admet des faits que C3 garde inconnus. C'est bloquant pour A et la vérité de B ; l'exécution des3tests UI standalone ne peut pas lever ces défauts.

Qualification ciblée réelle sous flock, offline, dependency-verification=strict,1worker :

- 5tests purs GLM AmbitionCapacityFactsTest :5verts,0skip, XML conservé run2.
- 3contre-preuves pures contre le VRAI C3 (CheminProjector.capacities/SelfModel) :3rouges de contrat. La précondition canonique value=null passe, puis la projection GLM renvoie current=CapacityFact, donc un test MEASURED/COMPARABLE.
- Aucun557global, aucun23ancien, aucun test UI, aucun APK ni natif rejoué. Les3UI et555/557 restent des déclarations de l'auteur sans XML/hash fourni dans la livraison6fichiers. On ne les présente pas comme une preuve vérifiée.

Historique honnête : le premier lancement ne compile pas à cause de NOTRE helper (MethodOffer.value inexistant), zéro test exécuté. Au lancement suivant les5GLM et2contrepreuves hang sont verts/rouges attendus, mais la troisième fixture manuelle avait un attempt non nul non conforme à Journal ; elle échoue avant assertion. Cette seule fixture est corrigée sur le modèle EXISTANT AmbitionMeasuredMethodsTest (attempt=null) ; SEUL le cas descente est rejoué et devient rouge sur l'assertion métier. Tous ces rouges/erreurs restent conservés ; aucune erreur de harnais n'est attribuée à GLM.

## Trois défauts reproduits, source inchangée

Classe `com.programmesport.experience.progress.AmbitionCapacityFactsReceptionCounterTest` :

1. `aFreeContextHangCannotBecomeMeasuredWhenCanonicalC3RejectsIt` : hang context=free, test par ailleurs structuré ; C3 value=null, GLM current non nul (run2 XML).
2. `aFutureHangCannotBecomeMeasuredWhenCanonicalC3RejectsIt` : timestamp futur, autres conditions identiques ; C3 value=null, GLM current non nul (run2 XML).
3. `continuousRunningPrerequisiteCannotMeasureEccentricTolerance` : vrai test manuel run_continuous_minutes, vrai contrat D35Downhill, journal valide et projet C4 réel ; C3 n'a aucune valeur de tolérance excentrique, GLM réétiquette la valeur60minutes comme downhill_exposure_seconds et la dit mesurée/comparable (prerequisite-only XML).

Reproduction sur cette branche WIP (source+contrepreuve seulement, pas PR de convergence) :

```sh
flock /tmp/experience2027-gradle.lock ./gradlew :experience-2027:test \
  --tests 'com.programmesport.experience.progress.AmbitionCapacityFactsReceptionCounterTest' \
  --dependency-verification=strict --max-workers=1
```

Les commandes EXACTES de l'environnement de réception, y compris SDK officiel/Java/flags, sont conservées dans run2/command.sh et prerequisite-only/command.sh. Le délai de production n'est pas changé. Aucun correctif de production n'est proposé en parallèle de GLM ; attendre son nouveau SHA et ses contre-preuves ciblées.

## Huit fils Copilot réels, triés indépendamment

Commentaires récupérés sur PR307 le2novembre ; détails complets dans COPILOT-THREADS.json. Aucune revue de306/308 ni base main ici.

| Fil | État de notre vérification | Conclusion sur ad74 |
| --- | --- | --- |
| [4441935677](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935677) direction du graphe | Confirmé par code, pas test UI exécuté | RequirementChart appelle scene sans lowerIsBetter, défaut false ; chronos de course/split-gap peuvent être inversés et le meilleur TalkBack faux. |
| [4441935729](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935729) état à l'adoption | Confirmé par code, cas même capacité non exécuté | Match capacityId/scopeId seulement ; metric/facets/conditions non comparés. L'identité complète est nécessaire quand plusieurs exigences partagent le scope. |
| [4441935769](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935769) prérequis vs mesure | REPRODUIT ROUGE | Cas3 ci-dessus, aucune mesure excentrique canonique. |
| [4441935813](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935813) conditions typées | Confirmé par code, pas contrepreuve side-plank exécutée | conditionsOk ne compare que grip/description ; side/surface/terrain/segment et autres conditions du contrat ne sont pas résolus. |
| [4441935852](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935852) hang invalide | PARTIELLEMENT REPRODUIT ROUGE | Contexte/futur reproduits (cas1/2). L'affirmation additionnelle seconds/durée reste non reproduite ici ; ne pas confondre vérité C3 et éligibilité de prescription C4. |
| [4441935901](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935901) fait exact ouvrable | Confirmé par code, pas vrai parcours Main exécuté | Seul callback history() global ; Main ouvre HistoryScreen dont la liste est state.activities. Tests manuels/observations peuvent n'avoir aucune activité, aucune action SourceRef exacte ni motif d'indisponibilité fourni. |
| [4441935936](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935936) conservation après historique | Confirmé par structure, pas contrepreuve UI exécutée | Main remplace ProgressScreen par HistoryScreen ; état section et holder interne sont disposés. Le test auteur ne fait que history=true, ne rejoue ni le remplacement réel ni le retour. |
| [4441935974](https://github.com/paulhug/programme-sport/pull/307#discussion_r4441935974) point sélectionné absent | Confirmé par code, pas test UI exécuté | remember(requirementId,facts.size) conserve un ancien id entre contrats de même id/nombre ; aucune vérification selected in new scene avant readout. |

## Limites de la réception

Les tests GLM corrigent/retirent une List<TestResult> en mémoire ; ce n'est pas un test Room de correction/tombstone. La fixture de deux ambitions capture un projet C4 partagé puis copie le document dans2Goals ; elle n'exécute pas l'adoption canonique P4 de deux ambitions. Le bouton global d'historique et son booléen de test ne constituent pas l'ouverture d'un fait exact, ni une conservation réelle après retour. Ces limites ne rendent pas les tests composants inutiles, mais ne ferment pas le lot C.

Un raccord réservé à Main/AppModel doit passer par un contrat typé et un relais d'intégration, comme demandé dans #299 ; ne pas fabriquer une révision de fait à partir d'un id de test. Le lot doit revenir avec une projection fondée sur C3, nouveaux SHA/proofs ciblés et un parcours source/retour réel ou son indisponibilité exacte. Root convertit la PR en draft ; aucune fusion main ni réception verte de ce WIP.
