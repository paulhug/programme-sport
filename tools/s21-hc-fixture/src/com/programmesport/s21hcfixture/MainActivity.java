package com.programmesport.s21hcfixture;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.health.connect.HealthConnectManager;
import android.health.connect.HealthConnectException;
import android.health.connect.InsertRecordsResponse;
import android.health.connect.HealthPermissions;
import android.health.connect.datatypes.*;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.units.*;
import android.os.*;
import android.widget.*;
import java.time.*;
import java.util.*;

/** Isolated synthetic writer. No read, delete, network, production activity or signing API. */
public final class MainActivity extends Activity {
    static final String ACTION="com.programmesport.s21hcfixture.TEST_S21";
    static final String[] RIGHTS={HealthPermissions.WRITE_STEPS,HealthPermissions.WRITE_DISTANCE,
        HealthPermissions.WRITE_ACTIVE_CALORIES_BURNED,HealthPermissions.WRITE_TOTAL_CALORIES_BURNED,HealthPermissions.WRITE_HEART_RATE,HealthPermissions.WRITE_WEIGHT};
    private TextView status;
    private boolean admitted;
    private boolean fullYear;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        admitted=guardDevice() && getIntent()!=null && ACTION.equals(getIntent().getAction()) &&
            getIntent().getBooleanExtra("testS21",false) && getComponentName().equals(getIntent().getComponent());
        fullYear=admitted && getIntent().getBooleanExtra("fullYear",false);
        if(admitted)getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(32,40,32,24);
        setContentView(layout);
        TextView title=new TextView(this);title.setText("Historique fictif S21 — outil de banc");title.setTextSize(23);layout.addView(title);
        TextView info=new TextView(this);info.setText((fullYear?"Mode année complète explicitement demandé : 365 jours.":"Mode pilote par défaut : quatre jours récents, puis arrêt.")+" Les 53 pesées sont écrites d’abord. Intervalles de cinq minutes du plus récent au plus ancien, fréquence cardiaque à la minute. Source SYNTHETIC distincte. Garder cet écran ouvert. Visibilité dans Samsung Health non attestée.");layout.addView(info);
        status=new TextView(this);status.setTextSize(19);layout.addView(status);
        Button permissions=new Button(this);permissions.setText("Ouvrir les autorisations système");layout.addView(permissions);
        permissions.setOnClickListener(v->{
            if(!admitted || !guardDevice()){show("APPAREIL_REFUSE");return;}
            try {startActivity(new Intent(HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS)
                .putExtra(Intent.EXTRA_PACKAGE_NAME,getPackageName()));}
            catch(android.content.ActivityNotFoundException e){show("ECRAN_AUTORISATIONS_ABSENT");}
        });
        Button start=new Button(this);start.setText("Créer / reprendre les données fictives");layout.addView(start);
        start.setOnClickListener(v->{if(admitted && guardDevice())Engine.start(this);else show("APPAREIL_REFUSE");});
        Button pause=new Button(this);pause.setText("Suspendre après le lot en cours");layout.addView(pause);
        pause.setOnClickListener(v->{Engine.pause();show("PAUSE_DEMANDEE");});
        permissions.setEnabled(admitted);start.setEnabled(admitted);pause.setEnabled(admitted);
        show(admitted ? "PRET — autoriser uniquement les six écritures de cet outil" : "APPAREIL_REFUSE");
    }
    @Override protected void onStart(){super.onStart();if(admitted){Engine.view=this;Engine.render();}}
    @Override protected void onStop(){Engine.pause();if(Engine.view==this)Engine.view=null;super.onStop();}
    void show(String code){status.setText(code);}
    static boolean guardDevice(){
        String fingerprint=Build.FINGERPRINT.toLowerCase(Locale.ROOT);
        return Build.VERSION.SDK_INT>=34 && "SM-G996B".equals(Build.MODEL) &&
            "samsung".equalsIgnoreCase(Build.MANUFACTURER) &&
            !Arrays.asList("goldfish","ranchu","cutf_cvm").contains(Build.HARDWARE) &&
            !fingerprint.contains("generic") && !fingerprint.contains("emulator") && !fingerprint.contains("sdk_gphone");
    }
    static boolean rights(android.content.Context context){for(String p:RIGHTS)if(context.checkSelfPermission(p)!=PackageManager.PERMISSION_GRANTED)return false;return true;}

    static final class Engine {
        static final long INTERVALS=365L*24*12, TOTAL=INTERVALS*5+53, PILOT=53L+4*5*288;
        static final int BATCH=500;
        static final Handler MAIN=new Handler(Looper.getMainLooper());
        static MainActivity view;
        static android.content.Context app;
        static SharedPreferences state;
        static HealthConnectManager hc;
        static boolean running,inFlight;
        static long end,next;
        static boolean fullYear;
        static long limit=PILOT;
        static ZoneId zone;
        static String code="PRET";
        static int rateFailures;
        static void render(){if(view!=null)view.show(code+"\nMode : "+(fullYear?"365 jours":"pilote quatre jours")+
            "\nBorne fictive UTC : "+(end==0?"non créée":Instant.ofEpochSecond(end).toString())+
            "\nAncre --end-epoch : "+end+" ; zone : "+(zone==null?"non créée":zone.getId())+
            "\nProgression du mode : "+Math.min(next,limit)+" / "+limit+"\nValidés dans le jeu : "+next+" / "+TOTAL); }
        static void stop(String value){running=false;code=value;render();}
        static void pause(){running=false;if(inFlight)code="PAUSE_APRES_LOT";else code="SUSPENDU";render();}
        static void start(MainActivity activity){
            if(running || inFlight){render();return;}
            if(!guardDevice()){stop("APPAREIL_REFUSE");return;}
            fullYear=activity.fullYear;limit=fullYear?TOTAL:PILOT;
            app=activity.getApplicationContext();
            if(!rights(app)){stop("AUTORISATIONS_REQUISES");return;}
            hc=app.getSystemService(HealthConnectManager.class);
            if(hc==null){stop("SERVICE_HC_ABSENT");return;}
            state=app.getSharedPreferences("synthetic_s21_v1",MODE_PRIVATE);
            try {
                if(!state.contains("end")) {
                    if(state.getAll().size()!=0){stop("CHECKPOINT_INVALIDE");return;}
                    long anchor=Instant.now().getEpochSecond()/300*300;
                    if(!state.edit().putLong("end",anchor).putLong("next",0).putString("zone",ZoneId.systemDefault().getId()).putInt("schema",3).putString("order","weights-recent-v3").commit()){
                        stop("CHECKPOINT_ECRITURE_ECHOUEE");return;}
                }
                end=state.getLong("end",0);next=state.getLong("next",-1);zone=ZoneId.of(state.getString("zone",""));
                if(end<=365L*86400 || end%300!=0 || end>Instant.now().getEpochSecond()){
                    stop("HORLOGE_OU_CHECKPOINT_INVALIDE");return;}
                int schema=state.getInt("schema",0);
                if(schema==2 && "weights-recent-v2".equals(state.getString("order","")) && next>=0 && next<=INTERVALS*4+53) {
                    // Add the sixth family by replaying known IDs/version1; no clearing or new anchor.
                    if(!state.edit().putInt("schema",3).putString("order","weights-recent-v3").putLong("next",0).commit()){
                        stop("CHECKPOINT_ECRITURE_ECHOUEE");return;}
                    next=0;
                } else if(schema!=3 || !"weights-recent-v3".equals(state.getString("order","")) || next<0 || next>TOTAL){
                    stop("CHECKPOINT_INVALIDE");return;}
            } catch(RuntimeException e){stop("CHECKPOINT_INVALIDE");return;}
            running=true;rateFailures=0;code="ECRITURE_EN_COURS";render();send();
        }
        static Metadata metadata(String type,long second){
            return new Metadata.Builder().setClientRecordId("SYNTHETIC-S21-HC-v1-"+type+"-"+second)
                .setClientRecordVersion(1).setRecordingMethod(Metadata.RECORDING_METHOD_MANUAL_ENTRY)
                .setDevice(new Device.Builder().setManufacturer("SYNTHETIC").setModel("BANC-S21-FICTIF-v1")
                    .setType(Device.DEVICE_TYPE_UNKNOWN).build()).build();
        }
        static Record record(long ordinal){
            long beginning=end-365L*86400;
            if(ordinal<53){
                long week=ordinal;Instant at=Instant.ofEpochSecond(beginning+week*7*86400+9*3600);
                return new WeightRecord.Builder(metadata("weight",at.getEpochSecond()),at,Mass.fromGrams(72000+(week%7)*150))
                    .setZoneOffset(zone.getRules().getOffset(at)).build();
            }
            long intervalOrdinal=ordinal-53;
            long slot=INTERVALS-1-intervalOrdinal/5;int kind=(int)(intervalOrdinal%5);
            Instant a=Instant.ofEpochSecond(beginning+slot*300),b=a.plusSeconds(300);
            ZoneOffset za=zone.getRules().getOffset(a),zb=zone.getRules().getOffset(b);
            int hour=a.atZone(zone).getHour();long steps=hour>=7 && hour<23 ? 15+slot%35 : 0;
            if(kind==0)return new StepsRecord.Builder(metadata("steps",a.getEpochSecond()),a,b,steps).setStartZoneOffset(za).setEndZoneOffset(zb).build();
            if(kind==1)return new DistanceRecord.Builder(metadata("distance",a.getEpochSecond()),a,b,Length.fromMeters(steps*0.72)).setStartZoneOffset(za).setEndZoneOffset(zb).build();
            if(kind==2)return new ActiveCaloriesBurnedRecord.Builder(metadata("active-calories",a.getEpochSecond()),a,b,Energy.fromCalories(steps*45.0)).setStartZoneOffset(za).setEndZoneOffset(zb).build();
            if(kind==3)return new TotalCaloriesBurnedRecord.Builder(metadata("total-calories",a.getEpochSecond()),a,b,
                Energy.fromCalories(steps*45.0+5200.0)).setStartZoneOffset(za).setEndZoneOffset(zb).build();
            List<HeartRateRecord.HeartRateSample> samples=new ArrayList<>();
            for(int minute=0;minute<5;minute++)samples.add(new HeartRateRecord.HeartRateSample(58+(slot+minute)%13+(steps>35?12:0),a.plusSeconds(minute*60L)));
            return new HeartRateRecord.Builder(metadata("heart-rate",a.getEpochSecond()),a,b,samples).setStartZoneOffset(za).setEndZoneOffset(zb).build();
        }
        static void send(){
            if(!running || inFlight)return;
            if(!guardDevice()){stop("APPAREIL_REFUSE");return;}
            if(!rights(app)){stop("AUTORISATION_RETIREE");return;}
            if(end>Instant.now().getEpochSecond()){stop("HORLOGE_INCOHERENTE");return;}
            if(next>=limit){stop(fullYear?"ANNEE_TERMINEE":"PILOTE_TERMINE — arrêt ; observer Health Connect et Samsung Health avant toute extension");return;}
            final long before=next,after=Math.min(limit,before+BATCH);
            final List<Record> records=new ArrayList<>();
            try {for(long i=before;i<after;i++)records.add(record(i));}
            catch(RuntimeException e){stop("GENERATION_INVALIDE");return;}
            inFlight=true;
            try {hc.insertRecords(records,app.getMainExecutor(),new OutcomeReceiver<InsertRecordsResponse,HealthConnectException>(){
                @Override public void onResult(InsertRecordsResponse response){
                    inFlight=false;
                    if(!state.edit().putLong("next",after).commit()){stop("CHECKPOINT_ECRITURE_ECHOUEE");return;}
                    next=after;rateFailures=0;code=running?"ECRITURE_EN_COURS":"SUSPENDU";render();
                    if(running)MAIN.postDelayed(Engine::send,300);
                }
                @Override public void onError(HealthConnectException e){inFlight=false;failure(e.getErrorCode());}
            });} catch(SecurityException e){inFlight=false;stop("AUTORISATION_RETIREE");}
            catch(RuntimeException e){inFlight=false;stop("APPEL_HC_ECHOUE");}
        }
        static void failure(int error){
            if(error==HealthConnectException.ERROR_RATE_LIMIT_EXCEEDED && running){
                if(++rateFailures>6){stop("QUOTA_HC — reprendre plus tard");return;}
                code="QUOTA_HC — attente avant reprise";render();
                MAIN.postDelayed(Engine::send,Math.min(120000L,15000L*(1L<<Math.min(rateFailures-1,3))));return;
            }
            if(error==HealthConnectException.ERROR_SECURITY)stop("AUTORISATION_RETIREE");
            else if(error==HealthConnectException.ERROR_INVALID_ARGUMENT)stop("DONNEE_REFUSEE");
            else if(error==HealthConnectException.ERROR_UNSUPPORTED_OPERATION)stop("OPERATION_NON_DISPONIBLE");
            else if(error==HealthConnectException.ERROR_IO)stop("STOCKAGE_HC_INDISPONIBLE");
            else stop("ERREUR_HC — lot non validé, reprise possible");
        }
    }
}
