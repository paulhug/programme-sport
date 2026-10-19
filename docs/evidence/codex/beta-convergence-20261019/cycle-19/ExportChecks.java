import com.programmesport.outing.*;
import java.util.List;
public class ExportChecks {
 public static void main(String[] args) {
  var a=new GpsSample(45.0,6.0,0L,4.0,null,SampleUse.ACCEPTED);
  var b=new GpsSample(45.001,6.0,1000L,4.0,null,SampleUse.STILL);
  var api=RecordedTraceExport.INSTANCE;
  if(api.exportable(List.of(a),List.of()))throw new AssertionError("Point isolé exportable");
  boolean refused=false;try{api.prepare("synthetic",0,List.of(a),List.of(),null);}catch(RecordedTraceExport.Refused e){refused=true;}
  if(!refused)throw new AssertionError("Refus absent");
  var file=api.prepare("synthetic",0,List.of(a,b),List.of(),null);
  if(!file.getXml().equals(HistoricalRecordedGpx.INSTANCE.write(List.of(a,b),List.of())))throw new AssertionError("XML différent");
  if(!file.getZoneId().equals("UTC") || !file.getName().contains("UTC"))throw new AssertionError("Fuseau inventé");
  if(!file.getName().equals(api.fileName("synthetic",0,null)) || file.getName().equals(api.fileName("other",0,null)))throw new AssertionError("Identité du nom");
  System.out.println("Export pur : point isolé refusé ; XML historique identique ; UTC explicite ; nom stable et identité distincte. Quatre contrôles réussis, sans SAF/stockage/Android.");
 }
}
