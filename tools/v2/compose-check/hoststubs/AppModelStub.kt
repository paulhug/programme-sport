package com.programmesport.adaptive
/**
 * Signatures exactes (corps vides) des membres d'app-ui qu'utilise l'hôte Entraînement 2027
 * (`Training2027Host.kt`) : AppModel, Snapshot, éditeur d'adaptation, contrôles de contexte.
 * Vérification de types seulement — jamais exécuté.
 */
import androidx.compose.runtime.Composable
import com.programmesport.*

class AppModel {
    val pack: Pack get() = error("stub")
    val state: kotlinx.coroutines.flow.StateFlow<Snapshot> get() = error("stub")
    fun action(kind: ActionKind, result: SetResult? = null, target: String? = null, sessionId: String? = null, onSaved: () -> Unit = {}) {}
    fun undoLiveEdit(session: Session, onError: (String) -> Unit = {}) {}
    fun boot(): String = "0"
    fun save(kind: String, id: String, json: String, at: Long = System.currentTimeMillis(), onSaved: () -> Unit = {}) {}
}
data class Snapshot(val entries: List<Entry> = emptyList(), val loaded: Boolean = false) {
    val tests: List<TestResult> get() = emptyList()
    val live: Session? get() = null
    fun input(pack: Pack): Input = error("stub")
    val pain: List<Pain> get() = emptyList()
    val equipment: List<Equipment> get() = emptyList()
    val sessions: List<Session> get() = emptyList()
    val goals: List<Goal> get() = emptyList()
    val goalPrograms: List<GoalProgram> get() = emptyList()
    val observations: List<Observation> get() = emptyList()
    val activities: List<Activity> get() = emptyList()
}
@Composable internal fun SessionContextControls(vm: AppModel, session: Session, busy: Boolean) {}
@Composable fun LiveSessionEditor(vm: AppModel, session: Session, initialKind: PlanEditKind = PlanEditKind.REPLACE, initialTarget: String? = null, isCurrent: () -> Boolean = { true }, dismiss: () -> Unit) {}
data class Computed<T>(val value: T? = null, val error: String? = null)
@Composable fun <T> computed(vararg keys: Any?, calculate: () -> T): Computed<T> = Computed()
@Composable fun RunningGoalForm(old: Goal?, protocol: TestProtocol, dismiss: () -> Unit, save: (Goal) -> Unit) {}
@Composable fun ExerciseGoalForm(old: Goal?, pack: Pack, inventory: List<Equipment>, dismiss: () -> Unit, save: (Goal) -> Unit) {}
@Composable fun ExerciseGoalForm(old: Goal?, seed: ExerciseGoalSpec?, pack: Pack, inventory: List<Equipment>, dismiss: () -> Unit, save: (Goal) -> Unit) {}
