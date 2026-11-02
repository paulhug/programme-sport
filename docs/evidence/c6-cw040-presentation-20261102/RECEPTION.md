# CW040 — présentation C6

**Statut : PRÉPARÉ, NON QUALIFIÉ. Les 39 tests ciblés ne sont pas exécutés ; qualification différée sur instruction parent pendant la recette native critique.**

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

39 méthodes ciblées préparées : scènes Atelier11/Page9 ; UI Atelier4/Detail6 (dont présentation de révision)/Placement5/Protocol4. Résultats à compléter après libération de la recette native et exécution sous flock, strict, 1 worker. Pas de suite générale ni de répétition des 71 tests du pack.

La revue parent du diff confirme la conservation des gardes matching/projection/heure, des statuts freshness/comparison et des callbacks. La map de noms facultative ne choisit aucune méthode ni protocole.

Qualification Android prévue ici sous Robolectric : aucune qualification physique ou création d'APK revendiquée par ce lot.
