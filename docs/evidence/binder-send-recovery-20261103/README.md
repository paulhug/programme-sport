# Retrait d'une liaison Binder morte

Correctif agent `d9ae4a2bd4f3778a54118eccb80af5da4db0ff1e`, intégré par Work. Les trois contre-épreuves rouges puis les six cas verts sont conservés sans réécriture. `RECEPTION.json` et `sources.json` identifient le code testé : Robolectric SDK34 isolé, classes Android compilées de source16 et overlays explicites, sans modèle ni appareil. Les propriétés XML `unknown` ne sont pas une qualification intégrée du nouveau SHA.

Le retrait exige la génération et le Messenger encore propriétaires. Les demandes de cette liaison échouent avant une nouvelle tentative ; un échec tardif ne retire pas une liaison plus récente. Une transaction trop grande ne prouve pas la mort du service. Le reçu brut ne revendique pas une mort du processus sans événement Android.

Revue indépendante favorable. La compilation et les six cas sans overlay sur la prochaine source intégrée restent distincts de ces contre-épreuves. Le chat LiteRT n'est pas sélectionné par le parcours standard D-30 ; aucune conversation Nano ou déterministe n'est une preuve physique LiteRT.
