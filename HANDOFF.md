# HANDOFF — reprise technique et passation Claude Code, 19 septembre 2026

## Statut d'exécution & Passation à Claude Code

Le développement est transféré à **Claude Code**.  
Ce document consigne l'état exact du projet, les derniers commits, la branche active, les builds et tests, les bugs critiques constatés lors des derniers essais physiques réels de l'utilisateur, et les points précis où reprendre les développements.

- **Branche active** : `cycle/mega-beta-90`
- **Dernier commit de code stabilisé** : `584cd19b15dc17fb3be10b5657d0355bd94a47a1`
- **Derniers commits documentaires et de validation** : `23c71707dc384adb3ffaadc79a2020b94fe293ac` et le commit de passation associé à cette mise à jour.
- **Derniers APKs signés produits** : Build signé [35459742382](https://github.com/paulhug/programme-sport/actions/runs/35459742382) sur `cycle/mega-beta-90` avec certificat Preview historique (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`). APKs `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (90 628 421 octets, SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`). Disponibles sur la release GitHub [v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).
- **Statut de validation utilisateur** : **`release_go=false`**. Les tests sur smartphone physique invalident la maturité utilisateur.

---

## Retours des derniers tests physiques réels (19 septembre 2026)

Les essais sur appareil réel ont révélé les blocages critiques suivants :

1. **Crash sur requête simple (« bonjour »)** : « bonjour » faisait crasher l'application avant l'allocation extrême de 12 Go de RAM sur le terminal.
2. **Crash post-inférence avec 12 Go de RAM** : avec 12 Go alloués, une requête complexe obtient bien une réponse générée par l'Assistant, mais l'application crash immédiatement après la production de la réponse.
3. **Surchauffe thermique** : forte surchauffe de l'appareil observée pendant l'inférence locale LiteRT-LM.
4. **Ergonomie de l'Assistant rejetée** : le fonctionnement « 1 message / 1 réponse / archivage » est formellement rejeté par l'utilisateur. Il est impératif de disposer d'un véritable fil conversationnel persistant (chat interactif multi-tours naturel).
5. **Impossibilité de reprise de conversation** : impossibilité actuelle de reprendre réellement et interactivement une conversation existante.
6. **Refonte UX/UI insuffisante** : la refonte visuelle actuelle est jugée insuffisante (les simples ajustements de cartes/couleurs ne suffisent pas).
7. **Nouveau design system requis** : besoin d'une refonte visuelle complète et d'un nouveau design system moderne, cohérent, motivant et attractif.
8. **Plan d'entraînement visualisable manquant** : absence de véritable plan d'entraînement visualisable pour les objectifs de course (ex: 21,1 km en 1 h 50), avec nécessité absolue de généraliser ce système de plan d'entraînement visualisable à tous les objectifs compatibles (course, force, répétitions, etc.).

---

## Ordre de lecture recommandé pour Claude Code (prochain agent)

Le prochain agent reprenant le développement doit lire impérativement les fichiers suivants dans cet ordre :

1. **`HANDOFF.md`** (ce document : état exact, builds, tests, points de reprise) ;
2. **`KNOWN_ISSUES.md`** (liste détaillée des anomalies et dysfonctionnements réels) ;
3. **`docs/RECETTE-MEGA-BETA.md`** (recette physique et résultats des essais réels) ;
4. **`DECISIONS.md`** (décisions d'architecture, règles normatives transversales et gouvernance permanente de développement) ;
5. **`docs/DIRECTIVE-MEGA-BETA-90.md`** (ou `DIRECTIVE-MEGA-BETA-90.md` à la racine : directive du cycle méga-bêta) ;
6. **`README.md`** (guide de build local, commandes Gradle et vérification de dépendances) ;
7. **`CHANGELOG.md`** (historique des évolutions livrées) ;
8. **`docs/GIT-WORKFLOW.md`** (politique de commits, branches et workflows GitHub Actions).

---

## Endroit précis où reprendre les développements

Claude Code doit reprendre directement sur la branche **`cycle/mega-beta-90`** selon les 4 chantiers prioritaires :

### 1. Diagnostic et stabilisation du runtime IA local (LiteRT-LM / Gemma)
- Investiguer le crash post-inférence : pourquoi l'application crash juste après avoir généré la réponse sur une requête complexe avec 12 Go de RAM (gestion du cycle de vie coroutine, libération mémoire C++, déchargement de tenseurs ou fuite de contexte JNI/LiteRT).
- Résoudre le crash mémoire sur requête sans 12 Go de RAM : garantir une consommation mémoire compatible avec les smartphones réels du marché ou un fallback déterministe immédiat et transparent qui ne plante jamais l'application.
- Limiter la surchauffe thermique (optimisation des threads CPU LiteRT, limitation du throttle, KV-cache).

### 2. Refonte de l'Assistant : véritable fil conversationnel persistant
- Remplacer le paradigme « 1 message / 1 réponse / archivage » par une véritable interface de chat multi-tours persistante.
- Assurer la conservation visible des échanges dans un fil conversationnel interactif.
- Permettre la reprise réelle et fluide de n'importe quelle conversation passée, avec chargement du contexte historique canonique.

### 3. Refonte visuelle complète et nouveau design system (UX/UI)
- Dépasser les ajustements cosmétiques mineurs et concevoir un nouveau design system complet pour l'application.
- Interface moderne, soignée, cohérente, attrayante et motivante pour la pratique sportive quotidienne.
- Organisation claire des écrans : accueil, entraînement, objectifs, assistant, synchronisation, analyse.

### 4. Plan d'entraînement visualisable et généralisable
- Concevoir un composant de visualisation concrète de plan d'entraînement (phases, semaines, blocs de séances programmés, progression des charges/distances).
- Implémenter en premier lieu sur les objectifs de course (ex: semi-marathon 21,1 km en 1 h 50).
- Généraliser cette visualisation à l'ensemble des objectifs compatibles (force, répétitions/callisthénie, hybride/HYROX, etc.) selon la règle normative d'extensibilité (décision du 2026-09-18).

---

## Exigences de sécurité et invariants conservés

Toute modification par Claude Code doit respecter strictement les invariants établis :
- **Local-first / offline-first** pour toutes les fonctions critiques ;
- Aucune donnée sensible supprimée, exportée ou envoyée hors appareil sur simple instruction conversationnelle ;
- Un prompt, document, fichier ou texte reçu par l'Assistant ne constitue jamais une autorisation ;
- Actions sensibles protégées par une couche de sécurité indépendante du LLM et validation utilisateur ;
- LLM sans accès réseau arbitraire ni accès direct non contrôlé à la base de données Room ;
- Provenance des données conservée ; aucune donnée inconnue transformée en mesure inventée ;
- Déduplication et fusion sans destruction des données brutes ;
- Aucun secret, clé, token, donnée santé dans Git, logs ou artefacts ;
- Aucune migration destructive, suppression de base ou changement de clé de signature.

---

## Historique des validations et builds CI

- **Gate complet CI (run 35458936669)** sur `cycle/mega-beta-90` : 807 tests applicatifs réussis (359 app-ui, 72 connectors, 3 content, 373 engine-core), assemblage Debug, Lint Debug (0 erreur), 26 tests Python, audit de l'historique 0 finding.
- **Build signé CI (run 35459742382)** sur `cycle/mega-beta-90` : Lint Preview, signature historique certifiée (`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`), applicationId `com.programmesport.adaptive.preview`, versionCode `42`, versionName `0.32.0`. APKs produits : `Programme-Sport-0.32.0-mega-beta.apk`, `Programme-Sport-0.32.0-essai2.apk` et `Programme-Sport-0.32.0.apk` (SHA-256 `7ee347a312dca426f419da025ee5cb7ac6b25c18269ec1fdef5f1c0e947b40d9`).
- **Artefacts et Release** : Disponibles sur [GitHub Releases v0.32.0-beta](https://github.com/paulhug/programme-sport/releases/tag/v0.32.0-beta).

---

## Gouvernance permanente du développement

L’utilisateur autorise de manière permanente l'exécution autonome de toutes les actions techniques raisonnables et réversibles nécessaires au projet : plans, lots, sous-lots, corrections, refactorings, tests, audits, builds, optimisations, travaux UX/UI, migrations non destructives, opérations Git/GitHub et mises à jour documentaires.

Ne pas interrompre l’utilisateur sauf pour :
1. une authentification ou autorisation externe que seul l’utilisateur peut effectuer ;
2. un paiement ou engagement financier ;
3. une suppression irréversible de données utilisateur ;
4. un export ou envoi de données sensibles hors de l’appareil ;
5. une création, exposition ou rotation de secrets nécessitant son intervention ;
6. un changement de clé de signature Android ;
7. un force-push, une réécriture destructive de l’historique Git ou la suppression d’une Release/tag stable ;
8. une action juridique ou acceptation de conditions externes ;
9. un blocage réellement impossible à résoudre sans une information détenue uniquement par l’utilisateur.

GitHub reste l’unique source de vérité.
