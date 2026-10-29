# Preuves brutes — recherche de protocoles C5 (2026-10-29)

- `abstracts/<PMID>.txt` : résumés PubMed obtenus par `efetch` (rettype=abstract, retmode=text) le 2026-10-29.
- `extraits/<PMCID>.txt` : fenêtres de texte autour des passages cités, tirées de la page HTML PMC consultée le 2026-10-29 (balises retirées, espaces normalisés). Seuls des extraits sont conservés, pas les textes intégraux.
- `RECHERCHES.md` : requêtes PubMed exécutées et résultats utiles.
- `SHA256SUMS` : empreintes de tous les fichiers de ce dossier et des fichiers de `docs/chemin/c5/protocoles/`.

Le validateur `tools/assistant-bench/corpus/chemin-c5-protocoles/validate_protocoles.py` vérifie que chaque citation des fiches figure mot pour mot (espaces normalisés) dans ces fichiers.
