# K — premiers résultats ART et campagne plateforme incomplète

Source exacte `c582a0e7f8b9d5bd6cfd1514979b0afa82e27c57`.
[Run 38162987228](https://github.com/paulhug/programme-sport/actions/runs/38162987228) terminé en échec le 11 octobre 2026.
[Reçu dérivé](K-NATIVE-RESULTS.json), distinct des fichiers originaux conservés sans modification.

| Niveau | Résultat réel |
| --- | --- |
| Python hôte | 30 tests exécutés et verts |
| Compilation Android stricte | Réussie ; fixtures instrumentées compilées |
| JVM / Robolectric K | Aucun test exécuté, reçus à zéro ; le libellé original K-compile ne change pas ce fait |
| ART bibliothèque | 9 tests exécutés, 9 verts, campagne complète |
| ART reprise après arrêt forcé | Lecteur dans un autre PID : 1 test vert, campagne complète ; l'arrêt du writer ne compte pas comme un test réussi |
| ART plateforme | 9 sélectionnés ; 3 succès individuels attestés par stdout, 1 échec, 1 cas commencé incomplet, 4 non commencés ; campagne globale non qualifiée |
| Appareil physique / Galaxy personnel | Aucun test ajouté |

Le nettoyage borné a résolu le blocage disque : 6 581 813 248 → 8 371 191 808 octets libres, boot ART effectué.
L'échec service est une attente de 120 s ; le reçu ne permet pas de savoir laquelle. Ajouter un diagnostic de phase avant de corriger le produit.
La limite globale de 600 s a ensuite arrêté Santé pendant CORRECTED_READ : ne pas déclarer ce cas réussi ou diagnostiquer un blocage produit à partir de cette seule interruption. Isoler les six cas échoués ou non terminés, avec budgets individuels ; ne pas refaire les acquis.

La fidélité de 1 095 600 points fins de 3 652 originaux et deux sources est passée sous SQLCipher natif.
Index froid annuel : 195 462 ms (premier progrès 23 535 ms), mois chaud 2 327 ms, jour après réouverture 122 ms.
Le PSS ponctuel de 131 063 Ko n'est pas un pic mémoire. Ces temps émulateur ne sont pas des temps Galaxy.
Les phases Santé complètes et interrompues restent dans le reçu dérivé ; toutes les données du banc sont synthétiques.

ZIP original récupéré avant la coupure du terminal : 89 992 octets, SHA256
`04f94633db1651d0486ab1dcd3c01388217a1578b81ba535433f09d229706140`, artefact 11711965931, 21 fichiers.
Les fichiers originaux sont présents dans le checkpoint local native-K ; leur publication intégrale reste à terminer dès que le terminal revient.
Ce checkpoint assure déjà la conservation Git des résultats, limites et empreinte, sans prétendre que le ZIP est commité.
