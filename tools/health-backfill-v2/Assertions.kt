package portable
@Target(AnnotationTarget.FUNCTION) @Retention(AnnotationRetention.RUNTIME) annotation class Test
object Assertions {
 fun assertTrue(message: String, value: Boolean) { check(value) { message } }
 fun assertFalse(message: String, value: Boolean) { check(!value) { message } }
 fun assertNull(message: String, value: Any?) { check(value==null) { message } }
 fun assertEquals(message: String, expected: Any?, actual: Any?) { try { assertEquals(expected,actual) } catch(t:IllegalStateException) { error(message+": "+t.message) } }

 fun assertTrue(value: Boolean) { check(value) { "assertTrue" } }
 fun assertFalse(value: Boolean) { check(!value) { "assertFalse" } }
 fun assertNull(value: Any?) { check(value == null) { "assertNull: $value" } }
 fun assertEquals(expected: Any?, actual: Any?) { check(if(expected is Number && actual is Number) expected.toDouble()==actual.toDouble() else expected==actual) { "expected=$expected actual=$actual" } }
 fun assertNotEquals(expected: Any?, actual: Any?) { check(expected!=actual) { "assertNotEquals" } }
}
