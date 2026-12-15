package com.stride.run;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Makes the picture you share of a session, or of a whole day: the map card, your own photo (taken now or picked)
 * with the numbers on top, or only the numbers as a see-through sticker. On a photo every piece can be dragged and
 * pinched. Then it goes to WhatsApp, Instagram, Snapchat, any other app, the gallery or the clipboard.
 */
final class ShareStudio extends Dialog {
    static final int CAMERA=231,PICK=232;
    private static final int MAP=0,PHOTO=1,STICKER=2;
    private static final int WHITE=Color.rgb(245,245,247),GREY=Color.rgb(154,160,166),PANEL=Color.rgb(28,28,32),ACCENT=ShareCard.ROUTE;
    private static ShareStudio open;

    private final MainActivity a;private final JSONObject o;private final String key,title,text;private final float d;
    private int mode=MAP;private boolean darkMap=true;private final Bitmap[] cards=new Bitmap[2];
    private FrameLayout stage;private ImageView card;private Scene scene;private LinearLayout ask;private TextView hint;private final TextView[] tabs=new TextView[3];private LinearLayout options,targets;

    /** {@code key} finds the session ("s:id") or day ("d:2026-12-14") again if Android closes Kadamm while the camera is open. */
    ShareStudio(MainActivity a,JSONObject o,String key,String title,String text){
        super(a,android.R.style.Theme_DeviceDefault_NoActionBar);this.a=a;this.o=o;this.key=key;this.title=title;this.text=text;d=a.getResources().getDisplayMetrics().density;
    }
    static void show(MainActivity a,JSONObject o,String key,String title,String text){if(open!=null)try{open.dismiss();}catch(Exception ignored){}open=new ShareStudio(a,o,key,title,text);open.show();}

    @Override protected void onCreate(android.os.Bundle b){
        super.onCreate(b);Window w=getWindow();if(w!=null){w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(ShareCard.BLACK));w.setLayout(-1,-1);w.setStatusBarColor(ShareCard.BLACK);w.setNavigationBarColor(ShareCard.BLACK);w.getDecorView().setSystemUiVisibility(0);}
        LinearLayout root=col();root.setBackgroundColor(ShareCard.BLACK);root.setPadding(dp(16),dp(8),dp(16),dp(8));
        root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(dp(16),in.getSystemWindowInsetTop()+dp(8),dp(16),in.getSystemWindowInsetBottom()+dp(8));return in;});
        LinearLayout head=row();head.addView(tx("Share",22,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        ImageView x=new ImageView(a);x.setImageResource(R.drawable.ic_close);x.setColorFilter(WHITE);x.setPadding(dp(11),dp(11),dp(11),dp(11));x.setContentDescription("Close");x.setBackground(round(PANEL,22));x.setOnClickListener(v->dismiss());head.addView(x,new LinearLayout.LayoutParams(dp(44),dp(44)));root.addView(head);
        LinearLayout seg=row();LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(42));sp.topMargin=dp(10);root.addView(seg,sp);
        String[] names={"Map card","On a photo","Sticker"};for(int i=0;i<3;i++){int m=i;tabs[i]=chip(names[i]);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);if(i>0)p.leftMargin=dp(8);seg.addView(tabs[i],p);tabs[i].setOnClickListener(v->{mode=m;refresh();});}

        stage=new FrameLayout(a);LinearLayout.LayoutParams st=new LinearLayout.LayoutParams(-1,0,1);st.topMargin=dp(12);root.addView(stage,st);
        card=new ImageView(a);card.setScaleType(ImageView.ScaleType.FIT_CENTER);card.setContentDescription("Preview of the map card");stage.addView(card,new FrameLayout.LayoutParams(-1,-1));
        scene=new Scene(a,o);stage.addView(scene,new FrameLayout.LayoutParams(-1,-1));
        ask=col();ask.setGravity(Gravity.CENTER);TextView askTitle=tx("Put this on your own photo",18,WHITE,true);askTitle.setGravity(Gravity.CENTER);ask.addView(askTitle,new LinearLayout.LayoutParams(-1,-2));TextView sub=tx("Take one now or pick one. Then drag the numbers where you want them and pinch to resize.",13,GREY,false);sub.setGravity(Gravity.CENTER);sub.setPadding(dp(24),dp(6),dp(24),dp(16));ask.addView(sub);
        ask.addView(big("Take a photo",ACCENT,Color.WHITE,v->camera()),wide());ask.addView(big("Choose a photo",PANEL,WHITE,v->pick()),wide());stage.addView(ask,new FrameLayout.LayoutParams(-1,-1));
        hint=tx("",12,GREY,false);hint.setGravity(Gravity.CENTER);hint.setPadding(0,dp(8),0,0);root.addView(hint,new LinearLayout.LayoutParams(-1,-2));

        HorizontalScrollView os=new HorizontalScrollView(a);os.setHorizontalScrollBarEnabled(false);options=row();os.addView(options);LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,-2);op.topMargin=dp(8);root.addView(os,op);
        HorizontalScrollView ts=new HorizontalScrollView(a);ts.setHorizontalScrollBarEnabled(false);targets=row();targets.setGravity(Gravity.TOP);ts.addView(targets);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=dp(10);root.addView(ts,tp);
        setContentView(root);refresh();loadCards();
    }
    @Override public void dismiss(){if(open==this)open=null;super.dismiss();}

    /** Draws the map cards off the main thread: the first pass asks for missing map tiles, the second has them. */
    private void loadCards(){
        new Thread(()->{
            try{
                ShareCard.render(a,o,title,true);ShareCard.render(a,o,title,false);
                for(int i=0;i<60&&RouteView.pendingTiles()>0;i++)Thread.sleep(100);
                Bitmap dark=ShareCard.render(a,o,title,true),light=ShareCard.render(a,o,title,false);
                a.runOnUiThread(()->{cards[0]=dark;cards[1]=light;if(isShowing())refresh();});
            }catch(Throwable e){
                android.util.Log.w("KadammShare","map card failed",e);
                a.runOnUiThread(()->{if(isShowing()){hint.setText("The map card couldn't be drawn. A photo or a sticker still works.");}});
            }
        },"KadammShare").start();
    }
    private void refresh(){
        boolean photo=mode==PHOTO,noPhoto=photo&&scene.photo==null;
        for(int i=0;i<3;i++)paint(tabs[i],i==mode);
        card.setVisibility(mode==MAP?View.VISIBLE:View.GONE);card.setImageBitmap(cards[darkMap?0:1]);
        scene.sticker=mode==STICKER;scene.setVisibility(mode==STICKER||photo&&!noPhoto?View.VISIBLE:View.GONE);ask.setVisibility(noPhoto?View.VISIBLE:View.GONE);
        hint.setText(mode==MAP?(cards[0]==null?"Drawing your map…":""):noPhoto?"":mode==STICKER?"See-through picture: add it on top of any photo or story":"Drag to move · pinch to resize · drag the photo to reframe it");
        options.removeAllViews();
        if(mode==MAP){option("Dark",darkMap,()->darkMap=true);option("Light",!darkMap,()->darkMap=false);}
        else if(!noPhoto){
            if(photo){option("New photo",false,this::camera);option("Gallery",false,this::pick);option(scene.story?"Full screen 9:16":"Original shape",false,()->scene.setStory(!scene.story));}
            for(Piece p:scene.pieces)if(p.possible)option(p.name,p.on,()->p.on=!p.on);
            option(scene.ink==Color.WHITE?"Text: white":"Text: black",false,()->scene.ink=scene.ink==Color.WHITE?Color.rgb(16,16,18):Color.WHITE);
        }
        scene.invalidate();
        targets.removeAllViews();if(noPhoto||mode==MAP&&cards[0]==null)return;
        for(Target t:targets(a,"image/*"))target(t.label,t.icon,0,0,()->send(t));
        if(mode==STICKER)target("Copy",null,R.drawable.ic_layers,Color.rgb(124,108,242),this::copy);
        if(Build.VERSION.SDK_INT>=29)target("Save",null,R.drawable.ic_download,Color.rgb(30,142,62),this::save);
        target("More apps",null,R.drawable.ic_share,ACCENT,()->send(null));
    }

    // ---- Photo ----
    private static File dir(Context c){File f=new File(c.getCacheDir(),"share");f.mkdirs();return f;}
    private static File shot(Context c){return new File(dir(c),"camera.jpg");}
    private static Uri uri(Context c,File f){return FileProvider.getUriForFile(c,c.getPackageName()+".files",f);}
    private void remember(){a.getSharedPreferences("stride_state",Context.MODE_PRIVATE).edit().putString("studioKey",key).apply();}
    private void camera(){
        remember();shot(a).delete();Uri u=uri(a,shot(a));
        Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT,u).addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("",u));
        try{a.startActivityForResult(i,CAMERA);}catch(Exception e){say("No camera app available");}
    }
    private void pick(){
        remember();Intent i=Build.VERSION.SDK_INT>=33?new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"):new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try{a.startActivityForResult(i,PICK);}catch(Exception e){say("No photo picker available");}
    }
    /** Takes the camera's or picker's answer; false when the request isn't ours. */
    static boolean result(MainActivity a,int request,int result,Intent data){
        if(request!=CAMERA&&request!=PICK)return false;
        android.content.SharedPreferences p=a.getSharedPreferences("stride_state",Context.MODE_PRIVATE);String key=p.getString("studioKey",null);p.edit().remove("studioKey").apply();
        Uri u=request==CAMERA?(shot(a).length()>0?uri(a,shot(a)):null):data==null?null:data.getData();
        if(result!=Activity.RESULT_OK||u==null)return true;
        if(open==null||open.a!=a||!open.isShowing()){if(key==null||!a.openShare(key)||open==null)return true;}
        ShareStudio s=open;s.hint.setText("Opening your photo…");
        new Thread(()->{Bitmap b=null;try{b=decode(a,u);}catch(Throwable e){android.util.Log.w("KadammShare","photo",e);}if(request==CAMERA)shot(a).delete();Bitmap got=b;
            a.runOnUiThread(()->{if(!s.isShowing())return;if(got==null){s.refresh();s.say("Couldn't open that photo");return;}s.mode=PHOTO;s.scene.setPhoto(got);s.refresh();});},"KadammPhoto").start();
        return true;
    }
    /** The photo at up to about 2000 px, turned the right way up. */
    private static Bitmap decode(Context c,Uri u) throws Exception{
        if(Build.VERSION.SDK_INT>=28)return android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.getContentResolver(),u),(dec,info,src)->{
            dec.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);int w=info.getSize().getWidth(),h=info.getSize().getHeight();float f=2000f/Math.max(w,h);if(f<1)dec.setTargetSize(Math.max(1,Math.round(w*f)),Math.max(1,Math.round(h*f)));});
        BitmapFactory.Options q=new BitmapFactory.Options();q.inJustDecodeBounds=true;try(InputStream in=c.getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,q);}
        q.inJustDecodeBounds=false;q.inSampleSize=1;while(Math.max(q.outWidth,q.outHeight)/q.inSampleSize>2600)q.inSampleSize*=2;Bitmap b;try(InputStream in=c.getContentResolver().openInputStream(u)){b=BitmapFactory.decodeStream(in,null,q);}
        int turn=0;try(InputStream in=c.getContentResolver().openInputStream(u)){int e=new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);turn=e==6?90:e==3?180:e==8?270:0;}catch(Exception ignored){}
        if(b==null||turn==0)return b;Matrix m=new Matrix();m.postRotate(turn);return Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
    }

    // ---- Sending ----
    static final class Target{String label,pkg;ComponentName name;Drawable icon;boolean caption;}
    /** The share apps on this phone, in order; Instagram's story screen is listed by itself when it has one. */
    static List<Target> targets(Context c,String mime){
        List<Target> out=new ArrayList<>();PackageManager pm=c.getPackageManager();
        String[][] apps={{"com.whatsapp","WhatsApp"},{"com.instagram.android","Instagram"},{"com.snapchat.android","Snapchat"},{"com.whatsapp.w4b","WA Business"},{"com.facebook.katana","Facebook"}};
        for(String[] app:apps){
            List<ResolveInfo> can;try{can=pm.queryIntentActivities(new Intent(Intent.ACTION_SEND).setType(mime).setPackage(app[0]),0);}catch(Exception e){continue;}
            if(can.isEmpty())continue;Drawable icon=null;try{icon=pm.getApplicationIcon(app[0]);}catch(Exception ignored){}
            if(app[0].equals("com.instagram.android"))for(ResolveInfo r:can)if(r.activityInfo.exported&&r.activityInfo.name.toLowerCase(Locale.US).contains("story")){Target t=new Target();t.label="Insta story";t.pkg=app[0];t.name=new ComponentName(app[0],r.activityInfo.name);t.icon=icon;out.add(t);break;}
            Target t=new Target();t.label=app[1];t.pkg=app[0];t.icon=icon;t.caption=app[0].startsWith("com.whatsapp");out.add(t);
        }
        return out;
    }
    /** Opens an app with the file ready to send; {@code t} null shows Android's own list. Instagram and Snapchat take no caption. */
    static boolean send(Context c,Uri u,String mime,String caption,Target t){
        Intent i=new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("",u));if(t==null||t.caption)i.putExtra(Intent.EXTRA_TEXT,caption);
        try{
            if(t==null){c.startActivity(Intent.createChooser(i,"Share"));return true;}
            if(t.name!=null)try{c.startActivity(new Intent(i).setComponent(t.name));return true;}catch(Exception ignored){}
            c.startActivity(i.setPackage(t.pkg));return true;
        }catch(Exception e){android.util.Log.w("KadammShare","send",e);return false;}
    }
    private Bitmap picture(){return mode==MAP?cards[darkMap?0:1]:scene.export();}
    /** A new name each time: some apps remember the first picture they saw under a name. */
    private File file() throws Exception{
        long now=System.currentTimeMillis();File[] old=dir(a).listFiles();if(old!=null)for(File f:old)if(f.getName().startsWith("kadamm-share-")&&now-f.lastModified()>3600000L)f.delete();
        File f=new File(dir(a),"kadamm-share-"+now+(mode==STICKER?".png":".jpg"));try(OutputStream out=new FileOutputStream(f)){if(!picture().compress(mode==STICKER?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,94,out))throw new IllegalStateException("compress");}return f;
    }
    private String mime(){return mode==STICKER?"image/png":"image/jpeg";}
    private void send(Target t){try{if(!send(a,uri(a,file()),mime(),text,t))say(t==null?"No app available to share with":"Couldn't open "+t.label);}catch(Throwable e){android.util.Log.w("KadammShare","picture",e);say("Couldn't make the picture");}}
    private void copy(){try{((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newUri(a.getContentResolver(),"Kadamm",uri(a,file())));say("Copied. Paste it into your story or chat.");}catch(Throwable e){say("Couldn't copy it");}}
    private void save(){
        try{ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,"kadamm-"+System.currentTimeMillis()+(mode==STICKER?".png":".jpg"));v.put(MediaStore.MediaColumns.MIME_TYPE,mime());v.put(MediaStore.MediaColumns.RELATIVE_PATH,"Pictures/Kadamm");
            Uri u=a.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(u==null)throw new IllegalStateException();
            try(OutputStream out=a.getContentResolver().openOutputStream(u)){picture().compress(mode==STICKER?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,94,out);}say("Saved to Pictures/Kadamm");
        }catch(Throwable e){say("Couldn't save it");}
    }

    // ---- Small views ----
    private int dp(float v){return Math.round(v*d);}
    private void say(String s){Toast.makeText(a,s,Toast.LENGTH_SHORT).show();}
    private LinearLayout col(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView tx(String s,int sp,int color,boolean bold){TextView t=new TextView(a);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private Drawable round(int color,float r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(r*d);return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Color.argb(60,255,255,255)),g,null);}
    private TextView chip(String s){TextView t=tx(s,13,WHITE,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);t.setPadding(dp(14),0,dp(14),0);paint(t,false);return t;}
    private void paint(TextView t,boolean on){t.setBackground(round(on?ACCENT:PANEL,20));t.setTextColor(on?Color.WHITE:WHITE);t.setSelected(on);}
    private void option(String s,boolean on,Runnable go){TextView t=chip(s);paint(t,on);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(38));p.rightMargin=dp(8);options.addView(t,p);t.setOnClickListener(v->{go.run();refresh();});}
    private LinearLayout.LayoutParams wide(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(230),dp(50));p.topMargin=dp(10);return p;}
    private TextView big(String s,int color,int ink,View.OnClickListener go){TextView t=tx(s,15,ink,true);t.setGravity(Gravity.CENTER);t.setFocusable(true);t.setBackground(round(color,25));t.setOnClickListener(go);return t;}
    private void target(String label,Drawable app,int res,int color,Runnable go){
        LinearLayout t=col();t.setGravity(Gravity.CENTER_HORIZONTAL);t.setPadding(0,dp(6),0,dp(6));t.setFocusable(true);t.setContentDescription("Share: "+label);ImageView ic=new ImageView(a);
        if(app!=null)ic.setImageDrawable(app);else{ic.setImageResource(res);ic.setColorFilter(Color.WHITE);ic.setPadding(dp(13),dp(13),dp(13),dp(13));ic.setBackground(round(color,25));}
        t.addView(ic,new LinearLayout.LayoutParams(dp(50),dp(50)));TextView l=tx(label,11,WHITE,false);l.setGravity(Gravity.CENTER);l.setMaxLines(1);l.setPadding(0,dp(6),0,0);t.addView(l);
        targets.addView(t,new LinearLayout.LayoutParams(dp(76),-2));t.setOnClickListener(v->go.run());
    }

    // ---- The picture ----
    /** The numbers that were really recorded, as {label, value}; calories are marked as an estimate. */
    static List<String[]> numbers(Context c,JSONObject o){
        List<String[]> out=new ArrayList<>();double km=o.optDouble("distanceKm",0);long ms=o.optLong("durationMs",0);boolean day="Day".equals(o.optString("type"));
        out.add(new String[]{"Time",time(ms)});if(km>=.05){out.add(new String[]{"Distance",String.format(Locale.US,"%s%.2f km",o.optBoolean("distanceEstimated",false)?"≈":"",km)});long p=Math.round((day&&o.optLong("movingMs")>0?o.optLong("movingMs"):ms)/1000d/km);if(p>0&&p<3600)out.add(new String[]{"Pace",String.format(Locale.US,"%d:%02d /km",p/60,p%60)});}
        if(o.optBoolean("stepsAvailable",false))out.add(new String[]{"Steps",String.format(Locale.US,"%,d",o.optLong("steps"))});
        if(day)out.add(new String[]{"Sessions",String.valueOf(o.optInt("sessions"))});
        else try{SessionMetrics m=SessionMetrics.of(c,o);if(m.hrAvg>0){out.add(new String[]{"Avg HR",m.hrAvg+" bpm"});out.add(new String[]{"Max HR",m.hrMax+" bpm"});}else if(m.cadenceAvg>0)out.add(new String[]{"Cadence",Math.round(m.cadenceAvg)+" spm"});}catch(Throwable ignored){}
        if(out.size()<6&&o.optInt("calories",0)>0)out.add(new String[]{"Calories","~"+o.optInt("calories")+" kcal"});
        return out.size()>6?new ArrayList<>(out.subList(0,6)):out;
    }
    private static String time(long ms){long s=ms/1000;return s>=3600?String.format(Locale.US,"%dh %02dm",s/3600,s/60%60):s>=60?String.format(Locale.US,"%dm %02ds",s/60,s%60):s+"s";}

    /** One movable piece, drawn around its centre at 1080 px picture width; x and y are fractions of the picture. */
    private abstract static class Piece{
        final String name;float x,y,scale=1,w,h;boolean on,possible=true;
        Piece(String name,float x,float y,boolean on){this.name=name;this.x=x;this.y=y;this.on=on;}
        abstract void draw(Canvas c,Paint p,int ink);
    }

    /** The photo (or nothing, for a sticker) with its pieces. Works in picture units: 1080 wide, {@link #tall()} high. */
    static final class Scene extends View{
        static final float W=1080;
        final List<Piece> pieces=new ArrayList<>();Bitmap photo;boolean story=true,sticker;int ink=Color.WHITE;
        private float zoom=1,panX,panY;private Piece held;private float lastX,lastY,lastGap;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF frame=new RectF();

        Scene(Context c,JSONObject o){
            super(c);setContentDescription("Your picture. Drag the numbers to move them.");
            boolean run="Run".equals(o.optString("type")),day="Day".equals(o.optString("type"));List<String[]> n=numbers(c,o);Drawable logo=c.getDrawable(R.drawable.ic_stat_kadamm).mutate(),kind=c.getDrawable(run?R.drawable.ic_run:R.drawable.ic_walk).mutate();
            Date when=new Date(o.optLong("startTimeMs",o.optLong("id",System.currentTimeMillis())));String weekday=new SimpleDateFormat("EEEE",Locale.getDefault()).format(when),date=new SimpleDateFormat("d MMM",Locale.getDefault()).format(when);

            Piece stats=new Piece("Numbers",.5f,.82f,true){@Override void draw(Canvas cv,Paint q,int ink){
                float l=-w/2,t=-h/2;logo.setTint(ink);logo.setBounds(Math.round(l),Math.round(t),Math.round(l+72),Math.round(t+72));logo.draw(cv);q.setColor(ink);q.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));q.setTextSize(48);q.setLetterSpacing(.1f);cv.drawText("KADAMM",l+90,t+53,q);q.setLetterSpacing(0);
                for(int i=0;i<n.size();i++){float x=l+i%3*w/3,y=t+i/3*112+128;q.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));q.setTextSize(28);cv.drawText(n.get(i)[0],x,y,q);
                    q.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));float s=50;q.setTextSize(s);while(q.measureText(n.get(i)[1])>w/3-18&&s>28)q.setTextSize(s-=2);cv.drawText(n.get(i)[1],x,y+50,q);}
            }};
            stats.w=930;stats.h=94+Math.max(1,(n.size()+2)/3)*112;pieces.add(stats);

            Piece ticket=new Piece("Day ticket",.8f,.2f,true){@Override void draw(Canvas cv,Paint q,int ink){
                float l=-w/2,t=-h/2,r=w/2,b=h/2;Path e=new Path();e.moveTo(l,b);e.lineTo(l,t);e.lineTo(r,t);e.lineTo(r,b);int z=10;float s=w/z;for(int i=0;i<z;i++){e.lineTo(r-s*(i+.5f),b-14);e.lineTo(r-s*(i+1),b);}e.close();
                q.setStyle(Paint.Style.FILL);q.setColor(ink==Color.WHITE?Color.argb(70,0,0,0):Color.argb(90,255,255,255));cv.drawPath(e,q);q.setStyle(Paint.Style.STROKE);q.setStrokeWidth(3);q.setColor(ink);cv.drawPath(e,q);q.setStyle(Paint.Style.FILL);
                q.setTextAlign(Paint.Align.CENTER);q.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));q.setTextSize(30);q.setLetterSpacing(.1f);cv.drawText("KADAMM",0,t+54,q);q.setLetterSpacing(0);
                kind.setTint(run?ShareCard.RUN:ShareCard.ROUTE);kind.setBounds(-38,Math.round(t+78),38,Math.round(t+154));kind.draw(cv);
                q.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));q.setTextSize(34);cv.drawText(weekday,0,t+204,q);q.setTypeface(Typeface.DEFAULT);q.setTextSize(24);cv.drawText(date,0,t+238,q);q.setTextAlign(Paint.Align.LEFT);
            }};
            ticket.w=220;ticket.h=280;pieces.add(ticket);

            List<float[]> line=outline(o.optString("route","[]"));
            Piece route=new Piece("Route",.5f,.45f,false){@Override void draw(Canvas cv,Paint q,int ink){
                Path e=new Path();float[] first=null,last=null;for(float[] f:line){float x=(f[0]-.5f)*(w-40),y=(f[1]-.5f)*(h-40);if(f[2]>0||first==null)e.moveTo(x,y);else e.lineTo(x,y);last=new float[]{x,y};if(first==null)first=last;}
                q.setStyle(Paint.Style.STROKE);q.setStrokeCap(Paint.Cap.ROUND);q.setStrokeJoin(Paint.Join.ROUND);q.setStrokeWidth(13);q.setColor(ink);cv.drawPath(e,q);q.setStyle(Paint.Style.FILL);
                if(first!=null){q.setColor(Color.rgb(52,168,83));cv.drawCircle(first[0],first[1],17,q);q.setColor(ShareCard.RUN);cv.drawCircle(last[0],last[1],17,q);}
            }};
            route.w=route.h=640;route.possible=line.size()>=2;pieces.add(route);

            double km=o.optDouble("distanceKm",0);boolean far=km>=.05;String lead=far?String.format(Locale.US,"%.2f",km):String.format(Locale.US,"%,d",o.optLong("steps")),unit=far?"km":"steps";
            String under=(day?"My day · "+o.optInt("sessions")+(o.optInt("sessions")==1?" session":" sessions"):run?"Run":"Walk")+" · "+time(o.optLong("durationMs"));
            Piece big=new Piece("Big number",.5f,.3f,false){@Override void draw(Canvas cv,Paint q,int ink){
                q.setColor(ink);q.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));q.setTextSize(190);float a=q.measureText(lead);q.setTextSize(64);float u=q.measureText(" "+unit),x=-(a+u)/2;q.setTextSize(190);cv.drawText(lead,x,40,q);q.setTextSize(64);cv.drawText(" "+unit,x+a,40,q);
                q.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));q.setTextSize(42);q.setTextAlign(Paint.Align.CENTER);cv.drawText(under,0,104,q);q.setTextAlign(Paint.Align.LEFT);
            }};
            big.w=780;big.h=270;pieces.add(big);
        }
        /** The route as {x, y, starts a new line}, 0 to 1 across a square, in true proportion. */
        private static List<float[]> outline(String route){
            List<float[]> out=new ArrayList<>();List<double[]> pts=new ArrayList<>();double lo=1e9,hi=-1e9,le=1e9,ri=-1e9;
            try{JSONArray r=new JSONArray(route);for(int i=0;i<r.length();i++){JSONObject q=r.optJSONObject(i);if(q==null||!q.has("lat"))continue;double k=Math.cos(Math.toRadians(q.optDouble("lat"))),x=q.optDouble("lon")*k,y=-q.optDouble("lat");pts.add(new double[]{x,y,q.optBoolean("break",false)?1:0});lo=Math.min(lo,y);hi=Math.max(hi,y);le=Math.min(le,x);ri=Math.max(ri,x);}}catch(Exception ignored){}
            double s=Math.max(ri-le,hi-lo);if(pts.size()<2||s<=0)return out;
            // Centred in a square box: the longer side fills it.
            for(double[] q:pts)out.add(new float[]{(float)(.5+(q[0]-(le+ri)/2)/s),(float)(.5+(q[1]-(lo+hi)/2)/s),(float)q[2]});return out;
        }

        void setPhoto(Bitmap b){photo=b;zoom=1;panX=panY=0;invalidate();}
        void setStory(boolean on){story=on;zoom=1;panX=panY=0;invalidate();}
        /** Picture height for 1080 width: a 9:16 story (also for a sticker), or the photo's own shape. */
        float tall(){return story||sticker||photo==null?1920:Math.max(608,Math.min(1920,W*photo.getHeight()/photo.getWidth()));}

        private void paintPhoto(Canvas c,float h){
            float s=Math.max(W/photo.getWidth(),h/photo.getHeight())*zoom,w=photo.getWidth()*s,t=photo.getHeight()*s;
            panX=Math.max(-(w-W)/2,Math.min((w-W)/2,panX));panY=Math.max(-(t-h)/2,Math.min((t-h)/2,panY));
            p.reset();p.setFlags(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);float x=(W-w)/2+panX,y=(h-t)/2+panY;c.drawBitmap(photo,null,new RectF(x,y,x+w,y+t),p);
        }
        private void paintPieces(Canvas c,float h){
            for(Piece q:pieces){if(!q.on||!q.possible)continue;c.save();c.translate(q.x*W,q.y*h);c.scale(q.scale,q.scale);
                p.reset();p.setFlags(Paint.ANTI_ALIAS_FLAG);if(ink==Color.WHITE)p.setShadowLayer(9,0,2,Color.argb(150,0,0,0));else p.setShadowLayer(9,0,0,Color.argb(130,255,255,255));q.draw(c,p,ink);c.restore();}
        }
        /** The finished picture; a sticker is cut to its pieces, with nothing behind them. */
        Bitmap export(){
            float h=tall();Bitmap b=Bitmap.createBitmap((int)W,Math.round(h),Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);if(!sticker){paintPhoto(c,h);paintPieces(c,h);return b;}
            paintPieces(c,h);RectF r=null;for(Piece q:pieces)if(q.on&&q.possible){RectF e=area(q,h);if(r==null)r=e;else r.union(e);}
            if(r==null)throw new IllegalStateException("nothing on the sticker");r.inset(-24,-24);int l=Math.max(0,(int)r.left),t=Math.max(0,(int)r.top);return Bitmap.createBitmap(b,l,t,Math.max(1,Math.min(b.getWidth(),(int)r.right)-l),Math.max(1,Math.min(b.getHeight(),(int)r.bottom)-t));
        }
        private static RectF area(Piece q,float h){float x=q.x*W,y=q.y*h,a=q.w/2*q.scale,b=q.h/2*q.scale;return new RectF(x-a,y-b,x+a,y+b);}

        @Override protected void onDraw(Canvas c){
            float h=tall(),s=Math.min(getWidth()/W,getHeight()/h);if(s<=0)return;frame.set((getWidth()-W*s)/2,(getHeight()-h*s)/2,(getWidth()+W*s)/2,(getHeight()+h*s)/2);
            c.save();c.translate(frame.left,frame.top);c.scale(s,s);c.clipRect(0,0,W,h);
            if(sticker||photo==null){p.reset();int k=60;for(int y=0;y*k<h;y++)for(int x=0;x*k<W;x++){p.setColor((x+y)%2==0?(ink==Color.WHITE?Color.rgb(58,60,66):Color.rgb(224,226,230)):(ink==Color.WHITE?Color.rgb(48,50,55):Color.rgb(208,211,216)));c.drawRect(x*k,y*k,x*k+k,y*k+k,p);}}
            else paintPhoto(c,h);
            paintPieces(c,h);
            if(held!=null){RectF r=area(held,h);r.inset(-14,-14);p.reset();p.setFlags(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(ShareCard.ROUTE);c.drawRoundRect(r,18,18,p);}
            c.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            float h=tall(),s=frame.width()/W;if(s<=0)return false;int n=e.getPointerCount(),act=e.getActionMasked();
            float x=0,y=0;int m=0;for(int i=0;i<n;i++){if(act==MotionEvent.ACTION_POINTER_UP&&i==e.getActionIndex())continue;x+=e.getX(i);y+=e.getY(i);m++;}if(m==0)return true;x=(x/m-frame.left)/s;y=(y/m-frame.top)/s;
            float gap=n>=2&&act!=MotionEvent.ACTION_POINTER_UP?(float)Math.hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1)):0;
            switch(act){
                case MotionEvent.ACTION_DOWN:
                    held=null;for(int i=pieces.size()-1;i>=0;i--){Piece q=pieces.get(i);if(!q.on||!q.possible)continue;RectF r=area(q,h);r.inset(-30,-30);if(r.contains(x,y)){held=q;break;}}
                    if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);break;
                case MotionEvent.ACTION_MOVE:
                    if(held!=null){held.x=Math.max(.03f,Math.min(.97f,held.x+(x-lastX)/W));held.y=Math.max(.03f,Math.min(.97f,held.y+(y-lastY)/h));if(gap>0&&lastGap>0)held.scale=Math.max(.35f,Math.min(2.6f,held.scale*gap/lastGap));}
                    else if(!sticker&&photo!=null){panX+=x-lastX;panY+=y-lastY;if(gap>0&&lastGap>0)zoom=Math.max(1,Math.min(5,zoom*gap/lastGap));}
                    break;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:held=null;break;
                default:
            }
            lastX=x;lastY=y;lastGap=gap;invalidate();return true;
        }
    }
}
