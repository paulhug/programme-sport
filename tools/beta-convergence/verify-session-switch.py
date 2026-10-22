from pathlib import Path
import subprocess,sys,os
r=Path.cwd();out=Path(sys.argv[1]);out.mkdir(exist_ok=True)
s=(r/'tools/beta-convergence/verify-on-demand-words.py').read_text();s=s[:s.index('with (out/\'compile.txt\')')];s=s.replace('r=Path(__file__).resolve().parents[2]','r=Path.cwd()')
sys.argv=['check','--gradle-home',os.environ['PROGRAMME_GRADLE_HOME'],'--java',os.environ.get('PROGRAMME_JAVA','java'),'--out',str(out)];exec(s)
(out/'OpaquePreview.kt').write_text('''package com.programmesport.experience.training
class PlanPreviewScene(val titleFr:String,val minutes:Int,val know:OnDemandLines2027?)
object PlanPreviews { fun blocksFr(s:PlanPreviewScene):List<String> = error("Hors banc")
fun highlightsFr(s:PlanPreviewScene):List<String> = error("Hors banc") }
''')
(out/'Main.kt').write_text('''import com.programmesport.experience.training.*
fun main() {
 val swim=SwitchSport(SwitchOption("swim","Natation"),listOf(SwitchOption("SWIM","Endurance")),listOf(20,45),confirmation=SwitchConfirmation(OnDemandConfirmation2027.SUPERVISED_POOL,"Piscine surveillée","Confirmez"))
 val bike=swim.copy(option=SwitchOption("bike","Vélo"),confirmation=SwitchConfirmation(OnDemandConfirmation2027.INDOOR_BIKE,"Vélo intérieur","Confirmez"))
 val strength=SwitchSport(SwitchOption("strength","Musculation"),listOf(SwitchOption("FULL_BODY","Full Body")),listOf(20,45),equipment=SwitchEquipment(emptyList(),listOf(SwitchOption("dumbbell","Haltères"))))
 val sports=listOf(swim,bike,strength)
 var count=0
 fun pass(name:String,block:()->Unit){block();count++;println("OK "+name)}
 pass("natation : choix seul ne confirme jamais") {
  val c=SessionSwitch.pickSport(sports,"swim");check(c.confirmed==null);check(SessionSwitch.step(sports,c)==SwitchStep.CONFIRM)
  check(SessionSwitch.on(sports,c,SwitchIntent.Continue,false)==c)
  val confirmed=SessionSwitch.on(sports,c,SwitchIntent.Continue,true)!!;check(confirmed.confirmed==true)
  check(SessionSwitch.step(sports,confirmed)==SwitchStep.DURATION)
 }
 pass("vélo : présélection hôte n'est pas une réponse du réducteur") {
  val c=SessionSwitch.pickSport(sports,"bike");check(c.confirmed==null)
  check(SessionSwitch.scene(sports,c,null,null,true).confirm!!.checked)
  check(SessionSwitch.step(sports,c)==SwitchStep.CONFIRM)
 }
 pass("confirmation ne sélectionne pas de matériel") {
  val c=SessionSwitch.on(sports,SessionSwitch.pickSport(sports,"swim"),SwitchIntent.Continue,true)!!
  check(c.equipment==null && c.onSite.isEmpty())
 }
 pass("matériel sur place exige une validation distincte") {
  val c=SessionSwitch.pickMinutes(SessionSwitch.pickSport(sports,"strength"),45)
  val selecting=SessionSwitch.pickEquipment(c,SessionSwitch.ON_SITE_ID)
  val selected=SessionSwitch.toggleOnSite(selecting,"dumbbell")
  check(!selected.onSiteDone);check(SessionSwitch.step(sports,selected)==SwitchStep.EQUIPMENT)
  val done=SessionSwitch.on(sports,selected,SwitchIntent.Continue)!!
  check(done.onSiteDone && SessionSwitch.step(sports,done)==SwitchStep.PROPOSAL)
 }
 pass("retour et changement de sport retirent la preuve ponctuelle") {
  val confirmed=SessionSwitch.on(sports,SessionSwitch.pickSport(sports,"swim"),SwitchIntent.Continue,true)!!
  check(SessionSwitch.back(sports,confirmed)!!.confirmed==null)
  check(SessionSwitch.pickSport(sports,"bike").confirmed==null)
 }
 pass("garder la séance et fermer n'inventent pas de proposition") {
  val scene=SessionSwitch.scene(sports,SwitchChoice(),null,"Séance conservée")
  check(scene.keepFr!!.contains("Séance conservée"));check(!scene.canStart)
 }
 println("$count contre-épreuves du vrai réducteur Claude réussies. Catalogue synthétique de test ; moteur, contrôleur Android et stockage non exécutés.")
}
''')
paths=[out/'Types.kt',out/'OpaquePreview.kt',out/'Main.kt',r/'tools/health-backfill-v2/Assertions.kt']+[r/x for x in ['experience-2027/src/main/kotlin/com/programmesport/experience/training/OnDemandWords.kt','experience-2027/src/main/kotlin/com/programmesport/experience/training/SessionSwitch.kt','experience-2027/src/main/kotlin/com/programmesport/experience/today/DayActions.kt','experience-2027/src/main/kotlin/com/programmesport/experience/journal/ActivityDurations.kt','experience-2027/src/main/kotlin/com/programmesport/experience/journal/SportNames.kt']]
with (out/'compile.txt').open('w') as log:subprocess.run(cmd[:cmd.index('-d')]+['-d',str(out/'checks.jar')]+list(map(str,paths)),stdout=log,stderr=subprocess.STDOUT,check=True)
p=subprocess.run([a.java,'-cp',str(out/'checks.jar')+':'+str(stdlib),'MainKt'],text=True,capture_output=True);(out/'results.txt').write_text(p.stdout+p.stderr);print(p.stdout+p.stderr);p.check_returncode()
