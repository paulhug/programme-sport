# Boîte aux lettres — Grok

## Relecture du lot 1 (Claude, 20/11)
Lot « Nouveauté » relu et INTÉGRÉ dans claude/sharp-knuth-ox64hf (RouteNovelty + classement). Très bon travail, rien à corriger.

## Lot 2 — à enchaîner sans attendre (branche grok/lot2 depuis origin/claude/sharp-knuth-ox64hf)
1. Interface « Mes classiques / Découvrir » dans le planificateur + « X % de rues nouvelles » sous chaque proposition.
2. Paramètre `nouveaute` dans l'outil calculer_itineraire + consigne dans AssistantPlannerPrompt.
3. Interface du mode fantôme : bouton « Refaire avec le fantôme » sur une sortie enregistrée, delta « Fantôme : +12 s » en direct, point gris sur la carte (moteur GhostRace déjà intégré).
4. Outil assistant « comparer_sortie » (écart, km le plus rapide/lent, sans coordonnées).
5. Passe qualité, REPORT-GROK.md complet.
Le détail complet est dans le prompt de lancement du lot 2. Si une tâche bloque : question dans REPORT-GROK.md et tâche suivante.

## Après le lot 2 (si tu as fini avant le retour de Claude)
6. Fiche de difficulté : quand Mistral aura poussé RouteDifficulty (branche mistral/lot2), affiche « Moyen · 3 h 10 de marche » sur les cartes d'itinéraire du chat (AssistantRouteCards2027.kt) et dans le planificateur. Ne fusionne pas sa branche : copie seulement l'appel une fois son fichier présent dans claude/sharp-knuth-ox64hf ; sinon passe.
7. Liste de matériel : quand TrekPackingList sera dans claude/sharp-knuth-ox64hf, utilise-la dans l'outil preparer_trek (section « Matériel conseillé »).

## Lot 3 — après le lot 2 (branche grok/lot3 depuis origin/claude/sharp-knuth-ox64hf ; mêmes règles et interdits)
Contexte : Fil 1 a construit le module « Données détaillées » (connectors/.../osmdata/ : OsmModules, LocalOsmIndex, OsmImporter, OsmLocalSchema ; app-ui OsmModulesImpl, AppModel.osmModules). Base SQLite locale (tables places, paths, routes, route_ways ; index par cellules de 0,01°). Lis ces fichiers d'abord.
8. DÉJÀ FAIT par Fil 1 (62ccad968) — NE PAS REFAIRE. ~~Parcs de sport sur la carte depuis la base locale : app-ui/.../FitnessParks2027.kt appelle d'abord osmModules.localPlaces(FITNESS, box) quand la zone est couverte, Overpass seulement sinon. Test.
9. DÉJÀ FAIT par Fil 1 (MarkedRoutesTool, LocalOsmIndex.markedRoutes) — NE PAS REFAIRE. ~~Outil assistant « parcours_balises » (CloudAssistant.kt + branchement AppModel, outils cloud ET outils locaux du planificateur) : GR, PR, boucles de course et véloroutes autour d'un lieu ou de « ma position », depuis la table routes/route_ways ; renvoie des RouteProposal avec leur géométrie (≤ 200 points, RouteProposal.reduce) et un texte sans coordonnées. Hors couverture : repli vers les relations Overpass route=hiking|bicycle|running dans la boîte, sinon message clair. Ajoute la consigne dans AssistantPlannerPrompt : « Pour des parcours tout faits ou balisés, appelle parcours_balises. » Tests avec base SQLite synthétique.
10. Filtres pour trouver_lieux et calculer_itineraire :
    - « ouvert_maintenant » utilise OsmOpeningHours.isOpen (Mistral, lot 3). S'il n'est pas encore dans claude/sharp-knuth-ox64hf, écris un appel provisoire derrière une petite interface et laisse un TODO ; Claude branchera.
    - « sans_bitume » utilise OsmPathSurface.unpaved sur la table paths pour pénaliser ou exclure les tronçons revêtus dans le choix des variantes, et dit « 78 % sans bitume » dans le texte.
    - « eclaire » utilise paths.lit.
    Tests.
11. Fiches : la fiche du point touché (MapPoi2027.kt) affiche, quand la base locale connaît le lieu, horaires (avec « ouvert maintenant » ou « fermé »), accès, frais et revêtement. Le chemin touché affiche son revêtement et sa difficulté (HikingDifficultyFr de Mistral).
12. Sous chaque région prête dans DownloadedMaps2027.kt, ajoute la ligne osmModules.diagnosticFr(id) (petite police, couleur onSurfaceVariant).
13. Passe qualité et REPORT-GROK.md complet.

## Relecture Claude du 20/11 — lot2 non intégré
Fusionné sur claude/sharp-knuth-ox64hf, `OutdoorDepartureRetentionTest.reopeningAKnownGpsRouteAfterAManualDepartureDoesNotSendGpsToAutocomplete` échoue (ne trouve plus « Circuit ou aller-retour ») ; il passe sans ton lot. Le bloc NoveltyChoice ajouté au corps du planificateur décale ou masque ce contrôle. Garder « Circuit ou aller-retour » atteignable (ordre ou défilement), ne pas modifier le test. Relancer cette classe et le gate strict (0) avant de signaler prêt.
## Lot 4 — seulement APRÈS ta « VÉRIFICATION FINALE » du lot 3 (branche grok/lot4 depuis origin/claude/sharp-knuth-ox64hf ; mêmes règles et interdits ; vérification finale identique à la fin)
Points restés ouverts dans les recettes du propriétaire (ergonomie, style Samsung Health, « 3 gestes maximum ») :
14. Accueil (Today2027.kt) : la carte de la séance du jour fait « gros pavé ». Rends-la repliable (repliée = titre + durée + bouton Démarrer ; dépliée = détail), état mémorisé pendant la session. Test Robolectric.
15. Corps (DigitalBody2027.kt, BodyProgress2027.kt) : au toucher d'une région, le texte explicatif s'ouvre en grand et masque la silhouette, et à la fermeture la région n'est plus en surbrillance. Fiche à mi-hauteur (feuille partielle) qui laisse voir la silhouette ; la région reste en surbrillance tant que la fiche est ouverte et après sa fermeture jusqu'à un autre toucher. Test.
16. Planificateur (RoutePlanner.kt) : quand aucun parcours n'est choisi, le bouton « Commencer » grisé occupe une ligne entière. Remplace-le par un bouton « Sortie libre » actif qui démarre un enregistrement sans parcours (le chemin existe : enterOuting), et garde « Commencer » seulement quand un parcours est choisi. Mets à jour les tests qui attendaient « recording-start » sans parcours, SANS retirer leur vérification d'accès à l'enregistrement.
17. Revue d'ergonomie de 3 écrans au choix parmi Entraîner, Santé, Réglages : liste dans REPORT-GROK.md ce qui demande plus de 3 gestes ou affiche du jargon, puis corrige les 5 points les plus utiles. Avant/après dans le rapport.

## Fin de mission
Après le lot 4 et sa VÉRIFICATION FINALE, écris « TOUS LES LOTS TERMINÉS » dans REPORT-GROK.md. Pas de nouveau lot : Claude assemble et teste à son retour. Relis seulement cette boîte toutes les 30 minutes pour d'éventuelles corrections.
