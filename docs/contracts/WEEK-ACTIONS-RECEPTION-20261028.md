# Raccord hebdomadaire central — 28 octobre 2026

Convergence #209 uniquement. Réceptions sélectives #219, #220 et delta #221 ; les moteurs antérieurs ne sont pas réimportés. La présentation riche de la revue appartient à Copilot Pro+. Aucun écran hebdomadaire concurrent n'est ajouté : les commandes sont accessibles dans l'Assistant existant et utilisent la carte P4 existante.

## Contrat utilisable par l'interface

`CapabilityUi.invoke(WeekReview, snapshot, pack, now)` fournit `CapabilityValue.WeekReview(report)` ; le même catalogue sert le chemin déterministe « Fais la revue de ma semaine ». Le rapport conserve ses faits, inconnus, contraintes, comparaisons et preuves P8. Cette lecture sportive ne transmet pas les mesures Santé. Les restrictions canoniques restent vérifiées lors d'une écriture, indépendamment du consentement de lecture du Copilote.

`AdoptWeek` prépare `WeekPlan(WeekAdoption)`, émis uniquement par `SportPlanner.plan`. Les propositions conditionnelles du Coach ne deviennent jamais arbitrairement sept séances. La sélection conserve les dates et le fuseau, les charges, séries et références d'allure réellement fournies. Course sans référence suffisante ou étape incompatible : non adoptée. Un manque de propositions n'est pas comblé par des séances synthétiques.

`ReplaceWeeklyBudget(mapOf(1 to 30, 3 to 60))` prépare un avant/après avec `WeeklyBudgets`. Un jour absent ne signifie pas zéro ; `null` retire les disponibilités déclarées. Le modèle doit retrouver les jours et minutes explicitement demandés. Il ne peut fournir ni journal Activity libre ni permis de confirmation.

`AppModel.prepareCapabilityAction(request, turnId?)` ouvre P4. Fermer ne modifie rien. Confirmer consomme le permis à usage unique et revalide les têtes du journal dans la transaction. Les séances adoptées sont exclusivement des `ActivityState.PLANNED` avec prescriptions, jamais des performances ni des Session réalisées. Une modification concurrente, même un aller-retour ABA de réglages, refuse le brouillon. L'échec d'un insert annule le lot entier. Le reçu comporte relecture et annulation selon le délai existant de huit secondes. Une correction ultérieure interdit une annulation qui écraserait cette correction.

Une activité adoptée ouvre son aperçu puis `startAdoptedActivity` : même identifiant, mêmes cibles, sécurité revérifiée, transaction conditionnée à l'activité attendue. La fin du runtime remplace la tête de cette même activité, conserve la provenance d'adoption et son fuseau, et garde les anciennes révisions. Elle ne crée pas une deuxième ligne de bilan. Un ancien aperçu ne peut démarrer une activité corrigée ni écraser une Session déjà commencée.

## Cinq intentions P8-E

| Intention | État réellement disponible |
|---|---|
| Accepter | Préparation puis validation P4 atomique d'intentions datées par le planificateur existant. |
| Refuser | Fermer l'aperçu sans écriture. Aucun registre durable de refus n'est inventé. |
| Examiner une autre | Ouvrir le planning et ses comparaisons existantes ; aucune autre semaine automatiquement adoptée. |
| Modifier une contrainte | Disponibilités déclarées : saisie existante puis avant/après et confirmation P4. Autres contraintes via leurs parcours existants, pas commande générique arbitraire. |
| Restaurer la précédente | Annulation du reçu courant pendant son délai, si ses têtes sont intactes. Restauration arbitraire d'une ancienne semaine indisponible. |

Les `executable=false` du moteur pur P8 sont conservés. Ils ne constituent pas une prétention d'exécution de l'hôte.

## Une seule vérité par domaine

- Records : `JournalNovelties.recordsWall` calcule ; `RecordsWall.scene` adapte les résultats. Même protocole, répétitions, charge, côté, qualité de technique et direction de test. Première valeur = référence, pas record. Une restriction actuelle n'efface pas les faits passés.
- Demain/widget : intentions du journal et planning réel, via `plannedFuture`. Les prescriptions adoptées gardent leurs cibles ; les propositions restent proposées. `JournalNovelties.loadReadings` fournit les charges typées aux surfaces.
- Corps : scènes temporelles P7. L'inventaire P8 des mois observés n'est pas assimilé à une mesure corporelle ni à une couverture continue.
- Guides : disponibilité effective issue des identifiants admis du registre, pas du statut candidat pédagogique. Les cas réservés restent refusés.
- Cache : contenu complet Pack et Session préservé ; admissions et prochaine frontière temporelle des restrictions incluses.

## Qualification

Les résultats réels sont consignés dans `docs/evidence/candidate-20261028/`. Aucun passage de compilation ou test hôte ne vaut mesure Galaxy. Les fixtures natives sont explicitement synthétiques. Aucune modification de schéma, sauvegarde, chiffrement, permission sensible ou signature Preview/production.
