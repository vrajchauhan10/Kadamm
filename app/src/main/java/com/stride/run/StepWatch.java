package com.stride.run;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Keeps listening to the step counter while Kadamm is closed, behind a minimised notification.
 *
 * Some phones' counters (vivo's, for one) only report when a step is taken, so a short reading every 15 minutes
 * while you sit gets nothing and the day's count stands still. Listening all the time is the only way to see every step.
 *
 * It also starts automatic sessions, from steps really taken: {@link #WALK_STEPS} within {@link #WINDOW_MS}. The
 * session is back-dated to the first of them, so none are lost. Android's "walking" events alone never start one.
 */
public class StepWatch extends Service implements SensorEventListener {
    private static final String CHANNEL="kadamm_watch";
    private static final int NOTIFICATION=8;
    /** 30 steps in 30 seconds (60 a minute) is walking; a car's vibration ticks slower than that. */
    static final int WALK_STEPS=30;
    static final long WINDOW_MS=30000L;
    private static final long SAVE_EVERY_MS=5000L,NOTIFY_EVERY_MS=30000L;
    static volatile boolean running=false;

    private SensorManager sensors;private Handler handler;private PowerManager.WakeLock wake;
    private Sensor counter,motion;private long savedAt,notifiedAt,wokeAt,shownSteps=-1;private float raw=-1;private boolean savePending;
    /** Step events in the window: {time (elapsed ms), counter after it, counter before it}. */
    private final ArrayDeque<long[]> events=new ArrayDeque<>();

    static boolean wanted(Context c){return DaySteps.ready(c)&&(AutoTrack.enabled(c)||AutoTrack.s(c).getBoolean("liveCount",true));}
    /** Starts or stops it to match the settings. Safe to call often. */
    static void sync(Context context){
        Context c=context.getApplicationContext();Intent i=new Intent(c,StepWatch.class);
        if(!wanted(c)){if(running)c.stopService(i);return;}
        if(running)return;
        // Android may refuse a start from the background; the next app open, walking event or 15-minute job tries again.
        try{if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}catch(Exception e){android.util.Log.w("KadammWatch","start refused: "+e.getMessage());}
    }

    private final TriggerEventListener moved=new TriggerEventListener(){@Override public void onTrigger(TriggerEvent e){
        // The phone started moving while asleep: stay awake briefly so steps are seen now, not when the screen next turns on.
        long now=SystemClock.elapsedRealtime();
        if(now-wokeAt>90000L){wokeAt=now;try{wake.acquire(40000L);}catch(Exception ignored){}try{sensors.flush(StepWatch.this);}catch(Exception ignored){}}
        arm();
    }};
    private void arm(){try{if(motion!=null)sensors.requestTriggerSensor(moved,motion);}catch(Exception ignored){}}

    @Override public void onCreate(){
        super.onCreate();handler=new Handler(Looper.getMainLooper());sensors=(SensorManager)getSystemService(SENSOR_SERVICE);
        wake=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Kadamm:walkcheck");wake.setReferenceCounted(false);
        counter=sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);motion=sensors.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION);
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        try{if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION,notification(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH);else startForeground(NOTIFICATION,notification());}
        catch(Exception e){android.util.Log.w("KadammWatch","foreground refused: "+e.getMessage());stopSelf();return START_NOT_STICKY;}
        if(!wanted(this)||counter==null){stopSelf();return START_NOT_STICKY;}
        if(!running){running=sensors.registerListener(this,counter,SensorManager.SENSOR_DELAY_NORMAL);arm();android.util.Log.i("KadammWatch","listening "+running);}
        return START_STICKY;
    }
    @Override public void onDestroy(){
        running=false;handler.removeCallbacksAndMessages(null);sensors.unregisterListener(this);
        try{if(motion!=null)sensors.cancelTriggerSensor(moved,motion);}catch(Exception ignored){}
        if(wake.isHeld())wake.release();saveNow();super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onAccuracyChanged(Sensor s,int a){}

    @Override public void onSensorChanged(SensorEvent e){
        float before=raw;raw=e.values[0];
        // While a session records, the recorder saves the same counter itself.
        if(getSharedPreferences("stride_state",MODE_PRIVATE).getBoolean("active",false)&&RecorderService.running){events.clear();return;}
        long now=SystemClock.elapsedRealtime();
        if(now-savedAt>=SAVE_EVERY_MS)saveNow();else if(!savePending){savePending=true;handler.postDelayed(this::saveNow,SAVE_EVERY_MS);}
        // The first event after listening starts holds everything since boot, and a lower value means a restart: neither is a step.
        if(before<0||raw<before){events.clear();return;}
        if(raw>before)look(e.timestamp/1000000L,(long)before,(long)raw,now);
    }
    private void saveNow(){
        savePending=false;if(raw<0)return;savedAt=SystemClock.elapsedRealtime();DaySteps.ingest(this,raw);
        if(running&&savedAt-notifiedAt>=NOTIFY_EVERY_MS&&DaySteps.todayTotal(this)!=shownSteps){notifiedAt=savedAt;try{getSystemService(NotificationManager.class).notify(NOTIFICATION,notification());}catch(Exception ignored){}}
    }
    /** Starts a session once the last 30 seconds hold 30 steps. Sensor times are used, as events can arrive late in a batch. */
    private void look(long at,long before,long after,long now){
        if(at>now||now-at>3600000L)at=now;
        events.addLast(new long[]{at,after,before});
        while(!events.isEmpty()&&at-events.peekFirst()[0]>WINDOW_MS)events.pollFirst();
        long[] first=events.peekFirst();long steps=after-first[2];
        if(steps<WALK_STEPS||at-first[0]<8000L||now-at>15000L||!AutoTrack.mayStart(this))return;
        // Counters hold back the first steps of a walk and report them together; half a second each is when they were taken.
        long began=first[0]-Math.min(10000L,(first[1]-first[2])*500L);boolean run=steps*60000d/Math.max(1,at-began)>=150;
        events.clear();saveNow();
        AutoTrack.start(this,run?"Run":"Walk",first[2],now-began);
    }

    private Notification notification(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(CHANNEL,"Counting steps in the background",NotificationManager.IMPORTANCE_MIN);ch.setShowBadge(false);ch.setSound(null,null);ch.setDescription("Keeps the day's count moving and starts automatic sessions while Kadamm is closed");nm.createNotificationChannel(ch);}
        shownSteps=DaySteps.todayTotal(this);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_stat_kadamm).setContentTitle(String.format(Locale.US,"%,d steps today",shownSteps)).setContentText(AutoTrack.enabled(this)?"Auto-tracking is on":"Counting in the background")
            .setContentIntent(PendingIntent.getActivity(this,11,Reminders.launch(this),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build();
    }
}
