package com.programmesport.adaptive
fun main() {
    var count = 0
    listOf(com.programmesport.experience.planning.WeeklyBudgetsTest::class.java, WeeklyBudgetPersistenceContractTest::class.java).forEach { klass ->
        klass.declaredMethods.filter { it.isAnnotationPresent(org.junit.Test::class.java) }.sortedBy { it.name }.forEach { method ->
            try { method.invoke(klass.getDeclaredConstructor().newInstance()) }
            catch (e: java.lang.reflect.InvocationTargetException) { throw e.targetException }
            count++; println("OK ${klass.simpleName}.${method.name}")
        }
    }
    println("$count méthodes des sources de tests exécutées avec adaptateur autonome. Pas de moteur JUnit, Room, Compose ni Android.")
}
