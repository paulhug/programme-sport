package org.robolectric
/** Banc desktop : JUnit ordinaire à la place de Robolectric (aucune API Android n'est exercée par ces parcours). */
class RobolectricTestRunner(k: Class<*>) : org.junit.runners.BlockJUnit4ClassRunner(k)
