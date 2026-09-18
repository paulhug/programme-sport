# Programme Sport 0.9.0 · import manuel Health Connect

Cette version poursuit les exigences initiales avec un connecteur Health Connect facultatif. Elle conserve l’audit/correctif 0.7, la prise de repères 0.8 et les fonctions de carte, de matériel, de séances et de journal existantes.

## Ajouts

- **Profil → Configurer Health Connect** : état réel du service, catégories autorisées et notice de confidentialité.
- Lecture choisie sur **7, 14 ou 28 jours**, puis aperçu et confirmation avant toute écriture. Six catégories : séances sportives, poids, pas, sommeil, fréquence cardiaque au repos et VFC RMSSD.
- Pas et sommeil obtenus par les agrégats journaliers du fournisseur, avec leur provenance respective. Aucune valeur absente n’est remplacée par zéro.
- Réimport par identifiant stable, mises à jour auditables, protection des corrections et suppressions locales. Un doublon possible est décoché initialement ; une activité importée peut être associée à une séance déjà présente en conservant tout son réalisé.
- Import atomique vérifiant que le journal n’a pas changé depuis l’aperçu. Retrait d’autorisation contrôlé et déconnexion conservant les faits déjà enregistrés.

Les séances importées utilisent la durée écoulée entre début et fin, **pauses comprises**. Distance, RPE et séries ne sont pas inventés. Les séances en cours sont écartées. Les types non reconnus sont conservés comme « autre ».

## Vérification

**225 tests automatisés réussis** : 135 moteur, 28 services/connecteurs et 62 Android locaux. Aucun échec ni test ignoré. Construction complète de l’APK réussie ; Android Lint ne signale aucune anomalie. Les captures de l’aperçu et de la confidentialité ont été examinées. La signature de l’essai 2 est vérifiée lors du conditionnement, avec comparaison de l’empreinte du code testé.

Les données utilisées par les tests sont synthétiques. Le SDK Android officiel est compilé et ses objets testés ; les appels au fournisseur de santé et le dialogue système d’autorisation n’ont pas été exécutés sur un téléphone physique. Les tests de révocation utilisent un fournisseur simulé, et les tests de sauvegarde utilisent une vraie base Room sous Robolectric. Les cartes de 200 km sont contrôlées par les fixtures réseau archivées, sans nouveau calcul en ligne dans cette révision.

## Installation et essai

La version Android est **0.9.0, code 13**, avec la même identité et la même signature que les versions **essai 2** précédentes. Après export du journal JSON, elle s’installe par-dessus l’essai 2 sans désinstallation. Les tout premiers brouillons debug restent une application distincte : leur historique se transfère par sauvegarde JSON.

Dans le Profil, choisir les données à lire et accorder les permissions souhaitées dans Health Connect. Lire une période, examiner l’aperçu puis confirmer. Relire la même période permet de vérifier que le nombre d’activités ne double pas. Une absence de données peut simplement signifier que l’autre application ne les a pas écrites dans Health Connect.

La déconnexion retire l’accès, sans effacer le journal. Les exports demandés peuvent contenir les données importées. Aucun accès GPS de séance ni transfert des données de santé vers un serveur ou une IA n’est ajouté.

## Limites

Il s’agit d’un **import manuel au premier plan**, pas encore d’une synchronisation automatique. Changements incrémentaux, propagation des suppressions distantes, reprise de synchronisation et planification de fond restent ouverts. Samsung Health direct et Strava ne sont pas intégrés. Les catégories non prévues, notamment distances, calories, nutrition, GPS et fréquence cardiaque d’effort, ne sont pas lues.

Le schéma du journal reste **8**, le pack **1.3.0** et le moteur passe à **0.9.0** pour versionner les règles d’import. Les anciennes sauvegardes et corrections sont conservées. **La recette Health Connect sur le Galaxy S25+ et la conformité V1 complète restent à terminer.** Le guide détaillé et la liste d’essais sont inclus dans les sources : `docs/HEALTH-CONNECT-0.9.0.md`, `docs/RECETTE.md` et `docs/COUVERTURE.md`.
