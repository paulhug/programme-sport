# Évaluation indépendante de MiniMax

Cette appréciation porte sur la livraison publiée jusqu'à `05d982a6`, pas sur une aptitude générale supposée ni sur ses travaux locaux non publiés. Les corrections ajoutées pendant cette réception ne lui sont pas attribuées. Les verdicts et les résultats Android définitifs se trouvent dans `RECEPTION.md`.

## Recommandation

**MiniMax peut prendre une responsabilité importante sur des lots bornés, avec contrats explicites et réception croisée. Cette livraison ne démontre pas encore l'autonomie nécessaire pour être seul garant d'un grand parcours Android de bout en bout et de sa qualification finale.** Il peut en porter l'implémentation ; les scénarios de réception et les preuves Android doivent encore être contrôlés indépendamment avant fusion.

Ce n'est ni une exclusion comme développeur principal, ni un visa sans conditions. Le diagnostic métier est convaincant ; la couverture des états UI, la stratégie de qualification et la qualité des preuves doivent progresser.

| Critère | Éléments favorables vérifiés | Réserve concrète |
|---|---|---|
| Compréhension des causes | F1 distingue correctement refus du tronçon et arrêt global des alternatives. F2 identifie des entrées de fuseau différentes. F3 identifie la disparition de l'en-tête lazy. | F3 ne suit pas le second chemin de navigation sous 320 dp. L'affirmation « toujours composé » contredit le comportement réellement reproduit après défilement. |
| Code | Correctif F1 limité, invariants de refus/budget conservés. F2 ne modifie pas la règle métier. Le déplacement du bandeau corrige effectivement le portrait ordinaire. | Déplacer le bandeau entier en navigation statique peut aussi retirer l'espace du transcript à 200 % avec clavier. Le correctif publié reste partiel. |
| Tests | Nouveau garde F1 pertinent ; aucune annotation Ignore ni suppression d'assertion métier introduite. Le raccord du test AVENIRS vise le panneau P6 réellement présent. | F2 dépend du helper de préparation des deux côtés ; les valeurs indépendantes manquent. F3 n'établit pas le retour effectif après longue réponse en vue courte. Le tag du panneau P6 ne suffit pas à lui seul à prouver sa politique. |
| Intégrité de la livraison | Six empreintes de code/tests correspondent aux fichiers publiés. Les échecs, limites sans KVM et absence de Galaxy sont déclarés. Aucun composant sensible n'est touché. | Les documents divergent sur les profils et certains comptes ; l'ignoré n'est pas identifié. Les 1 013 cas ne sont pas accompagnés de leurs XML individuels accessibles dans ce delta. |
| Jugement face au résiduel | L'échec de fiche est mentionné au lieu d'être caché. | « Réussit isolément » ne démontre pas « ni défaut produit ni effet du code livré ». L'explication d'intermittence est trop affirmative au regard des preuves disponibles. |

## Autonomie et temps consacré

Un banc de deux vCPU/3 Go sans swap explique plausiblement une partie importante des difficultés de compilation, métaspace et instrumentation Robolectric. Il serait injuste d'attribuer ces limitations à la qualité du code de production. Les profils, OOM et durées de ses passes restent toutefois **déclarés**, sans journal système brut ni chronologie exhaustive permettant de les mesurer indépendamment.

Les neuf heures ne sont pas reconstituables à partir des deux commits et des cinq documents. Aucun pourcentage fiable « matériel contre inefficacité » n'est attribué. Nous bénéficions aussi d'un banc de 16 Gio et d'une infrastructure déjà reçue : nos durées ne seraient pas une comparaison équitable.

Des choix de qualification restent améliorables : plusieurs campagnes globales ont précédé la stabilisation du profil et l'isolement des régressions. Limiter le cache de code à 64 Mo a ajouté une panne de banc ensuite retirée. Le compromis de `forkEvery` doit distinguer accumulation mémoire et coût de redémarrage : une valeur plus grande réduit le nombre de redémarrages ; le seul coût de réinstrumentation ne démontre donc pas sa lenteur. Une mesure de GC/mémoire serait nécessaire pour cette attribution.

L'approche recommandée est : contre-épreuves ciblées d'abord, configuration de banc stabilisée et consignée, puis une campagne consolidée proportionnée sur une source figée. Le volume de tests est utile seulement si chaque verdict est rattaché aux cas, à leurs entrées et au code exécuté.

## Responsabilités recommandées

- Lots de logique métier et raccords bornés : autonomie d'implémentation adaptée, avec invariants et contre-exemples explicites ; F1 est un bon exemple.
- Parcours Android impliquant listes paresseuses, clavier, rotation, grand texte, accessibilité et objets de contexte : responsabilité possible, avec matrice de scénarios convenue et réception native indépendante obligatoire à ce stade.
- Publication des preuves : SHA du code, empreintes, XML/cas, statut du build complet, ignorés identifiés, configuration finale reproductible ; aucune extrapolation d'un isolé vert à une campagne complète.
- Décisions de sécurité, schéma, sauvegarde, signatures et validation Galaxy : restent soumises aux mandats et visas du projet, pour tous les agents.

Les réserves sur son autonomie de réception Android ne remettent pas en cause le correctif F1 reçu, et le succès de notre candidate corrigée ne transforme pas rétroactivement son correctif F3 initial en livraison complète.

Le blocage final d’attribution des runners GitHub de cette réception et notre première erreur de fixture native ne sont pas imputés à MiniMax. Ils empêchent de conclure au succès Android du correctif ajouté ici ; ils ne changent pas les contre-épreuves hôtes qui démontrent les limites de son correctif F3 publié.
