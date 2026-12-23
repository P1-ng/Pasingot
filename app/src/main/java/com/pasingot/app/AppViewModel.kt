package com.pasingot.app

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pasingot.app.data.Store
import com.pasingot.app.domain.Focus
import com.pasingot.app.domain.Import
import com.pasingot.app.domain.M_PER_MILE
import com.pasingot.app.domain.Part
import com.pasingot.app.domain.PlanBuilder
import com.pasingot.app.domain.RouteTracker
import com.pasingot.app.domain.Workout
import com.pasingot.app.domain.changedTo
import com.pasingot.app.health.HealthLink
import com.pasingot.app.health.PhoneSteps
import com.pasingot.app.model.AppData
import com.pasingot.app.model.CustomFood
import com.pasingot.app.model.FoodEntry
import com.pasingot.app.model.Outdoor
import com.pasingot.app.model.Profile
import com.pasingot.app.model.Reminder
import com.pasingot.app.model.WeighIn
import com.pasingot.app.model.WorkoutLog
import com.pasingot.app.player.Cue
import com.pasingot.app.player.GpsTracker
import com.pasingot.app.player.OutdoorService
import com.pasingot.app.player.PlayerEngine
import com.pasingot.app.player.PlayerState
import com.pasingot.app.player.Stage
import com.pasingot.app.player.VoiceCoach
import com.pasingot.app.reminder.Reminders
import com.pasingot.app.update.Release
import com.pasingot.app.update.UpdateState
import com.pasingot.app.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

sealed interface Screen {
    /** The bottom tabs live here. */
    data object Tabs : Screen
    /** Today's plan, unless a [focus] or [outdoor] activity was picked for an extra workout. */
    data class Preview(val focus: Focus?, val minutes: Int, val date: Long, val outdoor: Outdoor? = null) : Screen
    data class ExerciseInfo(val id: String) : Screen
    data class AddFood(val day: Long) : Screen
    data object Player : Screen
}

enum class Tab { TODAY, TRAIN, FOOD, PROGRESS, ME }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store.get(app)
    val data = store.data

    // ---- Navigation ----
    var stack by mutableStateOf(listOf<Screen>(Screen.Tabs))
        private set
    var tab by mutableStateOf(Tab.TODAY)
    fun open(screen: Screen) { stack = stack + screen }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) }

    /** Kept in state so the app moves on when midnight passes while it's open. */
    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set
    fun refreshToday() { today = LocalDate.now() }

    // ---- Profile and plan ----
    private fun change(edit: (AppData) -> AppData) = store.update(edit)

    fun saveProfile(profile: Profile) = change { d ->
        val weighed = d.profile == null || d.profile.weightKg != profile.weightKg
        d.copy(profile = profile, weighIns = if (weighed) d.weighIns.with(today.toEpochDay(), profile.weightKg) else d.weighIns)
    }

    fun saveDays(days: Set<Int>) {
        change { it.copy(schedules = it.schedules.changedTo(days, today.toEpochDay())) }
        Reminders.schedule(getApplication(), data.value)
    }

    fun saveReminder(reminder: Reminder) {
        change { it.copy(reminder = reminder) }
        Reminders.schedule(getApplication(), data.value)
    }

    fun setVoice(on: Boolean) {
        change { it.copy(voice = on) }
        if (!on) voice?.hush()
    }

    fun swap(from: String, original: String, to: String) = change { d ->
        val day = today.toEpochDay()
        val current = if (d.swapDay == day) d.swaps else emptyMap()
        // Swapping a swap should replace it, keyed by the exercise the plan first picked.
        val key = current.entries.firstOrNull { it.value == from }?.key ?: original
        d.copy(swapDay = day, swaps = if (key == to) current - key else current + (key to to))
    }

    fun workout(d: AppData, screen: Screen.Preview): Workout {
        val profile = d.profile ?: Profile()
        val swaps = if (d.swapDay == today.toEpochDay()) d.swaps else emptyMap()
        return when {
            screen.outdoor != null -> PlanBuilder.outdoor(screen.outdoor, screen.minutes, profile, d.effort, false)
            screen.focus != null -> PlanBuilder.extra(screen.focus, screen.minutes, profile, d.effort, screen.date, swaps)
            else -> PlanBuilder.forDay(d, profile, LocalDate.ofEpochDay(screen.date))
        }
    }

    /** For today only: go out on a home day, or stay in when it rains. */
    fun chooseOutside(outside: Boolean) = change { it.copy(placeDay = today.toEpochDay(), goOutside = outside) }

    // ---- Body, food and water ----
    private fun List<WeighIn>.with(day: Long, kg: Double) = (filter { it.day != day } + WeighIn(day, kg)).sortedBy { it.day }

    fun weighIn(kg: Double) = change { d ->
        d.copy(weighIns = d.weighIns.with(today.toEpochDay(), kg), profile = d.profile?.copy(weightKg = kg))
    }

    fun addWater(day: Long, ml: Int) = change { d ->
        d.copy(water = d.water + (day to ((d.water[day] ?: 0) + ml).coerceIn(0, 10_000)))
    }

    fun addFood(day: Long, name: String, kcal: Int, portions: Double) = change { d ->
        val id = (d.food.maxOfOrNull { it.id } ?: 0) + 1
        d.copy(food = d.food + FoodEntry(id, day, name, (kcal * portions).roundToInt(), portions))
    }

    fun removeFood(id: Long) = change { d -> d.copy(food = d.food.filter { it.id != id }) }

    fun saveCustomFood(food: CustomFood) = change { d ->
        d.copy(customFoods = d.customFoods.filter { !it.name.equals(food.name, true) } + food)
    }

    // ---- Backup file ----
    fun export(to: Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openOutputStream(to, "wt")!!
                    .use { it.write(Store.encode(data.value).encodeToByteArray()) }
            }.isSuccess
        }
        done(ok)
    }

    fun import(from: Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        val restored = withContext(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(from)!!
                    .use { Store.decode(it.readBytes().decodeToString()) }
            }.getOrNull()?.takeIf { it.profile != null }
        }
        if (restored != null) {
            change { restored }
            Reminders.schedule(getApplication(), restored)
        }
        done(restored != null)
    }

    // ---- Steps, watches and rings ----
    val phoneSteps = PhoneSteps(app)
    val health = HealthLink(app)
    private val oneSync = Mutex()
    var syncing by mutableStateOf(false)
        private set

    fun setPhoneSteps(on: Boolean) {
        change { it.copy(phoneSteps = on) }
        if (on) sync() else viewModelScope.launch { quietly { phoneSteps.stop() } }
    }

    fun setLinked(on: Boolean) {
        change { it.copy(linked = on) }
        if (on) sync()
    }

    fun setStepGoal(goal: Int) = change { it.copy(stepGoal = goal) }
    fun setGps(on: Boolean) = change { it.copy(gps = on) }

    /** Runs [block], giving null on an error or no answer: these sources come and go outside our control. */
    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try { withTimeoutOrNull(30_000) { block() } } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("Pasingot", "Sync step failed", e); null }

    /**
     * Fetches steps and workouts recorded elsewhere, and shares our own. [done] gets the number of
     * new workouts, or null when something couldn't be read.
     */
    fun sync(done: (Int?) -> Unit = {}) = viewModelScope.launch {
        oneSync.withLock {
            syncing = true
            try { done(syncNow()) } finally { syncing = false }
        }
    }

    private suspend fun syncNow(): Int? {
        val start = data.value
        val profile = start.profile ?: return null
        val now = LocalDate.now()
        var complete = true
        if (start.phoneSteps && phoneSteps.allowed()) {
            // Subscribing again renews it, which also covers a Play services reset.
            val counted = quietly { phoneSteps.start(); phoneSteps.read(now) }
            if (counted == null) complete = false else change { it.copy(steps = Import.steps(it.steps, counted)) }
        }
        if (!start.linked) return if (complete) 0 else null
        val granted = quietly { health.granted() } ?: return null
        if (HealthLink.readWorkouts !in granted && HealthLink.readSteps !in granted) {
            // Access was taken away in the phone's settings.
            change { it.copy(linked = false) }
            return null
        }
        val zone = ZoneId.systemDefault()
        val from = now.minusDays(29)
        val since = from.atStartOfDay(zone).toInstant()
        var fresh = 0
        if (HealthLink.readSteps in granted) {
            val counted = quietly { health.steps(from, now) }
            if (counted == null) complete = false else change { it.copy(steps = Import.steps(it.steps, counted)) }
        }
        if (HealthLink.readWorkouts in granted) {
            val found = quietly { health.workouts(since, profile.weightKg, granted, data.value.workouts) }
            if (found == null) complete = false
            else change { d ->
                val before = d.workouts.mapNotNullTo(HashSet()) { it.externalId }
                val merged = Import.merge(d.workouts, found, since.toEpochMilli(), profile, zone)
                fresh = merged.count { it.externalId != null && it.externalId !in before }
                d.copy(workouts = merged)
            }
        }
        // A watch may hand over heart rate hours later, so keep looking for a few days.
        val recent = System.currentTimeMillis() - 3 * 86_400_000L
        for (log in data.value.workouts.filter { it.source == null && it.bpm == null && it.startedAt != null && it.endedAt != null && it.startedAt > recent }) {
            val bpm = quietly { health.heartRate(log.startedAt!!, log.endedAt!!, granted) } ?: continue
            change { d -> d.copy(workouts = d.workouts.map { if (it.source == null && it.startedAt == log.startedAt) it.copy(bpm = bpm) else it }) }
        }
        if (HealthLink.writeWorkouts in granted) {
            val ours = data.value.workouts.filter {
                it.source == null && !it.sent && it.startedAt != null && it.endedAt != null &&
                    it.startedAt >= since.toEpochMilli() && it.endedAt > it.startedAt
            }
            if (ours.isNotEmpty()) {
                if (quietly { health.send(ours, granted) } == null) complete = false
                else {
                    val ids = ours.mapTo(HashSet()) { it.startedAt }
                    change { d -> d.copy(workouts = d.workouts.map { if (it.source == null && it.startedAt in ids) it.copy(sent = true) else it }) }
                }
            }
        }
        if (complete) change { it.copy(lastSync = System.currentTimeMillis()) }
        return if (complete) fresh else null
    }

    // ---- App updates ----
    val updater = Updater(app)
    var update by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set
    /** Whether the update window is open. "Later" closes it until the app is opened again. */
    var showUpdate by mutableStateOf(false)
    private var checkedAt = 0L

    init {
        viewModelScope.launch {
            Updater.installProblem.collect { why ->
                val now = update
                if (why != null && now is UpdateState.Installing) update = UpdateState.Failed(now.release, why)
                Updater.installProblem.value = null
            }
        }
    }

    /** Runs whenever the app is opened. Coming back within ten minutes doesn't count as opening it again. */
    fun checkOnOpen() {
        val now = SystemClock.elapsedRealtime()
        if (checkedAt != 0L && now - checkedAt < 10 * 60_000) return
        checkedAt = now
        checkForUpdate()
    }

    /** [done] gets true for a new version, false when up to date, or null when GitHub couldn't be reached. */
    fun checkForUpdate(done: (Boolean?) -> Unit = {}) = viewModelScope.launch {
        if (update is UpdateState.Downloading || update is UpdateState.Installing) return@launch
        try {
            val release = updater.check()
            update = if (release == null) UpdateState.Idle else UpdateState.Available(release)
            showUpdate = release != null
            done(release != null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i("Pasingot", "Update check failed: $e")
            done(null)
        }
    }

    fun installUpdate(release: Release) = viewModelScope.launch {
        update = UpdateState.Downloading(release, 0f)
        update = try {
            val file = updater.download(release) { part -> viewModelScope.launch { if (update is UpdateState.Downloading) update = UpdateState.Downloading(release, part) } }
            update = UpdateState.Installing(release)
            updater.install(file)
            update
        } catch (e: CancellationException) {
            throw e
        } catch (e: Updater.Rejected) {
            UpdateState.Failed(release, e.message.orEmpty())
        } catch (e: Exception) {
            Log.w("Pasingot", "Update failed", e)
            UpdateState.Failed(release, "Couldn't download the update. Check your connection and try again.")
        }
    }

    // ---- Workout player ----
    private var engine: PlayerEngine? = null
    private var ticker: Job? = null
    private var voice: VoiceCoach? = null
    var player by mutableStateOf<PlayerState?>(null)
        private set
    var playing: Workout? = null
        private set
    private var startedAt = 0L

    /** What GPS knows during an outdoor session, or null when it isn't measuring. */
    data class Gps(val on: Boolean = true, val found: Boolean = false, val meters: Double = 0.0, val speed: Double? = null)
    var gps by mutableStateOf<Gps?>(null)
        private set
    private var tracker: GpsTracker? = null
    private var route: RouteTracker? = null
    private var announced = 0

    private fun startGps(workout: Workout) {
        val path = RouteTracker(RouteTracker.topSpeed(workout.outdoor))
        val t = GpsTracker(
            getApplication(),
            onFix = { fix ->
                val s = engine?.state
                gps = gps?.copy(on = true, found = true)
                // Measure from the first move on, and not while paused.
                if (s != null && !s.paused && !(s.index == 0 && s.stage == Stage.READY)) {
                    path.add(fix)
                    refreshGps()
                }
            },
            onAvailable = { on -> gps = gps?.copy(on = on, found = on && gps?.found == true) },
        )
        gps = Gps()
        announced = 0
        if (t.start()) {
            tracker = t
            route = path
        } else gps = null
    }

    private fun refreshGps() {
        val path = route ?: return
        gps = gps?.copy(meters = path.meters, speed = path.speed(SystemClock.elapsedRealtime()))
        val metric = data.value.profile?.metric != false
        val whole = (path.meters / if (metric) 1000.0 else M_PER_MILE).toInt()
        if (whole > announced) {
            announced = whole
            val time = (engine?.state?.activeMs ?: 0) / 1000
            val unit = if (metric) { if (whole == 1) "kilometer" else "kilometers" } else if (whole == 1) "mile" else "miles"
            if (data.value.voice) voice?.note("$whole $unit. Time, ${time / 60} minutes ${time % 60}.")
        }
    }

    private fun stopGps() {
        tracker?.stop()
        tracker = null
    }
    /** Calories saved for the workout that just ended. */
    var result by mutableStateOf<WorkoutLog?>(null)
        private set

    fun start(workout: Workout) {
        if (workout.sets.isEmpty()) return
        ticker?.cancel()
        val e = PlayerEngine(workout)
        engine = e
        playing = workout
        result = null
        player = e.state
        if (voice == null) voice = VoiceCoach(getApplication())
        open(Screen.Player)
        startedAt = System.currentTimeMillis()
        stopGps()
        route = null
        gps = null
        if (workout.outside) {
            val measure = data.value.gps && GpsTracker.allowed(getApplication())
            OutdoorService.start(getApplication(), workout.title, measure)
            if (measure) startGps(workout)
        }
        handle(e.begin())
        ticker = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive && e.state.stage != Stage.FINISHED) {
                delay(50)
                val now = SystemClock.elapsedRealtime()
                handle(e.tick(now - last))
                // Lets the pace fade when standing still.
                if (route != null && now / 1000 != last / 1000) refreshGps()
                last = now
            }
        }
    }

    private fun handle(cues: List<Cue>) {
        val e = engine ?: return
        player = e.state
        for (cue in cues) {
            if (data.value.voice) voice?.speak(cue)
            if (cue is Cue.Finished) {
                log(e)
                stopGps()
                OutdoorService.stop(getApplication())
            }
        }
    }

    fun playerDone() = handle(engine?.finishSet().orEmpty())
    fun playerSkip() = handle(engine?.skip().orEmpty())
    fun playerBack() = handle(engine?.back().orEmpty())
    fun playerAddRest() { engine?.addRest(20); player = engine?.state }
    fun playerPause(paused: Boolean) {
        engine?.setPaused(paused)
        player = engine?.state
        if (paused) {
            voice?.hush()
            route?.breakLine()
        }
    }

    /** Outside, a minute on the move is worth keeping even before the first part is over. */
    val canSave: Boolean
        get() = engine?.let { it.state.setsDone > 0 || (it.workout.outside && it.state.activeMs >= 60_000) } == true

    private fun log(e: PlayerEngine) {
        if (!canSave || result != null) return
        val s = e.state
        val mainSets = e.workout.sets.count { it.part == Part.MAIN }
        val entry = WorkoutLog(
            day = LocalDate.now().toEpochDay(), title = e.workout.title, seconds = (s.activeMs / 1000).toInt(),
            moves = s.setsDone, kcal = (s.kcalPerKg * (data.value.profile?.weightKg ?: 65.0)).roundToInt(),
            planned = e.workout.planned && s.mainSetsDone * 2 >= mainSets,
            startedAt = startedAt, endedAt = System.currentTimeMillis(), meters = route?.meters?.takeIf { it >= 10 },
        )
        change { it.copy(workouts = it.workouts + entry) }
        result = entry
        if (data.value.linked) sync()
    }

    /** Leaves the player, keeping what was done so far when [save] is set. */
    fun quit(save: Boolean) {
        engine?.let { if (save) log(it) }
        closePlayer()
    }

    /** [change] is -1 when it felt hard, 0 when right, 1 when easy. */
    fun rate(change: Int) {
        change { it.copy(effort = (it.effort + change).coerceIn(-4, 8)) }
        closePlayer()
    }

    private fun closePlayer() {
        stopGps()
        route = null
        gps = null
        OutdoorService.stop(getApplication())
        ticker?.cancel()
        voice?.shutdown()
        voice = null
        engine = null
        player = null
        stack = listOf(Screen.Tabs)
        tab = Tab.TODAY
    }

    override fun onCleared() {
        // Android may close the app during a long outing; keep what was done.
        engine?.let { if (it.workout.outside) log(it) }
        stopGps()
        OutdoorService.stop(getApplication())
        voice?.shutdown()
    }
}
