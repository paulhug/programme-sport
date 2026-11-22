# D35 — déclarations canoniques et solveurs existants

Lot distinct de #294, dont la branche qualifiée est inchangée. Base assemblée : convergence C7 `488a39f2` et backend qualifié #294 `7919bf7e0`, merge local `0474833b0`. Le code testé est fixé par RESULTAT.json et SOURCE-SHA256SUMS. Aucun hôte, Repository, écran, lecteur Santé, fichier domaine, croquis ou moteur sportif n’est modifié.

## Admission

`PathMethod.basis` est TEST par défaut ; le garde pack.tests reste actif pour ces méthodes. Seuls les descripteurs D35 nommés admettent CANONICAL_DECLARATION et leur kind exact AMBITION_CONFIGURATION ou AQUATIC_LESSON. Aucune déclaration ne devient TestResult, mesure de capacité ou score physiologique. Les nouveaux scopes n’ajoutent aucun lien de mesure C3.

Les déclarations d’objectif utilisent le DTO canonique existant Goal.ambitionConfiguration v1, pack/version/empreinte identiques, choix sans protocole dont conditions est exactement scope_id et les champs fermés de la recette. Les leçons utilisent AquaticLesson v1, préparation datée et teacherPlanned vrai. La sélection désigne l’entity, la révision Entry et la version exactes ; le sourceRequirementId d’un choix Goal est distinct de l’exigence cible. Toute suppression, altération, ambiguïté, ancien pack ou version inconnue bloque. Notes et prose ne sont jamais parsées.

`D35CanonicalDeclarations.options(requirement, facts, excludedEntityIds)` énumère les sources réelles sans sélectionner la première, même si une seule existe. Option expose source, labelFr, selection, kind, sourceVersion et sourceRequirementId. L’hôte doit demander laquelle utiliser, exclure le Goal en édition et relire les options sur facts frais avant confirmation. Il ne doit ni recopier des conditions périmées ni créer une autoréférence récursive.

## Raccords qualifiés

- Chaîne HYROX personnelle : ordre exactement égal à HyroxChain du vrai HyroxPrograms. Objectif canonique explicitement sélectionné, aucune qualité générique créée ni équivalence officielle.
- Brick : bike→run, swim→bike ou run→bike transmis explicitement à BrickPrograms CUSTOM. Toutes phases et doses du solveur sont conservées, sans moyenne entre disciplines.
- Burpee : geste complet du solveur, répétitions totales exactement identiques à la déclaration ; aucun ajustement pour faire correspondre un autre nombre.
- Natation : AquaticLearning fournit le guide existant et ses limites sans séance aquatique inventée ; SwimSchool réutilise le plan piscine MultisportOnDemand avec autonomie, surveillance, bassin et focus déclarés. Les deux périmètres sont plafonnés ACCOMPAGNÉ, jamais une certification ni un record d’apnée.

Les plans restent les sorties directes, entiers, avec leurs restrictions et leur budget. Critic/replay authentifie les sources et refuse une prescription forgée. Aucun programme, charge, vitesse, durée de transition ou dose n’est inventé par ces adaptateurs.

## Limites réelles

Les autres stations ne sont pas promues : le moteur actuel n’émet aucune distance de station, farmer reste en secondes ; sled_pull, rower et walking_lunge ne sont pas dans sa sélection. La cible de hauteur wall_ball n’a pas de contrat prescriptif exact dans cette API. SkiErg est absent du pack. Ces périmètres restent sans dose par ce raccord ; une déclaration ne répare pas une API sportive absente.

Le backend sait relire ces profils canoniques fermés mais leur création complète n’est pas raccordée à l’UI actuelle. Le futur choix hôte nécessitera une référence typée persistée et une relecture des faits, sous responsabilité C3/backend. La création d’une nouvelle déclaration source demandera un formulaire/API canonique explicitement attribué ; aucun parcours utilisateur complet n’est annoncé ici. Aucun schéma persistant nouveau n’est ajouté dans ce lot.

## Qualification et filiation des preuves

Première passe, strict/un worker sous flock : **31 tests distincts verts** (8 nouveaux déclaratifs, 15 PathComposer, 8 PathMethods). La revue finale a ajouté une contrepreuve de vrai projet C4 dont la source a changé de révision : evaluate retournait encore une méthode alors que Composer refusait sa source. Le résultat est désormais OUT_OF_SCOPE sans méthode, ce qui conserve les gardes et permet au critic de valider le projet conservateur sans séance. Seuls les **8 nouveaux tests ont été requalifiés**, tous verts. Les 23 cas inchangés de composition/admission sont réutilisés ; le bilan reste 31 distincts, pas 39. XML, journaux et commandes sont persistés ; initial-TEST conserve le report déclaratif initial, TEST le report final. La première commande était seulement en attente du verrou et a été annulée avant tout démarrage JVM pendant la coordination du contrat ; aucun résultat ne lui est attribué. Les 71 tests du backend #294 ne sont pas rejoués ni additionnés.

Le nouveau test exerce un vrai C2 HYROX → C4, le critic de structure, le replay, le refus d’un plan forgé, puis le roundtrip exact du projet et des faits via HeldPathCodec. PathMethod et MethodOffer ne sont pas dans son wire : ni migration, ni réécriture de golden, ni modification du codec. Les sources Goal/AquaticLesson et les sélections conservent leurs identités dans les DTO existants.
