# Restauration du banc Android — 17 septembre 2026

Le diagnostic précédent « impossible depuis ce banc » était trop général : une connexion à Gradle expirait avec dix secondes de délai. Une nouvelle récupération directe a réussi. La distribution Gradle complète, les JDK 17 et 21, la plateforme Android 37.0 révision 2 et Build Tools 36.0.0 ont été téléchargés auprès des éditeurs et leurs empreintes vérifiées.

Le script ancien de reprise utilisait aussi une URL incorrecte pour le checksum Corretto (`.tar.gz.sha256`). L’URL officielle utilise `downloads/latest_sha256/`, selon la [documentation Amazon Corretto 21](https://docs.aws.amazon.com/corretto/latest/corretto-21-ug/downloads-list.html). Le nouveau restaurateur épingle directement les versions et les sommes obtenues ; il ne dépend pas du contenu futur de `latest`.

## Refaire la restauration

Sur Linux x64 avec Python 3.12 et curl :

```bash
python tools/restore_android_toolchain.py --archives /chemin/archives-outils --destination /chemin/nouveau-banc
```

Ajouter `--offline` si les six archives et `android-repository-v3.xml` sont déjà présents. Platform Tools 37.0.1 est également inclus. Les archives sont contrôlées avant extraction ; une empreinte incorrecte bloque le script et ne remplace pas un outil existant. Le dossier de destination doit être nouveau. Le script ne récupère et ne génère aucune clé de signature, et n’accepte pas de nouvelles conditions de licence à votre place.

Configurer ensuite :

- `JAVA_HOME=/chemin/nouveau-banc/java17`
- `SPORT_TEST_JAVA_HOME=/chemin/nouveau-banc/java21`
- `ANDROID_HOME=/chemin/nouveau-banc/android-sdk`
- `SPORT_GRADLE_BIN=/chemin/nouveau-banc/gradle-9.6.0/bin/gradle`
- `SPORT_PREVIEW_KEYSTORE` : clé essai 2 déjà conservée séparément, jamais une nouvelle clé.

Puis lancer les cinq tâches indiquées dans `handoff-support/OUTILS-REPRISE.md`. Le wrapper conserve son checksum et dispose maintenant d’un délai de connexion de 60 secondes et de deux reprises. Aucun contrôle d’intégrité des dépendances n’a été désactivé.

Les caches Gradle antérieurs peuvent être recopiés dans le `gradle-home` d’un nouveau `SPORT_BUILD_DIR` privé pour éviter leur retéléchargement ; ce n’est pas un remplacement des tests. Les tests Android locaux utilisent Java 21 et les SDK Robolectric 34/36 configurés dans les tests. Le banc natif 0.21 est une preuve séparée, inchangée tant que les sources et dépendances de chiffrement ne changent pas.
