package com.stride.run;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Everything Kadamm knows about you as one JSON document, and how two of them are joined. Used by the Google backup
 * (DriveSync) and by the backup file in Storage.
 *
 * Merging never loses anything: sessions, routes and lab reports are joined by id, days keep the higher count, and
 * something only one side has is kept. The only things that go are ones you deleted, which are remembered ("deleted")
 * so another phone, or the backup, doesn't bring them back.
 *
 * What belongs to one phone stays on it: sensor readings, permission questions, sync times, passwords.
 */
final class Snapshot {
    private Snapshot() {}
    static final int FORMAT=2;
    /** True while a backup is being joined in, so Health Connect reads don't write over it. */
    static volatile boolean applying=false;
    /** Held by whoever rewrites the saved sessions. */
    static final Object HISTORY=new Object();

    /** Copied whole. The rest are handled key by key below. */
    private static final String[] WHOLE={"kadamm_history","kadamm_routes","kadamm_labs","kadamm_streets","kadamm_badges","kadamm_coach","kadamm_alerts","kadamm_sleep","kadamm_settings"};
    private static final Map<String,List<String>> ONLY=new HashMap<>();
    static{
        ONLY.put(DaySteps.PREFS,Arrays.asList("days","hours","vehRemoved","vehRemovedHours","sits2"));
        ONLY.put("kadamm_health",Arrays.asList("healthDays","minuteDays","watchDays","watchFloors","bpManual","restoredDays","vitalsArchive","healthMetres","healthKcalDays"));
    }
    private static final Set<String> PHONE_ONLY=new HashSet<>(Arrays.asList("stepPermAsked","stepPermDenied","locAsked","notifyAsked","batteryAsked","accessHiddenUntil","introAt",
        "problemAt","problemSeen","importedAt","importedDays","sessionsSent","summarySent","weeklySent","inactiveNudgeAt","apiSince"));

    static SharedPreferences sync(Context c){return c.getSharedPreferences("kadamm_sync",Context.MODE_PRIVATE);}
    private static SharedPreferences p(Context c,String name){return c.getSharedPreferences(name,Context.MODE_PRIVATE);}
    private static JSONObject obj(String s){try{return new JSONObject(s==null||s.isEmpty()?"{}":s);}catch(Exception e){return new JSONObject();}}
    private static JSONArray arr(String s){try{return new JSONArray(s==null||s.isEmpty()?"[]":s);}catch(Exception e){return new JSONArray();}}
    /** A number that names this installation: a backup written by another one is another phone's. */
    static synchronized String device(Context c){String d=sync(c).getString("device","");if(d.isEmpty()){d=java.util.UUID.randomUUID().toString();sync(c).edit().putString("device",d).apply();}return d;}

    // ---- Deleted things ----
    /** Remembers that you deleted something: kind is sessions, routes, reports, friends, sleep or days. */
    static void deleted(Context c,String kind,Iterable<?> ids){
        synchronized(HISTORY){try{JSONObject all=obj(sync(c).getString("deleted","{}")),k=all.optJSONObject(kind);if(k==null){k=new JSONObject();all.put(kind,k);}
            long now=System.currentTimeMillis();for(Object id:ids)k.put(String.valueOf(id),now);sync(c).edit().putString("deleted",all.toString()).apply();}catch(Exception ignored){}}
    }
    static void deleted(Context c,String kind,Object id){deleted(c,kind,java.util.Collections.singletonList(id));}
    /** Deletes sessions and remembers it. */
    static void deleteSessions(Context c,Set<Long> ids){
        deleted(c,"sessions",ids);
        synchronized(HISTORY){Sessions.change(java.util.Collections.emptyList(),ids);}
    }
    private static boolean dead(JSONObject gone,String id){return gone!=null&&gone.optLong(id)>0;}
    /** Takes back a deletion, when the same thing is added again on purpose (an import): kept as a negative time, so it wins over the older one. */
    private static void undeleted(Context c,String kind,Set<Long> ids){
        try{JSONObject all=obj(sync(c).getString("deleted","{}")),k=all.optJSONObject(kind);if(k==null)return;for(Long id:ids)if(k.has(String.valueOf(id)))k.put(String.valueOf(id),-System.currentTimeMillis());sync(c).edit().putString("deleted",all.toString()).apply();}catch(Exception ignored){}
    }
    /**
     * Saves sessions that were read a while ago and added to (heart rate, weather, an import). The saved list is read
     * again first, so a session finished, restored or deleted in the meantime isn't undone. New ids are only added when
     * addNew is set.
     */
    static void updateSessions(Context c,JSONArray edited,boolean addNew){
        synchronized(HISTORY){
            Set<Long> have=new HashSet<>(),added=new HashSet<>();JSONArray now=Sessions.all(c);for(int i=0;i<now.length();i++)have.add(now.optJSONObject(i).optLong("id"));
            java.util.LinkedHashMap<Long,JSONObject> put=new java.util.LinkedHashMap<>();
            for(int i=0;i<edited.length();i++){JSONObject o=edited.optJSONObject(i);if(o==null)continue;long id=o.optLong("id");if(have.contains(id))put.put(id,o);else if(addNew&&added.add(id))put.put(id,o);}
            if(!added.isEmpty())undeleted(c,"sessions",added);Sessions.change(put.values(),java.util.Collections.emptySet());
        }
    }
    /** Sets only these fields of these sessions, on the copy saved now: a rename made while a sync was reading stays. */
    static void patchSessions(Context c,Map<Long,JSONObject> fields)throws Exception{
        synchronized(HISTORY){List<JSONObject> put=new java.util.ArrayList<>();
            for(Map.Entry<Long,JSONObject> e:fields.entrySet()){JSONObject s=Sessions.copy(c,e.getKey());if(s==null)continue;for(Iterator<String> i=e.getValue().keys();i.hasNext();){String k=i.next();s.put(k,e.getValue().get(k));}put.add(s);}
            Sessions.change(put,java.util.Collections.emptySet());}
    }
    // ---- Writing ----
    private static final String HERE="@@KADAMM-SESSIONS@@";
    /** Writes what {@link #export} made, with every session in its place. The file is the same as before 11.4. */
    static void write(Context c,JSONObject root,java.io.OutputStream out)throws Exception{
        String t=root.toString();int i=t.indexOf(HERE);java.io.Writer w=new java.io.BufferedWriter(new java.io.OutputStreamWriter(out,"UTF-8"),65536);
        w.write(t,0,i);Sessions.writeAll(c,w,true);w.write(t,i+HERE.length(),t.length()-i-HERE.length());w.flush();
    }
    /** Tells two exports apart without writing them out. */
    static String print(Context c,JSONObject root){return root.toString()+Sessions.sig(c);}
    /**
     * Reads a backup. The sessions, which can be most of it, go to the file {@code spool} and are joined in from there
     * one at a time; the rest is returned, with the file's path under "sessionsFile".
     */
    static JSONObject read(java.io.InputStream in,File spool)throws Exception{
        java.io.Reader r=new java.io.BufferedReader(new java.io.InputStreamReader(in,"UTF-8"),65536);StringBuilder b=new StringBuilder();String at="\"sessions\":[\"s\",\"";int hit=0,x;boolean found=false;
        while((x=r.read())>=0){char ch=(char)x;b.append(ch);if(found)continue;hit=ch==at.charAt(hit)?hit+1:ch==at.charAt(0)?1:0;if(hit<at.length())continue;found=true;
            try(java.io.Writer w=new java.io.BufferedWriter(new java.io.OutputStreamWriter(new java.io.FileOutputStream(spool),"UTF-8"),65536)){
                while(true){x=r.read();if(x<0)throw new java.io.EOFException("backup cut short");if(x=='"')break;if(x!='\\'){w.write(x);continue;}
                    x=r.read();switch(x){case 'n':w.write('\n');break;case 't':w.write('\t');break;case 'r':w.write('\r');break;case 'b':w.write('\b');break;case 'f':w.write('\f');break;
                        case 'u':{int v=0;for(int i=0;i<4;i++)v=v*16+Character.digit(r.read(),16);w.write(v);break;}default:if(x<0)throw new java.io.EOFException("backup cut short");w.write(x);}}}
            b.append('"');}
        JSONObject root=new JSONObject(b.toString());if(found)root.put("sessionsFile",spool.getPath());return root;
    }
    static File spool(Context c){return new File(c.getCacheDir(),"restore-"+System.nanoTime()+".json");}
    static JSONObject export(Context c)throws Exception{
        archiveVitals(c);
        JSONObject root=new JSONObject().put("app","Kadamm").put("format",FORMAT).put("version",c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName)
            .put("savedAt",System.currentTimeMillis()).put("device",device(c)).put("model",android.os.Build.MODEL);
        JSONObject prefs=new JSONObject();
        for(String n:WHOLE)prefs.put(n,encode(p(c,n).getAll(),null));
        // The sessions themselves are put in by write(), one at a time: a long history as one text wouldn't fit in memory.
        prefs.getJSONObject("kadamm_history").put("sessions",new JSONArray().put("s").put(HERE));
        for(Map.Entry<String,List<String>> e:ONLY.entrySet())prefs.put(e.getKey(),encode(p(c,e.getKey()).getAll(),e.getValue()));
        // Day totals as this phone shows them: another phone can't work them out from its own sensor or Health Connect.
        root.put("prefs",prefs).put("totals",new JSONObject(new TreeMap<>(DaySteps.allDayTotals(c)))).put("deleted",obj(sync(c).getString("deleted","{}")));
        LocalAccount.Account a=LocalAccount.current(c);if(a!=null){JSONObject me=new JSONObject().put("name",a.name).put("email",a.email);File f=LocalAccount.photo(c);
            if(f!=null&&f.length()<2000000)try(FileInputStream in=new FileInputStream(f)){byte[] b=new byte[(int)f.length()];int at=0,n;while(at<b.length&&(n=in.read(b,at,b.length-at))>0)at+=n;me.put("photo",Base64.encodeToString(b,Base64.NO_WRAP));}root.put("profile",me);}
        return root;
    }
    private static JSONObject encode(Map<String,?> all,List<String> only)throws Exception{
        JSONObject o=new JSONObject();
        for(Map.Entry<String,?> e:new TreeMap<>(all).entrySet()){String k=e.getKey();Object v=e.getValue();if(v==null||PHONE_ONLY.contains(k)||only!=null&&!only.contains(k))continue;
            if(v instanceof Set){JSONArray a=new JSONArray();for(Object x:new java.util.TreeSet<>((Set<?>)v))a.put(x);o.put(k,new JSONArray().put("set").put(a));}
            else o.put(k,new JSONArray().put(v instanceof Boolean?"b":v instanceof Integer?"i":v instanceof Long?"l":v instanceof Float?"f":"s").put(v instanceof Float?(Object)(double)(Float)v:v));}
        return o;
    }
    private static Object decode(JSONArray tv){
        switch(tv.optString(0)){case "b":return tv.optBoolean(1);case "i":return tv.optInt(1);case "l":return tv.optLong(1);case "f":return (float)tv.optDouble(1);
            case "set":{Set<String> s=new HashSet<>();JSONArray a=tv.optJSONArray(1);for(int i=0;a!=null&&i<a.length();i++)s.add(a.optString(i));return s;}
            default:return tv.optString(1);}
    }
    private static void put(SharedPreferences.Editor e,String k,Object v){
        if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Float)e.putFloat(k,(Float)v);
        else if(v instanceof Set){Set<String> s=new HashSet<>();for(Object x:(Set<?>)v)s.add(String.valueOf(x));e.putStringSet(k,s);}else e.putString(k,String.valueOf(v));
    }

    // ---- Joining ----
    static final class Result { /** A new copy was uploaded; false when Google already had everything. */ boolean saved; int sessions,days,routes,reports;boolean settings; boolean any(){return sessions+days+routes+reports>0;} }

    /** Joins a backup into what's on this phone. Off the main thread; waits for a Health Connect read to finish first. */
    static Result merge(Context context,JSONObject root)throws Exception{
        Context c=context.getApplicationContext();if(!"Kadamm".equals(root.optString("app")))throw new IllegalArgumentException("That isn't a Kadamm backup");
        if(root.optInt("format")>FORMAT)throw new IllegalArgumentException("This backup was made by a newer Kadamm. Update the app first.");
        applying=true;
        try{
            for(int i=0;i<240&&(HealthSync.isRunning()||HealthImport.isRunning());i++)Thread.sleep(250);
            Result r=new Result();JSONObject prefs=root.getJSONObject("prefs");boolean other=!device(c).equals(root.optString("device"));
            Map<String,Long> before=DaySteps.allDayTotals(c);
            JSONObject gone=joinDeleted(c,root.optJSONObject("deleted"));
            joinSessions(c,root,gone,r);joinList(c,"kadamm_routes","routes",prefs,gone,"id",r);joinList(c,"kadamm_labs","reports",prefs,gone,"id",r);joinList(c,"kadamm_coach","friends",prefs,gone,"code",r);
            JSONObject days=gone.optJSONObject("days");
            joinSteps(c,prefs.optJSONObject(DaySteps.PREFS),days);
            joinHealth(c,prefs.optJSONObject("kadamm_health"),root.optJSONObject("totals"),days,other);
            joinSleep(c,prefs.optJSONObject("kadamm_sleep"),gone.optJSONObject("sleep"));
            joinKeys(c,"kadamm_streets",prefs);joinKeys(c,"kadamm_alerts",prefs);joinKeys(c,"kadamm_badges",prefs);joinKeys(c,"kadamm_coach",prefs);
            r.settings=joinSettings(c,prefs.optJSONObject("kadamm_settings"));
            joinProfile(c,root.optJSONObject("profile"));
            for(Map.Entry<String,Long> e:DaySteps.allDayTotals(c).entrySet())if(e.getValue()>0){Long b=before.get(e.getKey());if(b==null||b==0)r.days++;}
            return r;
        }finally{applying=false;String f=root.optString("sessionsFile","");if(!f.isEmpty())new File(f).delete();}
    }
    private static String text(JSONObject prefs,String key){JSONArray tv=prefs==null?null:prefs.optJSONArray(key);return tv==null?null:tv.optString(1);}

    private static JSONObject joinDeleted(Context c,JSONObject in)throws Exception{
        synchronized(HISTORY){JSONObject mine=obj(sync(c).getString("deleted","{}"));
            if(in!=null){for(Iterator<String> k=in.keys();k.hasNext();){String kind=k.next();JSONObject a=in.optJSONObject(kind),b=mine.optJSONObject(kind);if(a==null)continue;if(b==null){b=new JSONObject();mine.put(kind,b);}
                for(Iterator<String> i=a.keys();i.hasNext();){String id=i.next();if(Math.abs(a.optLong(id))>Math.abs(b.optLong(id)))b.put(id,a.optLong(id));}}
                sync(c).edit().putString("deleted",mine.toString()).apply();}
            return mine;}
    }
    /** Lists of things with an id. When both sides changed the same one, this phone's version stays, with any detail only the other has. */
    private static void joinList(Context c,String file,String key,JSONObject prefs,JSONObject gone,String idKey,Result r)throws Exception{
        JSONArray in=arr(text(prefs.optJSONObject(file),key));JSONObject dead=gone.optJSONObject(key);
        synchronized(HISTORY){
            SharedPreferences p=p(c,file);JSONArray mine=arr(p.getString(key,"[]"));JSONObject base=obj(sync(c).getString("base_"+key,"{}"));
            java.util.LinkedHashMap<String,JSONObject> out=new java.util.LinkedHashMap<>();
            for(int i=0;i<mine.length();i++){JSONObject o=mine.optJSONObject(i);if(o!=null&&!dead(dead,o.optString(idKey)))out.put(o.optString(idKey),o);}
            int added=0;
            for(int i=0;i<in.length();i++){JSONObject o=in.optJSONObject(i);if(o==null)continue;String id=o.optString(idKey);if(dead(dead,id))continue;
                JSONObject m=out.get(id);
                if(m==null){out.put(id,o);added++;continue;}
                // Unchanged here since the last sync, so the other side's version is the newer one.
                if(base.has(id)&&base.optInt(id)==m.toString().hashCode()){out.put(id,o);continue;}
                for(Iterator<String> k=o.keys();k.hasNext();){String f=k.next();if(!m.has(f))m.put(f,o.get(f));}}
            p.edit().putString(key,new JSONArray(out.values()).toString()).apply();
            if(key.equals("routes"))r.routes=added;else if(key.equals("reports"))r.reports=added;
        }
    }
    /** The same for sessions, read one at a time and saved in batches, so any length of history fits in memory. */
    private static void joinSessions(Context c,JSONObject root,JSONObject gone,Result r)throws Exception{
        String file=root.optString("sessionsFile",""),text=file.isEmpty()?text(root.getJSONObject("prefs").optJSONObject("kadamm_history"),"sessions"):null;if(file.isEmpty()&&text==null)return;
        JSONObject dead=gone.optJSONObject("sessions");
        synchronized(HISTORY){
            JSONObject base=obj(sync(c).getString("base_sessions","{}"));Map<Long,JSONObject> have=new HashMap<>();TreeMap<Long,List<JSONObject>> when=new TreeMap<>();Set<Long> drop=new HashSet<>();
            JSONArray mine=Sessions.all(c);for(int i=0;i<mine.length();i++){JSONObject o=mine.optJSONObject(i);long id=o.optLong("id");if(dead(dead,String.valueOf(id))){drop.add(id);continue;}have.put(id,o);note(when,o);}
            Sessions.change(java.util.Collections.emptyList(),drop);
            java.util.LinkedHashMap<Long,JSONObject> put=new java.util.LinkedHashMap<>();int[] added={0};
            try(java.io.Reader in=text!=null?new java.io.StringReader(text):new java.io.BufferedReader(new java.io.InputStreamReader(new FileInputStream(file),"UTF-8"),65536)){
                Sessions.readAll(in,o->{
                    long id=o.optLong("id");if(id==0||dead(dead,String.valueOf(id)))return;JSONObject m=have.get(id);
                    if(m==null){Set<Long> out=new HashSet<>();JSONObject twin=twin(when,o);
                        // The same walk already here under another id: one is an import from a health app (a new phone imports before it restores).
                        if(twin!=null){if(o.optBoolean("imported"))return;long t=twin.optLong("id");have.remove(t);put.remove(t);out.add(t);when.get(twin.optLong("startTimeMs")).remove(twin);Sessions.change(java.util.Collections.emptyList(),out);added[0]--;}
                        // Only its times are needed later, not the whole session.
                        JSONObject s=new JSONObject().put("id",id).put("startTimeMs",o.optLong("startTimeMs")).put("endTimeMs",o.optLong("endTimeMs")).put("imported",o.optBoolean("imported"));have.put(id,s);note(when,s);put.put(id,o);added[0]++;}
                    // Unchanged here since the last sync, so the other side's version is the newer one.
                    else if(m instanceof Sessions.Session&&base.has(String.valueOf(id))&&base.optInt(String.valueOf(id))==((Sessions.Session)m).hash){if(((Sessions.Session)m).hash!=o.toString().hashCode())put.put(id,o);}
                    else if(m instanceof Sessions.Session){JSONObject w=null;for(Iterator<String> k=o.keys();k.hasNext();){String f=k.next();if(m.has(f))continue;if(w==null)w=((Sessions.Session)m).whole();w.put(f,o.get(f));}if(w!=null)put.put(id,w);}
                    if(put.size()>=500){Sessions.change(put.values(),java.util.Collections.emptySet());put.clear();}
                });}
            Sessions.change(put.values(),java.util.Collections.emptySet());r.sessions=Math.max(0,added[0]);
        }
    }
    private static void note(TreeMap<Long,List<JSONObject>> when,JSONObject o){long s=o.optLong("startTimeMs");List<JSONObject> l=when.get(s);if(l==null)when.put(s,l=new java.util.ArrayList<>());l.add(o);}
    private static JSONObject twin(TreeMap<Long,List<JSONObject>> when,JSONObject o){
        long s=o.optLong("startTimeMs"),e=o.optLong("endTimeMs");if(s<=0)return null;
        for(List<JSONObject> l:when.subMap(s-119999,true,s+119999,true).values())for(JSONObject m:l)if((m.optBoolean("imported")||o.optBoolean("imported"))&&Math.abs(m.optLong("endTimeMs")-e)<120000)return m;
        return null;
    }
    /**
     * What each item looks like now, taken just before a backup and applied once it's saved: later it tells which side
     * changed something since.
     */
    static SharedPreferences.Editor baseline(Context c){
        SharedPreferences.Editor e=sync(c).edit();
        try{for(String[] k:new String[][]{{"kadamm_routes","routes"},{"kadamm_labs","reports"}}){
            JSONArray a=arr(p(c,k[0]).getString(k[1],"[]"));JSONObject b=new JSONObject();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)b.put(o.optString("id"),o.toString().hashCode());}e.putString("base_"+k[1],b.toString());}
            JSONArray a=Sessions.all(c);JSONObject b=new JSONObject();for(int i=0;i<a.length();i++){Sessions.Session s=(Sessions.Session)a.opt(i);b.put(s.optString("id"),s.hash);}e.putString("base_sessions",b.toString());
            e.putString("base_settings",encode(p(c,"kadamm_settings").getAll(),null).toString());}catch(Exception ignored){}
        return e;
    }

    private static void joinSteps(Context c,JSONObject in,JSONObject dead)throws Exception{
        if(in==null)return;JSONObject days=obj(text(in,"days")),part[]={obj(text(in,"hours")),obj(text(in,"vehRemoved")),obj(text(in,"vehRemovedHours")),obj(text(in,"sits2"))};
        DaySteps.join(c,days,part,new String[]{"hours","vehRemoved","vehRemovedHours","sits2"},dead);
    }
    private static void joinHealth(Context c,JSONObject in,JSONObject totals,JSONObject dead,boolean other)throws Exception{
        SharedPreferences h=p(c,"kadamm_health");SharedPreferences.Editor e=h.edit();String today=DaySteps.todayKey();
        for(String k:new String[]{"healthDays","watchDays","watchFloors","restoredDays","healthMetres","healthKcalDays"}){JSONObject mine=obj(h.getString(k,"{}")),a=in==null?new JSONObject():obj(text(in,k));
            // Another phone's totals for finished days. Health Connect on this phone may know less, and rewrites healthDays.
            if(k.equals("restoredDays")&&other&&totals!=null)for(Iterator<String> i=totals.keys();i.hasNext();){String d=i.next();if(d.compareTo(today)<0)a.put(d,Math.max(a.optLong(d),totals.optLong(d)));}
            for(Iterator<String> i=a.keys();i.hasNext();){String d=i.next();if(a.optLong(d)>mine.optLong(d,-1))mine.put(d,a.optLong(d));}
            drop(mine,dead);e.putString(k,mine.toString());}
        if(in!=null){
            JSONObject mine=obj(h.getString("minuteDays","{}")),a=obj(text(in,"minuteDays"));
            for(Iterator<String> i=a.keys();i.hasNext();){String d=i.next();JSONObject m=mine.optJSONObject(d),o=a.optJSONObject(d);if(o!=null&&(m==null||m.has("empty")))mine.put(d,o);}
            drop(mine,dead);e.putString("minuteDays",mine.toString());
            e.putString("bpManual",fill(obj(h.getString("bpManual","{}")),obj(text(in,"bpManual"))).toString());
            JSONObject arc=fill(obj(h.getString("vitalsArchive","{}")),obj(text(in,"vitalsArchive")));e.putString("vitalsArchive",arc.toString());
            e.putString("vitals",withArchive(obj(h.getString("vitals","{}")),arc).toString());
        }
        e.apply();
    }
    private static void drop(JSONObject o,JSONObject dead){if(dead!=null)for(Iterator<String> i=dead.keys();i.hasNext();){String d=i.next();if(dead(dead,d)&&!d.equals(DaySteps.todayKey()))o.remove(d);}}
    /** Adds what only b has to a, inside nested objects too. */
    private static JSONObject fill(JSONObject a,JSONObject b)throws Exception{
        for(Iterator<String> i=b.keys();i.hasNext();){String k=i.next();Object x=a.opt(k),y=b.get(k);if(x==null)a.put(k,y);else if(x instanceof JSONObject&&y instanceof JSONObject)fill((JSONObject)x,(JSONObject)y);}return a;
    }
    // ---- Watch measurements ----
    // Health Connect is read for the last weeks only, and a new phone's is empty. Every day's values are kept here too.
    private static boolean isDay(String k){return k.length()==10&&k.charAt(4)=='-'&&k.charAt(7)=='-';}
    private static synchronized void archiveVitals(Context c){
        try{SharedPreferences h=p(c,"kadamm_health");JSONObject v=obj(h.getString("vitals","{}")),a=obj(h.getString("vitalsArchive","{}"));
            for(Iterator<String> i=v.keys();i.hasNext();){String m=i.next();JSONObject days=v.optJSONObject(m);if(days==null)continue;
                for(Iterator<String> d=days.keys();d.hasNext();){String day=d.next();if(!isDay(day))continue;JSONObject to=a.optJSONObject(m);if(to==null){to=new JSONObject();a.put(m,to);}to.put(day,days.get(day));}}
            h.edit().putString("vitalsArchive",a.toString()).apply();}catch(Exception ignored){}
    }
    private static JSONObject withArchive(JSONObject v,JSONObject a)throws Exception{
        for(Iterator<String> i=a.keys();i.hasNext();){String m=i.next();JSONObject from=a.optJSONObject(m),to=v.optJSONObject(m);if(from==null||v.has(m)&&to==null)continue;if(to==null){to=new JSONObject();v.put(m,to);}
            for(Iterator<String> d=from.keys();d.hasNext();){String day=d.next();if(!to.has(day))to.put(day,from.get(day));}}
        return v;
    }
    /** What Health Connect just gave, plus the kept days it no longer (or, on a new phone, never) had. */
    static String withArchive(Context c,JSONObject vitals){try{return withArchive(vitals,obj(p(c,"kadamm_health").getString("vitalsArchive","{}"))).toString();}catch(Exception e){return vitals.toString();}}

    private static void joinSleep(Context c,JSONObject in,JSONObject dead)throws Exception{
        if(in==null)return;SharedPreferences p=p(c,"kadamm_sleep");JSONObject man=fill(obj(p.getString("manual","{}")),obj(text(in,"manual")));if(dead!=null)for(Iterator<String> i=dead.keys();i.hasNext();){String d=i.next();if(dead(dead,d))man.remove(d);}
        JSONArray api=arr(p.getString("api","[]")),more=arr(text(in,"api"));Set<String> have=new HashSet<>();for(int i=0;i<api.length();i++)have.add(String.valueOf(api.opt(i)));for(int i=0;i<more.length();i++)if(have.add(String.valueOf(more.opt(i))))api.put(more.opt(i));
        p.edit().putString("manual",man.toString()).putString("api",api.toString()).apply();
    }
    /** Flat stores: what's missing here is added, badges seen are joined, and a day's challenges keep the higher count. */
    private static void joinKeys(Context c,String file,JSONObject prefs){
        JSONObject in=prefs.optJSONObject(file);if(in==null)return;SharedPreferences p=p(c,file);Map<String,?> mine=p.getAll();SharedPreferences.Editor e=p.edit();
        boolean first=!sync(c).contains("base_settings");   // a new phone has already picked its own challenges for today; yours win
        for(Iterator<String> i=in.keys();i.hasNext();){String k=i.next();JSONArray tv=in.optJSONArray(k);if(tv==null||k.equals("friends"))continue;Object v=decode(tv),m=mine.get(k);
            if(m==null)put(e,k,v);
            else if(m instanceof Set&&v instanceof Set){Set<Object> s=new HashSet<>((Set<?>)m);s.addAll((Set<?>)v);put(e,k,s);}
            else if(first&&k.startsWith("set_"))put(e,k,v);
            else if(k.startsWith("done_")&&m instanceof Integer&&v instanceof Integer&&(Integer)v>(Integer)m)put(e,k,v);}
        e.apply();
    }
    /** The first time, the backup's settings win (a new phone only has defaults). After that, whichever side changed one. */
    private static boolean joinSettings(Context c,JSONObject in)throws Exception{
        if(in==null)return false;SharedPreferences p=p(c,"kadamm_settings");String b=sync(c).getString("base_settings",null);JSONObject base=b==null?null:obj(b),now=encode(p.getAll(),null);SharedPreferences.Editor e=p.edit();boolean any=false;
        for(Iterator<String> i=in.keys();i.hasNext();){String k=i.next();JSONArray tv=in.optJSONArray(k);if(tv==null||PHONE_ONLY.contains(k))continue;String theirs=tv.toString(),mine=now.has(k)?now.get(k).toString():null;if(theirs.equals(mine))continue;
            if(k.equals("weights")&&mine!=null){e.putString(k,fill(obj(p.getString(k,"{}")),obj(tv.optString(1))).toString());any=true;continue;}
            boolean changedHere=base!=null&&mine!=null&&!(base.has(k)&&base.get(k).toString().equals(mine));
            if(!changedHere){put(e,k,decode(tv));any=true;}}
        e.apply();return any;
    }
    private static void joinProfile(Context c,JSONObject me)throws Exception{
        if(me==null||LocalAccount.current(c)==null)return;
        if(LocalAccount.photo(c)==null&&me.has("photo")){File f=new File(c.getFilesDir(),"avatar-"+System.currentTimeMillis()+".jpg");try(FileOutputStream o=new FileOutputStream(f)){o.write(Base64.decode(me.getString("photo"),Base64.NO_WRAP));}LocalAccount.setPhoto(c,f);}
    }
}
