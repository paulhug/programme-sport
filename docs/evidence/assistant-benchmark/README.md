# Comparaison locale — cycle méga-bêta

Les JSON sont des exécutions réelles sur runner CPU x86_64, avec entrées fictives. Ils ne mesurent ni le Galaxy, ni sa batterie, ni son échauffement. Un job vert signifie que le benchmark a produit son rapport, pas que le modèle est accepté.

- Première exécution : Actions `35416590271`, Gemma 4 E2B/E4B, contrat initial. E2B produit fréquemment des blocs Markdown et du JSON incorrect. E4B respecte davantage le format mais confond ouverture et planification, et omet des intentions.
- Contrat précisé : Actions `35417100125`, source `f90f05b3efef5a901a3bf1a4bd0277cff9736e00`, mêmes 15 cas et comparaison avec Qwen 3.5 4B int8/int4. Ne pas utiliser ces cas ajustés comme jeu de validation indépendant.
- Gemma E4B avec contrat précisé : 15/15 JSON syntaxiquement valides ; navigation, typos, objectifs et demandes multiples améliorés. Échec de référence ambiguë (mutation sans id), outils supplémentaires et déclarations prématurées d’enregistrement. Le code refuse les arguments invalides et produit les reçus depuis les écritures réelles.

Le runtime Android est interchangeable et n’exécute aucun outil du modèle. Les réponses libres ne constituent ni prescription, ni diagnostic, ni preuve d’écriture. Le choix final exige un jeu séparé multi-tour/temps/provenance/injection, la comparaison Qwen et les limites physiques explicitement ouvertes. Aucune performance médicale n’est revendiquée.

Sources de runtime : https://developers.google.com/edge/litert-lm/android ; modèles et licences Apache 2.0 dans les fiches des dépôts Hugging Face `litert-community/gemma-4-E4B-it-litert-lm` et `litert-community/Qwen3.5-4B`.
