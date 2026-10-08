# Work — plateforme 2027, reprise en cinq minutes

Mandat du 8 octobre 2026. [HANDOFF](../HANDOFF.md) donne l’état, [BOUNDARIES](BOUNDARIES-2027.md) les protections, [contrats Android/données](contracts/WORK-PLATFORM-2027.md) les raccords et [preuves](PLATFORM-2027-VALIDATION.md) leurs limites. Le lot 1 commencé après `9f168bc` est acquis dans `fa68e0a`. Le lot 2 part de ce checkpoint : durcissement et preuves ciblés, sans chantier Experience.

## Responsabilités

| Claude, branche `claude/v2-specialized-systems` | Work, branche `chatgpt/samsung-health-android-043` |
| --- | --- |
| Anatomy Visual Renderer, Exercise Visuals, pédagogie globale | Android, Compose réel, chargement/rendu natif et adaptateurs |
| Experience Layer, UX globale, motion, Today, architecture interactive | Samsung/Health Connect, stockage/SQLCipher/migrations, sécurité et consentement |
| Direction visuelle, bibliothèque éditoriale/citations | MapLibre Native, gestes, GPS, offline, performance, tests/build/CI/APK/intégration finale |

Work n’invente pas une UX concurrente lorsque Claude est interrompu. Il peut corriger un raccord minimal existant pour rendre une capacité testable, et fournir primitives, mesures et garanties. Aucune obligation de conserver le shell ou le renderer historique. Aucun arrêt du travail plateforme dû au quota Claude ; ne pas figer son cycle créatif incomplet.

## Reprise et comparaison

1. Fetch puis vérifier HEAD local, distant Work et distant Claude. Conserver tout lot local. Si le transport Git natif manque d’authentification, les lectures GitHub autorisées peuvent vérifier/importer les objets exacts ; ne pas demander de reconstruire une APK.
2. Lire les nouveaux commits depuis le dernier SHA effectivement revu. Rapports phases 1/2/3 et alignement, contrats, code, tests, ressources et previews : distinguer déclaration de Claude et preuve Work.
3. Comparer au code local. Garder Work lorsqu’il est meilleur, prendre Claude sur gain réel, combiner sur gain démontré. Jamais selon ancienneté/auteur, jamais merge massif.
4. Compiler/tester les modules pertinents dans un snapshot immuable hors graphe produit ; enregistrer SHA, adaptations et coûts Android. Une fusion à blanc ou un banc JVM n’est pas une intégration Android finale.
5. Partager un checkpoint substantiel et une revue lisible, puis revérifier Claude à sa reprise. Aucun travail spécifique Garmin prioritaire ; handoff/export standards préservés.

## Lot courant

- Gestes : renouvellement Android de l’interception au `DOWN`, événements transmis sans reconstruction, multi-doigts séparés du tap volontaire ; lifecycle/permissions/caméra préservés.
- Assistant : hauteur mesurée, lecture historique indépendante du streaming, marqueur par fil, absence courte/longue distincte. Claude choisit le parcours final et le seuil UX ; Work fournit une politique configurable et une reprise Android.
- Outdoor : opérations atomiques par ID, memento validé, annulation de recherche sans modification, undo périmé refusé, tronçons inchangés laissés au cache validé existant. Aucun raccord géométrique inventé.
- Santé : dates source présentes, projections invalidées à l’import/révision, corrections lues une fois par agrégation, pas d’épisodes inutiles dans chaque batch, détail fin sans aperçu redondant. Historique complet accessible, absence jamais convertie en zéro, résultats limités explicitement refusés.
- Durée : primitive commune avec contexte et précision ; données/horloges/allures numériques restent exactes.
- Confidentialité : propriétaires de fenêtre existants maintenus, conversation générale partageable selon verrou, contexte/texte personnel Santé et lignes sensibles protégés. [Audit](PLATFORM-PRIVACY-2027.md).

## Livraison et niveaux de preuve

Tests locaux et ciblés d’abord. Actions lorsque la preuve apporte réellement quelque chose ; marge GitHub disponible, pas d’obsession de minutes. **Pas de gate complet, APK intermédiaire, Release ou changement de version pour ce checkpoint.** Le prochain gate final porte sur une vraie candidate consolidée après convergence créative et revue Claude.

Documenter séparément : codé, compilé avec Android, testé Robolectric/JVM, CI, appareil/Galaxy, non prouvé. La 0.46/Run57 reste la dernière APK ; aucune correction locale n’est présente dans ces octets.
