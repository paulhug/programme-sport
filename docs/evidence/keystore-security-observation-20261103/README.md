# Vérification préparatoire de l'observation Keystore

Base du delta : `d5508548576cb00913c93b6919eb8e530cfc8a35`.
Runtime compilé utilisé uniquement comme classpath figé : source
`9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre
`ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`.

| Contrôle | Résultat et trace |
| --- | --- |
| Compilation de la politique partagée et des tests hôte | PASS, code retour 0 ; `keystore-inspection-policy-compile.log`, sources SHA256 dans le JSON adjacent |
| Admission et mapping des niveaux | 4 tests, 0 échec, 0 ignoré ; XML et journal `keystore-inspection-policy-mandate16` |
| Compilation du nouveau cas AndroidTest et de la politique | PASS, code retour 0, aucun diagnostic ; journal vide attendu `keystore-inspection-native-compile.log`, sources SHA256 et profil dans `keystore-inspection-native-sources.json` |

La compilation Android utilise le classpath AndroidTest exporté par Gradle, les
classes `debugAndroidTest` déjà compilées et leur véritable BuildConfig. Les
gardes de source propre, SHA/arbre et profil Samsung=true/D20=false sont vérifiées
avant et après. Elle ne construit ni n'exécute de paquet, ne modifie pas la source
du runtime et ne supprime pas la garde D20. Les seules classes nouvelles sont
compilées en overlay séparé.

Les quatre tests hôte couvrent le refus de sélection globale, des opt-in manquants,
des SHA/runs non exacts, et l'impossibilité de classifier logiciel/inconnu comme
matériel. Ils ne simulent pas une preuve KeyInfo d'appareil.

Relecture indépendante physical_intake : huit alias concordants avec les factories,
admission avant KeyStore, aucune génération/export/unwrap ni fallback legacy après
une valeur inconnue API31+, absence facultative conservée comme INCONNU. Les getters
Android peuvent assurer des dossiers ; aucune absence absolue de création de
répertoire n'est revendiquée.

Le protocole d'exécution physique unique et l'interprétation limitée du reçu sont
dans `docs/operations/D20-KEYSTORE-SECURITY-OBSERVATION.md`. Aucun résultat matériel,
aucune qualification native ni aucun visa final n'est revendiqué ici.
