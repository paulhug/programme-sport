# Revue indépendante des DEX intermédiaires réels

Les quatre méthodes publiques `()V`, leurs annotations runtime `@Test`, les deux `@Before` C18/CW076 et les contrôles inline C14/KeyInfo ont été relus dans les corps dexdump réels. Les appels D20, contrôles opt-in/run et appels d’émission de reçus listés dans le JSON sont présents dans les méthodes indiquées. Aucun écart constaté sur ce périmètre.

Les 353 entrées DEX ont été relues et leurs tailles/SHA-256 comparés au reçu matériel ; les sept désassemblages ont également été rehashés. Aucun fichier central modifié, aucun Gradle, aucune exécution Android. Les numéros de ligne cités sont ceux des désassemblages originaux, décodés avec remplacement pour les métadonnées Kotlin en UTF-8 modifié ; les hashes portent sur les octets originaux.

Cette revue confirme une présence compilée et des sites d’appel, pas une admission APK, une signature, une authentification du SHA source, une dominance globale des gardes, une exécution sur appareil, une qualification de performance ou un visa de style Claude. Les alternatives de reçus ne sont pas comptées comme des exécutions. Le corps transitif du helper D20 ne figure pas parmi ces sept désassemblages.

Détails et empreintes : `independent-manual-review.json`.
