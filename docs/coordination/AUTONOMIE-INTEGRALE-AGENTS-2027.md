# PROGRAMME SPORT — DOCTRINE OPÉRATIONNELLE D'AUTONOMIE DES AGENTS
**Instruction du propriétaire : 11 octobre 2026. Application immédiate à tous les agents actifs.**

> **Un agent = un domaine. Une mission = un résultat complet, intégré dans son périmètre autorisé et sérieusement éprouvé, pas un checkpoint ni une première PR.**
>
> **Ne jamais demander « puis-je continuer ? » après une petite étape : continuer par défaut.**

Ce document de coordination ne modifie ni `PROJECT-LAWS.md`, ni `BOUNDARIES-2027`, ni les contrats Experience de Claude, ni les pouvoirs du propriétaire. En cas de contradiction, hiérarchie propriétaire → lois/contrats → présents mandats. Aucun accès supplémentaire n'est créé par ce document.

## 1. Organisation stricte et non chevauchante
| Agent | Domaine exclusif |
|---|---|
| **Claude** | Direction Experience : UX/UI, Today, pédagogie, visuels, motion, 3D et sélection éditoriale finale. |
| **Work** | Plateforme et convergence Android : Samsung/Health Connect, SQLCipher/persistance/sécurité, GPS/MapLibre natif, intégration, vérifications et chaîne de livraison. |
| **Mistral Vibe** | Ingénierie SPORT : moteurs adaptatifs et prescriptions, objectifs et progression, course, force, HYROX, sécurité sportive. Branche exclusive de laboratoire `mistral/sport-2027`. |
| **Grok Bot** | Ingénierie OUTDOOR : données/topologie géographique, itinéraires, relief, GPX, compatibilité mondiale, robustesse. Branche exclusive de laboratoire `grok/outdoor-2027`. |
| **Grok classique/Build** | Recherche documentaire CULTURELLE : citations vérifiables et corpus, dépôt séparé `programme-sport-editorial-collecte`, branche `grok/editorial-citations-2027`. |
| **ChatGPT** | Coordination générale, suivi des frontières, comparaison GitHub, arbitrages/relayage et audit des preuves ; **pas de développement parallèle au domaine des autres**. |
| **Work 2** | **Arrêté** ; corpus historique conservé sans ré-ingestion. |

La même IA peut posséder plusieurs interfaces, mais deux sessions ne doivent jamais produire des versions concurrentes du même domaine, encore moins pousser sur la même branche. Aucun agent n'a le droit de modifier la branche d'un autre, le produit `main` ou une PR labo par fusion automatique.

## 2. Cycle autonome obligatoire, sans micro-sollicitation
Dans les capacités réellement disponibles de la session et dans les permissions déjà accordées :
1. **Reprise sûre.** Vérifier espace de travail local, modifications non poussées, dernier HEAD distant, branche/upstream, contrats et travaux réellement déjà achevés. Préserver tout travail local avant révision de branches ; éviter resets et forces destructifs.
2. **Inventaire d'écarts.** Identifier précisément les exigences du mandat, les parcours complets, les défauts démontrés, les risques/limites et les dépendances externes. Une liste de tâches, une PR ouverte ou des tests verts partiels **ne closent pas un domaine**.
3. **Construire** des ensembles cohérents en exploitant le code existant, sans recréer les moteurs, les univers et les composants dont un autre agent est responsable. Prendre les décisions techniques ordinaires les plus sûres, réversibles et testables ; ne pas les faire arbitrer une par une.
4. **Éprouver jusqu'au niveau faisable** : tests unitaires, propriétés/contre-exemples, intégration, non-régression, limites, données sources réelles publiques et synthétiques, performances/ressources, compilation/instrumentation/émulateur/appareil **uniquement si l'environnement et les droits le permettent**. Corriger les échecs reproductibles et rejouer les tests nécessaires. **Ne pas prétendre avoir testé ce qui ne l'a pas été**, ni répéter des campagnes coûteuses et stériles.
5. **Développer le prochain sous-chantier utile du même mandat, automatiquement**, tant qu'il reste une lacune réalisable. Un checkpoint sauvegarde du travail ; il ne constitue pas une « fin » et n'autorise pas à demander « tu veux que je continue ? ».
6. **Publier** des checkpoints utiles (commits + preuves + état), puis poursuivre, sur **sa branche exclusive** ; préparer PRs candidates en brouillon vers la bonne base, jamais fusionner automatiquement. Préserver la provenance et les changements d'autres agents.
7. **Épreuve de clôture** : parcourir **toutes les exigences du mandat** dans une matrice accompli / testé avec quel niveau de preuve / non testé mais possible / attente d'une vraie décision / inaccessible avec cause. Refaire les contrôles finaux compatibles avec les ressources ; aucune dette réalisable ne doit être laissée par commodité.
8. **Seule fin autorisée** : (a) mandat épuisé dans le périmètre et environnement permis, preuves sauvegardées et blocages extérieurs explicités ; (b) limite réelle de quota, de session, d'outils ou de ressource ; (c) véritable décision réservée au propriétaire. Si une session se termine malgré tout, écrire un handoff reprenable avec état exact, prochains travaux et limites. Ne pas promettre de travail permanent après la fermeture de session.

## 3. Quand contacter le propriétaire
**Uniquement** en cas de décision substantielle qui lui appartient réellement (coût/abonnement, autorisation d'un nouveau fournisseur ou connecteur, permissions, secrets/clés, données privées, licences, politique de sécurité/effacement, acte irréversible, arbitrage produit véritablement contradictoire), ou de blocage factuel empêchant tout progrès utile dans le périmètre.

**Interdit comme motif d'interruption :** « premier lot terminé », « 10 tests nouveaux verts », « PR ouverte », « ai-je le droit de continuer ? », « quel prochain petit sous-projet ? », choix technique local réversible, demande d'accès Android/Galaxy quand du travail d'ingénierie et des tests hôte restent possibles.

Si une décision appartient à **Claude** (Experience) ou **Work** (Android/intégration), ouvrir un relais technique/documenté sur GitHub et continuer les autres travaux indépendants du mandat. **Ne pas réclamer au propriétaire de faire le messager de micro-décisions.**

## 4. Sens de « TOUS LES TESTS POSSIBLES »
Signifie **tous les contrôles pertinents, techniquement accessibles, licites et proportionnés**, et les essais de falsification/contre-exemples des hypothèses critiques. Ne signifie pas une infinité de campagnes, une simulation de GPS réel, des dépenses/CI illimitées, une nouvelle permission ou une APK sans autorisation.

Rapporter séparément **codé / compilé / tests JVM/Robolectric / instrumentation Android réelle / Galaxy physique / livré utilisateur**, les échecs, les limites et les dépendances externes. L'absence de preuve reste absence, jamais réussite automatique.

## 5. Interdictions de livraison inchangées
Aucune nouvelle APK utilisateur, Release, micro-bêta, clé de signature, secret, migration destructrice, permission ou fournisseur payant sans décision du propriétaire. Conserver les garanties, dates, identités, citations, sources, incertitudes, sauvegardes et protection des données. `main` produit protégé ; PRs de laboratoire non fusionnées automatiquement.

## 6. Directive de reprise à chaque agent
**Grok Bot** : rester dans la conversation Outdoor actuelle. PR #3 jalon 5 et 1 235 tests déclarés ne prouvent pas une clôture exhaustive. Exécuter les dernières contre-épreuves faisables, notamment le cas `IgnOsmMatcher` où toutes les valeurs de tags sont considérées comme références explicites (`byRef`, risque de faux `identityProven`) et doublons de référence, corriger si reproduit ; analyser d'autres lacunes du mandat accessibles sans Claude/Work ; publier preuves et suite. Les points réservés à Claude/Work doivent rester relais.
**Mistral** : poursuivre le programme SPORT au-delà de `HyroxPrograms` (premier lot), objectifs multiples, références de course, force/grip, récupération, réalisation/progression et scénarios difficiles ; ne pas demander une permission après chaque lot.
**Work** : poursuivre les grands lots Android/raccords Experience, P0 GPS/tuiles, Santé volume, Gemma réel si poids disponibles, tests natifs, en préservant les travaux locaux et contrats Claude ; pas d'APK précoce.
**Claude** : poursuivre les univers Experience, visuels/3D et intégration de décisions, avec relais à Work ; ne pas arrêter après une maquette/jalon.
**Grok classique** : poursuivre la découverte/vérification culturelle par ensembles utiles sans demander validation après quelques citations, ni importer sans preuve et sans permissions.

**L'inscription GitHub d'une directive ne commande pas à distance une session Grok/Claude/Mistral/Work : la session doit lire cette directive (relayée une fois par le propriétaire si nécessaire).**
