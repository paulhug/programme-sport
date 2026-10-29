# Preuves brutes — recherche de protocoles C5 (2026-10-29)

- `abstracts/<PMID>.txt` : résumés PubMed obtenus par `efetch` (rettype=abstract, retmode=text) le 2026-10-29.
- `extraits/<PMCID>.txt` : fenêtres de texte autour des passages cités, tirées de la page HTML PMC consultée le 2026-10-29 (balises retirées, espaces normalisés). Seuls des extraits sont conservés, pas les textes intégraux.
- `RECHERCHES.md` : requêtes PubMed exécutées et résultats utiles.
- `SHA256SUMS` : empreintes SHA-256 de tous les fichiers de ce dossier, de `docs/chemin/c5/protocoles/` et de `tools/assistant-bench/corpus/chemin-c5-protocoles/` (chemins relatifs à la racine du dépôt), générées par `build_sha256sums.py`.

Le validateur `tools/assistant-bench/corpus/chemin-c5-protocoles/validate_protocoles.py` vérifie que chaque citation et chaque ancre de quantité figure mot pour mot (espaces normalisés) dans ces fichiers, que chaque fichier listé existe et correspond à son empreinte, et qu'aucun fichier n'est hors liste. Une citation intacte ne suffit pas : un résumé modifié ailleurs fait échouer le contrôle.

Le 2026-10-29 (correction des défauts de #238), une fenêtre a été ajoutée à `extraits/PMC4675198.txt` (« A convenience sample of 25 male … ») depuis le texte intégral déjà consulté le même jour, pour ancrer la répartition par sexe de Cejudo 2015 ; aucune nouvelle recherche n'a été faite.
