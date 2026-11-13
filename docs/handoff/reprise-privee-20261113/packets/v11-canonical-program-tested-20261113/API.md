# Calendrier et priorité canoniques

`CanonicalProgramContext.resolve(rawGoal, programs, now, zone, catalog): View` pour un snapshot déjà décodé. `read(goalId, facts:PathFacts, zone): Reading` lie les vraies têtes Goal et GoalProgram et la révision. Le Goal de CAS reste `view.sourceGoal`, jamais le clone `view.effectiveGoal`.

`ProgramSheet.read(effectiveGoal, today, catalog, zone)` applique le champ deadline effectif, null inclus. `parse(String)` conserve son contrat historique. Les dates de la phrase restent `view.citedDates` et dans la phrase originale. Réalisme et nombre de semaines sont recalculés avec le calendrier effectif.

`CanonicalProgramContext.project(reading, facts)` produit une proposition actuelle ; `assess(reading, held, before, facts, refusedIds)` relit via C7. Aucun held historique n’est remplacé automatiquement. Le nouveau horizon normalisé et les raisons peuvent être conservés dans le HeldAmbitionPath existant après P4 ; aucun format nouveau. Les parties numériques de C2 restent celles de la phrase.

`ownDeadline(rawGoal, deadline)` et `ownPriority(rawGoal, priority)` désactivent uniquement l’héritage concerné. Une intention explicite de retrait est indispensable : rawnull + champ hérité ne permet pas de déduire une modification à partir d’une simple comparaison de valeur. Les formulaires doivent garder source brute et affichage effectif séparés.

`CompositeTargetRevision.prepareCanonical(...)` utilise ce contexte effectif, et son replay le vérifie. Les usages actifs doivent appeler cette API ; `prepare(...)` reste le contrat phrase-only historique pour compatibilité. La propriété `Review.canonicalCalendar` est éphémère et non sérialisée.

Root possède les patches stockage/Main/bindings. L’agent création adapte FirstProgramReferenceBinding, l’agent IA adapte la sélection de cible canonique. Aucun de ces fichiers centraux n’a été modifié par cet agent.
