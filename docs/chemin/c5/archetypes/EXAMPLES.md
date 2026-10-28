# Exemples discriminants — archétypes C5

Ces exemples sont **documentaires**. Ils illustrent ce que le validateur et le futur C2
doivent distinguer. Statut `CANDIDATE_FOR_CLAUDE_REVIEW`.

## 1. Archétype sans fiche événement

Ambition : « Courir un 10 km sans marcher ».

- Cartes : `road_10k`
- Exigences : générales (format 10 km) ; **aucune** `requirementsEvent` obligatoire
- OK : pas besoin de fiche défi pour un format générique

## 2. Événement officiel réellement sourcé

Ambition : « Marathon de Paris en 3 h 15 ».

- Cartes : `road_marathon`
- Exigence événementielle `event_sourced` : 42,195 km (règlement A.S.O. 2026, fiche #227)
- Outcome `TIME` = 3 h 15 **déclaré dans la phrase** — ce n'est pas une capacité
- Cut-offs vagues : restent `event_unknown` (site vitrine HTTP 500 documenté)

## 3. Événement inconnu / non sourcé

Ambition : « Ultra inventé de 250 km à Mordor sous 40 h ».

- Aucune fiche défi ; pas d'entrée `event_sourced`
- Distance / cutoff cités dans la phrase → declared si présents, sinon UNKNOWN
- Ne pas inventer de densité ni de barrière « type UTMB »

## 4. Objectifs composites compatibles

Ambition : « Marathon puis premier HYROX Open ».

- Cartes : `road_marathon` ⊕ `hybrid_race` (composition ouverte)
- Capacités = union ; déterminantes précisées à l'annotation C1/C2
- **Pas** de mega-archétype `marathon_hyrox`

Ambition : « Préparation type forces spéciales : force + trail + mobilité ».

- Cartes : `strength_general` ⊕ `trail_endurance` ⊕ `rom_target`
- Idem : trois cartes, zéro programme codé

## 5. Objectifs composites concurrents

Ambition : « Ironman full dans 6 mois et Top 10 HYROX Pro la même saison ».

- Cartes : `ironman` ⊕ `hybrid_race`
- Concurrents sur budget / récupération — le compositeur (C4) arbitrera ; le registre
  **n'encode pas** la résolution, il expose seulement les exigences
- Top 10 = outcome `RANK` ; densité de plateau HYROX = **UNKNOWN** (non sourcée)

## 6. Discipline hors catalogue

Ambition : « Me mettre au underwater hockey ».

- Carte : `explore_discipline` + capacité `skill.unmapped:underwater_hockey`
- Sceau au mieux Accompagné tant que non mappé (M2)
- Pas de création automatique d'archétype dédié « au cas où »

## 7. HABIT n'est pas un archétype

Ambition : « Marcher 8 000 pas chaque jour ».

- Outcome `HABIT` ; **zéro** carte archétype requise
- `prov:habit_consistency` → migration `null`
