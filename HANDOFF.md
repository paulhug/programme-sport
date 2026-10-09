## Checkpoint Work — CI / supply-chain / gate — 9 octobre 2026

Branche `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ;
base **45d73aa3b199a8c20694b370d5b98b96ab6d1f6a**. Fetch/clone natifs tentés,
auth Git indisponible ; refs et snapshot Work exact vérifiés via GitHub. Aucun travail local
antérieur présent dans ce dossier. Aucun nouveau commit Claude intégré, compilé ou modifié.
Claude initial **0ee598d734f13f5f437d3172a50b12bbe3929b23** ; dernier observé
**37c7f39a266e30c6c6ccbf32d889bdbe1a5a0cce** : trois commits/huit chemins contrôlés
par leurs noms seulement, aucun chevauchement. Experience reste à Claude.

[Rapport du lot](docs/CI-SUPPLY-CHAIN-2027.md), [preuves ciblées](docs/evidence/ci-supply-chain-2027/local-tests.json).
Douze workflows audités ; 23 références de cinq familles d’actions épinglées aux commits
observés dans leurs dépôts officiels. Droits minimaux conservés : neuf contents:read,
trois contents:write nécessaires aux anciens writers. Aucune voie PR/fork ajoutée.
Injection source_ref démontrée avec une branche valide et corrigée par env cité.
Six contre-tests historiques rouges sur 45d73aa : replace/grafts, partial clone,
tags blob/arbre et ZIP sous tag désormais bloqués/inspectés. ZIP exact/path/blob/SHA-256,
historique uniquement, scan brut + préfixe JPEG et quinze tests existants inchangés.

Les deux futurs gates checkout toutes les branches/tags sans filtre, vérifient les objets Git
et scannent --history **avant Gradle** ; signé avant SDK/clé. Wrapper Gradle 9.6.0/checksum
existant, caches des gates désactivés, verification stricte. Source signée immuable,
absence d’outputs périmés, APK unique, champs statiques BuildConfig source/run/version,
provenance/hashs/run/tentative exigés ; rétention courte et publication sans annulation active.
**83 tests locaux ciblés verts**, 12 YAML/32 scripts shell vérifiés ; sept contre-épreuves
échouent sur la base. Tables DEX synthétiques/ZIP mocké et validateurs de transport mockés
≠ preuve de vraie APK. Lecture DEX réelle et chaîne build/sign/upload à confirmer au prochain gate.

**Full-history réel NON VALIDÉ** : snapshot local sélectif, parent add13efe non restauré ;
complete=false, 1 history-incomplete + 1 819 blob-unavailable sur l’index de base.
L’ancien manque 8fd0a2d n’est pas résolu par ce résultat. Aucun faux vert ; prochaine CI
consolidée doit produire checkout.json et repository-history.json complet sans constat.
Aucune CI lancée, APK, Release, version ou clé changée. Audit sécurité précédent acquis :
[SECURITY-2027-AUDIT](docs/SECURITY-2027-AUDIT.md) ; données/stockage/parsers inchangés.

Risques ouverts : banc llama.cpp non immuable/non vérifié par checksum obligatoire ;
PyPI/transitives/JAR de banc hors verrouillage complet ; images runners/JDK/SDK par patch
variables ; Node20/setup-java v4 déprécié. Observations, pas compromission prouvée ;
aucune campagne de mises à jour. Manifeste de provenance ≠ attestation SLSA signée.
Aucune validation Galaxy/SQLCipher/Keystore natif supplémentaire, aucun P46 fermé.
SEC-O1 Assistant/Bundle et SEC-O2 purge/reset/restore restent ouverts dans le rapport précédent.
Aucun nouveau problème Experience ni solution normative transmis à Claude.

## Règle canonique permanente

**Toute préparation Work destinée à Claude est candidate et non normative jusqu’à adoption explicite
par Claude. Claude peut l’utiliser, la modifier ou la rejeter sans considération du coût déjà engagé.**
Primitives/interfaces/adaptateurs paramétrables tant que la solution est ouverte ; ne jamais figer
une hypothèse ni invoquer tests verts, finition, performances ou heures investies pour imposer adoption.
Statuts : CANDIDAT — NON INTÉGRÉ ; PRÉPARATION PLATEFORME — NON NORMATIVE ; VALIDÉ TECHNIQUEMENT —
DÉCISION PRODUIT OUVERTE ; ADOPTÉ PAR CLAUDE ; ADAPTÉ PAR CLAUDE ; REJETÉ / SUPERSEDED.

> Les éléments Work préparés pendant ta pause sont des capacités candidates et non des décisions déjà prises. Audite-les avant utilisation. Tu es libre de les adopter, adapter ou rejeter entièrement. Leur existence ne constitue pas une contrainte d’architecture.

À la reprise Claude : lire le nouveau HEAD Work, identifier les préparations, vérifier correspondance
à son architecture actuelle et absence d’hypothèse ouverte figée, accepter/adapter/rejeter librement,
documenter l’arbitrage. Aucun composant de ce lot n’est réputé adopté par sa seule présence.

## Reprise suivante

Lot arrêté après ce checkpoint unique poussé. Fetch, deux refs réelles et préservation locale ;
respecter l’activité Experience de Claude. Work garde Android/données/sécurité/build/outillage.
Préparations candidates réévaluables ; aucun nouveau lot, release, version, signature ou CI
complète déclenchés par cette passation. Le scan historique complet reste préalable au gate.

## Dernière APK réelle

0.46.0/code56, `Programme-Sport-0.46.0-Samsung-recette.apk`, produit
`a5616c75f26888676e8d61477f66e70edfdee46c`, Run57 `37698230808` vert (2 015 tests),
SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`.
[Preuves](docs/GATE-V2-RUN53.md). Ce checkpoint n’y figure pas. Version/signature inchangées.
