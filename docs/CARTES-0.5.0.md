# Cartographie et corrections 0.5.0

## Couches réellement accessibles

Vérification du catalogue WMTS et de tuiles réelles le 15 septembre 2026. Aucun emplacement personnel n’a été transmis ; le viewport de contrôle est une zone publique du massif du Mont-Blanc (45,96° N, 6,88° E). Les réponses sont dans `evidence/ign-layers-050`.

| Option | Source / identifiant officiel | Résolution disponible |
| --- | --- | --- |
| Pentes ≥ 30° | IGN, `GEOGRAPHICALGRIDSYSTEMS.SLOPES.MOUNTAIN` | `PM_0_17`, PNG, style `normal` |
| Randonnée hivernale | IGN/Petzl, `TRACES.RANDO.HIVERNALE` | `PM_6_16`, PNG, style `normal` |
| Topo 25 | Visualiseur officiel, `GEOGRAPHICALGRIDSYSTEMS.MAPS.SCAN25TOUR` | Ouverture externe au centre/zoom courants |

Les pentes sont des classes de terrain en **degrés** (30–35°, 35–40°, 40–45°, au-delà de 45°), pas des pourcentages calculés sur le parcours. Les traces hivernales concernent certaines zones alpines : l’emprise publiée est 5,44835–7,20036° E et 44,1893–46,4052° N. L’absence de trace ailleurs n’est pas une panne. Ni la couche de pente ni une trace ne remplace les informations actuelles sur les conditions ou les accès.

À fort zoom, la dernière tuile disponible est agrandie ; la couche ne disparaît plus simplement parce que le fond de carte accepte un zoom plus élevé. Sous le premier niveau disponible, un message demande de zoomer. Seules les tuiles du viewport sont chargées et mises en cache ; il n’y a pas de téléchargement régional automatique.

### Accès Topo 25

Les métadonnées officielles SCAN 25 distinguent la consultation personnelle sur le visualiseur IGN de l’accès aux flux soumis à autorisation. La couche n’est pas dans le catalogue WMTS public sans clé. Cette version propose donc **Topo 25 · ouvrir chez IGN**, via le navigateur choisi sur Android. Le centre et le zoom courants servent au lien ; le journal sportif et les tracés privés ne sont pas transmis par ce bouton.

Le retour Android permet de retrouver l’application. Il n’y a ni réutilisation de clé d’un site tiers, ni changement du fond Plan IGN présenté comme s’il s’agissait d’une Topo 25. L’affichage direct de ce flux dans l’application reste à intégrer lorsqu’un accès adapté sera disponible.

Sources officielles consultées :

- [Catalogue WMTS Géoplateforme](https://data.geopf.fr/wmts?SERVICE=WMTS&REQUEST=GetCapabilities).
- [Documentation WMTS IGN](https://cartes.gouv.fr/aide/fr/guides-utilisateur/utiliser-les-services-de-la-geoplateforme/diffusion/wmts/).
- [Catalogue SCAN 25](https://cartes.gouv.fr/rechercher-une-donnee/dataset/IGNF_SCAN-25) et [métadonnées du produit](https://data.geopf.fr/csw?SERVICE=CSW&VERSION=2.0.2&REQUEST=GetRecordById&elementSetName=full&OUTPUTSCHEMA=http://www.isotc211.org/2005/gmd&ID=IGNF_SCAN-25).
- [Traces de randonnée hivernale](https://cartes.gouv.fr/rechercher-une-donnee/dataset/PETZL_TRACES-RANDO-HIVERNALE).

## Pourquoi des boucles disparaissaient

Trois causes locales ont été corrigées : la liste était vidée avant chaque relance ; la recherche suivante utilisait d’autres orientations ; un filtre de recouvrement pouvait assimiler deux parcours distincts partageant un long tronçon. Enfin, le canvas n’affichait que le parcours sélectionné.

Le contrôleur fusionne maintenant les résultats quand les critères sont identiques, indépendamment de la graine d’orientation. La sélection et les noms des parcours connus restent stables. Une géométrie identique, y compris en sens inverse, est regroupée ; une branche distincte est conservée même si le reste du parcours est commun. La comparaison géométrique arrondit les coordonnées à cinq décimales ; ce filtre conservateur peut conserver deux variantes dont l’échantillonnage diffère, plutôt que supprimer un trajet différent par simple recouvrement.

La collection est effacée lorsque l’utilisateur change les critères, choisit un autre départ, ouvre une trace enregistrée/importée ou appuie sur « Effacer les propositions ». Le calcul en cours appartient au modèle de l’écran ; pour garder une proposition après fermeture du processus, il faut l’enregistrer dans le journal des parcours ou exporter son GPX.

Chaque recherche tente cinq orientations. Des réponses identiques, un rejet d’accès, un arrêt local ou une limite du service peuvent produire moins de cinq parcours. Le détail de chaque tentative indique ce qui s’est passé ; « Chercher d’autres boucles » explore d’autres orientations en ajoutant ses résultats. Les anciens résultats restent disponibles même si la nouvelle recherche échoue entièrement.

Les réparations 0.4.3 sur les délais, l’annulation et les interruptions BRouter restent en place. Les parcours sont préparés, sans créer de sortie effectuée ni crédit sportif. La demande vélo reste plafonnée à 200 km ; la distance du trajet calculé peut différer et cet écart reste affiché.

## Matériel

Le matériel est déplacé vers **Exercices → Matériel**. Le formulaire réutilise les mêmes identifiants et révisions du journal ; les charges, confirmations et unités ne sont pas réinitialisées. Recherche sans accents et filtre « Confirmé uniquement ». Le créateur de séance indique ce nouvel emplacement.
