La 0.46 est un socle fonctionnel validé, pas la cible UX. L’Experience Layer actuelle est explicitement réécrivable.

## HEAD actuel

Work : `chatgpt/samsung-health-android-043`. Le HEAD de ce checkpoint est le commit contenant ce document : vérifier `git rev-parse HEAD` et le HEAD distant avant reprise. Base distante auditée le 8 octobre : `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, descendante de `b33b9101cad20cc7fcf9215ad07aa4488eff4c30`. Ce lot change seulement la mémoire documentaire. Source produit APK inchangée : `a5616c75f26888676e8d61477f66e70edfdee46c`.

## État physique réel de la dernière APK

`Programme-Sport-0.46.0-Samsung-recette.apk`, **0.46.0 / code 56**. Run57 **37698230808** vert : **2 015 tests**, zéro échec/erreur/ignoré ; lint, assemblage signé, identité, certificat, contenu Samsung/V2/MapLibre arm64 et sécurité verts. APK récupérée et octets contrôlés ; SHA-256 `5aa83527739ca293364ec15001ef7e9162edb806f9a61e27849489fad9de0fc3`. [Preuves CI et livraison](docs/GATE-V2-RUN53.md).

**Essai physique 0.46 rapporté par le propriétaire : défauts ci-dessous, aucune acceptation globale.** Les garanties privées/terrain/process death non explicitement confirmées restent à vérifier. Ne pas reconstruire cet APK pour un HEAD documentaire.

## Invariants majeurs

Données, intégrité, SQLCipher, signature compatible, migrations/restauration sans perte ; consentement/provenance/dates exactes ; aucune donnée fictive ; pause/reprise, programmes retrouvables, Assistant généraliste/contextuel ; archives volumineuses sans crash ; graphes exacts ; Samsung compréhensible ; Outdoor sans raccord inventé, vraie carte offline, GPS opt-in. [Frontières canoniques](docs/BOUNDARIES-2027.md).

## Problèmes physiques ouverts

Pinch Outdoor ; scroll trop sensible ; édition/suppression/réordre des étapes ; reprise Assistant après plusieurs jours et biais sports-first ; durées humaines globales ; portée `FLAG_SECURE` ; lenteur Santé ; refonte trop proche de l’ancienne, manque d’interaction, mouvement, profondeur et « wow ». Causes non établies. [Registre et critères](KNOWN_ISSUES.md).

## Chantier Experience 2027

[EXPERIENCE-2027](docs/EXPERIENCE-2027.md) et [VISUAL-DIRECTION-2027](docs/VISUAL-DIRECTION-2027.md) autorisent suppression, reconstruction et expérimentation. Aucun écran/layout/renderer/wrapper/flow historique à préserver par inertie. Réécrire les tests de présentation ; conserver les garanties. Ce checkpoint ne modifie aucun code ni test.

## État Claude

Branche indépendante `claude/v2-specialized-systems`, HEAD observé **`738cb488907b94d1aaaeb83cdebc0b3cb8e5da54`**. Rapports phases 1/2/3 et alignement lus en lecture seule : nouveaux atlas/visuels 2027, confiance terrain, index/navigation corrigés selon son rapport ; non intégrés ici, gains Galaxy non prouvés. [Revue active](docs/REVUE-INTEGRATION-CLAUDE-V2.md). Garder/prendre/combiner au cas par cas ; aucune écriture sur sa branche. Garmin spécifique non prioritaire.

## Prochaine action

Reprendre le lot produit Experience 2027 à partir des défauts physiques et des nouvelles frontières : établir les interactions vivantes, auditer renderer réel/gestes, reprise Assistant et performance Santé, comparer sélectivement les apports Claude. Tests locaux/ciblés pendant développement ; un gate final seulement sur une vraie candidate produit consolidée. Pas de micro-bêta, pas de validation écran par écran demandée au propriétaire.
