package org.junit
/** Adaptateur de contre-épreuves autonomes, sans moteur JUnit. */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test
object Assert {
    fun assertEquals(expected: Any?, actual: Any?) { check(expected == actual) { "Attendu=$expected, obtenu=$actual" } }
    fun assertEquals(message: String, expected: Any?, actual: Any?) { check(expected == actual) { message + ": attendu=$expected, obtenu=$actual" } }
    fun assertTrue(value: Boolean) { check(value) }
    fun assertTrue(message: String, value: Boolean) { check(value) { message } }
    fun assertFalse(value: Boolean) { check(!value) }
    fun assertNull(value: Any?) { check(value == null) { "Valeur attendue absente : $value" } }
    fun fail(message: String): Nothing = error(message)
}
