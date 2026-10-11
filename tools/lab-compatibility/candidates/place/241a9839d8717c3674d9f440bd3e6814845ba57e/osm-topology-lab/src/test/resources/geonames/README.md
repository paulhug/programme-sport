# Fixture GeoNames dérivée (CC BY 4.0)
Source : GeoNames (https://www.geonames.org), licence Creative Commons Attribution 4.0. Téléchargement UNIQUE le 11/10/2026
de cities500.zip, FR.zip, FJ.zip, alternateNamesV2.zip, admin1CodesASCII.txt, admin2Codes.txt, countryInfo.txt
(empreintes : `SOURCES.sha256`), conservés hors git dans `~/data/geonames`. Dérivation : `osm-topology-lab/tools/geonames-derive.py`,
puis sous-ensemble : cas adverses choisis d'avance (Springfield, San José, Genève/Geneve/Genf, 東京, Москва/Moskva, Αθήνα,
Suva, Taveuni, Longyearbyen, Ushuaia, Ceillac, Paris, Saint-Véran) + 3 198 lieux tirés au hasard (graine 20261011),
noms alternatifs limités à 40 (nom « fr » d'abord). Modifications : sélection, troncature, colonnes réordonnées.
