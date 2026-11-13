# Réception corrective de #334 — provenance personnelle et accessibilité

La preuve initiale26 de #334 (`74368c303`) porte le protocole, son enregistrement et son comparateur personnel. Elle ne couvrait pas les classements automatiques. Les observations de revue `r4445308883`, `r4445308994` et `r4445309102` ont été reproduites dans leurs lecteurs réels.

## Contre-épreuves sur la production inchangée74368c303

- `red4` :3 tests moteur échouent et1 test de sémantique Compose échoue,0 erreur/ignoré, BUILD FAILED2m26. JournalNovelties classe ensemble les temps personnels de segments/versions différents ; AssistantJournalReads annonce190s comme record ; BenchmarkReview choisit190s quand des conditions de course ont été ajoutées ; le nœud texte « Temps sec constaté pendant ce passage » n’a aucune action OnClick.
- `red-selfcompute` :1 test supplémentaire échoue,0 erreur/ignoré, BUILD FAILED36s. Le payload D37 avec course mesurée supplémentaire est effectivement accepté par D37PersonalDescent.qualified. SelfCompute produit ensuite `run:test:descent_segment_personal_v1` et `run:test:loaded_walk_personal_v1`. Le témoin `run_5k` est bien lu dans la même fixture.
- XML, logs réels, commandes et empreintes de production conservés. Premier waiter4 annulé avant JVM (log vide) pour corriger uniquement le constructeur d’une fixture ; aucune exécution ou qualification revendiquée pour ce waiter.

## Correctif borné e1dc4c582

`PersonalBenchmarkRecords.excludes` ferme exactement les deux IDs personnels D37/D38, toutes versions. Il est réutilisé dans JournalNovelties.testRecords, AssistantJournalReads.record (y compris son instantané local de recherche de records), BenchmarkReview.compare/comparable et le flux RUN_TEST de SelfCompute. Aucun autre calcul, protocole, classement, lecteur Santé ou fait canonique n’est modifié.

Les mesures restent conservées dans le journal et listées par date dans le formulaire manuel. Le comparateur personnel D37 reste inchangé. Aucune direction « meilleur/pire », cible de vitesse, `lowerIsBetter`, dose ou permission n’est ajoutée. L’Assistant reçoit seulement un filtrage de provenance dans sa lecture déterministe des records : aucun transport, prompt, modèle ou nouvelle architecture IA.

La ligne temps sec porte une seule action toggleable, son rôle Checkbox et le libellé existant ; le Checkbox enfant ne double pas l’action. Le test contrôle libellé/action/état puis aller-retour de l’état. Aucun nouveau texte produit.

Audit secondaire borné : GoalProgress exige un protocole guidé/exercice ou RunningGoals ; CapabilityStates.speed et AssistantNotices ciblent `run_*` ; le flux de batterie construit ses témoins depuis les protocoles guidés ; JournalLookup.tests liste l’historique sans classement (seule sa vue appelée par une demande de records est filtrée ici). Le formulaire personnel conserve son ordre chronologique et n’affiche pas de meilleur temps.

## Qualification corrective

**7/7 méthodes distinctes vertes**,0 échec/erreur/ignoré, BUILD SUCCESSFUL3m1s. XML lus puis archivés dans `green7` : cinq contre-épreuves nouvelles et deux compatibilités directement affectées (comparateur personnel exact + parcours formulaire/Room existant). Les26 anciens cas ne sont pas relancés en campagne générale. La branche #341 et son pack1.7.2 restent séparés ; #334 conserve son pack1.7.1.
