# Architecture — socle réel et liberté de reconstruction

Produit audité : `a5616c75`, Run57/0.46.0. Kotlin/Compose natif, six modules Work : `domain-model`, `engine-core`, `content`, `connectors`, `data-local`, `app-ui`. Room/SQLCipher et événements/sources/corrections versionnés, moteur sportif déterministe, intégrations Samsung/HC et cartes/Outdoor, Assistant local. Les modules Claude nouveaux ne sont pas embarqués par ce checkpoint.

**SUPERSEDED comme prescriptions d’architecture présente :** ancien titre 0.10, classes/tables/UI immuables, plafonds d’import/absence d’auto-sync ou de localisation/paquet offline, layouts/catégories imposés, ancien veto de stack appliqué à toute reconstruction. Les [ADR intégraux](archive/pre-experience-2027/docs/ARCHITECTURE.md) sont une mémoire des contrats et migrations, pas le plan du renderer 2027.

## Contrats actifs, implémentations évolutives

- Faits confirmés/versionnés et corrections sans réécriture silencieuse ; projections dérivées reconstructibles.
- Horloges, exactitude de dose et restrictions, identité de séance/pause/réalisé ; pas de fait futur ou fictif.
- Concurrence/transaction/révision et annulation sûre ; aperçu périmé ne devient pas lancement/écriture.
- Données privées chiffrées, clés/sauvegardes compatibles, restauration additive et consentements bornés.
- Dates/unités/provenance ; lecture d’archives pluriannuelles bornée et accessible.
- Moteur calcule les prescriptions métier ; modèle explique/converse ; écriture typée/confirmée avec reçu réel.
- Outdoor segmenté, topologie honnête, carte offline réelle et GPS volontaire sans sortie implicite.

[BOUNDARIES-2027](BOUNDARIES-2027.md) est l’inventaire canonique. Nav, route/state ownership, classes/modularisation/cache/renderer/bridge peuvent être supprimés ou refondus, avec preuve des contrats ci-dessus. Le natif reste un socle pertinent ; une autre stack doit justifier gain/coût/compatibilité, sans interdiction arbitraire ni migration pour son seul prestige.

La conception suit [EXPERIENCE-2027](EXPERIENCE-2027.md), pas la conservation d’anciens types par défaut. Les schémas sérialisés restent lisibles par migration ; une nouvelle structure n’a pas besoin de garder leur forme interne. Tests de contrats survivent ; locators/classes/structure hérités se réécrivent.
