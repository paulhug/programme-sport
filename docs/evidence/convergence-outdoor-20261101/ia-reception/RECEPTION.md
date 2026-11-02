# Réception IA et Copilot dans la candidate #263 — 01/11/2026

État ultérieur : [réception D-29 et décision unique du répondant](../d29-reception/RECEPTION.md).

Base : `3f376da74038bdab66e4261e0188da601bc01c32`, branche unique `codex/convergence-outdoor-20261101`. Pas de fusion dans main ni de fermeture des sources. Ce reçu actualise les réserves IA du [reçu précédent](../finalisation/RECEPTION.md).

| Source vérifiée | Réception sélective |
| --- | --- |
| Claude `8e9e63b243fa7e3fe616eb3a0f376ef371da9f17` | Delta fonctionnel depuis `cae1fd1e` ; documents/bancs déjà reçus jusqu’à `22993c15` exclus des doublons. Clients multi-outils, arbitre, connecteurs, branchement applicatif, paramètres, contexte, longueur des réponses et défaut local E4B. |
| Mistral #265 `b2515b97c0c5b82a1c6bb29ef9c00239e3605564` | Garanties et contre-épreuves adaptées au transport Claude actuel ; ancien `CloudAssistant.kt` non copié. Test du consentement cloud séparé repris. Les 20 anciens tests ne qualifient pas ce transport. |
| Copilot #266 `77da85ca0b947976fc93f75918f722f72e914708` | Seulement `AssistantScreen.kt` et `AssistantOriginReturnPinnedTest.kt`, en conservant le raccord Claude `OPEN_ROUTES` et le repli GLM. |
| MiniMax #268 `0c004e06d1f6d893e2ed7d839f25cafc312480c7` | **Non reçu** : nouvelle tête détectée au checkpoint, après `f1c172f8`. Test intégrateur désormais livré et 1 réussite déclarée (31,5 s), mais sa vérification « Fait » vise `done-${activity.id}`, pas la première occurrence `course-$id-$wednesday`. La confirmation de cette occurrence reste non démontrée ; le binding ne transmet toujours aucun engagementId. Aucun raccord inventé. |

La [revue de la nouvelle tête MiniMax](minimax-268-reserve.json) relève aussi dans `todayLine` une comparaison entre `LocalDate` et le `PlanningDay` nommé `today`, qui reste à justifier/corriger dans sa source. Aucun code MiniMax ni test supplémentaire reçu ou exécuté pour masquer ces réserves.

## Garanties réellement vérifiées

- Les contre-épreuves sur le transport Claude livré échouaient **6 fois sur 7** : [résultat initial](cloud-before.json). Les corrections conservent la réservation après écriture partielle, réponse HTTP perdue, SSE incomplet ou erreur après usage. Le drapeau est posé **avant** l’écriture, jamais après son succès.
- Un 401/403 explicite libère la réservation à coût nul ; avant tout envoi, une indisponibilité autorise le repli prévu. Après traitement possible ou un premier tour d’outils, aucun autre fournisseur ni modèle local n’est rejoué silencieusement. L’annulation remonte sans être transformée en repli.
- Chaque tour d’outil réussi règle sa propre réservation une seule fois ; une relance perdue laisse seulement sa réservation en attente et garde le coût confirmé du premier tour. L’arbitre ne rejoue pas non plus une réponse reçue mais illisible chez un second fournisseur.
- Les réservations en attente comptent dans la disponibilité et le seuil de routage de 80 %. Elles n’expirent pas artificiellement. Le stockage chiffré et le contrôle du plafond survivent à la réouverture ; aucune clé réelle ni requête payante utilisée.
- Santé : accès local **et** consentement cloud requis. L’archive et le connecteur sont retirés avant exécution du modèle en cas de refus. L’application réévalue aussi les consentements lors de la lecture du connecteur.
- Parcours applicatif exécuté : question naturelle → arbitrage QUESTION → Mistral → outils canoniques → résultat repris dans la réponse enregistrée. Une mise en pause non demandée est refusée ; seul le tour de conversation est écrit. Les tests de session vérifient séparément la confirmation atomique et son impossibilité de rejeu.
- Le connecteur Carte appelle le RouteController existant ; son résultat synthétique propose une carte **non enregistrée**. Le connecteur météo transmet le lieu nommé, sans position personnelle, et restitue les mesures du faux fournisseur.

**Réserve Santé établie, non masquée** : le connecteur livré annonçait sommeil, poids et pas libres alors que son analyseur n’accepte que cinq analyses existantes. [Contre-épreuve](connector-before.xml) : aucune lecture pour « mon sommeil des 30 derniers jours ». Son contrat, son refus et la réponse sur l’accès aux données sont bornés aux capacités réelles ; aucun moteur de métriques libres n’a été inventé. Les mesures explicitement sélectionnées dans Santé gardent leur parcours existant. Ce connecteur n’est donc pas qualifié pour les demandes libres sommeil/poids/pas.

## Preuves ciblées

**97 tests distincts réussis, zéro échec, erreur ou saut dans les passes finales.** Les XML conservés et [tests.json](tests.json) donnent les résultats par classe, sans additionner les réexécutions. [Commandes](COMMANDES.txt). JVM : protocoles, routage, arbitre, outils, budget, durée et longueur ; Robolectric : session persistée, confidentialité, stockage chiffré, installation locale et conversation. Les preuves de fichiers inchangés sont réutilisées ; aucune suite générale.

Copilot : le test final sur le composant **avant correction** reproduit le saut de lecture, position `0 → 8597` après envoi ([XML](copilot/before.xml), arbre isolé `300dc24c812bd318aa89b3a838a2e4980b2877c1` avec le test final de #266). Sur la candidate corrigée : huit tests d’origine/saisie/streaming passent, ainsi que deux [sondes de suivi](copilot/Assistant266FollowQualificationTest.kt.txt) exécutées séparément. Quinze anciens tours et le seizième sont conservés ; les fins des quinze réponses restent accessibles ; lecture préservée et suivi automatique repris après retour en bas. Les sondes sont conservées comme preuve, sans troisième fichier ajouté au delta Copilot.

C2 : moteur, corpus et premier relevé aveugle **inchangés**, aucun rejeu. `comprendre_ambition` porte désormais une limite explicite : analyse expérimentale non qualifiée, aucune autorisation de sécurité ou prescription. Aucun réglage du moteur pour augmenter le score ; les échecs historiques restent visibles.

## LiteRT et transmission D-20

[Étude officielle 0.19.0](litert-019-study.json) : AAR et POM Google présents, SHA-256 officiels concordants, JNI arm64/x86_64 et API utilisées présentes. La fermeture des dépendances demande Gson 2.14.0, Kotlin Reflect 2.4.0 et Coroutines Android 1.11.0, au-delà des verrous actuels. **Migration non reçue** : version 0.16.0, locks et métadonnées strictes préservés ; ni compilation avec 0.19 ni génération Gemma 0.19 déclarée. La présence de l’API ne prouve pas la compatibilité native.

**Environnement natif indisponible** dans cette session cloud. Demande préparée pour Codex Test Windows, clone isolé D-20 et `GLM_API34` / API 34, au SHA exact publié avec ce reçu :

1. Après migration LiteRT vérifiée et verrouillée, exécuter une vraie génération Gemma 4 E4B, puis un second tour avec contexte, arrêt et reprise. Consigner runtime, empreinte du modèle, backend effectivement ouvert, premier fragment et résultat ; une compilation ne vaut pas génération.
2. Qualifier le parcours Android IA : question de données → outil canonique → réponse ; refus Santé cloud avec accès local actif ; proposition d’écriture sans journal avant confirmation. Utiliser des données synthétiques ; ne toucher ni au journal utilisateur ni à une installation personnelle.
3. Les essais fournisseurs réels et S25+ nécessitant clés et données personnelles appartiennent au propriétaire : temps du premier mot, météo, itinéraire nommé visible dans Explorer et question hebdomadaire. Aucun de ces résultats n’est revendiqué ici ; aucun essai payant demandé à cette session cloud.
4. Ne pas rejouer les trois scénarios MapLibre déjà reçus : fichiers natifs et production cartographique inchangés. Conserver leurs trois succès sur GLM_API34 au SHA `9544c9f6b09105183bb7068adc38d689c4ca9e13`, avec réserves réseau/routage réels et Galaxy.

Aucune Release, APK utilisateur, modification de schéma, permission, signature, clé, sauvegarde ou golden. Les refus non facturables et issues incertaines sont distingués ; ces simulations ne constituent ni un reçu de facturation fournisseur réel ni une qualification Keystore sur appareil.
