# C6 — références de déclarations : préparation non reçue

Ce lot permet de choisir explicitement une déclaration canonique existante. Il ne livre pas encore la création du premier profil déclaré. Aucun profil caché ni objectif supplémentaire n’est créé par le nouveau raccord.

## Contrat

`AmbitionProtocolChoice.declarationRef` est facultatif et absent des anciens JSON. La référence conserve uniquement kind, id, révision, version et identifiant du choix source lorsqu’il s’agit d’un Goal. Les conditions et doses ne sont pas recopiées.

`AmbitionProtocols.selections(goal, facts)` recherche l’option exacte dans les faits canoniques frais, en excluant le Goal édité. Une source révisée, absente ou une auto-référence est refusée ; aucun repli vers la dernière version ou le premier choix. L’ancien overload pack-only reste utilisable pour les configurations historiques sans référence et refuse les nouvelles références.

Les raccords Repository conservent les transactions, permis, TTL, pack et gardes sur toutes les têtes. La consultation d’un ancien chemin adopté reste documentaire ; une nouvelle référence ne réécrit pas ce document.

## Preuves disponibles

- `contract10-green` : 2 tests du DTO + 8 tests existants des protocoles, zéro échec.
- `app3-run1-red` : trois échecs conservés. La phrase de fixture « Je veux préparer mon brick personnel. » n’émet pas `skill.hybrid_transitions` dans C2 actuel. Ce n’est pas une preuve de défaut du résolveur de références.
- `app4-run2-infrastructure` : disque plein avant lancement des tests ; aucun XML ou test comptabilisé.
- `app4-run3` : les deux contre-épreuves Repository sont vertes. Le vrai Main adopte, puis la page est indisponible : un appel pack-only oublié dans RevisionBinding est corrigé vers les faits frais, sans repli ni assouplissement. `app3-run4-green` confirme la correction : 3/3 verts, zéro erreur/échec/skip (Room2 + Main1).
- Dans ce même passage, l’unique contre-épreuve de conception Goal-profil est rouge : le profil devient un objectif supplémentaire du Coach. Les prescriptions sont identiques dans cette fixture. Les sources et limites de cette preuve sont conservées dans `profile-identity-counterproof`.
- La phrase du parcours est désormais la phrase utilisée dans les tests backend296 : « Préparer mon enchaînement HYROX personnel ». Aucun code C2 n’est changé ; aucun parcours autonome de saisie « brick » n’est revendiqué.

## Limites ouvertes

Le vrai parcours de sélection utilise deux sources préexistantes comme fixtures, sans revendiquer un formulaire de création. La création d’une première source utilisable reste nécessaire. Un Goal ACTIVE ordinaire entre dans `Coach.focusedGoals` ; ce risque est soumis à une contre-épreuve réelle et à l’arbitrage d’identité de Claude avant tout writer de profil. Aucun changement de statut ou filtre ad hoc n’est introduit.

Les noms lisibles des sources et conditions fermées sont maintenant affichés dans P4, sans identifiants internes ni nouvelle tête substituée. Le finding de revue `REF_SELECTED_SHOWN_UNKNOWN` est corrigé ; le vrai Main ouvre aussi l’édition du choix pour vérifier que la référence choisie n’est pas annoncée inconnue. `presentation11-run5-green` : 8 protocoles + Room2 + Main1, zéro échec/erreur/skip. Avec les deux tests DTO inchangés conservés, cela représente 13 méthodes distinctes vertes, sans double compter les relances. La présentation globale CW040 reste le lot séparé de son auteur. Le choix typé C2 refusé n’est pas reçu. La convergence distante réelle3478dd0b a été fusionnée sans conflit : delta documentaire uniquement, sources/C7/DST/DB unique conservés. La qualification est limitée à la sélection de sources déjà présentes ; pas au formulaire de première création.

Les lecteurs Room supplémentaires sont dans le même processus ; aucune mort de processus ni qualification native n’est annoncée.

## Retour explicite à inconnu — correctif avant réception

`unknown-main-run6-red` établit le défaut : après « Je ne sais pas », l’ancien identifiant d’éditeur filtrait encore la question alors que la sélection était redevenue inconnue. Le correctif d’une ligne exclut le doublon seulement si une question éditée existe réellement. `unknown-main-run7-green` rejoue le seul Main étendu : choix B → édition → inconnu encore éditable → rechoix B explicite → P4 → second lecteur Room, 1/1 vert. C’est la même méthode Main, pas un test distinct de plus. Aucun contrat canonique ou garde modifié.
