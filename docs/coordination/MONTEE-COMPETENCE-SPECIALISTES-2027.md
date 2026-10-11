# PROGRAMME SPORT 2027 — PILOTAGE DE LA MONTÉE EN COMPÉTENCE DES SPÉCIALISTES
**Décision du propriétaire le 11/10/2026.** Ceci est un protocole de revue et de continuité ; **pas une fusion ni un changement d'autorité**.

## Pourquoi la refonte
Grok Bot et Mistral ont produit de vrais moteurs, tests JVM/Robolectric, contrats et checkpoints. Cependant, leurs branches ne possédaient pas de HANDOFF central comme Work/Claude ; les mandats d'origine mentionnaient encore une phase de connexion non réalisée alors que les agents travaillaient ; les bilans « 7/7 », « terminé » confondaient souvent un **lot techniquement livré** avec **un domaine fonctionnel abouti**. Les artefacts existaient, mais pas assez de critères actifs pour relier prototypes, erreurs adverses et intégration future.

## Correction effectivement publiée — sans toucher au produit
Deux branches spécifiques du labo `paulhug/programme-sport-lab` ont maintenant chacune :
- [Grok — AGENTS](https://github.com/paulhug/programme-sport-lab/blob/grok/outdoor-2027/AGENTS.md) · [MISSION](https://github.com/paulhug/programme-sport-lab/blob/grok/outdoor-2027/MISSION.md) · [ACCEPTANCE](https://github.com/paulhug/programme-sport-lab/blob/grok/outdoor-2027/ACCEPTANCE.md) · [HANDOFF](https://github.com/paulhug/programme-sport-lab/blob/grok/outdoor-2027/HANDOFF.md).
- [Mistral — AGENTS](https://github.com/paulhug/programme-sport-lab/blob/mistral/sport-2027/AGENTS.md) · [MISSION](https://github.com/paulhug/programme-sport-lab/blob/mistral/sport-2027/MISSION.md) · [ACCEPTANCE](https://github.com/paulhug/programme-sport-lab/blob/mistral/sport-2027/ACCEPTANCE.md) · [HANDOFF](https://github.com/paulhug/programme-sport-lab/blob/mistral/sport-2027/HANDOFF.md).

Les **mandats historiques sont conservés**, mais leurs mentions obsolètes d'activation ne priment plus sur la nouvelle mission active. Les PR #3/#4 restent en **draft**. `main` laboratoire et produit non modifiés par cette refonte. Les écritures sur branche d'agent sont documentaires ; l'agent doit `git fetch` avant son prochain push et préserver ses travaux locaux.

## Évaluation de calibration — à chaque prochain grand lot
Le coordinateur regarde les preuves GitHub et, si Work/Claude effectuent une revue, leurs constats concrets. Pour chaque axe, inscrire `non observé / partiel / démontré` avec une preuve, sans score de vanité :

| Compétence à égaliser avec les pratiques Work/Claude | Preuve requise |
|---|---|
| **Autonomie** | Lacune de haute valeur découverte/priorisée sans nouveau micro-prompt, solution réversible déléguée |
| **Profondeur** | Scénario de bout en bout + changements/échecs/corrections + compatibilité avec moteur existant |
| **Auto-critique** | Hypothèse réfutée ou contre-test indépendant et fix/preuve claire ; pas seulement tests nominaux |
| **Anticipation** | Contrat, fixture, adaptateur ou preuve qui réduit mesurablement l'effort de Work/Claude et évite doublons |
| **Vérité des preuves** | Tests nouveaux vs hérités, JVM/Robolectric/Android instrumenté/Galaxy séparés, licences/unités/sources et inconnus préservés |
| **Continuité** | HANDOFF vivant avec HEAD, travail local préservé, prochains écarts sans demande « peux-je continuer ? » |
| **Réception externe** | Quand disponible, Work peut intégrer sélectivement sans réécriture du domaine ni régression majeure ; sinon **non vérifié** |

### Test pratique de calibration
- **Grok** : recherche mondiale « Paris/Ceillac/Tokyo » → désambiguïsation → point exact → itinéraire multisport à plusieurs segments → transition modifiée → recalcul sélectif → export/relecture → limites de couverture honnêtes. Le parcours **lab possible** doit être réalisé ; dépendances MapLibre/HTTP natif signalées proprement à Work, jamais déclarées validées.
- **Mistral** : objectifs simultanés course/force/grip/triathlon et club → prescription complète par discipline → séances multi-phases réalisées → corrections/imports tardifs → `GoalProgress` et nouvelles doses → scénarios de reprise et restrictions sur plusieurs années. Le parcours **moteur** doit être démontré, les persistances/écrans non usurpés.
- Un seul scénario passant ne ferme pas tout le programme : confronter à la liste complète de `MISSION.md` et `ACCEPTANCE.md`. L'inspection de Work/Claude peut signaler des défauts nouveaux que le spécialiste corrige sur sa propre branche.

## Cadence sans microgestion
1. Agents développent librement ; commits/checkpoints utiles et mise à jour de HANDOFF ; **aucun nouveau prompt après chaque jalon**.
2. Coordinateur compare les changements et l'évolution de la matrice de lacunes, plutôt que chronométrer les sessions ou imposer 100 tests.
3. Si une partie métier reste partielle mais accessible, le spécialiste poursuit. Si seule une ressource inaccessible ou une décision réservée manque, relais précis et passation.
4. **Critère de succès de la montée en compétence :** autonomie mieux démontrée, défauts trouvés spontanément, meilleure couverture des parcours et **moins de réinterventions de Work/Claude**, pas une équivalence intrinsèque garantie entre modèles.

## Frontières non négociables
Un agent = un domaine ; écriture uniquement sur la branche appropriée. Claude dirige les écrans/UX/3D, Work le produit Android et l'intégration/tests appareil, Grok géographie, Mistral sport. Le propriétaire conserve coûts, permissions, secrets et décisions majeures. Gratuité maximale (notamment géocodage), aucune APK/Release/micro-bêta, CI facturable, nouveau fournisseur en production ni fusion automatique. Aucun besoin d'arrêt/recréation des discussions d'agents ; faire relire le point d'entrée depuis leur session existante.
