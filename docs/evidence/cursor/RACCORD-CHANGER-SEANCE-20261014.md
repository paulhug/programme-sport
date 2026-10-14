# Lot D — contrat de raccord « Changer ma séance »

Suite, même jour : le moteur Lab 44 est qualifié et le bouton est raccordé. Lire `docs/evidence/cursor/CHANGER-SEANCE-20261014.md`. La durée libre 10..180 remplace la limite aux raccourcis 20/45/60/90, qui restent des questions. Ce document décrit le contrat d'alors ; il ne décrit plus l'état du bouton.

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/ux-session-switch-contract-bf5f`.
Base : `4bc6892fe4fdd94bc5baca95ba0ef0552ef5649a` (lots A, B et C admis).
Présentation Claude : `SessionSwitch` / `SessionSwitch2027` sur `claude/youthful-faraday-jfif52` (`5bc0cac4`), livraison L-CL-16.
Moteur : `SessionOnDemand` et `SessionOnDemandBridge` sur `cursor/session-on-demand-bf5f` (PR #66), checkpoint 42, non admis.
Ce document ne branche pas le bouton. Il ne modifie ni le moteur de Mistral ni une API.

## Décision

Un adaptateur Android suffit. Il ne faut pas demander à Mistral `switchCatalog` ni `switchProposal`. `SessionOnDemand.propose(pack, input, now, request)` et le pont déjà écrit couvrent la consultation, l’acceptation et le refus.

Le flux n’est pas admis. Le checkpoint 42 produit une durée d’horloge proche de la demande, mais le volume sans historique n’est pas une séance prudente (plusieurs passages, séries au-delà du catalogue, compléments ajoutés après le filtre de douleur). La qualification du checkpoint 43 est celle de Work. Tant que ce volume n’est pas tranché, l’écran ne doit pas afficher une proposition de ce moteur.

Le bouton « Changer ma séance » admis au lot A ouvre la feuille des réglages déjà branchés et dit qu’aucune séance de remplacement n’est proposée. Ce comportement reste.

## Ce que chaque côté sait dire

`SessionSwitch` ordonne sport, type, durée, puis un état `Preparing`, `Ready` ou `None`. Il n’invente ni exercice ni durée. `Ready.minutes` est la durée estimée par le moteur, pas la durée demandée. `onKeep` et le retour ferment sans écriture. `onStart` n’existe qu’après une proposition prête.

`SessionOnDemandRequest` porte une discipline (`SessionKind` : musculation, course, mobilité, calisthenics), un budget en minutes entre 10 et 180, un filtre sans matériel, et des disciplines refusées. Il ne porte pas « Full Body », « haut du corps » ou « bas du corps ».

`SessionOnDemandBridge` construit l’`Input` comme l’application (activités observées, objectifs d’entraînement, matériel du catalogue recouvert par l’enregistré, direct si une séance ou un repère est ouvert). `propose` ne persiste pas. `accept` ne renvoie un départ de séance que si la proposition est encore acceptable : réalisé vide, `finished` nul. `refuse` marque l’état d’hôte `REFUSED` sans écrire le journal. L’état `ACCEPTED` / `REFUSED` est celui de l’hôte. La proposition du moteur reste `PROPOSED` tant que l’hôte ne la refuse pas.

## Plus petite adaptation

Un objet Android, à ajouter seulement le jour où le moteur est admis, à côté du pont. Pas dans le moteur.

Catalogue, construit ici, pas par une nouvelle fonction Mistral :

- Une tuile par `SessionKind`, libellé déjà porté par l’énumération.
- Un seul type par discipline, par exemple « Séance proposée par le moteur ». `SessionSwitch.settle` passe alors l’étape type. Offrir « Full Body », « Haut du corps » et « Bas du corps » appellerait trois fois la même demande : ce serait un parcours trompeur.
- Durées proposées à l’écran : 20, 45, 60, 90. Ce sont des questions, pas des résultats.
- Toute autre discipline (natation, et le reste) reste visible, désactivée, avec la raison « Le moteur de séance à la demande ne propose pas cette discipline ». Rien n’est caché.
- `bodyweightOnly` reprend le réglage « Sans matériel » déjà tenu par l’écran. `excludedSports` reprend un refus explicite déjà connu. Rien n’est inventé.

Quand les trois réponses sont là :

1. `SessionOnDemandBridge.request(kind, minutes, bodyweightOnly, excludedSports, at)`.
2. `SessionOnDemandBridge.propose(...)` hors du fil principal. L’écran montre `Preparing`.
3. Traduction, sans compléter la séance :
   - bloqueurs non vides, ou pas de plan : `SwitchProposal.None`, la raison est le texte des bloqueurs, joint tel quel ;
   - plan présent et `acceptable()` : `SwitchProposal.Ready`, titre du plan, `minutes` = `estimatedMinutes`, blocs dans l’ordre du plan, au plus trois exercices avec la dose écrite par le plan, `whyFr` = les notices du moteur s’il y en a.
4. La durée affichée n’est jamais la durée demandée si l’estimée diffère.
5. `accept` ne fait qu’appeler `SessionOnDemandBridge.accept`. Le `Session` rendu reste en mémoire. La première écriture du journal est le démarrage déjà existant, et seulement après « Commencer ».
6. « Garder la séance prévue » et le refus appellent `SessionOnDemandBridge.refuse` ou ferment sans appel. Aucun des deux n’écrit.

`SessionSwitchDemo` et `SessionSwitchDemo.ready` ne sont pas des propositions. Ils n’entrent pas dans le produit.

## Admission fonctionnelle, plus tard

Elle exige, ensemble :

- une proposition réellement renvoyée par `SessionOnDemand.propose` sur le paquet de l’application ;
- une durée affichée égale à `estimatedMinutes` ;
- aucune écriture du journal avant le démarrage ;
- le volume du checkpoint 42 requalifié par Work, sans changement des plafonds par Cursor.

Avant cela, ne pas remplacer la feuille du lot A par `SessionSwitch2027`.

## Tests

Aucun test nouveau. Aucun test du moteur relancé pour ce document. Les tests déjà publiés du pont et du moteur restent sur PR #66, isolée. Ce lot ne les rejoue pas et ne les présente pas comme une admission.

## État

Contrat prêt. Flux non admis. Moteur non modifié. Prochain raccord utile : quand Work qualifie le volume, ajouter l’adaptateur ci-dessus sur la branche du moteur, puis seulement ensuite le relier au bouton.
