package com.stride.run;

import java.util.ArrayList;
import java.util.List;

/**
 * A night's score (0–100) and its one piece of advice, worked out only from what was measured. A part that wasn't
 * measured (stages without a watch, regularity before 5 nights) is left out and the others count for more; it is never
 * filled in with a guess. Plain Java, so it's unit tested.
 */
final class SleepScore {
    /** {name, points 0–100, why}. */
    static final class Part { final String name,why;final int points,weight;Part(String n,int p,int w,String y){name=n;points=p;weight=w;why=y;} }
    final List<Part> parts=new ArrayList<>();int total;

    /**
     * Minutes throughout. {@code staged}: light, deep, REM and awake were measured. {@code off}: how far bedtime and wake
     * time were from your usual ones on average, or −1 when there are too few nights to know.
     */
    static SleepScore of(int asleep,int need,boolean staged,int light,int deep,int rem,int awake,int off){
        SleepScore s=new SleepScore();int d=part(asleep/(double)Math.max(1,need));
        s.parts.add(new Part("Time asleep",d,50,hm(asleep)+" of the "+hm(need)+" you needed"));
        int tot=light+deep+rem;
        if(staged&&tot>0){double dp=deep/(double)tot,rp=rem/(double)tot;
            // Full points from the low end of a typical adult night: 13 % deep and 20 % REM.
            s.parts.add(new Part("Deep and REM sleep",(part(dp/.13)+part(rp/.20))/2,20,Math.round(dp*100)+"% deep, "+Math.round(rp*100)+"% REM"));
            // 5 % of the night awake is normal and costs nothing; from 30 % there are no points left.
            double up=awake/(double)(tot+awake);s.parts.add(new Part("Staying asleep",(int)Math.round(100*clamp((.30-up)/.25)),15,awake+" min awake"));}
        if(off>=0)s.parts.add(new Part("Regular times",(int)Math.round(100*clamp(1-off/120.0)),15,off<=15?"Close to your usual times":off+" min from your usual times"));
        double sum=0,w=0;for(Part p:s.parts){sum+=p.points*p.weight;w+=p.weight;}s.total=(int)Math.round(sum/w);return s;
    }
    static String word(int score){return score>=90?"Excellent":score>=80?"Good":score>=60?"Fair":"Poor";}
    private static int part(double x){return (int)Math.round(100*clamp(x));}
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    static String hm(int min){return min<60?min+" min":min/60+" h "+min%60+" min";}

    /** {kind, text}: the most useful advice for this night, skipping the kinds in {@code muted} (you said no to them). */
    static String[] advice(int asleep,int need,boolean staged,int light,int deep,int rem,int awake,int off,java.util.Set<String> muted){
        List<String[]> all=new ArrayList<>();int tot=Math.max(1,light+deep+rem),missed=need-asleep;
        if(missed>=90)all.add(new String[]{"short","You slept "+hm(missed)+" less than you needed. Going to bed earlier the next night helps more than sleeping in, which shifts your body clock."});
        if(staged&&awake>=45)all.add(new String[]{"awake","You were awake for "+awake+" minutes during the night. A cool, dark room and no coffee after lunch are the changes most likely to help."});
        if(off>=60)all.add(new String[]{"times","Your times were about "+off+" minutes away from your usual ones. Getting up at the same time every day, weekends too, is what steadies sleep most."});
        if(staged&&deep*100/tot<13)all.add(new String[]{"deep",Math.round(deep*100f/tot)+"% of your sleep was deep; 13 to 23% is typical. Walking or running during the day tends to raise it. Alcohol in the evening lowers it."});
        if(staged&&rem*100/tot<18)all.add(new String[]{"rem",Math.round(rem*100f/tot)+"% of your sleep was REM; 20 to 25% is typical. Most REM comes near morning, so a short night cuts it first."});
        if(missed>=30&&missed<90)all.add(new String[]{"bit","You were "+missed+" minutes short of what you needed. Going to bed a little earlier the next night makes it up."});
        for(String[] a:all)if(!muted.contains(a[0]))return a;
        return missed<30?new String[]{"good","You got the sleep you needed. Keeping the same bedtime makes the next night easier too."}:new String[]{"rest","Nothing new to suggest for this night."};
    }
}
