# Réception P0 #168 — catalogue de capacités

27 octobre 2026. Nouvelle branche isolée `codex/capability-catalog-168-20261027`,
empilée sur P0 bis #171 : `14cabcfea85537a0cd87aa416fadbc83f1629fac`.
HEAD Claude initial : `c41dee51682f27946ad4470c62e87cf80ba25567`. Au checkpoint final,
Claude a avancé à `23123626dc881a3de683623ce5f0057e773dc24d` (P5). Delta de direction,
plans, code touché et nouveau relais CW-UX27-005 lus ; aucune fusion. #171 reste
au SHA ci-dessus. Direction, plans, issue #168
et relais Work lus. Aucun diagnostic Gemma repris ni nouvelle campagne des
122 tests P0 bis ; seulement les parcours modifiés et leurs tests ciblés.

Code et tests : `3550e0d2827c09830b4c3524b817362e96049051`.

## Livraison réelle

Six capacités exécutables partagent un contrat fermé entre interface et Copilote :
lecture objectifs, lecture programmes, calcul distance/durée/allure, historique
local autorisé, navigation et préparation de mise en pause d'objectif.

[Table exhaustive des chemins raccordés et restants](../../contracts/CAPABILITIES-P0.md).
Les modèles/contrats existants sont réutilisés : `AssistantOrchestrator` (enveloppe
et liaison des identifiants), `AssistantGateway` (effets/autorisations),
`AssistantTurnPlanner` et `AssistantTurnRunner` (parcours réel),
`AssistantAppInventory`, `PaceQuestions`, `JournalLookup`, confirmation atomique
de `Repository`. Aucun second moteur sportif ou dépôt mutable dans le catalogue.

Le hub Programmes lit réellement objectifs et programmes par le catalogue.
Les destinations objectif/programme/Coach de l'Assistant sont revalidées par le
même exécuteur avant le callback de navigation existant. Le geste UI de mise en
pause utilise le même brouillon que le Copilote puis la confirmation existante.
Calcul et historique ont aussi un adaptateur UI exécutable/testé, sans nouveau
calculateur visuel ni migration générale des écrans Santé.

Pour les demandes reconnues, le runner retourne les faits immédiatement, sans
Gemma. Pour une demande encore classée conversation libre, une sélection JSON
courte peut être interprétée : une opération déclarée, arguments contraints,
identifiants liés, aucun champ d'approbation. La réponse chiffrée rendue est celle
du moteur, pas celle du modèle. Les réponses libres restantes gardent le garde-fou
P0 bis. La sélection interrompue ou hors budget n'exécute aucune action.

Les cartes futures disposent de `CapabilityResult`/`AssistantTurnPlan.capability`
et d'un résultat transitoire dans `AppModel`. L'orbe dispose du contrat
`CopilotRecommendations.current` / `CapabilityUi.recommendation`, calculé par le
planificateur courant. Cette tranche propose **d'ouvrir la décision Coach** et
les lectures réellement disponibles ; elle ne prétend pas lancer/reprendre une
séance. Aucune modification de rendu ni de geste Claude.

## Preuves ciblées

**60 tests réussis : 55 moteur et 5 Android.** `validation.json` contient les suites et leurs résultats ; `gradle-validation.log`
conserve la sortie de la commande finale. Gradle 9.6.0, JDK 21, toolchain Java 17
disponible, SDK Android 37, vérification des dépendances **strict**.
`:app-ui:compileDebugSources` sans APK installable ni signature.

Tests :

- Égalité des valeurs et provenances pour les six appels UI / sélection Copilote.
- Runner réel : six demandes déterministes, backend qui échoue s'il est appelé.
- Runner réel avec backend synthétique produisant une sélection fermée ; aucun
  fragment JSON affiché. Une génération arrêtée ne sélectionne rien.
- Refus des capacités absentes, outils historiques non migrés, arguments en trop,
  types invalides, lots/structures invalides, pseudo-consentement, modification
  des grandeurs de calcul par le modèle, cible inexistante ou ambiguë.
- Santé refusée puis autorisée/révoquée, aucune donnée privée dans le prompt
  après refus, aucune provenance retournée sur refus.
- Calcul exact 7,5 km à 5:20/km : 7 500 m, 2 400 s et 320 s/km typés.
- Résumés de mesures : pas de moyenne entre kg et lb.
- Room : aucun changement métier durant lectures/calculs/préparation. Seul le
  tour de conversation est journalisé ; l'objectif reste actif jusqu'au geste
  explicite. La revue reconstruite porte les mêmes intentions ; la confirmation
  change le statut, le réemploi d'un ancien objectif est refusé.
- Navigation livrée au callback existant ; objet absent = aucun callback.
- Lot de 200 calculs JVM sans inférence : temps observé dans `batch.json`.
  Mesure de lot synthétique sur l'hôte, pas un benchmark Gemma, pas une latence UI
  Galaxy, pas une comparaison avant/après et pas une garantie temporelle.

Les tests d'inventaire, de calcul, du décodeur historique, une lecture historique
et de préparation de séance existants ont été
rejoués parce que ces chemins sont touchés. Les assertions de P0 bis ne sont pas
modifiées. Une ambiguïté objectif/programme a été découverte dans la nouvelle
tranche : elle est refusée ; la formulation explicite « l'objectif Montagne » est
liée à la bonne famille. Un premier build de tests Android a rencontré une classe
compilée avant l'ajout de `confirmPause` ; la compilation finale repart des sources
complètes et ses résultats seuls font foi.

## Limites et suite

- Sélections locales testées avec des backends synthétiques. Aucun nouveau poids
  Gemma, téléchargement, modèle distant ou benchmark matériel. Le respect du
  format par E2B/E4B reste à mesurer ; la validation d'exécution est stricte, le
  décodage natif n'est pas contraint par une nouvelle grammaire LiteRT.
- La sélection ajoute un contrat court et des identifiants canoniques au contexte
  des demandes encore libres ; son coût natif n'est pas mesuré. Ces tours ne
  diffusent pas leurs fragments avant validation, pour ne pas montrer le JSON.
- Provenance : moteur, heure, entrées et IDs du snapshot source. Ce n'est pas
  encore un graphe de provenance par nombre ni un stockage durable de révisions.
  Les payloads structurés sont transitoires ; aucune migration de sauvegarde.
- Historique : résumés du moteur existant, périodes discrètes et taille bornée ;
  pas de nouveau parcours d'archive pluriannuelle ni d'interpolation des lacunes.
- Session active, Outdoor et majorité des mutations restent leurs chemins directs.
  P4 : diff/valider/annuler ; P8 : autonomie par famille. Ne pas déclarer « toute
  l'application passe par le catalogue ».
- La recette physique de l'orbe, des cartes futures et du modèle appartient à une
  réception ultérieure exacte. Aucun visa Claude ou résultat Galaxy revendiqué.

Aucune écriture sur Claude/#171/#164/main/Samsung, aucune fusion, nouvelle
permission sensible, clé, signature, Release, installation ou changement du
format de sauvegarde. La PR reste brouillon pour réception et extension progressive.

### Delta Claude reçu pendant le lot

`23123626` livre P5 (Fil du temps) et CW-UX27-005. Il ne change pas le contrat P0.
Ses fichiers métier/UI ajoutés ne recouvrent pas les fichiers de code de cette
tranche ; HANDOFF et le registre des relais devront conserver les deux contributions
lors de la réception. Agrégats quotidiens sécurisés, engagements au-delà de 14 jours,
projection P6 et métriques S21+ demandés par CW-UX27-005 restent des capacités futures,
non déclarées exécutables ici. La base de cette PR reste #171, conformément au mandat.
