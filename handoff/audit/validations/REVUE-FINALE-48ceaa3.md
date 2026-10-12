# Revue finale d'assemblage @48ceaa3 — Mistral Audit, cycle 17

- SHA Cursor figé contrôlé : `48ceaa3ca40ea2f8374b6507a3b9039ecc5fbfe4` (`feat(experience): raccorder l'historique santé et le journal fidèle` + parent `466d484` outdoor/première utilisation), sur copie de contrôle uniquement.
- Date des contrôles : 12 octobre 2026. Périmètre : **diff `7568295 → 48ceaa3` uniquement** (les cycles 14-16 ne sont pas rejoués).

## Tests réellement exécutés par l'audit (bornés, indépendants)

| Suite | Niveau | Résultat |
| --- | --- | --- |
| `ActivityOutcomesTest` (journal fidèle, nouveau) | JVM | 5/5 |
| `HealthHistoryTest` (années/mois/jours, TooDense — étendu par Cursor) | JVM | 9/9 |
| `FirstUseTest` (R21) | JVM | 7/7 |
| `TrainingEngineTest` (rapport, nouveaux états) | JVM | 10/10 |
| `HealthHistory2027JourneyTest` (navigation dense/incomplète/refus) | Robolectric | 4/4 |
| `SportJournalJourneyTest` (sept états, persistance, corrected, legacy) | Robolectric | 6/6 |
| `FirstUse2027JourneyTest` (indication affichée/fermée/recréée) | Robolectric | 5/5 |
| `Training2027JourneyTest` (séance vivante, arrêt précoce) | Robolectric | **7/8 — 1 échec, voir défaut F1** |
| **Total** | | **51/52** |

## Défauts bloquants pour une APK privée : **AUCUN**

**F1 (unique échec) — défaut de test chez Cursor, pas un défaut produit** : `stoppingEarlySaysWhatWillCountAndTheReportComparesPlannedAndDone` attend l'ancien libellé « Séance arrêtée : seul le réalisé est compté » sur `training-recap-outcome`, mais le raccord L-CL-13 (`48ceaa3`) affiche le nouveau libellé fidèle « **Séance partiellement réalisée : vos 2 séries faites comptent, la séance ne compte pas comme réalisée** » — message d'échec vérifié node par node. Le comportement produit est **exactement celui exigé** par ActivityOutcome/L-CL-13 (plus précis que l'ancien : il nomme les 2 séries, distingue PARTIAL, refuse le comptage comme réalisée). **Action Cursor : mettre à jour la seule assertion l. 187** vers le nouveau libellé attendu. Non bloquant pour une APK privée (le produit affiche la bonne information).

## Points de contrôle — tous vérifiés

1. **Historique Santé** : `HealthHistoryHost2027` mapping intact (`limited` → TooDense l. 25/44, stamp → Refused, annulation `ensureActive`) ; écran `HealthHistory2027` raccordé (années/mois/jours, TooDense sans impasse, périodes incomplètes dites, comparaisons sans invention) — Journey 4/4 + JVM 9/9 (9 tests étendus par Cursor, dont les nouveaux chemins denses/incomplets).
2. **Journal** : `ActivityOutcome` (nouveau composant Experience) — les 7 états présentés, **PARTIAL ne compte jamais comme séance** (`countsAsSession=false`), séries faites = faits, ABANDONED sans rien, correction dite sans changer l'état, vocabulaire identique au journal, noms inconnus jamais devinés (5/5) ; compteurs produit inchangés et fidèles (`Today2027` l. 283 `count { isCompleted }`, `ProductHomeScreens` l. 25) ; persistance vérifiée (SportJournal 6/6 dont legacy JSON).
3. **Outdoor** : préférence marche/trail = `prefer importance=6` (L-GK-17 consommé tel quel, `RouteMath` l. 151-154) ; **vélo et route distincts** (BIKE → aucune préférence piétonne, ROAD → `banned sentier/chemin/escalier`) ; fixtures IGN avec `.url` archivés ; première utilisation L-CL-11 consommée : indication sur Aujourd'hui, **mémoire hors journal** (`PreferencesFirstUseMemory` sur SharedPreferences `MODE_PRIVATE` — vérifié : aucune écriture `repo.*` dans `FirstUse2027`).
4. **Contrats réellement consommés, sans transformation incorrecte** : L-GK-17 → identique (contrainte et séparations) ; L-CL-12 → écran + Host adapté (cycle 15 : mapping correct) ; L-CL-13 → `ActivityOutcome` est une **implémentation fidèle** de la sémantique `ActivityFacts` (lecture nominale, sans dupliquer le modèle ni le toucher — documenté in situ, vérifié) ; L-CL-11 → indication + adaptateur candidat branché.
5. **Sécurité/persistance des nouveaux écrans** : aucun `repo.put/reset` introduit par les nouveaux écrans (FirstUse = SharedPreferences privées uniquement) ; le journal reste la seule écriture d'activité ; aucune donnée sensible ajoutée ; les gardes confirmation/backup inchangés (aucune occurrence modifiée dans le diff).

## L-ML-11 absent : **aucun risque exposé**

`SportHistory`/`JournalScenes` du lab ne sont pas dans l'arbre produit ; tous les compteurs exposés passent par `ActivityFacts.isCompleted`/`ActivityOutcome.countsAsSession` — contre-éprouvés fidèles aux cycles 15-16. L'absence de L-ML-11 ne crée **aucun défaut visible** ; son différentiel (qualifié cycle 16) reste un correctif de moteurs lab non consommés. **Aucun report exigé pour la bêta.**

## Réserves pouvant être vérifiées sur Galaxy (jamais prétendues testées ici)

- Comportement tactile réel de l'historique dense (pinch/boutons), TalkBack parlé sur les nouveaux états et l'indication de première utilisation.
- `PreferencesFirstUseMemory` sur appareil réel (persistance au redémarrage).
- Routage réel IGN en ligne (la préférence importance=6 n'est prouvée que sur réponses rejouées).
- GPS réel / instrumentés Outdoor (sonde service premier plan, campagne localisation) — cycles 13-14 ouverts.
- Chauffe/RAM sur historique cinq ans (l'optimisation 717 requêtes est JVM/Robolectric, pas appareil).

## Verdict de préparation à une recette physique

**L'assemblage `48ceaa3` est PRÊT pour une APK Preview privée Galaxy**, sous conditions explicites :
1. Cursor corrige F1 (une assertion de test) — sans effet produit, mais le banc doit être vert avant le gate.
2. La recette Galaxy suit le protocole existant (recette physique consolidée) ; les réserves ci-dessus sont le programme de vérification appareil.
3. Niveau de preuve actuel : JVM + Robolectric + compilation Android (cycles précédents). **Aucun appareil n'a été testé par Mistral Audit — aucune validation Galaxy n'est revendiquée ici.**

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 17.*
