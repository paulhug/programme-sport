# CW040 — présentation C6

**Statut : QUALIFIÉ — 39 méthodes distinctes vertes : 35 réutilisées sur la production figée9c443b244 + 4 cas Protocole finaux. XML comptés par classname+method sans doublon. Aucune qualification physique ni APK.**

Revue Claude : `docs/REVUE-C6-CLAUDE-20261102.md`, SHA107489da21342a84aa97ca352a36a88485404d21. Ce lot applique la présentation sans changer le modèle, les gardes ou les décisions.

## Base et assemblage

Branche créée sur c60ea135, puis réception du hunk de présentation/catalogue C3 `6d44e12713f311926a8eacea3a95995796c3a7fe` comme `e2cbb4557` et merge de la candidate qualifiée `5f214ac1865f28bc65f59ca1dbc1db57b96e6b3b` comme `9daaf8f94` AVANT les tests. Le hunk de libellé P4 placement C3 `a716414ee99373b933c452a2693d5827e951adad` est reçu comme `088862a49`, sans changement d'instant ni de revue. Les `labelFr` et `measureLabelFr` de #297 sont conservés. Aucun code fonctionnel D36 ni contrat C2 refusé n'est reçu par ce lot.

## Changements

- Une garantie C6 par écran ouvert, placée sous son action principale. Les états factuels de la carte P4 générique restent affichés ; ils ne sont pas remplacés par une promesse.
- Vocabulaire Claude, titres simplifiés, notes laissées comme notes et lecture actuelle séparée. Aucun texte de note n'est interprété comme un chemin ou une preuve.
- Noms lisibles des tests injectés depuis le catalogue déjà chargé, sans IO dans les scènes ; versions et conditions gardées dans les traces. Instructions, échauffement, conditions de validité et attestations du vrai BenchmarkHub inchangés.
- Fuseau masqué lorsqu'il correspond à celui du téléphone. Les deux occurrences d'une heure répétée restent deux choix explicites ; seuls leurs libellés deviennent humains. Instants, offsets, choix par défaut absent, relecture et conditions d'écriture inchangés.
- Lecture du temps disponible uniquement : le composant ne disposant pas d'un callback de déclaration du budget, il n'affiche aucun faux champ ni invitation interactive sans effet. Texte inconnu : « Ton temps disponible pour ce jour n'est pas indiqué. » (accord parent).

## Vérité de la validité

`POLICY_UNDECIDED` signifie date ou règle manquante, sans preuve de péremption. Le libellé « Validité non établie. » est conservé, jamais remplacé par « Trop ancienne pour compter. ». La demande de phrase précise à Claude est publiée ici : https://github.com/paulhug/programme-sport/pull/285#issuecomment-6574816368. Les états récent et historique gardent leurs sens distincts.

## Vérification

Les 20 méthodes pures Atelier11/Page9 et les 15 UI Atelier4/Detail6/Placement5 sont vertes sur la production figée9c443b244. XML dans `reused-green/` : 35 distinctes réutilisées sans relance.

La première exécution Protocole a produit 1 vert et 3 rouges, XML et log conservés dans `initial-red/`. Trois attentes de fixture étaient devenues fausses avec le catalogue D35 qualifié reçu avant ce lot : un tag générique rencontre maintenant les différentes questions utiles de cette ambition ; le catalogue de cette phrase contient plusieurs exigences ; le grand écart dispose maintenant de protocoles D35 qualifiés. Une première correction de fixture a donné 3 verts/1 rouge : elle présumait à tort une exigence de gainage dans la phrase dead-hang, alors que le vrai C2 porte ici préhension et tirage. Cette trace intermédiaire est conservée dans `initial-red/protocol-fixture-core-assumption/`. La correction finale ne présume plus la famille des autres exigences. Le correctif touche seulement la classe de test : sélection par requirementId préhension, descendant de la question exacte, et vérification de l'admission D35 actuelle. Il vérifie explicitement que toutes les autres questions sans mesure restent utiles et visibles, avec leurs requirementId exacts. Aucune question, garde, méthode ou source de production n'est retirée pour obtenir un vert.

Seuls les 4 cas de cette classe ont été relancés sous flock/strict/1worker, accès réseau explicite, heap Gradle1536m/test1g. Exécution finale réussie en1m58, 4/4 verts ; XML et log dans `final-protocol/`. L'ancien cas Protocole vert n'est pas ajouté au décompte final : 35 réutilisés + 4 qualifiés = 39 distincts. Aucun test général ni répétition des71 tests du pack.

Le premier échec ENOSPC, survenu avant les cas app, est conservé dans `initial-red/configuration-disk-failure.log`. Le premier lancement de relance Protocole a également échoué avant tout test car le sandbox sans accès réseau ne permettait pas le service IP wildcard de Gradle ; sa trace est conservée. La commande identique a été relancée avec l'accès réseau explicite, sans modification de dépendance ni de vérification stricte.

La revue parent du diff confirme la conservation des gardes matching/projection/heure, des statuts freshness/comparison et des callbacks. La map de noms facultative ne choisit aucune méthode ni protocole.

Qualification Android exécutée ici sous Robolectric : aucune qualification physique ou création d'APK revendiquée par ce lot.

## Corrections Copilot et CW047

Les quatre remarques Copilot320 et neuf titres CW047 sont appliqués (code8de6088c9). Cinq méthodes affectées sont vertes,34 autres résultats inchangés réutilisés : toujours39 distinctes. Les textes de mesure restent réservés à MEASUREMENT ; les garanties sont seulement filtrées en présentation ; les instants/guards et traces brutes restent identiques. Voir `copilot-cw047/RECEPTION.md`, manifeste, sommes sources, XML et commandes. Aucun Corps numérique dans ce lot.
