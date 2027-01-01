package dev.goalpulse;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** JobScheduler keeps pending network work when the device is offline or asleep. */
public final class TickJob extends JobService {
    private JobParameters running;

    @Override public boolean onStartJob(JobParameters job) {
        running=job;
        return TickSync.startJob(this,retry->{
            if (running!=job) return;
            running=null;
            jobFinished(job,retry);
        });
    }

    @Override public boolean onStopJob(JobParameters job) {
        running=null;
        return TickSync.enabled(Store.get(this));
    }
}
