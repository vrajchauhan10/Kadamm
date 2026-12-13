package com.stride.run;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.widget.RemoteViews;

import java.util.Locale;

/** Lock-screen widget: today's steps in a goal ring, white so it reads on any wallpaper. {@link Wide} adds the goal. */
public class LockWidget extends AppWidgetProvider {
    public static class Wide extends LockWidget {}

    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){DaySteps.sample(c,()->refresh(c.getApplicationContext()));WidgetTick.schedule(c);}

    static void refresh(Context c){
        AppWidgetManager m=AppWidgetManager.getInstance(c);
        for(Class<?> k:new Class<?>[]{LockWidget.class,Wide.class}){
            int[] ids=m.getAppWidgetIds(new ComponentName(c,k));if(ids==null||ids.length==0)continue;boolean wide=k==Wide.class;
            long steps=DaySteps.hasTodayData(c)?DaySteps.todayTotal(c):-1;int goal=Math.max(1,c.getSharedPreferences("kadamm_settings",Context.MODE_PRIVATE).getInt("stepGoal",10000));
            RemoteViews v=new RemoteViews(c.getPackageName(),wide?R.layout.widget_lock_wide:R.layout.widget_lock);
            v.setImageViewBitmap(R.id.lock_image,draw(c,steps,goal,wide));
            v.setContentDescription(R.id.lock_image,steps<0?"Kadamm: no steps yet today":String.format(Locale.US,"%,d of %,d steps today",steps,goal));
            v.setOnClickPendingIntent(R.id.lock_root,PendingIntent.getActivity(c,15,Reminders.launch(c),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
            for(int id:ids)m.updateAppWidget(id,v);
        }
    }

    static Bitmap draw(Context c,long steps,int goal,boolean wide){
        float d=c.getResources().getDisplayMetrics().density,h=66*d,w=wide?148*d:h;Bitmap b=Bitmap.createBitmap(Math.round(w),Math.round(h),Bitmap.Config.ARGB_8888);Canvas cv=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.argb(46,255,255,255));if(wide)cv.drawRoundRect(0,0,w,h,20*d,20*d,p);else cv.drawCircle(h/2,h/2,h/2,p);
        float cx=wide?33*d:h/2,cy=h/2,r=wide?21*d:28*d,f=steps<0?0:Math.min(1f,steps/(float)goal);RectF o=new RectF(cx-r,cy-r,cx+r,cy+r);
        p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(4.5f*d);p.setColor(Color.argb(70,255,255,255));cv.drawOval(o,p);
        if(f>0){p.setColor(Color.WHITE);cv.drawArc(o,-90,Math.max(3f,f*360),false,p);}
        p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));String n=steps<0?"—":String.format(Locale.US,"%,d",steps);
        Drawable walk=c.getDrawable(R.drawable.ic_walk);float s=(wide?24:17)*d,ix=cx-s/2,iy=wide?cy-s/2:cy-21*d;if(walk!=null){walk=walk.mutate();walk.setTint(Color.WHITE);walk.setBounds(Math.round(ix),Math.round(iy),Math.round(ix+s),Math.round(iy+s));walk.draw(cv);}
        if(!wide){p.setTextAlign(Paint.Align.CENTER);fit(p,n,44*d,15*d);cv.drawText(n,cx,cy+9*d,p);return b;}
        float x=64*d,room=w-x-8*d;fit(p,n,room,22*d);cv.drawText(n,x,cy+3*d,p);
        p.setTypeface(Typeface.DEFAULT);p.setColor(Color.argb(215,255,255,255));String g=steps<0?"steps today":f>=1?"goal done ✓":String.format(Locale.US,"of %,d steps",goal);fit(p,g,room,12*d);cv.drawText(g,x,cy+19*d,p);return b;
    }
    private static void fit(Paint p,String t,float room,float size){p.setTextSize(size);while(p.measureText(t)>room&&size>6){size-=1;p.setTextSize(size);}}
}
