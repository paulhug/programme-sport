# Attribution des quatorze échecs hérités

Source d'attribution : reçu #102 au HEAD `7552d2ec61b8ba851105f6d80755614846ae4bc5`, reproduction par Grok sur `53a675ec`. Ils ne sont pas attribués à Grok. Aucun résultat nouveau de requalification n'est déduit de cette attribution.

| Cas | Cause établie ou état du diagnostic | Traitement de ce lot |
|---|---|---|
| EnduranceProgressTest : distance sans durée (1) | Le rejet de durée effaçait aussi une distance indépendante connue. Source lue et échec précédent documenté. | Correction produit : distance historique conservée quand seule la durée manque, pas d'allure ; gardes des conflits, sources Outdoor à relire et DATA_GAPS conservées. Test existant intact, à rejouer. |
| EngineTest : exhaustivité (1) | Compteur historique 201 contre catalogue courant 202. | Assertion courante 202 + snapshot des 201 hors crawl + unicité du crawl. Pas de retrait du test. |
| PedagogyInventoryPlatformTest (2, SDK 34/36) | Exigeait une ancienne planche pour chaque exercice courant, incompatible avec le crawl explicitement sans image. | Exige les 201 planches historiques ; absence supplémentaire uniquement si déclarée NONE ; texte réel vérifié et absence exportée. Gardes de coordonnées et d'accessibilité maintenues sur les planches existantes. |
| PedagogyResources2027Test (1) | Assimilait les 201 fiches complètes/essentielles au catalogue courant. | Troisième catégorie explicite pour le seul crawl : vraie fiche du catalogue, texte et sécurité non vides, sans faux guide. |
| HealthMappingTest (1) | Assertion de manifeste interdisait encore le service de localisation désormais autorisé. | Ensemble exact des trois permissions FGS autorisées, service location non exporté, localisation permanente toujours interdite. Aucun changement du manifeste. Rejeu requis pour confirmer le résultat. |
| CapacitiesJourneyTest (1) | Identique sur la base, cause précise non établie ici. | Non modifié ; journal d'échec précis et rejeu ciblé demandés. |
| OfflineMapJourneyTest (1) | Identique sur la base. Le test suppose 24 appels ; l'effet du découpage hors ligne par sections reste une hypothèse à vérifier. | Non modifié ; pas de changement arbitraire du compteur. |
| PerformanceReviewJourneyTest (2) | Identiques sur la base ; lien Course et durées à requalifier après la correction de distance. Une causalité commune n'est pas prouvée. | Non modifiés ; tests ciblés demandés, aucun masque. |
| SessionChangeTest (1) | Identique sur la base. Cause précise non établie sans le journal de méthode. | Non modifié ; ne pas remplacer une assertion métier par un texte permissif. |
| UiJourneyTest (3) | Identiques sur la base. Méthodes et causes à isoler, aucune preuve d'une régression Grok. | Non modifiés ; journaux détaillés demandés. |

Bilan : six cas ont une incohérence localisée et une correction proposée ; huit restent à diagnostiquer. **Aucun de ces six cas n'est annoncé vert sur le HEAD de convergence.** Les instabilités SessionChangeGuardSheetTest / V2InteractionsTest et le démarrage à froid TCG restent distincts des quatorze hérités.
