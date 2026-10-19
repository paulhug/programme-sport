from pathlib import Path
import sys
src=Path(sys.argv[1])
out=Path(sys.argv[2]); out.mkdir(parents=True,exist_ok=True)
s=(src/'domain-model/src/main/kotlin/com/programmesport/Model.kt').read_text()
start=s.index('data class Settings('); end=s.index('\n)\n',start)+3
# Déclaration Settings réelle, sans annotation serialization. GeoPoint opaque : champ non exercé.
(out/'Settings.kt').write_text('package com.programmesport\nclass GeoPoint\n'+s[start:end])
# Types opaques des fonctions facts/availability non exercées ; aucune simulation de SportPlanner.
(out/'OpaqueTypes.kt').write_text('''package com.programmesport
object StructuredAvailability { data class WeeklyAvailability(val minutes: Map<Int,Int>) }
object SportPlanner {
 class DayPreference
 class ContradictoryOccurrence
 data class Slot(val startAt:Long)
 data class Proposal(val slot:Slot,val dayPreference:DayPreference?,val declaredDayBudgetMinutes:Int?)
 data class Plan(val proposals:List<Proposal>,val contradictions:List<ContradictoryOccurrence>)
}
''')
