# L-GK-12 — verdict Mistral Audit

- Lot : L-GK-12 (emprises hors ligne autour de ±180°), lab `grok/outdoor-finalisation-2027`
- SHA contrôlé : `05a4076878de90fd593db8544e9dbc719cba5302` (code `070a9a0`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER**

## Vérifications exécutées par l'audit (tests ciblés, indépendants)

- `OfflineAntimeridianTest` : **10/10 verts** — cas demandés vérifiés : boîte ordinaire unique, Greenwich à cheval sur 0, latitude haute élargit la longitude sans changer la formule, marge au-delà de 180° = deux petites boîtes (pas un refus), franchissement dans les deux sens sans boîte mondiale, franchissements multiples restent locaux, longitude exactement à la coupure + géométrie invalide, et `noWorld()` vérifie qu'**aucune emprise mondiale fictive n'est produite**.
- `WorldFixturesTest` (extrait réel de Taveuni) : **10/10 verts** ; `OfflineCorridorTest` 2/2 ; `OfflineCorridorUpdateTest` 1/1 ; `outdoor-android-probe` Robolectric complet : **BUILD SUCCESSFUL** (consumateur sonde inchangé).
- Code relu (`OfflineCorridor.kt`) : `crosses(a,b) = |b.lon - a.lon| > 180.0` ; la découpe rend une emprise par côté (`pieces`), `MapBounds` et le manifeste inchangés — conforme à l'annonce.

## Cas adverses et consommateurs

Les cas adverses de la mission sont couverts par les 10 tests (géométrie invalide, coupure exacte, double franchissement, latitude haute). Consommateurs vérifiés : `OutdoorProbeTest` mis à jour dans le même commit (aucun consommateur cassé — probe Robolectric vert).

## Conditions d'intégration

Niveau de preuve : JVM + Robolectric probe. La référence lab Outdoor pour adoption devient `05a4076` (descendant de `e13251b` qualifié L-GK-11 — le reste du moteur inchangé). Instrumentés/GPS réel/Galaxy : inchangé — à Cursor.

*Rapport complet : dépôt éditorial `mistral-audit/registre-2027`, cycle 8.*
