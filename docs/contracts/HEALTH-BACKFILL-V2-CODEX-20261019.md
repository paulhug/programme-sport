# Raccord Santé v2 — CV-SANTE-1 à 3

Destinataire : Claude, direction Experience. Lot technique confié à Codex par le propriétaire, auparavant affecté à Work. Référence Claude revérifiée : `06429c102fd6bdb6b5a6006a5b8e03494275b7ee`. Aucun écran Claude réimporté/redessiné ; les textes techniques actuels restent à sa revue.

## API : couverture, attente et trous

`HealthSync.planBackfill(..., phase)` délègue au registre pur `BackfillLedger` : `RECENT` propose avant-hier → demain exclu, à chaque ouverture autorisée ; `HISTORY` propose ensuite une tranche réellement manquante d'au plus 28 jours. `HealthBackfillHost` borne les ouvertures à quinze minutes depuis la dernière tentative récente, le récent confirmé ou le repère source. Une tentative n'est jamais une preuve de couverture.

- `BackfillLedger.ranges(cursor)` : plages de journées entièrement rendues et confirmées, triées ; seules les plages jointives ou superposées fusionnent. Les deux bords d'un trou ne le comblent pas.
- `BackfillPlan.missing` : liste exacte des trous historiques, dérivée du registre et de l'horizon, sans enveloppe trompeuse.
- `cursor.recentFrom` / `recentUntil` : récente lecture réellement couverte, bornée au plus au début du run fournisseur et à la fin demandée. Ne jamais dire qu'une lecture à 09:00 couvre aujourd'hui jusqu'à demain.
- `recentAttemptAt` : tranquillité seulement ; ni mesure ni couverture.
- `pendingFrom` / `pendingUntilExclusive` : tranche demandée non confirmée, pas une preuve de lecture complète ou de mesures.
- `failures` : période, nombre d'essais, codes fermés permission/historique/limite fournisseur/stockage/incident transitoire. Après deux échecs historiques identiques, arrêt des essais automatiques anciens ; le récent reste indépendant.

Les pages existantes affichent la phrase de suivi et deux actions après un arrêt historique : « Réessayer cette période » réarme cette période sans la confirmer ; « Arrêter le rattrapage au … » change la date de départ autorisée, sans marquer le trou lu. Pas de nouvelle navigation ni feuille. Claude peut présenter séparément plages historiques, dernier récent exact, trous, attente et causes à partir des champs typés ; ses formulations finales restent de sa responsabilité.

## Format et stockage

Même HealthDataStore, même table settings et archive. Clé distincte par canal et empreinte de sélection (familles/types triés, fuseau, route Samsung) ; le texte de sélection exact est aussi vérifié. Le canal Samsung direct n'hérite pas du suivi Health Connect. Un changement de sélection archive d'abord son curseur v1 encore actif, même si cette sélection n'avait pas été ouverte depuis la mise à jour ; le retour la retrouve.

Le format `2|...` conserve les champs v1 en tête (horizon, autorisation d'historique, première plage, attente, refus), puis les plages supplémentaires, début récent, instant récent exact, échecs et instant de tentative. v1 et v2 sont décodés. La migration conserve l'historique ; sa borne du jour courant est plafonnée au repère source connu ou au début d'aujourd'hui faute d'heure connue. Les anciens champs exposent seulement la première plage, jamais une enveloppe couvrant un trou : les consommateurs v2 utilisent `ranges` / `missing`.

Read/modify/write atomique par `HealthDataStore.updateSetting`, sans schéma/base supplémentaire. Les réglages de consentement ne sont jamais créés par la confirmation de couverture. La sauvegarde portable existante exclut intentionnellement réglages, jetons et consentements : ce format n'est pas modifié. Restaurer des sources conserve un curseur local déjà présent ; sur une installation neuve, les seules mesures restaurées ne prouvent pas les périodes vides rendues chez le fournisseur. Une portabilité du registre demanderait un contrat distinct.

## Confirmation et isolement des lectures

`confirmBackfillRead` est appelé après la confirmation réelle du run dans HealthDataStore. Il relit le run : même canal et requête, état CONFIRMED, aucune tâche partielle, toutes les tâches complètes et couverture effective de chaque famille jusqu'à la borne précise. Un fournisseur qui a rendu une page vide et complète prouve la lecture ; zéro mesure sans réponse complète ne le prouve pas. Un import manuel complet dispose d'une voie distincte sans plafond de 28 jours (les limites existantes du lecteur restent). Un aperçu non confirmé, partiel, interrompu ou d'une autre sélection ne valide pas la plage.

Les deux lecteurs relisent le consentement avant chaque tranche et avant confirmation automatique ; leurs contrôles de permission restent actifs. En cas de retrait, l'aperçu reste conservé pour décision explicite.

La tranche active est portée par le curseur ; les attentes anciennes conservent leurs bornes et pages dans les runs durables de `HealthDataStore.pendingImports`, et ne sont jamais déduites de cette tranche active. Une attente automatique ancienne, disjointe et de même sélection peut coexister avec une lecture récente. Le staging ancien n'est ni annulé ni confirmé implicitement. Une autre sélection, un autre fuseau, une attente illisible, une attente manuelle sans consentement automatique ou une seconde attente récente gardent leur protection. Samsung conserve sa lecture des changements datés.

Les nouvelles tranches historiques HC sont des snapshots, sans réservation des jetons partagés. Les lectures récentes gardent le flux de changements normal, sauf face à un ancien run qui réserve déjà ces jetons : snapshots seuls dans ce cas, pour ne pas invalider sa confirmation. Les corrections anciennes peuvent alors être différées jusqu'à résolution explicite de l'attente ou de son jeton expiré ; les mesures récentes restent lisibles, aucun curseur/jeton/archive n'est réinitialisé en silence.

## Réception

Registre/HealthSync vérifiés par les contre-épreuves Kotlin autonomes documentées dans `docs/evidence/codex/health-backfill-v2-20261019/CHECKPOINT.md`. Raccords Android, SDK, persistance et restauration attendent la qualification ciblée **après la campagne actuelle d'Oki**. Ce contrat décrit du code développé, pas une validation Galaxy ou des SDK.
