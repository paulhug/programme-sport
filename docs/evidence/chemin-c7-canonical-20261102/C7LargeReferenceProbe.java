import com.programmesport.*;
import com.programmesport.chemin.*;
import com.programmesport.chemin.c4.*;
import com.programmesport.chemin.c6.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class C7LargeReferenceProbe {
  public static void main(String[] args) {
    Pack pack = ContentPack.INSTANCE.load(); long at=1800000000000L;
    List<Entry> heads=new ArrayList<>(); long payloadBytes=0;
    for(int i=0;i<5000;i++) {
      String entity="SYNTHETIC-weight-"+i;
      Source source=new Source(Origin.MANUAL,"SYNTHETIC declaration",entity,at-10000-i,SourceDataDomain.USER_FILE);
      Observation observation=new Observation(entity,"weight",75.0,"kg",at-10000-i,"UTC",source,"SYNTHETIC "+"x".repeat(200));
      String payload=Codec.INSTANCE.getJson().encodeToString(Observation.Companion.serializer(),observation);
      payloadBytes+=payload.getBytes(StandardCharsets.UTF_8).length;
      heads.add(new Entry(UUID.nameUUIDFromBytes(entity.getBytes(StandardCharsets.UTF_8)).toString(),entity,"observation",observation.getAt(),observation.getAt(),"UTC",payload,null,false,"manual",null,Versions.DB));
    }
    List<String> issues=Journal.INSTANCE.validate(heads,()->kotlin.Unit.INSTANCE);
    if(!issues.isEmpty()) throw new AssertionError(issues);
    PathFacts facts=AmbitionAdoption.INSTANCE.facts(pack,heads,at);
    AmbitionSpec ambition=AmbitionUnderstanding.INSTANCE.understand("Je veux tenir un dead hang de 60 secondes en pronation.");
    PathProject project=CheminProjector.INSTANCE.project(ambition,facts,Collections.emptyMap());
    Goal goal=AmbitionAdoption.INSTANCE.goal(project,0,at);
    System.out.println("heads="+heads.size()+" canonicalPayloadBytes="+payloadBytes+" legacyGoalReadable="+goal.getName().equals(ambition.getPhrase()));
    HeldPathDecision decision=new HeldPathDecision("SYNTHETIC-decision","SYNTHETIC-proposal",PathDecision.ADOPT,at,facts.getCanonicalRevision(),AmbitionProtocols.INSTANCE.packFingerprint(pack),"SYNTHETIC explicit adoption",Collections.emptyList());
    try { HeldPathCodec.INSTANCE.capture(project,facts.getJournal(),pack,at,decision); System.out.println("DURABLE_CAPTURE=ACCEPTED"); }
    catch(IllegalArgumentException failure) { System.out.println("DURABLE_CAPTURE=REFUSED: "+failure.getMessage()); System.exit(3); }
  }
}
