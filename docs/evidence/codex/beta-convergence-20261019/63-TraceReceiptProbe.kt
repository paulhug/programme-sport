import com.programmesport.outing.*
import com.programmesport.experience.outdoor.TraceBackupWords
fun main() {
    val trace=OutdoorTraceRestoreResult("synthetic",true,RestoredTraceAssociation.NONE)
    check(TraceBackupWords.restored(trace).contains("Elle n'est pas ajoutée au journal"))
    check(TraceBackupWords.restored(trace.copy(association=RestoredTraceAssociation.LINKED,activityId="a")).contains("de nouveau reliée"))
    check(TraceBackupWords.restored(trace.copy(association=RestoredTraceAssociation.REMOVED,activityId="a")).contains("elle n'y revient pas"))
    RestoredTraceAssociation.entries.forEach {check(TraceBackupWords.restored(trace.copy(inserted=false,association=it)).contains("rien n'a été ajouté"))}
    check(OutdoorTraceProblem.entries.map {TraceBackupWords.failure(it,false)}.distinct().size==5)
    check(TraceBackupWords.failure(OutdoorTraceProblem.TOO_LARGE,true).contains("rien n'a été écrit"))
    check(TraceBackupWords.failure(null,false).contains("non confirmée"))
    var written=false
    check(runCatching {requireSameOutdoorPublication("before","after");written=true}.exceptionOrNull() is OutdoorPublicationChanged)
    check(!written)
    requireSameOutdoorPublication("same","same")
    println("12 contrôles Kotlin autonomes réussis ; aucun test JUnit, Android, chiffrement ou Room exécuté.")
}
