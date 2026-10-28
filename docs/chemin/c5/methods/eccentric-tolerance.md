# Méthode — Tolérance excentrique

| Champ | Valeur |
| --- | --- |
| id | `method:eccentric_tolerance_v1` |
| capacityProvisional | `prov:eccentric_tolerance`, `prov:technical_descent` |
| version | 1 |
| dateVerification | **2026-10-28** |
| evidenceLevel | **B** (études expérimentales downhill / effet de séance répétée) |
| provisionalOntology | true |
| qualificationStatus | **documentaire** — ne prouve pas méthode qualifiée / testée / activable (D-06) |

## Intention

Préparer les tissus (quads, chaînes antérieures) aux contraintes excentriques de descentes prolongées (trail, Diagonale, VK).

## Sources consultées

1. Bontemps et al., downhill running / dommages musculaires — PMC [PMC11129977](https://pmc.ncbi.nlm.nih.gov/articles/PMC11129977/) — HTTP 200, 2026-10-28.  
   - Course en descente ↑ marqueurs de dommage, ↓ force volontaire ; récupération typique ~quelques jours.
2. Khassetarash et al., *Neuromuscular… adjustments following repeated bouts of downhill running* — PubMed [34098176](https://pubmed.ncbi.nlm.nih.gov/34098176/) — HTTP 200, 2026-10-28.  
   - Effet de séance répétée : 2ᵉ bout moins dommageable (protection).

## Prérequis

- Base de course / force relative minimale.
- Espacer les bouts downhill agressifs (≥ ~7 j si DOMS marqué ; ne pas empiler 2 séances dures à J+4).

## Contre-indications / limites

- Tendinopathies / douleurs antérieures de genou non stabilisées → clarification / feu vert.
- Ne remplace pas la technique de descente sur sentier réel.
- Protection temporaire (semaines), pas permanente.

## Test associé

- Sortie contrôlée en D− (tapis négatif ou descente connue) + journal DOMS / perf force isométrique simple si disponible.
- Ne pas inventer de seuils CK.

## Transfert pack

`prov:eccentric_tolerance` / `prov:technical_descent` → méthode + tests de terrain. Pas de code moteur.
