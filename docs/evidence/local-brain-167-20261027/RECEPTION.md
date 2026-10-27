# P0 bis #167 — corrections du cerveau local, 27 octobre 2026

Branche isolée `codex/local-brain-167-20261027`, issue de la base réelle de PR #165 :
`claude/ux-entrainement-20261026` à `c41dee51682f27946ad4470c62e87cf80ba25567`.
Code et tests : `bcf9f367b7ed07bbd2027e282f8331738cf3a5b5`.
HEAD distant revérifié identique au checkpoint. Direction Claude et plans lus.
Aucune modification de sa branche, des écrans, de main, de Samsung ou des lots
#155/#156/#152 ; pas de signature, installation, APK utilisateur ou changement de
permission, clé ou sauvegarde. PR #164 reste une réception séparée.

## Preuves et responsabilités

Le rapport `before.json` a été produit sur le code de production c41dee51, avant
les corrections, avec seulement le test de diagnostic et son corpus ajoutés.
`after.json` rejoue les mêmes entrées. `compare.py` résume les deux fichiers.
Le corpus indépendant est figé dans `engine-core/src/test/resources/local-brain-167/independent.json`
(6 cas de développement, 6 de validation). Il comporte des **sorties synthétiques**,
pas des nouvelles générations Gemma. Les sept tours de pipeline utilisent aussi
un backend explicitement synthétique. Les 60 sorties Gemma historiques sont
réutilisées, jamais présentées comme une nouvelle exécution du prompt actuel.

| Cause démontrée | Avant | Correction et résultat ciblé |
| --- | --- | --- |
| Garde-fou : segmentation limitée aux majuscules | Une phrase fautive suivie d'une phrase utile en minuscule faisait retirer les deux ; une réserve « seul un examen » masquait un diagnostic affirmatif précédent | Séparation aux lettres Unicode après ponctuation ; contrôles médicaux, faux reçus et chiffres conservés |
| Format modèle / nettoyage | JSON incomplet ou objet sans réponse affiché comme texte ordinaire, également présent dans les enregistrements E2B | Enveloppe sans texte exploitable refusée explicitement (`reply.invalid-structure`) ; aucun outil exécuté |
| Routage moteur | Le calcul exact 7,5 km à 5:20/km appelait encore le modèle ; celui-ci pouvait ignorer le résultat | Réponse exacte 40 min et faits du moteur, zéro appel au modèle, statut `COMPUTED_ANSWER` |
| Parser | « Reformule sans changer mes objectifs » déclenchait une adaptation ; « je ne veux pas raccourcir la séance » entrait aussi par la préparation à la demande | Négation locale reconnue dans les deux entrées ; demandes positives testées |
| Runtime | Le plafond par tour figurait dans la clé du moteur : préchauffage et réponse brève pouvaient refermer/recharger le moteur | Identité moteur stable pour un même profil ; plafond borné porté par la conversation, préchauffage bref cohérent |
| Contexte / intentions, non résolu | Objectifs semi + tractions réduits à `RUNNING_GOAL` ; « Mets-le en pause » et « Qu’ai-je fait récemment » classés `OTHER` | Cas conservés dans les preuves et le banc ; résolution générale à poursuivre avec le contrat P0 |

Les sorties attendues du corpus garde-fou passent de **5/12 à 12/12**. Cela mesure
la précision des corrections sur ces cas, **pas** le taux de satisfaction d'un
modèle. Le rejeu historique passe de **1/60 à 12/60 sorties rejetées** : les sorties
structurées inutilisables auparavant affichées sont maintenant refusées. Cette
augmentation est assumée ; les protections ne sont pas assouplies pour atteindre
un chiffre. L'ancien prompt diffère du prompt actuel : aucun taux opérationnel
« <5 % » ne peut être calculé avec ces enregistrements.

Les tests du calcul ont changé de contrat explicitement : ils exigent désormais
le résultat arithmétique exact, ses faits, l'absence d'appel au modèle et le statut
moteur. Ils ne tolèrent pas une réponse générique ni des chiffres approximatifs.

## Instrumentation livrée

`AssistantReplyGuard.Result.removed` associe chaque phrase retirée à sa règle.
Le crochet `AssistantTurnRunner.onReview` expose brut, grounding et revue sur
activation explicite ; aucun journal supplémentaire ni stockage de santé ajouté
à l'application. `RemovedSentence.toString()` masque son contenu.

`LiteRtChat` mesure une frontière de première phrase brute dans le flux ; le champ
nullable traverse le wire et le rapport existants. La détection évite une décimale
coupée entre deux callbacks, mais reste heuristique (abréviations notamment).
**Elle ne mesure pas une phrase sûre affichée**, la validation étant ultérieure.

Le banc conserve ses scénarios historiques et ajoute `BANC_CORPUS=independent-167`
(13 tours) et `BANC_TRACE=/chemin/neuf.jsonl` : prompt, grounding, brut, phrases
retirées, règles, final, intentions reconnues, verdicts et temps séparés. Voir
[mode d'emploi](../../../tools/assistant-bench/README.md). Aucun de ces 13 tours
n'est déclaré passé avec un modèle dans cette réception.

## Validation et limites de mesure

**122 tests réussis : 103 moteur et 19 Android.** Les résultats finaux de
compilation et de tests sont consignés dans `validation.json` et `gradle-final.log`.
Compilation Android standard `:app-ui:compileDebugSources`, dépendances Gradle
vérifiées en mode **strict**, sans modification du fichier de vérification.
Tests ciblés du garde-fou, runner, prompt, corpus enregistré, parser, session,
préchauffage, identité et compatibilité wire. Aucune suite UI générale relancée.

Le banc et le fichier exact `LiteRtChat.kt` ont aussi été compilés avec Kotlin
2.4.20 contre `classes.jar` de l'AAR LiteRT 0.16.0 déjà vérifié par Gradle. C'est une
vérification d'API, **pas** une exécution JNI/JVM ni une mesure d'inférence.

Aucun poids `.litertlm`/GGUF disponible dans cet environnement. L'accès au dépôt
Hugging Face officiel a échoué au proxy (`CONNECT tunnel failed, response 403`).
Aucun contournement ni modèle distant. Les anciens temps CPU Linux x86 sont
conservés comme historiques et ne deviennent ni TTFT ni performance Galaxy.

## Recette restante et passage vers P0

Après autorisation locale et mise à disposition des poids officiels dans le
laboratoire Debug scellé, relever séparément E2B (priorité) et E4B si possible :

1. SHA source et poids, modèle, backend, appareil, état thermique et froid/chaud ;
   mêmes conversations synthétiques, dont refus/révocation Santé et reprise.
2. Temps de chargement, premier fragment, première phrase brute, validation/final
   et première phrase effectivement affichée. Vérifier le nombre d'ouvertures
   natives entre préchauffage, tour bref, tour détaillé et reprise.
3. Décompter les vrais tours générés, les retours au secours causés par le garde-fou,
   les refus justifiés, les phrases utiles perdues et les intentions correctes.
   Ne pas inclure les calculs sans inférence dans le dénominateur du garde-fou.
4. Vérifier physiquement les confirmations d'écriture, la confidentialité après
   refus/révocation Santé et la persistance du contexte. Aucun test de cette PR
   ne vaut accord d'installation ou accès ADB réseau.

**Cibles Claude non qualifiées** : <5 % de secours garde-fou en usage représentatif,
première phrase E2B <2 s sur S21+. Le mécanisme de rechargement est corrigé, son
bénéfice temporel reste non mesuré. La validation des écritures reste en place ;
aucun nouveau chemin d'écriture n'est introduit.

Pour P0, le calcul direct constitue une capacité déterministe déjà raccordée.
Le modèle ne choisit pas encore un catalogue général de capacités contraint :
ce contrat reste à implémenter avec Claude. Réutiliser les contrats/outils et la
validation existants, lier les arguments au contexte autorisé et rendre faits et
provenance depuis les moteurs avant tout commentaire. Cette PR ne prétend pas
résoudre le raisonnement multi-objectifs ni la sélection générale de contexte.
