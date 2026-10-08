# Carte Outdoor — choix actuel et frontières

MapLibre Native Android 13.6.1 est déjà évalué et livré dans le produit Run57. **SUPERSEDED : évaluation à recommencer automatiquement, renderer/bridge/écran Signature comme cible définitive, retrait GPS fine/approximative devenu inexact depuis l’opt-in V2, « tests encore à exécuter » comme état après Run57.** [Évaluation et détail intégraux](../archive/pre-experience-2027/docs/design-v2/OUTDOOR-MAPLIBRE.md).

À maintenir : transport HTTPS borné et consenti/annulable, sources/licences/attributions, pas style/font/telemetry distant implicite ni données de trace/GPS envoyées, cache/paquets privés chiffrés, vrais fonds offline, gaps des segments et trous de polygones. OSMF n’est pas un service de téléchargement massif offline. [Contrat localisation actuel](../OUTDOOR-LOCALISATION-V2.md), [frontières](../BOUNDARIES-2027.md).

À améliorer/réécrire : gestes natifs contre scroll parent, renderer/pan/zoom/inertie, couches/étiquettes/hiérarchie POI, caméra/profil lié, édition des étapes, densité/élévation. Rotation/tilt désactivés sont des choix actuels, pas des garanties utilisateur. Les quatre ABI et backend de cette APK sont des faits de packaging, pas obligations éternelles ; compatibilité/installation et sécurité doivent rester prouvées.

Robolectric utilise le secours Canvas : `MapGestureTest` n’établit pas le pinch natif. **Retour physique 0.46 : pinch à restaurer et scroll trop sensible.** Ne pas invoquer le gate vert pour les nier. Aucune compilation ni comparaison GPU nouvelle dans le lot documentaire.
