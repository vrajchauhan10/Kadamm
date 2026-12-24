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
    private static final String CHANNEL="kadamm_watch",LOCK_CHANNEL="kadamm_lock_steps";
    private static final int NOTIFICATION=8;
    /** 30 steps in 30 seconds (60 a minute) is walking; a car's vibration ticks slower than that. */
    static final int WALK_STEPS=30;
    static final long WINDOW_MS=30000L;
    private static final long SAVE_EVERY_MS=5000L,NOTIFY_EVERY_MS=60000L;
    static volatile boolean running=false;private static volatile StepWatch live;
    /** Shows the day's steps as a card on the lock screen: vivo's row under the clock only takes apps signed by vivo. */
    static boolean lockCard(Context c){return AutoTrack.s(c).getBoolean("lockSteps",false);}

    private SensorManager sensors;private Handler handler;private PowerManager.WakeLock wake;
    private Sensor counter,motion;private long savedAt,notifiedAt,wokeAt,shownSteps=-1;private float raw=-1;private boolean savePending;
    /** Step events in the window: {time (elapsed ms), counter after it, counter before it}. */
    private final ArrayDeque<long[]> events=new ArrayDeque<>();

    static boolean wanted(Context c){return DaySteps.ready(c)&&(AutoTrack.enabled(c)||AutoTrack.s(c).getBoolean("liveCount",true));}
    /** Starts or stops it to match the settings. Safe to call often. */
    static void sync(Context context){
        Context c=context.getApplicationContext();Intent i=new Intent(c,StepWatch.class);
        if(!wanted(c)){if(running)c.stopService(i);return;}
        if(running){StepWatch w=live;if(w!=null)w.note(0);return;}
        // Swiped away today: don't start it again just to bring the card back (the step counter keeps counting on its own;
        // the 15-minute sync reads it). Auto-tracking needs it running, so with that on it comes back.
        if(hiddenToday(c)&&!AutoTrack.enabled(c))return;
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
    private static final String HIDDEN="com.stride.run.STEPS_HIDDEN";
    /** Swiped away: stays away until tomorrow (counting goes on without it). */
    private boolean hidden(){return hiddenToday(this);}
    static boolean hiddenToday(Context c){return DaySteps.todayKey().equals(c.getSharedPreferences(DaySteps.PREFS,MODE_PRIVATE).getString("noteHidden",""));}
    static void unhide(Context c){c.getSharedPreferences(DaySteps.PREFS,MODE_PRIVATE).edit().remove("noteHidden").apply();}
    private final android.content.BroadcastReceiver screen=new android.content.BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){note(0);}};
    private boolean screenOn;
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&HIDDEN.equals(i.getAction())){getSharedPreferences(DaySteps.PREFS,MODE_PRIVATE).edit().putString("noteHidden",DaySteps.todayKey()).apply();if(!running)stopSelf();return START_STICKY;}
        try{if(Build.VERSION.SDK_INT>=34)startForeground(NOTIFICATION,notification(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH);else startForeground(NOTIFICATION,notification());}
        catch(Exception e){android.util.Log.w("KadammWatch","foreground refused: "+e.getMessage());stopSelf();return START_NOT_STICKY;}
        if(!wanted(this)||counter==null){stopSelf();return START_NOT_STICKY;}
        // Restarted by Android after the card was swiped away today: take the card down again and stop until tomorrow.
        if(!running&&hidden()&&!AutoTrack.enabled(this)){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
        if(!running){running=sensors.registerListener(this,counter,SensorManager.SENSOR_DELAY_NORMAL);live=this;arm();
            if(!screenOn){screenOn=true;android.content.IntentFilter f=new android.content.IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);registerReceiver(screen,f);}android.util.Log.i("KadammWatch","listening "+running);}
        return START_STICKY;
    }
    @Override public void onDestroy(){
        running=false;live=null;if(screenOn)try{screenOn=false;unregisterReceiver(screen);}catch(Exception ignored){}
        handler.removeCallbacksAndMessages(null);sensors.unregisterListener(this);
        try{if(motion!=null)sensors.cancelTriggerSensor(moved,motion);}catch(Exception ignored){}
        if(wake.isHeld())wake.release();saveNow();super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onAccuracyChanged(Sensor s,int a){}

    @Override public void onSensorChanged(SensorEvent e){
        float before=raw;raw=e.values[0];
        // While a session records, the recorder saves the same counter itself.
        if(getSharedPreferences("stride_state",MODE_PRIVATE).getBoolean("active",false)&&RecorderService.running){events.clear();note(lockCard(this)?10000L:NOTIFY_EVERY_MS);return;}
        long now=SystemClock.elapsedRealtime();
        if(now-savedAt>=SAVE_EVERY_MS)saveNow();else if(!savePending){savePending=true;handler.postDelayed(this::saveNow,SAVE_EVERY_MS);}
        // The first event after listening starts holds everything since boot, and a lower value means a restart: neither is a step.
        if(before<0||raw<before){events.clear();return;}
        if(raw>before)look(e.timestamp/1000000L,(long)before,(long)raw,now);
    }
    private void saveNow(){
        savePending=false;if(raw<0)return;savedAt=SystemClock.elapsedRealtime();DaySteps.ingest(this,raw);
        note(lockCard(this)?5000L:NOTIFY_EVERY_MS);
    }
    /** Redraws the notification when its steps or its place changed, at most this often. */
    private void note(long every){
        long now=SystemClock.elapsedRealtime();if(!running||now-notifiedAt<every||hidden()||DaySteps.todayTotal(this)==shownSteps&&showCard()==shownCard)return;
        // With the screen off there is nobody to read it; the lock screen gets it when the screen comes on.
        if(lockCard(this)&&!getSystemService(PowerManager.class).isInteractive())return;
        notifiedAt=now;try{getSystemService(NotificationManager.class).notify(NOTIFICATION,notification());}catch(Exception ignored){}
    }
    private boolean shownCard;
    /** Only while the phone is locked, so it never sits among your notifications; and not during a session, which has its own card. */
    private boolean showCard(){return lockCard(this)&&getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()&&!getSharedPreferences("stride_state",MODE_PRIVATE).getBoolean("active",false);}
    /** Starts a session once the last 30 seconds hold 30 steps. Sensor times are used, as events can arrive late in a batch. */
    private void look(long at,long before,long after,long now){
        if(at>now||now-at>3600000L)at=now;
        events.addLast(new long[]{at,after,before});
        while(!events.isEmpty()&&at-events.peekFirst()[0]>WINDOW_MS)events.pollFirst();
        long[] first=events.peekFirst();long steps=after-first[2];
        if(steps<WALK_STEPS||at-first[0]<8000L||now-at>15000L||!AutoTrack.mayStart(this))return;
        // Counters hold back the first steps of a walk and report them together; half a second each is when they were taken.
        long began=first[0]-Math.min(10000L,(first[1]-first[2])*500L);
        events.clear();saveNow();
        // Always a walk at first: the times of those first steps aren't known, and judging by them called every walk a run.
        // The recorder switches to a run, from the start, once 20 seconds of real cadence show one.
        AutoTrack.start(this,"Walk",first[2],now-began);
    }

    private Notification notification(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(CHANNEL,"Counting steps in the background",NotificationManager.IMPORTANCE_MIN);ch.setShowBadge(false);ch.setSound(null,null);ch.setDescription("Keeps the day's count moving and starts automatic sessions while Kadamm is closed");nm.createNotificationChannel(ch);}
        shownSteps=DaySteps.todayTotal(this);shownCard=showCard();
        if(shownCard){
            // Default importance is what gets a card onto the lock screen; it makes no sound and alerts once at most.
            if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel(LOCK_CHANNEL,"Steps on the lock screen",NotificationManager.IMPORTANCE_DEFAULT);ch.setShowBadge(false);ch.setSound(null,null);ch.enableVibration(false);ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);ch.setDescription("Today's steps and goal, updated as you walk");nm.createNotificationChannel(ch);}
            int goal=Math.max(1,AutoTrack.s(this).getInt("stepGoal",10000));long left=goal-shownSteps;
            Notification.Builder k=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,LOCK_CHANNEL):new Notification.Builder(this);
            return k.setSmallIcon(R.drawable.ic_stat_kadamm).setContentTitle(String.format(Locale.US,"%,d steps today",shownSteps)).setContentText(left>0?String.format(Locale.US,"%,d to go of %,d",left,goal):String.format(Locale.US,"Goal of %,d reached ✓",goal))
                .setProgress(goal,(int)Math.min(goal,shownSteps),false).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(PendingIntent.getActivity(this,11,Reminders.launch(this),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(hiddenPi()).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build();
        }
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_stat_kadamm).setContentTitle(String.format(Locale.US,"%,d steps today",shownSteps)).setContentText(AutoTrack.enabled(this)?"Auto-tracking is on":"Counting in the background")
            .setContentIntent(PendingIntent.getActivity(this,11,Reminders.launch(this),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(hiddenPi()).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build();
    }
    private PendingIntent hiddenPi(){return PendingIntent.getService(this,12,new Intent(this,StepWatch.class).setAction(HIDDEN),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
}
