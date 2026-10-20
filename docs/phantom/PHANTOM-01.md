# PHANTOM-01 — continuité des actions et réception du socle

Statut : **développement publié à qualifier**, pas bêta fantôme réussie, pas gel fonctionnel.
Code exact : `1fbee60b19cf2ddea897a5eec235c9978361ac27`. Base `57316d6220ae565f99b860b64b6275d28b142c26`.

## Produit observable

Le socle réunit Sport 48–54, objectifs multiples et course réalisée, planning civil/club/budgets, première évaluation, batteries, Santé multi-source et Outdoor planifié/mesuré/journal. Les preuves détaillées restent dans les 72 décisions CV et les checkpoints, sans nouvel état « intégré » déduit de la seule présence de classes.

Ce cycle raccorde les décisions CV-SEANCE-9/10 : pendant une séance ouverte, Aujourd'hui montre son nom et sa reprise même si le Coach recalcule ; Entraînement réserve la proposition suivante à sa fin. Hors séance, le choix ou changement et le titre de la feuille concordent. Les réglages du jour ont un bouton visible, une feuille défilable et un titre distinct. La note d'activité faite et l'écartement Coach portent les mots décidés. Aucun nouveau moteur, résultat, schéma ni consentement.

## Qualification par étape

1. Ciblés JUnit `DayActionsAvailabilityTest`, Robolectric `TodayFunctionalConvergenceTest`, `UsabilityControlSheetTest`, `CoachJourneyTest`, `TodayResponsiveRecipeTest`, `SessionSwitchTypedJourneyTest` et `LiveSessionNavigationStateTest`.
2. Compilation stricte des modules et des trois fixtures techniques ; AAR Samsung absent = variante publique seulement.
3. Sur AVD compatible : banc existant `accelerated.py --campaign functional`, puis `--campaign beta` seulement après réussite. Recréation/notification et conservation d'identité obligatoires.
4. Gate hôte consolidé sur SHA figé ; pas après chaque modification documentaire.
5. Verdict indépendant du SHA final. Métadonnées/source/résultats conservés ; aucun binaire de livraison.

La réception Oki1 #144 qualifie la base57316d62 (2112 JVM +1375 app-ui, trois APK compilés), pas les modifications de ce cycle. Les anciens3564 et61/62 restent attachés à leurs SHA. Le qualificatif app-ui n'assimile pas tous ses cas à des tests utilisant Robolectric.

## Réserves

Runner CI sans allocation sur les deux derniers jobs connus ; origine administrative inconnue. Local : réseau restreint à corretto.aws, pas SDK/AVD/KVM utilisable. Pas d'installation répétée ni contournement. Sources Samsung privées, vraies inférences Gemma, GPS/GPU/tuiles/énergie/voix/haptique/TalkBack Galaxy à prouver séparément.

Le manifeste de gel sera créé uniquement après décision explicite du propriétaire. La prochaine recette utilisateur demeure la Bêta Révélation autorisée ; ce cycle n'en produit pas d'APK.

Réception ciblée39392907395 : runner_id0, aucune étape, aucun test. PHANTOM-01 bloquée à la qualification Android ; reçu62-RESULTAT-CI.
