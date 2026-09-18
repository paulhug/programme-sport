# Recette bêta 0.30.0

Cette recette concerne l'APK Preview **0.30.0/code40** et une mise à jour de l'application d'essai existante. Sauvegarder d'abord depuis l'application. Ne pas désinstaller et ne pas effacer les données.

## Installation

1. Vérifier l'empreinte SHA-256 de l'APK avec le fichier publié dans la Release.
2. Installer l'APK par-dessus `com.programmesport.adaptive.preview`.
3. Si Android refuse la mise à jour pour signature différente, arrêter : ne pas désinstaller et signaler l'erreur.

## Parcours prioritaires

1. Dans Coach, sélectionner simultanément un objectif d'exercice (par exemple Tractions) et une qualité (par exemple Grip). Quitter puis revenir : les deux doivent rester sélectionnés.
2. Vérifier que chaque objectif conserve son état, son échéance et son motif d'arbitrage ; aucun ne doit être supprimé, mis en pause ou déclaré réussi.
3. Ouvrir un objectif ayant un historique long, charger plusieurs pages puis revenir : aucun événement ne doit être dupliqué.
4. Simuler uniquement avec des saisies réelles une reprise après interruption. Les indications doivent progresser 70 %, 80 %, 90 %, puis normal après trois expositions pertinentes ; une activité d'un autre sport ne doit pas compter.
5. Vérifier les panneaux charge anatomique et complétude. Une dose commune par côté doit conserver l'incertitude d'asymétrie.
6. Avec TalkBack ou l'accessibilité Android, parcourir les sélecteurs : l'état suivi/non suivi et les titres doivent être annoncés ; les actions principales restent accessibles à une main.
7. Dans Diagnostics, contrôler l'état réel de Health Connect. Samsung direct, Strava et le pack distant doivent rester « non configurés » s'ils ne le sont pas réellement. Le pack embarqué doit afficher une empreinte valide.

## Essais techniques ouverts

Galaxy/Android 16, Health Connect avec données personnelles, Doze/arrêt forcé, SQLCipher/Keystore matériel, gros historiques réels et Play Protect ne sont pas couverts par les tests automatisés. Cette bêta reste `release_go=false` et ne vaut ni V1 complète ni avis médical.
