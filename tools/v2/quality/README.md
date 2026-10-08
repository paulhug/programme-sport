# Contrôle statique de qualité V2

Reprise sélective du chantier D de Claude, source
`d16ebf1ebbe790f22de2c675ad00876b4f4e3d84`, sans fusion de branche.
Arbitrage : [revue d’intégration Work](../../../docs/REVUE-INTEGRATION-CLAUDE-V2.md).

```bash
python3 tools/v2/quality/gate.py --strict
python3 tools/v2/quality/gate.py --ref 347fe2c
python3 tools/v2/quality/test_gate.py
```

Python standard et Git uniquement. `build-preview.yml` exécute le contrôle strict sur
l’arbre effectivement construit. Les 28 tests du contrôle se lancent explicitement ; quatre
lisent les vrais anciens commits `b771707`, `b8f60a3`, `eb058ea`, `98cb4fe`. Ils sont ignorés
si ces objets manquent : ce résultat ne doit jamais être déclaré « 28 tests verts ».
Ils ont tous été exécutés lors de cette adoption, sans ignoré.

Le registre précise les primitives et l’interrupteur de mouvement. Les listes de composants
obsolètes et d’écrans exigeant des états restent volontairement vides : aucun nouvel écran
n’est réputé couvert sur cette base. Les vérifications ciblent les dessins en bâtons, actions
vides, fausses tuiles de mesure, animations hors interrupteur et textes provisoires.

Ce contrôle est heuristique, pas un audit esthétique, un test d’interaction ni une recette
Galaxy. Il complète les parcours Compose et l’inspection des captures ; il ne les remplace pas.
