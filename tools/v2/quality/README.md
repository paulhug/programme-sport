# Contrôle de qualité visuelle V2 (chantier D)

Garde-fous étroits contre le retour de vestiges V1 dans `app-ui`. Contrat, règles, référence
et limites : [`docs/contracts/VISUAL-QUALITY-V2.md`](../../../docs/contracts/VISUAL-QUALITY-V2.md).

```bash
python3 tools/v2/quality/gate.py                                   # arbre de travail
python3 tools/v2/quality/gate.py --ref b8f60a3                     # un commit, lecture seule
python3 tools/v2/quality/gate.py --ref 98cb4fe --since b771707 \
    --markdown docs/contracts/visual-quality-baseline-98cb4fe.md   # rapport lisible
python3 tools/v2/quality/test_gate.py                              # 28 tests
```

- Python 3.11 standard et `git` uniquement.
- **Non branché sur la CI** : pas de `__init__.py` dans `tools/v2`, donc
  `unittest discover -s tools` ne découvre pas ces tests.
- Les décisions (interrupteur de mouvement, composants obsolètes, écrans à trois états) vivent
  dans `registry.json`, pas dans le code.
- Les tests `RealWorkCode` lisent les commits `b771707`, `b8f60a3`, `eb058ea` et `98cb4fe`. S'ils manquent au clone,
  ces tests sont sautés avec un message ; pour les jouer, lancer
  `git fetch origin chatgpt/samsung-health-android-043`.
