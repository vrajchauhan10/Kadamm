package com.stride.run;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Recovery (0–100 %), built like WHOOP's from open data: every measure is compared with your own normal (the last 30
 * days) and moves the score up or down from 50 by a number of points you can see.
 *
 * <p>Three measures can lift or lower it: HRV (weight 35), resting heart rate (20) and last night's Sleep score (25,
 * which already holds time asleep against your need, deep and REM sleep, waking and regular times). Three are warning
 * signs that can only lower it, because being normal is the good case: breathing rate (8), skin temperature (7) and
 * blood oxygen (5). Each measure gets 0–100 points, 50 being "as usual"; its effect is weight × (points − 50) divided
 * by the weights of the two-way measures you have, so with all of them a warning sign can take off at most 12 points
 * together. A measure nobody recorded is left out, never guessed. Plain Java, so it's unit tested.
 */
final class RecoveryScore {
    /** One measure: what it read, your normal, its points (0–100, 50 = as usual) and its signed effect on the total. */
    static final class Factor {
        final String name,value,normal,why;final int points,weight;final boolean twoWay;double effect;
        Factor(String n,String v,String no,int p,int w,boolean t,String y){name=n;value=v;normal=no;points=p;weight=w;twoWay=t;why=y;}
        String signed(){long e=Math.round(effect);return e>0?"+"+e:e<0?"−"+(-e):"±0";}
    }
    final List<Factor> factors=new ArrayList<>();int total=-1;

    static final int HRV=35,RHR=20,SLEEP=25,RESP=8,SKIN=7,SPO2=5;

    /** HRV in ms against the mean and spread of the log of your recent nights: one spread above normal gives 75 points. */
    static Factor hrv(double ms,double logMean,double logSd){
        double z=(Math.log(ms)-logMean)/Math.max(.05,logSd);int p=pts(50+25*z);
        return new Factor("HRV",String.format(Locale.US,"%.0f ms",ms),String.format(Locale.US,"normal %.0f ms",Math.exp(logMean)),p,HRV,true,
                z>=.5?"Higher than usual: your body is rested":z<=-.5?"Lower than usual: your body is still under load":"About your usual");
    }
    /** Resting heart rate: lower than your normal is better; one spread (at least 1.5 bpm) above normal gives 25 points. */
    static Factor restingHr(double bpm,double mean,double sd){
        double z=(bpm-mean)/Math.max(1.5,sd);int p=pts(50-25*z);
        return new Factor("Resting heart rate",Math.round(bpm)+" bpm",String.format(Locale.US,"normal %.0f bpm",mean),p,RHR,true,
                z<=-.5?"Lower than usual: a good sign":z>=.5?"Higher than usual: stress, illness, alcohol or a late meal can do this":"About your usual");
    }
    /** Last night's Sleep score (0–100): 70 counts as neutral, 100 gives 100 points and 40 or less none. */
    static Factor sleep(int sleepScore,String asleep){
        int p=pts(50+(sleepScore-70)*50/30.0);
        return new Factor("Sleep",asleep+" · score "+sleepScore,SleepScore.word(sleepScore),p,SLEEP,true,
                sleepScore>=80?"A good night":sleepScore>=60?"An average night":"A poor night: this lowers recovery the most after HRV");
    }
    /** Breathing rate while asleep: up to 0.5 a minute above normal is fine; 1.5 or more above takes all its points. */
    static Factor breathing(double perMin,double mean){
        double d=perMin-mean;int p=d<=.5?50:pts(50-(d-.5)*50);
        return new Factor("Breathing rate",String.format(Locale.US,"%.1f /min",perMin),String.format(Locale.US,"normal %.1f",mean),p,RESP,false,
                p<50?"Higher than usual: often the first sign of illness or heavy training":"Normal");
    }
    /** Skin temperature change (°C, as the watch gives it) against your usual change: within 0.5 °C is fine. */
    static Factor skin(double change,double mean){
        double d=Math.abs(change-mean);int p=d<=.5?50:pts(50-(d-.5)*60);
        return new Factor("Skin temperature",String.format(Locale.US,"%+.1f °C",Math.abs(change)<.05?0.0:change),String.format(Locale.US,"normal %+.1f °C",Math.abs(mean)<.05?0.0:mean),p,SKIN,false,
                p<50?(change>mean?"Warmer than usual: illness, alcohol or a hot room can do this":"Cooler than usual"):"Normal");
    }
    /** Blood oxygen (%): up to 1.5 points under your normal is fine; under 92 % is always counted as low. */
    static Factor oxygen(double pct,double mean){
        double drop=mean-pct;int p=drop<=1.5?50:pts(50-(drop-1.5)*15);if(pct<92)p=Math.min(p,20);
        return new Factor("Blood oxygen",String.format(Locale.US,"%.0f %%",pct),String.format(Locale.US,"normal %.0f %%",mean),p,SPO2,false,
                p<50?"Lower than usual":"Normal");
    }

    /** The total from the measures given; needs at least one two-way measure, else it stays −1. */
    static RecoveryScore of(List<Factor> in){
        RecoveryScore r=new RecoveryScore();r.factors.addAll(in);double w=0;for(Factor f:in)if(f.twoWay)w+=f.weight;if(w==0)return r;
        // The total is 50 plus the rounded effects shown, so the rows always add up to it.
        double sum=50;for(Factor f:in){f.effect=f.weight*(f.points-50)/w;sum+=Math.round(f.effect);}
        r.total=pts(sum);return r;
    }
    /** {kind, text}: what helped most and what held it back most (an effect of 2 points or more), or null. */
    String[] best(){Factor b=null;for(Factor f:factors)if(f.effect>=2&&(b==null||f.effect>b.effect))b=f;return b==null?null:new String[]{b.name,b.why};}
    String[] worst(){Factor b=null;for(Factor f:factors)if(f.effect<=-2&&(b==null||f.effect<b.effect))b=f;return b==null?null:new String[]{b.name,b.why};}

    private static int pts(double x){return (int)Math.round(Math.max(0,Math.min(100,x)));}
}
