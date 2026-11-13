# Contre-épreuves hôte C7 — checkpoint WIP

Ces résultats ne qualifient pas encore le raccord C7.

- Run 1 : compilation Debug/SDK officiel stricte verte ; trois méthodes exécutées. Deux impasses de reconfirmation après `Repository.saveActivity` sont rouges. La garde de lancement refuse bien la PLANNED sous douleur amendée ; son dernier assert comparait l’entrée initiale à l’objet normalisé et a été corrigé sans modification produit.
- Run 2 : garde PLANNED verte, deux impasses rouges. La cause est isolée : empreinte identique hors `activity` et `raw_activity`, nouvelle source brute réellement liée par `rawObservationIds` à la nouvelle activité. Le premier helper ne retirait que `activity` ; aucun autre fait métier n’avait changé.
- Correctif core reçu `f0d412dd0` : seules les nouvelles sources brutes strictement liées et identiques aux nouvelles activités observées sont admises ; tous les anciens raw et les autres changements restent contrôlés.
- Run 3 : garde PLANNED verte ; la méthode marche passe désormais reconfirmation P4, mise à jour de baseline, puis placement P4 d’une seule PLANNED aux étapes identiques. Elle est rouge ensuite, car ce booking réel ne déclenche aucune proposition C7 et bloque le prochain placement. La seconde méthode est rouge après une course observée : C7 reste STABLE alors que le Plan C4 complet diffère. Les étapes, sources et enveloppes restent identiques ; aucune augmentation de dose ou de capacité n’est affirmée.

Les XML, commandes et fins de console sont conservés dans `host-run1-red`, `host-run2-cause-red` et `host-run3-new-deadends-red`. Les fixtures sont synthétiques mais utilisent le vrai dépôt, les revues P4 et les deux contrôleurs applicatifs. Aucune activité n’a été modifiée pour fabriquer une cohérence et l’identité stricte n’a pas été relâchée.

Le core reprend les deux derniers cas avec des propositions sourcées : engagement de planning réel, et contenu réellement changé par un fait observé. Le temps seul ne doit produire aucune fausse révision. Le parcours MainActivity de bout en bout est écrit mais pas encore exécuté à ce checkpoint.

## Résolution et qualification finale

Le correctif moteur a58124fd53a28678bdcfc9791ac889fab68f5edc (reçu exactement en c0a8c6d31) transforme les vrais faits de planning en RECOMPOSE et propose REVIEW seulement quand une nouvelle réalisation modifie effectivement le contenu C4, avec contrôle causal au même instant. L’activité isolée n’est jamais promue en gain de capacité. Les 32 cas purs de l’auteur sont réutilisés inchangés, leurs XML sont conservés dans core32-reused-green ; ils ne constituent pas une seconde exécution locale.

Le passage host-run4-green valide les quatre méthodes hôte après ce correctif. La revue indépendante a ensuite fait fermer l’aperçu C7 à toute exécution et isoler un échec d’affichage du reçu d’une transaction déjà engagée. Le passage final-green valide **15 méthodes distinctes** : Controller 3, Safety 1, Main 1, PathPlacement 8 historiques et 2 contre-épreuves de caps D35. Ces nombres incluent les méthodes rejouées de host-run4 ; on ne les additionne pas. Aucun échec/erreur/skip final.

Le vrai Main vérifie aussi un aperçu documentaire sans TrainingPreview/Commencer ni écriture ; le test callback vérifie DONE et la décision canonique malgré une exception d’affichage. Les caps sont contrôlés à l’entrée PathPlacement, notamment une candidate fraîche de demain refusée METHOD_PLACEMENT_LIMIT car un PLANNED consomme déjà 180 s. Une première fixture de ce nouveau test utilisait .single alors que C4 fournit plusieurs enveloppes ; elle a été corrigée pour sélectionner la vraie date, sans changement de produit. Une première compilation du test manquait l’import D35ManualProtocols ; aucun test n’avait alors été exécuté.

Les preuves hôte restent Robolectric API36 et une seconde connexion Room dans le même processus ; elles ne prouvent ni mort de processus ni qualification native/physique S25. Les 28 preuves backend corrigées (469c, jamais d3 seul) restent celles de leur auteur ; les parcours hôte finaux éprouvent le raccord après les nouveaux correctifs core.
