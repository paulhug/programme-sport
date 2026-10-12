> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/samsung-health/DIRECTIVE-RUN51.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `8e13fafcc711d7c28dca9536886b91dbe6af96a8`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/samsung-health/DIRECTIVE-RUN51.md), pas depuis ce dossier d’archive.

---

# Mandat après retour physique Run50 — 4 octobre 2026

Source : instruction explicite du propriétaire après essai Galaxy de l’APK Run50. Ce nouveau
mandat prime sur les gels historiques du cycle Run49/50. Branche Samsung actuelle ; autonomie,
signature Preview historique, sauvegardes GitHub, un seul APK substantiel après gate cohérent.

## P0 — consultation d’archives pluriannuelles

Import Samsung 01/01/2026–04/10/2026 : gros volume apparemment lu, crash possible à la
consultation. Reproduire et diagnostiquer mémoire, limites de vues, pages/décodage, épisodes,
SQLCipher, calculs dérivés, composition ou autre. Ne pas réduire arbitrairement l’import.
Conserver plusieurs années. Vues indexées, pagination/fenêtres, chargement progressif et
détails à la demande. Une limite donne un état explicite et navigable, jamais un crash.

## P0 — date de réalisation distincte de la réception

Beaucoup d’activités, particulièrement vélo, apparaissent début octobre sans cohérence avec
l’activité réelle. Distinguer startTime/endTime source, importedAt, modifiedAt, sessions
imbriquées et reconstruction. Contre-test : activité de mars importée le 4 octobre → mars ;
octobre seulement dans l’audit d’import. Plusieurs familles Samsung et HC, comparaison brut
et épisode. Aucune correction de date devinée.

## Références physiques Run50

Fonctionnent : toucher une courbe pour inspecter un point précis ; pause exercice/séance et
reprise ultérieure. Consigner et préserver ces deux acquis sans validation globale inventée.

## Assistant → santé

Gel levé uniquement pour ce chantier. Accès local, contrôlé et pertinent ; jamais accès direct
à la base brute. Agrégations/conversions/dates/distances/calculs déterministes ; le modèle
demande/récupère les éléments utiles puis explique. Exemples obligatoires : kilomètres courus
en septembre ; dernières sorties vélo ; évolution FC au repos ; comparaison des deux derniers
5 km ; raisons possibles d’une séance plus difficile. Provenance, incertitudes et « Voir pourquoi ».
L’absence de données ne devient pas absence de capacité. Aucun export santé implicite.

## Objets enregistrés et navigation

Après ProgramCreate confirmé : « Programme enregistré » + « Voir le programme ». Accès immédiat
au hub Programmes. Vérifier séances ponctuelles et chaque autre plan : tout objet enregistré
reste retrouvable. Consolider vraiment les destinations, réduire doublons et ajouter liens
contextuels, sans grande refonte graphique. Responsabilités : Aujourd’hui / Entraînement /
Progrès / Santé / Outdoor / Assistant / Paramètres-Données, sans imposer sept onglets.

## Parcours généraux

Réutiliser le connecteur IGN et ses intermédiaires : A→B, A→B→C→D, A→B→C→A, aller-retour,
aller/retour différents, waypoint obligatoire, arrivée distincte. Ordre explicite modifiable
par drag/reorder, suppression et insertion. Recette : Ceillac → Lac Sainte-Anne → Lac Miroir →
Ceillac, puis Ceillac → Lac Sainte-Anne. Généraliser modèle/validation/UI, pas réinventer le moteur.

## Recherche, qualité et enrichissement Outdoor

Communes, hameaux, lieux-dits, sommets, cols, lacs, cascades, refuges, panoramas, sites naturels/
touristiques, eau/abris et transport/parking pertinents. Étudier Géoplateforme/BD TOPO et OSM,
références fonctionnelles outdoor et licences ; pas de scraping ni dépendance propriétaire
sans droit. Désambiguïser les homonymes (Lac Sainte-Anne — Ceillac, Hautes-Alpes, France).
Autocomplétion et recherche autour d’une zone/départ.

Détecter/pénaliser/rejeter branches mortes, retracements immédiats et doubles passages sans
justification ; aller-retour valable si demandé ou waypoint imposé au bout. Respecter les
connexions/topologie/accès : rivière, falaise, cascade, clôture, cimetière, portail ou impasse
ne sont pas traversables parce que des lignes se touchent. Exploiter ponts/gués/barrières/accès/
surfaces quand exposés ; profil altitude/pente/terrain enrichi sans garantie de sécurité.

## Vraie zone hors ligne

Paquet lié à une sortie : trace + marge configurable. Distinguer carte, relief/courbes, POI,
altitude, trace et routage. Taille avant téléchargement, couverture réelle, zoom et niveau
de détail conservés. Sources/formats légalement téléchargeables, pas détournement de tuiles
interactives. Recette : téléchargement → fermeture → mode avion → réouverture → consultation
détaillée du parcours et de ses alentours.

## Vérification et livraison

Inspecter le code, réutiliser l’existant, corriger causes et occurrences similaires. Tests
fonctionnels, volumétriques, sécurité, restauration/navigation et non-régression. Mettre à jour
HANDOFF/KNOWN_ISSUES avant livraison. Aucun APK intermédiaire ; un seul lot signé substantiel
après gate cohérent, avec preuves réellement constatées et limites physiques explicites.
