# Point de reprise — lot interne 0.16.0

Dernière bêta envoyée : 0.15.0. Le lot 0.16 reste interne : ne pas envoyer de petite bêta pour les seules bornes du matériel ou un correctif invisible. L’utilisateur veut plusieurs intégrations dans une même livraison et une liste d’essais groupés.

## Réalisé dans ce lot

- Machines : bornes min/max, charge exacte au moment de préparer l’exercice, anciennes listes conservées jusqu’à enregistrement explicite. Les masses ajoutées à tare inconnue restent distinguées des totaux.
- Adaptation : échauffement spécifique facultatif pour les 22 mouvements contrôlés à dose facile, choix de charge, aperçu et confirmation ; liens et résultats conservés après remplacement, retrait, répétition et annulation.
- Verrou local facultatif : biométrie forte/code système, protection des captures, brouillons conservés, contrôle des annulations et réponses périmées. Aucun nouveau SDK ni domaine réseau.

## Vérification et sauvegarde

457 tests passent : 189 moteur, 56 connecteurs, 212 Android locaux. Aucun échec ni test ignoré. Les cinq tâches ont réussi en 227.31 secondes avec vérification stricte des dépendances. Lint : aucune erreur, deux recommandations UseKtx documentées. Le conditionnement contrôle encore les sources, la signature attendue et les 22 contrôles du binaire, avec neuf tests des outils de sécurité. Le résultat exact du lot est dans evidence/verification.json.

Empreinte des sources compilées : 826736366c8b4b599958b37ba215247578248db533681c9c2783f7187c7d9f4f. Application 0.16.0/code23, moteur0.16.0, schéma12, pack1.3.0. Candidat APK assemblé pour vérification interne seulement. Lire LOT-0.16.0.md, SECURITE-0.16.0.md et RECETTE-GROUPEE-0.16.md.

Les outils temporaires ont été reconstitués sous le dossier toolchain/runtime du workspace ; les pointeurs locaux java17-home, java21-home, android-sdk, gradle-home et build-root ont été actualisés. Sept métadonnées absentes ont été vérifiées auprès de Maven Central avant ajout, sans accepter de divergence ni désactiver les contrôles. Une image JDK dérivée incomplète a été régénérée. La clé essai2 reste séparée des sources.

## Suite

Les exigences initiales et tous les ajouts restent applicables. Consulter COUVERTURE.md pour les limites V1 ; ce lot ne livre pas les connecteurs directs Samsung/Strava ni les échauffements spécialisés lourds. La recette réelle du verrou sur Galaxy et les autres essais physiques seront regroupés dans une prochaine bêta utile. Continuer les sauvegardes intermédiaires et conserver les gates de construction, de sécurité et d’intégrité.
