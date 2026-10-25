# Relais Grok — moteur de carte, 25 octobre 2026

Branche : `grok/carte-moteur-20261025`, partie de `cac04f18` (`claude/ux-refonte-20261025`). Codex intègre par cherry-pick. Aucun écran ici. Pas d'écriture dans `CLAUDE-WORK-RELAYS.md`.

## Lot 1 — moteur de `b411cd17` sur la base à jour

Les archives régionales de `35f8ad3b` et le moteur PMTiles sont déjà sur cette base. Le Queyras publié a été réindexé (racine PMTiles valide, 6 456 437 octets) : le rejouer remplacerait cette archive par l'ancienne. Les commits de preuve CI, d'émulateur et de facturation Actions ne sont pas du moteur ; ils ne sont pas rejoués.

Ce qui est repris de `b411cd17`, par-dessus le rendu bêta (consentement par vue, jeton `__ps_map_view`, `CachedLeg`) sans le retirer :

- `rasterStyleTileSize` vaut 256. L'ancienne taille `256 / densité` (85 px en ×3) faisait demander environ neuf fois plus de tuiles, et des zooms > 19 refusés : fond OSM vide de près.
- Le repli Canvas ne demande plus qu'un zoom supplémentaire, pas deux.
- Un zoom parent est préchargé. OSM : deux requêtes à la fois ; les autres fonds : six. Mémoire de session des tuiles déjà reçues (96 corps, pas de disque, pas d'URL dans un journal). Le contrôle d'image ne décode plus le bitmap en entier.
- Boucle générée : si l'itinéraire IGN répond 403 ou 404, les mêmes points partent vers `hiking-beta` (BRouter), déjà utilisé hors de France. Un A → B n'est pas redirigé.

Preuves de ce lot : `RouteVariantTransportTest` 7/7 ; `MapLayersTest.overlaysUseThePublishedMatricesAndRemainAvailableAboveTheirNativeZoom` vert. Robolectric `sdk = 36` exige Java 21 ; Java 17 s'arrête avant les assertions. Pas d'essai téléphone.

Les lots 2 et 3 complètent ce fichier (état de chargement, codes d'échec, mesures).
