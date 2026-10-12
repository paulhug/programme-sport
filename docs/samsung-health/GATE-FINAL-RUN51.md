# Gate Run51 — correction du retour physique Run50

Branche `chatgpt/samsung-health-android-043`, **0.44.0 / code 54**, package Preview et signature
historiques. Mandat : DIRECTIVE-RUN51, en complément de la directive Run49. Reprise depuis le
GitHub actuel, sans recommencer le cycle. Les deux références physiques Run50 sont conservées :
inspection tactile d’un point de courbe, pause/reprise différée d’une séance.

## Gate local

| Contrôle | Résultat |
| --- | --- |
| Kotlin/JVM/Robolectric, six modules | **1 737 tests**, 0 échec, 0 erreur, 0 ignoré |
| Répartition | domaine 83 ; moteur 874 ; contenu 3 ; connecteurs 115 ; stockage 30 ; UI 632 |
| Outillage Python | **154/154** |
| Contrôles statiques | **12/12** |
| Lint Preview | **0 erreur / 26 avertissements** |
| Avis OSV runtime verrouillé | réponse complète, **128 coordonnées**, aucun avis retourné |
| Avis OSV outillage réellement résolu | réponse complète, **134 coordonnées**, aucun avis retourné |
| Historique local accessible avant ce checkpoint | **34 commits / 2 074 couples chemin–blob**, aucune détection non autorisée |

SDK Samsung officiel 1.1.0 réel, 501 608 octets, SHA-256
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654`.
Vérification stricte des dépendances, cache de build désactivé. Les preuves sont dans
`docs/evidence/run51-final`. L’analyse de secrets est heuristique et limitée à l’historique
local accessible plus l’index final contrôlé séparément ; le blob SDK privé non référencé
sur GitHub n’est pas présenté comme faisant partie de cet historique.

Le gate a reproduit la disparition du raccourci de programme de course après insertion de
Santé dans le catalogue. Cause corrigée : sélection explicite des destinations de l’accueil,
au lieu de `take(8)` sur l’ordre du catalogue. Les recettes existantes de création/reprise,
inchangées, passent ensuite et entrent aussi dans la sélection CI.

Les contrats de tests anciens ont été adaptés aux dates internes auditées, reçus nommés,
chargement du JSON hors UI et purge hors ligne Keystore explicitement déléguée sur JVM.
Un nouveau contre-test garde volontairement une session sans dates et exige son exclusion
des comparaisons sans modification du brut. Les rapports moteur locaux invalides après
`EOFException` ont été nettoyés et le module entièrement rejoué.

Le gate corrigé a exécuté les six modules ; seule une assertion nouvellement ajoutée au reçu
confondait l’ID de révision avec l’ID d’entité. Après correction du test, les **six tests** de
`AssistantThreadContentTest` ont été rejoués avec succès. Cette suite remplace exactement
son ancienne version dans le rapport global ; aucun double compte. Aucun code produit n’a
changé après le gate complet. Le JSON conserve volontairement le HEAD parent `61f34ae` et
`sourceDirty=true` : les corrections testées étaient encore non commitées. La CI signée doit
ensuite utiliser le SHA propre exact consigné au dispatch, pas ce HEAD parent.

## Preuves déterminantes du lot

- Mémoire : ancien chemin de liste en OOM sous heap 256 Mio avec 438 000 points synthétiques ;
  même corpus indexé consultable sans retenir les séries fines. Ce mécanisme est reproduit,
  pas la cause exacte du crash privé Galaxy sans sa trace.
- Volume mixte : trois ans, 3 756 records, 1 576 800 points FC HC et 188 400 points Samsung,
  137 622 496 octets bruts conservés en 1 095 pages ; consultation, détail et réouverture.
- Dates : réalisation de mars importée/modifiée le 4 octobre, plusieurs familles Samsung/HC,
  comparaison source/épisode ; sessions contradictoires signalées et exclues, jamais déplacées.
- Assistant : requêtes typées bornées locales, calculs/dates/unités déterministes, cinq demandes,
  provenance/limites, accès désactivable, aucun JSON/GPS/notes fournisseur envoyé au modèle.
  Réponses sans données distinctes d’une absence de capacité. Reçus et IDs canoniques vérifiés.
- Outdoor : cas IGN publics Ceillac circuit et arrivée ouverte, ordre et déplacement tactile
  des étapes, recréation, retracements et accès exposés ; aucune connexion inventée.
- Hors ligne réel : 212 réponses WFS publiques collectées puis rejouées dans le pipeline Kotlin,
  135 296 145 octets reçus, 16 549 531 octets chiffrés conservés, 200 pages, trace de 1 077 points
  inchangée. Sonde sous 256 Mio, nouveau magasin sans HTTP, zoom détaillé près de Sainte-Anne.
  La collecte réseau réelle est distincte du rejeu logiciel ; aucun mode avion Galaxy prétendu.
- Confidentialité/intégrité : pages chiffrées et manifeste atomique, interruption/remplacement,
  clé incorrecte, corruption, liens symboliques et pagination répétée ; sauvegardes santé
  additives, navigation/restauration, permissions et imports hostiles couverts par les suites.

## Limites et construction signée

SQLCipher/Keystore matériel, IPC Samsung/HC, mémoire/batterie du Galaxy, arrêt réel du processus
et recette mode avion restent à constater sur appareil. Les résultats SQLite de bureau,
Robolectric et JVM ne les remplacent pas. Les données privées d’octobre n’ont pas été déplacées
sur une hypothèse. Les surfaces, pentes, POI et accès cartographiques restent des indications
de source, pas une garantie de sécurité ni d’exhaustivité. Routage/recalcul hors ligne, GPS live,
relief ombré et grille altimétrique ne sont pas ajoutés par ce lot.

Le prochain dispatch autorisé construit l’unique APK substantiel. `publish_release=false`,
aucun tag/Release, clé Preview historique. Le contrôle final exige 34 définitions de classes
réelles dans les DEX, la signature, le package/version, l’identité source et l’audit APK.
À ce checkpoint local, aucun nouvel APK n’est encore signé ni présenté comme livré.

## Clôture signée — 4 octobre 2026

Le checkpoint ci-dessus a été construit depuis le SHA propre exact
`58dc4f9cf4b4d046bbf8c4fcb8dba6ab1ce1c119`. **Un seul dispatch**, Run51 `37209464562`,
`publish_release=false` ; succès final à **15:14:46 UTC**. Une première tentative a échoué
sur une exception de Looper dans un test Compose, avant assemblage. Après contrôle ciblé
inchangé **3/3**, le job échoué a été rejoué dans le même run : **1 428 tests CI / 323 UI**,
zéro échec/erreur/ignoré. Le gate local 1 737 / 632 UI n’a pas été relancé ; les périmètres
local et CI sont distincts. Incident détaillé conservé, pas de cause définitivement corrigée
revendiquée. Aucun code produit, test, workflow ou secret de signature modifié.

Lint et assemblage signé réussis. APK **94 401 037 octets**, SHA-256
`05bbe6049d3b6e044c7f0d4eb2c17113057d1ac43de0ebf1a80a004ae0b0dc82`.
Contrôles répétés sur le fichier téléchargé : digest ZIP/API, SHA APK/CI, source embarquée,
package/version, certificat historique, **22 contrôles APK et 34 classes DEX requises**.
SDK/pointeur et clé éphémères nettoyés selon la procédure ; aucun tag/Release créé.
Manifeste complet dans HANDOFF et preuves dans `docs/evidence/samsung-run51`.
La suite est la recette Galaxy, pas un nouveau build pour cette passation documentaire.
