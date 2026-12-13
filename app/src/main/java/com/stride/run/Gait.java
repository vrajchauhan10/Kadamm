package com.stride.run;

import java.util.ArrayDeque;

/**
 * Decides walking or running, and moving or stopped, from step-counter readings. Plain Java, so recorded walks can be
 * replayed through it.
 *
 * Some phones hand steps over in bundles 10-15 seconds apart, and the first bundle of a walk holds steps whose times
 * aren't known. So cadence is only measured between bundles (never from the first one), over 20 seconds, and "stopped"
 * needs a pause longer than any bundle gap.
 */
final class Gait {
    private static final long WINDOW=20000L,MIN_SPAN=10000L;
    /** A type change needs this long of agreeing readings. */
    static final long HOLD=10000L;
    /** No steps for this long means stopped; then this many new steps mean moving again. */
    static final long STOP_AFTER=25000L;static final int RESUME_STEPS=6;
    /** Steps arriving after a gap up to STOP_AFTER belong to the gap when they fill it at 40 a minute or more. */
    private static final double FILLED_PER_MS=40/60000d;

    private final ArrayDeque<long[]> window=new ArrayDeque<>();
    private long lastAt=-1,candidateSince=0,began=-1;private int lastTotal=0,agree=0,stoppedTotal=0;private boolean moving=true,settled=false;
    private String candidate=null;
    String type="Walk";float cadence=-1;
    /** How long the new type had already been going when {@link #decide} changed it; -1 when it was so from the start. */
    long since=0;

    /** A reading: total steps after it, at this time (ms). Returns the part of the gap before it that was spent walking. */
    long step(long at,int total){
        if(lastAt>=0&&at<lastAt)at=lastAt;long gap=lastAt<0?0:at-lastAt;int delta=total-lastTotal;
        // After a real stop the window restarts, so the pause doesn't water down the cadence.
        if(lastAt<0||gap>STOP_AFTER)window.clear();
        window.addLast(new long[]{at,total});while(window.size()>2&&at-window.peekFirst()[0]>WINDOW)window.pollFirst();
        long[] first=window.peekFirst();long span=at-first[0];cadence=span>=MIN_SPAN?(total-first[1])*60000f/span:-1;
        if(!moving&&total-stoppedTotal>=RESUME_STEPS)moving=true;
        if(began<0)began=at;lastAt=at;lastTotal=total;
        return gap<=STOP_AFTER&&delta>=gap*FILLED_PER_MS?gap:0;
    }
    /** Moving or stopped, without flickering: stopped after 25 s without steps, moving again after 6 new ones. */
    boolean moving(long now){
        if(lastAt>=0&&moving&&now-lastAt>STOP_AFTER){moving=false;stoppedTotal=lastTotal;}
        return moving&&lastAt>=0;
    }
    /**
     * Running is 150+ steps a minute, or 135+ at 8 km/h or faster; GPS showing walking speed overrules anything under
     * 165. Walking is 130 or fewer at under 9 km/h. In between, the type stays. speed is m/s, or negative when unknown.
     * True when the type changed.
     */
    boolean decide(long now,double speed){
        boolean fast=speed>=0;String target=type;
        if(cadence<0||now-lastAt>STOP_AFTER)return false;
        if(cadence>=165||cadence>=150&&(!fast||speed>=1.9)||cadence>=135&&speed>=2.2)target="Run";
        else if(cadence<=130&&(!fast||speed<2.6))target="Walk";
        if(target.equals(type)){candidate=null;agree=0;if(now-began>30000L)settled=true;return false;}
        if(!target.equals(candidate)){candidate=target;candidateSince=now;agree=0;}
        if(++agree<3||now-candidateSince<HOLD)return false;
        type=target;candidate=null;agree=0;since=settled?now-candidateSince:-1;settled=true;return true;
    }
    void choose(String t){type=t;candidate=null;agree=0;settled=true;}
}
