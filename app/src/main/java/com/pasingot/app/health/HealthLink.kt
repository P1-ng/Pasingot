package com.pasingot.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import com.pasingot.app.domain.Found
import com.pasingot.app.domain.Import
import com.pasingot.app.domain.kcalFor
import com.pasingot.app.model.WorkoutLog
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * Reads what watch and ring apps leave in Health Connect, Android's shared health store on the
 * phone, and shares Pasingot's own workouts there. A watch used without the phone syncs to its own
 * app later, so its workouts simply turn up on the next read.
 */
class HealthLink(private val context: Context) {
    enum class Status { UNAVAILABLE, NEEDS_INSTALL, READY }

    fun status() = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.READY
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_INSTALL
        else -> Status.UNAVAILABLE
    }

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> =
        if (status() == Status.READY) client.permissionController.getGrantedPermissions() else emptySet()

    /** Workouts other apps recorded since [since]. Unchanged older ones in [known] aren't measured again. */
    suspend fun workouts(since: Instant, kg: Double, granted: Set<String>, known: List<WorkoutLog>): List<Found> {
        val now = Instant.now()
        val sessions = all(ExerciseSessionRecord::class, since, now, emptySet())
        val old = known.filter { it.externalId != null }.associateBy { it.externalId }
        return sessions.filter { it.metadata.dataOrigin.packageName != context.packageName && it.endTime > it.startTime }.map { s ->
            val revision = s.metadata.lastModifiedTime.toEpochMilli()
            val before = old[s.metadata.id]
            // Heart rate can arrive after the workout itself, so recent ones are looked at again.
            if (before != null && before.externalRevision == revision && s.endTime < now.minusSeconds(2 * 86_400)) {
                return@map Found(
                    s.metadata.id, revision, before.source.orEmpty(), before.title, s.startTime.toEpochMilli(), s.endTime.toEpochMilli(),
                    before.meters, before.kcal, before.bpm,
                )
            }
            val kind = Kinds.of(s.exerciseType)
            val m = measure(s.startTime, s.endTime, kg, granted, s.metadata.dataOrigin)
            Found(
                id = s.metadata.id, revision = revision, source = appName(s.metadata.dataOrigin.packageName),
                title = kind.title ?: s.title?.takeIf { it.isNotBlank() }?.take(40) ?: "Workout",
                start = s.startTime.toEpochMilli(), end = s.endTime.toEpochMilli(),
                meters = m.meters, bpm = m.bpm,
                kcal = m.kcal ?: kcalFor(kind.met, kg, (s.endTime.epochSecond - s.startTime.epochSecond).toDouble()).roundToInt(),
            )
        }
    }

    private class Measured(val meters: Double?, val kcal: Int?, val bpm: Int?)

    private fun Set<String>.canRead(type: KClass<out Record>) = HealthPermission.getReadPermission(type) in this

    private suspend fun measure(start: Instant, end: Instant, kg: Double, granted: Set<String>, from: DataOrigin): Measured {
        val metrics = buildSet<AggregateMetric<*>> {
            if (granted.canRead(DistanceRecord::class)) add(DistanceRecord.DISTANCE_TOTAL)
            if (granted.canRead(ActiveCaloriesBurnedRecord::class)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (granted.canRead(HeartRateRecord::class)) add(HeartRateRecord.BPM_AVG)
        }
        val r = if (metrics.isEmpty()) null else client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(start, end), setOf(from)))
        // Health Connect totals skip apps missing from its priority list, so then add up the records themselves.
        val meters = r?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters
            ?: sum(DistanceRecord::class, start, end, granted, from, { it.startTime }, { it.endTime }) { it.distance.inMeters }
        val active = r?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
            ?: sum(ActiveCaloriesBurnedRecord::class, start, end, granted, from, { it.startTime }, { it.endTime }) { it.energy.inKilocalories }
        // Its total calories include a made-up resting amount when nothing was recorded, so never ask for that total.
        val total = if (active != null) null
        else sum(TotalCaloriesBurnedRecord::class, start, end, granted, from, { it.startTime }, { it.endTime }) { it.energy.inKilocalories }
        return Measured(
            meters?.takeIf { it >= 10 },
            Import.kcal(active, total, kg, (end.epochSecond - start.epochSecond).toDouble()),
            r?.get(HeartRateRecord.BPM_AVG)?.toInt()?.takeIf { it > 0 },
        )
    }

    private suspend fun <T : Record> all(type: KClass<T>, start: Instant, end: Instant, from: Set<DataOrigin>): List<T> {
        val out = mutableListOf<T>()
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(type, TimeRangeFilter.between(start, end), from, pageSize = 5000, pageToken = page))
            out += r.records
            page = r.pageToken
        } while (!page.isNullOrEmpty())
        return out
    }

    /** Adds up one app's records, counting only the share of each that falls between [start] and [end]. */
    private suspend fun <T : Record> sum(
        type: KClass<T>, start: Instant, end: Instant, granted: Set<String>, from: DataOrigin,
        begins: (T) -> Instant, ends: (T) -> Instant, value: (T) -> Double,
    ): Double? {
        if (!granted.canRead(type)) return null
        return all(type, start, end, setOf(from)).ifEmpty { return null }.sumOf { r ->
            val length = Duration.between(begins(r), ends(r)).toMillis().coerceAtLeast(1)
            val inside = Duration.between(maxOf(begins(r), start), minOf(ends(r), end)).toMillis().coerceAtLeast(0)
            value(r) * inside / length
        }
    }

    /** Average heart rate from any device during a workout done in Pasingot. */
    suspend fun heartRate(start: Long, end: Long, granted: Set<String>): Int? =
        if (HealthPermission.getReadPermission(HeartRateRecord::class) !in granted) null
        else client.aggregate(
            AggregateRequest(setOf(HeartRateRecord.BPM_AVG), TimeRangeFilter.between(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end))),
        )[HeartRateRecord.BPM_AVG]?.toInt()?.takeIf { it > 0 }

    /** Steps by epoch day. Health Connect removes overlaps between devices itself. */
    suspend fun steps(from: LocalDate, today: LocalDate): Map<Long, Int> {
        val totals = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                setOf(StepsRecord.COUNT_TOTAL),
                TimeRangeFilter.between(from.atStartOfDay(), today.plusDays(1).atStartOfDay()), Period.ofDays(1),
            ),
        ).mapNotNull { g -> g.result[StepsRecord.COUNT_TOTAL]?.let { g.startTime.toLocalDate().toEpochDay() to it.toInt() } }.toMap()

        // Same gap as above: for recent days without a total, take the app that counted the most.
        val zone = ZoneId.systemDefault()
        val gaps = (0L..6L).map { today.minusDays(it) }.filter { (totals[it.toEpochDay()] ?: 0) == 0 }
        val filled = gaps.associate { d ->
            val records = all(StepsRecord::class, d.atStartOfDay(zone).toInstant(), d.plusDays(1).atStartOfDay(zone).toInstant(), emptySet())
            val byApp = records.filter { it.startTime.atZone(zone).toLocalDate() == d }.groupBy { it.metadata.dataOrigin.packageName }
            d.toEpochDay() to (byApp.values.maxOfOrNull { app -> app.sumOf { it.count } } ?: 0L).toInt()
        }
        return totals + filled.filterValues { it > 0 }
    }

    /** Shares workouts done in Pasingot. Sending one twice updates it instead of adding a copy. */
    suspend fun send(logs: List<WorkoutLog>, granted: Set<String>) {
        fun can(type: KClass<out Record>) = HealthPermission.getWritePermission(type) in granted
        val phone = Device(type = Device.TYPE_PHONE, manufacturer = Build.MANUFACTURER, model = Build.MODEL)
        val records = logs.flatMap { log ->
            val start = Instant.ofEpochMilli(log.startedAt!!)
            val end = Instant.ofEpochMilli(log.endedAt!!)
            val zone = ZoneId.systemDefault().rules
            fun meta(kind: String) = Metadata.activelyRecorded(device = phone, clientRecordId = "pasingot-$kind-${log.startedAt}")
            listOfNotNull<Record>(
                ExerciseSessionRecord(
                    startTime = start, startZoneOffset = zone.getOffset(start), endTime = end, endZoneOffset = zone.getOffset(end),
                    metadata = meta("workout"), exerciseType = Kinds.typeFor(log.title), title = log.title,
                ),
                log.meters?.takeIf { can(DistanceRecord::class) }?.let {
                    DistanceRecord(start, zone.getOffset(start), end, zone.getOffset(end), Length.meters(it), meta("distance"))
                },
                log.kcal.takeIf { it > 0 && can(TotalCaloriesBurnedRecord::class) }?.let {
                    TotalCaloriesBurnedRecord(start, zone.getOffset(start), end, zone.getOffset(end), Energy.kilocalories(it.toDouble()), meta("calories"))
                },
            )
        }
        for (part in records.chunked(500)) client.insertRecords(part)
    }

    private fun appName(packageName: String): String = runCatching {
        context.packageManager.run { getApplicationLabel(getApplicationInfo(packageName, 0)).toString() }
    }.getOrDefault("another app")

    fun installIntent() = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"))
        .setPackage("com.android.vending").putExtra("overlay", true).putExtra("callerId", context.packageName)

    fun settingsIntent() = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)

    companion object {
        private const val PROVIDER = "com.google.android.apps.healthdata"
        val readWorkouts = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val readSteps = HealthPermission.getReadPermission(StepsRecord::class)
        val writeWorkouts = HealthPermission.getWritePermission(ExerciseSessionRecord::class)
        val permissions = setOf(
            readWorkouts, readSteps, writeWorkouts,
            HealthPermission.getReadPermission(DistanceRecord::class),
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getWritePermission(DistanceRecord::class),
            HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        )
    }
}

/** Names and typical effort for the workout types Health Connect knows. */
private object Kinds {
    class Kind(val title: String?, val met: Double)

    fun of(type: Int): Kind = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> Kind("Walking", 3.8)
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> Kind("Hiking", 5.5)
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> Kind("Running", 8.5)
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> Kind("Treadmill run", 8.5)
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> Kind("Cycling", 6.8)
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> Kind("Indoor cycling", 6.5)
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> Kind("Swimming", 6.0)
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> Kind("Strength training", 4.5)
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> Kind("Bodyweight training", 4.5)
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> Kind("Interval training", 7.0)
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> Kind("Yoga", 2.5)
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> Kind("Pilates", 3.0)
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> Kind("Stretching", 2.3)
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> Kind("Elliptical", 5.0)
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> Kind("Rowing", 6.0)
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> Kind("Stair climbing", 6.5)
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> Kind("Dancing", 5.0)
        ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> Kind("Boxing", 6.0)
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> Kind("Basketball", 6.5)
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> Kind("Badminton", 5.5)
        ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL -> Kind("Volleyball", 4.0)
        ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> Kind("Tennis", 7.0)
        ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> Kind("Football", 7.0)
        else -> Kind(null, 4.0)
    }

    fun typeFor(title: String): Int = when (title) {
        "Walking" -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
        "Jogging", "Running" -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        "Cycling" -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
        "Stretch and relax", "Flexibility and mobility" -> ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING
        "Sweat session", "Cardio", "Cardio and core" -> ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
        else -> ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS
    }
}
