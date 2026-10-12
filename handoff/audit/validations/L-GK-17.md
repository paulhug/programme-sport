# L-GK-17 — verdict Mistral Audit

- Lot : L-GK-17 (routage montagne : `prefer importance=6` remplace le `prefer nature=sentier` rejeté), lab `grok/outdoor-finalisation-2027`
- SHA contrôlé : code `15d8b15ecab08b74e5a512d438eb3be7996a05d4` ; tip documentaire `73820a5cdb052669fedb4fa4831c632126c580b1`
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER — référence géospatiale consolidée : `15d8b15` (tip `73820a5`).**

## Tests exécutés par l'audit (différentiels, indépendants)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `IgnFootPreferenceTest` (3 nouveaux : Ceillac sans quitter la vallée, Guillestre→Ceillac gagne du sentier, boucle Guillestre sans autre géométrie) | 3 | 0 |
| `FootCorridorTest` (non-régression, adapté) | 3 | 0 |
| `RouteNetworkRankTest` (non-régression classement) | 7 | 0 |
| `MultisportPlannerTest` (non-régression planification) | 5 | 0 |
| **Total** | **18** | **0** |

## Contrôles essentiels — vérifiés indépendamment

1. **Contrainte supportée par le fournisseur et les paramètres** : `RouteMath.kt:153` envoie `{"constraintType":"prefer","key":"importance","operator":"=","value":6}` pour TRAIL/WALK ; l'URL de fixture contient exactement cette contrainte (vérifiée dans le `.url` archivé) et la réponse IGN est une vraie réponse 200 — pas un contournement. Le commentaire in situ documente le rejet HTTP 400 de `prefer nature=sentier` (`nature` n'accepte que `banned`) : le défaut réel est corrigé à la source.
2. **Fixtures IGN : provenance, version, géométrie, licence** : chaque fixture a son `.url` (URL exacte rejouée par `ReplayTransport` — toute autre demande = injoignable, rien n'est simulé) ; `resourceVersion` archivées (2026-10-07/08/09) ; licences documentées dans le README (IGN Géoplateforme, **Licence Ouverte 2.0**) ; géométries GeoJSON intactes.
3. **Améliorations réelles, pas un reclassement** : preuve directe de l'audit — la réponse `importance=6` de Guillestre→Ceillac est **une géométrie réellement différente** (1 319 points vs 924 au plus court, 12 976,8 m vs 12 558,1 m, resourceVersion 2026-10-09 vs 10-08) ; le test verrouille court : voirie > 11 000 m, préf : voirie < 3 000 m + sentier/chemin > 8 000 m — la correction du commit (11 656 → 2 844 m de voirie) est **une nouvelle réponse du service**, pas un post-traitement.
4. **Absence d'alternative sur la boucle Guillestre reconnue explicitement** : `guillestreLoopHasNoOtherGeometryUnderTheSupportedPreference` — le corps importance 6 du 12/10 a le même condensé que l'aller-retour sans contrainte (7997c3d4efc6, documenté, non recopié) ; l'URL ne contient pas de contrainte non supportée. **Le moteur ne fabrique pas d'alternative.**
5. **Marche/trail/course route/vélo séparés** : `RouteMath` — BIKE → transport cyclable distinct (pas de préférence piétonne) ; ROAD → `banned sentier/chemin/escalier` ; TRAIL/WALK → `prefer importance=6` ; EASY course → aucune préférence piétonne. Les 4 univers restent distincts.
6. **Restrictions ≠ garanties de sécurité** : `RouteNetworkRank.restricted()` — accès **explicitement** restreint dans le texte reçu ; vide = **inconnu, ni restreint ni libre** ; la notice produit dit « ce n'est pas une appréciation de sécurité », « trottoirs, trafic et visibilité non évalués », « praticabilité non garantie ». Aucune donnée inconnue transformée en garantie.
7. **Échecs fournisseur honnêtes** : `ReplayTransport` rejoue uniquement des réponses réelles par URL exacte, tout le reste = `Unreachable` (« injoignable ») ; l'absence d'itinéraire est un résultat explicite ; le note-off produit prévient « le service peut renvoyer la même route ».

## Instructions de raccordement (Cursor)

La référence géospatiale consolidée pour adoption est **`15d8b15`** (ou tip `73820a5`, code identique) : elle contient L-GK-11→17 en un seul SHA, moteurs outing/place inchangés (non-régressions exécutées). Remplace `1adc3c2` du cycle 12. JVM uniquement ; instrumentés/GPS réel/Galaxy inchangés — à Cursor. G46-MAP-01 reste suivi par Grok (fiche SUITE) — hors périmètre de ce verdict.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 13.*
