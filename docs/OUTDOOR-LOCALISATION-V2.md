# Outdoor — contrat de localisation à préserver

Ce contrat porte sur garanties/capacité, pas sur le renderer ou une architecture UI. [BOUNDARIES I11/I12/I13 et C07/C08](BOUNDARIES-2027.md). **SUPERSEDED : anciens états de gate/recette, retrait de FINE/COARSE avant l’opt-in V2, interdiction permanente de changer provider/bridge/écran.** [Texte et preuves CP7/V2 complets](archive/pre-experience-2027/docs/OUTDOOR-LOCALISATION-V2.md).

## Périmètre actif

- Position et progression volontairement activées ; permission runtime fine/approximative, précision de permission distincte de précision du fix. L’approximation reste utilisable sans progression faussement sûre.
- Acquisition Outdoor au premier plan ; pause/sortie/arrêt/révocation suppriment callbacks et affichage. Pas de localisation background, télémétrie ou trace live enregistrée dans le scope livré.
- Horloge monotone, ancienneté/précision/cohérence contrôlées. Précision inconnue ou position ambiguë : expliciter, ne pas substituer une précision rassurante.
- Arcs/segments sources, gaps non prouvés, aucune distance restante/étape annoncée au travers d’un raccord inventé. Petit écart/croisement ne prouve pas connexion.
- Caméra ayant montré GPS reste privée après arrêt ; fonds distants et Topo25 demandent accord spécifique. Aucun fix implicite vers routage, géocodage, relief distant ou Assistant.
- Données privées et consentements selon cycle de vie annoncé, stockage chiffré si extension explicitement consentie. Une nouvelle politique de persistance/fond/réseau exige revue de menace et consentement distinct.

## Formes réécrivables et défauts actuels

Android LocationManager, MapLibre/GeoJSON, overlay, shell, contrôles et types internes peuvent être remplacés si ces garanties restent démontrées. La classe `OutdoorProgress`, les tolérances de laboratoire et l’absence d’état ne sont pas des invariants ; aucune nouvelle preuve de connexion n’est créée par un seuil plus permissif.

[Recette P46](../KNOWN_ISSUES.md) : pinch à restaurer, scroll trop sensible, étapes à éditer/supprimer/réordonner. Les tests Robolectric/Canvas ne prouvent pas le GPU MapLibre. La nouvelle navigation/index/confiance terrain Claude est rapportée, non intégrée ici. La géométrie correcte ne prouve pas la praticabilité réelle.

Tests à conserver : `OutdoorLocationControllerTest`, `OutdoorLocationUiTest`, `OutdoorMapLocationTest`, `OutdoorProgressTest`, transport/consentement/lifecycle, routes segmentées et fixtures adverses. Locators/labels/méthodes changent avec l’expérience. Run57 existant reste la preuve CI de la 0.46 ; ce document ne justifie aucun rerun.
