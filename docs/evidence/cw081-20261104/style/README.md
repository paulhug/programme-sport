# CW081 — chemins urbains et collision des labels

Lot isolé APRÈS CW080 ; ne bloque pas son GO. Le visa de Claude sur les32captures source360 reste acquis avec corrections. Attribution est un lot Health distinct.

Les footway génériques du vrai schéma OMT (class=path/subclass=footway) sortent de la couche orange paths : ligne continue0.8px au zoom15, couleur désaturée p.rail déjà dans la palette. Path/track conservent exactement1.6px et tirets4/2 orange ; cycleways et couleursD48 des tracés restent inchangés. Le lecteur régional OMT hérite de cette séparation. Les archives anciennes sans catégorie footway ne sont pas requalifiées.

Limite de données explicite : le schéma OMT et le profil Planetiler officiels ne fournissent pas footway=sidewalk/crossing. Les trois sources ont été relues aux commits épinglés dans source-provenance.json. Aucun filtre absent/inopérant ni suppression précise fictive n'est ajouté. Le proxy n'a pas permis une lecture PBF live OFM ; aucune preuve binaire de champs fournisseur n'est revendiquée. Ce point est transmis à Claude par root.

Trois réservations SDK SymbolLayer utilisent uniquement les sources route, trace mesurée et position qui existent déjà. Pas de nouveaux points, géométrie, valeur ni marqueur. Une image entièrement transparente16×16px, density160 (pixelRatioSDK1), fournit une collision box ; sa peinture conserve l'opacité normale. La position réserve28px pour son halo11px+3px de séparation. Le long des tracés, les icônes16px sont espacées de12px par le SDK. Les layers sont ajoutés après les labels, donc prioritaires dans placement.cpp (ordre inverse). IconAllowOverlap=true garantit la priorité de cette réservation ; IgnorePlacement=false la rend bloquante pour les labels. CrossSourceCollisions est déjà vrai par défaut dans le SDK13.6.1 réellement inspecté.

L'image est préparée surDefault, copiée au style surMain.immediate avec les gardes identité/lifetime, et recyclée par le helper existant. Cette nouvelle tâche ne modifie aucun callback de caméra/readiness CW080. Les cercles de position et les tracés gardent couleurs, largeur et sources. L'image transparente ne les masque pas.

Preuves hôte :8JUnitCORE PASS (3nouveaux,2CW076,3VectorBasemap),2documents validés sans erreur par style-spec26.5.1, filtres réellement évalués avec features class/subclass dans les deux modes. Le SDK13.6.1 inspecté par javap confirme crossSourceCollisions=true et conversiondensity/160. Extraits exacts de placement.cpp et render_symbol_layer.cpp au commit c7506d6 sont joints. Ces preuves ne sont pas des pixels natifs.

Restent à root : compilationapp/native et les2témoins app ajoutés (source/ordre réel routeMapStyle ; étendue/densité/pixels transparents). Puis8captures Lyon/Chamonixz15/17 selon Delivery ; c'est là que collisions réelles, courbes/bords et mouvement se vérifieront. Aucun gain caméra ni admission de rendu à partir de seules sémantiques n'est revendiqué. Le texte baked-in des fonds raster n'entre pas dans les collisions SDK.

Patch combined.patch, manifeste SUMMARY.json, sourcesavant/après et commandes/logs sont conservés ici. Aucun Gradle, ADB, clé, appel fournisseur payant ou changement central par cet agent.
