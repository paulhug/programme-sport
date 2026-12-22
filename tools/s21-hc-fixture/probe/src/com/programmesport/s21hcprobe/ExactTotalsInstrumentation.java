package com.programmesport.s21hcprobe;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.Build;
import android.os.Bundle;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Passive only: reads an ALREADY published archive instance; never opens or unlocks it. */
public final class ExactTotalsInstrumentation extends Instrumentation {
    private Bundle arguments;
    private static final String OUTPUT="SYNTHETIC_S21_EXACT_TOTALS";
    private static final String TARGET="com.programmesport.adaptive.preview";
    private static final List<String> TYPES=Arrays.asList("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord");
    @Override public void onCreate(Bundle args){
        arguments=args==null?new Bundle():new Bundle(args);
        super.onCreate(args);start();
    }
    private boolean allowed(){
        String fp=Build.FINGERPRINT.toLowerCase(Locale.ROOT);
        return "true".equals(arguments.getString("testS21")) && Build.VERSION.SDK_INT>=34 &&
            "SM-G996B".equals(Build.MODEL) && "samsung".equalsIgnoreCase(Build.MANUFACTURER) &&
            !Arrays.asList("goldfish","ranchu","cutf_cvm").contains(Build.HARDWARE) &&
            !fp.contains("generic") && !fp.contains("emulator") && !fp.contains("sdk_gphone");
    }
    private void report(String status,String code,JSONArray rows){
        try {
            JSONObject result=new JSONObject().put("label",OUTPUT).put("status",status).put("code",code);
            if(rows!=null)result.put("source","health_connect").put("rows",rows);
            Bundle output=new Bundle();output.putString(OUTPUT,result.toString());
            finish("OK".equals(status)?Activity.RESULT_OK:Activity.RESULT_CANCELED,output);
        }catch(org.json.JSONException e){Bundle output=new Bundle();output.putString(OUTPUT,"{\"label\":\"SYNTHETIC_S21_EXACT_TOTALS\",\"status\":\"BLOCKED\",\"code\":\"SERIALIZATION_FAILED\"}");finish(Activity.RESULT_CANCELED,output);}
    }
    @Override public void onStart(){
        if(!allowed()){report("BLOCKED","S21_GUARD",null);return;}
        final LocalDate from,until;
        final ZoneId zone;
        try {
            String a=arguments.getString("from"),b=arguments.getString("until"),z=arguments.getString("zone");
            if(a==null || b==null || z==null || a.length()!=10 || b.length()!=10)throw new IllegalArgumentException();
            from=LocalDate.parse(a);until=LocalDate.parse(b);zone=ZoneId.of(z);
            long days=ChronoUnit.DAYS.between(from,until);
            if(days<1 || days>8)throw new IllegalArgumentException();
        }catch(RuntimeException e){report("BLOCKED","INVALID_BOUNDS",null);return;}
        try {
            if(!TARGET.equals(getTargetContext().getPackageName())){report("BLOCKED","TARGET_MISMATCH",null);return;}
            ClassLoader loader=getTargetContext().getClassLoader();
            Class<?> files=Class.forName("com.programmesport.healtharchive.HealthDataFiles",false,loader);
            Object singleton=files.getField("INSTANCE").get(null);
            Object flow=files.getMethod("getArchives").invoke(singleton);
            // Invoke the public interface; StateFlow's concrete implementation may be private.
            Method current=Class.forName("kotlinx.coroutines.flow.StateFlow",false,loader).getMethod("getValue");
            Object archive=current.invoke(flow);
            // Instrumentation may restart the process. Wait for normal UI initialization;
            // the operator opens Health manually. Never open/unlock an archive here.
            long deadline=android.os.SystemClock.elapsedRealtime()+45_000;
            while(archive==null && android.os.SystemClock.elapsedRealtime()<deadline) {
                android.os.SystemClock.sleep(150);
                archive=current.invoke(flow);
            }
            if(archive==null){report("BLOCKED","ARCHIVE_NOT_PUBLISHED_OPEN_HEALTH_MANUALLY",null);return;}
            Object result=archive.getClass().getMethod("healthConnectDailyTotals",LocalDate.class,LocalDate.class,ZoneId.class)
                .invoke(archive,from,until,zone);
            if(!(result instanceof List<?>)){report("BLOCKED","INVALID_RESPONSE",null);return;}
            Map<String,JSONObject> values=new HashMap<>();
            for(Object row:(List<?>)result){
                Class<?> dto=row.getClass();
                String type=(String)dto.getMethod("getType").invoke(row);
                if(!TYPES.contains(type))continue;
                String day=(String)dto.getMethod("getDay").invoke(row),rowZone=(String)dto.getMethod("getZone").invoke(row);
                LocalDate parsed=LocalDate.parse(day);
                if(parsed.isBefore(from) || !parsed.isBefore(until) || !ZoneId.of(rowZone).normalized().equals(zone.normalized())){
                    report("BLOCKED","INVALID_RESPONSE",null);return;}
                Object value=dto.getMethod("getValue").invoke(row);
                if(value!=null && (!(value instanceof Double) || !Double.isFinite((Double)value) || (Double)value<0)){
                    report("BLOCKED","INVALID_RESPONSE",null);return;}
                String unit=(String)dto.getMethod("getUnit").invoke(row),readAt=(String)dto.getMethod("getReadAt").invoke(row);
                String expected=type.equals("StepsRecord")?"count":type.equals("DistanceRecord")?"m":"kcal";
                if(!expected.equals(unit)){report("BLOCKED","INVALID_RESPONSE",null);return;}
                JSONObject item=new JSONObject().put("type",type).put("day",day).put("zone",rowZone)
                    .put("value",value==null?JSONObject.NULL:value).put("unit",unit).put("readAt",readAt==null?JSONObject.NULL:readAt)
                    .put("availability",value==null?"NULL":"VALUE");
                if(values.put(type+"|"+day,item)!=null){report("BLOCKED","INVALID_RESPONSE",null);return;}
            }
            JSONArray rows=new JSONArray();
            for(LocalDate day=from;day.isBefore(until);day=day.plusDays(1))for(String type:TYPES){
                JSONObject row=values.get(type+"|"+day);
                if(row==null)row=new JSONObject().put("type",type).put("day",day.toString()).put("zone",zone.getId())
                    .put("value",JSONObject.NULL).put("unit",type.equals("StepsRecord")?"count":type.equals("DistanceRecord")?"m":"kcal")
                    .put("readAt",JSONObject.NULL).put("availability","MISSING");
                rows.put(row);
            }
            report("OK","PASSIVE_CACHE_READ",rows);
        }catch(ReflectiveOperationException e){report("BLOCKED","TARGET_API_OR_READ_UNAVAILABLE",null);}
        catch(RuntimeException|org.json.JSONException e){report("BLOCKED","PASSIVE_READ_FAILED",null);}
    }
}
