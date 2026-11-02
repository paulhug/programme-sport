# C6 — placement explicite d'une séance depuis l'application

Depuis la page d'une ambition adoptée, choisir une séance candidate ouvre la feuille de placement. Son aperçu utilise `TrainingPreviewHost` existant. La personne confirme le jour de l'enveloppe et saisit son heure exacte, puis prépare et valide la carte P4. Le dépôt ajoute une seule activité PLANNED avec les étapes de prescription inchangées. Le reçu ferme la feuille et conserve « Annuler » dans la surface canonique pendant la fenêtre existante de huit secondes.

Base : `43dc1979a08462336fee48e48f55f53d30cd8516`. Raccord hôte/parcours : `6ca47c300641f30eef4f20ecf8b3b29d76ad520d`. Arbre assemblé qualifié : `184048563ebba3f81d4d7b5da5cf58d68eaeac8e`, avec conservation intégrale du HEAD de convergence `8bc3dd105f2304fadc28c90a31f6743a5421f4e3` (documents D35/D36/visas et langage approuvé reçu dans `38d8482f9`).

Les trois composants sont reçus par leurs seuls commits fonctionnels, sans reprise de vieux fichiers partagés :

| Composant | Source | Réception | Preuves réutilisées sans rejeu |
| --- | --- | --- | --- |
| Placement pur | `c35583e377a9cff9dc4de4e4e2787e2d54b96dcd` | `98a3ede30` | 8 tests |
| Feuille UI | `a834c7610` | `ea252358f` | 4 tests |
| Contrôleur P4/Room | `a12b5254380a05d0085db8c1dc302d0c09660682` | `d3b0e7d82` | 7 tests |

Les six fichiers source/test sont identiques octet pour octet à leurs sources ; les empreintes et XML sont conservés dans `RESULTAT.json` et `components/`.

**Nouveau parcours : un test MainActivity réussi**, sans suite générale. La capsule synthétique passe par les vraies têtes canoniques : test 10 km standardisé, sortie réalisée et disponibilité déclarée. Elle effectue l'adoption de l'ambition dans l'application puis choisit une candidate C4, ouvre l'aperçu réel, confirme le jour, saisit `10:17`, prépare P4 sans écriture puis valide. Elle vérifie une seule PLANNED, l'heure exacte et le JSON intégral des étapes, la relecture par une seconde connexion Room sur disque, puis le geste « Annuler » et son tombstone canonique. L'ambition et les autres têtes restent inchangées. Voir `MAIN-ACTIVITY-1-GREEN.xml` et `main-activity-run.txt`. Le même et unique parcours a aussi été rejoué après l’assemblage du langage approuvé et des documents récents : vert, 2 min 25 s. La première preuve verte avant ce regroupement est conservée dans `intermediate/before-language-GREEN.xml` ; elle ne compte pas comme une deuxième méthode de test.

Deux échecs intermédiaires du test sont conservés. La relecture utilisait `sportSnapshot().input.activities`, qui exclut volontairement les intentions PLANNED des activités réalisées. Le test relit désormais les têtes `activity` depuis Room, comme le contrat existant ; aucun moteur ni garde n'a été affaibli. Le sélecteur de candidate a aussi cessé d'exiger une forme « facile » non requise par ce parcours. La tentative initiale de nommer une tâche Samsung inexistante a échoué avant compilation ; aucun flavor n'a été créé.

Commande finale : `:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.AmbitionPlacementApplicationJourneyTest -PrequireSamsungSdk=true -PsamsungSdkAar=/workspace/sport-build/private-sdk/samsung-health-data-api-1.1.0.aar --dependency-verification=strict --no-daemon --max-workers=2`, Java 17, JVM de test 21, Gradle 9.6, init test-home existant. La compilation Debug est sa dépendance. L'AAR officiel, ses classes et les flags Debug Samsung/private sont vérifiés dans `official-input-check.txt`.

Revue indépendante : **positive**, voir `PEER-REVIEW.md`. Aucune règle de dose, budget, date, test, critique C4 ou stockage n'est ajoutée. Date/heure absentes, garde refusée ou lecture devenue inconnue restent des refus explicites du composant reçu.

Limites : la relecture utilise une seconde connexion dans le même processus ; aucune mort de processus, chiffrement matériel, qualification Galaxy/S21+/S25+, autorisation Samsung ou mesure GPU n'est revendiquée. Pas de nouvelle APK propriétaire, fusion main/#277, C5 élargi ou raccord C7. La réception vise uniquement la branche de convergence de #285 après conservation de ses nouveaux documents et de son lot de langage approuvé.
