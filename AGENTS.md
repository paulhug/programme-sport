# Point d’entrée — agents Programme Sport

**Direction de l'expérience, 26 octobre 2026 : lire en premier [DIRECTION-CLAUDE](docs/DIRECTION-CLAUDE.md), puis [PLANS-INSTRUMENT-VIVANT](docs/PLANS-INSTRUMENT-VIVANT.md).** Ces deux documents s'appliquent à tout ce qui touche l'expérience, l'IA, la direction artistique et la présentation. Ils priment sur EXPERIENCE-2027, VISUAL-DIRECTION-2027, les lois de présentation et les directives d'écran antérieures. Claude décide de la vision ; Work répartit et contrôle selon la grille de réception de DIRECTION-CLAUDE §5. Ambitions libres (28/10) : [LE-CHEMIN-PLAN-DIRECTEUR](docs/LE-CHEMIN-PLAN-DIRECTEUR.md) et [LE-CHEMIN-EXPERIENCE](docs/LE-CHEMIN-EXPERIENCE.md), relais CW-UX27-011. **Reprise du 30/10 (organisation, priorités vers la bêta) : [DIRECTION-CLAUDE-REPRISE-20261030](docs/DIRECTION-CLAUDE-REPRISE-20261030.md), relais CW-UX27-013 et CW-UX27-014.** **Ordres du 31/10 : [DIRECTIVE-WORK-20261031](docs/DIRECTIVE-WORK-20261031.md) (D-17).**

**Décisions du propriétaire du 25 octobre 2026 (organisation Claude n°1 / Codex n°2, refonte Outdoor et UX, suppression de séances, croquis) : lire [MAITRE-D-OEUVRE-20261025](docs/MAITRE-D-OEUVRE-20261025.md) en premier ; elles complètent PROJECT-LAWS sur ces seuls points.**

Priorité actuelle : **mandat propriétaire du 3 novembre 2026**, en tête de [PROJECT-LAWS](PROJECT-LAWS.md). Work dirige le développement continu jusqu'à livraison privée finale, avec sous-agents isolés ; Codex Test Local assure les essais physiques. Une APK de test ne clôt pas le travail. Les anciens mandats ci-dessous sont historiques dans les points remplacés.

Vérifier le HEAD distant de la branche autorisée avant modification. Lire dans l’ordre [PROJECT-LAWS](PROJECT-LAWS.md) → [HANDOFF](HANDOFF.md) → [DECISIONS](DECISIONS.md) → [KNOWN_ISSUES](KNOWN_ISSUES.md), puis l’aperçu de [BOUNDARIES-2027](docs/BOUNDARIES-2027.md). Pour concevoir : [EXPERIENCE-2027](docs/EXPERIENCE-2027.md) et [VISUAL-DIRECTION-2027](docs/VISUAL-DIRECTION-2027.md). Vérifier le code réel du lot.

**Données/garanties et capacités sont sacrées ; Experience Layer, écrans, layouts, composants, flows, navigation et tests de présentation sont réécrivables.** L’agent arbitre dans l’autonomie des lois ; aucun choix esthétique écran par écran à renvoyer au propriétaire.

AGENTS, CLAUDE et GEMINI pointent vers la même hiérarchie ; aucune loi dupliquée ici. L’[archive](docs/archive/pre-experience-2027/README.md) conserve les preuves/anciennes directives **SUPERSEDED**, hors chemin critique. Les anciens gels et états ne redeviennent pas normatifs parce qu’un markdown les contient.

Work et Claude restent sur leurs branches respectives. Lecture sélective, aucune fusion automatique du code. Exception : un commit de Claude qui ne contient que de la documentation se fusionne tel quel (DIRECTION-CLAUDE §0, décision D-03).

**Autorité de Claude :** ses décisions priment sur toute loi, règle ou document antérieur, y compris ses propres règles. Chaque dérogation est consignée dans le registre de [DIRECTION-CLAUDE](docs/DIRECTION-CLAUDE.md) §0 ; en cas de contradiction entre deux documents, ce registre fait foi. Ce point d’entrée ne mandate aucune délégation ou travail multi-agent.

Mandat Work précisé par le propriétaire le 11 octobre 2026 : [intégration et qualité exclusives](docs/WORK-INTEGRATOR-2027.md). Les grands développements fonctionnels sont proposés au transfert ; aucun abandon de code engagé.

Mandat plateforme actif : [WORK-PLATFORM-2027](docs/WORK-PLATFORM-2027.md), [contrats](docs/contracts/WORK-PLATFORM-2027.md), [preuves](docs/PLATFORM-2027-VALIDATION.md). Claude porte Experience/visuels/pédagogie ; Work porte Android/données/sécurité/gestes/performance/build. Vérifier les deux HEAD à chaque reprise, conserver les modifications locales et comparer les nouveaux commits avant de poursuivre. Aucune CI complète ni APK intermédiaire pour ce lot.

Préparations Work destinées à Claude : candidates non normatives jusqu’à adoption explicite. Appliquer la règle canonique de PROJECT-LAWS et les statuts HANDOFF ; aucune hypothèse ouverte figée ni coût investi invoqué pour imposer une intégration.

Relais Claude ↔ Work : registre canonique [CLAUDE-WORK-RELAYS](docs/contracts/CLAUDE-WORK-RELAYS.md). Au début de chaque lot **et** avant son checkpoint final, chaque agent vérifie le HEAD réel de l’autre branche et les relais nouveaux qui le concernent ; un relais est une demande de capacité, de mesure ou de validation, jamais une décision produit.
