# Checkpoint74 — recherche/recréation native instable, origine à localiser

**Réception72 réelle :** `4cece2255e319cab79b5acc425745baed4bbb196`, run39424066791/job118632031129. Compilation stricte des fixtures réussie. Deux tests ART terminés : séance/notification/recréations/résultat **réussi**, recherche/recréation **en échec** (`IllegalStateException`, 45,57 s). Campagne large non démarrée, conformément au garde fonctionnel. L’ACL entre campagnes n’a donc pas encore été exercée. Reçu issu de l’artefact GitHub : `74-RECU-NATIF-INSTABLE.json`.

Le même code Android et instrumenté avait réussi ces deux cas sur `f0b0ac95d1ae729d716354ccbf69843506b207b8`. Cette réussite datée reste réelle mais ne démontre pas le déterminisme. Le scénario de séance est vert dans les deux campagnes ; le scénario de recherche reste à stabiliser.

## Ce que prouve le journal

Le watcher rapporte `waiting for global-search-hit-exercise-pullup`. Ce marqueur est aussi le dernier laissé par l’attente avant l’ouverture de fiche, le retour et la recréation ; **il ne localise pas à lui seul l’opération qui lève l’exception**. L’artefact ne contient ni message ni pile source. Une durée proche d’un timeout d’ActivityScenario ne prouve pas une cause de cycle de vie. Aucun défaut de produit ou du banc n’est présumé résolu.

## Diagnostic borné ajouté

Dans le test existant seulement : phases fixes avant ouverture de fiche, retour, recréation et assertions après recréation ; au plus20 références de pile (classe/méthode, fichier `.kt/.java`, ligne) provenant exclusivement du code produit ou d’AndroidX test/Compose test/lifecycle. Le collecteur Python revalide ces champs, rejette chemins, messages, noms étrangers, valeurs non entières et champs arbitraires. Deux faits supplémentaires capturés avant recréation : correspondance booléenne de l’Intent observé par ActivityScenario et état du cycle de vie parmi les cinq valeurs AndroidX. Aucun contenu d’Intent. Aucun texte de recherche, coordonnée, contenu journal ou message d’exception ajouté au reçu. Toutes les assertions, les deux scénarios et leurs délais sont inchangés. Aucune surcouche éphémère : sources du HEAD compilées.

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **80 tests, OK**, dont filtrage des références et rejet de données privées. Assemblage/provenance, chaîne CI et diff contrôlés. Nouveau Kotlin instrumenté écrit, pas encore compilé/exécuté à ce checkpoint. Aucun code `src/main` modifié.

Le gate consolidé73 (`ea0a48c9fdcd3750a828f1c51f7a3b05794e8533`, run39424970560) continue sur ses sources figées. Le mode hôte des prochains commits repasse à `phantom-02` pour ne pas relancer 3577+ tests à chaque diagnostic ; la campagne en cours conserve `complete`. Nouvelle recette native destinée à localiser l’échec, pas à déclarer un ancien succès sur un nouveau SHA. En cas de réussite sans reproduction, conserver la réserve d’instabilité et les reçus contradictoires ; ne pas déclarer une cause corrigée.
