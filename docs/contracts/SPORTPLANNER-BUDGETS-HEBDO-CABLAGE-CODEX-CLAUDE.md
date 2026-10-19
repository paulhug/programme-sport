# Budgets hebdomadaires déclarés — contrat de câblage (Codex : stockage et UI ; Claude : formulation) — **P2**

> **Hôte livré** sur `planning1/weekly-budgets-host-20261019` : stockage, reçus et raccord. Le présent texte reste le cadrage produit. Signatures et sémantique : [SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md](SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md).

> **P2, non bloquant.** Le moteur est prêt (`SportDirector.overview(..., weeklyAvailability = …)`). **Aucun écran de planning supplémentaire** : la saisie s'insère dans les réglages et le planning existants.

## 1. Entrée utilisateur (facultative)
- Pour chaque jour de semaine ISO 1..7 : soit « non renseigné » (défaut), soit un entier de minutes **de 10 à 180**. Ce sont les bornes de `SessionOnDemand` : sous 10 min, le moteur refuse.
- « Non renseigné » ne vaut **jamais** 0 et ne signifie jamais « indisponible ». Pour dire « pas de séance ce jour-là », il faudrait un autre concept produit, non couvert ici.
- Le budget porte sur la **séance complémentaire proposée**. Il ne touche pas aux engagements de club.

## 2. Stockage (à décider par Codex — non implémenté)
- Aucun champ existant ne convient (`Settings.availability` est indexé par sport).
- Proposition : un champ facultatif `weeklyMinutes: Map<Int, Int>?` dans `Settings`, avec `null`/absent = aucun budget. Il serait sérialisé dans le journal `settings` existant : **pas de nouvelle table**, et les sauvegardes le portent comme les autres réglages.
- Ne stocker **que** les jours réellement déclarés : pas de valeur par défaut écrite, pas de 0 inventé.
- Validation au stockage : clés 1..7, valeurs 10..180. Sinon refus, comme `SportJournalValidation`.
- Migration : un ancien journal sans le champ signifie « aucun budget », sans écriture.
- Passage au moteur : `StructuredAvailability.WeeklyAvailability(weeklyMinutes)` si la carte est non vide, sinon `null`.

## 3. Affichage (Claude : wording ; Codex : câblage)
- Afficher `ProposedSession.reason` tel quel. Il contient « ajustée à votre budget déclaré de X min pour le <jour> » et, le cas échéant, « non placée plus tôt car aucune séance complète ne tenait… ».
- `declaredDayBudgetMinutes` permet un badge structuré, mais aucun texte n'est à recomposer.
- Afficher les refus de `Plan.discarded` tels quels : « aucune séance complète ne tient dans vos budgets déclarés … ».
- Ne jamais présenter un jour non renseigné comme « libre » ou « indisponible ».

## 4. Modifier ou supprimer un budget
- Modifier ou supprimer un jour change **uniquement** `weeklyMinutes`.
- Ni les engagements (`sport_engagement`), ni leurs exceptions, ni les activités ne sont touchés.
- Le plan est simplement recalculé ; aucune dette ni séance de rattrapage n'apparaît (B8).
- Supprimer tous les jours revient à l'ancien comportement (B2).

## 5. Fuseau
- Le moteur calcule le jour du budget dans le fuseau des réglages (`Settings.timeZoneId`).
- Android ne doit **pas** convertir les jours en UTC.
- `StructuredAvailability.dayOfWeek(now)` (UTC, historique) ne doit pas servir au placement. Utiliser `dayOfWeek(now, zone)`.
