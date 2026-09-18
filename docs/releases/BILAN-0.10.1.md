# Programme Sport 0.10.1 · bêta et sécurité

Cette bêta conserve les développements précédents et renforce les points d’entrée de l’application. Les séances, la progression, les cartes et le suivi Health Connect restent inclus. Les sources et un point de reprise ont été sauvegardés pendant cette étape.

## Corrections principales

- **Débogage désactivé dans la bêta distribuée.** La 0.10.0 l’avait hérité de la variante de développement. Le contrôle du véritable APK empêche maintenant cette régression.
- **Dépendances examinées et Guava mise à jour** après détection de deux avis de vulnérabilité connus. Les versions et empreintes de dépendances sont conservées ; les builds ordinaires les vérifient.
- **Imports et carte renforcés** : limites de taille/profondeur, UTF-8 strict, contrôle des dimensions des images avant décodage, destinations HTTPS restreintes et redirections refusées.
- Un fichier invalide efface l’ancien aperçu de restauration, sans changer le journal. Une entrée supprimée sans fait antérieur ne transmet plus son contenu résiduel au parseur Health Connect.
- L’export CSV neutralise les cellules qui pourraient être interprétées comme des formules. Le JSON destiné à la restauration conserve les faits.

## Résultats

**260 tests automatisés réussis** : 142 moteur, 40 services/connecteurs et 78 Android locaux, dont **15 nouveaux tests de sécurité**. Aucun échec ni test ignoré. Android Lint : **0 anomalie**. Les cinq tâches ont réussi lors de la construction finale en mode de vérification des dépendances strict, sans réécriture des verrous ou empreintes. Les **16 contrôles de sécurité de l’APK** passent. La signature est identique à celle de l’essai 2.

L’analyse OSV du **16 septembre 2026** couvre les **116 coordonnées Maven runtime** résolues et ne renvoie aucun avis connu pour ces versions. La première analyse en signalait deux pour Guava 31.1-android ; l’APK utilise maintenant **33.7.1-android**. L’absence d’alerte n’est pas une garantie d’absence de faille.

La revue détaillée et les limites sont dans `docs/SECURITE-0.10.1.md`, les preuves dans `docs/evidence/`. Le conditionnement contrôle aussi l’identité de l’application, la signature et l’empreinte des sources testées. Le schéma reste **9**, le pack **1.3.0** ; version Android **0.10.1, code 15**, moteur **0.10.1**.

## Installation de la bêta

1. Dans l’application actuelle, exporter le journal JSON et le conserver.
2. Installer **Programme-Sport-0.10.1-essai2.apk** par-dessus **Programme Sport · essai 2**, sans désinstaller. La signature reste la même que celle des versions essai 2 depuis 0.4.2.
3. Vérifier l’historique, une séance, la carte et l’export/restauration. Les scénarios détaillés sont dans `docs/RECETTE.md`.

Les tout premiers APK debug avaient une autre identité/signature : leur journal se transfère par export puis restauration dans essai 2. La mise à jour n’ajoute aucune permission de lecture supplémentaire.

## Limites et suite

Ces contrôles réduisent des risques précis ; **ils ne garantissent pas un risque nul** et ne remplacent pas un test d’intrusion indépendant. La validation des permissions système, du fournisseur Health Connect et du Keystore sur ton Galaxy S25+ reste à effectuer. Les exports volontaires sont des fichiers lisibles, à conserver dans un emplacement choisi.

Le cahier des charges initial et tous les ajouts restent la référence. La synchronisation automatique Health Connect, Samsung direct, Strava, l’identité de publication durable et les autres éléments de la V1 restent ouverts. Cette étape livre une bêta de sécurité ; elle ne déclare pas la V1 terminée.
