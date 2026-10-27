# Convergence Experience 2027 et premier socle P4

PR brouillon : https://github.com/paulhug/programme-sport/pull/181

Code : `90fd88496d0b76eb8c4ad1827bb5b3e37631224a`, branche `codex/experience-convergence-p4-20261027`, base Claude `23123626`. Les commits suivants de preuves/documentation ne changent pas le code. [Sources exactes](SOURCES.md), [contrat P4](../../contracts/ACTIONS-P4.md).

## Capacités effectivement raccordées

| Capacité | Exécution et parcours | Limite conservée |
| --- | --- | --- |
| P0 bis/P0 | sélection déterministe immédiate ; catalogue fermé ; objectifs, programmes, historique autorisé, calcul, navigation | couverture partielle ; aucun pouvoir d’écriture donné au modèle |
| Santé #164 | historique pluriannuel → source/période → Assistant → explication courte et « pourquoi » → mesure | accès Santé requis, aucune donnée absente remplie ; pas de nouvelle mesure Galaxy |
| P4 pause d’objectif | même capacité UI/Copilote → aperçu → Valider → révision canonique → reçu → annulation réelle | actif/maintien seulement ; contexte changé = nouvel aperçu |
| P4 activité planifiée | annulation UI ou « Annule l’activité prévue » si cible unique, sinon identifiant → même contrat | aucune activité réalisée/annulée modifiée ; session/test actif interdit l’annulation |
| P6 | Planning → une proposition conditionnelle de moins → comparaison réelle du Coach sur copie ; adaptateur de propositions datées vers P5 | aucune adoption ; pas de date inventée pour les propositions conditionnelles non datées ; fantôme visuel à Claude |
| P9 | Explorer → trace importée avec altitudes sourcées → effort de marche par tronçon ; curseur de profil existant | fournisseur d’itinéraire ≠ provenance du relief ; sans provenance ou altitude, refus explicite ; aucune prédiction de course |
| L6 #160 | alternatives bornées après refus ; transport et géométries complets | interdictions conservées, aucun contournement accepté sans contrôle |
| Guides | sept guides admis et sept postures #160 conservés ; moteurs et consignes candidats actualisés | aucune nouvelle admission ; contacts 3D bulgare/step-up bloqués ; farmer immobile |

Les moteurs P6/P9 sont reçus sans modification. Les adaptateurs gardent leurs résultats structurés et sont comparés aux appels directs dans les tests. Les calculs sont hors du fil UI et mémorisés par instantané/itinéraire ; le mouvement du curseur ne rappelle pas le moteur. Une nouvelle demande P4 annule la préparation de la précédente ; un ancien callback ne peut pas écrire.

## Qualification

Gradle 9.6.0, dépendances en mode **strict**, SDK Android du workspace, JDK 17 pour les modules JVM et JDK 21 pour Robolectric. Pas de signature, installation, ADB, Release ni fusion.

- Première compilation intégrée : succès, 2 min 41 s.
- Première qualification : moteurs ciblés **37 tests sans échec** ; module graphique complet **133 tests, 0 échec, 1 ignoré**. Les empreintes et les assertions existantes sont conservées. Aucun comptage local n’a été diminué.
- Cette passe a aussi validé Santé (2), Fil du temps P5 (5), parcours des sept postures admises en clair/sombre (2), catalogue UI (5), équivalence des adaptateurs (3). Trois échecs provenaient de nouvelles fixtures P4 : séance sans étape rejetée par le journal et accès au propriétaire Android du ViewModel depuis le thread IO. Fixtures corrigées, mêmes assertions métier.
- Une première erreur du nouveau sélecteur d’annulation avait été démontrée : l’apostrophe était supprimée par `flatten`. Correction du sélecteur ; aucune protection contournée.
- Passe P4 suivante : compilation stricte et **24 tests Android ciblés sans échec**, dont neuf tests de dépôt, six parcours/captures/recréation, le parcours P6 et les adaptateurs. Le dernier ajustement supprime la concurrence entre préparations P4 ; sa qualification est consignée dans `final-results.json`.
- Sur le commit de code **90fd8849** : **64 tests, 0 échec, 0 erreur, 0 ignoré**, et compilation Android stricte réussie. Répartition : 20 moteur, 10 transport L6, 34 Android (P4, P0 UI, P6/adaptateurs, Santé, P5, postures). La passe principale a duré 2 min 50 s ; les neuf parcours Santé/P5/postures ont ensuite pris 48 s. Logs stricts et captures de la fenêtre P4 joints.

Les anciens 1 777 tests/14 échecs de Claude ne sont pas une preuve sur cette source. La suite Android entière n’est pas déclarée verte. Les parcours ciblés ont été exécutés ; les performances CPU de Gemma ne sont pas réinterprétées comme des mesures S21+.

## Garanties testées

Préparation sans écriture ; comparaison UI/Copilote ; confirmation unique ; révision de l’objectif changée ; activité annulée après aperçu ; consentement révoqué ; session active ; permis absent ou émis par une ancienne instance ; erreur SQLite provoquée avec rollback intégral ; annulation refusée après modification contradictoire ; restauration exacte des dates, sources et contenu ; reçu conversationnel et lien à la cible ; recréation d’activité sans écriture ; dernière demande seule affichée.

Les brouillons restent en mémoire de processus. Après perte du processus, il faut une nouvelle revue ; aucun permis n’est restauré. Les reçus Copilote utilisent l’`assistant_turn` existant. L’annulation conserve sa fenêtre canonique de huit secondes. Aucun nouveau schéma, journal, sauvegarde ou système d’autorisation.

## Recette physique après autorisation

Utiliser le HEAD final de #181 et vérifier sa parenté avec le code `90fd8849`. Conserver les données de l’installation ; aucune procédure de clé ou signature nouvelle n’est fournie ici.

1. À 360 dp, clair/sombre/200 %, ouvrir un objectif actif, demander sa pause : lire l’avant/après, Retour sans écriture, puis Valider ; vérifier l’état réel, le reçu et Annuler. Refaire après édition de la cible entre aperçu et validation : refus attendu.
2. Demander l’annulation d’une activité planifiée unique, puis avec deux cibles : revue dans le premier cas, clarification dans le second. Annuler la cible ailleurs avant Valider : refus. Tester une séance et un test actifs.
3. Recréer l’activité pendant la revue ; vérifier aucun effet avant Valider. Tuer le processus : aucun permis récupéré, nouvelle revue nécessaire. Envoyer deux demandes successives : seule la dernière doit rester proposée.
4. Santé : lire deux années, choisir source et période, transmettre avec consentement, ouvrir « pourquoi », revenir au même curseur. Révoquer l’accès et vérifier le refus de retransmission. Refaire sans Gemma installé.
5. Jour → Fil → fait ancien → détail → retour : période et zoom conservés. Entraîner → exercice → guide admis → phases → retour. Aucun candidat bloqué ne devient un guide admis.
6. Planning → Et si → comparer engagements et propositions sans changement du journal. Explorer → GPX avec relief sourcé → parcourir le profil et les tronçons. Répéter sans altitude/provenance : inconnues, pas zéro ni chrono de course.
7. Mesurer TalkBack réel, retours Android, rendu GPU, latence, batterie et inférence E2B sur S21+. Aucun objectif de 2 s / 60 fps / 300 ms n’est déclaré atteint par les tests hôtes.

Restent indépendants : agrégats quotidiens Santé/sommeil pour P5, horizon récurrent >14 jours, dessin du fantôme et des cartes définitives par Claude, transport généralisé de provenance du relief, admissions individuelles de nouveaux guides, qualifications physiques.
