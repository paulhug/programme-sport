# Complément immuable au checkpoint 0.28.0 / code 37

Le checkpoint initial reste intact. La reconstruction indépendante depuis ses sources exactes a réussi : empreinte compilée `11e941bfce101e1c02c024170cc4ebb5aee70e5caa0f3ce8d3d8fb05f264424c`, assemblage strict sans cache de tâches, 851,05 s. Tous les octets en dehors du bloc de signature correspondent à l’APK original, y compris la compression, l’ordre des entrées, les ressources, les DEX et les bibliothèques natives.

Une nouvelle signature produit un bloc différent. Pour revenir exactement au binaire original, la procédure fournie vérifie les octets reconstruits avant/après le bloc, puis réutilise le bloc de signature public original conservé ici. Elle ne signe aucun nouveau contenu et ne contient aucune clé privée. Toute différence de code, ressource, compression ou métadonnée extérieure au bloc provoque un refus avant écriture. Un fichier de destination existant est également refusé.

1. Extraire les sources du checkpoint figé, puis suivre `tools/restore_android_toolchain.py` et le guide de restauration du checkpoint. Utiliser JDK17, JDK21 pour les tests, Gradle9.6.0 et SDK/build-tools36.0.0 épinglés. La clé d’essai est conservée séparément.
2. Exécuter `python3 tools/build_isolated.py :app-ui:assemblePreview --no-build-cache` avec les variables JAVA_HOME, SPORT_TEST_JAVA_HOME, ANDROID_HOME, SPORT_BUILD_DIR, SPORT_GRADLE_BIN et SPORT_PREVIEW_KEYSTORE pointant vers l’environnement restauré. Ne modifier aucun fichier source.
3. Dans le présent dossier, exécuter `python3 restore_original_signature.py /chemin/app-ui-preview.apk /nouveau/Programme-Sport-0.28.0-identique.apk`.
4. Vérifier avec `apksigner verify --verbose --print-certs` et SHA-256.

Résultat réellement obtenu : `eda90023ab54d17b4006596b689e192ef373da89e399215ef20bf472d3b183cc`, identique à l’original, signature Android valide. Les refus de contenu modifié et d’écrasement ont été testés. Les journaux et le manifeste sont joints.

L’APK original reste la copie de référence la plus directe. La procédure de reconstruction dépend de la disponibilité des outils et dépendances épinglés ; elle refuse plutôt que produire un fichier prétendument identique si l’environnement diverge. Aucun test physique ni retour Android vers une base provenant d’une version ultérieure n’est certifié par cette reconstruction.
