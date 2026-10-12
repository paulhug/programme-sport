package androidx.lifecycle
abstract class Lifecycle {
    abstract fun addObserver(observer: LifecycleObserver)
    abstract fun removeObserver(observer: LifecycleObserver)
    /** Hors Android le banc n'est jamais au premier plan, sauf [BenchForegroundLifecycle]. */
    open val currentState: State get() = State.CREATED
    enum class Event { ON_CREATE, ON_START, ON_RESUME, ON_PAUSE, ON_STOP, ON_DESTROY, ON_ANY }
    enum class State { DESTROYED, INITIALIZED, CREATED, STARTED, RESUMED; fun isAtLeast(state: State) = compareTo(state) >= 0 }
}
interface LifecycleObserver
fun interface LifecycleEventObserver : LifecycleObserver { fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) }
interface LifecycleOwner { val lifecycle: Lifecycle }
/** Cycle de vie « au premier plan » réservé aux rendus à horloge manuelle (les minuteurs d'affichage y avancent image par image). */
abstract class BenchForegroundLifecycle : Lifecycle() { override val currentState: State get() = State.RESUMED }
/**
 * Stub : jamais au premier plan hors Android (bancs desktop), donc le bloc ne s'exécute pas — sauf pour
 * [BenchForegroundLifecycle], qu'utilisent seulement les rendus dont l'horloge avance à la main.
 */
suspend fun Lifecycle.repeatOnLifecycle(state: Lifecycle.State, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    if (this is BenchForegroundLifecycle) kotlinx.coroutines.coroutineScope { block() }
}
