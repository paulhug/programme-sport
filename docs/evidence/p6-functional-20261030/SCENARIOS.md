# P6 — matrice de réception

Les identités et résultats terminaux réussis au SHA qualifié figurent dans les XML et validation.json de la campagne reçue, référencés dans RECEPTION.md. JVM, Robolectric et instrumentation ne sont pas additionnés aux répétitions locales. Les premiers rouges sont dans development/.

| Scénario | Contrôle discriminant | Niveau de preuve |
|---|---|---|
| Sans modification | Égalité du moteur direct ; pas de seconde exécution au changement de choix ni à la réutilisation d'une même requête | JVM Controller + moteurs |
| Budget de séance | Paramètre explicite 30 min, uniquement les propositions que Coach sait recalculer ; cours déclaré conservé | JVM + Robolectric, parcours natif P6 |
| Temps hebdomadaires | Éditeur existant, confirmation = hypothèse seule, somme 180→150 et carte des jours distinctes | Robolectric P6Functional ; JVM P6Comparison |
| Même total, autres jours | Mêmes cours datés, même somme, divergence BUDGET obligatoire | Nouveau test JVM, rouge avant puis vert |
| Suspension | Occurrences retirées sous hypothèse ; journal accompli identique | JVM + Robolectric + natif ciblé |
| Échéance déplacée | Date civile +28 jours, divergence explicite, aucune réussite garantie | JVM P6Comparison + trois hypothèses UI |
| Semaine absente | Période retirée, semaine conservée dans l'axe ; pas de compression trompeuse | JVM P6Comparison + moteur V3 |
| Refus | Motif du moteur ; aucune barre ni fausse proposition du bras refusé | Moteurs V1/V2/V3 + adaptateurs existants |
| Deux/trois lectures | Baseline inchangée, alternatives indépendantes, sélection commune sans recalcul | JVM Controller + UI trois hypothèses |
| 2 000 jours | Préfixe datable jusqu'à la limite moteur de 1 096 jours, inconnus séparés et propositions conditionnelles sans date | JVM adaptateur + natif ciblé |
| Fuseaux/heure d'hiver/été | Instant d'un engagement conservé, date d'affichage propre au bras ; politiques civiles moteur | JVM V3, P6Comparison et SportPlannerCivilTimePolicy |
| Correction de journal | Retrait du résultat/drafts/cache ; ancienne publication même non coopérative refusée | JVM Controller, Robolectric, natif ciblé |
| Première émission tardive | Une première révision différente ne peut laisser un ancien résultat visible | Nouveau contre-test Controller, rouge conservé |
| Fraîcheur avant P4 | Modifier seulement la cible d'une exception MOVED rend la carte d'adoption périmée | Nouveau test JVM rouge avant/vert après ; aucun nouveau writer P4 |
| Planning ↔ Fil | Même lecture et même alternative par les vrais hôtes et le cours déclaré | MainActivity Robolectric et natif ciblé |
| Configuration/recréation | Texte 200 %, paysage/recréation, pas d'application automatique d'un brouillon | Captures Robolectric ; instrumentation ciblée réussie |
| Arrêt complet du processus | Pas de persistance P6 ni cache global ; nouvelle VM sans restauration de rapport | Propriété du code ; arrêt/reprise physique à recetter, pas revendiqué comme kill natif exécuté |
| Santé non autorisée | Fixture P6 avec préférence locale désactivée, API P6 uniquement faits sportifs ; test de frontière Santé existant conservé | JVM/inspection + Robolectric privacy ; révocation fournisseur physique non qualifiée |
| Quatre échelles, simulation affichée | 2 000 activités sur cinq ans, trois hypothèses, huit sélections, même objet de lecture et aucun chargement supplémentaire ; journal identique | Nouveau Robolectric exécuté au SHA d9bf39ae, huit temps incluant synchronisation, pas des images/s |
| Gros journaux | Vide/36/2 000/10 000 activités, une/trois hypothèses, déterminisme et non-mutation ; tas retenu bruité | Banc JVM huit échantillons ; pas un pic mémoire ni un objectif GPU Galaxy |
| Accessibilité | Sélection, textes, sources et inconnus hors couleur ; défilement vers paramètres/commandes à 360dp/200% | Compose + captures NATIVE Robolectric ; TalkBack réel à faire |
| Bornes et répétitions | Refus entier à 10 001 activités ; demandes identiques coalescées, différents calculs sérialisés ; cache VM borné | JVM Controller |

L'adoption P4 depuis ce panneau n'est pas offerte. Les tests P4 déjà existants sont rejoués car le découplage de `busy` et le budget partagé touchent leur environnement ; ils ne constituent pas un nouveau parcours d'adoption P6.
