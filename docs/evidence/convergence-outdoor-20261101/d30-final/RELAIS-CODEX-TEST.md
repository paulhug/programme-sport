# Candidate D-30 — relais physique indépendant

Source : préparation #273 `9347ae4693012b95229fa45e252dde2f0f6aea1d`, correctif Claude `819e3c68c307d5b15c685667e8f6b51028f50594`, planning #268 conservé depuis `0aa8e440ee56525bed96033fd14669eccbba35b9`. C2.1 exclu ; corpus et première mesure C2 inchangés.

Le commentaire de relais sur #263 donne le SHA Debug figé et son empreinte. Sur le clone Windows D-20, checkout de ce SHA et état propre ; `./gradlew.bat :app-ui:assembleDebug --dependency-verification=strict --no-daemon --max-workers=2`. Installer ce Debug uniquement sur un profil/une installation de test vide avec le banc existant (paquet `com.programmesport.adaptive.debug`), sans journal personnel. Aucun Preview/Release, clé, désinstallation du profil habituel ou modèle de contournement.

Commencer par la disponibilité réelle AICore sur le S25+ (Paramètres → Assistant → Vérifier la disponibilité). Aucune disponibilité/génération Nano n'est déduite du nom du téléphone. Vérifier ensuite la disparition immédiate du récit Santé à la révocation, y compris pendant une réponse, le fil R-01, l'arrêt et le mode hors ligne sans modèle avec les fiches terrain. Réutiliser les 18 lignes de `docs/CAMPAGNE-IA-S25.md` sans transposer les résultats de GLM_API34 ou du serveur.

Cloud : contrôle Kotlin/Debug et Robolectric seulement. Réseau réel, AICore, GPU/MapLibre, thermiques, Keystore matériel et comportements sur S25+/Galaxy restent à mesurer. LiteRT reste 0.16.0 ; #270/#272 non reçues. Les changements planning–journal du lot B sont livrés séparément de ce SHA figé.
