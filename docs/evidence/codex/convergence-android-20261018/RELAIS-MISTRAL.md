# Relais Mistral — heures locales et réception de la course libre

## P1 — planning Sport 53, changement d'heure

Cause démontrée sur la formule reçue, pas sur une exécution Kotlin locale : `SportPlanner.kt`, `occurrence` (`dayStartMs + startMinute * 60000`), son `movedOccurrence` et `slotStartAt` font une addition de durée écoulée, alors que `startMinute` exprime une heure civile locale. Les treize tests SportPlanner reçus ne couvrent pas une transition DST.

Contre-épreuve exécutée avec Java 17 : `contre-epreuves/PlanningDst.java` et `planning-dst.txt`. Europe/Paris, cours à 18:00 : 25/10/2026 obtenu 17:00 ; 28/03/2027 obtenu 19:00. Aucun horaire personnel. Il reste à exécuter la contre-épreuve directement contre `SportPlanner.plan`, avec engagement récurrent, ponctuel, déplacé et créneau proposé.

Correction minimale demandée au propriétaire du moteur : une conversion commune date locale + heure locale → instant, utilisée par les occurrences, déplacements, créneaux et comparaisons de chevauchement. Ne pas changer les dates/horaires persistés. Définir explicitement le refus ou le choix pour une heure inexistante ou ambiguë ; ne pas inventer un instant. Préserver le contrat `startAt` d'origine / `movedTo` effectif.

Codex ne réécrit pas ce calcul métier. L'adaptateur Android refuse explicitement une projection où un horaire d'occurrence diverge de l'heure déclarée, ou qui propose un créneau sur un jour de durée différente de 24 h. Il ne remplace aucune heure et n'écrit aucune activité. `PlanningDstBoundaryTest` couvre ce garde, non exécuté ici. **Réception du planning bloquée sur ce cas** ; après correction amont, porter son SHA, qualifier le vrai calcul des quatre cas et faire évoluer la contre-épreuve du garde vers l'heure exacte obtenue, sans retirer la protection.

## Objectifs de course libres — PR laboratoire #24

HEAD vérifié : `e6723468d2a4f09cd6f97594fe8530c761b0877b`. Contrat lu : `SPORT-FREE-RUN-GOALS-MISTRAL.md`. Le vrai diff depuis #22 n'ajoute que `RunningGoals.realizedObservations`, la série `GoalProgress.realized:run`, son test et son contrat ; les anciennes capacités 48–54 ne sont pas à recopier.

Port non effectué dans ce checkpoint. Vérification préalable nécessaire à la frontière produit : le modèle Android conserve `reviewState`, `conflicts`, `fieldSources` et les corrections manuelles. Le donneur retient `a.sources.firstOrNull()` ou une provenance manuelle de repli ; il faut contre-éprouver une durée corrigée manuellement après GPS et une activité en attente de revue avant d'annoncer une provenance mesurée. C'est un risque de raccord identifié par lecture, **pas un échec Kotlin reproduit** ni un verdict négatif sur l'ensemble du moteur.

Contre-épreuve à demander lors de sa réception : distance exacte, source de durée active réellement utilisée, correction tardive, suppression, réimport et conflit non arbitré. Ni conversion en test standardisé, ni relâchement d'`eligible`, ni série dupliquée. L'ancienne progression produit reste conservée en attendant cette réception.
