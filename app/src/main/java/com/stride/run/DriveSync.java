package com.stride.run;

import android.accounts.Account;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.gms.tasks.Tasks;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Keeps all of Kadamm's data in your own Google account: one compressed file in Google Drive's private app folder,
 * which only Kadamm can open (it can't see anything else in your Drive). Linking the same account on a new phone
 * brings everything back.
 *
 * Every sync reads the cloud copy first when something else wrote it, joins it with this phone's data (Snapshot),
 * and only then saves. If the cloud has more sessions than this phone, it's always joined first, so an emptied phone
 * can never replace a full backup. The cloud copy of each of the last 7 days it changed is also kept.
 */
final class DriveSync {
    private DriveSync() {}
    static final String SCOPE="https://www.googleapis.com/auth/drive.appdata";
    private static final String FILE="kadamm-backup.json.gz",DAILY="kadamm-day-";
    static String host="https://www.googleapis.com";
    private static final int JOB=4102,KEEP_DAYS=7;
    private static final AtomicBoolean busy=new AtomicBoolean();

    interface Done { /** error is null when it worked; result is what came back from the cloud. */ void done(String error,Snapshot.Result result); }
    /** Google needs you to sign in again (access removed, password changed). */
    static final class SignIn extends Exception { SignIn(String m){super(m);} }

    private static SharedPreferences p(Context c){return Snapshot.sync(c);}
    static String email(Context c){return p(c).getString("email","");}
    static boolean linked(Context c){return !email(c).isEmpty();}
    static long lastSync(Context c){return p(c).getLong("syncedAt",0);}
    static String lastError(Context c){return p(c).getString("error","");}
    static long size(Context c){return p(c).getLong("bytes",0);}
    static boolean syncing(){return busy.get();}
    /** Everything is in Google: the last backup worked, was under a day ago, and no session was added or removed since. */
    static boolean upToDate(Context c){return linked(c)&&lastError(c).isEmpty()&&System.currentTimeMillis()-lastSync(c)<86400000L&&p(c).getInt("sessions",-1)==DaySteps.sessions(c).length();}

    static AuthorizationRequest request(String email){
        AuthorizationRequest.Builder b=AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(new Scope(SCOPE)));
        if(email!=null&&!email.isEmpty())b.setAccount(new Account(email,"com.google"));return b.build();
    }
    /** Why Google refused, in plain words. */
    static String explain(Throwable e){
        if(e instanceof SignIn)return "Sign in to Google again to keep your backup going.";
        if(e instanceof ApiException){int s=((ApiException)e).getStatusCode();if(s==7)return "No internet connection.";if(s==16||s==12501)return "Google sign-in was cancelled.";
            if(s==10||String.valueOf(e.getMessage()).contains("UNREGISTERED"))return "Google doesn't know this app yet: its sign-in has to be registered in Google Cloud (package com.stride.run).";}
        if(e instanceof java.io.IOException&&!(e instanceof Http))return "No internet connection. It will try again by itself.";
        String m=String.valueOf(e.getMessage());
        if(m.contains("accessNotConfigured")||m.contains("SERVICE_DISABLED"))return "The Google Drive API isn't switched on for Kadamm in Google Cloud.";
        if(m.contains("storageQuotaExceeded"))return "Your Google storage is full.";
        return e instanceof IllegalArgumentException?m:"Google backup didn't work ("+m.substring(0,Math.min(80,m.length()))+").";
    }

    /** Remembers the account after you allowed access. */
    static void link(Context c,String email){
        // Another account's sync state says nothing about this one.
        if(!email.equals(email(c)))p(c).edit().remove("md5").remove("hash").remove("day").remove("sessions").remove("base_sessions").remove("base_routes").remove("base_reports").remove("base_settings").remove("syncedAt").apply();
        p(c).edit().putString("email",email).remove("error").apply();
    }
    static void unlink(Context c){
        p(c).edit().remove("email").remove("md5").remove("hash").remove("syncedAt").remove("error").remove("bytes").remove("base_sessions").remove("base_routes").remove("base_reports").remove("base_settings").apply();
        JobScheduler s=c.getSystemService(JobScheduler.class);if(s!=null)s.cancel(JOB);
    }

    // ---- When ----
    /** Backs up in about a minute, once there's internet. Called when a session is saved and when you leave the app. */
    static void soon(Context c){schedule(c,30000L);}
    /** The same, but at least this many minutes after the last one, so going in and out of the app doesn't repeat it. Never skipped. */
    static void soonSpaced(Context c,int minutes){schedule(c,Math.max(30000L,Math.min(minutes*60000L,lastSync(c)+minutes*60000L-System.currentTimeMillis())));}
    private static void schedule(Context c,long wait){
        if(!linked(c))return;JobScheduler s=c.getSystemService(JobScheduler.class);if(s==null||s.getPendingJob(JOB)!=null&&(wait>30000L||s.getPendingJob(JOB).getMinLatencyMillis()<=30000L))return;
        try{s.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Job.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(wait).setBackoffCriteria(60000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());}catch(Exception e){android.util.Log.w("KadammBackup","couldn't schedule",e);}
    }
    /** The same, unless the last one was under this many minutes ago. */
    static void soonIfOlder(Context c,int minutes){if(System.currentTimeMillis()-lastSync(c)>minutes*60000L)soon(c);}
    public static class Job extends JobService {
        @Override public boolean onStartJob(JobParameters params){
            new Thread(()->{boolean retry=false;try{run(this);}catch(SignIn|IllegalArgumentException e){/* needs you, not another try */}catch(Throwable e){retry=true;}jobFinished(params,retry);},"KadammBackup").start();return true;
        }
        @Override public boolean onStopJob(JobParameters params){return true;}
    }
    /** Syncs now, off the main thread; done runs on it. */
    static void now(Context context,Done done){
        Context c=context.getApplicationContext();
        new Thread(()->{String err=null;Snapshot.Result r=null;try{r=run(c);}catch(Throwable e){android.util.Log.w("KadammBackup","sync failed",e);err=explain(e);}
            String fe=err;Snapshot.Result fr=r;if(done!=null)new Handler(Looper.getMainLooper()).post(()->done.done(fe,fr));},"KadammBackup").start();
    }

    // ---- The sync ----
    static Snapshot.Result run(Context context)throws Exception{
        Context c=context.getApplicationContext();for(int i=0;i<240&&!busy.compareAndSet(false,true);i++){Thread.sleep(500);if(i==239)throw new java.io.IOException("busy");}
        try{Snapshot.Result r=sync(c);p(c).edit().putLong("syncedAt",System.currentTimeMillis()).remove("error").apply();return r;}
        catch(Throwable e){p(c).edit().putString("error",explain(e)).apply();throw e;}
        finally{busy.set(false);}
    }
    private static Snapshot.Result sync(Context c)throws Exception{
        if(!linked(c))throw new SignIn("not linked");String token=token(c);Snapshot.Result total=new Snapshot.Result();
        JSONArray files=list(token,"name='"+FILE+"'");boolean joined=false;
        for(int i=0;i<files.length();i++){JSONObject f=files.getJSONObject(i);JSONObject props=f.optJSONObject("appProperties");int there=props==null?0:props.optInt("sessions");
            if(i==0&&f.optString("md5Checksum").equals(p(c).getString("md5",""))&&there<=DaySteps.sessions(c).length())continue;
            java.io.File spool=Snapshot.spool(c);JSONObject root;try{root=read(c,token,f,spool);}catch(Exception e){spool.delete();throw e;}if(root==null){spool.delete();continue;}
            Snapshot.Result r=Snapshot.merge(c,root);joined=true;total.sessions+=r.sessions;total.days+=r.days;total.routes+=r.routes;total.reports+=r.reports;total.settings|=r.settings;
            android.util.Log.i("KadammBackup","joined: "+r.sessions+" sessions, "+r.days+" days from "+root.optString("model"));
        }
        SharedPreferences.Editor baseline=Snapshot.baseline(c);JSONObject out=Snapshot.export(c);int sessions=DaySteps.sessions(c).length();
        long at=out.optLong("savedAt");out.put("savedAt",0);String hash=sha(Snapshot.print(c,out).getBytes("UTF-8"));out.put("savedAt",at);
        if(!joined&&files.length()==1&&hash.equals(p(c).getString("hash",""))){p(c).edit().putInt("sessions",sessions).apply();android.util.Log.i("KadammBackup","nothing new, not uploaded");return total;}
        byte[] data=pack(c,out);String id=files.length()>0?files.getJSONObject(0).getString("id"):null;
        if(id!=null)keepDaily(c,token,id);
        JSONObject saved=upload(token,id,data,sessions,Snapshot.device(c));
        if(!md5(data).equals(saved.optString("md5Checksum")))throw new java.io.IOException("upload didn't match");
        p(c).edit().putString("md5",saved.optString("md5Checksum")).putString("hash",hash).putLong("bytes",data.length).putInt("sessions",sessions).apply();baseline.apply();
        for(int i=1;i<files.length();i++)call("DELETE","/drive/v3/files/"+files.getJSONObject(i).getString("id"),token,null,null);
        total.saved=true;android.util.Log.i("KadammBackup","saved "+sessions+" sessions, "+data.length/1024+" KB");
        return total;
    }
    /** The cloud copy; if it can't be opened it's set aside (never overwritten) and the newest daily copy is used. */
    private static JSONObject read(Context c,String token,JSONObject f,java.io.File spool)throws Exception{
        byte[] b=call("GET","/drive/v3/files/"+f.getString("id")+"?alt=media",token,null,null);
        try{return open(b,spool);}catch(Exception bad){
            android.util.Log.w("KadammBackup","cloud copy unreadable",bad);
            call("POST","/drive/v3/files/"+f.getString("id")+"/copy?fields=id",token,"application/json",new JSONObject().put("name","kadamm-unreadable-"+System.currentTimeMillis()+".gz").put("parents",new JSONArray().put("appDataFolder")).toString().getBytes("UTF-8"));
            JSONArray days=list(token,"name contains '"+DAILY+"'");
            for(int i=0;i<days.length();i++)try{return open(call("GET","/drive/v3/files/"+days.getJSONObject(i).getString("id")+"?alt=media",token,null,null),spool);}catch(Http e){throw e;}catch(Exception ignored){}
            return null;}
    }
    /** Before the first change of a day, the cloud copy as it stood is kept under that day's name. */
    private static void keepDaily(Context c,String token,String id){
        String day=DaySteps.todayKey();if(day.equals(p(c).getString("day","")))return;
        try{JSONArray have=list(token,"name contains '"+DAILY+"'");boolean done=false;for(int i=0;i<have.length();i++)if(have.getJSONObject(i).optString("name").contains(day))done=true;
            if(!done)call("POST","/drive/v3/files/"+id+"/copy?fields=id",token,"application/json",new JSONObject().put("name",DAILY+day+".json.gz").put("parents",new JSONArray().put("appDataFolder")).toString().getBytes("UTF-8"));
            for(int i=done?KEEP_DAYS:KEEP_DAYS-1;i<have.length();i++)call("DELETE","/drive/v3/files/"+have.getJSONObject(i).getString("id"),token,null,null);
            p(c).edit().putString("day",day).apply();}catch(Exception e){android.util.Log.w("KadammBackup","daily copy: "+e.getMessage());}
    }
    /** Removes every Kadamm file from the Google account. */
    static void deleteCloud(Context context,Done done){
        Context c=context.getApplicationContext();
        new Thread(()->{String err=null;try{String t=token(c);JSONArray a=list(t,"trashed=false");for(int i=0;i<a.length();i++)call("DELETE","/drive/v3/files/"+a.getJSONObject(i).getString("id"),t,null,null);unlink(c);}catch(Throwable e){err=explain(e);}
            String fe=err;new Handler(Looper.getMainLooper()).post(()->done.done(fe,null));},"KadammBackup").start();
    }

    // ---- Google ----
    /** A fresh access token without any screen; Google keeps it and renews it by itself. */
    static String token(Context c)throws Exception{
        try{AuthorizationResult r=Tasks.await(Identity.getAuthorizationClient(c).authorize(request(email(c))),30,java.util.concurrent.TimeUnit.SECONDS);
            if(r.hasResolution()||r.getAccessToken()==null)throw new SignIn("needs consent");return r.getAccessToken();}
        catch(java.util.concurrent.ExecutionException e){throw e.getCause() instanceof Exception?(Exception)e.getCause():e;}
        catch(java.util.concurrent.TimeoutException e){throw new java.io.IOException("timeout");}
    }
    /** The name on the Google account, or "" when it can't be read. */
    static String displayName(Context c){try{return new JSONObject(new String(call("GET","/drive/v3/about?fields=user(displayName)",token(c),null,null),"UTF-8")).getJSONObject("user").optString("displayName","");}catch(Exception e){return "";}}

    static final class Http extends java.io.IOException { final int code;Http(int code,String body){super("HTTP "+code+" "+body);this.code=code;} }
    private static JSONArray list(String token,String q)throws Exception{
        return new JSONObject(new String(call("GET","/drive/v3/files?spaces=appDataFolder&orderBy="+URLEncoder.encode("modifiedTime desc","UTF-8")+"&pageSize=100&fields="+URLEncoder.encode("files(id,name,md5Checksum,size,modifiedTime,appProperties)","UTF-8")+"&q="+URLEncoder.encode(q,"UTF-8"),token,null,null),"UTF-8")).getJSONArray("files");
    }
    /** A resumable upload, which Drive needs above 5 MB: the details first, then the bytes to the address it gives. */
    private static JSONObject upload(String token,String id,byte[] data,int sessions,String device)throws Exception{
        JSONObject meta=new JSONObject().put("name",FILE).put("appProperties",new JSONObject().put("sessions",String.valueOf(sessions)).put("device",device));if(id==null)meta.put("parents",new JSONArray().put("appDataFolder"));
        HttpURLConnection h=open(id==null?"POST":"PATCH",host+"/upload/drive/v3/files"+(id==null?"":"/"+id)+"?uploadType=resumable&fields=id,md5Checksum",token,"application/json; charset=UTF-8",meta.toString().getBytes("UTF-8"));String to;
        try{check(h);to=h.getHeaderField("Location");}finally{h.disconnect();}
        if(to==null)throw new java.io.IOException("no upload address");
        h=open("PUT",to,token,"application/gzip",data);try{check(h);return new JSONObject(new String(all(h.getInputStream()),"UTF-8"));}finally{h.disconnect();}
    }
    private static byte[] call(String method,String path,String token,String type,byte[] body)throws Exception{HttpURLConnection h=open(method,host+path,token,type,body);try{check(h);return h.getResponseCode()==204?new byte[0]:all(h.getInputStream());}finally{h.disconnect();}}
    private static HttpURLConnection open(String method,String url,String token,String type,byte[] body)throws Exception{
        HttpURLConnection h=(HttpURLConnection)new URL(url).openConnection();h.setRequestMethod(method);h.setConnectTimeout(15000);h.setReadTimeout(60000);h.setUseCaches(false);h.setRequestProperty("Authorization","Bearer "+token);
        if(body!=null){h.setDoOutput(true);h.setRequestProperty("Content-Type",type);h.setFixedLengthStreamingMode(body.length);try(OutputStream o=h.getOutputStream()){o.write(body);}}return h;
    }
    private static void check(HttpURLConnection h)throws Exception{int s=h.getResponseCode();if(s>=200&&s<300)return;InputStream e=h.getErrorStream();String b=e==null?"":new String(all(e),"UTF-8");if(s==401)throw new SignIn(b);throw new Http(s,b.replaceAll("\\s+"," "));}
    private static byte[] all(InputStream in)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))>0)o.write(b,0,n);return o.toByteArray();}
    static byte[] pack(Context c,JSONObject root)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();try(GZIPOutputStream g=new GZIPOutputStream(o)){Snapshot.write(c,root,g);}return o.toByteArray();}
    static JSONObject open(byte[] b,java.io.File spool)throws Exception{try(GZIPInputStream g=new GZIPInputStream(new ByteArrayInputStream(b))){JSONObject o=Snapshot.read(g,spool);if(!"Kadamm".equals(o.optString("app")))throw new IllegalStateException("not a Kadamm backup");return o;}}
    private static String hex(String alg,byte[] b)throws Exception{StringBuilder s=new StringBuilder();for(byte x:java.security.MessageDigest.getInstance(alg).digest(b))s.append(String.format("%02x",x));return s.toString();}
    private static String md5(byte[] b)throws Exception{return hex("MD5",b);}
    private static String sha(byte[] b)throws Exception{return hex("SHA-256",b);}
}
