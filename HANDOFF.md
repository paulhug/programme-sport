# P0 — catalogue partagé, Codex, 27 octobre 2026

Mission #168 sur `codex/capability-catalog-168-20261027`, empilée sur #171
(`14cabcfea85537a0cd87aa416fadbc83f1629fac`). Claude reste architecte principal.
Six capacités exécutables : objectifs, programmes, calcul sportif, historique
local autorisé, navigation et brouillon de pause d'objectif. Hub Programmes,
navigation Assistant et geste UI de pause raccordés au même contrat.
Résultats structurés/provenance et contrat de recommandation disponibles pour les
futures cartes/orbe, sans changement de rendu ni de gestes.

[Contrats et couverture exacte](docs/contracts/CAPABILITIES-P0.md) ·
[Tests, preuves de non-écriture et limites](docs/evidence/capability-catalog-168-20261027/RECEPTION.md).
Couverture partielle opérationnelle ; pas de lancement/reprise de séance par le
catalogue, pas de nouvelles cartes P4, pas de qualification Gemma/Galaxy.

---

# P0 bis — cerveau local, réception Codex du 27 octobre 2026

Mission #167 sur `codex/local-brain-167-20261027`, issue du HEAD Claude vérifié
`c41dee51682f27946ad4470c62e87cf80ba25567`. Claude conserve la direction.
Corrections reproduites : segmentation du garde-fou, refus des enveloppes sans
réponse, calcul d'allure sans inférence, négations d'adaptation/préparation,
réutilisation du moteur indépendamment du plafond de réponse par tour.
Instrumentation brute/retraits/final et première phrase brute disponible au banc.

[Réception, comparatifs, validation et recette restante](docs/evidence/local-brain-167-20261027/RECEPTION.md).
Les objectifs <5 % de secours et <2 s sur S21+ restent **non qualifiés** : aucun
poids Gemma disponible ici, accès officiel refusé au proxy. Les rejeux synthétiques
et historiques ne valent pas nouvelles inférences. Aucun APK, signature ou accès
appareil. #164 reste séparée ; aucune branche Claude ou Samsung modifiée.

---

# Refonte « instrument vivant » — 26 octobre 2026

Le propriétaire a donné carte blanche totale sur l'expérience. Les gels d'écran et les directives de présentation antérieurs ne s'appliquent plus. Les données, les garanties, la sécurité et le format de sauvegarde restent intacts.

- **Branche :** `claude/ux-entrainement-20261026`.
- **PR brouillon :** paulhug/programme-sport#165.
- **Direction de l'expérience :** [EXPERIENCE-FUTUR-2026](docs/EXPERIENCE-FUTUR-2026.md), qui décrit le Corps vivant, l'arène, le métronome, la signature, l'orbe et les règles de vérité.
- **Relais Work :** CW-UX27-001 et CW-UX27-002.
- **Bible de direction, à suivre en l'absence de Claude :** [DIRECTION-CLAUDE](docs/DIRECTION-CLAUDE.md) (vision, valeurs exactes de la direction artistique, composants, grille de réception, répartition des chantiers, besoins, réserves).
- **Plans et lots P0 à P10 :** [PLANS-INSTRUMENT-VIVANT](docs/PLANS-INSTRUMENT-VIVANT.md) ; répartition dans paulhug/programme-sport#166.
- **Avant reprise :** vérifier le HEAD distant.

---

# Convergence graphique — réception Codex, 25 octobre 2026

Branche `claude/ux-refonte-20261025`. Parent vérifié `55dae6ec8ce907bd009217f1ec204825d05a0d21`. Le SHA final est le commit portant ce HANDOFF et le reçu ci-dessous ; vérifier le HEAD distant avant reprise. Claude reste directeur principal, ChatGPT assure coordination/suppléance, Codex intègre Android.

Moteur Code `3afb1a907a7d1bfe43c570e436696621cd2c89bf` reçu sélectivement ; modèles GrokBot `26e1fac657119e4b1b5fc8146aa7a0e7584f6c25` reçus sans fusion générale. Deux guides réellement admis : row et RDL ; sept guides complets au total. Six modèles restent candidats isolés, deux machines bloquées. Treize démos Code non admises. Hip90 différé après comparaison visuelle réelle. Toutes les postures antérieures et leurs verrous sont conservés.

Compilation Android standard stricte réussie, 83 tests distincts ciblés réussis (dont 8 Android), 1 486 empreintes historiques et 72 rendus L-CL-36 identiques. 214 images natives Canvas/CPU Skia. Les 97 preuves v3 restent applicables aux sources protégées identiques, sans nouvelle campagne. Un raccord manquant des lectures 3D row/RDL a été corrigé, assertion conservée.

**Verdict : dépendance Galaxy ou propriétaire.** Sources prêtes pour qualification finale, pas d’APK installable nouvelle. SDK Samsung authentique non transportable localement (connecteur binaire/CLI Forbidden). Workflow historique inchangé : son gate complet autorise seulement l’ancienne branche Codex et exige le même SHA pour workflow/source ; il refuse donc actuellement la branche de refonte. Ne pas dispatcher ni signer sans décision/autorisation portant sur la candidate ; ne pas déplacer une autre branche. Aucun nouveau visa Claude revendiqué.

[Réception, preuves, candidats et gestes Galaxy](docs/evidence/graphics-convergence-20261026/RECEPTION.md) · [Préparation qualification et blocage exact](docs/evidence/graphics-convergence-20261026/QUALIFICATION.md).

---

## Historique conservé — mandat précédent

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
