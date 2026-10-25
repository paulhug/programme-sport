# Experience v3 — carte, Santé durable, parcours UX

Branche : `claude/ux-refonte-20261025`. Base du mandat courant : `edf4984559a75f24c8087eb3e5721f340460ee60`. Le HEAD publié portant ce fichier est la convergence ; le vérifier à distance avant reprise.

Claude reste directeur principal. ChatGPT coordonne pendant son indisponibilité. Codex est responsable de l’implémentation et de l’intégration Android. Référence prioritaire : [MAITRE-D-OEUVRE](docs/MAITRE-D-OEUVRE-20261025.md), complétée par le mandat du coordinateur reçu dans cette session.

## Mandat courant et reprise

Trois lots autorisés : Grok/carte diagnosticable → Santé longue dans le worker existant → UX générale. Codex seul édite HANDOFF et le registre des relais. Aujourd’hui reste référence de qualité. Pas de nouvelle permission, service, schéma, clé, secret, SEC-O2, APK utilisateur ni Release. APK local d’essai seulement autorisé après le lot 3 ; ne pas créer de clé.

Lot 1 reçu : Grok `6de19da8` par `f0f0ef88`, puis relevé en mémoire des réponses de tuiles (fournisseur, vrai code HTTP, taille, réseau/file, compteurs), refus OSM et choix IGN explicite, état visible sur la carte principale, mètres de refus vélo conservés jusqu’à l’écran. Compilation et 52 tests ciblés réussis. Plafond OSM 2 conservé : test de six réponses simulées confirme le plafond et sépare file/réseau, mais n’établit pas la cause Galaxy. [Preuves](docs/evidence/experience-v3-20261026/LOT1.json).

Lot 2 reçu : historique Health Connect confirmé confié au worker existant sous les accords déjà donnés ; compilation standard et 28 tests ciblés réussis. [Réception et limites](docs/evidence/experience-v3-20261026/LOT2.md). Samsung reste au premier plan faute de SDK authentique qualifiable ici ; aucun nouveau droit supposé. Lot 3 reçu : consignes des neuf croquis, recalcul du planning dérivé, barre accessible en grand texte et retour Santé/Progrès ; compilation et neuf tests UX ciblés réussis. [Réception UX](docs/evidence/experience-v3-20261026/LOT3.md). Mandat terminé : relais Grok parcours longs `d70dbad8` reçu sélectivement par `33f0ac5b`, 33 tests ciblés et compilation réussis. [Réception finale](docs/evidence/experience-v3-20261026/RECEPTION.md) : 97 cas distincts au total, aucun APK, pas de qualification Galaxy. Le code de production qualifié est `33f0ac5b9e7a28a3463f96b17f0c2f19a6843812` ; le commit de réception suivant ne change que le test UI et les preuves. Réceptions futures Code/GrokBot et Grok uniquement après signalement et lecture sélective ; ne pas les attendre.

## Reçu et raccordé

- Code : inventaire `8b5b7bcc`, Assistant `dda45199`, moteur de figures `77db4312`, relais `1b3df148`.
- Grok : seul écart restant `1bd6dff7` (boucles et échecs). Chargement/tuiles/navigation précédents préservés.
- GrokBot : `10bfdef3` L-CL-34 admis, `8c155673` L-CL-35 reçu comme ressources candidates.
- Assistant : engagements courants du journal Sport ; budget de tour transmis au processus LiteRT et borné par le profil. Lectures en lecture seule et consentement existant conservés.
- Boucles : code d’échec jusqu’à l’interface, motif conservé, réessai sans fausse route.
- Figures : deux nouvelles fiches réellement accessibles sans ancienne planche ; commandes existantes conservées ; vue issue de la posture ; 1 486 empreintes historiques inchangées.

Réception précédente `125d807` : compilation Android et **202 cas ciblés distincts reçus**, zéro échec/erreur/ignoré au terme de la réception. Pas de campagne générale ni de workflow. [Preuves, limites et recette](docs/evidence/convergence-20261025/RECEPTION.md) ; [registre de relais](docs/contracts/CLAUDE-WORK-RELAYS.md).

Réception L-CL-36 : **compilation Android et 46 tests ciblés distincts réussis** ; neuf fiches en clair/sombre, 18 captures Android, 72 rendus source vérifiés et 1 486 empreintes historiques préservées. [Reçu et limites](docs/evidence/lcl36-reception-20261025/RECEPTION.md).

## Suite réalisable et limites

- L-CL-35 : dix guides JSON sans moteurs de mouvement ; ne pas les admettre dans `Guides.IDS` / `GuideThumbnails.CHOICES` tant que les démonstrations complètes manquent. Les cinq guides existants restent reçus.
- L-CL-36 : source `6057f723`, neuf postures raccordées et quatre LEGACY remplacées. Chaîne d’admission stricte, étapes issues des postures et notes/limites visibles dans les fiches. [Réception et treize limites restantes](docs/evidence/lcl36-reception-20261025/RECEPTION.md).
- GPS dans l’Assistant : conserver le filtre existant ; séparer les consentements Outdoor/Santé reste une décision de confidentialité propriétaire.
- Samsung : AAR local vide, transport privé absent ; aucune compilation de variante Samsung ni faux SDK. Gemma réel, rendu natif/GPS et recette Galaxy non qualifiés.

Aujourd’hui, données, schéma, sauvegardes et SEC-O2 inchangés. Aucun nouvel APK, clé, signature, secret, permission, Release ou citation dans cette réception. La Preview historique run 102 ne qualifie pas cette refonte. Aucune fusion main ni écriture sur les branches sources.

[Historique complet avant cette réception, conservé à c5ed23b3](https://github.com/paulhug/programme-sport/blob/c5ed23b3dbccd6126669207ae9ffd54329c994c8/HANDOFF.md).
