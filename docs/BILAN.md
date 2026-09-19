# Bilan — méga-bêta Programme Sport 0.32.0 publiée

**0.32.0 / code 42** concrétise le cycle long méga-bêta vers ~90 % du projet :
- compositeur transactionnel multi-objectifs avec brouillon unifié, ordre persistant, rattachements, exceptions individuelles explicites, pause et réactivation sans altération des enfants ;
- Assistant principal local LiteRT-LM orchestrateur, modèle Gemma 4 E4B interchangeable vérifié par SHA-256, 9 compétences canoniques partageant le journal chiffré, navigation par nom et propositions conversationnelles de programmes ;
- revue fiable des demandes multi-intentions avec conservation des inconnus et dates, déclarations sanitaires manuelles indépendantes du modèle ;
- mémoire FTS4 sans limite temporelle arbitraire, recherche par date et distance, pagination des faits anciens, métadonnées portables Android 14 et migrations Room jusqu'au schéma 18 ;
- import TCX réel avec prévisualisation, idempotence, fusion canonique champ par champ et refus transactionnel des fusions ambiguës ;
- bibliothèque documentaire hors ligne de 35 fiches sourcées, versionnées et licenciées, stockage signé et rollback sans altération du moteur ;
- présentation Simple / Avancée / Experte sans divergence du moteur d'analyse, confirmation système indépendante pour export/restauration/effacement, registre de confidentialité cloud désactivé par défaut.

Le gate complet `35424661998` et la construction signée `35424833059` ont validé le commit source `19bac9f1f989e46eb0341402223de9b30a614fe0` : 807 tests applicatifs, tests d'outillage Python, assemblage Debug, Lint Debug (0 erreur, 8 avertissements examinés), audits OSV runtime (127 coordonnées) et outillage résolu (134 coordonnées) sans avis. L'APK `Programme-Sport-0.32.0-essai2.apk` est signé avec le certificat historique Preview (SHA-256 `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), son empreinte SHA-256 est `e617d13674ff1972c5fb17a9b08fb3c4a92c8afe097a60e93f654f6417fd94ac`, l'audit statique complet a réussi et les secrets de signature sont masqués. La Release `v0.32.0-beta` est publiée avec ses assets vérifiés ; les preuves sont consignées dans `docs/evidence/beta-0.32.json`.

Limites maintenues et essais ouverts : les essais physiques Galaxy, Health Connect réel sur appareil, Doze, Keystore matériel et Play Protect restent ouverts (`release_go=false`). Samsung direct requiert un accès partenaire SDK ; Strava OAuth et cloud IA payant restent non activés.

---

## Archive — bêta Programme Sport 0.31.0 publiée

**0.31.0 / code 41** regroupe plus de dix lots depuis la bêta 0.30 : programmes d’objectifs, valeurs communes héritables, exceptions et modification groupée ; Assistant hors ligne multi-intentions avec confirmation ; activités prévues sans crédit ; données brutes, activité canonique, provenance par champ, déduplication et arbitrage des conflits sans moyenne. L’identité Preview et le certificat historique restent inchangés, sans migration destructive ni nouvelle dépendance structurante.

Le gate GitHub Actions complet et la construction signée ont réussi sur le commit `eac0c6a66e3a52cb638b9255065208be51e7eefd`. La Release `v0.31.0-beta` contient l’APK signé et son empreinte SHA-256 ; les preuves sont consignées dans `HANDOFF.md` et `docs/evidence/beta-0.31.json`. Aucun essai physique n’est inventé. Les essais Galaxy, Health Connect réel, Doze, SQLCipher/Keystore matériel et Play Protect restent ouverts.

---

## Archive — checkpoint interne Programme Sport 0.29.1

**0.29.1 / code 39**, maintenance interne validée après la bêta 0.29.0/code38. Ce lot n’est pas une nouvelle bêta à installer. La bêta 0.29 et son APK original restent reconnus et conservés. Aucun essai téléphone demandé pour ce seul lot.

## Changements

Remédiation coordonnée de l’outillage : Kotlin JVM/Serialization/Compose 2.4.20, Commons Lang 3.20.0, HttpClient 4.5.14, Bouncy Castle 1.85, jose4j 0.9.7 et JDOM 2.0.6.1. KSP 2.3.12, AGP 9.4.0 et Gradle 9.6.0 conservés. Inventaire résolu, contrôle OSV d’outillage lié au build, six tests adversariaux supplémentaires et maintenance explicite des verrous. Libellé de tri corrigé en « Actifs d’abord, puis priorité ».

Les dix lots fonctionnels 0.29 sont acquis et inchangés. Moteur sportif 0.29.0, Room 16 et pack 1.6.0 conservés. Aucun changement de données, de migration ou de format de sauvegarde. Les décisions validées restent celles de la passation originale.

## Vérification effective

Validation finale exécutée le 18 septembre 2026 en 451.52 s, avec vérification stricte, `--no-build-cache --rerun-tasks`, sans filtre ni réécriture : **696 tests** réussis (312 moteur, 69 connecteurs, 315 Android), zéro échec, erreur ou test ignoré. Assemblage Preview et Lint réussis ; zéro erreur Lint et les trois avertissements historiques (EmptySuperCall, UseKtx × 2). Les vingt tests Python et les 22 contrôles APK ont réussi lors du conditionnement final.

Audits OSV actualisés : **124 coordonnées runtime et 134 coordonnées d’outillage**, aucun avis retourné à la date du contrôle. Ce résultat n’est pas une garantie d’absence de vulnérabilité inconnue. Inventaire lié par SHA-256 au build final. Les 844 entrées d’empreintes préexistantes sont inchangées ; les 105 nouveaux artefacts ont été comparés aux octets du cache et aux empreintes publiées par les dépôts éditeurs. Aucune exception globale de confiance.

Les huit bibliothèques natives sont identiques octet pour octet à la 0.29.0 ; leurs segments ELF et l’alignement ZIP 16 Ko du nouvel APK ont été contrôlés. Aucun essai natif sur appareil n’a été rejoué. Identité essai 2 et certificat attendu conservés ; le conditionnement a vérifié la signature, le manifeste et le binaire exact.

- Sources compilées SHA-256 : `5ce9798ad7431e122bdb6b812ffe44e93fa6564dda1ced52909822379bbc2b93`.
- APK interne SHA-256 : `b63540f42dab7bbbd2cc9ff5d5d32f0a6f29820e9aaa34ca95fcd97df9cceef5`.
- APK interne : 39816778 octets, 0.29.1 / code 39.

Preuves : `docs/evidence/current-build/`, `tooling-advisories/`, `dependency-advisories/`, `reprise-2026-09-18/` et `verification.json`. Les tentatives préparatoires sont distinctes du gate final. Les preuves finales 0.29.0 de référence sont archivées dans `reprise-2026-09-18/reference-0.29/`.

## Limites et reprise

La compatibilité complète publiée de Kotlin 2.4.20 s’arrête à AGP 9.3.1 ; AGP 9.4.0 est conservé avec les preuves du projet, sans élargir cette garantie éditeur. Le signalement historique Bouncy Castle 1.80.2 est nuancé par le rétroportage documenté en amont ; les archives ne sont pas effacées. Détails et sources dans `OUTILLAGE-REPRISE-2026-09-18.md`.

Tests Android locaux Robolectric/base en mémoire, routes longues partiellement rejouées et fournisseurs simulés dans les tests : aucun nouveau succès Galaxy, Health Connect réel, Doze, arrêt forcé, SQLCipher/Keystore natif ni Play Protect revendiqué. Samsung direct, Strava et KnowledgePack distant signé restent ouverts. Parseur d’objectifs limité à sa grammaire ; budget de séance estimé hors transitions ; historiques affichés bornés et mémoire encore à approfondir.

Prochain lot : couverture normative et périodisation, puis fatigue anatomique/asymétries, intégrations accessibles/pack signé, accessibilité et gros historiques. Aucune semaine fixe, dette de séance ou performance inventée à introduire. **V1 complète non déclarée ; release_go=false.** Les prochaines bêtas utilisateur restent cumulatives et substantielles.

Bilan et passation 0.29.0 complets conservés dans `docs/releases/`. La clé privée est conservée séparément et exclue du checkpoint.
