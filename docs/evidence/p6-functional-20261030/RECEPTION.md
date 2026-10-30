# P6 — « Et si… » opérationnel dans le Fil et le Planning

Base reçue : **9ae7b0b984a6a0432fc5ff32d46d32361fac8cb7**. Checkpoint de code/recette : **f5d7c0064d4000f8b63b00ae37b44ef4a30821c3**, code fonctionnel introduit par 53a70d4d. Complément hôte de cinq ans : **d9bf39ae77243e61dcab6a5ad4b3e249b26b839a**, production et AndroidTest strictement identiques au checkpoint. Le HEAD documentaire final est le commit portant ce reçu, publié dans #209 ; aucun nouveau code qualifié n'est inventé à son SHA.

## Fonctionnement reçu

La chaîne intention typée → SimulationRequest → TrajectorySimulator → SimulationReport → SimulationFutureAdapter → FutureArm → FuturesCompare2027 est raccordée dans les deux vrais hôtes. Pas de seconde comparaison ni de moteur reconstruit. Neuf choix paramétrés : sans modification, plafond d'une séance proposée, temps hebdomadaires déclarés, suspension d'engagement, échéance, indisponibilité civile, discipline en pause, sans matériel et retrait de propositions conditionnelles. Les cibles doivent exister ; dates et valeurs requises restent explicites. Les autres types avancés du moteur, notamment l'éditeur de restriction médicale temporaire, ne sont pas tous exposés par ce panneau. Aucun analyseur de texte ni nouvel aiguillage par qualité.

Jusqu'à trois lectures indépendantes, lancées à la demande. La comparaison de Claude conserve « Tel qu'il est » / « Sous hypothèse », sources, causes structurées, refus réels, préfixes datables, propositions sans date et inconnus. L'échéance déplacée ne garantit aucune réussite. Le plafond de propositions ne raccourcit pas les cours déclarés. La déclaration de discipline en pause n'est pas annoncée comme la suppression de ses engagements. Pas de fourchette physiologique ni de TimelineProjection fabriquée.

La sélection est commune Fil/Planning, conservée dans la ViewModel lors d'une recréation. Calcul moteur/adaptateur/comparaisons hors thread principal ; un changement d'alternative ne recalcule rien. Session ancrée à un instant affiché ; recalcul explicite disponible. Révision du journal, changement de contexte ou expiration retire l'ancien résultat. Une première émission tardive différente invalide aussi la lecture. Le résultat d'un noyau synchrone déjà lancé peut terminer son travail CPU, mais sa publication périmée est rejetée ; mutex pour éviter deux noyaux concurrents. Pas de prétention d'annulation interne du noyau.

Cache privé à la ViewModel : trois lectures au maximum, total de 65 536 événements datés, maximum 32 768 par résultat. Entrées : 10 000 activités, 10 000 séances, 64 objectifs, 2 000 tests, 32 engagements actifs, 1 024 exceptions et 50 000 têtes ; refus entier au dépassement. Aucune persistance ni cache global déchiffré. L'arrêt complet du processus ne restaure aucun rapport P6 en situation réelle ; cette propriété du code n'est pas présentée comme un kill natif exécuté.

Le panneau ne propose aucune adoption et ne prépare aucune action P4. Aucun journal, objectif, Planning, consentement, archive Santé ou mémoire Assistant n'est écrit par la simulation. Les tests P4 existants conservent leurs validations/reçus/annulations, et les cartes périmées restent refusées.

## Corrections démontrées

- Carte d'adoption historique : changer seulement movedDay/movedStartMinute d'une exception MOVED échappait à l'empreinte ENGAGEMENTS. Rouge réel conservé, champs de cible et libellés de faits désormais inclus. Empreinte de faits uniquement, pas de changement KDF/clé/format.
- Même total hebdomadaire sur d'autres jours : comparaison faussement identique à long horizon. Rouge réel conservé ; la carte des jours déjà validée par WeeklyBudgets est transmise comme métadonnée de lecture et comparée. Aucune règle de prescription modifiée.
- Budget et échéance désormais visibles même sans différence de barre. Chaque bras utilise son fuseau d'affichage ; les semaines sans événement connu ne sont plus comprimées. Les écarts sont paginés, sans supprimer les suivants.
- Les chiffres AVENIRS jusqu'à l'horizon court excluent les cours plus lointains reçus par P5 ; ces cours restent disponibles dans la lecture étendue du Fil. Pas de redéfinition des faits ou de l'étendue Santé seule.

Les erreurs intermédiaires de pilote, le rouge de première émission tardive et les contrôles de scellement rouges sont conservés dans development/. Aucun ancien échec n'a été supprimé ni assertion métier retirée pour obtenir du vert. Voir DIAGNOSTIC.md et SCENARIOS.md.

## Inventaire et frontières

**15 fichiers main**, dont trois nouveaux, **1 360 identiques à la base** sur 1 375 chemins actuels ; zéro suppression. Empreintes et inventaire exacts dans PRODUCTION-INVENTORY.json et PROTECTED-RUNTIME.json. Deux lignes de modèle et une ligne de construction exposent la répartition hebdomadaire ; aucun algorithme Coach/SportPlanner changé. LocalStore.kt, AssistantScreen.kt, lecteurs/projections Santé, manifestes, Gradle Android, schémas, archives, chiffrement et signature inchangés.

C0/C1/C5 restent documentaires ; 42 capacités, 47 M4 PROPOSED, relation candidate, cinq M6 PROXY, runtime_enabled=false, dispatch_enabled=false, adaptateurs NOT_IMPLEMENTED, **C2 fermé, C4 non ouvert**. Les reçus P5/Santé et les propositions C0 historiques restent byte à byte intacts. Le propriétaire documentaire legacy.simulator demeure épinglé à sa source historique ; le delta P6 courant est scellé séparément, sans transfert de qualification à cette nouvelle source. Le contre-test refuse son altération malgré le sceau historique.

Aucun programme préfabriqué, permission sensible, clé manuelle, signature nouvelle, APK utilisateur, Release, merge main ou modification des branches Claude/GrokBot. PHANTOM-02 ouvert, SEC-O2 inchangée, archives indépendantes. Les précédentes qualifications restent associées à leurs SHA, pas recompilées pour les recompter.

## Qualification et mesures

**Campagne [41004870441](https://github.com/paulhug/programme-sport/actions/runs/41004870441), job 123897378633, réussie au SHA f5d7c006.** Archive de preuves reçue : 1 291 577 octets, SHA-256 `6df0185d4a92a3f630d11ba9c9edd47d38c96d41083e0d5ded2bdd8417e0ca66`, vérifiés avant extraction. Checkout/arbre, SHA d'événement, XML, identités des cas, empreintes des captures et APK recoupés indépendamment ; voir VALIDATION.json, CI-ARTIFACTS.json et native-f5d7c006/.

| Exécution réelle | Cas distincts | Échecs/erreurs/ignorés |
|---|---:|---:|
| JVM CI : moteur 46, expérience 16, contrôleur pur 7 | 69 | 0/0/0 |
| Robolectric CI | 24 | 0/0/0 |
| Complément Robolectric cinq ans d9bf39ae, nouveau cas | 1 | 0/0/0 |
| **Total hôte non dupliqué** | **94** | **0/0/0** |
| **Instrumentation P6 API34/KVM/ART/SQLCipher** | **1** | **0/0/0** |
| Python C0/C1/C5 preuves/C5 protocoles/banc | 82/20/26/52/110 | 0 |

Les répétitions de développement et les rouges ne s'ajoutent pas à ces totaux. Les 290 cas Python incluent des simulations de banc, qui ne deviennent jamais des instrumentations. Les trois APK Debug nécessaires ont été compilées ; seule la méthode native P6 indiquée a été instrumentée, pas les autres classes ni les tests de bibliothèque. Les huit anciennes instrumentations ne sont pas rejouées. Un succès natif au premier essai pour cette nouvelle méthode, 88,36 s avec préparation ; aucun résultat Galaxy présumé.

Natif : journal synthétique de **36 activités**, trois hypothèses, horizon 2 000 jours. Clavier logiciel réellement visible dans la fenêtre du formulaire, vrais hôtes Fil/Planning, choix conservé, texte 200 %, paysage/recréation, journal identique avant correction canonique explicite, puis retrait du rapport périmé. Calcul moteur + adaptateur + comparaisons : **1 598 ms** ; demande → résultat observé par le test : **2 939 ms**. Cette seconde mesure comprend lecture/synchronisation UI ; ce n'est pas un temps d'animation ni un premier pixel mesuré. Le cas natif n'est pas présenté comme un journal de cinq ans ou de 10 000 activités.

APK interne de laboratoire : application SHA-256 `20a0915353f7538d9014e4ce3023accf2b465ca6d580f86976c0f5cc1115f695`, test SHA-256 `d4a872ac8a31dc39ce747482baecf44e980f153bad4e78a250ff8cee1ea26298`. Recoupés entre fixtures.json et résultat instrumenté. Artefact privé `experience-2027-internal-debug-lab`, conservation CI sept jours ; pas d'APK utilisateur ni de Release.

Douze captures de MainActivity réelle rendue par **Robolectric NATIVE graphics**, à 360×800 dp, clair/sombre et texte 200 %, avec données synthétiques. Ce sont des rendus d'application sous Robolectric, pas des captures d'instrumentation ni Galaxy. Métadonnées/source/PNG SHA-256 recoupés pour les douze ; inspection visuelle du formulaire clair, de la rivière sombre et des rivières à 200 %. Le défilement permet d'atteindre les commandes et les informations longues. Les descriptions/états Compose ne valent pas un essai TalkBack physique.

### Mesures JVM du noyau existant

Runtime réel exporté : **17.0.21+9**, horizon 400 jours. Un appel chronométré par ligne, second appel comparé pour le déterminisme ; ni capture du journal, ni adaptateur/UI dans ces durées. Aucun gain relatif ou seuil Galaxy déduit de mesures entre environnements.

| Activités synthétiques | Une hypothèse (ms) | Trois hypothèses (ms) |
|---|---:|---:|
| 0 | 27.79 | 40.17 |
| 36 | 60.18 | 76.06 |
| 2 000 | 196.23 | 189.67 |
| 10 000 | 397.06 | 551.81 |

Les deltas de tas retenu après GC, exportés dans performance.json, sont bruités (y compris négatifs), **pas un pic RAM**. La mémoire/latence des quatre tailles n'est pas revendiquée comme une qualification ART/Galaxy de ces mêmes volumes. L'entrée surdimensionnée est refusée en entier ; les tests contrôlés couvrent coalescence, sérialisation et source modifiée pendant un calcul non coopératif.

Complément cinq ans d9bf39ae : 1 cas Robolectric exécuté, zéro échec/erreur/ignoré. 2 000 activités, trois hypothèses, huit sélections d'échelle ; 11,47 à 61,03 ms incluant pilote/idle. Ni FPS, ni pic mémoire, ni preuve de l'objectif Galaxy. XML, journal et empreintes de source dans host-five-years-d9bf39ae/.

Les commandes filtrées sont dans REPRODUCTION.md et le workflow versionné. Recette Galaxy séparant lecture et écriture isolée dans RECETTE-PHYSIQUE.md.

## Passation

- **Fonctionnel et démontré :** comparaison typée, plusieurs alternatives, calculs sur copie, fraîcheur, cache borné, sources/inconnus et retour à la situation actuelle ; 94 cas hôte distincts et un parcours natif API34/KVM réussis.
- **Fonctionnel mais non qualifié physiquement :** aucun Galaxy, TalkBack réel, toucher/GPU ou fournisseur Samsung déduit de Robolectric/KVM. Objectifs 60 images/s, scènes <300 ms sur appareil et pic RAM non certifiés.
- **Bloqué par dépendance technique :** l'environnement local n'a pas /dev/kvm ; la CI officielle fournit l'instrumentation API34/KVM. L'accès à un Galaxy et à ses composants propriétaires reste nécessaire pour ces réserves physiques.
- **Réservé à Claude ou au propriétaire :** toute nouvelle interaction d'adoption, admission ontologique/méthode et ouverture éventuelle C2 ; étendue du Fil dans le cas Santé seule déjà isolée en P5. Aucun arbitrage anticipé.
- **Prochaine avancée utile :** exécuter la recette physique P6 et mesurer la navigation/lecture accessibles sur le Galaxy, avec les sources de ce reçu ; pas une nouvelle réception C0/C1/C5 ni une ouverture automatique C2.
