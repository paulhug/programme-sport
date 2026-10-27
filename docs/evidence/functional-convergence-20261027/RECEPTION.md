# Réception fonctionnelle — Copilote et convergence Android

## Livraison et traçabilité

Branche isolée issue de #181, cinq sources reçues sélectivement : [sources exactes](sources.json), [raccords et limites par contrat](INTEGRATION.md). Les cinq HEAD distants ont été revérifiés avant publication : quatre inchangés, Claude a avancé à `0a3e6ee1` pendant la qualification. Ce nouveau lot P7/C-10..C-14 a été lu et reste hors du delta explicitement demandé ([détail](HEADS-FINAL.md)). Aucune branche source modifiée. #183, annoncé ultérieurement dans le corps de #180, n'est pas inclus dans cette réception des cinq SHA demandés.

## Fonctionnement livré

- Les lentilles Claude conservent l'identité de l'exercice, du muscle, de la série, de la séance, du test ou de l'itinéraire dans le Copilote. Les cartes et `calculate_object` réutilisent `AskComposer` et le journal autorisé. La question exacte d'une carte reçoit immédiatement son résultat déterministe, sans Gemma. Une question éditée conserve son parcours contextuel normal.
- Les destinations C2 existantes sont résolues par identité. Une donnée disparue est refusée, sans redirection générique. Le formulaire de douleur est seulement prérempli.
- Terminer un objectif et prolonger son échéance rejoignent pause et annulation planifiée dans P4 : avant/après typé, revérification, permis unique, transaction, reçu et annulation conditionnelle.
- `SimulationFutureAdapter` alimente le `FutureArm` officiel : instants et références réels, secondes converties, conditionnels non datés, couverture du Coach, refus total distinct d'une lacune partielle. Les anciennes projections concurrentes sont retirées du raccord de production.
- Le Fil lit sept jours civils de Santé depuis l'archive chiffrée existante, de façon asynchrone et bornée. Consentement, sources, unités, absences et états sont préservés. Sans archive, la lecture passive n'en crée aucune et ne génère aucune clé.
- Explorer utilise l'activité déclarée pour Atlas : marche, course, trail et vélo ne partagent plus arbitrairement une durée de marche. Refus sans les preuves nécessaires.
- Les nouvelles cinématiques 3D sont reçues comme candidates. Admissions et empreintes existantes restent inchangées.

## Qualification finale

Code : `0327e314abf7872b5abd26128cb6a6798ca8692d`. **139 tests ciblés, 0 échec, 0 erreur, 0 ignoré**, et compilation Android `:app-ui:compileDebugSources` réussie avec `--dependency-verification strict`. Les commits ultérieurs ne contiennent que les preuves/documentation.

| Module | Tests |
| --- | ---: |
| engine-core | 42 |
| experience-2027 | 15 |
| exercise-visual-2027 | 39 |
| app-ui (Robolectric) | 43 |

[Résultats par classe et cas](qualification-final.json), [log strict final](strict-final.log), [commandes et environnement](COMMANDES.md). Les tâches moteur/experience/visuel inchangées sont `UP-TO-DATE` ; leurs horodatages XML sont conservés. Les 43 tests Android ont été réexécutés sur ce SHA. Le parcours séance corrigé a également réussi isolément avant ce commit ([log](session-isolated.log)).

## Six parcours hôtes

| Parcours | Preuve exécutée |
| --- | --- |
| Gastrocnémien → Demander → calcul → Copilote → source | `IntelligenceJourneyTest`, modèle absent, identité et retour contrôlés |
| Objectif → aperçu P4 → validation → reçu → annulation | `ActionCardP4JourneyTest`, `GoalChangesP4Test`, dépôt et conversation ; absence d'écriture avant validation |
| Planning → Et si → P6 → Fil | `SimulationP6JourneyTest`, `SimulationFutureAdapterTest` ; rapport moteur préservé |
| Santé → mesure/source → Assistant → retour | `HealthAssistantJourney152Test` ; consentement refusé puis accordé, même sélection au retour |
| Explorer → parcours avec relief → Atlas par activité | `AtlasActivityJourneyTest`, `ConvergenceBindingsTest` ; itinéraire précis, analyse par mode, journal inchangé |
| Séance → exercice → guide → retour/reprise | `IntelligenceJourneyTest.liveSessionExerciseGuideAndReturnKeepTheSameSessionAndSets` ; même identité, plan et séries |

Les captures natives de profils synthétiques sont dans [captures](captures/). Elles comprennent les lentilles en clair/sombre/200 %, l'origine Gastrocnémien, les avenirs du Fil, le guide, les aperçus P4 et le parcours Santé. Elles ne constituent pas une recette GPU ou TalkBack physique.

## Échecs rencontrés et résolus

Les premiers raccords ont révélé deux erreurs de compilation (import et portée d'un bloc de navigation), corrigées. Les exécutions intermédiaires sont conservées dans les JSON `qualification-pass*`/`qualification-app-pass3` : elles ne sont pas présentées comme vertes. Les nouvelles fixtures ont nécessité l'expansion du panneau Atlas, un relief supérieur à l'hystérésis de 3 m, puis une séance canonique existante (le démarrage d'un plan arbitraire est correctement refusé). Le test de reprise devait faire défiler la page verticale d'Aujourd'hui, et non son carrousel horizontal, puis cliquer sur le retour fixe sans demander de défilement. La dernière passe a aussi révélé que le test Santé vérifiait les sources avant la fin de la lecture asynchrone après changement de résolution ; il attend maintenant leur publication avant les mêmes assertions (voir `qualification-health-async.json`). Les assertions de plan, séries, identité, source, période, refus et non-écriture sont conservées.

## Profil pluriannuel

`HealthLongArchive2027Test` : deux tests réussis lors de la qualification initiale sur `c5f33b6d9101108b5ed7b4c0e0b29c9e155ad198`. Données et algorithmes d'archive mesurés inchangés depuis. [Mesures brutes](long-archive-families.json) : cinq années, 1 826 jours, 14 608 échantillons cardiaques principaux, sources secondaires et familles cardio/corps/activité/sommeil/récupération. Jour absent, correction tardive, original et réouverture contrôlés.

| Lecture | Temps hôte |
| --- | ---: |
| Synthèse annuelle à froid | 2 892,9 ms ; premier progrès 43,9 ms |
| Cardio annuel | 728,2 ms |
| Mois | 142,6 ms |
| Jour | 81,8 ms |
| Retour synthèse | 1 155,7 ms |
| Filtre poids | 1 761,4 ms |

Robolectric SDK 34, rendu natif et Framework SQLite : ce ne sont pas des mesures SQLCipher/ART/Galaxy. Les relevés mémoire sont des points avant/après, pas le pic.

## Limites et suite

Une hypothèse P6 est exposée, sans adoption ; l'horizon partiellement calculé reste explicitement incomplet. Les comparaisons C3 utilisent la période/séance précédente prévue par le moteur ; pas de sélection arbitraire de deux périodes distantes. La bande Santé expose les quatre familles présentes dans la projection scalaire, sans cache ni évolution de schéma. Les commandes P4 déterministes de cette tranche exigent l'identifiant exact ; une échéance seule passe par P4, l'édition multichamp garde le formulaire canonique existant. La présentation définitive des cartes reste à Claude.

Atlas Follow/Ghost/Character v2 sont reçus, sans nouveau raccord live revendiqué ; aucune puissance vélo inventée. Aucun nouveau guide admis. Les tests ciblés ne qualifient pas la suite générale ; les échecs historiques hors périmètre, dont `todayPhrase` signalé par Claude, ne sont pas déclarés corrigés. La qualification initiale comporte aussi dix tests Training2027 et cinq parcours des guides déjà admis, distincts du comptage final.

[Recette S21+ sur SHA exact](RECETTE-S21.md) : GPU, TalkBack, batterie, latence Gemma et taux de secours restent à mesurer. Aucune installation, signature, Release, fusion générale, permission sensible ou modification de sauvegarde n'a été réalisée.
