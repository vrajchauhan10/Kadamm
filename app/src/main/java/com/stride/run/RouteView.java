package com.stride.run;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.http.HttpResponseCache;
import android.util.AttributeSet;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/** Draws GPS coordinates over cached, on-demand OpenStreetMap tiles. */
public class RouteView extends View {
    private static final int TILE=256; private static final String UA="Kadamm/5.0 (Android)";
    private static final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    /** Map pictures in memory, the last 120 used (about 30 MB at most): enough for a full screen of map with room around it. */
    private static final android.util.LruCache<String,Bitmap> tiles=new android.util.LruCache<>(120);
    private JSONArray parsedPoints;private String parsedRoute;
    /** The route's points, read once per change instead of on every drawn frame. */
    private JSONArray points(){if(parsedPoints==null||!route.equals(parsedRoute)){try{parsedPoints=new JSONArray(route);}catch(Exception e){parsedPoints=new JSONArray();}parsedRoute=route;}return parsedPoints;}
    private static final android.graphics.ColorMatrixColorFilter DARK_MAP=new android.graphics.ColorMatrixColorFilter(new float[]{-.19f,-.62f,-.06f,0,232, -.19f,-.62f,-.06f,0,234, -.19f,-.62f,-.06f,0,244, 0,0,0,1,0});
    /** Light map: colours toned down so the blue and red route lines carry the picture. */
    private static final android.graphics.ColorMatrixColorFilter LIGHT_MAP;
    static{android.graphics.ColorMatrix m=new android.graphics.ColorMatrix();m.setSaturation(.3f);android.graphics.ColorMatrix lift=new android.graphics.ColorMatrix(new float[]{.94f,0,0,0,14, 0,.94f,0,0,14, 0,0,.94f,0,16, 0,0,0,1,0});m.postConcat(lift);LIGHT_MAP=new android.graphics.ColorMatrixColorFilter(m);}
    private static final ConcurrentHashMap<String,Boolean> pending=new ConcurrentHashMap<>();
    private static volatile boolean cacheInstalled=false;
    private String route=""; private int mapBackground=Color.rgb(31,37,34), routeColor=Color.rgb(181,234,86), routeGrid=Color.rgb(50,62,54); private boolean darkMode=true,hasLocation=false; private double currentLat,currentLon,targetLat,targetLon; private float currentAccuracy; private boolean followLocation=true;private android.animation.ValueAnimator locationAnimator;private String emptyMessage="Your route draws here once GPS locks on";
    public RouteView(Context c){super(c);installCache(c);} public RouteView(Context c,AttributeSet a){super(c,a);installCache(c);}
    private static synchronized void installCache(Context c){if(cacheInstalled)return;try{HttpResponseCache.install(new File(c.getCacheDir(),"osm-tile-cache"),25L*1024*1024);cacheInstalled=true;}catch(Exception ignored){}}
    public void setRoute(String r){if(r!=null&&!r.equals(route)){route=r;invalidate();}}
    public void setCurrentLocation(double lat,double lon,float accuracy){if(hasLocation&&lat==targetLat&&lon==targetLon&&accuracy==currentAccuracy)return;targetLat=lat;targetLon=lon;if(locationAnimator!=null)locationAnimator.cancel();double startLat=currentLat,startLon=currentLon;boolean animate=hasLocation&&Math.abs(lat-startLat)+Math.abs(lon-startLon)>0.00003;currentAccuracy=accuracy;hasLocation=true;float scale=1;try{scale=android.provider.Settings.Global.getFloat(getContext().getContentResolver(),"animator_duration_scale",1f);}catch(Exception ignored){}if(!animate||scale<=0){currentLat=lat;currentLon=lon;invalidate();return;}locationAnimator=android.animation.ValueAnimator.ofFloat(0,1);locationAnimator.setDuration(500);locationAnimator.addUpdateListener(v->{float f=(float)v.getAnimatedValue();currentLat=startLat+(lat-startLat)*f;currentLon=startLon+(lon-startLon)*f;invalidate();});locationAnimator.start();}
    static int pendingTiles(){return pending.size();}
    /** True while a finger is on an interactive map, so the page swipe and scroll leave it alone. */
    static volatile boolean gestureActive=false;
    private boolean interactive=false,manual=false,moved=false;private float downX,downY;private double mX,mY,mZoom,lastX=.5,lastY=.5,lastZf=15;
    private android.view.GestureDetector gestures;private android.view.ScaleGestureDetector pinch;
    private int runColor=Color.rgb(234,67,53);
    void setRunColor(int color){runColor=color;invalidate();}
    private float lineScale=1f;private boolean markers=true,overview=false;
    /** Many routes at once (Places): no gap lines between sessions, no start/finish pins, no milestones, no gradient. */
    private double[] focus;
    /** Overview only: the box to fit instead of every point, e.g. the area walked most. Null fits everything. */
    void setFocus(double[] box){focus=box;manual=false;invalidate();}
    void setOverview(boolean on){overview=on;if(on)markers=false;smoothedFor=null;invalidate();}
    /** Whole-kilometre milestones; off for tiny previews. */
    void setMarkers(boolean on){markers=on;invalidate();}
    /**
     * One small ringed dot at each whole kilometre of the recorded distance, each kilometre in its own colour
     * (see {@link #KM_COLORS}) and no labels; the legend names them. No direction arrows and no sub-kilometre labels, so the line stays clean.
     */
    private void drawMarkers(Canvas c,int z,double centerX,double centerY,double scale,float w,float h){
        // Measured on the raw track: the drawn line is simplified, which drops repeated laps along one street.
        java.util.List<double[]> pts=new ArrayList<>();
        try{JSONArray a=new JSONArray(route);for(int i=0;i<a.length();i++){JSONObject q=a.optJSONObject(i);if(q!=null)pts.add(new double[]{q.optDouble("lat"),q.optDouble("lon"),q.optBoolean("break",false)?1:0,"r".equals(q.optString("t"))?1:0});}}catch(Exception ignored){}
        if(pts.size()<2)return;
        double run=0,nextMark=1000;
        for(int i=1;i<pts.size();i++){
            double[] a=pts.get(i-1),b=pts.get(i);if(b[2]>0)continue;
            double seg=Insights.metres(a[0],a[1],b[0],b[1]);
            while(run+seg>=nextMark){
                double f=(nextMark-run)/Math.max(.001,seg);
                float ax=(float)((tileX(a[1],z)*TILE-centerX)*scale+w/2),ay=(float)((tileY(a[0],z)*TILE-centerY)*scale+h/2),bx=(float)((tileX(b[1],z)*TILE-centerX)*scale+w/2),by=(float)((tileY(b[0],z)*TILE-centerY)*scale+h/2);
                float mx=(float)(ax+(bx-ax)*f),my=(float)(ay+(by-ay)*f);int col=kmColor((int)(nextMark/1000));
                paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(mx,my,dp(4.5f)*lineScale,paint);paint.setColor(col);c.drawCircle(mx,my,dp(3)*lineScale,paint);
                nextMark+=1000;
            }
            run+=seg;
        }
        trackKm=run/1000;kmShown=(int)(run/1000);paint.setStyle(Paint.Style.FILL);
    }
    private double trackKm;
    /** One colour per kilometre, repeating after eight; the legend uses the same order. */
    static final int[] KM_COLORS={Color.rgb(93,202,165),Color.rgb(250,199,117),Color.rgb(237,147,177),Color.rgb(127,119,221),Color.rgb(151,196,89),Color.rgb(133,183,235),Color.rgb(240,153,123),Color.rgb(239,159,39)};
    static int kmColor(int km){return KM_COLORS[(Math.max(1,km)-1)%KM_COLORS.length];}
    private int kmShown;private boolean legend;
    /** A small panel in the top-right corner matching each dot colour to its kilometre. */
    // ---- Colour overlay (8.3): the route coloured by pace or by grade, with pinned labels ----
    private java.util.List<double[]> overlay;private java.util.List<Object[]> labels;
    /** Segments {lat1, lon1, lat2, lon2, colour}, drawn over the route line; null to clear. */
    void setOverlay(java.util.List<double[]> segments){overlay=segments;invalidate();}
    /** Labels {lat, lon, text, colour}: small white tags pinned to the route. */
    void setLabels(java.util.List<Object[]> l){labels=l;invalidate();}
    private void drawOverlay(Canvas c,int z,double cx,double cy,double scale,float w,float h){
        if(overlay!=null&&!overlay.isEmpty()){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(5)*lineScale);paint.setShader(null);
            for(double[] s:overlay){paint.setColor((int)s[4]);
                c.drawLine((float)((tileX(s[1],z)*TILE-cx)*scale+w/2),(float)((tileY(s[0],z)*TILE-cy)*scale+h/2),(float)((tileX(s[3],z)*TILE-cx)*scale+w/2),(float)((tileY(s[2],z)*TILE-cy)*scale+h/2),paint);}
            paint.setStyle(Paint.Style.FILL);
        }
        if(labels!=null)for(Object[] l:labels){
            float x=(float)((tileX((double)l[1],z)*TILE-cx)*scale+w/2),y=(float)((tileY((double)l[0],z)*TILE-cy)*scale+h/2);String t=(String)l[2];
            android.graphics.Paint tp=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);tp.setTextSize(dp(10.5f));tp.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
            float tw=tp.measureText(t)+dp(12),bx=Math.max(dp(2),Math.min(w-tw-dp(2),x-tw/2)),by=Math.max(dp(2),y-dp(30));
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.argb(70,0,0,0));c.drawRoundRect(new RectF(bx,by+dp(1.5f),bx+tw,by+dp(21.5f)),dp(6),dp(6),paint);
            paint.setColor(Color.WHITE);c.drawRoundRect(new RectF(bx,by,bx+tw,by+dp(20)),dp(6),dp(6),paint);c.drawLine(x,by+dp(20),x,y,paint);
            paint.setColor((int)l[3]);c.drawCircle(x,y,dp(3.5f),paint);tp.setColor((int)l[3]);c.drawText(t,bx+dp(6),by+dp(14),tp);
        }
    }
    void setLegend(boolean on){legend=on;invalidate();}
    private void drawLegend(Canvas c,float w,int reached,int total){
        if(total<1)return;int rows=Math.min(total,8);boolean more=total>8;float s=Math.min(lineScale,1.1f),rowH=dp(17)*s,pad=dp(8)*s,pw=dp(78)*s,ph=pad*2+rowH*(rows+1)+(more?rowH:0);
        float x=w-pw-dp(10)*s,y=dp(10)*s;paint.setStyle(Paint.Style.FILL);paint.setColor(darkMode?Color.argb(235,22,22,26):Color.argb(240,255,255,255));c.drawRoundRect(new RectF(x,y,x+pw,y+ph),dp(10)*s,dp(10)*s,paint);
        android.graphics.Paint tp=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);tp.setTextSize(dp(10)*s);tp.setColor(darkMode?Color.rgb(154,160,166):Color.rgb(95,99,104));c.drawText("Kilometres",x+pad,y+pad+rowH*.7f,tp);
        tp.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        for(int k=1;k<=rows;k++){float ry=y+pad+rowH*k+rowH*.5f;int a=k<=reached?255:90;paint.setColor(kmColor(k));paint.setAlpha(a);c.drawCircle(x+pad+dp(4)*s,ry,dp(4.5f)*s,paint);paint.setAlpha(255);
            tp.setColor(darkMode?Color.rgb(245,245,247):Color.rgb(11,11,13));tp.setAlpha(a);c.drawText("km "+k,x+pad+dp(14)*s,ry+tp.getTextSize()*.36f,tp);}
        if(more){tp.setAlpha(170);c.drawText("+ "+(total-8)+" more",x+pad,y+pad+rowH*(rows+1)+rowH*.7f,tp);}
    }
    /** Start: green round pin. Stop: green square pin. */
    private void startPin(Canvas c,float x,float y){float s=lineScale;paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(x,y,dp(8)*s,paint);paint.setColor(Color.rgb(52,168,83));c.drawCircle(x,y,dp(5.5f)*s,paint);}
    private void stopPin(Canvas c,float x,float y){float s=lineScale,o=dp(8)*s,i=dp(5)*s;paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawRoundRect(new RectF(x-o,y-o,x+o,y+o),dp(3)*s,dp(3)*s,paint);paint.setColor(Color.rgb(52,168,83));c.drawRoundRect(new RectF(x-i,y-i,x+i,y+i),dp(1.5f)*s,dp(1.5f)*s,paint);}

    // ---- Replay: the route drawn as it was walked ----
    private float replay=-1;private String replayFor;private java.util.List<double[]> rp=new ArrayList<>();private double rpTotalS,rpTotalM;
    /** 0 to 1 through the session by recorded time; -1 turns replay off and shows the whole route. */
    void setReplay(float f){replay=f;invalidate();}
    float replay(){return replay;}
    /** Distance walked and whether running, at the current replay point: {metres, run 1/0, seconds}. */
    double[] replayState(){prepareReplay();return stateAt(replay<0?1:replay);}
    /** Raw track with a light five-point average: {lat, lon, run, metres so far, seconds, new stretch}. */
    private void prepareReplay(){
        if(route.equals(replayFor))return;replayFor=route;rp=new ArrayList<>();
        try{JSONArray a=new JSONArray(route);double m=0;double[] prev=null;
            for(int i=0;i<a.length();i++){JSONObject q=a.optJSONObject(i);if(q==null)continue;double la=0,lo=0;int n=0;
                for(int j=Math.max(0,i-2);j<=Math.min(a.length()-1,i+2);j++){JSONObject r=a.optJSONObject(j);if(r==null||(j!=i&&r.optBoolean("break",false)))continue;la+=r.optDouble("lat");lo+=r.optDouble("lon");n++;}
                if(i==0||i==a.length()-1){la=q.optDouble("lat");lo=q.optDouble("lon");n=1;}
                boolean gap=q.optBoolean("break",false);if(prev!=null&&!gap)m+=Insights.metres(prev[0],prev[1],q.optDouble("lat"),q.optDouble("lon"));
                prev=new double[]{q.optDouble("lat"),q.optDouble("lon")};
                rp.add(new double[]{la/n,lo/n,"r".equals(q.optString("t"))?1:0,m,q.optDouble("s",i),gap?1:0});}
            rpTotalM=m;rpTotalS=rp.isEmpty()?0:rp.get(rp.size()-1)[4];
        }catch(Exception ignored){}
    }
    /** Index (with fraction) of the replay point for a time fraction; GPS time keeps slow stretches slow. */
    private double indexAt(float f){
        if(rp.size()<2)return 0;double t0=rp.get(0)[4],t=t0+Math.max(0,Math.min(1,f))*(rpTotalS-t0);
        for(int i=1;i<rp.size();i++)if(rp.get(i)[4]>=t){double a=rp.get(i-1)[4],b=rp.get(i)[4];return i-1+(b>a?Math.max(0,Math.min(1,(t-a)/(b-a))):1);}
        return rp.size()-1;
    }
    private double[] stateAt(float f){if(rp.size()<2)return new double[]{0,0,0};double ix=indexAt(f);int i=(int)Math.floor(ix);int j=Math.min(rp.size()-1,i+1);double fr=ix-i;double[] a=rp.get(i),b=rp.get(j);return new double[]{a[3]+(b[3]-a[3])*fr,b[2],a[4]+(b[4]-a[4])*fr};}
    private void drawReplay(Canvas c,int z,double centerX,double centerY,double scale,float w,float h){
        prepareReplay();if(rp.size()<2)return;double ix=indexAt(Math.max(0,Math.min(1,replay)));int end=(int)Math.floor(ix);double fr=ix-end;
        float[] xs=new float[rp.size()],ys=new float[rp.size()];
        for(int i=0;i<rp.size();i++){xs[i]=(float)((tileX(rp.get(i)[1],z)*TILE-centerX)*scale+w/2);ys[i]=(float)((tileY(rp.get(i)[0],z)*TILE-centerY)*scale+h/2);}
        float cx=xs[end],cy=ys[end];if(end+1<rp.size()&&rp.get(end+1)[5]==0){cx+=(xs[end+1]-xs[end])*fr;cy+=(ys[end+1]-ys[end])*fr;}
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        for(int pass=0;pass<2;pass++){
            for(int i=1;i<=Math.min(end+1,rp.size()-1);i++){if(rp.get(i)[5]>0)continue;float x2=xs[i],y2=ys[i];if(i==end+1){x2=cx;y2=cy;}
                if(pass==0){paint.setStrokeWidth(dp(8)*lineScale);paint.setColor(darkMode?Color.argb(190,0,0,0):Color.argb(235,255,255,255));}
                else{paint.setStrokeWidth(dp(4.8f)*lineScale);paint.setColor(rp.get(i)[2]>0?runColor:routeColor);}
                c.drawLine(xs[i-1],ys[i-1],x2,y2,paint);}
        }
        // Kilometre dots that have been reached.
        double walked=stateAt(Math.max(0,Math.min(1,replay)))[0];int reached=(int)(walked/1000);
        for(int k=1;k<=reached;k++){double target=k*1000;for(int i=1;i<rp.size();i++)if(rp.get(i)[3]>=target){double a=rp.get(i-1)[3],b=rp.get(i)[3],f2=b>a?(target-a)/(b-a):0;float mx=(float)(xs[i-1]+(xs[i]-xs[i-1])*f2),my=(float)(ys[i-1]+(ys[i]-ys[i-1])*f2);
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(mx,my,dp(5)*lineScale,paint);paint.setColor(kmColor(k));c.drawCircle(mx,my,dp(3.5f)*lineScale,paint);break;}}
        startPin(c,xs[0],ys[0]);
        if(replay>=1){stopPin(c,xs[rp.size()-1],ys[rp.size()-1]);}
        else{boolean run=rp.get(Math.min(rp.size()-1,end+1))[2]>0;int col=run?runColor:routeColor;paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(60,Color.red(col),Color.green(col),Color.blue(col)));c.drawCircle(cx,cy,dp(15)*lineScale,paint);
            paint.setColor(Color.WHITE);c.drawCircle(cx,cy,dp(8)*lineScale,paint);paint.setColor(col);c.drawCircle(cx,cy,dp(5)*lineScale,paint);}
        if(legend)drawLegend(c,w,reached,(int)(rpTotalM/1000));
    }

    /** Thicker lines and markers, for large renders such as the share image. */
    void setLineScale(float scale){lineScale=scale;invalidate();}
    /** How far a short route may be zoomed in to fill the view: the video keeps the streets around a short walk in sight. */
    private double maxFit=2.5,maxFitZoom=21;
    void setMaxFit(double scale,double zoom){maxFit=scale;maxFitZoom=zoom;invalidate();}
    /** Lets the user drag, pinch and double-tap to explore. Small previews stay static. */
    void setInteractive(boolean on){
        interactive=on;if(!on||gestures!=null)return;
        gestures=new android.view.GestureDetector(getContext(),new android.view.GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(android.view.MotionEvent e){return true;}
            @Override public boolean onScroll(android.view.MotionEvent a,android.view.MotionEvent b,float dx,float dy){enterManual();double world=TILE*Math.pow(2,mZoom);mX=clamp(mX+dx/world);mY=clamp(mY+dy/world);invalidate();return true;}
            @Override public boolean onDoubleTap(android.view.MotionEvent e){zoomAround(e.getX(),e.getY(),1);return true;}
        });
        pinch=new android.view.ScaleGestureDetector(getContext(),new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(android.view.ScaleGestureDetector d){zoomAround(d.getFocusX(),d.getFocusY(),Math.log(d.getScaleFactor())/Math.log(2));return true;}
        });
    }
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private void enterManual(){if(!manual){manual=true;mX=lastX;mY=lastY;mZoom=lastZf;followLocation=false;}}
    private void zoomAround(float fx,float fy,double dz){
        enterManual();double w0=TILE*Math.pow(2,mZoom),px=mX+(fx-getWidth()/2f)/w0,py=mY+(fy-getHeight()/2f)/w0;
        mZoom=Math.max(3,Math.min(19.8,mZoom+dz));double w1=TILE*Math.pow(2,mZoom);
        mX=clamp(px-(fx-getWidth()/2f)/w1);mY=clamp(py-(fy-getHeight()/2f)/w1);invalidate();
    }
    /** Back to fitting the whole route (or following the user when live). */
    void resetView(){manual=false;invalidate();}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        if(!interactive){
            int act=e.getActionMasked();
            if(act==android.view.MotionEvent.ACTION_DOWN){downX=e.getX();downY=e.getY();moved=false;}
            else if(act==android.view.MotionEvent.ACTION_MOVE&&Math.hypot(e.getX()-downX,e.getY()-downY)>android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop())moved=true;
            if(moved&&(act==android.view.MotionEvent.ACTION_UP)){setPressed(false);return true;}
            return super.onTouchEvent(e);
        }
        int a=e.getActionMasked();
        if(a==android.view.MotionEvent.ACTION_DOWN){gestureActive=true;if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);}
        pinch.onTouchEvent(e);if(!pinch.isInProgress())gestures.onTouchEvent(e);
        if(a==android.view.MotionEvent.ACTION_UP||a==android.view.MotionEvent.ACTION_CANCEL)gestureActive=false;
        return true;
    }
    private String smoothedFor=null;private java.util.List<double[]> smoothedPoints=new ArrayList<>();
    /**
     * The route as drawn: each stretch between GPS gaps is averaged over five fixes and then simplified to
     * 2 m, so GPS wobble on a path walked many times collapses into one line. Walking and running stretches are
     * kept apart so each can be drawn in its own colour.
     */
    private java.util.List<double[]> smoothed(){
        if(route.equals(smoothedFor))return smoothedPoints;
        java.util.List<double[]> out=new ArrayList<>();java.util.List<double[]> run=new ArrayList<>();int runType=0;
        try{
            JSONArray a=new JSONArray(route);
            for(int i=0;i<=a.length();i++){
                JSONObject p=i<a.length()?a.optJSONObject(i):null;
                int type=p!=null&&"r".equals(p.optString("t"))?1:0;
                boolean gap=p!=null&&p.optBoolean("break",false);
                if(!run.isEmpty()&&(p==null||gap||type!=runType)){
                    double[] tail=run.get(run.size()-1);
                    flush(run,runType,out);run.clear();
                    // A walk/run switch is not a gap: the next colour starts where the last one ended.
                    if(p!=null&&!gap)run.add(tail);
                }
                if(p!=null){runType=type;run.add(new double[]{p.optDouble("lat"),p.optDouble("lon")});}
            }
        }catch(Exception ignored){}
        smoothedFor=route;smoothedPoints=out;return out;
    }
    /** Averages a stretch over five fixes, simplifies it to 2 m, and appends {lat, lon, newStretch, isRun}. */
    private static void flush(java.util.List<double[]> run,int type,java.util.List<double[]> out){
        java.util.List<double[]> avg=new ArrayList<>();
        for(int k=0;k<run.size();k++){double la=0,lo=0;int n=0;for(int j=Math.max(0,k-2);j<=Math.min(run.size()-1,k+2);j++){la+=run.get(j)[0];lo+=run.get(j)[1];n++;}avg.add(new double[]{la/n,lo/n});}
        if(!avg.isEmpty()){avg.set(0,run.get(0));avg.set(avg.size()-1,run.get(run.size()-1));}
        java.util.List<double[]> kept=simplify(avg,2.0);
        for(int k=0;k<kept.size();k++)out.add(new double[]{kept.get(k)[0],kept.get(k)[1],k==0?1:0,type});
    }
    /** Douglas-Peucker in metres (equirectangular is plenty at walking scale). */
    private static java.util.List<double[]> simplify(java.util.List<double[]> pts,double eps){
        if(pts.size()<3)return pts;
        boolean[] keep=new boolean[pts.size()];keep[0]=keep[pts.size()-1]=true;
        java.util.ArrayDeque<int[]> stack=new java.util.ArrayDeque<>();stack.push(new int[]{0,pts.size()-1});
        double mLat=111320,mLon=111320*Math.cos(Math.toRadians(pts.get(0)[0]));
        while(!stack.isEmpty()){
            int[] r=stack.pop();double[] a=pts.get(r[0]),b=pts.get(r[1]);double ax=a[1]*mLon,ay=a[0]*mLat,bx=b[1]*mLon,by=b[0]*mLat,dx=bx-ax,dy=by-ay,len=Math.max(1e-9,dx*dx+dy*dy);
            int best=-1;double far=0;
            for(int i=r[0]+1;i<r[1];i++){double px=pts.get(i)[1]*mLon,py=pts.get(i)[0]*mLat;double t=Math.max(0,Math.min(1,((px-ax)*dx+(py-ay)*dy)/len));double ex=ax+t*dx-px,ey=ay+t*dy-py,d=Math.sqrt(ex*ex+ey*ey);if(d>far){far=d;best=i;}}
            if(best>0&&far>eps){keep[best]=true;stack.push(new int[]{r[0],best});stack.push(new int[]{best,r[1]});}
        }
        java.util.List<double[]> out=new ArrayList<>();for(int i=0;i<pts.size();i++)if(keep[i])out.add(pts.get(i));return out;
    }
    public void clearCurrentLocation(){if(!hasLocation)return;hasLocation=false;invalidate();}
    public void setEmptyMessage(String message){if(message!=null&&!message.equals(emptyMessage)){emptyMessage=message;invalidate();}}
    public void setFollowLocation(boolean follow){followLocation=follow;if(follow)manual=false;invalidate();}
    public void setTheme(int background,int grid,int track,boolean dark){mapBackground=background;routeGrid=grid;routeColor=track;
        String style=getContext().getSharedPreferences("kadamm_settings",Context.MODE_PRIVATE).getString("mapStyle","auto");
        darkMode="dark".equals(style)?true:"light".equals(style)?false:dark;if("light".equals(style)&&dark)mapBackground=Color.rgb(236,238,240);if("dark".equals(style)&&!dark)mapBackground=Color.rgb(11,11,13);invalidate();}
    /** For the share image: the card decides light or dark, not the app setting. */
    void setThemeExact(int background,int grid,int track,boolean dark){mapBackground=background;routeGrid=grid;routeColor=track;darkMode=dark;invalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();c.drawColor(mapBackground);JSONArray points=points();if(points.length()==0&&!hasLocation){drawEmpty(c,w,h);return;}
        double minLat=90,maxLat=-90,minLon=180,maxLon=-180;for(int i=0;i<points.length();i++){JSONObject p=points.optJSONObject(i);if(p==null)continue;double lat=p.optDouble("lat"),lon=p.optDouble("lon");minLat=Math.min(minLat,lat);maxLat=Math.max(maxLat,lat);minLon=Math.min(minLon,lon);maxLon=Math.max(maxLon,lon);}if(overview&&focus!=null){minLat=focus[0];maxLat=focus[1];minLon=focus[2];maxLon=focus[3];}if(hasLocation){minLat=Math.min(minLat,currentLat);maxLat=Math.max(maxLat,currentLat);minLon=Math.min(minLon,currentLon);maxLon=Math.max(maxLon,currentLon);}double centerLat=followLocation&&hasLocation?currentLat:(minLat+maxLat)/2,centerLon=followLocation&&hasLocation?currentLon:(minLon+maxLon)/2;int z=followLocation&&hasLocation?17:zoomFor(minLat,maxLat,minLon,maxLon,w,h);double world=Math.scalb((double)TILE,z);double centerX=tileX(centerLon,z)*TILE,centerY=tileY(centerLat,z)*TILE;double spanX=Math.max(2,(tileX(maxLon,z)-tileX(minLon,z))*TILE),spanY=Math.max(2,(tileY(minLat,z)-tileY(maxLat,z))*TILE);double scale=followLocation&&hasLocation?1.0:Math.min(maxFit,Math.min(w*.78/spanX,h*.78/spanY));if(!manual&&!(followLocation&&hasLocation)&&z+Math.log(scale)/Math.log(2)>maxFitZoom){int nz=(int)Math.floor(maxFitZoom);double k=Math.pow(2,nz-z);centerX*=k;centerY*=k;z=nz;scale=Math.pow(2,maxFitZoom-nz);}if(manual){z=Math.max(3,Math.min(19,(int)Math.floor(mZoom)));scale=Math.pow(2,mZoom-z);centerX=mX*TILE*Math.scalb(1.0,z);centerY=mY*TILE*Math.scalb(1.0,z);}lastZf=z+Math.log(scale)/Math.log(2);lastX=centerX/(TILE*Math.scalb(1.0,z));lastY=centerY/(TILE*Math.scalb(1.0,z));double left=w/2-centerX*scale,top=h/2-centerY*scale,tileScreen=TILE*scale;
        int x0=(int)Math.floor((-left)/tileScreen),x1=(int)Math.floor((w-left)/tileScreen),y0=(int)Math.floor((-top)/tileScreen),y1=(int)Math.floor((h-top)/tileScreen);int limit=(1<<z);for(int ty=y0;ty<=y1;ty++)for(int tx=x0;tx<=x1;tx++){if(tx<0||tx>=limit||ty<0||ty>=limit)continue;String key=z+"/"+tx+"/"+ty;Bitmap b=tiles.get(key);if(b==null){load(key);continue;}float x=(float)(left+tx*tileScreen),y=(float)(top+ty*tileScreen);paint.setColorFilter(darkMode?DARK_MAP:LIGHT_MAP);c.drawBitmap(b,null,new RectF(x,y,x+(float)tileScreen,y+(float)tileScreen),paint);paint.setColorFilter(null);}
        if(replay>=0){drawReplay(c,z,centerX,centerY,scale,w,h);return;}Path line=new Path(),walkLine=new Path(),runLine=new Path(),gaps=new Path();float px=Float.NaN,py=Float.NaN;for(double[] p:smoothed()){float x=(float)((tileX(p[1],z)*TILE-centerX)*scale+w/2),y=(float)((tileY(p[0],z)*TILE-centerY)*scale+h/2);Path typed=p[3]>0?runLine:walkLine;if(p[2]>0){if(!Float.isNaN(px)&&(x!=px||y!=py)){gaps.moveTo(px,py);gaps.lineTo(x,y);}line.moveTo(x,y);typed.moveTo(x,y);}else{line.lineTo(x,y);typed.lineTo(x,y);}px=x;py=y;}paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(2.5f)*lineScale);paint.setColor(darkMode?Color.argb(200,200,200,205):Color.argb(200,95,99,104));paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(4)*lineScale,dp(4)*lineScale},0));if(!overview)c.drawPath(gaps,paint);paint.setPathEffect(null);if(darkMode){paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(11f)*lineScale);paint.setColor(Color.argb(60,Color.red(routeColor),Color.green(routeColor),Color.blue(routeColor)));c.drawPath(walkLine,paint);paint.setColor(Color.argb(60,Color.red(runColor),Color.green(runColor),Color.blue(runColor)));c.drawPath(runLine,paint);}paint.setColor(darkMode?Color.argb(190,0,0,0):Color.argb(235,255,255,255));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(7.5f)*lineScale);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);c.drawPath(line,paint);paint.setStrokeWidth(dp(4.5f)*lineScale);paint.setColor(routeColor);{JSONObject f0=points.optJSONObject(0),f1=points.optJSONObject(points.length()-1);if(!overview&&f0!=null&&f1!=null&&points.length()>1){float sx=(float)((tileX(f0.optDouble("lon"),z)*TILE-centerX)*scale+w/2),sy=(float)((tileY(f0.optDouble("lat"),z)*TILE-centerY)*scale+h/2),ex=(float)((tileX(f1.optDouble("lon"),z)*TILE-centerX)*scale+w/2),ey=(float)((tileY(f1.optDouble("lat"),z)*TILE-centerY)*scale+h/2);if(Math.hypot(ex-sx,ey-sy)>dp(8))paint.setShader(new android.graphics.LinearGradient(sx,sy,ex,ey,blendTo(routeColor,Color.WHITE,darkMode?.45f:.35f),routeColor,android.graphics.Shader.TileMode.CLAMP));}}c.drawPath(walkLine,paint);paint.setShader(null);paint.setColor(runColor);c.drawPath(runLine,paint);drawOverlay(c,z,centerX,centerY,scale,w,h);if(markers)drawMarkers(c,z,centerX,centerY,scale,w,h);paint.setStyle(Paint.Style.FILL);JSONObject first=points.optJSONObject(0),last=points.optJSONObject(points.length()-1);if(overview){first=null;last=null;}if(first!=null)startPin(c,(float)((tileX(first.optDouble("lon"),z)*TILE-centerX)*scale+w/2),(float)((tileY(first.optDouble("lat"),z)*TILE-centerY)*scale+h/2));if(last!=null&&points.length()>1){float fx=(float)((tileX(last.optDouble("lon"),z)*TILE-centerX)*scale+w/2),fy=(float)((tileY(last.optDouble("lat"),z)*TILE-centerY)*scale+h/2);if(markers&&!hasLocation)stopPin(c,fx,fy);else dot(c,fx,fy,routeColor);}if(legend&&markers&&!overview)drawLegend(c,w,kmShown,kmShown);if(hasLocation){float x=(float)((tileX(currentLon,z)*TILE-centerX)*scale+w/2),y=(float)((tileY(currentLat,z)*TILE-centerY)*scale+h/2);double metersPerPixel=156543.03392*Math.cos(Math.toRadians(currentLat))/Math.scalb(1.0,z);float radius=(float)(currentAccuracy/Math.max(.1,metersPerPixel)*scale);paint.setColor(Color.argb(45,33,150,243));c.drawCircle(x,y,Math.max(dp(12),radius),paint);paint.setColor(Color.WHITE);c.drawCircle(x,y,dp(9),paint);paint.setColor(Color.rgb(30,136,229));c.drawCircle(x,y,dp(6),paint);}
    }
    private void load(String key){if(pending.putIfAbsent(key,Boolean.TRUE)!=null)return;new Thread(()->{HttpURLConnection con=null;try{URL url=new URL("https://tile.openstreetmap.org/"+key+".png");con=(HttpURLConnection)url.openConnection();con.setConnectTimeout(5000);con.setReadTimeout(7000);con.setRequestProperty("User-Agent",UA);con.setUseCaches(true);try(InputStream in=con.getInputStream()){Bitmap b=BitmapFactory.decodeStream(in);if(b!=null)tiles.put(key,b);}}catch(Exception ignored){}finally{if(con!=null)con.disconnect();pending.remove(key);postInvalidate();}} ,"KadammMapTile").start();}
    private int zoomFor(double minLat,double maxLat,double minLon,double maxLon,float w,float h){double baseX=(tileX(maxLon,16)-tileX(minLon,16))*TILE,baseY=(tileY(minLat,16)-tileY(maxLat,16))*TILE;double ratio=Math.max((w*.70)/Math.max(1,baseX),(h*.70)/Math.max(1,baseY));int z=16+(int)Math.floor(Math.log(Math.max(.00001,ratio))/Math.log(2));return Math.max(3,Math.min(18,z));}
    private static double tileX(double lon,int z){return (lon+180)/360*Math.scalb(1.0,z);}private static double tileY(double lat,int z){double rad=Math.toRadians(Math.max(-85.05112878,Math.min(85.05112878,lat)));return (1-Math.log(Math.tan(rad)+1/Math.cos(rad))/Math.PI)/2*Math.scalb(1.0,z);}
    private void drawEmpty(Canvas c,float w,float h){
        paint.setStyle(Paint.Style.FILL);paint.setColor(mapBackground);c.drawRect(0,0,w,h,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setColor(routeGrid);paint.setStrokeWidth(dp(1));
        float cx=w/2,cy=h/2-dp(12);for(int i=1;i<=3;i++)c.drawCircle(cx,cy,dp(16)*i,paint);
        paint.setStyle(Paint.Style.FILL);paint.setColor(routeColor);c.drawCircle(cx,cy,dp(5),paint);
        paint.setColor(darkMode?Color.rgb(148,163,184):Color.rgb(80,91,105));paint.setTextSize(dp(12));paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(emptyMessage,cx,h-dp(18),paint);paint.setTextAlign(Paint.Align.LEFT);
    }
    private void dot(Canvas c,float x,float y,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);c.drawCircle(x,y,dp(7f)*lineScale,paint);paint.setColor(color);c.drawCircle(x,y,dp(4.5f)*lineScale,paint);}
    private static int blendTo(int a,int b,float t){return Color.rgb((int)(Color.red(a)+(Color.red(b)-Color.red(a))*t),(int)(Color.green(a)+(Color.green(b)-Color.green(a))*t),(int)(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));}
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
}
