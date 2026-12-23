package com.pasingot.app

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Length
import androidx.lifecycle.lifecycleScope
import com.pasingot.app.health.PhoneSteps
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Plays the part of a watch app that syncs a workout done without the phone. Start with
 * "--ei ago 1500 --ei minutes 40" for a run that began 1500 minutes ago; it also lists what
 * Pasingot has shared. "--ez steps true" also tries the phone's step service. Results go to logcat under FakeWatch.
 */
class FakeWatchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            if (intent.getBooleanExtra("steps", false)) runCatching {
                val phone = PhoneSteps(this@FakeWatchActivity)
                phone.start()
                Log.i("FakeWatch", "phone steps, counter present ${phone.supported()}: ${phone.read(LocalDate.now())}")
            }.onFailure { Log.e("FakeWatch", "phone steps failed", it) }
            runCatching {
                val client = HealthConnectClient.getOrCreate(this@FakeWatchActivity)
                val minutes = intent.getIntExtra("minutes", 0)
                if (minutes > 0) {
                    val start = Instant.now().minusSeconds(intent.getIntExtra("ago", 1500) * 60L)
                    val end = start.plusSeconds(minutes * 60L)
                    val zone = ZoneId.systemDefault().rules.getOffset(start)
                    val watch = Device(type = Device.TYPE_WATCH, manufacturer = "Test", model = "Watch")
                    fun meta(kind: String) = Metadata.activelyRecorded(watch, "$kind-${start.epochSecond}")
                    client.insertRecords(
                        listOf<Record>(
                            ExerciseSessionRecord(startTime = start, startZoneOffset = zone, endTime = end, endZoneOffset = zone, metadata = meta("run"), exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_RUNNING),
                            DistanceRecord(start, zone, end, zone, Length.meters(minutes * 150.0), meta("distance")),
                            StepsRecord(start, zone, end, zone, minutes * 160L, meta("steps")),
                            HeartRateRecord(start, zone, end, zone, (0 until minutes).map { HeartRateRecord.Sample(start.plusSeconds(it * 60L), 140L + it % 11) }, meta("heart")),
                        ),
                    )
                }
                val seen = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.after(Instant.now().minusSeconds(3 * 86_400))))
                for (r in seen.records) Log.i("FakeWatch", "session ${r.metadata.dataOrigin.packageName} ${r.title} type ${r.exerciseType} ${r.startTime} to ${r.endTime}")
                Log.i("FakeWatch", "done")
            }.onFailure { Log.e("FakeWatch", "failed", it) }
            finish()
        }
    }
}
