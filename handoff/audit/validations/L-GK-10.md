# L-GK-10 — verdict Mistral Audit

- Lot : L-GK-10 (revue R10/R11 : correctifs RV-13, RV-15, RV-16), `grok/ui-2027-outdoor-cursor`
- SHA contrôlé : `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244`
- Date des contrôles : 12 octobre 2026 (commit d'audit db565d4, 16:22 UTC ; commits sources : 5720ba9 15:21 UTC, 2dbbe2a0 14:23 UTC)
- Verdict : **PRÊT À INTÉGRER**

## Correctifs vérifiés indépendamment (code relu + exécution)

| Écart revue (L-CL-08) | Correctif à 5720ba9 | Vérification audit |
| --- | --- | --- |
| RV-13 (bloquant) « Descendre » coupé | `ActionPair` pour Monter/Descendre dans `LongRoutes2027.kt` + test de hauteur réel (`boundsInRoot.height`, ratio 1,25) | code relu ; test exécuté vert |
| RV-15 (mineur) guillemet orphelin | espaces insécables `\u00A0` dans `«…»` dans `OutdoorPlanning.kt` (lignes 76/79) | code relu ; scènes exécutées |
| RV-16 (mineur) loupe en tête de lieu | `SportIcons.Routes` dans `PlaceSearch2027.kt` | code relu ; Journey exécuté |

## Tests exécutés par l'audit sur 5720ba9 (indépendants des 12/12+12/12 annoncés par Grok)

- Scènes `experience-2027` outdoor : **37/37 verts** (dont `OutdoorPlanningTest` 12/12).
- Robolectric `OutdoorPlanning2027JourneyTest` : **12/12 verts**, dont `descendreIsNotTallerThanMonterAtLargeText` (la hauteur est mesurée, pas seulement affirmée).

## Périmètre confirmé

- Seuls 5 fichiers touchés (c25aff0 → 5720ba9) : `LongRoutes2027.kt`, `PlaceSearch2027.kt`, les deux tests, `OutdoorPlanning.kt`. **`ListRow`/`DesignSystem.kt` non modifiés** — RV-14 reste bien le report de `ListRow` (`2dbbe2a0`, Claude) par Cursor, comme la fiche le déclare.

## Conditions et réserves

1. Niveau de preuve : JVM + Robolectric (dont mesure de hauteur). Instrumentés non exécutés (MA4-04, ouvert — Cursor), aucun émulateur, aucun Galaxy : **ce verdict n'est ni Validé Android ni Validé Galaxy**.
2. Ce SHA n'est pas celui de l'assemblage courant (`b51a5998` contient encore `c25aff04`) : Cursor doit reporter ces 5 fichiers lors de la prochaine intégration, en même temps que RV-14 (ListRow), les deux étant complémentaires pour la validation esthétique finale de R10–R12.
3. Anomalies citées par Grok restant ouvertes : G46-MAP-01/02/05 (non vérifiées par cet audit — hors périmètre du lot).

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 6.*
