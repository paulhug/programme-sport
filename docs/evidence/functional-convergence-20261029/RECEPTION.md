# Convergence fonctionnelle — jalon reçu, 29 octobre 2026

Deux défauts de production corrigés et reproduits avant/après : état périmé d’une séance clôturée après RESET_STEP et retour à la source Santé perdu après une longue conversation. **60 cas Robolectric UI distincts, huit data-local, 52 JVM moteur et quatre contrats JVM C1/M6 réussis**. Mesure dense hôte : un test distinct réussi. Cinq parcours natifs reçus avec leurs sources exactes : trois à 42131640, deux après correction des fixtures à 45c9dee6. Aucun passage n’est renommé au SHA d’un reçu documentaire ultérieur.

Branche `codex/integration-experience-190-20261027`, PR #209. Base distante vérifiée avant écriture : **95cfb4d37dc90b779d91297971fcefbfca2d8d2e**. Code du jalon : **45c9dee648bf89d3fb71b26353718d7caf405830**. Le commit portant ce reçu est le HEAD documentaire final ; ses sources produit sont identiques au code qualifié.

## Corrections et inventaire

- `data-local/src/main/kotlin/com/programmesport/LocalStore.kt` : RESET_STEP retirait les séries mais conservait COMPLETED sur l’activité. La contre-épreuve valide produit `expected PARTIAL but was COMPLETED` sur la base. L’état est désormais celui du réducteur : PARTIAL s’il reste des séries, ABANDONED sinon. Identité, instant, sources et métadonnées personnelles restent conservés. Une annulation personnelle CANCELLED reste prioritaire, pour EDIT_RESULT comme RESET_STEP. Le premier correctif 8a22955b avait manqué ce dernier cas (`expected CANCELLED but was PARTIAL`) ; le rouge est conservé et le garde final est reçu depuis 6c69ef7c.
- `app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt` : l’action existante `assistant-return-health` était dans un en-tête paresseux retiré après défilement. Même libellé, même action, désormais dans la navigation existante qui reste défilante en faible hauteur. Le test existant HealthAssistantJourney152Test échoue avant et repasse sans modifier ses assertions. Aucune réponse réduite, dernier tour masqué ou nouvelle interaction ajoutée.

**1 371 fichiers runtime, 1 369 identiques à la base, seulement ces deux deltas.** Aucun build Android, manifeste, dépendance, format, schéma, KDF, permission ou configuration de signature modifié. Les adaptations suivantes concernent le banc et les preuves. Inventaires et SHA-256 : [VALIDATION-HOST](VALIDATION-HOST.json), [runtime exhaustif](RUNTIME-DIFF.json), [source 42131640](QUALIFIED-SOURCE-FILES.json). Les empreintes de la reprise sont dans le contexte versionné [FUNCTIONAL-CONVERGENCE-CONTEXT](../../le-chemin/c0/FUNCTIONAL-CONVERGENCE-CONTEXT.json).

## Histoire et parcours exécutés

Fixture partagée hôte/native : 26 semaines de course et musculation, deux objectifs simultanés, disponibilités, restriction déclarée résolue, référence de suspension explicitement déclarée sous protocole, séances partielles/abandonnées et sortie Outdoor TO_REVIEW. Toutes les données sont SYNTHETIC ; aucune mesure matérielle inventée n’est présentée comme observée. Les antécédents passent par Repository ; les corrections par SessionCommand. Aucun raccourci de projection.

Sur le même journal synthétique : identité séance/activité, correction et relecture, commande rejouée sans nouvelle révision, aperçu P4 invalidé et refus sans écriture, sortie non vérifiée exclue puis revue, restauration Sport répétée et même revue. Le raccord Santé utilise le consentement du journal et le vrai AssistantHealthArchive sur un magasin séparé : absence, accord, correction, fenêtre vide et révocation sans nouvelle ouverture ni valeur sensible. P8 conserve son contrat sportif existant ; aucun apprentissage Santé ajouté.

Les suites existantes complètent les raccords : transactions P4, confirmation/reçu/relecture/annulation, rollback d’une seconde écriture, ABA, reprise et horloge monotone, DST/semaine vide, SelfModel, sauvegardes Sport/Santé/Outdoor et confidentialité. Ces parcours sont complémentaires, pas une revendication de transaction globale. [Matrice et limites](PARCOURS.md).

## Résultats hôte

| Exécution réelle | Résultat |
|---|---:|
| Sélection Robolectric intégrée | 56 cas |
| Contexte Copilote complémentaire distinct | 4 cas |
| Pages Santé data-local | 8 cas |
| Moteur sport/session/temps/SelfModel | 52 cas |
| Contrats JVM C1/M6 rejoués | 4 cas |
| Benchmark dense hôte distinct | 1 cas |
| CI au SHA 42131640, sous-ensemble des cas UI | 37 cas |
| C0 Python | 74 cas |
| Contrats C1 | 8 cas ; 35 scénarios/sept divergences historiques rejoués |
| C5 | 24 tests, dont 74 fixtures négatives |
| Banc natif Python | 102 tests **simulés**, aucune preuve matérielle |

Zéro échec, erreur ou ignoré dans ces résultats finaux. Ne pas sommer la CI ou les passes ciblées avec les mêmes cas locaux. Les JUnit, logs, cas exacts, versions JDK17/JDK21 et empreintes sont conservés. Le benchmark final a son log vert et son JSON ; son JUnit final a été écrasé par une sélection ultérieure et n’est pas inventé. [Correspondance des 25 fichiers de test](HOST-TEST-SOURCE-MAP.json). Les autres tests compilés ne sont pas déclarés exécutés.

## Réception native exacte

| Parcours | Source / run | Résultat |
|---|---|---|
| Longue réponse, vrai IME, 200 %, rotation/recréation, Retour, brouillon et P4 sous une identité | 42131640 / 40872780220 | 1 réussi |
| Retour contextuel et section après les deux Retours | 42131640 / 40872780220 | 1 réussi |
| Six mois de journal, correction/rejeu, recréation, CANCELLED exclu | 42131640 / 40872780220 | 1 réussi |
| 1 095 600 points SQLCipher, périodes, réouverture, ajout/correction et original exact | 45c9dee6 / 40878463347 | 1 réussi |
| Source Santé → quatre tours → preuve → retour à la mesure, consentement inchangé | 45c9dee6 / 40878463347 | 1 réussi |

API34 x86_64, KVM, GPU logiciel. **Sept invocations réelles : cinq succès et deux échecs initiaux, aucun ignoré.** Le premier run reste rouge : le scénario Santé cherchait une preuve après des questions génériques dont le contexte avait été consommé ; le test dense refusait ensuite correctement l’archive déjà alimentée. La reprise pose des questions Santé explicites et passe le test dense avant cette alimentation. Ni garde d’archive vide ni consentement affaibli, aucun pm clear ajouté. [Deux échecs détaillés](NATIVE-42131640.md).

Seules les deux invocations échouées ont été rejouées. Production identique et classe native identique hors méthode Santé : [comparaison](REUSED-NATIVE-INPUTS.json). Les trois premiers succès restent attachés à leur SHA et leur APK ; **les cinq cas ne sont pas revendiqués sur un même nouveau binaire**. SOURCE_REVISION et RECIPE_RUN identifient chaque Debug interne.

- APK applicative 42131640 : SHA-256 `55a7cf78a1a23d50b1902264097afc875871bfb7f4ac4d1614f7027d9947d682`.
- APK applicative 45c9dee6 : SHA-256 `5c17f94a9c4bd46c9f2a4222c0d7c58c9bddcd27adcee0d617d9b24ab965171e`.

Les deux APK sont internes, aucune livraison utilisateur. [Validation, méthodes, durées et empreintes](VALIDATION.json), preuves originales [42131640](native-42131640/accelerated.json) et [45c9dee6](native-45c9dee6/accelerated.json). Les ZIP de preuve ont été vérifiés par SHA-256 avant extraction ; tous leurs JSON sont conservés à l’octet.

Les huit marqueurs IME et cinq géométries sont reçus dans le premier run ; paysage à 200 % après recréation : saisie/envoi à 383 px, bord du clavier à 394 px et fil de 49,52 dp. L’arbre Android n’atteste pas TalkBack. Les contrôles 360 dp clair/sombre/200 % hôte ne sont pas renommés mesures Galaxy.

## Santé dense : coût actuel, aucune accélération revendiquée

Deux jeux synthétiques distincts de 1 095 600 points : hôte, 60 fenêtres mensuelles sur cinq ans (jours absents inconnus) ; natif, 3 652 enregistrements sur cinq ans, deux sources. Les chiffres ne sont pas comparés comme un avant/après matériel.

Hôte : trois lectures froides de projections 3 036,95 / 2 541,67 / 2 343,86 ms ; cinq lectures chaudes 0,79–2,30 ms ; nouveau magasin/cache persistant 67,93 ms ; changement de période 6,01 ms ; exclusion 219,70 ms ; restauration 179,04 ms ; ajout 93,11 ms. [JSON](health-dense.json).

SQLCipher/ART actuel : ouverture/clé/schéma 2 434 ms, ingestion/confirmation 184 320 ms ; première agrégation annuelle **34 841 ms**, premier progrès d’index à 406 ms ; lecture chaude mensuelle 19 ms ; réouverture annuelle 2 759 ms ; autre année 890 ms ; jour 25 ms ; après ajout 2 827 ms ; après correction 3 604 ms. Les décomptes exacts, deux sources, précision temporelle et original inchangé sont vérifiés. [Mesures natives](native-45c9dee6/native-dense-health/fine-history.json).

« Froid » vise les projections dérivées avant leur première construction, sans purge OS/JIT ; « réouverture » ne prouve pas une mort physique de processus. Ces temps mesurent les lectures backend, pas le délai d’affichage Galaxy. Le parcours initial des points et sa projection persistante restent coûteux ; aucune élimination sûre et causalement démontrée de ce travail n’a été établie. Aucun contrat, point ou consentement n’a été sacrifié pour un gain. **La dette de première lecture reste ouverte et mesurée.** Aucun code de lecture Santé n’est modifié par ce lot.

## SQLite, intégrité et réserves

Deux connexions Framework SQLite au même fichier : transaction retenue par barrière, second écrivain refusé atomiquement, rollback puis retry/réouverture avec integrity_check=ok. C’est une contention construite, **pas la reproduction de PHANTOM-02**. Les tests de restauration couvrent succès/refus, mot de passe incorrect, corruption/schéma, annulation, conflits, priorité locale, consentement local, répétition, nettoyage et exception primaire conservée. Ils restent hôte ; la mesure SQLCipher dense ne qualifie pas une restauration physique Galaxy.

PHANTOM-02 reste ouvert : conserver phase, catégorie SQLite, interruptions et durées sans payload, puis reproduire causalement avant correction. SEC-O2 reste inchangée. Archives Sport, Santé et Outdoor indépendantes. Galaxy, TalkBack réel, Samsung/Health Connect propriétaires, GPS, poids Gemma et mort de processus physique non qualifiés. [Recette Galaxy : lectures et écritures de journal de test séparées](RECETTE-GALAXY.md).

## Échecs et tentatives conservés

Les répertoires baseline/red/red-runtime, first-targeted, consolidated-red et cancelled-reset-red conservent les échecs : fixture d’unité d’objectif refusée puis corrigée selon GoalMeasure.REPS.unit ; COMPLETED périmé ; setting synthétique invalide ; vérification d’original trop grande pour un détail borné (utilisation de l’historique source exact, sans élargir la limite) ; import SeriesKey manquant ; hypothèse incorrecte d’absence de métadonnées de refus ; retour Santé existant manquant ; puis CANCELLED ressuscité dans le premier correctif. Aucun validateur ni assertion métier existante supprimé pour obtenir du vert.

Une sélection Gradle multi-tâches mal filtrée a été interrompue ; aucun résultat partiel crédité, sélection explicite rejouée. Les runs 40870205962/8a22955b et 40871541299/6c69ef7c ont été annulés en compilation, sans instrumentation. Le décompte du reçu CI 33 a été corrigé à 37 après ajout des quatre cas Repository, avant son exécution. Les deux échecs natifs du run 40872780220 restent rouges malgré la reprise verte.

## Fondations, coordination et décisions réservées

C0/C1/C5 déjà reçus ne sont pas réintégrés ; données/corpus inchangés. 47 périmètres M4 PROPOSED, relation candidate non approuvée, cinq soutiens M6 PROXY, runtime_enabled=false, dispatch_enabled=false, adaptateurs NOT_IMPLEMENTED, **C2 fermé**. Aucun programme préfabriqué ni interface Ambition ajoutée. Les gardes historiques restent attachées à leurs SHA ; le contexte fonctionnel n’autorise que les chemins examinés et leurs empreintes exactes.

Les six documents d’autorité sont identiques à l’ancêtre Claude ab208a6a ; [preuve](AUTHORITY-CHECK.json). #237 non reçue ; #238 observée d’abord à 613e3c25 puis 2bfdcee8, non reçue. Branches sources et main préservés. Pas de Release, nouvelle clé manuelle, permission sensible ou modification de chiffrement.

À Claude, sans trancher : **quels périmètres parmi les 47 M4 approuver, subdiviser ou refuser, et quel statut donner à leur relation adapts_to candidate ?** Décisions séparées sur #237 (dont modality=row), consolidation #238, admission des méthodes C5 et accord consigné avant toute éventuelle ouverture C2.

[Commandes de reproduction](REPRODUCTION.md). Le reçu final de #209 donne le HEAD documentaire ; les sources effectivement exercées restent celles du tableau ci-dessus.
