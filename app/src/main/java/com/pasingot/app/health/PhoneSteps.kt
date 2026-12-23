package com.pasingot.app.health

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.FitnessLocal
import com.google.android.gms.fitness.LocalRecordingClient
import com.google.android.gms.fitness.data.LocalDataType
import com.google.android.gms.fitness.data.LocalField
import com.google.android.gms.fitness.request.LocalDataReadRequest
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Steps from the phone's own counter. Google Play services keeps counting on the phone when the
 * app is closed, without an account, and remembers the last 10 days.
 */
class PhoneSteps(private val context: Context) {
    val permission: String? = if (Build.VERSION.SDK_INT >= 29) Manifest.permission.ACTIVITY_RECOGNITION else null

    fun supported(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_STEP_COUNTER) &&
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
                context, LocalRecordingClient.LOCAL_RECORDING_CLIENT_MIN_VERSION_CODE,
            ) == ConnectionResult.SUCCESS

    fun allowed() = permission == null || context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun start() {
        FitnessLocal.getLocalRecordingClient(context).subscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).wait()
    }

    @SuppressLint("MissingPermission")
    suspend fun stop() {
        FitnessLocal.getLocalRecordingClient(context).unsubscribe(LocalDataType.TYPE_STEP_COUNT_DELTA).wait()
    }

    /** Steps by epoch day for the days still remembered. */
    @SuppressLint("MissingPermission")
    suspend fun read(today: LocalDate): Map<Long, Int> {
        val zone = ZoneId.systemDefault()
        val request = LocalDataReadRequest.Builder()
            .aggregate(LocalDataType.TYPE_STEP_COUNT_DELTA)
            .bucketByTime(1, TimeUnit.DAYS)
            .setTimeRange(
                today.minusDays(9).atStartOfDay(zone).toEpochSecond(),
                today.plusDays(1).atStartOfDay(zone).toEpochSecond(), TimeUnit.SECONDS,
            )
            .build()
        val response = FitnessLocal.getLocalRecordingClient(context).readData(request).wait()
        return response.buckets.associate { b ->
            // The middle of the bucket names the right day even when clocks change.
            val middle = (b.getStartTime(TimeUnit.SECONDS) + b.getEndTime(TimeUnit.SECONDS)) / 2
            val day = Instant.ofEpochSecond(middle).atZone(zone).toLocalDate()
            day.toEpochDay() to b.dataSets.flatMap { it.dataPoints }.sumOf { it.getValue(LocalField.FIELD_STEPS).asInt() }
        }
    }

    private suspend fun <T> Task<T>.wait(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }
}
