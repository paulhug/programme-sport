package androidx.lifecycle.compose
import androidx.compose.runtime.staticCompositionLocalOf
/** Propriétaire par défaut des bancs desktop : jamais au premier plan. */
val LocalLifecycleOwner = staticCompositionLocalOf<androidx.lifecycle.LifecycleOwner> {
    object : androidx.lifecycle.LifecycleOwner {
        override val lifecycle = object : androidx.lifecycle.Lifecycle() {
            override fun addObserver(observer: androidx.lifecycle.LifecycleObserver) {}
            override fun removeObserver(observer: androidx.lifecycle.LifecycleObserver) {}
        }
    }
}
