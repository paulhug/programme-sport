# Vérification 0.9.0 — Health Connect manuel

**225 tests automatisés réussis** : 135 moteur, 28 services/connecteurs et 62 Android locaux. Aucun échec ni test ignoré. Construction complète de l’APK réussie ; Android Lint ne signale aucune anomalie. Les captures de l’aperçu et de la confidentialité ont été examinées. La signature de l’essai 2 est vérifiée lors du conditionnement, avec comparaison de l’empreinte du code testé.

## Contrôles automatisés ajoutés

| Suite | Risque contrôlé |
| --- | --- |
| `HealthImportTest` | Identifiants stables, mise à jour, protection de correction/suppression, correspondances possibles, association, validation des données et fenêtres calendaires |
| `HealthImporterTest` | Aucune lecture à l’ouverture, refus/retrait d’autorisation avant ou pendant lecture et avant import, confirmation unique, déconnexion, absence de mesure, erreur sans données sensibles, annulation et pagination bornée |
| `HealthAggregateTest` | Requêtes distinctes pour pas/sommeil, provenance par catégorie, absence distincte du zéro, journées locales et changement d’heure |
| `HealthIntegrationTest` | Import/réimport/mise à jour en Room, sauvegarde/effacement/restauration exacts, protection d’une édition et d’une suppression locales, association de deux sources à une activité avec conservation des séries, refus atomique d’un aperçu périmé ou d’un choix invalide, association historique conservée après recréation de l’activité et restauration |
| `HealthMappingTest` | Conversion des objets SDK officiels, unités/instants/identifiants, inconnus, séances terminées, source propre exclue, six permissions de lecture et activité de confidentialité |
| `HealthJourneyTest` | Catégories choisies distinctes des catégories effectivement autorisées, aperçu sans écriture, dé/sélection, confirmation explicite et état indisponible avec repli manuel |

Les tests antérieurs des séances, progressions, reprises, cartes, GPX, migrations et corrections sont réexécutés. Les tests Android locaux utilisent Robolectric API 36 ; ils ne sont pas des tests sur appareil physique. Les données et fournisseurs de test sont synthétiques.

La première exécution du test de rapprochement manuel a échoué parce que sa fixture avait conservé l’identifiant de source Health Connect : le moteur la reconnaissait correctement comme déjà associée. La fixture a été corrigée pour représenter une vraie activité manuelle. Ce changement de test n’est pas présenté comme une réparation du produit. Le test des objets SDK a aussi révélé que sa date fixe était encore future au moment d’exécution : la fixture utilise désormais une date passée. La revue visuelle a permis de corriger une erreur d’affichage du fuseau dans l’aperçu ; son heure est maintenant formatée dans le fuseau indiqué, ce que le parcours UI vérifie.

Le scénario `anArchivedAssociationPreventsReimportAfterTheActivityIsRecreated` a reproduit un défaut réel du nouveau connecteur avant correction : après suppression puis recréation de la même activité sans ses anciennes sources, l’ancien record était proposé à l’import. La preuve d’échec attendue est conservée dans `evidence/health-linked-reset-before-fix.xml`. L’aperçu et la transaction consultent maintenant les associations historiques du journal et refusent sa réimportation, y compris après restauration.

## Recette à effectuer sur Galaxy S25+

1. Exporter le journal JSON existant, installer par-dessus l’essai 2 et vérifier séances, matériel, allures, cartes et historique.
2. Ouvrir Profil → Configurer Health Connect. Vérifier disponibilité, puis autoriser seulement les séances et le poids ; refuser une autre catégorie. Vérifier que seules les catégories accordées sont lues.
3. Lire 7 jours contenant des données déjà connues dans l’autre application. Comparer poids, heures et séances à la source. Vérifier la mention de durée écoulée, pauses comprises. Avant confirmation, vérifier l’absence de nouvelles activités dans le journal.
4. Confirmer les éléments choisis, puis relire la même période : les identifiants identiques ne doivent pas ajouter de secondes copies. Modifier une donnée dans la source puis relire pour voir une révision proposée.
5. Saisir manuellement une activité proche d’une séance Health Connect. Dans l’aperçu, vérifier qu’elle est décochée et que l’association conserve la saisie manuelle. Supprimer ensuite cette activité, relire : elle ne doit pas réapparaître.
6. Accorder pas et sommeil, choisir une période dont on connaît les jours sans mesure. Comparer les agrégats au fournisseur ; une absence doit rester vide, le jour actuel doit être indiqué partiel.
7. Retirer une permission dans les réglages Android entre aperçu et confirmation ; vérifier le refus et le journal inchangé. Revenir dans le programme pour vérifier l’état d’autorisation actualisé.
8. Déconnecter ; vérifier les permissions retirées et les faits déjà importés toujours accessibles. Fermer/réouvrir l’application sans relancer de lecture automatique.
9. Exporter, vérifier et restaurer une sauvegarde contenant des imports et associations ; comparer valeurs, provenance et nombre d’activités.
10. Essayer orientation, agrandissement des caractères, fermeture pendant lecture, puis pendant confirmation. Une reprise doit présenter le journal intégralement avant ou après la transaction, sans lot partiel.

La recette réelle n’a pas été exécutée ici. Les limites de synchronisation, catégories et fournisseur sont explicites dans `HEALTH-CONNECT-0.9.0.md`. Les scénarios physiques précédents restent dans `releases/RECETTE-0.7.0.md` et `releases/RECETTE-0.8.0.md`.
