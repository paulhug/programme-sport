# CHECKPOINT — correctif #107@8eab4968 (Grok Bot, en cours)

Branche indépendante issue du SHA Codex exact `8eab4968ee14b1dfc4b4ce64618a8166c06fe003` (82461af4 en est l'ancêtre ; fichiers planning identiques). **Ce n'est pas une qualification du SHA Codex.**

- 72a81d21 GK-107-02 : FirstTrainingTest:160 aligné sur « Ce n'est pas un test maximal ». B1 : FirstTrainingTest 8/8.
- 81673b62 instrumentation GK-107-03 (lignes `GK10703` dans le XML). B1 (1 passage) : 16 actions APPLIED ; la publication de `vm.state` est en retard sur le dépôt après onSaved en #1 et #16 (`publiée=false`), rattrapée avant l'envoi suivant cette fois-ci. Pas de blocage sur ce passage ; échec suivant découvert : `assertTextContains("plus large que les épaules")` sur « Conditions à reproduire » (ligne 131, assertion de texte entier ?) — à instruire.
- Prochaine étape : répétitions instrumentées pour capturer une décision STALE, puis correction du test par attente de la publication réelle.
