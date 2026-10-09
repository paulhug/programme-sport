La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est réécrivable.

## Checkpoint sécurité Work — 9 octobre 2026

Branche `chatgpt/samsung-health-android-043`, HEAD = commit contenant cette passation ; base
**5f28f6147c252c70b83f1590d43b7a414c443200** ; Work avancé à **add13efe2dbf56e85888f0a04885f4ba272ef10f**,
checkpoint distant préservé et ajouts réconciliés avant publication. Fetch natif tenté en premier, auth Git absente ;
refs distantes vérifiées par connexion GitHub. Travail local conservé, checkout isolé.
Claude initial **dfbf732f46cc0d98ab3ec1f0466a871e281a6df8** ; dernier observé
**214c0764a801448f0ff9f68f300e4d9b4c8f8517** (nouveaux chemins Santé Experience).
Chemins récents contrôlés : aucun chevauchement du code corrigé. **Aucun nouveau commit Claude
intégré, compilé ou modifié**, aucune surface Experience touchée. Rapport unique :
[SECURITY-2027-AUDIT](docs/SECURITY-2027-AUDIT.md), preuves dans `tools/platform-2027/evidence/security-*.json`.

Work : restauration journal refuse atomiquement collision d’ID immuable et résurrection d’une
entité tombstonée ; purge de fil sans limite de 2 000 tours, versions/métadonnées/FTS comprises ;
TCX protège chemins/namespaces, timestamps et unicité de métrique par étape, refuse un
libellé trop long ; GPX refuse un nom trop long au lieu de le tronquer ;
lecture bornée sans overflow. Format, schéma, brut/provenance/corrections et clés inchangés.
Diagnostics sans message arbitraire et checks manifest add13 conservés.
Manifeste fusionné preview sans SDK Samsung : 47 permissions ; capture/verrou, backup désactivé,
TLS, enveloppes de clés, transactions et limites d’import relus. Runtime OSV : 143 coordonnées,
aucun avis connu à la date de preuve ; build/Lint résolu strictement : 134 coordonnées OSV,
aucun avis connu ; 100 AAR/JAR runtime cachés conformes aux checksums. Actions par labels
mutables et absence du SDK Samsung restent des limites explicites.

ZIP historique : introduction `b771707…`, blob **2e9bd540312c2b9fcf2af884f186275debcec298**,
chemin exact `docs/design-v2/samsung-health-reference-originals.zip`. Copie tronquée retirée du
HEAD ; exception **historique seulement**, liée au chemin/blob/SHA-256, jamais au HEAD/index,
et ne retirant que le défaut de conteneur. Scan secrets brut et préfixe JPEG conservés.
Contre-tests exact/hash différent/autre archive/HEAD/ZIP valide verts. **Scan historique intégral
local NON VALIDÉ** : parent `8fd0a2d…` absent du checkout restauré ; résultat incomplet bloquant.
Le futur gate exige un checkout complet, sans réécriture d’historique ni allègement du scan.

Douze contre-épreuves applicatives échouent sur le code antérieur. **122 exécutions Android/JVM + 34 tests Python verts**, preuves dans
`security-tests.json`, compilation réelle Work et vérification Gradle stricte ; aucun gate/CI/APK.
Framework SQLite, Java AEAD et réouverture locale **≠ SQLCipher JNI, Keystore matériel, mort OS,
power-loss ou Galaxy**. Capture/récents/biométrie, caches/logs natifs, GPS/OEM, WAL et migration
chiffrée sur appareil restent ouverts. Aucun P46 fermé. SDK Samsung propriétaire absent localement.

À Claude, non normatif : confidentialité du brouillon Assistant `rememberSaveable` (SEC-O1,
preuve Work base, pas fuite hors sandbox établie). Arbitrage de propriété ouvert (SEC-O2) :
purge de fil/reset **sans trace** + restore complet confirmé de remplacement peuvent réintroduire
un ancien export ; ne pas inventer de rétention de données/IDs effacés. SEC-01 protège les
entités tombstonées seulement. Aucun mécanisme Experience ni prochaine décision Claude figés.
Antécédents plateforme : [rapport](docs/PLATFORM-2027-AUTONOMOUS.md),
[persistance](docs/PLATFORM-2027-PERSISTENCE-MATRIX.md), [défauts physiques](KNOWN_ISSUES.md).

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
