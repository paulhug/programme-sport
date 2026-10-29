# C0 — rapport de couverture reproductible (proposition)

Statut : **APPROVED_WITH_CHANGES_BY_CLAUDE**. Données documentaires, aucun branchement dans l’application.

Provenance Android historique de C0 : `d573d71a645661e553c64b207223de9f4dc141ce`. Ce SHA ne qualifie pas la convergence ultérieure ; voir INTEGRATION-CONTEXT.json et le reçu de convergence lorsqu’ils sont présents.

Inventaire : 42 capacités ; 10/10 qualités, 203/203 exercices, 15/15 tests, 9/9 sports rattachés ; 23 propriétaires existants référencés ; **0 nouveau programme, 0 méthode de dose ajoutée**.

Un périmètre PROPOSED ne prouve jamais CONSTRUIT. COUVERTE exige une méthode existante qualifiée et un protocole qualifié partageant exactement un périmètre. PARTIELLE indique seulement un support incomplet ou indirect. Un exercice, une lecture, un placeur ou une garde seuls ne couvrent jamais une capacité.

Fiabilité opérationnelle bornée : protocole du pack identifié et chaîne logicielle existante. Aucune certification clinique, efficacité scientifique générale ou mesure réelle de la personne n’est affirmée.

Les méthodes existantes restent dans leur code actuel. Aucun enregistrement `Method` versionné au sens de C5 n’est inventé par C0 ; le registre proposé les distingue des solveurs historiques.

| État | Capacités |
|---|---:|
| COUVERTE | 0 |
| PARTIELLE | 22 |
| SANS_METHODE_OU_TEST_FIABLE | 20 |

| Capacité | État | Périmètres couverts | Exercices liés | Lacunes démontrées |
|---|---|---|---:|---|
| `composition_respiration.body_composition` · Composition corporelle | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `composition_respiration.breath_control` · Contrôle respiratoire | PARTIELLE | — | 2 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `composition_respiration.static_dry_apnea` · Apnée sèche statique encadrée | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `energy.aerobic_base` · Base aérobie | PARTIELLE | — | 10 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD |
| `energy.anaerobic_capacity` · Capacité anaérobie | PARTIELLE | — | 107 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `energy.anaerobic_power` · Puissance anaérobie | SANS_METHODE_OU_TEST_FIABLE | — | 28 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `energy.cardiac_recovery` · Récupération cardiaque après effort | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `energy.max_aerobic_power` · Puissance aérobie maximale | PARTIELLE | — | 0 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `energy.threshold` · Effort autour du seuil | PARTIELLE | — | 0 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `energy.ultra_endurance` · Endurance de très longue durée | SANS_METHODE_OU_TEST_FIABLE | — | 0 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `mechanics.ankle_mobility` · Amplitude de cheville | PARTIELLE | — | 1 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.balance` · Équilibre | SANS_METHODE_OU_TEST_FIABLE | — | 18 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.hip_mobility` · Amplitude de hanche | PARTIELLE | — | 5 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.impact_tolerance` · Tolérance aux impacts | SANS_METHODE_OU_TEST_FIABLE | — | 9 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.joint_stability` · Stabilité articulaire | SANS_METHODE_OU_TEST_FIABLE | — | 8 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.proprioception` · Proprioception | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `mechanics.shoulder_mobility` · Amplitude d’épaule | PARTIELLE | — | 2 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `mechanics.thoracic_mobility` · Mobilité thoracique | PARTIELLE | — | 2 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.carry_strength` · Force de portage | SANS_METHODE_OU_TEST_FIABLE | — | 2 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.core_stability` · Gainage du tronc | PARTIELLE | — | 170 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD |
| `muscle.eccentric_tolerance` · Tolérance excentrique | SANS_METHODE_OU_TEST_FIABLE | — | 6 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.grip_endurance` · Endurance de préhension et suspension | PARTIELLE | — | 35 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD |
| `muscle.grip_strength` · Force de préhension | PARTIELLE | — | 2 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.hinge_strength` · Force maximale de charnière de hanche | PARTIELLE | — | 15 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.power` · Puissance musculaire | SANS_METHODE_OU_TEST_FIABLE | — | 28 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.pull_strength` · Force maximale de tirage | PARTIELLE | — | 32 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.push_strength` · Force maximale de poussée | PARTIELLE | — | 39 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.relative_strength` · Force relative | PARTIELLE | — | 13 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.squat_strength` · Force maximale de flexion des jambes | PARTIELLE | — | 25 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `muscle.strength_endurance` · Endurance de force | PARTIELLE | — | 179 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD |
| `skill.climbing` · Habileté d’escalade | SANS_METHODE_OU_TEST_FIABLE | — | 1 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `skill.combat` · Habileté de combat | SANS_METHODE_OU_TEST_FIABLE | — | 1 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `skill.cycling` · Habileté cycliste | SANS_METHODE_OU_TEST_FIABLE | — | 1 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `skill.hybrid_transitions` · Transitions et enchaînements | PARTIELLE | — | 0 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `skill.running` · Habileté de course | PARTIELLE | — | 1 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `skill.swimming` · Habileté de nage | PARTIELLE | — | 1 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `terrain.altitude_tolerance` · Tolérance à l’altitude | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `terrain.ascent` · Dénivelé positif | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `terrain.heat_tolerance` · Tolérance à la chaleur | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `terrain.loaded_carry_endurance` · Endurance en marche chargée | PARTIELLE | — | 2 | SCOPE_APPROVAL_PENDING, NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL |
| `terrain.night` · Évolution de nuit | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |
| `terrain.technical_descent` · Descente technique | SANS_METHODE_OU_TEST_FIABLE | — | 0 | NO_QUALIFIED_SCOPED_METHOD, NO_QUALIFIED_PACK_PROTOCOL, NO_EXERCISE_ATTACHMENT |

## Lecture des lacunes

- `NO_QUALIFIED_SCOPED_METHOD` : aucun solveur prescriptif qualifié pour ce périmètre dans l’inventaire versionné ; les proxys restent visibles dans le JSON.
- `NO_QUALIFIED_PACK_PROTOCOL` : aucun des 15 tests du pack ne mesure un indicateur comparable de cette capacité dans le périmètre demandé.
- `METHOD_TEST_SCOPE_MISMATCH` : méthode et test existent mais leurs périmètres ne correspondent pas ; aucune couverture n’est fusionnée artificiellement.
- `NO_EXERCISE_ATTACHMENT` : absence de rattachement proposé, distincte d’une preuve d’impossibilité physiologique.

Les champs `method_support`, `assessment_support` et `exercise_ids` du JSON donnent les identifiants exhaustifs, la nature directe/indirecte, les limites et les empreintes des sources. Les 203 lignes d’exercice conservent intégralement leurs anciens transferts : aucun poids fin n’est fabriqué.

Reproduire : `python tools/le_chemin_c0/report.py --check` ; régénérer : `python tools/le_chemin_c0/report.py --write`.
