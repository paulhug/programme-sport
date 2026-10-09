package android.os
/** Stub de vérification de types (horloge monotone Android). */
object SystemClock { fun elapsedRealtime(): Long = System.nanoTime() / 1_000_000 }
