# Checkpoint66 — réception PHANTOM hôte verte et consolidation

**SHA reçu : `2e00aa8d607a91b28976eaac68690131c7f17a0d`**, run39403914485/job118565087350 terminé **success**. Preuve par classe et étape : `66-RESULTAT-PHANTOM.json` ; [run](https://github.com/paulhug/programme-sport/actions/runs/39403914485).

## Résultat réel

1. Compilation stricte principale et des tests hôtes : réussie (12m48).
2. Préalable `LivePresenceTest`, `TodayFunctionalConvergenceTest`, `LiveSessionNavigationStateTest` : réussi (59s). Les tâches test ont réellement été exécutées, pas seulement compilées ou à jour.
3. PHANTOM élargie : **25 Experience +54 app-ui**, zéro échec, erreur ou ignoré (1m56). Les trois cas de TodayFunctionalConvergenceTest passent, dont séance récente réduite volontairement et séance ancienne attendant dans la barre. Les six classes Outdoor passent également.
4. Sources instrumentées app-ui/data-local : compilation réussie (51s). **Aucun test ART exécuté**, aucune validation Galaxy/Samsung.

Les cas de navigation exécutés dans le préalable puis la sélection ne sont pas comptés deux fois comme cas distincts. Le défaut de scénario PHANTOM-01 est résolu sous Robolectric. Aucun comportement de production, garde de durée ou assertion métier n'a été affaibli.

Commandes exécutées par CI : `python3 tools/beta-convergence/compile-qualification.py`, puis Gradle strict avec les trois filtres du préalable et les16 filtres PHANTOM de `.github/workflows/codex-beta-qualification.yml` au SHA reçu ; enfin `:app-ui:compileDebugAndroidTestKotlin :data-local:compileDebugAndroidTestKotlin`. Options `--dependency-verification=strict --no-daemon --console=plain` conservées. Journaux et résultats par classe dans le run et reçu JSON.

## Ce commit et la suite

Aucun Kotlin ni code produit modifié depuis le SHA reçu. Ce checkpoint ajoute les preuves, actualise les quatre décisions CV de reprise/restauration et remet **le mode existant `complete`** du workflow hôte. Le nouveau SHA doit recevoir son propre résultat : contrôles transport/admissions, parcours ciblés historiques, régressions domain/content/engine/Experience/data-local puis app-ui complet. Le préalable et les délais restent disponibles et inchangés ; aucun test désactivé. Une seule campagne consolidée est demandée par ce push, pas une relance du run vert.

Contrôles locaux : verify-assembly, check_workflow_refs, check_workflow_self_trigger et diff-check. Ils ne valent pas exécution du gate complet. Prochain raccord fonctionnel examiné : CV-OUTDOOR-15 (mots et unités du hors ligne, maintien des preuves de couverture et des limites). Aucun de ces changements produit n'est inclus dans ce checkpoint de consolidation.

PHANTOM-01 : **qualifiée au niveau hôte ciblé**. Gate complet du nouvel arbre, navigation/recréation native et recette physique restent distincts. Le plafond Actions initial est résolu selon le propriétaire ; les runners ont réellement exécuté cette réception. Aucun APK utilisateur, signature Preview, Release, clé, permission, dépendance ou fusion.
