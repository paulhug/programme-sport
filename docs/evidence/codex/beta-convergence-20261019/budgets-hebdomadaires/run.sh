#!/usr/bin/env bash
# Banc autonome explicite ; ne lance ni Gradle produit ni Android/JUnit.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
evidence="$root/docs/evidence/codex/beta-convergence-20261019/budgets-hebdomadaires"
: "${KOTLIN_LIB:?Répertoire des bibliothèques Kotlin/Gradle requis}"
: "${JAVA_BIN:=java}"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
python3 "$evidence/prepare.py" "$root" "$out"
cp "$evidence/"*.kt "$out/"
classpath="$KOTLIN_LIB/kotlin-stdlib-2.3.21.jar:$KOTLIN_LIB/kotlinx-coroutines-core-jvm-1.10.2.jar"
"$JAVA_BIN" -cp "$KOTLIN_LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$classpath" -d "$out/classes" "$out/"*.kt \
 "$root/experience-2027/src/main/kotlin/com/programmesport/experience/planning/"*.kt \
 "$root/engine-core/src/main/kotlin/com/programmesport/WeeklyBudgets.kt" \
 "$root/app-ui/src/main/kotlin/com/programmesport/adaptive/WeeklyBudgetPersistence.kt" \
 "$root/experience-2027/src/test/kotlin/com/programmesport/experience/planning/WeeklyBudgetsTest.kt" \
 "$root/experience-2027/src/test/kotlin/com/programmesport/experience/planning/PlanningFixture.kt" \
 "$root/app-ui/src/test/kotlin/com/programmesport/adaptive/WeeklyBudgetPersistenceContractTest.kt"
"$JAVA_BIN" -cp "$out/classes:$classpath" com.programmesport.adaptive.MainKt
"$JAVA_BIN" -cp "$out/classes:$classpath" com.programmesport.adaptive.MethodsKt
