# Bilan — bêta cumulative Programme Sport 0.29.0

**0.29.0 / code 38**, identité essai 2, Room 16 et pack1.6.0 conservés. Dix lots regroupés après la 0.28. Tous les ajouts et correctifs des versions antérieures restent intégrés ; les directives ne sont pas remplacées. La recette téléphone peut attendre.

## Ce qui change

- **Objectifs plus faciles à créer et gérer** : plusieurs propositions depuis une phrase, sans réseau, à relire et confirmer ensemble ; recherche, filtres de statuts et tri des échéances ; historique daté des révisions.
- **Analyse choisie par source** : tests guidés, séries de travail et mesures de différentes provenances accessibles séparément ; écart à la cible, progrès observé et raisons précises d’abstention.
- **Coach adaptable** : préférence pour la prochaine séance ou qualité, durée disponible appliquée aux séances entières, en conservant les règles de sécurité et tous les blocs.
- **Besoins multisports expliqués** : tableau par qualité, objectifs concernés, expositions retenues et détail des contributions réelles ; changements factuels depuis la dernière décision, y compris corrections d’activités.
- **Traitement des historiques amélioré** : décodage partagé, calculs importants hors du fil d’interface, résultats devenus obsolètes ignorés et validation des restaurations en arrière-plan. Une mesure nouvelle est maintenant intégrée immédiatement au calcul, même si l’écran était déjà ouvert.

Les dix lots et leurs preuves sont détaillés dans `docs/CYCLE-0.29.md` et `docs/COUVERTURE.md`.

## Tests réellement exécutés

Validation complète réussie en 404,39 s, avec vérification stricte des dépendances : **696 tests** (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Les cinq tâches requises ont réussi, dont assemblage Preview et lint. **14 tests Python** réussis (9 barrières de sécurité, 5 restauration de l’outillage). L’APK exact passe **22 contrôles de sécurité**, la vérification de signature et les contrôles de ses 8 bibliothèques natives et de leur alignement 16 Ko. Lint : zéro erreur, 3 avertissements (EmptySuperCall et UseKtx × 2). Audit des 124 coordonnées de dépendances d’exécution : aucun avis retourné. Sept coordonnées d’outillage restent signalées. Aucun nouveau test physique, natif SQLCipher ou Play Protect n’est revendiqué.

Les tests Android locaux utilisent Robolectric et une base en mémoire. Ils couvrent notamment création/confirmation, recréation d’écran, objectifs invalides sans écriture partielle, concurrence des réglages, révisions et restauration, choix de source, contributions escalade/grip, anciens parcours et calcul concurrent obsolète. Un scénario porte sur 3 000activités. Ces tests ne constituent pas une mesure de performance sur Galaxy ni un nouveau test natif SQLCipher.

## Checkpoint précédent conservé

Le checkpoint immuable **0.28.0 / code 37** contient l’APK original, les sources exactes, le changelog complet, les preuves des tests, les bugs et limites et le point de reprise. Il n’a pas été écrasé. Un complément séparé fournit une reconstruction réellement vérifiée à l’identique après réutilisation du seul bloc public de signature conservé ; toute autre divergence est refusée.

APK0.28 de référence : `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc`.

## Installation et test ultérieur

Installer l’APK0.29 par-dessus **Programme Sport · essai 2**, sans désinstaller, après conservation d’une sauvegarde chiffrée. La même signature et le code supérieur sont vérifiés ; la conservation du journal de votre téléphone reste à constater à l’installation. Vous pouvez passer directement de 0.27 à0.29 cumulative sans tester0.28 entre les deux.

Trois parcours regroupés suffisent : créer/gérer les objectifs ; adapter et effectuer une séance ; analyser puis conserver/restaurer les données. Ils sont détaillés dans la recette. Aucun test immédiat n’est nécessaire pour préserver ces versions. Le succès Play Protect rapporté pour 0.27 ne vaut pas verdict du nouvel APK.

## Limites et risques connus

L’assistant de phrases utilise une grammaire restreinte, explicitement affichée. Il exige une date complète et refuse une formulation inconnue ; les formulaires restent disponibles. Le budget estime la durée hors transitions. La préférence expire après 24 h ou une activité effectuée après le choix ; elle ne contourne aucune restriction.

Les prévisions restent conditionnelles. L’historique d’objectif affiche au plus100 révisions et les contributions20 activités ; le journal complet reste conservé. Les analyses et la restauration utilisent encore la mémoire :3 000 activités testées ne constituent pas une capacité maximale garantie.

Sept coordonnées d’outillage avec avis connus restent à traiter dans une mise à jour dédiée. Le rapport de sécurité les identifie. Health Connect réel, veille/Doze, arrêts de processus, ergonomie/accessibilité Galaxy et tests natifs SQLCipher/Keystore restent à recetter. Les 11tests natifs de 0.21 sont historiques, non rejoués. Les fonctions effectivement simulées dans les tests ne sont pas présentées comme validées chez leurs fournisseurs réels.

La périodisation complète jusqu’à compétition, la fatigue musculaire détaillée, certaines intégrations et le KnowledgePack distant signé restent ouverts. **V1 complète non déclarée ; release_go=false.**

## Identifiants de livraison

- Version : 0.29.0 / code 38.
- APK SHA-256 : `263164500d15a17045b5292265576ac7f9479e74f7ea3151ab54e941f9abde66`.
- Empreinte des sources compilées : `85f0ab9fcbb48c2d4230565b055626902592897754b74297a0bb952ee7d7fb2f`.
- Certificat SHA-256 : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.
- Taille APK : 39652862 octets.

Le certificat privé est conservé séparément et exclu des archives. Le changelog cumulatif, les sources, les instructions, les résultats détaillés et la passation sont inclus dans l’archive de cette version.
