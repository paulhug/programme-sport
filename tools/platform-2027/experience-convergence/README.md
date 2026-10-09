# Convergence Experience 2027 n°1

`./tools/platform-2027/experience-convergence/check.sh` compile le vrai Android et exécute uniquement les suites de cette convergence. SDK/JDK/Gradle du projet, AAR Samsung officiel fourni par le propriétaire, vérification Gradle et locks inchangés. Java 21 ou ultérieur pour Robolectric API 36 (`SPORT_TEST_JAVA_HOME`), JDK 17 disponible pour les modules JVM. Les classes Robolectric de cette preuve sont exécutées dans des JVM séparées pour borner leur état Skia ; la configuration CI générale reste inchangée. Aucun APK ni gate historique.

Les tests utilisent des données synthétiques. Robolectric dessine via Skia et utilise SQLite de test ; il ne valide ni Galaxy, ni TalkBack parlé, ni SQLCipher/Keystore Android natifs, ni mort OS.

Les lignes `CONVERGENCE_ROBOLECTRIC` mesurent des attentes jusqu'à l'apparition des faits/semantics dans l'hôte intégré. Elles incluent synchronisation Compose, calcul, dessin et banc JVM ; elles ne sont ni des frames GPU mesurées ni une promesse de latence téléphone. Ne les mélanger à aucun ancien benchmark isolé. Le rapport Work indique les commandes effectivement exécutées et leurs résultats.
