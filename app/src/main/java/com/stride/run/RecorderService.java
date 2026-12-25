package com.stride.run;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class RecorderService extends Service implements LocationListener, SensorEventListener {
    public static final String ACTION_START="com.stride.run.START", ACTION_TOGGLE="com.stride.run.TOGGLE", ACTION_STOP="com.stride.run.STOP", ACTION_DISCARD="com.stride.run.DISCARD", ACTION_SET_TYPE="com.stride.run.SET_TYPE", ACTION_NOTIFICATION_HIDDEN="com.stride.run.NOTIFICATION_HIDDEN", ACTION_NOTIFICATION_TOGGLE="com.stride.run.NOTIFICATION_TOGGLE", ACTION_NOTIFICATION_FINISH="com.stride.run.NOTIFICATION_FINISH", ACTION_RESTORE="com.stride.run.RESTORE";
    static volatile boolean running=false;
    private static final String CHANNEL="kadamm_live",CHECK_CHANNEL="kadamm_check";private static final int NOTIFICATION=7;private int dailyStepGoal(){return getSharedPreferences("kadamm_settings",MODE_PRIVATE).getInt("stepGoal",10000);}
    private android.content.SharedPreferences prefs;private LocationManager locations;private SensorManager sensors;private Sensor stepCounter,stepDetector;private Handler handler;private JSONArray route,timeline;private long lastSampleS=-10;private Sensor barometer;private float baroAlt=Float.NaN;private Location last;private boolean active=false,paused=false,manualType=false,stepsAvailable=false,gpsConfirmed=false;private long elapsedBase=0,runStart=0,lastMovementElapsed=0,lastStepElapsed=0,lastStatsElapsed=0,sessionStartedAt=0,lastNotificationElapsed=0;private float rawStepStart=-1,lastRawStep=-1;private int lastDistanceStepCount=0;private int detectedSteps=0,baseSteps=0,gpsCandidateCount=0;private double gpsCandidateDistance=0;private String currentType="Walk";private long walkDuration=0,runDuration=0;private double walkDistance=0,runDistance=0,smoothedSpeed=-1;
    private final Runnable ticker=new Runnable(){public void run(){if(active){if(!paused&&SystemClock.elapsedRealtime()-lastFlush>=10000L)flushSteps();if(!paused)save();updateTrackingNotification();if(active)checkAutoFinish();if(active)handler.postDelayed(this,1000);}}};
    /**
     * Finishes the session after the chosen minutes without steps or movement. Automatic sessions that turned out
     * to be tiny (under 3 minutes and 200 m and 300 steps) are dropped instead of saved.
     */
    private void checkAutoFinish(){
        long now=SystemClock.elapsedRealtime();
        // The Cooper test ends itself at 12 minutes (plus a few seconds so the last GPS point lands after 12:00).
        if(prefs.getBoolean("cooperTest",false)&&!paused&&prefs.getLong("elapsed",0)>=725000L){stopSession();return;}
        // An automatic session with no steps after two minutes was started by a ride or a shake, not a walk.
        if(autoSession&&!paused&&stepsAvailable&&now-runStart>=120000L&&prefs.getLong("elapsed",0)>=120000L&&prefs.getInt("steps",0)<20){prefs.edit().putLong("autoDroppedAt",System.currentTimeMillis()).putLong("autoDroppedSteps",DaySteps.todayTotal(this)).apply();discardSession();return;}
        int minutes=AutoTrack.stopAfterMin(this);if(minutes<=0){prefs.edit().remove("closesAt").apply();return;}
        long lastMove=paused?pausedAt:Math.max(Math.max(lastMovementElapsed,lastStepElapsed),runStart);
        long closeAt=lastMove+minutes*60000L;
        // Tells the live screen when it will close, once you've been still for 30 seconds.
        // Uses the same steady "stopped" as everything else, so one stray step doesn't switch the message back and forth.
        if(paused?now-lastMove>=30000L:now-runStart>=30000L&&!moving(now))prefs.edit().putLong("closesInS",(closeAt-now)/1000).apply();else prefs.edit().remove("closesInS").apply();
        if(now<closeAt){finishCheckAt=0;return;}
        // Before finishing, ask the sensor for any steps it is still holding, and look again 3 seconds later.
        if(finishCheckAt==0){finishCheckAt=now+3000L;flushSteps();return;}
        if(now<finishCheckAt)return;finishCheckAt=0;
        prefs.edit().putBoolean("autoFinished",true).remove("closesInS").apply();quietAuto(10,300);
        // The wait before finishing isn't part of the walk: the session ends at the last movement.
        idleTail=Math.max(0,now-lastMove);stopSession();
    }
    /** Auto-tracking stays quiet for this long after a session ends, unless you walk this many steps since. */
    private void quietAuto(int minutes,int steps){prefs.edit().putLong("autoQuietUntil",System.currentTimeMillis()+minutes*60000L).putLong("autoQuietSteps",DaySteps.todayTotal(this)).putInt("autoQuietNeed",steps).apply();}
    private long pausedAt=0,idleTail=0;
    // ---- Keeping a session alive with the screen off ----
    // With the screen off, Android holds step-counter readings back and hands them over minutes later. The session
    // then looked still: the notification froze and the walk was auto-finished. A partial wake lock keeps the
    // processor running while recording (as other workout apps do), and the counter is flushed every 10 seconds.
    private android.os.PowerManager.WakeLock wake;private long lastFlush,finishCheckAt;
    private void holdAwake(){try{if(wake==null){android.os.PowerManager pm=(android.os.PowerManager)getSystemService(POWER_SERVICE);wake=pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK,"Kadamm:session");wake.setReferenceCounted(false);}if(!wake.isHeld())wake.acquire(6*3600000L);}catch(Exception ignored){}}
    private void letSleep(){try{if(wake!=null&&wake.isHeld())wake.release();}catch(Exception ignored){}}
    private void flushSteps(){try{sensors.flush(this);}catch(Exception ignored){}lastFlush=SystemClock.elapsedRealtime();}
    @Override public void onCreate(){super.onCreate();running=true;prefs=getSharedPreferences("stride_state",MODE_PRIVATE);locations=(LocationManager)getSystemService(LOCATION_SERVICE);sensors=(SensorManager)getSystemService(SENSOR_SERVICE);stepCounter=sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);stepDetector=sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR);barometer=sensors.getDefaultSensor(Sensor.TYPE_PRESSURE);handler=new Handler(Looper.getMainLooper());}
    @Override public int onStartCommand(Intent intent,int flags,int id){// A null intent is Android restarting the service after killing it: pick the session back up, never start a new one.
        String action=intent==null||intent.getAction()==null?ACTION_RESTORE:intent.getAction();
        // Swiped away: the live card comes straight back while a session is recording, so it can always be paused or finished.
        // Only the quiet "checking for a walk" card stays away (until it becomes a session).
        if(ACTION_NOTIFICATION_HIDDEN.equals(action)){if(!active)restoreSession();if(!active){stopSelf();return START_STICKY;}
            if(autoSession&&confirming()){cardHidden=true;prefs.edit().putBoolean("cardHidden",true).apply();}
            else{android.util.Log.w("KadammSession","live card swiped away: showing it again");cardHidden=false;prefs.edit().remove("cardHidden").apply();handler.postDelayed(()->{if(active){lastNotificationElapsed=0;updateTrackingNotification();android.util.Log.w("KadammSession","live card posted again");}},700);}
            return START_STICKY;}
        if(!active&&!ACTION_START.equals(action))restoreSession();if(ACTION_RESTORE.equals(action)){if(!active)stopSelf();}else if(ACTION_START.equals(action))startSession(intent);else if(ACTION_TOGGLE.equals(action)||ACTION_NOTIFICATION_TOGGLE.equals(action))toggle();else if(ACTION_STOP.equals(action)||ACTION_NOTIFICATION_FINISH.equals(action)){if(active)quietAuto(20,500);if(active)stopSession();else{cleanup();}}else if(ACTION_DISCARD.equals(action))discardSession();else if(ACTION_SET_TYPE.equals(action)&&active){manualType=true;currentType=intent.getStringExtra("type");if(!"Run".equals(currentType))currentType="Walk";gait.choose(currentType);prefs.edit().putString("currentType",currentType).putBoolean("manualType",true).apply();}return START_STICKY;}
    private boolean autoSession=false;
    private void startSession(Intent intent){if(active){toggle();return;}prefs.edit().remove("wearHr").remove("wearHrNow").remove("cardHidden").apply();cardHidden=false;int preSteps=intent==null?0:intent.getIntExtra("preSteps",0);long preMs=intent==null?0:intent.getLongExtra("preMs",0);autoSession=intent!=null&&intent.getBooleanExtra("auto",false);if(autoSession&&intent.getStringExtra("type")!=null)prefs.edit().putString("activityType",intent.getStringExtra("type")).apply();prefs.edit().putBoolean("autoSession",autoSession).apply();active=true;paused=false;manualType=false;elapsedBase=0;sessionStartedAt=System.currentTimeMillis();runStart=SystemClock.elapsedRealtime();lastStatsElapsed=runStart;lastMovementElapsed=0;lastStepElapsed=0;gpsConfirmed=false;gpsCandidateCount=0;gpsCandidateDistance=0;lastRawStep=-1;last=null;gait=new Gait();cardHidden=quietShown=false;lastGoodFix=0;kVar=-1;altRef=Double.NaN;altSmooth=Double.NaN;elevGain=0;movingDuration=0;route=new JSONArray();timeline=new JSONArray();lastSampleS=-10;baroAlt=Float.NaN;detectedSteps=0;baseSteps=0;rawStepStart=-1;prefs.edit().remove("rawStart").remove("rawBase").remove("preFixKm").apply();idleTail=0;currentType=prefs.getString("activityType","Walk");if(!"Run".equals(currentType))currentType="Walk";
        // A chosen run is for this session only; left behind, it made every later one start as a run.
        prefs.edit().remove("activityType").apply();gait.type=currentType;walkDuration=runDuration=0;walkDistance=runDistance=0;smoothedSpeed=-1;prefs.edit().putLong("sessionStartTimeMs",sessionStartedAt).putBoolean("active",true).putBoolean("paused",false).putBoolean("moving",false).putBoolean("manualType",false).putString("currentType",currentType).putLong("elapsed",0).putFloat("distance",0).putInt("steps",0).putString("route","[]").putString("timeline","[]").putFloat("accuracy",-1).putBoolean("gpsFix",false).putBoolean("stepsAvailable",false).putFloat("elevGainM",0).putBoolean("hasElevation",false).putLong("movingMs",0).putFloat("speedKmh",0).apply();createChannel();promoteForeground(notification("indoor".equals(prefs.getString("activityMode","outdoor"))?"Indoor session · counting steps":"Waiting for GPS · walking detection ready"));if(!"indoor".equals(prefs.getString("activityMode","outdoor")))beginLocation();registerSteps();
        // Started after the quiet 100-step check: count from when the walking began, with those steps.
        long preRaw=intent==null?-1:intent.getLongExtra("preRaw",-1);if(preRaw>=0)preSteps=(int)Math.max(0,DaySteps.rawCounter(this)-preRaw);
        if(preMs>0){elapsedBase=preMs;sessionStartedAt=System.currentTimeMillis()-preMs;movingDuration=preMs;if("Run".equals(currentType))runDuration=preMs;else walkDuration=preMs;baseSteps=preSteps;detectedSteps=preSteps;prefs.edit().putInt("steps",preSteps).putLong("sessionStartTimeMs",sessionStartedAt).putLong("elapsed",preMs).apply();
            // Counted against the counter's value when the walk began, so no step between then and now is missed.
            if(preRaw>=0){baseSteps=0;rawStepStart=preRaw;prefs.edit().putFloat("rawStart",rawStepStart).putInt("rawBase",0).apply();}
            lastStepElapsed=lastMovementElapsed=runStart;try{timeline.put(new JSONArray().put(0).put(stepsAvailable?0:-1).put(0).put(JSONObject.NULL));lastSampleS=0;}catch(Exception ignored){}}
        holdAwake();handler.post(ticker);StepWatch.sync(this);}
    /** Rebuilds an interrupted session from its last saved state and keeps recording. */
    private void restoreSession(){
        if(!prefs.getBoolean("active",false))return;
        active=true;paused=prefs.getBoolean("paused",false);manualType=prefs.getBoolean("manualType",false);autoSession=prefs.getBoolean("autoSession",false);
        elapsedBase=prefs.getLong("elapsed",0);sessionStartedAt=prefs.getLong("sessionStartTimeMs",System.currentTimeMillis()-elapsedBase);
        runStart=SystemClock.elapsedRealtime();lastStatsElapsed=runStart;lastMovementElapsed=0;lastStepElapsed=0;gpsConfirmed=false;gpsCandidateCount=0;gpsCandidateDistance=0;last=null;kVar=-1;altRef=Double.NaN;altSmooth=Double.NaN;elevGain=prefs.getFloat("elevGainM",0);movingDuration=prefs.getLong("movingMs",0);
        try{route=new JSONArray(prefs.getString("route","[]"));}catch(Exception e){route=new JSONArray();}
        try{timeline=new JSONArray(prefs.getString("timeline","[]"));}catch(Exception e){timeline=new JSONArray();}
        // Steps taken while Android had stopped the service still count: the counter is read against the session's
        // own starting value (a reboot resets the counter, which onSensorChanged notices).
        float rs=prefs.getFloat("rawStart",-1);rawStepStart=rs;baseSteps=rs>=0?prefs.getInt("rawBase",0):prefs.getInt("steps",0);detectedSteps=prefs.getInt("steps",0);lastRawStep=-1;
        currentType=prefs.getString("currentType","Walk");gait=new Gait();gait.choose(currentType);
        walkDuration=prefs.getLong("walkDurationMs",0);runDuration=prefs.getLong("runDurationMs",0);walkDistance=prefs.getFloat("walkDistanceKm",0);runDistance=prefs.getFloat("runDistanceKm",0);
        createChannel();
        if(!promoteForeground(notification(paused?"Activity paused":"Recording resumed"))){active=false;stopSelf();return;}
        cardHidden=prefs.getBoolean("cardHidden",false)&&autoSession&&confirming();
        if(!paused){if(!"indoor".equals(prefs.getString("activityMode","outdoor")))beginLocation();registerSteps();}holdAwake();
        handler.removeCallbacks(ticker);handler.post(ticker);
    }
    /**
     * Called when the app opens. A session whose service died is resumed if it was alive in the last
     * ten minutes; an older one is saved to History as it stood, so the app never shows a stuck timer.
     */
    static void recover(Context c){
        android.content.SharedPreferences p=c.getSharedPreferences("stride_state",MODE_PRIVATE);
        if(!p.getBoolean("active",false)||running)return;
        // Only the app itself decides to give up on a session; a refused background restart waits for it.
        if(!(c instanceof android.app.Activity))return;
        long elapsed=p.getLong("elapsed",0),started=p.getLong("sessionStartTimeMs",System.currentTimeMillis()-elapsed);
        long beat=p.getLong("heartbeatMs",started+elapsed);
        if(c instanceof android.app.Activity&&System.currentTimeMillis()-beat<90*60000L){
            try{Intent i=new Intent(c,RecorderService.class).setAction(ACTION_RESTORE);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);return;}catch(Exception ignored){}
        }
        float km=p.getFloat("distance",0);int steps=p.getInt("steps",0);
        if(elapsed>=30000||steps>0||km>0){
            try{
                JSONObject s=new JSONObject();long wd=p.getLong("walkDurationMs",0),rd=p.getLong("runDurationMs",0);String type=p.getString("currentType","Walk"),mode=p.getString("activityMode","outdoor");
                s.put("id",beat);s.put("startTimeMs",started);s.put("endTimeMs",beat);s.put("day",DaySteps.key(beat));s.put("date",new SimpleDateFormat("EEE, d MMM yyyy",Locale.getDefault()).format(new Date(beat)));s.put("time",new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date(beat)));
                s.put("type",wd>0&&rd>0?"Mixed":type);s.put("activityMode",mode);s.put("activityLabel",("indoor".equals(mode)?"Indoor ":"Outdoor ")+type.toLowerCase(Locale.US)+" · recovered after an interruption");s.put("distanceEstimated","indoor".equals(mode));
                s.put("durationMs",elapsed);s.put("movingMs",p.getLong("movingMs",elapsed));if(p.getBoolean("hasElevation",false))s.put("elevGainM",p.getFloat("elevGainM",0));s.put("distanceKm",km);if(p.getFloat("preFixKm",0)>0)s.put("preFixKm",p.getFloat("preFixKm",0));s.put("steps",steps);s.put("stepsAvailable",p.getBoolean("stepsAvailable",false));s.put("calories",Calories.estimate(c,p.getFloat("walkDistanceKm",0),p.getLong("walkDurationMs",0),p.getFloat("runDistanceKm",0),p.getLong("runDurationMs",0),steps));
                s.put("walkDistanceKm",p.getFloat("walkDistanceKm",0));s.put("runDistanceKm",p.getFloat("runDistanceKm",0));s.put("walkDurationMs",wd);s.put("runDurationMs",rd);s.put("route",p.getString("route","[]"));s.put("timeline",p.getString("timeline","[]"));
                JSONObject kept=SessionRules.review(c,s);if(kept!=null)MainActivity.saveSession(kept);
            }catch(Exception ignored){}
        }
        p.edit().putBoolean("active",false).putBoolean("paused",false).putBoolean("moving",false).putBoolean("gpsFix",false).remove("sessionStartTimeMs").remove("heartbeatMs").putLong("elapsed",0).putFloat("distance",0).putInt("steps",0).putString("route","[]").putString("timeline","[]").apply();
    }
    private boolean cardHidden,quietShown;
    private void toggle(){if(!active)return;cardHidden=false;prefs.edit().remove("cardHidden").apply();if(paused){paused=false;last=null;kVar=-1;runStart=SystemClock.elapsedRealtime();lastStatsElapsed=runStart;rawStepStart=-1;lastRawStep=-1;detectedSteps=baseSteps;if(!"indoor".equals(prefs.getString("activityMode","outdoor")))beginLocation();registerSteps();}else{save();writeRoute(true);elapsedBase+=SystemClock.elapsedRealtime()-runStart;paused=true;pausedAt=SystemClock.elapsedRealtime();baseSteps=prefs.getInt("steps",baseSteps);detectedSteps=baseSteps;rawStepStart=-1;locations.removeUpdates(this);sensors.unregisterListener(this);}prefs.edit().putBoolean("paused",paused).remove("rawStart").remove("rawBase").apply();if(paused)letSleep();else holdAwake();save();if(Build.VERSION.SDK_INT>=24)promoteForeground(notification(paused?"Activity paused":"Recording your activity"));}
    private void stopSession(){if(!active){stopSelf();return;}save();if(idleTail>0&&!paused)cutTail();long ended=System.currentTimeMillis()-idleTail;idleTail=0;long duration=prefs.getLong("elapsed",0);float km=prefs.getFloat("distance",0);int stepCount=prefs.getInt("steps",0);try{JSONObject session=new JSONObject();long now=System.currentTimeMillis();session.put("id",now);session.put("startTimeMs",sessionStartedAt);session.put("endTimeMs",ended);if(prefs.getFloat("preFixKm",0)>0)session.put("preFixKm",prefs.getFloat("preFixKm",0));session.put("day",new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(ended)));session.put("date",new SimpleDateFormat("EEE, d MMM yyyy",Locale.getDefault()).format(new Date(now)));session.put("time",new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date(now)));session.put("type",walkDuration>0&&runDuration>0?"Mixed":currentType);session.put("activityMode",prefs.getString("activityMode","outdoor"));if(autoSession)session.put("auto",true);if(prefs.getBoolean("cooperTest",false)){session.put("cooperTest",true);prefs.edit().remove("cooperTest").apply();}if(prefs.getBoolean("autoFinished",false))session.put("autoFinished",true);prefs.edit().remove("autoFinished").putBoolean("autoSession",false).apply();session.put("activityLabel",("indoor".equals(prefs.getString("activityMode","outdoor"))?"Indoor ":"Outdoor ")+currentType.toLowerCase(Locale.US));session.put("distanceEstimated","indoor".equals(prefs.getString("activityMode","outdoor"))&&!prefs.getBoolean("distanceCorrected",false));session.put("durationMs",duration);session.put("movingMs",movingDuration);if(prefs.getBoolean("hasElevation",false))session.put("elevGainM",elevGain);session.put("distanceKm",km);session.put("steps",stepCount);session.put("stepsAvailable",stepsAvailable);session.put("calories",Calories.estimate(this,walkDistance,walkDuration,runDistance,runDuration,stepCount));session.put("walkDistanceKm",walkDistance);session.put("runDistanceKm",runDistance);session.put("walkDurationMs",walkDuration);session.put("runDurationMs",runDuration);session.put("route",route==null?prefs.getString("route","[]"):route.toString());session.put("timeline",timeline==null?prefs.getString("timeline","[]"):timeline.toString());try{JSONArray wh=new JSONArray(prefs.getString("wearHr","[]"));if(wh.length()>=6){session.put("hr",wh);session.put("hrSource","Your watch");session.put("hrChecked",true);}}catch(Exception ignored){}prefs.edit().remove("wearHr").remove("wearHrNow").apply();JSONObject kept=SessionRules.review(this,session);if(kept!=null){MainActivity.saveSession(kept);DriveSync.soon(this);Weather.fill(this);}else prefs.edit().putLong("droppedAt",now).apply();prefs.edit().putString("lastSession",session.toString()).apply();}catch(Exception ignored){}cleanup();}
    /** Takes the still time before an automatic finish off the session's time and its 5-second record. */
    private void cutTail(){
        long cut=Math.min(idleTail,prefs.getLong("elapsed",0));long elapsed=prefs.getLong("elapsed",0)-cut;
        if("Run".equals(currentType))runDuration=Math.max(0,runDuration-cut);else walkDuration=Math.max(0,walkDuration-cut);movingDuration=Math.min(movingDuration,elapsed);
        double end=(System.currentTimeMillis()-idleTail-sessionStartedAt)/1000d+5;while(timeline!=null&&timeline.length()>0&&timeline.optJSONArray(timeline.length()-1)!=null&&timeline.optJSONArray(timeline.length()-1).optDouble(0)>end)timeline.remove(timeline.length()-1);
        prefs.edit().putLong("elapsed",elapsed).apply();
    }
    private void discardSession(){if(!active){stopSelf();return;}cleanup();prefs.edit().putLong("elapsed",0).putFloat("distance",0).putInt("steps",0).putString("route","[]").putString("timeline","[]").putBoolean("moving",false).putBoolean("gpsFix",false).apply();}
    private void cleanup(){letSleep();active=false;paused=false;handler.removeCallbacks(ticker);locations.removeUpdates(this);sensors.unregisterListener(this);prefs.edit().putBoolean("active",false).putBoolean("paused",false).remove("sessionStartTimeMs").putBoolean("moving",false).apply();StepWatch.sync(this);if(Build.VERSION.SDK_INT>=24)stopForeground(STOP_FOREGROUND_REMOVE);else stopForeground(true);stopSelf();}
    private Location gpsCandidateFrom;
    private void beginLocation(){boolean fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;boolean coarse=checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;if(!fine&&!coarse)return;try{if(fine&&locations.isProviderEnabled(LocationManager.GPS_PROVIDER))locations.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this,Looper.getMainLooper());else locations.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,2000,0,this,Looper.getMainLooper());}catch(SecurityException|IllegalArgumentException ignored){}}
    private void registerSteps(){stepsAvailable=(stepCounter!=null||stepDetector!=null)&&DaySteps.permitted(this);prefs.edit().putBoolean("stepsAvailable",stepsAvailable).apply();if(barometer!=null)sensors.registerListener(this,barometer,1000000,5000000);if(stepCounter!=null)sensors.registerListener(this,stepCounter,SensorManager.SENSOR_DELAY_NORMAL);else if(stepDetector!=null)sensors.registerListener(this,stepDetector,SensorManager.SENSOR_DELAY_NORMAL);}
    /** Weak GPS only after 20 seconds without a good fix: single poor fixes are normal and made the message flicker. */
    private boolean goodFix(float acc,long now){if(acc<=20f)lastGoodFix=now;return lastGoodFix>0&&now-lastGoodFix<=20000L;}
    @Override public void onLocationChanged(Location location){if(!active||paused||location==null||"indoor".equals(prefs.getString("activityMode","outdoor")))return;float acc=location.hasAccuracy()?location.getAccuracy():1000f;long now=SystemClock.elapsedRealtime();prefs.edit().putFloat("accuracy",acc).putBoolean("gpsFix",goodFix(acc,now)).putLong("lastFixElapsed",now).putFloat("latitude",(float)location.getLatitude()).putFloat("longitude",(float)location.getLongitude()).apply();if(acc>20f)return;
        location=smooth(location,acc);
        if(last==null&&route.length()==0&&stepsAvailable){
            // Steps taken before GPS found you have no measured distance: they count at your stride length (noted on the session).
            int st=prefs.getInt("steps",0);if(st>=10){double km=DaySteps.stepKm(this,st);prefs.edit().putFloat("preFixKm",(float)km).putFloat("distance",prefs.getFloat("distance",0)+(float)km).apply();if("Run".equals(currentType))runDistance+=km;else walkDistance+=km;}
        }
        if(last==null){last=new Location(location);addPoint(location,route.length()>0);save();return;}
        float d=last.distanceTo(location);long delta=Math.max(1,now-last.getElapsedRealtimeNanos()/1000000L);float speed=d/(delta/1000f);
        if(d>=100||speed>12f){gpsConfirmed=false;gpsCandidateCount=0;gpsCandidateDistance=0;kVar=-1;last=new Location(location);addPoint(location,true);return;}
        float movementThreshold=Math.max(4f,acc*.75f);boolean stepMotion=stepsAvailable&&lastStepElapsed>0&&now-lastStepElapsed<=10000;
        if(location.hasSpeed()&&(stepMotion||!stepsAvailable||gpsConfirmed))updateDetectedType(location.getSpeed());
        // Keep measuring from the same reference until the phone has really moved; a walker covers the threshold in a few fixes.
        if(d<movementThreshold){if(delta>15000){last=new Location(location);gpsCandidateCount=0;gpsCandidateDistance=0;}return;}
        if(speed<.4f){last=new Location(location);gpsCandidateCount=0;gpsCandidateDistance=0;return;}
        if(!stepMotion&&!gpsConfirmed){
            // No step evidence: accept only sustained movement on accurate fixes, so stationary GPS drift adds nothing.
            if(stepsAvailable&&acc>12f){last=new Location(location);return;}
            if(gpsCandidateCount==0)gpsCandidateFrom=last;gpsCandidateCount++;gpsCandidateDistance+=d;last=new Location(location);
            if(gpsCandidateCount<(stepsAvailable?4:2))return;
            // Drift wanders around one spot; without a single step, only getting clearly away from it counts.
            if(stepsAvailable&&gpsCandidateFrom.distanceTo(location)<Math.max(40f,acc*4)){if(gpsCandidateCount>=20){gpsCandidateCount=0;gpsCandidateDistance=0;}return;}
            gpsConfirmed=true;d=(float)gpsCandidateDistance;gpsCandidateCount=0;gpsCandidateDistance=0;
        }
        lastMovementElapsed=now;double km=d/1000d;
        prefs.edit().putFloat("distance",prefs.getFloat("distance",0)+(float)km).putFloat("speedKmh",speed*3.6f).apply();
        if("Run".equals(currentType))runDistance+=km;else walkDistance+=km;
        trackAltitude(location);addPoint(location,false);last=new Location(location);save();
    }
    private double kLat,kLon,altRef=Double.NaN,altSmooth=Double.NaN,elevGain=0;private float kVar=-1;private long kTime,movingDuration=0;
    /** One-dimensional Kalman filter on position: trusts accurate fixes, damps jittery ones. */
    private Location smooth(Location l,float acc){
        long t=l.getElapsedRealtimeNanos()/1000000L;
        if(kVar<0){kLat=l.getLatitude();kLon=l.getLongitude();kVar=acc*acc;}
        else{float q=3f;kVar+=Math.max(0,t-kTime)/1000f*q*q;float k=kVar/(kVar+acc*acc);kLat+=k*(l.getLatitude()-kLat);kLon+=k*(l.getLongitude()-kLon);kVar=(1-k)*kVar;}
        kTime=t;Location out=new Location(l);out.setLatitude(kLat);out.setLongitude(kLon);return out;
    }
    /** Elevation gain from smoothed altitude while moving; imprecise fixes and climbs under 5 m are treated as GPS noise. */
    private void trackAltitude(Location l){
        if(!l.hasAltitude()||(Build.VERSION.SDK_INT>=26&&l.hasVerticalAccuracy()&&l.getVerticalAccuracyMeters()>8f))return;
        altSmooth=Double.isNaN(altSmooth)?l.getAltitude():altSmooth*.85+l.getAltitude()*.15;
        if(Double.isNaN(altRef))altRef=altSmooth;
        else if(altSmooth-altRef>=5){elevGain+=altSmooth-altRef;altRef=altSmooth;}
        else if(altRef-altSmooth>=5)altRef=altSmooth;
        prefs.edit().putFloat("elevGainM",(float)elevGain).putBoolean("hasElevation",true).apply();
    }
    private Gait gait=new Gait();private long lastSpeedAt=0,lastGoodFix=0;
    /** GPS speed sample (m/s): smoothed, then combined with cadence to decide walking or running. */
    private void updateDetectedType(float speed){smoothedSpeed=smoothedSpeed<0?speed:(smoothedSpeed*.65+speed*.35);lastSpeedAt=SystemClock.elapsedRealtime();}
    /** Asks Gait after each step reading, and gives the time that led to a change to the new type. */
    private void decideType(){
        if(manualType)return;long now=SystemClock.elapsedRealtime();
        if(!gait.decide(now,smoothedSpeed>=0&&now-lastSpeedAt<10000?smoothedSpeed:-1))return;
        save();currentType=gait.type;boolean run="Run".equals(currentType),all=gait.since<0;
        // Until now this time was counted as the other type; all of it when the session only just began.
        long ms=all?Long.MAX_VALUE:gait.since;double km=Double.MAX_VALUE;
        if(!all){long from=Math.round((System.currentTimeMillis()-sessionStartedAt-gait.since)/1000d);double at=0;for(int i=0;timeline!=null&&i<timeline.length();i++){JSONArray r=timeline.optJSONArray(i);if(r==null||r.optLong(0)>from)break;at=r.optDouble(2,0)/1000d;}km=Math.max(0,prefs.getFloat("distance",0)-at);}
        ms=Math.min(ms,run?walkDuration:runDuration);km=Math.min(km,run?walkDistance:runDistance);if(run){walkDuration-=ms;runDuration+=ms;walkDistance-=km;runDistance+=km;}else{runDuration-=ms;walkDuration+=ms;runDistance-=km;walkDistance+=km;}
        if(all&&route!=null){for(int i=0;i<route.length();i++){JSONObject p=route.optJSONObject(i);if(p==null)continue;if(run)try{p.put("t","r");}catch(Exception ignored){}else p.remove("t");}routeDirty=true;}
        android.util.Log.i("KadammGait",currentType+" at "+Math.round(gait.cadence)+" a minute, "+(all?"from the start":gait.since/1000+" s ago"));
        prefs.edit().putString("currentType",currentType).putFloat("cadence",gait.cadence).apply();save();
    }
    /** Walking or running now; a pause counts as stopped only after {@link Gait#STOP_AFTER}, so it doesn't flicker. */
    private boolean moving(long now){return active&&!paused&&(gait.moving(now)||lastMovementElapsed>0&&lastMovementElapsed!=lastStepElapsed&&now-lastMovementElapsed<=12000);}
    private void addPoint(Location l,boolean gap){try{JSONObject p=new JSONObject();p.put("lat",l.getLatitude());p.put("lon",l.getLongitude());if("Run".equals(currentType))p.put("t","r");p.put("s",Math.round((System.currentTimeMillis()-sessionStartedAt)/1000d));if(stepsAvailable)p.put("k",prefs.getInt("steps",0));if(!Float.isNaN(baroAlt))p.put("b",Math.round(baroAlt*10)/10.0);if(l.hasAltitude())p.put("a",Math.round(l.getAltitude()*10)/10.0);if(gap)p.put("break",true);route.put(p);routeDirty=true;}catch(Exception ignored){}}
    @Override public void onSensorChanged(SensorEvent e){if(!active||paused)return;if(e.sensor.getType()==Sensor.TYPE_PRESSURE){float alt=SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE,e.values[0]);baroAlt=Float.isNaN(baroAlt)?alt:baroAlt*.9f+alt*.1f;return;}if(e.sensor.getType()==Sensor.TYPE_STEP_COUNTER){DaySteps.ingest(this,e.values[0]);StepsWidget.refresh(this);if(rawStepStart>=0&&e.values[0]<rawStepStart){rawStepStart=-1;baseSteps=prefs.getInt("steps",0);}
            if(rawStepStart<0){rawStepStart=e.values[0];prefs.edit().putFloat("rawStart",rawStepStart).putInt("rawBase",baseSteps).apply();}int total=baseSteps+Math.max(0,(int)(e.values[0]-rawStepStart));int delta=Math.max(0,total-prefs.getInt("steps",0));if(delta>0)onSteps(delta,total,e.timestamp/1000000L);lastRawStep=e.values[0];}else if(e.sensor.getType()==Sensor.TYPE_STEP_DETECTOR){detectedSteps++;onSteps(1,detectedSteps,e.timestamp/1000000L);}}
    private void onSteps(int delta,int total,long at){lastMovementElapsed=SystemClock.elapsedRealtime();lastStepElapsed=lastMovementElapsed;if(at>lastMovementElapsed||lastMovementElapsed-at>60000L)at=lastMovementElapsed;
        // Phones that report in bundles leave gaps of 10-15 s; a gap its steps fill was spent walking (save() counts 8 s of it).
        long walked=gait.step(at,total);if(walked>8000L)movingDuration+=walked-8000L;decideType();prefs.edit().putInt("steps",total).apply();if("indoor".equals(prefs.getString("activityMode","outdoor"))){double km=DaySteps.stepKm(this,delta);double distance=prefs.getFloat("distance",0)+km;prefs.edit().putFloat("distance",(float)distance).apply();if("Run".equals(currentType))runDistance+=km;else walkDistance+=km;save();}}
    /**
     * Every 5 seconds while recording: {seconds since start, session steps, metres, barometric altitude or null}.
     * Gives cadence, stride, pace and climbing over time for indoor sessions too, where there is no GPS track.
     */
    private boolean routeDirty;private long routeWrittenAt;
    /** Saves the route for crash recovery: only when points were added, at most every 3 seconds unless forced (the live map reads it). */
    private void writeRoute(boolean force){
        if(route==null||(!routeDirty&&!force))return;long now=SystemClock.elapsedRealtime();if(!force&&now-routeWrittenAt<3000)return;
        prefs.edit().putString("route",route.toString()).apply();routeDirty=false;routeWrittenAt=now;
    }
    private void sample(){
        if(!active||paused||timeline==null)return;long sec=Math.round((System.currentTimeMillis()-sessionStartedAt)/1000d);if(sec-lastSampleS<5)return;lastSampleS=sec;
        try{JSONArray row=new JSONArray();row.put(sec);row.put(stepsAvailable?prefs.getInt("steps",0):-1);row.put(Math.round(prefs.getFloat("distance",0)*1000));row.put(Float.isNaN(baroAlt)?JSONObject.NULL:Math.round(baroAlt*10)/10.0);timeline.put(row);prefs.edit().putString("timeline",timeline.toString()).apply();}catch(Exception ignored){}
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    private void save(){sample();long now=SystemClock.elapsedRealtime();long elapsed=elapsedBase+(active&&!paused?now-runStart:0);long segment=active&&!paused?Math.max(0,now-lastStatsElapsed):0;lastStatsElapsed=now;if("Run".equals(currentType))runDuration+=segment;else walkDuration+=segment;prefs.edit().putBoolean("stepsEstimated",false).putInt("steps",stepCounter==null&&stepDetector==null?0:prefs.getInt("steps",0)).apply();boolean moving=active&&!paused&&((lastStepElapsed>0&&now-lastStepElapsed<=8000)||(lastMovementElapsed>0&&now-lastMovementElapsed<=8000));if(moving)movingDuration+=segment;movingDuration=Math.min(movingDuration,Math.max(elapsed,0));boolean going=moving(now);if(!going)prefs.edit().putFloat("speedKmh",0).apply();prefs.edit().putBoolean("moving",going).putLong("heartbeatMs",System.currentTimeMillis()).putLong("movingMs",movingDuration).putLong("elapsed",elapsed).putLong("walkDurationMs",walkDuration).putLong("runDurationMs",runDuration).putFloat("walkDistanceKm",(float)walkDistance).putFloat("runDistanceKm",(float)runDistance).apply();writeRoute(false);if(gpsConfirmed&&lastMovementElapsed>0&&now-lastMovementElapsed>10000)gpsConfirmed=false;}
    private boolean promoteForeground(Notification notification){try{if(Build.VERSION.SDK_INT>=29){int type=0;if(Build.VERSION.SDK_INT>=34)type="indoor".equals(prefs.getString("activityMode","outdoor"))?android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH:android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;else if(!"indoor".equals(prefs.getString("activityMode","outdoor")))type=android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION;startForeground(NOTIFICATION,notification,type);}else startForeground(NOTIFICATION,notification);return true;}catch(Exception e){return false;}}
    private void updateTrackingNotification(){WearBridge.pushLive(this);if(Build.VERSION.SDK_INT<24||!active)return;long now=SystemClock.elapsedRealtime();boolean quiet=autoSession&&confirming();
        // The quiet check is posted once and left alone; swiping it away doesn't hide the session it may become.
        if(quietShown&&!quiet){cardHidden=false;prefs.edit().remove("cardHidden").apply();}
        if(cardHidden||quiet&&quietShown||now-lastNotificationElapsed<5000)return;quietShown=quiet;lastNotificationElapsed=now;String mode=prefs.getString("activityMode","outdoor");String msg=paused?"Activity paused":!"indoor".equals(mode)&&!prefs.getBoolean("gpsFix",false)?"GPS signal weak · route paused":prefs.getBoolean("moving",false)?currentType+" · "+String.format(Locale.US,"%.2f km",prefs.getFloat("distance",0))+" · "+(prefs.getInt("steps",0))+" session steps":("indoor".equals(mode)?"No steps detected":"Not moving")+" · recording";getSystemService(NotificationManager.class).notify(NOTIFICATION,notification(msg));}
    private void createChannel(){
        if(Build.VERSION.SDK_INT<26)return;NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel check=new NotificationChannel(CHECK_CHANNEL,"Checking for a walk",NotificationManager.IMPORTANCE_MIN);check.setSound(null,null);check.enableVibration(false);check.setShowBadge(false);nm.createNotificationChannel(check);
        // Default importance so the card shows in full on the lock screen; silent, and alerting only once.
        NotificationChannel c=new NotificationChannel(CHANNEL,"Live session",NotificationManager.IMPORTANCE_DEFAULT);
        c.setDescription("Time, distance and pace while a walk or run is recorded");c.setSound(null,null);c.enableVibration(false);c.setShowBadge(false);c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(c);nm.deleteNotificationChannel("stride_tracking");
    }
    /**
     * The live-session card: a time that ticks on its own (no updates needed), distance, pace, steps, calories,
     * speed and today's goal, with Pause/Resume and Finish. Public on the lock screen, like a workout should be.
     */
    /**
     * A recording only becomes a session at {@link SessionRules#MIN_STEPS} steps. Until then an automatic one runs
     * quietly (a minimised "checking" notification, no live card, no mini bar); one you started shows the count.
     */
    private boolean confirming(){return active&&(stepCounter!=null||stepDetector!=null)&&DaySteps.permitted(this)&&prefs.getInt("steps",0)<SessionRules.MIN_STEPS;}
    private Notification quietCheck(PendingIntent pi){
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHECK_CHANNEL):new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_stat_kadamm).setContentTitle("Checking for a walk").setContentText("Becomes a session at "+SessionRules.MIN_STEPS+" steps")
            .setContentIntent(pi).setDeleteIntent(hiddenPi()).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setCategory("workout").build();
    }
    private PendingIntent hiddenPi(){return PendingIntent.getService(this,3,new Intent(this,RecorderService.class).setAction(ACTION_NOTIFICATION_HIDDEN),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private Notification notification(String text){
        Intent open=Reminders.launch(this).putExtra("openLive",true);
        PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        if(autoSession&&confirming())return quietCheck(pi);
        long now=SystemClock.elapsedRealtime(),ms=active&&!paused?elapsedBase+(now-runStart):prefs.getLong("elapsed",0);
        float km=prefs.getFloat("distance",0);long pace=km>=.05f?Math.round(ms/1000d/km):0;if(pace>3600)pace=0;
        boolean indoor="indoor".equals(prefs.getString("activityMode","outdoor"));String type="Run".equals(currentType)?"Running":"Walking";
        String title=(paused?"Paused · ":"")+(indoor?"Indoor "+type.toLowerCase(Locale.US):type);
        int goal=dailyStepGoal(),today=dailyStepTotal();float kmh=paused?0:prefs.getFloat("speedKmh",0);
        // A session you started shows its steps up to 100; the last 2 minutes before the automatic finish show a countdown.
        long closesIn=prefs.getLong("closesInS",-1);
        if(closesIn>=0&&closesIn<=120&&!paused){title="You stopped walking";text=String.format(Locale.US,"Finishes in %d:%02d unless you move again",closesIn/60,closesIn%60);}
        else if(confirming()){text=prefs.getInt("steps",0)+" steps · it becomes a session at "+SessionRules.MIN_STEPS;}
        if(Build.VERSION.SDK_INT>=36)return liveUpdate(title,ms,km,pace,today,goal,text,pi);
        android.widget.RemoteViews small=new android.widget.RemoteViews(getPackageName(),R.layout.notif_live_small),big=new android.widget.RemoteViews(getPackageName(),R.layout.notif_live_big);
        for(android.widget.RemoteViews v:new android.widget.RemoteViews[]{small,big}){
            v.setTextViewText(R.id.n_title,title);
            v.setChronometer(R.id.n_time,now-ms,null,active&&!paused);
            v.setTextViewText(R.id.n_distance,String.format(Locale.US,v==small?"%.2f km":"%.2f",km));
            v.setTextViewText(R.id.n_pace,pace>0?String.format(Locale.US,v==small?"%d:%02d /km":"%d:%02d",pace/60,pace%60):"—");
        }
        big.setTextViewText(R.id.n_status,text);
        big.setTextViewText(R.id.n_steps,String.format(Locale.US,"%,d",prefs.getInt("steps",0)));
        big.setTextViewText(R.id.n_kcal,String.valueOf(Calories.live(this)));
        big.setTextViewText(R.id.n_speed,kmh>0?String.format(Locale.US,"%.1f",kmh):"—");
        big.setTextViewText(R.id.n_today,String.format(Locale.US,"%,d",today));
        big.setProgressBar(R.id.n_goal,1000,(int)Math.min(1000,today*1000L/Math.max(1,goal)),false);
        big.setTextViewText(R.id.n_goal_text,today>=goal?String.format(Locale.US,"Daily goal reached · %,d steps",today):String.format(Locale.US,"%,d steps to your %,d goal",goal-today,goal));
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_kadamm).setColor(Color.rgb(26,115,232)).setContentTitle("Kadamm · "+title)
            .setContentText(String.format(Locale.US,"%.2f km · %,d steps today",km,today))
            .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(small).setCustomBigContentView(big)
            .setContentIntent(pi).setDeleteIntent(hiddenPi()).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setVisibility(getSharedPreferences("kadamm_settings",MODE_PRIVATE).getBoolean("notifyLockPublic",true)?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_PRIVATE).setCategory("workout");
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        PendingIntent togglePi=PendingIntent.getService(this,1,new Intent(this,RecorderService.class).setAction(ACTION_NOTIFICATION_TOGGLE),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent finishPi=PendingIntent.getService(this,2,new Intent(this,RecorderService.class).setAction(ACTION_NOTIFICATION_FINISH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,paused?R.drawable.ic_play:R.drawable.ic_pause),paused?"Resume":"Pause",togglePi).build());
        b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,R.drawable.ic_stop),"Finish",finishPi).build());
        return b.build();
    }
    /**
     * Android 16 Live Update: a standard (not custom-drawn) ongoing notification that asks to be promoted, which is
     * what One UI shows in the Now Bar and as a status-bar chip. The chip text is the distance.
     */
    private Notification liveUpdate(String title,long ms,float km,long pace,int today,int goal,String status,PendingIntent pi){
        Notification.Builder b=new Notification.Builder(this,CHANNEL);
        String detail=(pace>0?String.format(Locale.US,"%d:%02d /km · ",pace/60,pace%60):"")+String.format(Locale.US,"%,d steps · ~%d kcal",prefs.getInt("steps",0),Calories.live(this));
        b.setSmallIcon(R.drawable.ic_stat_kadamm).setColor(Color.rgb(26,115,232)).setContentTitle(title+String.format(Locale.US," · %.2f km",km))
            .setContentText(detail).setSubText(status).setStyle(new Notification.BigTextStyle().bigText(detail+"\n"+String.format(Locale.US,"Today %,d of %,d steps",today,goal)))
            .setContentIntent(pi).setDeleteIntent(hiddenPi()).setOngoing(true).setOnlyAlertOnce(true).setCategory("workout")
            .setVisibility(getSharedPreferences("kadamm_settings",MODE_PRIVATE).getBoolean("notifyLockPublic",true)?Notification.VISIBILITY_PUBLIC:Notification.VISIBILITY_PRIVATE)
            .setProgress(1000,(int)Math.min(1000,today*1000L/Math.max(1,goal)),false);
        if(Build.VERSION.SDK_INT>=31)b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        if(!paused){b.setUsesChronometer(true).setShowWhen(true).setWhen(System.currentTimeMillis()-ms);}else b.setShowWhen(false);
        android.os.Bundle extras=new android.os.Bundle();
        extras.putBoolean("android.requestPromotedOngoing",true);
        extras.putCharSequence("android.shortCriticalText",paused?"Paused":String.format(Locale.US,"%.2f km",km));
        b.addExtras(extras);
        PendingIntent togglePi=PendingIntent.getService(this,1,new Intent(this,RecorderService.class).setAction(ACTION_NOTIFICATION_TOGGLE),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent finishPi=PendingIntent.getService(this,2,new Intent(this,RecorderService.class).setAction(ACTION_NOTIFICATION_FINISH),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,paused?R.drawable.ic_play:R.drawable.ic_pause),paused?"Resume":"Pause",togglePi).build());
        b.addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,R.drawable.ic_stop),"Finish",finishPi).build());
        return b.build();
    }
    private int dailyStepTotal(){return (int)Math.min(Integer.MAX_VALUE,DaySteps.todayTotal(this));}
    private String formatDuration(long ms){long seconds=ms/1000;return seconds>=3600?String.format(Locale.US,"%d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60):String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60);}
    @Override public void onDestroy(){try{WearBridge.pushLive(this);}catch(Throwable ignored){}running=false;if(handler!=null)handler.removeCallbacks(ticker);if(locations!=null)locations.removeUpdates(this);if(sensors!=null)sensors.unregisterListener(this);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
