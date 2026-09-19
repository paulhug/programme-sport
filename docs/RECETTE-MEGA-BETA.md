# Recette de la méga-bêta 0.32

Bêta 0.32.0/code42 publiée : [Release v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta). Source validée : `19bac9f1f989e46eb0341402223de9b30a614fe0`. Gate complet : `35424661998` (807 tests, Lint 0/8, OSV 127+134 sans avis). Build signé : `35424833059`. APK SHA-256 : `e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`. Preuves dans `docs/evidence/beta-0.32.json`.

**Cycle de stabilisation post-0.32 validé et méga-bêta stabilisée** : source `584cd19b15dc17fb3be10b5657d0355bd94a47a1` sur `cycle/mega-beta-90`. Gate complet [35458936669](https://github.com/paulhug/programme-sport/actions/runs/35458936669) réussi à 100 % (tests applicatifs, non-régression assistant, assemblage Debug, Lint Debug 0 erreur, audit historique 0 finding). Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) réussi avec le certificat historique Preview : APK `Programme-Sport-0.32.0-mega-beta.apk` et `Programme-Sport-0.32.0-essai2.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`, audit statique réussi, secrets masqués). Uploadé sur [Release v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta). Les essais physiques sur téléphone peuvent reprendre sur un binaire entièrement sécurisé (`release_go=false`).

## Parcours intégrés à essayer sur téléphone

1. **Programme complet** : créer un programme avec plusieurs objectifs libres, une performance d’exercice et un objectif existant ; réordonner, conserver une exception, quitter/revenir au brouillon, puis valider depuis le bouton fixe. Modifier une priorité individuelle héritée. Mettre le programme en pause puis le réactiver : les enfants restent conservés et leur participation au Coach suit le programme.
2. **Assistant local** : dans Assistant, télécharger les poids vérifiés (3,66 Go) ou importer le fichier du catalogue. Tester une phrase associant douleur, activité passée et demande d’adaptation. Vérifier chaque date, intensité et quantité avant confirmation. Aucun calcul ne doit traiter une activité prévue comme réalisée.
3. **Conversation et programmes** : demander l’ouverture d’un programme par son nom, reprendre un ancien fil, utiliser une référence telle que « mets cet objectif en pause ». Une référence ambiguë doit demander une précision. Essayer la création d’un programme avec plusieurs objectifs libres ; aucune cible chiffrée ne doit être inventée.
4. **Mémoire ancienne** : rechercher une douleur ancienne, des mesures datées ou une course d’environ une distance précise. Parcourir les résultats plus anciens et les anciennes conversations. Une correction doit remplacer le fait courant dans les recherches.
5. **Conflits de sources** : prévisualiser un TCX, importer puis réimporter le même fichier. Vérifier une activité unique et la provenance. Deux activités compatibles ambiguës doivent provoquer une demande d’arbitrage, sans fusion arbitraire ni écriture partielle.
6. **Sécurité** : vérifier les validations système indépendantes pour export/restauration/effacement. Une phrase demandant export, suppression ou envoi cloud ne doit jamais suffire. Utiliser des données de test pour les parcours destructifs ; aucun effacement réel n’est requis par cette recette.
7. **Présentation** : comparer Simple/Avancé/Expert sur le même journal ; les prescriptions ne doivent pas changer. Ouvrir les explications et sources de la bibliothèque hors ligne. Tester police agrandie, lecteur d’écran et navigation Retour.
8. **Continuité** : installer la mise à jour sans désinstaller l’ancienne application, retrouver le journal et une séance existante, redémarrer l’appareil, vérifier Health Connect avec les permissions choisies.

## Mesures matérielles attendues, non prétendues réalisées

Premier chargement et latence des réponses locales, mémoire disponible, chauffe, consommation de batterie, reprise d’un téléchargement interrompu, comportement après passage en arrière-plan. Les résultats CPU GitHub ne prédisent pas ces mesures Galaxy.

## Fonctions restant explicitement indisponibles

Le cloud IA ne transmet rien : fournisseur et transport payants non configurés. Samsung direct nécessite un accès externe au SDK/partenariat ; Health Connect reste disponible. Strava OAuth n’est pas activé ; l’import TCX reste utilisable. Aucun canal documentaire distant ni synchronisation multi-appareils n’est annoncé fonctionnel. Les documents de couverture conservent les exigences V1 ouvertes ; aucun pourcentage n’est déduit des commits.
