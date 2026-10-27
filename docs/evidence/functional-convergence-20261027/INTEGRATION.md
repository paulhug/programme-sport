# Convergence fonctionnelle — réception du 27 octobre 2026

Direction UX : Claude, `DIRECTION-CLAUDE`, `PLANS-INSTRUMENT-VIVANT`, contrats C1–C9 de `INTELLIGENCE-INCARNEE-P1-P2`.

## Sources reçues

Les SHA distants exacts figurent dans `sources.json`. Nouvelle branche issue de #181 `5222326e`, sans modification des branches sources.

- Claude #165 : delta `23123626..284e8dc3`, reçu par `715466eb`. Seul conflit : registre des relais ; les deux contributions sont conservées.
- Grok #179 : commit propre `7e2f8c8f`, reçu par `2880304a` ; #176 était déjà présent.
- Oki1 #180 : différence propre du moteur #175 déjà reçu vers `012605f1`, plus preuve FutureArm et documentation ; pas de seconde réception de #175 ni des fichiers UI Claude hérités.
- GrokBot #182 : delta du module visuel depuis #178 vers `61e9d4e4` ; candidats uniquement. Les empreintes et admissions de #181 restent en vigueur.
- Les deux derniers deltas sont reçus dans `08ea4238`.

Lors du second contrôle, les cinq HEAD étaient inchangés. Au contrôle de publication, Claude a avancé à `0a3e6ee1` : delta et relais lus, nouvelle livraison P7 non incluse dans les cinq SHA reçus ([détail](HEADS-FINAL.md)). Le corps de #180 annonce désormais #183. Cette suite est extérieure aux cinq SHA demandés ; elle n'est pas déclarée reçue ici.

## Contrats exécutés

| Famille | Chemin réel | Limite explicite |
| --- | --- | --- |
| C1 | Identités exercice, muscle, série (`session/set`), séance, test, itinéraire dans `AssistantContextSelection`. Résolution sur le journal/catalogue actuel par `CopilotReadings` | Une identité absente échoue ; aucun intitulé UI ne devient une mesure |
| C3 | `calculate_object` → adaptateur de confiance → `AskComposer`, commun aux cartes des lentilles et au catalogue | Pas de deuxième moteur de statistiques ; les lectures inconnues restent des cartes Unknown avec leur raison |
| C3 calculs | comparaison avec la séance précédente, progression d'exercice, séries musculaires pondérées, synthèse et comparaison à la période précédente, historique du protocole d'un test | Pas de sélection arbitraire de deux séances/périodes distantes dans cette tranche |
| C2 | Exercice, bilan de séance, activité, itinéraire sauvegardé précis, résultat de test guidé, date du Fil, planning, douleur préremplie, réglages Assistant | Les tests sans protocole guidé disponible refusent l'ouverture du catalogue ; aucune substitution silencieuse |
| P4 | Pause, annulation planifiée, fin d'objectif, prolongation d'échéance → aperçu révisé → permis unique → transaction → reçu → annulation canonique | Objectif actif/maintien, échéance existante et ultérieure. Huit secondes pour annuler, révisions intactes requises |
| P6 | Rapport intact → `TrajectoryTimeline` → `SimulationFutureAdapter` → `FutureArm` → avenirs du Fil | Une hypothèse exposée dans Planning ; aucune adoption. Les propositions sans date ne deviennent pas un calendrier |
| Santé | Archive chiffrée → lecture de sept jours civils → `DailyComposer`, sources séparées | Sommeil, FC repos, pas, VFC présents dans la projection scalaire. Pas de téléchargement ni de nouveau schéma |
| Atlas | Profil sourcé → `AtlasActivity`, mode réel et allure/vitesse saisie → Explorer | Pas de puissance vélo ; absence/refus explicite sans preuve. Suivi/ghost v2 reçus mais pas de nouvelle surface live |
| Visuel | Farmer en marche, bulgare et step-up 3D reçus | Candidats, pas de nouvelles admissions |

Les nouvelles lectures ne donnent aucun mutateur au modèle. Les faits Santé et les lectures de contexte restent soumis aux frontières existantes. La révocation masque immédiatement un ancien contexte conservé pendant le recalcul. Les jours absents ne deviennent pas des zéros.

## Écritures et présentation P4

`ActionDraft` conserve l'objet avant/après typé en mémoire ; le digest du permis inclut l'après. Le dépôt refuse tout changement hors statut COMPLETE ou échéance seule. Le contrôle des révisions, consentements, contraintes et sessions reste atomique. Une date devenue passée à la confirmation est refusée. Le reçu conversationnel et son annulation réutilisent le journal existant.

La présentation définitive reste à Claude. Les états sont fournis dans les flux P4 existants ; aucun nouvel écran de revue. La modification d'échéance seule dans le formulaire d'objectif principal prépare P4 ; une édition de plusieurs champs conserve son parcours canonique existant. Les commandes déterministes de cette tranche utilisent un identifiant exact : `Termine l’objectif <id>` et `Prolonge l’objectif <id> au AAAA-MM-JJ`. Les reformulations plus larges restent à étendre sans donner au modèle le pouvoir de deviner une cible.
