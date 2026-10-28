# L-CL-48 — Guides visuels manquants (candidates)

SYNTHESIS_UNREVIEWED. Base `codex/integration-experience-190-20261027`.

## Contenu
- `candidates/` — six AuthoredPose JSON (hors `poses2027`, pas d’admission)
- `rendus/` — AuthoredPreviews (LIGHT)
- `rendus-themes/` — LIGHT + DARK
- `comparisons/` — VERDICTS.md, logs, PNG de contrôle

## Commandes
```bash
export JAVA_HOME=/home/box/jdk21
./gradlew :exercise-visual-2027:test --dependency-verification=strict
./gradlew :experience-2027:test --tests 'com.programmesport.experience.pedagogy.PedagogyTest' --dependency-verification=strict
```

Pas de promotion Guides.IDS / Motions3D.ALL / admissions.
