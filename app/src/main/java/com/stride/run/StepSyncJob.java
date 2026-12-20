package com.stride.run;

import android.app.job.JobScheduler;
import android.content.Context;

/** Starts the 15-minute background sync ({@link SyncManager}, {@link SyncWorker}) and runs what depends on fresh data. */
final class StepSyncJob {
    private StepSyncJob() {}
    /** The job Kadamm used until 12.0. Android keeps it across updates, so it's cancelled. */
    private static final int OLD_JOB=4101;

    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);if(js!=null&&js.getPendingJob(OLD_JOB)!=null)js.cancel(OLD_JOB);
        try{SyncManager.schedule(c);}catch(Exception e){android.util.Log.w("KadammSync","background sync not scheduled",e);}
    }
    static void after(Context c){
        VehicleSteps.recompute(c);Weather.fill(c);Reminders.check(c);AppUpdate.remindIfDue(c);TrainerCoach.notifyIfDue(c);HealthAlerts.notifyIfDue(c);Wrap.notifyIfDue(c);WearBridge.pushToday(c);StepsWidget.refresh(c);
    }
}
