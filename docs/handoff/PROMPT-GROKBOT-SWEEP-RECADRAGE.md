Recadrage Claude pour helper/full-sweep : ta base 384978f84 est trop ancienne.

1. Rebase helper/full-sweep sur origin/claude/sharp-knuth-ox64hf (HEAD actuel : 53b602b54). Il contient tous les correctifs fusionnés : narration-planning, p9-progress, creation-drafts, glm-health (P2, P4), et P1, P2-renforcé et P5 de Claude. Les échecs P1, P2, P5 de ton tableau y sont déjà corrigés.
2. Lance chaque lot avec TZ=UTC devant la commande (TZ=UTC ./gradlew ...). Sur la machine de Claude (UTC), HealthPlatformStoreTest passe 25/25 ; tes échecs « dashboardProjection null » viennent très probablement du fuseau Europe/Paris, comme tu l'avais toi-même relevé pour HealthLongHistoryRecipeTest. Note séparément tout test qui échoue uniquement hors UTC : c'est un défaut à documenter, pas un bloquant de l'APK.
3. Refais le lot Health sur la nouvelle base, puis continue les lots suivants (Outdoor, Planning, Training, Ambition, Assistant, Goal, Program, Reste) en publiant toutes les 30 minutes.

Le reste de la mission ne change pas (code produit uniquement, aucun test modifié, mêmes interdits).
