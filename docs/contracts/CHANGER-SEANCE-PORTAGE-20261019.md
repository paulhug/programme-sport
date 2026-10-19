# « Changer ma séance » complet : contrat de réception pour Codex (CW-TRAINING-007)

19 octobre 2026. Décisions : [CONVERGENCE-EXPERIENCE-20261018](CONVERGENCE-EXPERIENCE-20261018.md) CV-SEANCE-1 à 4, 7 et 8.
Déjà reçu par Codex (`60fba80a`) : `OnDemandWords` (titres, « À savoir », refus avec action) et l'arrêt d'une séance.

## Ce qui est livré

| Fichier | Rôle | Réel / prototype |
| --- | --- | --- |
| `experience-2027/…/training/SessionSwitch.kt` | scène pure : sport → pratique → type → confirmation ponctuelle → durée (dont « Autre durée ») → matériel → proposition ; refus prévisible sur l'option ; `SessionSwitch.on(sports, choice, intent, confirmChecked)` | réel (pur, testé) |
| `app-ui/…/SessionSwitch2027.kt` | écran : une question par écran, case de confirmation, liste « Choisir sur place », refus avec boutons d'action, proposition avec « À savoir », « Voir la séance complète », « Commencer », « Garder « … » » / « Fermer sans commencer » | réel (Compose), raccord hôte à faire |
| `experience-2027/…/training/TrainingPrescription.kt` | `Prescriptions.loadFr(load, nomDuMatériel)` / `loadParts(load, nomDuMatériel)` : « Charge à choisir sur place (Paire d'haltères) » | réel |
| `app-ui/src/test/…/SessionSwitchDemo.kt` | `SessionSwitchExtendedDemoHost` : catalogue de DÉMONSTRATION, modèle de l'hôte | prototype de test, jamais au produit |

L'ancienne signature reste compilable : les nouveaux gestes de `SessionSwitch2027` ont des valeurs par défaut.

## Raccord (remplace `SessionChangeSheetContent` aux trois entrées)

1. Construire `List<SwitchSport>` depuis le catalogue réel : Musculation (pratiques Musculation · Calisthenics), Course
   (7 types), Marche, Marche chargée, Vélo d'intérieur, Natation, HYROX, Mobilité, Escalade. « Autre activité » quitte la
   feuille.
2. Pour chaque option, appeler les moteurs à la demande **sans écriture** ; un refus qui ne dépend pas de la durée
   (`OnDemandWords.isPredictable`) se pose dans `SwitchOption.refusal = OnDemandWords.refusal(…)`. Les causes passent par
   `OnDemandPhrases` tant que les causes typées de SportReasons ne sont pas reçues ; à leur arrivée, elles remplacent
   `OnDemandPhrases.refusal(text)` champ à champ (aucune autre lecture de texte n'est ajoutée).
3. Natation : `SwitchConfirmation(SUPERVISED_POOL, preChecked = false)` toujours. Vélo : `preChecked = vélo stationnaire
   confirmé dans le matériel`. Ces confirmations vont dans la requête pour cette séance seulement ; rien n'est écrit au
   profil.
4. Matériel (musculation, calisthenics, HYROX) : `savedFr` = matériel enregistré confirmé ; `items` = catalogue, noms sans
   note technique. `SwitchChoice.onSite` → `sessionEquipment` de la requête.
5. Proposition : `SwitchProposal.Ready(sessionTitleFr, PlanDurations, …, know = OnDemandWords.lines(report))`, exercices
   marquants avec `Prescriptions.loadFr(load, nom)` ; `SwitchProposal.Refused(OnDemandWords.refusal(blockers))` si le
   refus dépend de la durée. « Voir la séance complète » → `TrainingPreview2027` ; « Commencer » garde
   `SessionChangeController`, la revalidation, le jeton et l'empreinte. Rien n'est écrit avant.
6. Actions de refus (`OnDemandAction2027`) : ouvrir l'écran existant (formulaire d'activité, objectif HYROX, allure,
   Tests physiques, recalcul en course facile ou en N min, reprise de séance, préférences). Aucune n'écrit avant la
   confirmation de l'écran ouvert.

## Preuves (branche Claude)

- JUnit `experience-2027` : 271/271, dont `SessionSwitchJourneyTest` (10 cas : VMA avec et sans référence, natation sans
  confirmation, vélo intérieur et sortie dehors, musculation avec et sans matériel, HYROX sans objectif, sortie longue,
  charge non déterminable, retour et séance prévue gardée, autre durée).
- Robolectric : `SessionSwitch2027JourneyTest` 3/3 (parcours d'avant), `SessionSwitchExtended2027JourneyTest` 4/4
  (natation, refus VMA et actions, matériel sur place puis proposition, 360 dp × 200 % sans texte coupé), captures
  synthétiques. Pas de Galaxy, pas de raccord Android réel.
