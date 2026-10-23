# Réception technique du prototype régional Grok

Branche `grok/offline-regional-maps-20261023`, SHA examiné `64e7ec3c4c3a6c4b1e2836395944096fc258ede4`, parent `ab48cf4c083193466b75ccb57a2724f32827a1d8`. Revue du 23 octobre 2026 (Paris). Les dix fichiers du commit et son contrat `docs/contracts/REGIONAL-MAP-20261023.md` ont été lus. Aucun n'est incorporé dans les sources de convergence à ce stade. La branche du donneur reste intacte.

## Verdict : reçu pour revue, non admis au produit

Le prototype fournit des archives PMTiles v3 et un style pour deux petites emprises réelles, Courmayeur et Hooker Valley/Aoraki. Il ne livre ni raccord Android ni pixels MapLibre éprouvés. Le contrat assume explicitement cette limite. La recherche initiale de branches/PR n'avait pas trouvé cette livraison ; la liste des refs du checkout CI l'a révélée, puis son HEAD et ses fichiers ont été vérifiés directement. L'absence de PR ouverte n'est donc plus retenue comme absence de livraison.

### Blocage de reprise après mort du processus

Dans `engine-core/src/main/kotlin/com/programmesport/regional/RegionalMapStore.kt`, `commit` (lignes 130–149) déplace successivement `published.pmtiles` puis `published.json` vers les deux fichiers `previous`, avant de déplacer les deux `incoming`. La restauration `restorePrevious` n'est appelée que dans le `catch` de ce processus.

Contre-exemple statique précis : arrêt du processus après le deuxième déplacement (ligne 141), avant celui de `incoming` (142). Au redémarrage, les deux `previous` valides existent, mais `presence` (35–53) ne les inspecte pas : elle renvoie PARTIAL si les incoming sont présents, ABSENT sinon. `open` renvoie null. Une nouvelle publication entre dans `commit`, qui supprime les deux `previous` aux lignes 137–138 avant d'avoir récupéré l'ancienne paire. Le cas d'erreur levée dans le même processus est couvert par le test `MoveGate`; il n'est pas une contre-épreuve de mort de processus. Cette analyse du code n'est pas présentée comme un essai Android exécuté.

Admission attendue : récupération déterministe de la paire valide avant lecture ou nouvelle écriture, interruptions à chaque frontière et réouverture dans un nouveau processus, sans perdre la dernière archive valide. Le système de publication canonique existant peut guider cette correction ; aucun second gestionnaire n'est construit ici.

### Limites de mémoire et de sélection

`presence` lit toute l'archive avec `published.readBytes()` (ligne 46) ; `readyCovering` appelle `open` pour chaque dossier avant de tester la boîte (57–60). `publish` conserve le ByteArray entrant et en relit une deuxième copie (71–104). Les limites proposées sont 128 Mio par archive et 512 Mio au total, mais les essais annoncés ne couvrent que des fichiers de 263758 et 149352 octets. La lecture par plages de `PmTiles.Archive` ne transforme pas ces vérifications du store en lecture bornée. Aucun OOM physique n'est prétendu : le problème constaté est l'allocation intégrale et l'absence de mesure au plafond proposé.

Admission attendue : hash en flux, sélection par métadonnées validées avant ouverture, mémoire bornée et budget disque cohérent avec les paquets IGN existants. Ne pas augmenter silencieusement `OfflineMapLimits`.

## Sources et droits examinés

Le contrat et les deux JSON indiquent © contributeurs OpenStreetMap, ODbL 1.0, emprises, dates et extraction `/api/0.6/map`. Le script ne télécharge pas de tuiles et retire les noms d'éditeurs. La provenance est explicite ; aucun accès aux serveurs de tuiles OSM n'a été ajouté. Une future distribution doit conserver attribution et conditions de redistribution ODbL des données dérivées. Le style place une attribution dans ses métadonnées, mais son affichage effectif dans l'écran Android n'est pas établi. Aucune conclusion juridique sur un écran non intégré n'est déduite du JSON.

Le sommet Aoraki et la continuité France–Italie–Suisse sont hors des boîtes livrées. Pas de glyphes distants : les noms présents dans les tuiles ne sont pas des labels affichés. Carte hors ligne ne signifie ni itinéraire hors ligne, ni chemin praticable, ni eau potable ou refuge ouvert.

## Suite délimitée

Recevoir une révision corrigeant la reprise et bornant les lectures, puis vérifier le raccord au rendu MapLibre existant, les superpositions canoniques de trace/position, l'attribution visible et un rendu Android hors réseau. Les tests JVM annoncés par Grok ne sont pas transférés à la convergence. Aucun code de prototype, moteur concurrent ou nouvelle dépendance n'est engagé par cette revue.
