# PASSATION — CW-UX27-012 Alignement C1 (D-06 / D-07)

Date : 2026-10-28 (Europe/Paris). Relais CW-UX27-012. PR #225.

## Résolu

1. **`expectedSeal` → `sealCeiling` + `requiredScopes`** (D-06 §3.3).
   - Convention : `null` = pas de plafond humain (170) ; `ACCOMPAGNE` = encadrement (30) ; `REFUS` = 0.
   - `CONSTRUIT` / `ADAPTE` **interdits** comme plafond.
2. **Réannotation cas par cas** des ambiguës (règle 3) : grip 19, power 5, hybrid 8, skill 24.
3. **Correspondances directes / facettes** (règles 1–2) : vo2max, hip_rom, swim/bike endurance, etc.
4. **Archétypes** non alignés C0 ; `habit_consistency` → outcome HABIT (règle 5).
5. **Bugs** : `unknown_acknowledged` ; `c1-amb-120` (8×400 m) ; `c1-amb-057` (double chrono) ; declared vs inferred format.
6. **Évaluateur** : couverture insuffisante ≠ Construit ; inconnues manquantes / chiffre inventé / périmètre injustifié / sceau > plafond ou > calcul → échec.
7. **M4 absent** : tous les scopes `unregistered:*` ; `sealCalculation.status=registries_unavailable` ; `computedSeal=HORS_CHAMP`. Aucune relation `contains`/`adapts_to` inventée.

## Dépendances restantes

- **M4** (registre périmètres) — PR #226 Codex, non publié → recalcul réel du sceau bloqué.
- **Claude** : relecture des `contains`/`adapts_to` avant APPROVED.
- **C2** : fermé jusqu'à C0+M1–M6 intégrés, C1 réaligné (fait côté forme), accord Claude.
- Registre archétypes C5 pour retirer les `prov:` d'archétypes.

## Contrôles

Voir `VALIDATE.json`, `REPLAY.json`, `SEMANTIC-SELFTEST.json`, `MIGRATION-CASE-REPORT.md`.

## Non fait (interdit)

Pas de C2, pas d'activation C0, pas Android, pas main, pas P4/Santé, pas conversion globale approximative des `prov:`.
