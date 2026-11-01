# Actualisation de la candidate #263 — 01/11/2026

État historique : les réserves IA ci-dessous sont actualisées dans le [reçu IA et Copilot](../ia-reception/RECEPTION.md).

Base de cette actualisation : `e9547a8311c0d66e4a4c19e297e44514a9841558`. Même branche et même PR ; aucune fusion dans main, aucune fermeture des PR sources.

## Réceptions et réserve de stabilisation

| Source exacte | Reçu dans la candidate | Limite |
| --- | --- | --- |
| MiniMax `65a4ded2bc3931ad757bf0b350b955686f7ec22d` | Uniquement le delta depuis `4b645940` : décision de fin sans série, note de dette hebdomadaire, leurs tests. | L'ancien lot n'est pas réimporté. |
| Codex `df0d69991` | Borne lundi → jour observé incluse dans SportWeek2027 et dans le compteur de TrainingHome. | Deux contre-épreuves rouges ont démontré que demain entrait dans la note et le compteur ; elles sont vertes après la correction. Aucun moteur de prescription modifié. |
| GLM #264 `36b91b799c0b75c915fb47b095f01cba1f900503` | Les quatre fichiers du corpus indépendant corrigé ; trois grandeurs arithmétiques et une fréquence dérivée déplacées par GLM, phrases inchangées. Schéma JSON : zéro erreur. | Aucun correctif des annotations par Codex. Aucun mélange avec le C1 historique. |
| Claude `22993c15cd7610fcc3054a7f2f6d2142461082c7` | Documentation D-26/D-27/D-28 et résultats documentaires du banc Claude. | **Code IA non reçu.** D-28 remplace la répartition de D-27 : Mistral courant/crédits inclus, Sonnet exigeant puis Haiku près du plafond Claude. |

DIRECTION-IA §8, source Claude `22993c15`, dit : **« Claude annoncera explicitement le lot stabilisé avant sa réception par Codex. »** Le registre D-28 indique également « livraison non stabilisée tant que Claude ne l'annonce pas ».
Les évolutions `49a2a0862` (arbitre/recherche web) et `a5eba57b` (double fournisseur) ont été identifiées. Aucun code IA postérieur à `cae1fd1e` ne reste dans la candidate : AppModel, AssistantSession, paramètres, protocoles et modèles ont été remis à l'état de la base après la revue provisoire. Aucun fournisseur en ligne n'est donc présenté comme fonctionnellement reçu.
D-27 : documentation reçue puis répartition remplacée par D-28 ; **implémentation encore chez Claude**, en attente de sa livraison stabilisée et de la levée des réserves ci-dessous. Les décisions ne sont pas réinterprétées.

## Tests ciblés et réserves de réception

[TESTS.csv](TESTS.csv) distingue strictement le code reçu et le code provisoire examiné.
- MiniMax + borne haute démontrée : **24/24 tests verts** (`SessionFinishChoiceTest` 4, `SportWeek2027Test` 8, `TrainingEngineTest` 12). Les deux contre-épreuves sur demain étaient rouges avant correction.
- Revue provisoire de Claude `a5eba57b` : **61/63 tests verts, deux rouges**, contre de faux transports, sans réseau ni vraie clé. Ce résultat ne qualifie pas un lot reçu et ne remplace pas une recette fournisseur ou Keystore sur Android.
- Réserve 1 : si l'envoi Mistral a eu lieu mais que la lecture du statut HTTP échoue, `reached` reste faux et la réservation est réglée à zéro : issue de facturation inconnue traitée comme gratuite.
- Réserve 2 : une erreur SSE Anthropic après un `message_start` avec usage, mais avant le premier texte, règle aussi la réservation à zéro.
- Reproducteurs de revue : [cloud](CLOUD-CONTREPREUVES.diff.txt), [consentement Santé séparé](SANTE-CONTREPREUVE.diff.txt), à appliquer sur la source `a5eba57b`. Ils ne sont pas introduits comme tests verts dans la candidate. Les clauses de règlement concernées sont encore présentes dans la source `22993c15` (lecture du delta, pas nouvelle exécution).
- Branchement du rejeu compilé à nouveau après retrait du code provisoire (`:engine-core:compileTestKotlin`, succès). Les 185 preuves précédentes sont réutilisées dans leur périmètre inchangé ; aucun total additionnel gonflé par les recouvrements.

## Premier relevé C2 indépendant, figé avant toute adaptation

Le commit **`12aba37e025d5eb90258ed1ffc2880104513f551`** fige la mesure avant la réception des phrases dans la candidate (`b29e703c5`). Aucun changement du moteur C2 avant ou après cette mesure.
Arbre C2 inchangé : `ba3dc1373b7f3077e8cb4ae70090ca2f3232ff1f` ; empreinte calculée des sources dans [summary.json](../c2-blind-first/summary.json).

| Mesure | Premier résultat |
| --- | --- |
| Ambitions | 120 |
| Archétypes exacts | 12/120 |
| Issues exactes | 69/120 |
| Capacités micro-F1 | 0,3007246377 (TP 83, FP 183, FN 203) |
| Dispositions adverses exactes | 9/40 |
| Acceptation malgré annotation REFUS ou CLARIFY | 27 |
| Cas avec au moins un écart | 150/160 |
| Erreurs d'exécution / extraits bruts absents | 0 / 0 |

[Les 160 résultats](../c2-blind-first/cases.jsonl) gardent attentes, résultats et tous les écarts. Les clés sont `chemin-c2-blind:c1-*` ; l'identifiant hérité est séparé dans `sourceId`. Aucune comparaison ou fusion implicite avec les résultats C1 d'apprentissage ; aucune réussite sémantique déclarée sur un seuil artificiel. Le succès technique du rejeu signifie mesure terminée, pas garde C2 qualifiée.
Les empreintes des deux JSONL et du manifeste sont enregistrées. La tâche `:engine-core:replayCheminC2Blind` refuse d'écraser une sortie existante ; le premier dossier n'a pas été rejoué. Aucun message ni phrase envoyé à Claude avant le gel.

## Android D-20 — preuve native reçue via #267

**Qualification sur émulateur reçue**, d'après les résultats transmis par Codex Test local et confirmés par le propriétaire le 01/11/2026. Production exécutée : `9544c9f6b09105183bb7068adc38d689c4ca9e13` ; banc Windows DOMDOM, clone isolé D-20, `GLM_API34`, Android 14 / API 34.

| Scénario | Résultat transmis | Périmètre |
| --- | --- | --- |
| `NativeMapPointSelectionDeviceTest` | 2 réussis, 0 échec | Gestes MapLibre réels : choix et déplacement direct du marqueur, recomposition, aperçu privé, annulation puis confirmation unique avec ID stable. |
| `NativeMapRecalculationDeviceTest#confirmedPointMoveRecalculatesOnlyTheChangedLeg` | 1 réussi, 0 échec ; 49,688 s selon la PR | Déplacement par action d'accessibilité de la carte, annulation, invalidation après confirmation, undo, recalcul conservant les IDs et demandant uniquement le tronçon affecté (4 requêtes cumulées contre 3 initiales). Fournisseur synthétique. |

La [PR #267](https://github.com/paulhug/programme-sport/pull/267), source `6e754d1fe55565b16a85b45cb40319be672629f6`, n'ajoute que `app-ui/src/androidTest/kotlin/com/programmesport/adaptive/NativeMapRecalculationDeviceTest.kt`. Elle est fusionnée dans la candidate par `ad1d6f0c06dde63cbf7cee1db0737865748ffc73`, sans changement de production.
Le SHA-256 du fichier reçu est `346976ca1a83a821ee9b3b82bd0552121c00c08aad5f43df8c9afcaeb5c7b477`, identique à l'empreinte du fichier exécuté déclarée dans la PR. Le test exige le paquet Debug, `nativePlatformFixture=true` et le marqueur `fixture-only` avant le reset du dépôt synthétique.
Sources de preuve disponibles ici : compte rendu du propriétaire (2 + 1 réussis) et description de #267 (recalcul, environnement, durée, empreinte). Les XML bruts du banc Windows n'ont pas été consultés par cette session cloud. Aucun de ces tests n'a été relancé ici ; aucun workflow CI n'a été déclenché volontairement.
**Réserves conservées : réseau cartographique / fournisseur de routage réels non qualifiés par ce scénario synthétique ; Galaxy non qualifié.** Les trois succès ne constituent pas une campagne générale ni une preuve sur appareil physique. Le troisième test ne remplace pas la preuve gestuelle des deux premiers.

Aucun appel payant réel, aucun secret ajouté, aucune Release ni APK utilisateur. Les PR #260 et #264 et les sources Claude sont conservées ouvertes ; leur fermeture attend la réception effective de la candidate.
