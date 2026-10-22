import com.programmesport.experience.today.DayActions
fun main() {
    var cases=0
    for (planned in listOf(null,"Course prévue")) {
        for (live in listOf(false,true)) {
            for (computing in listOf(false,true)) {
                val result=DayActions.available(planned,live,computing)
                if(live || computing) check(result==null)
                else {
                    check(result!=null)
                    check(result.plannedFr==planned)
                    check(result.labelFr==if(planned==null)"Choisir une séance" else "Changer ma séance")
                    check(result.sheetTitleFr==result.labelFr)
                }
                cases++
            }
        }
    }
    println("$cases combinaisons Kotlin autonomes réussies ; source DayActions réelle ; ni JUnit ni Android.")
}
