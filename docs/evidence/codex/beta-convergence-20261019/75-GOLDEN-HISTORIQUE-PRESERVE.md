# Checkpoint75 — préserver la comparaison historique après le champ facultatif

Gate73, SHA `ea0a48c9fdcd3750a828f1c51f7a3b05794e8533`, run39424970560/job118635108439 : compilations strictes réussies ; **2346 tests /307 classes dans les reçus XML, 2345 réussites et un échec**. La suite app-ui complète est restée non exécutée après cet échec ; aucun gate complet vert revendiqué. Reçu `75-RECU-GATE-INTERROMPU.json`. Le rouge mobilité du moteur historique est, lui, la contre-épreuve attendue du script et son étape a réussi ; ne pas le confondre avec le défaut actuel.

Le seul défaut actuel est `CwEngines002GoldenTest` : la sortie `Step.toString()` ajoute `, presentation=null`, champ facultatif du lot67 absent du modèle historique. Les valeurs sportives comparées restent identiques dans le diff reçu. Le snapshot historique contient7451 lignes Step sans ce champ ; ce nombre n’est pas un nombre de tests.

## Correction minimale, uniquement dans les tests

Le sérialiseur de la matrice exige désormais `step.presentation == null` pour chaque sortie brute du moteur et retire uniquement le suffixe exact `, presentation=null)` ajouté par la forme Kotlin. Toute présentation non nulle échoue ; toute autre évolution de forme échoue ; les autres caractères et valeurs restent comparés à l’identique. Les deux snapshots historiques compressés ne sont ni réenregistrés ni modifiés. Les corrections VMA, les six refus pause et tous les compteurs historiques restent contrôlés.

Deux contre-épreuves vérifient le refus d’une présentation non nulle et la conservation des différences de durée, charge, allure et repos. La classe golden complète est ajoutée à la sélection PHANTOM-02 avant reprise du gate. Aucun code de production, moteur, dose, chiffrement ou illustration modifié.

Contrôles locaux exécutés : lecture du snapshot original, assemblage/provenance, chaîne CI et diff. **Les trois cas Kotlin de la classe ne sont pas encore exécutés à ce checkpoint** ; ni la lecture de7451 lignes, ni leur compilation future ne vaudront exécution. Le prochain ciblé les recevra.

La recette native74 sur `9a953512a301120833c089cb32a1b076853a1c08` continue indépendamment avec ses marqueurs non sensibles. La recherche/recréation reste non déterministe tant que sa cause n’est pas démontrée. Après réception du golden, reprendre une seule consolidation générale du lot corrigé. Aucune APK utilisateur ou fusion.
