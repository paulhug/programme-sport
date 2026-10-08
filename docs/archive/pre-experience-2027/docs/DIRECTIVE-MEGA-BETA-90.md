> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/DIRECTIVE-MEGA-BETA-90.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `a5008e3c114976002ef57dff3dd25975e795d6a8`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/DIRECTIVE-MEGA-BETA-90.md), pas depuis ce dossier d’archive.

---

# DIRECTIVE DE CYCLE LONG — MÉGA-BÊTA ~90 %

Date de décision : 19 septembre 2026.

Cette directive est normative pour le prochain grand cycle de développement. Elle complète le cahier des charges, HANDOFF.md, DECISIONS.md et les décisions existantes. Elle ne remplace pas les règles de sécurité, de provenance, d'absence d'invention, d'offline-first ou de non-destruction des données.

## 1. Objectif de livraison

L'état actuel est estimé fonctionnellement autour de 55 %. La prochaine livraison utilisateur doit viser environ 90 % du projet.

Il ne s'agit PAS de produire beaucoup de numéros de versions, de commits ou de micro-lots. Le volume attendu correspond approximativement au travail qui aurait normalement été réparti sur 8 à 15 grosses bêtas substantielles.

Ne pas surévaluer les lots :
- un test ajouté n'est pas une bêta ;
- un correctif isolé n'est pas une bêta ;
- une modification documentaire n'est pas une bêta ;
- un bouton, un écran isolé ou une petite amélioration UI n'est pas une bêta ;
- plusieurs micro-commits ne doivent jamais être comptés artificiellement comme plusieurs lots majeurs.

La prochaine bêta doit constituer un saut de génération perceptible immédiatement par l'utilisateur. Elle n'est pas nécessairement finale, mais doit placer l'application dans une phase proche de finalisation.

## 2. Mode de travail exceptionnellement autonome

Pendant ce cycle :
- ne pas envoyer de bêta intermédiaire ;
- ne pas rendre la main pour un commit, un checkpoint, un test, un gate, un correctif, une documentation ou une étape GitHub ;
- si un test échoue et qu'il est possible de diagnostiquer/corriger : corriger, relancer et continuer ;
- si GitHub Actions échoue : analyser les logs, corriger, relancer et continuer ;
- si une architecture locale doit être refactorisée pour respecter les décisions validées : le faire puis continuer ;
- mettre à jour GitHub, HANDOFF, CHANGELOG, DECISIONS, tests, preuves et sécurité au fil du travail sans demander une validation intermédiaire ;
- rechercher aussi les bugs non encore signalés, les régressions, les incohérences UX, les problèmes de performance et les problèmes de sécurité.

Ne répondre à l'utilisateur avant la méga-bêta que pour :
1. un blocage réellement impossible à résoudre sans son action ou une information qu'il est seul à posséder ;
2. une action réellement sensible, irréversible, juridique, payante ou d'authentification externe nécessitant explicitement son accord ;
3. une limite technique de plateforme/modèle qui force réellement l'interruption.

Dans tous les autres cas : poursuivre automatiquement.

## 3. Correction préalable de la 0.31

Corriger avant extension les problèmes constatés :
- parcours de création d'un programme d'objectifs incomplet ou peu clair ;
- validation finale difficile à trouver ;
- impossibilité pratique de créer en un seul flux un programme avec plusieurs objectifs/activités/compétences ;
- choix trop fermés/prédéfinis ;
- compréhension conversationnelle trop étroite du parseur Assistant ;
- ergonomie devenue difficile à lire/trouver après accumulation de fonctions.

La création d'un programme doit permettre dans un flux cohérent :
- titre ;
- description facultative ;
- création directe de nouveaux objectifs ;
- rattachement d'objectifs existants ;
- ajout de plusieurs objectifs avant validation finale ;
- priorité/échéance communes ;
- exceptions individuelles ;
- sélection et modification groupées ;
- réorganisation/suppression avant validation ;
- validation finale toujours visible et évidente.

Les listes prédéfinies sont des suggestions, jamais des limites fonctionnelles.

## 4. Assistant principal / LLM central

Créer un orchestrateur conversationnel central, techniquement nommé de façon neutre (ex. AssistantPrincipal / Orchestrator). Le nom utilisateur définitif sera choisi plus tard parmi Jarvis, Hercule, Charles-Xavier ou autre ; le nom ne doit jamais être couplé à l'architecture.

L'assistant principal doit devenir la porte d'entrée naturelle de l'application :
- comprendre le langage naturel libre ;
- comprendre plusieurs idées/intents dans une seule phrase ;
- gérer contexte, ellipses et références comme « celle d'hier », « ce programme », « mets-le en pause » ;
- interroger les assistants/compétences spécialisés ;
- synthétiser leurs résultats ;
- déclencher des outils typés de navigation, lecture, écriture et analyse ;
- pouvoir ouvrir directement un écran/programme demandé.

Exemple de comportement attendu, non exhaustif :
« douleur à la hanche après une course de 15 km hier. Donc aujourd'hui séance de sport adapté ou exercice de mobilité hanche car douleur intensité moyenne 5/10 »

L'Assistant doit comprendre sans exiger artificiellement de fragmenter la phrase :
- douleur à la hanche ;
- intensité 5/10 si fournie ;
- si intensité absente, conserver unknown plutôt que bloquer toute l'action si elle n'est pas indispensable ;
- contexte temporel après une course d'environ 15 km hier ;
- rechercher une activité existante compatible avant d'en créer une ;
- demande actuelle d'adaptation ou mobilité ;
- transmettre les conséquences pertinentes aux services Santé/Sport/Programme ;
- ne jamais inventer de diagnostic ni de causalité.

Principe : information manquante facultative = unknown, pas blocage. Poser une question uniquement si l'information est réellement nécessaire à une action sûre.

## 5. Architecture multi-assistants

Le fonctionnement conceptuel doit être :
Utilisateur ↔ Assistant principal ↔ assistants/compétences spécialisés ↔ mémoire canonique / moteurs / Knowledge Packs.

Prévoir notamment des compétences spécialisées pour :
- Sport / entraînement ;
- Santé / symptômes / restrictions ;
- Programmes / objectifs ;
- Récupération ;
- Données / provenance / fusion ;
- Navigation ;
- Analyse de progression ;
- Mobilité ;
- connaissances locales.

Les assistants spécialisés ne possèdent pas des bases contradictoires. Ils utilisent des vues/index spécialisés d'une mémoire canonique commune.

L'assistant principal interroge les spécialistes et synthétise. Les spécialistes ne se donnent pas de permissions entre eux et ne contournent jamais les couches de sécurité.

## 6. Modèle LLM local — qualité d'abord

Ne pas sélectionner automatiquement le plus petit modèle.

Benchmark réel obligatoire des meilleurs modèles locaux/edge compatibles Android au moment de l'implémentation, en privilégiant la qualité réelle pour ce projet.

Évaluer au minimum :
- compréhension du français naturel ;
- phrases longues et multi-intentions ;
- fautes/ellipses/langage courant ;
- contexte conversationnel ;
- structured output ;
- function calling ;
- raisonnement temporel ;
- navigation et routage ;
- RAG local ;
- santé prudente ;
- analyse sportive complexe ;
- hallucinations / refus d'inventer ;
- RAM ;
- stockage ;
- latence ;
- stabilité ;
- chauffe ;
- batterie.

Le modèle doit rester interchangeable sans reconstruire l'architecture.

Le fonctionnement critique de l'application ne dépend jamais du cloud ni d'un abonnement.

## 7. Mémoire longue durée

Mémoire locale persistante par défaut sans limite temporelle arbitraire.

Ne pas charger tout l'historique dans le contexte du LLM. Utiliser mémoire externe structurée + index/retrieval.

Niveaux conceptuels :
- contexte conversationnel court ;
- mémoire active récente ;
- mémoire historique longue ;
- archives brutes.

Les anciens événements importants doivent rester retrouvables tant que l'utilisateur ne les supprime pas explicitement.

Les assistants spécialisés peuvent avoir leurs index/vues, mais la vérité reste canonique et commune.

## 8. Sécurité et autorisations fortes

Règle absolue :
UNE PHRASE, UN PROMPT, UN DOCUMENT, UN FICHIER OU UNE INSTRUCTION REÇUE PAR LE LLM NE CONSTITUE JAMAIS UNE AUTORISATION DE SÉCURITÉ.

Données sensibles, et a fortiori données santé hautement sensibles :
- ne peuvent pas être supprimées sans accord explicite sécurisé ;
- ne peuvent pas être exportées hors de l'appareil sans accord explicite sécurisé ;
- ne peuvent pas être envoyées au cloud simplement parce qu'un prompt le demande ;
- ne doivent jamais être exposées dans les logs ;
- doivent être chiffrées/compartimentées selon le niveau de sensibilité.

Pour les actions sensibles, utiliser une confirmation indépendante du LLM, idéalement authentification Android/biométrique/PIN système selon pertinence.

Prévoir une Privacy/Security Gateway sous l'Assistant. Le LLM ne doit pas disposer d'un accès réseau générique arbitraire.

Défense contre prompt injection :
- contenu externe = donnée non fiable ;
- aucun contenu ne peut s'auto-accorder des permissions ;
- aucune donnée importée ne peut désactiver la sécurité ;
- toutes les sorties réseau passent par la Gateway.

## 9. Santé

Le module Santé peut évoluer vers une orientation symptomatique prudente :
- extraction structurée ;
- questions complémentaires utiles ;
- hypothèses possibles avec incertitude ;
- red flags ;
- conseils prudents ;
- niveau de recours médical.

Ne jamais présenter une hypothèse comme un diagnostic certain.

Conserver une architecture extensible pour médicaments, analyses biologiques, dossiers/documents médicaux et autres données très sensibles, mais n'activer ces capacités que si la sécurité est suffisante.

## 10. Cloud IA optionnel et payant

Le local est le mode normal.

Prévoir un mode Cloud IA facultatif, distinct du bouton de synchronisation des données.

Le cloud doit être désactivé par défaut et activable manuellement pour :
- une requête ;
- une durée limitée ;
- ou jusqu'à désactivation explicite.

Afficher clairement quand le cloud est actif.

Même cloud activé ≠ autorisation générale d'envoyer des données sensibles.

Avant une requête cloud payante :
- estimer le coût aussi précisément que possible ;
- afficher le coût estimé à l'utilisateur ;
- demander confirmation selon le réglage choisi avant d'envoyer la requête ;
- permettre un plafond mensuel (0 €, 5 €, 10 €, personnalisé) ;
- empêcher tout dépassement silencieux.

Choisir le fournisseur cloud prioritairement sur sécurité/confidentialité :
- rétention minimale / zero data retention si disponible ;
- données non utilisées pour entraînement par défaut ;
- chiffrement ;
- API stateless si possible ;
- transparence des politiques ;
- qualité suffisante.

Architecture fournisseur interchangeable. Prévoir éventuellement à terme un backend privé/autohébergé.

## 11. Knowledge Packs / bibliothèque locale

Construire une bibliothèque locale riche, versionnée, vérifiée et extensible couvrant progressivement :
- physiologie ;
- force ;
- puissance ;
- hypertrophie ;
- force relative ;
- endurance ;
- course toutes distances ;
- sprint/trail/ruck ;
- hybride/HYROX/crosstraining ;
- natation ;
- cyclisme ;
- escalade ;
- sports de combat ;
- mobilité/souplesse/proprioception ;
- récupération/sommeil ;
- nutrition sportive si retenue ;
- biomécanique ;
- blessures sportives ;
- réathlétisation ;
- santé/triage ;
- préparation physique générale ;
- préparation sélection ;
- haut niveau ;
- monitoring charge/fatigue ;
- débutants.

Chaque contenu doit porter :
- source ;
- licence ;
- version ;
- date ;
- niveau de preuve/confiance ;
- domaine ;
- date de revue.

Séparer :
- connaissance documentaire ;
- règle active du moteur.

Une nouvelle étude ne modifie jamais silencieusement une règle critique.

Packs signés/checksumés, rollback possible.

## 12. Niveaux Simple / Avancé / Expert

Ne pas créer trois moteurs.

Séparer :
1. niveau d'interface ;
2. profondeur d'analyse.

Interface :
- Simple : essentiel, recommandations lisibles, complexité masquée ;
- Avancé : davantage de métriques et réglages ;
- Expert : provenance, incertitudes, analyses fines, diagnostics moteur, historique détaillé.

La profondeur d'analyse s'adapte automatiquement aux objectifs, au niveau, aux données disponibles et à leur qualité, indépendamment du niveau d'interface.

Un utilisateur en mode Simple peut recevoir une analyse de niveau très poussé si son objectif l'exige, sans être noyé sous les métriques.

Permettre « Afficher plus de détails » depuis les conclusions de Jarvis.

## 13. Refonte UX/UI majeure

Repenser la navigation maintenant que les fonctions se multiplient.

L'Assistant principal doit être accessible pratiquement partout.

Il doit pouvoir naviguer :
- « ouvre Prépa FS » ;
- « montre mes dernières courses » ;
- « ouvre mon objectif tractions » ;
- etc.

Revoir accueil, navigation, cartes, espaces, typographie, hiérarchie et découvrabilité.

Sortir du vert quasi exclusif. Utiliser une palette multicolore cohérente et sémantique, accessible et contrastée.

Éviter les écrans surchargés et les fonctions cachées.

## 14. Samsung Health, Health Connect et Strava

Priorité d'intégration :
1. Samsung Health Data SDK direct si techniquement et contractuellement possible ;
2. Health Connect en complément/fallback ;
3. Strava ;
4. fusion canonique multi-sources.

Work peut réaliser maintenant toute la partie technique qui ne nécessite pas d'action utilisateur.

Ne pas bloquer la méga-bêta sur une demande partenaire Samsung ou une autorisation que seul l'utilisateur peut donner.

Pour Samsung :
- préparer le SDK ;
- permissions ;
- lecture ;
- mapping ;
- provenance appareil/application ;
- diagnostics ;
- déduplication ;
- fusion ;
- fallback Health Connect ;
- tests.

L'activation Developer Mode Samsung Health, les permissions utilisateur réelles et une éventuelle inscription/approbation partenaire peuvent être réalisées lors des essais physiques ultérieurs par l'utilisateur.

Pour Strava :
- préparer l'intégration réelle ;
- auth/OAuth si possible sans secrets en dépôt ;
- import ;
- provenance ;
- déduplication ;
- erreurs et fallback ;
- ne demander à l'utilisateur une action que si une autorisation de compte ou un identifiant externe est réellement indispensable.

Une activité ne compte qu'une fois, même si elle transite par plusieurs services.

## 15. Suite logique du cahier des charges

Ne pas limiter le cycle à l'Assistant.

Poursuivre également les exigences encore ouvertes du cahier V1.9.1 et compléments, en choisissant soi-même l'ordre de dépendance logique.

Le prochain cycle doit avancer de façon massive sur les fonctions déjà prévues, les gros historiques, les intégrations, les performances, les analyses, la robustesse et la sécurité.

## 16. Audits et validation finale

Avant de revenir vers l'utilisateur :
- tests moteur ;
- tests connecteurs ;
- tests Android/Robolectric ;
- tests UI ;
- tests multi-intentions ;
- tests de mémoire/retrieval ;
- tests de permissions ;
- tests de Privacy Gateway ;
- tests de prompt injection ;
- tests de déduplication/fusion/provenance ;
- tests de migration ;
- tests de gros historiques ;
- tests de régression ;
- lint ;
- build ;
- audit dépendances ;
- audit secrets ;
- audit sécurité ;
- contrôle Git ;
- APK Preview signé ;
- certificat historique vérifié ;
- SHA-256 publié ;
- HANDOFF/CHANGELOG/DECISIONS à jour.

Les essais réellement impossibles sans matériel, comptes ou consentement utilisateur doivent être listés séparément et ne doivent pas être présentés comme réussis.

## 17. Autorisation élargie du cycle

Pour ce cycle, l'utilisateur autorise Work à prendre de manière autonome toutes les décisions techniques raisonnables, réversibles et à faible/moyen risque nécessaires pour atteindre l'objectif, notamment :
- commits/push/branches/checkpoints ;
- GitHub Actions ;
- corrections ;
- tests ;
- refactorings cohérents ;
- documentation ;
- changements UI/UX ;
- dépendances raisonnables et auditées ;
- benchmarks de modèles ;
- migrations non destructives ;
- corrections de sécurité.

Cette autorisation NE couvre PAS :
- suppression irréversible de données utilisateur ;
- exposition/rotation de secrets sans nécessité et accord ;
- force-push destructif ;
- changement de clé de signature historique ;
- paiement/souscription ;
- acceptation juridique ;
- authentification externe que seul l'utilisateur peut effectuer ;
- envoi de données sensibles vers un cloud sans consentement sécurisé ;
- changement fondamental contraire aux décisions validées.

## 18. Critère de retour utilisateur

Ne revenir vers l'utilisateur que lorsque la méga-bêta est réellement substantielle et proche de la cible ~90 %, ou en cas de vrai blocage défini plus haut.

Si l'utilisateur peut installer la nouvelle version et avoir l'impression après quelques minutes qu'il s'agit seulement de la 0.31 avec quelques ajouts, la livraison est trop petite.

La prochaine bêta doit être un saut majeur, cohérent, intégré, testé et sécurisé.
