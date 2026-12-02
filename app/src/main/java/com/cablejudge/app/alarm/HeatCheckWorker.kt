package com.cablejudge.app.alarm

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Android runs this in the background while the phone charges: one temperature check, then book the next. */
class HeatCheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (!HeatAlarm.isEnabled(applicationContext)) return Result.success()
        HeatAlarm.check(applicationContext)
        HeatAlarm.scheduleNext(applicationContext)
        return Result.success()
    }
}
