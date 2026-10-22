# Checkpoint 51 — gestes ciblés corrigés, gate consolidé

Parent : 400c482a6a90656641011835fb51757e9d355ed6. Aucun fichier de production modifié par ce lot ; aucun moteur, donnée, texte produit ou garde-fou changé.

## Diagnostic réellement obtenu

SHA 8330345d4f845e1bf0cbb1f4cdcb2c7277d0dc78, run 39336425476, job 118346951437 : compilation stricte production/tous tests hôtes et sources instrumentées publiques réussies. **95 JVM verts ; 135 app-ui exécutés, 131 verts, quatre échecs, zéro erreur/ignoré.** Inventaire par classe dans `49-RESULTAT-CIBLE.json`. Ce ciblé n’est pas la campagne entière et ne qualifie ni le parent 400c482a ni ce nouveau SHA.

- Santé : `HealthHistoryCatchUpJourneyTest:74` sélectionnait la première phrase contenant « pas encore relu », qui était la légende du graphe. Sélecteur maintenant limité aux descendants de `health-history-unread`, avec date de début attendue, puis assertions du canal effectif et de l’état non relu. Les appels de transport interdits, les runs inchangés, la restauration du contexte et la mesure originale unique restent vérifiés.
- Trois tests hôtes Outdoor tentaient `performScrollTo` sur le bouton fixe du footer, sans parent défilant : `OutdoorFreeRecordedPageJourneyTest:39`, `OutdoorOutingHost2027Test:49`, `OutdoorRecordingJourneyTest:79`. Le geste est désormais précédé de `assertIsDisplayed`, sans défilement artificiel ; les autres appels dans les panneaux réellement défilants sont conservés. Les contrôles caméra/retour, consentement/annulation, service réel, fin et absence d’activité fictive restent intacts.

Les scènes d’étapes et de fiche, leurs révisions/tombstones, le guidage, les sources historiques et les prescriptions passent dans ce ciblé au SHA indiqué. Les trois nouveaux cas d’intégrité de 50 restent à exécuter ; leur run est indépendant.

## Qualification du nouvel arbre

Le workflow hôte passe à `complete` : compilation et ciblés d’abord ; les suites transversales et app-ui entière ne deviennent admissibles qu’après succès. Aucune assertion désactivée, aucun échec ignoré, dépendances strictes inchangées. Une nouvelle campagne native est déclenchée sur ce même commit pour inclure les modifications de navigation et de lecture de 49–50. Les campagnes antérieures restent associées à leurs propres SHA. Aucun verdict de ces nouveaux runs revendiqué à la publication.

Contrôles locaux exécutés : assemblage/provenance/gel protégé, registre 72/72 (404 références), CI/références/auto-déclenchement (15 workflows), diff limité aux fichiers du lot : verts. `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : 49 verts ; `test_check_workflow*.py` : 24 verts ; `test_ci_supply_chain.py` : 11 verts. Ce sont 84 tests Python d’outillage, pas des tests Android. Les quatre corrections Kotlin de ce lot ne sont pas encore exécutées. Limites : AAR Samsung officiel absent, aucun substitut ; appareil Galaxy/GPU/Doze/voix réelle et jalon Preview toujours ouverts. Plan final existant dans `48-CAMPAGNE-NATIVE-CONSOLIDEE.md`, sans génération de paquet utilisateur.
