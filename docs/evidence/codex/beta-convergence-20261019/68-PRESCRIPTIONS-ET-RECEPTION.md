# Checkpoint68 — prescriptions sourcées et réception PHANTOM-02

Parent `16b369c9295174e49b24d44d413f1120e6551194`, branche #112. SHA de livraison : commit portant ce fichier, indiqué dans la PR. Aucune APK utilisateur ni changement des moteurs de dose.

## Résultat exact du premier ciblé

Run39416923244/job118608087296 : compilations principale, tests hôtes et sources instrumentées réussies ; **86 tests /18 classes, 84 réussis, 2 échecs, zéro erreur/ignoré**. Reçu `68-RESULTAT-PREMIER-CIBLE.json`.

- `TrainingEngineTest:48` attendait `20 min`. Le contrat continu affiché est `20 min d'affilée` ; assertion exacte adaptée, quantité/allure/charge/repos toujours contrôlés.
- `PhantomSessionJourneyTest` attendait le choix Marche après un tap depuis Aujourd’hui ; le dump montre encore Aujourd’hui, aucune feuille. **Cause du geste non démontrée.** Le nouveau scénario vérifie le journal chargé, le bouton affiché/activé, puis appelle une seule fois son action sémantique. Il isole le raccord de navigation sans changer le produit, répéter le clic ou augmenter les 20 s. Il ne qualifiera pas à lui seul le geste physique dans le pager. Les actions suivantes et les assertions journal restent présentes.
- L’analyse des consommateurs a identifié une autre assertion de nom catalogue dans `RunningProgramsJourneyTest` : elle continue d’identifier la bonne étape par le catalogue et vérifie désormais son titre exact de retour au calme. Test ajouté au ciblé ; aucun changement de plan pour satisfaire le test.

Les tests du lot67 qui passent incluent VMA/sérialisation, consignes matériel, couverture vérifiée/partielle, modification puis retour au tracé sans réseau, confirmations et gardes de départ. Aucun de ces résultats n’est attribué au nouveau SHA.

## Compléments fonctionnels

1. `SessionOnDemandBridge` conserve les intentions typées **du même appel moteur** que la proposition. Aucun second calcul sportif ni reconnaissance de phrases.
2. La présentation facultative d’étape conserve l’origine d’allure et sa date lorsqu’elles sont fournies par le moteur, avec les deux bornes exactes. Aperçu, séance et bilan affichent cette source ; les anciennes données disent toujours qu’elle n’est pas conservée. Une modification de fenêtre/exercice/bloc retire l’attribution. Aucun calcul Léger/Cooper ni unité modifié.
3. La revalidation du départ compare aussi la référence d’allure : changer de référence, même à nombres égaux, demande une nouvelle consultation. Le test conserve absence de réalisé et refus avant écriture.
4. Le titre HYROX utilise l’objectif choisi par `HyroxPrograms.eligibility`, pas le premier objectif deviné. Un changement d’identité de l’objectif empêche le départ. L’aperçu et le plan accepté partagent le titre.
5. Le bilan reprend la prescription complète, dont repos et provenance, plutôt qu’une liste qui les omettait. Poids du corps et conventions de charge restent intacts.

Fichiers principaux : `Model.kt`, `SessionOnDemandBridge.kt`, `SessionChange.kt`, `SessionSwitchBinding.kt`, `OnDemandWords.kt`, `TrainingPrescription.kt`, `TrainingReport.kt`, tests de continuité/recette. Diff et blobs dans `provenance.json` au commit de ce checkpoint.

## Contrôles et limites

Exécutés localement : `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` → **78 tests Python, OK** (scripts du banc inchangés ; cas synthétiques du banc, pas ART) ; contrôles d’assemblage/provenance, chaîne CI, références et déclenchements des workflows ; `git diff --check`. Aucun Kotlin du complément exécuté localement : même blocage Gradle préconfiguration/réseau, sans réinstallation répétée.

Sélection CI étendue aux vrais moteurs `SessionOnDemandBridgeTest`, `RunTrainingZonesTest`, `RunSessionsOnDemandTest`, `HyroxProgramsTest`, en plus des parcours67 ; commande exacte dans le workflow mode phantom-02. Après réception verte, déclencher le banc natif officiel fonctionnel puis élargir seulement s’il réussit. SDK Samsung/Galaxy restent distincts.

## Inventaire et propositions

`docs/phantom/PHANTOM-02.md` distingue acquis, raccords et preuves manquantes. `PROPOSITIONS-PHANTOM-02.md` étudie F7–F11 après comparaison aux modèles/écrans existants : choix réutilisables, notes de terrain, bilan Santé choisi, consignes parlées, voyage par journées. **Non adoptées, non développées.** F1–F6 restent à arbitrer. Aucune attente du retour de Claude pour recevoir les corrections déjà autorisées.
