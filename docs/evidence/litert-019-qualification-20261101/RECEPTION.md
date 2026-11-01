# LiteRT-LM 0.19 — proposition expérimentale prête pour qualification native

Base exclusive : `70a7831009e943c038fb0149649cd51fbb83cd52` (#263), checkout initial propre. Branche : `codex/litert-019-qualification-20261101`. Le commit de dépendances **`09019a83aa52dc89606a269f2e51eee5a0258a0d`** est celui réellement compilé et testé ; les commits suivants ne portent que les preuves et le relais. Le HEAD final est communiqué dans la PR expérimentale. **Aucune réception dans #263 ni dans main.**

## Dépendances admises

| Composant application | Ancien → nouveau | Nécessité |
| --- | --- | --- |
| LiteRT-LM Android | 0.16.0 → 0.19.0 | Décision Claude, IA-ASSISTANT-ETAT-ET-PLAN §8. |
| Gson | 2.13.2 → 2.14.0 | Dépendance directe du POM LiteRT ; déclaration Samsung conditionnelle alignée, sans changement de lecteur. |
| Kotlin Reflect | 2.2.21 → 2.4.0 | Dépendance directe du POM LiteRT. Le compilateur Kotlin reste 2.4.20. |
| Coroutines Android / Core / BOM / Guava / Test | 1.10.2 → 1.11.0 | Android est demandé par LiteRT ; le BOM aligne sa famille dans les classpaths concernés de l’application. |
| Error Prone annotations, compilation | 2.41.0 → 2.48.0 | Dépendance de Gson 2.14. La version 2.50.0 déjà retenue dans le runtime reste inchangée. |

Seuls `app-ui/build.gradle.kts`, `app-ui/gradle.lockfile` et `gradle/verification-metadata.xml` changent hors documentation de preuve. Aucun lock d’un autre module, plugin, dépôt Maven, permission, schéma, signature ou format de reçu de modèle n’est modifié. Gradle reste 9.6.0, AGP 9.4.0, Kotlin 2.4.20 et la bibliothèque standard 2.4.20.

[artifacts.json](artifacts.json) conserve **29 artefacts vérifiés**, URL, taille, SHA-256 et méthode de contrôle ; 13 nouveaux composants sont admis dans les métadonnées strictes. L’AAR Google (21 197 249 octets) a le SHA-256 `e5c7a86048225efba8ab6d35fcd91f5870c86c65ca2538c07c3c1f63d02efa2b` et son POM `9f4e78a67f31a7f94c9527b623f21a7810fac286270e09b2fb78acfab35a5b06` : concordance exacte avec l’étude de la candidate. Les digests SHA-256/SHA-512 publiés sont comparés aux octets téléchargés. Pour les publications Central sans ces digests, le SHA-1 publié est contrôlé, puis les octets sont comparés entre `repo.maven.apache.org` et `repo1.maven.org` avant admission de leur SHA-256 local. Ce dernier n’est pas présenté comme un SHA-256 signé/publié par l’éditeur ; aucune signature PGP n’est revendiquée.

## Compatibilité et résultats exécutés

**Aucune adaptation d’API nécessaire à la compilation.** `LiteRtChat`, `NativeInferenceEngine`, le runtime isolé, le protocole IPC et le propriétaire de ressources sont identiques à la base ; [empreintes](scope.json). Les appels existants Engine/EngineConfig, ConversationConfig, préremplissage/historique, MessageCallback, cancelProcess, statistiques, fermeture et ExperimentalFlags compilent avec 0.19. Cela n’établit pas leur fonctionnement JNI avec Gemma.

| Vérification réelle | Résultat |
| --- | --- |
| Résolution des graphes verrouillés de l’application, vérification stricte | Succès ; seconde passe sans `--update-locks` ni `--write-locks` : **BUILD SUCCESSFUL, 5 s**. [Trace](resolve-final-strict.txt). |
| `:app-ui:compileDebugKotlin` | Succès, aucune adaptation du moteur. |
| `:app-ui:assembleDebug` | Succès ; APK Debug interne uniquement, non publié. |
| `:app-ui:testDebugUnitTest`, 7 classes locales ciblées | **43 réussis, 0 échec, 0 erreur, 0 sauté**. [XML](tests/) et [comptes par classe](tests.json). |
| Construction et tests ci-dessus, un seul build | **BUILD SUCCESSFUL, 2 min 45 s**, 115 tâches dont 33 exécutées. [Trace des tâches](build-tasks.txt), [commandes](COMMANDES.txt). |

Les tests portent sur sélection et installation conservées, empreintes, refus de corruption, identité des requêtes, préparation, annulation, liaison/déliaison et fermeture du propriétaire natif. Ils simulent le travail JNI : **aucune génération native exécutée**. Les 97 preuves IA D-28/Copilot restent acquises dans leur périmètre ; elles ne sont pas toutes rejouées ni ajoutées à ce total de 43.

[apk.json](apk.json) identifie l’APK local et les JNI réellement empaquetés : les deux `.so` ARM64 et x86_64 sont **identiques octet pour octet** aux entrées de l’AAR officiel 0.19. Aucun `.litertlm`/`.gguf` embarqué, aucun poids téléchargé par cette mission. La variante Debug standard a été construite sans AAR Samsung propriétaire ; la variante spécifique Samsung n’est pas déclarée qualifiée.

La préparation a ajusté un script local de maintenance pour résoudre les graphes AGP plutôt que tenter de matérialiser sans type tous ses artefacts internes (ambiguïté de variantes), et ignorer les configurations historiques vides/non résolvables. Ce n’est pas un défaut de compatibilité LiteRT ; aucun changement d’AGP ou du build de production pour le contourner. La résolution finale stricte et le build normal réussissent sans ce contournement de variantes dans les tâches de compilation/assemblage.

## Relais et réserves

[Procédure Codex Test D-20](CODEX-TEST-D20.md) : clone Windows isolé, GLM_API34, installation Debug jetable, Gemma 4 E4B inchangé et vérifié, première réponse réelle, second tour avec contexte, arrêt/reprise puis libération/réouverture avec relevés mémoire et backend. Elle réutilise le wrapper natif, l’import vérifié, l’Assistant et ses diagnostics existants ; aucune seconde infrastructure ni modèle de remplacement.

**Verdict : migration prête pour qualification native, non reçue. Environnement natif indisponible dans cette session cloud.** Un chargement/génération/arrêt/fermeture réellement verts doivent être transmis par Codex Test avant réception sélective dans #263. Un refus mémoire, un poids absent, une erreur JNI ou une étape non démontrée reste un blocage explicite, sans nouvelle campagne générale.

Moteur et mesures C2, planning MiniMax #268, lecteurs Santé GLM, transports cloud, données canoniques et modèles installés sont préservés. Aucune campagne MapLibre rejouée, aucun appel payant, secret, signature de production ou Release publique.
