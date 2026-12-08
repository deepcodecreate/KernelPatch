package su.kernelpatch.deepcode.core.base

import android.app.job.JobService
import android.content.Context
import su.kernelpatch.deepcode.core.patch

abstract class BaseJobService : JobService() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base.patch())
    }
}
