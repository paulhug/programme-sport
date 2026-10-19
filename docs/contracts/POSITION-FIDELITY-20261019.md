# Fidélité de position — G46-MAP-02

Branche `grok1/position-fidelity-20261019`, issue de `grok1/mountain-route-20261019` @ `39babc1021d86324fe36d4c8f63b440ecf25ebd9`.
G46-MAP-01 n'est pas repris. #112, #118, #121 et #126 ne sont pas réécrites.
Pas de second GPS, pas de journal de positions, pas de coordonnée enregistrée.

## Ce qui est démontré, et ce qui ne l'est pas

L'écart visuel d'environ 200 m signalé sur Galaxy, avec un rayon Android proche de 4 m, **n'est pas reproduit ici**. Aucun correctif de coordonnée n'est appliqué. Le rayon n'est pas une correction.

Chaîne relue :

1. `OutdoorLocationController` publie le `Location` Android tel quel (`latitude`, `longitude`, `accuracy`, horloge monotone, fournisseur). `OutdoorProgress.acceptedFix` garde le plus récent encore frais. Il ne moyenne pas, ne décale pas, ne lit pas `getLastKnownLocation`.
2. Le marqueur est ce point, en GeoJSON `[longitude, latitude]`. Pas de moteur de localisation MapLibre.
3. Le secours Canvas et les tuiles XYZ utilisent le même Web Mercator. Le coin de tuile qui contient un point connu tombe sur le même pixel que ce point. Un inset de caméra déplace le foyer, pas le point par rapport au fond.
4. L'aller-retour Mercator d'un point public déjà archivé (Guillestre, 44,660355 / 6,651146) revient à moins de 5 cm, y compris après passage par le cadre dessiné (`screen` puis `unscreen`). L'ancienne échelle Float du dessin et l'échelle Double des gestes s'annulent au foyer. À 1080 px du foyer, l'écart au sol reste inférieur à 1 mm sur les zooms 12 à 18 et les densités 1 à 4. Ce n'est pas 200 m, et ce n'est pas un déplacement du marqueur centré.
5. Un disque de 4 m reste un disque de 4 m. Un point posé 200 m au nord est à 200 m : ce n'est pas le marqueur.
6. Au zoom 16, densité 3, latitude de Guillestre, une tuile décalée d'un demi-indice vaudrait 217 m ± 1 m au sol. Le coin nord-ouest calculé tombe sur le même pixel que le point géographique, à moins d'un millionième de pixel. Le niveau de matrice plus fin demandé pour la densité (zoom caméra 15, densité 3 → matrice 17) laisse le point dans sa tuile. Aucune translation n'est reproduite. Ce calcul ne prouve pas ce que le GPU MapLibre dessine sur Galaxy.

Le dessin Canvas utilise maintenant la même échelle Double que le pincement, pour qu'ils ne divergent pas. L'écart Float mesuré ne justifiait pas un déplacement de marqueur.

## Lectures, pas des causes

`PositionFidelity` ne reçoit que des mètres, un zoom et un booléen de suivi. Les phrases disent quel écart est grand. Elles ne disent pas si le capteur, le fond ou le repère a tort.

| Lecture | Condition chiffrée | Ce qu'elle ne dit pas |
|---|---|---|
| Marqueur différent | marqueur transmis à plus de 1 m du fix | pas une panne Galaxy |
| Projection non bouclée | aller-retour à plus de 1 m | pas un fond décalé |
| Référence hors rayon | marqueur et aller-retour sur le fix, référence plus loin que le rayon | ni le GPS, ni les tuiles, ni le repère |
| Caméra éloignée | suivi demandé et caméra à plus de 25 m | pas une mesure du fond |
| Départ proche de la référence | les deux distances se ressemblent et dépassent 100 m | le marqueur n'a pas été déplacé pour autant |
| Deux zooms | l'écart suit 2^(z1−z2), ou il reste stable, ou ni l'un ni l'autre | pixels constants ≠ cause ; distance stable ≠ cause |

Le diagnostic local affiche ces phrases. Il compare deux mesures volontaires successives (zoom et écart de référence seulement). Fermer efface tout. `toString` reste redacté.

Le secours Canvas alimente l'aller-retour du cadre dessiné (`screen` / `unscreen`). MapLibre continue d'utiliser la projection native (`toScreenLocation` / `fromScreenLocation`). L'aller-retour ne contrôle pas l'alignement GPU du symbole ni le calage du fond sur le terrain.

## Protocole minimal sur Galaxy

Diagnostics bêta activés, localisation précise, une seule session. Ne rien exporter.

1. Noter fournisseur, âge monotone, rayon, sans copier les coordonnées dans un fichier.
2. Mesurer au zoom où l'écart se voit. Lire : marqueur, aller-retour, caméra, référence saisie depuis une autre application au même endroit, départ du parcours.
3. Changer d'un zoom entier, mesurer encore. La phrase de zoom dit si l'écart au sol suit les pixels ou reste une distance.
4. Répéter sur le plan IGN et, si le secours Canvas est affiché, sur ce secours. Le fournisseur fusionné et le GPS se notent à part : ce ne sont pas deux moteurs de l'application.
5. Si le marqueur et l'aller-retour sont à moins de 1 m et la référence reste vers 200 m aux deux zooms, l'application n'a pas déplacé le point qu'elle a reçu. La suite est de comparer ce même repère sur le même fond dans l'autre application. Ce dépôt ne tranche pas.

## Réception Codex

Point d'entrée : `MapMercator` et `PositionFidelity` dans `engine-core`. Le canevas appelle `MapMercator.frame` / `screen`. Le disque d'incertitude appelle `MapMercator.accuracyRing`. Ne pas ajouter de décalage fixe pour « rattraper » 200 m. Ne pas journaliser les coordonnées. Ne pas relancer un second GPS. G46-MAP-02 physique reste ouvert.
