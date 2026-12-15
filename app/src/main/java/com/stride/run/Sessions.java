package com.stride.run;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.StringReader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The saved sessions, one database row each, so a history of tens of thousands stays quick: saving or changing one
 * writes one row, and only the small details of every session are kept in memory. The long lists ({@link #BIG}: route,
 * heart rate, timeline…) are stored compressed beside them and read when a session is opened.
 *
 * Every session handed out is a {@link Session}, a JSONObject that fetches its long lists by itself when asked, so
 * screens use it like any other. {@link #size} and {@link #bigSig} answer "how long is the route" without reading it.
 * Until 11.3.1 all of it was one text in SharedPreferences; {@link #moveOld} brings that over once.
 */
final class Sessions extends SQLiteOpenHelper {
    /** Kept apart from the small details. */
    static final String[] BIG={"route","timeline","hr","hrAfter","hcMin"};
    /** In a Session's own details: which long lists it has and their sizes, "route=5120|hr=90:[1335,104]|". */
    private static final String MARK="_big";
    private static final String TAG="KadammSessions";
    /** The app, set when the process starts (CrashGuard). */
    static volatile Context app;
    private static volatile Sessions helper;
    private Sessions(Context c){super(c,"kadamm_sessions.db",null,1,d->{
        // Android deletes a damaged database; keep its file aside first.
        File f=new File(d.getPath());if(f.exists())f.renameTo(new File(f.getPath()+".damaged-"+System.currentTimeMillis()));Log.e(TAG,"database damaged, set aside");new android.database.DefaultDatabaseErrorHandler().onCorruption(d);});setWriteAheadLoggingEnabled(true);}
    @Override public void onConfigure(SQLiteDatabase d){d.execSQL("PRAGMA synchronous=FULL");}
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE s(id INTEGER PRIMARY KEY,h INTEGER NOT NULL,n INTEGER NOT NULL,light TEXT NOT NULL)");
        d.execSQL("CREATE TABLE big(id INTEGER PRIMARY KEY,data BLOB NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int from,int to){}

    // ---- One session ----
    private static boolean big(String k){for(String b:BIG)if(b.equals(k))return true;return false;}
    private static Object value(Object v){return v==JSONObject.NULL?null:v;}
    static final class Session extends JSONObject {
        private long sid;
        /** Hash of the whole text and its length, as saved. */
        int hash,bytes;
        private String mark(){Object m=super.opt(MARK);return m instanceof String?(String)m:"";}
        private boolean away(String k){return mark().contains(k+"=");}
        private void forget(String k)throws JSONException{String m=mark();int i=m.indexOf(k+"=");if(i<0)return;String r=m.substring(0,i)+m.substring(m.indexOf('|',i)+1);if(r.isEmpty())super.remove(MARK);else super.put(MARK,r);}
        @Override public Object opt(String k){Object v=super.opt(k);return v==null&&k!=null&&big(k)&&away(k)?fetch(sid).opt(k):v;}
        @Override public Object get(String k)throws JSONException{Object v=opt(k);if(v==null)throw new JSONException("No value for "+k);return v;}
        @Override public boolean has(String k){return super.has(k)||big(k)&&away(k);}
        @Override public boolean isNull(String k){Object v=super.opt(k);return v==JSONObject.NULL||v==null&&!(big(k)&&away(k));}
        @Override public JSONObject put(String k,Object v)throws JSONException{if(v==null){remove(k);return this;}if(big(k))forget(k);return super.put(k,v);}
        @Override public Object remove(String k){Object v=big(k)?opt(k):null;if(big(k))try{forget(k);}catch(JSONException ignored){}Object o=super.remove(k);return o!=null?o:v;}
        @Override public Iterator<String> keys(){return whole().keys();}
        @Override public int length(){return whole().length();}
        @Override public JSONArray names(){return whole().names();}
        @Override public String toString(){return whole().toString();}
        /** Everything, long lists included, as a plain copy. */
        JSONObject whole(){
            try{JSONObject o=new JSONObject(super.toString());o.remove(MARK);String m=mark();if(!m.isEmpty()){JSONObject b=fetch(sid);for(String k:BIG)if(away(k)&&b.has(k))o.put(k,b.get(k));}return o;}
            catch(JSONException e){throw new IllegalStateException(e);}
        }
    }
    /** A plain copy with everything, also of one that went through text and only carries the marks of its long lists. */
    private static JSONObject whole(JSONObject o)throws JSONException{
        if(o instanceof Session)return ((Session)o).whole();Object m=o.opt(MARK);if(!(m instanceof String))return o;
        JSONObject r=new JSONObject(o.toString());r.remove(MARK);JSONObject b=fetch(o.optLong("id"));for(String k:BIG)if(!r.has(k)&&((String)m).contains(k+"=")&&b.has(k))r.put(k,b.get(k));return r;
    }
    /** A list's length and last reading, or a text's length: tells a changed one apart without comparing it all. */
    private static String print(Object v){if(v instanceof JSONArray){JSONArray a=(JSONArray)v;return a.length()==0?"0":a.length()+":"+String.valueOf(a.opt(a.length()-1)).replace('|',' ');}return v==null?"0":String.valueOf(String.valueOf(v).length());}
    private static String print(JSONObject o,String k){
        if(o instanceof Session){String m=((Session)o).mark();int i=m.indexOf(k+"=");if(i>=0)return m.substring(i+k.length()+1,m.indexOf('|',i));return print(((Session)o).opt(k));}return print(o.opt(k));
    }
    /** What the long lists look like, without reading them. */
    static String bigSig(JSONObject o){StringBuilder b=new StringBuilder();for(String k:BIG)b.append(print(o,k)).append('/');return b.toString();}
    /** Length of a text or number of readings in a list, without reading it. */
    static int size(JSONObject o,String k){String p=print(o,k);int i=p.indexOf(':');try{return Integer.parseInt(i<0?p:p.substring(0,i));}catch(NumberFormatException e){return 0;}}
    /** Characters the session takes as text. */
    static int bytes(JSONObject o){return o instanceof Session?((Session)o).bytes:o.toString().length();}

    // The last few sessions opened, so drawing one page doesn't read the same row many times.
    private static final android.util.LruCache<Long,JSONObject> opened=new android.util.LruCache<>(6);
    private static JSONObject fetch(long id){
        JSONObject o=opened.get(id);if(o!=null)return o;o=new JSONObject();
        try(Cursor q=db().rawQuery("SELECT data FROM big WHERE id="+id,null)){if(q.moveToFirst())o=new JSONObject(unzip(q.getBlob(0)));}
        catch(Exception e){Log.w(TAG,"long lists of a session",e);return o;}
        opened.put(id,o);return o;
    }
    private static byte[] zip(String s)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream();try(GZIPOutputStream g=new GZIPOutputStream(o)){g.write(s.getBytes("UTF-8"));}return o.toByteArray();}
    private static String unzip(byte[] b)throws Exception{ByteArrayOutputStream o=new ByteArrayOutputStream(b.length*8);try(GZIPInputStream g=new GZIPInputStream(new ByteArrayInputStream(b))){byte[] t=new byte[16384];int n;while((n=g.read(t))>0)o.write(t,0,n);}return o.toString("UTF-8");}

    // ---- The list in memory ----
    private static final Object LOCK=new Object();
    private static volatile JSONArray list;private static volatile String sig="",routeSig="";
    /** Every session, oldest first. Shared: read it, don't change it. A new list object means something changed. */
    static JSONArray all(Context c){JSONArray a=list;if(a!=null)return a;if(app==null)app=c.getApplicationContext();synchronized(LOCK){if(list==null)publish(loadOrOld());return list;}}
    /** If the old text can't be moved (a full phone, say), it's used as it is and moving is tried again at the next save. */
    private static List<Session> loadOrOld(){
        try{return load();}catch(RuntimeException e){String raw=app.getSharedPreferences("kadamm_history",Context.MODE_PRIVATE).getString("sessions",null);if(raw==null)throw e;Log.w(TAG,"using the old text",e);List<Session> l=new ArrayList<>();
            try{readAll(new StringReader(raw),o->{String t=o.toString();l.add(session(o.optLong("id"),t.hashCode(),t.length(),t));});}catch(Exception x){throw new IllegalStateException(x);}l.sort((x,y)->Long.compare(at(x),at(y)));return l;}
    }
    /** Starts reading the history while the screen is still being set up. */
    static void preload(Context c){app=c.getApplicationContext();Thread t=new Thread(()->{try{all(app);SessionMetrics.preload(app);}catch(Throwable e){Log.w(TAG,"preload",e);}},"KadammHistory");t.start();}
    /** Changes whenever a session does; the same again after a restart. */
    static String sig(Context c){all(c);return sig;}
    /** The same, only for sessions with a route. */
    static String routeSig(Context c){all(c);return routeSig;}
    private static void publish(List<Session> l){
        long a=0,r=0;int n=0;for(Session s:l){a+=s.sid*1000003L^s.hash*31L;if(size(s,"route")>2){n++;r+=s.sid*1000003L^size(s,"route");}}
        JSONArray j=new JSONArray();for(Session s:l)j.put(s);sig=l.size()+":"+a;routeSig=n+":"+r;list=j;
    }
    private static List<Session> current(){List<Session> l=new ArrayList<>();JSONArray a=all(app);for(int i=0;i<a.length();i++)l.add((Session)a.opt(i));return l;}
    private static long at(JSONObject o){return o.optLong("startTimeMs",o.optLong("id"));}

    private static SQLiteDatabase db(){Sessions h=helper;if(h==null)synchronized(LOCK){h=helper;if(h==null){h=new Sessions(app);try{moveOld(h.getWritableDatabase());}catch(RuntimeException e){h.close();throw e;}helper=h;}}return h.getWritableDatabase();}
    /** Reads every row's small details, in parts on several threads: 20,000 take a fraction of a second. */
    private static List<Session> load(){
        long t0=android.os.SystemClock.uptimeMillis();SQLiteDatabase d=db();List<Long> cuts=new ArrayList<>();
        // In parts of 1,000 rows: one long result would be read again from its start for every 2 MB of it.
        try(Cursor q=d.rawQuery("SELECT id FROM s ORDER BY id",null)){int i=0;while(q.moveToNext())if(i++%1000==0)cuts.add(q.getLong(0));}
        ExecutorService pool=Executors.newFixedThreadPool(Math.max(2,Math.min(4,Runtime.getRuntime().availableProcessors())));List<Session> out=new ArrayList<>();
        try{List<Future<List<Session>>> parts=new ArrayList<>();
            for(int i=0;i<cuts.size();i++){long from=cuts.get(i),to=i+1<cuts.size()?cuts.get(i+1):Long.MAX_VALUE;
                parts.add(pool.submit(()->{List<Session> l=new ArrayList<>();try(Cursor q=d.rawQuery("SELECT id,h,n,light FROM s WHERE id>="+from+" AND id<"+to+" ORDER BY id",null)){while(q.moveToNext())l.add(session(q.getLong(0),q.getInt(1),q.getInt(2),q.getString(3)));}return l;}));}
            for(Future<List<Session>> f:parts)out.addAll(f.get());
        }catch(Exception e){throw new IllegalStateException("sessions can't be read",e);}finally{pool.shutdown();}
        out.sort((x,y)->Long.compare(at(x),at(y)));Log.d("KadammPerf",out.size()+" sessions read in "+(android.os.SystemClock.uptimeMillis()-t0)+" ms");return out;
    }
    // The same field names and labels in every session are kept once in memory.
    private static final java.util.concurrent.ConcurrentHashMap<String,String> words=new java.util.concurrent.ConcurrentHashMap<>();
    private static String once(String s){String w=words.get(s);if(w!=null)return w;if(words.size()>4000)return s;w=words.putIfAbsent(s,s);return w==null?s:w;}
    private static Session session(long id,int h,int n,String light)throws JSONException{
        JSONObject o=new JSONObject(light);Session s=new Session();s.sid=id;s.hash=h;s.bytes=n;
        for(Iterator<String> i=o.keys();i.hasNext();){String k=i.next();Object v=o.opt(k);if(v instanceof String&&((String)v).length()<48&&!k.equals("importId"))v=once((String)v);s.put(once(k),v);}
        return s;
    }

    // ---- Changing ----
    /** Writes one session (new or changed) and returns it as it's now kept. Call inside a transaction, under LOCK. */
    private static Session write(SQLiteDatabase d,JSONObject in)throws Exception{
        JSONObject o=whole(in);long id=o.optLong("id");String text=o.toString();JSONObject light=new JSONObject(text),big=new JSONObject();StringBuilder mark=new StringBuilder();
        for(String k:BIG){Object v=value(light.opt(k));if(v==null||v instanceof JSONArray&&((JSONArray)v).length()==0||v instanceof String&&((String)v).length()<=2)continue;big.put(k,v);light.remove(k);mark.append(k).append('=').append(print(v)).append('|');}
        if(mark.length()>0)light.put(MARK,mark.toString());String small=light.toString();
        ContentValues s=new ContentValues();s.put("id",id);s.put("h",text.hashCode());s.put("n",text.length());s.put("light",small);d.insertWithOnConflict("s",null,s,SQLiteDatabase.CONFLICT_REPLACE);
        if(big.length()>0){ContentValues b=new ContentValues();b.put("id",id);b.put("data",zip(big.toString()));d.insertWithOnConflict("big",null,b,SQLiteDatabase.CONFLICT_REPLACE);}else d.delete("big","id="+id,null);
        return session(id,text.hashCode(),text.length(),small);
    }
    /** Saves one session, new or changed. */
    static void save(JSONObject s){change(java.util.Collections.singletonList(s),java.util.Collections.emptySet());}
    /** Saves and removes sessions, all or nothing, then shows the new list everywhere. */
    static void change(Collection<? extends JSONObject> put,Set<Long> remove){
        if(put.isEmpty()&&remove.isEmpty())return;
        synchronized(LOCK){List<Session> now=current();Map<Long,Session> done=new HashMap<>();SQLiteDatabase d=db();d.beginTransaction();
            try{for(long id:remove){d.delete("s","id="+id,null);d.delete("big","id="+id,null);}
                for(JSONObject o:put){Session s=write(d,o);done.put(s.sid,s);}d.setTransactionSuccessful();}
            catch(Exception e){throw new IllegalStateException("sessions can't be saved",e);}finally{d.endTransaction();}
            for(long id:remove)opened.remove(id);for(long id:done.keySet())opened.remove(id);
            List<Session> out=new ArrayList<>();for(Session s:now){Session n=done.remove(s.sid);if(n!=null)out.add(n);else if(!remove.contains(s.sid))out.add(s);}
            if(!done.isEmpty())out.addAll(done.values());out.sort((x,y)->Long.compare(at(x),at(y)));publish(out);}
    }
    /** Plain copies, long lists included, of the sessions that ended since {@code from}, to add to and hand to {@link Snapshot#updateSessions}. */
    static JSONArray copiesSince(Context c,long from){JSONArray a=all(c),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(Math.max(o.optLong("endTimeMs",0),o.optLong("id"))>=from)out.put(((Session)o).whole());}return out;}
    /** Sessions that ended today or yesterday (read-only). */
    static JSONArray sessionsSinceYesterday(Context c){long from=System.currentTimeMillis()-2*86400000L;JSONArray a=all(c),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(Math.max(o.optLong("endTimeMs",0),o.optLong("id"))>=from)out.put(o);}return out;}
    static Session find(Context c,long id){JSONArray a=all(c);for(int i=a.length()-1;i>=0;i--){Session s=(Session)a.opt(i);if(s.sid==id)return s;}return null;}

    // ---- As text, for backups ----
    /** The whole history as a JSON list, written piece by piece. */
    static void writeAll(Context c,Writer w,boolean inString)throws Exception{
        JSONArray a=all(c);w.write('[');for(int i=0;i<a.length();i++){if(i>0)w.write(',');String t=((Session)a.opt(i)).whole().toString();if(inString){t=JSONObject.quote(t);w.write(t,1,t.length()-2);}else w.write(t);}w.write(']');
    }
    interface Each { void session(JSONObject o)throws Exception; }
    /** Reads a JSON list of sessions one at a time. */
    static void readAll(Reader in,Each each)throws Exception{JsonReader r=new JsonReader(in);r.setLenient(true);r.beginArray();while(r.hasNext()){Object o=read(r);if(o instanceof JSONObject)each.session((JSONObject)o);}r.endArray();}
    private static Object read(JsonReader r)throws Exception{
        JsonToken t=r.peek();
        switch(t){
            case BEGIN_OBJECT:{JSONObject o=new JSONObject();r.beginObject();while(r.hasNext()){String k=r.nextName();Object v=read(r);o.put(k,v==null?JSONObject.NULL:v);}r.endObject();return o;}
            case BEGIN_ARRAY:{JSONArray a=new JSONArray();r.beginArray();while(r.hasNext()){Object v=read(r);a.put(v==null?JSONObject.NULL:v);}r.endArray();return a;}
            case BOOLEAN:return r.nextBoolean();case NULL:r.nextNull();return null;
            case NUMBER:{String n=r.nextString();if(n.indexOf('.')<0&&n.indexOf('e')<0&&n.indexOf('E')<0)try{long l=Long.parseLong(n);return l>=Integer.MIN_VALUE&&l<=Integer.MAX_VALUE?(Object)(int)l:(Object)l;}catch(NumberFormatException ignored){}return Double.valueOf(n);}
            default:return r.nextString();
        }
    }

    // ---- From the old single text ----
    /**
     * Once, after updating from 11.3.1 or older: every session goes into the database in one step, is counted, and only
     * then is the old text removed. A copy of it stays in the app's files ("sessions-old.json.gz").
     */
    private static void moveOld(SQLiteDatabase d){
        SharedPreferences p=app.getSharedPreferences("kadamm_history",Context.MODE_PRIVATE);String raw=p.getString("sessions",null);if(raw==null)return;
        long t0=android.os.SystemClock.uptimeMillis();int[] n={0};Set<Long> ids=new HashSet<>();d.beginTransaction();
        try{readAll(new StringReader(raw),o->{long id=o.optLong("id");if(id==0)id=at(o);while(!ids.add(id))id++;if(id!=o.optLong("id"))o.put("id",id);write(d,o);n[0]++;});
            long have;try(Cursor q=d.rawQuery("SELECT COUNT(*) FROM s",null)){q.moveToFirst();have=q.getLong(0);}
            if(have<n[0])throw new IllegalStateException(have+" of "+n[0]+" sessions moved");d.setTransactionSuccessful();}
        catch(Exception e){throw new IllegalStateException("old sessions can't be moved",e);}finally{d.endTransaction();}
        try{File f=new File(app.getFilesDir(),"sessions-old.json.gz");try(Writer w=new OutputStreamWriter(new GZIPOutputStream(new FileOutputStream(f)),"UTF-8")){w.write(raw);}}catch(Exception e){Log.w(TAG,"old copy",e);}
        p.edit().remove("sessions").commit();Log.i(TAG,n[0]+" sessions moved to the database in "+(android.os.SystemClock.uptimeMillis()-t0)+" ms");
    }
}
