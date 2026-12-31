package com.pasingot.app.model

import com.pasingot.app.figure.Anim
import kotlinx.serialization.Serializable

@Serializable
enum class Goal(val title: String, val blurb: String) {
    LOSE_WEIGHT("Lose weight", "More moving, shorter rests"),
    BUILD_MUSCLE("Build muscle", "Strength sets with longer rests"),
    ENDURANCE("Build stamina", "Cardio and longer efforts"),
    STAY_ACTIVE("Stay active", "A balanced mix for every day"),
    MOBILITY("Move better", "Gentle strength and stretching"),
}

@Serializable
enum class Level(val title: String, val blurb: String) {
    BEGINNER("Just starting", "New to exercise, or coming back after a break"),
    INTERMEDIATE("Somewhat fit", "You exercise now and then"),
    ADVANCED("Very fit", "You train most weeks"),
}

@Serializable
enum class Setup(val title: String, val blurb: String) {
    BODYWEIGHT("No equipment", "Just you and some floor space"),
    HOUSEHOLD("Household things", "A chair, a backpack, water bottles, a towel"),
    EQUIPMENT("Home equipment", "Dumbbells, bands, a kettlebell or a pull-up bar"),
}

@Serializable
enum class Place(val title: String, val blurb: String) {
    HOME("At home", "Every workout indoors"),
    BOTH("A mix of both", "About every other workout is outside"),
    OUTSIDE("Outside", "Every workout outdoors"),
}

@Serializable
enum class Outdoor(val title: String, val blurb: String) {
    WALK("Walking", "Easy and brisk stretches"),
    JOG("Jogging", "Jog and walk by turns, building up"),
    RUN("Running", "Faster efforts with easy breaks"),
    CYCLE("Cycling", "Steady riding with short pushes"),
}

@Serializable
enum class Item(val title: String, val note: String, val setup: Setup) {
    CHAIR("Sturdy chair", "Against a wall, no wheels", Setup.HOUSEHOLD),
    STEP("Low step or stair", "Steady, about shin height", Setup.HOUSEHOLD),
    BACKPACK("Backpack", "Loaded with books or rice", Setup.HOUSEHOLD),
    BOTTLES("Two water bottles", "Filled, same size", Setup.HOUSEHOLD),
    TOWEL("Towel", "Also slides on a smooth floor", Setup.HOUSEHOLD),
    DUMBBELLS("Dumbbells", "One pair", Setup.EQUIPMENT),
    BAND("Resistance band", "With a safe place to anchor it", Setup.EQUIPMENT),
    KETTLEBELL("Kettlebell", "One is enough", Setup.EQUIPMENT),
    PULLUP_BAR("Pull-up bar", "Fixed firmly", Setup.EQUIPMENT),
}

@Serializable
enum class Care(val title: String) {
    KNEES("Knees"), WRISTS("Wrists"), SHOULDERS("Shoulders"), LOWER_BACK("Lower back")
}

@Serializable
enum class Sex(val title: String) { FEMALE("Female"), MALE("Male"), UNSPECIFIED("Rather not say") }

enum class Group(val title: String) {
    CARDIO("Cardio"), LEGS("Legs"), PUSH("Chest and arms"), PULL("Back and arms"),
    CORE("Core"), OUTSIDE("Outside"), WARMUP("Warm-up"),
    MOBILITY("Mobility"), STRETCH("Stretch")
}

class Exercise(
    val id: String,
    val name: String,
    val group: Group,
    val muscles: String,
    /** 1 easy, 2 medium, 3 hard. */
    val difficulty: Int,
    val met: Double,
    val anim: Anim,
    val steps: List<String>,
    val tip: String,
    val needs: Item? = null,
    /** Base seconds for timed moves, or null when the move is counted in reps. */
    val seconds: Int? = null,
    val reps: Int = 12,
    val secondsPerRep: Double = 2.5,
    /** Done once on each side, so the target applies to both. */
    val perSide: Boolean = false,
    val jumps: Boolean = false,
    val strains: Set<Care> = emptySet(),
)

@Serializable
data class Profile(
    val name: String = "",
    val goal: Goal = Goal.STAY_ACTIVE,
    val level: Level = Level.BEGINNER,
    val items: Set<Item> = emptySet(),
    val place: Place = Place.HOME,
    val outdoors: Set<Outdoor> = setOf(Outdoor.WALK),
    val minutes: Int = 20,
    val quiet: Boolean = false,
    val care: Set<Care> = emptySet(),
    val birthYear: Int = 1995,
    val sex: Sex = Sex.UNSPECIFIED,
    val heightCm: Double = 165.0,
    val weightKg: Double = 65.0,
    val targetKg: Double? = null,
    val metric: Boolean = true,
)

/** Training days that apply from [from] (epoch day) on. ISO numbers: 1 Monday to 7 Sunday. */
@Serializable
data class Schedule(val from: Long, val days: Set<Int>)

@Serializable
data class Reminder(val on: Boolean = false, val hour: Int = 18, val minute: Int = 0)

@Serializable
data class WorkoutLog(
    val day: Long,
    val title: String,
    val seconds: Int,
    val moves: Int,
    val kcal: Int,
    /** True when this did the job of the planned workout of the day. */
    val planned: Boolean,
    /** Clock times in epoch milliseconds. Missing on workouts saved by version 1.0. */
    val startedAt: Long? = null,
    val endedAt: Long? = null,
    val meters: Double? = null,
    /** Average heart rate, when a watch or ring measured it. */
    val bpm: Int? = null,
    /** The app this was imported from, or null when it was done in Pasingot. */
    val source: String? = null,
    val externalId: String? = null,
    val externalRevision: Long = 0,
    /** Already shared to Health Connect. */
    val sent: Boolean = false,
) {
    /** A minute's try, or a short walk a watch noticed by itself, shows in the history but doesn't tick off the day. */
    val counts: Boolean get() = planned || (source == null && seconds >= 5 * 60)
}

@Serializable
data class WeighIn(val day: Long, val kg: Double)

@Serializable
data class FoodEntry(val id: Long, val day: Long, val name: String, val kcal: Int, val portions: Double)

@Serializable
data class CustomFood(val name: String, val portion: String, val kcal: Int)

@Serializable
data class AppData(
    val version: Int = 1,
    val profile: Profile? = null,
    val schedules: List<Schedule> = emptyList(),
    val reminder: Reminder = Reminder(),
    val voice: Boolean = true,
    /** Goes up when workouts feel easy and down when they feel hard. */
    val effort: Int = 0,
    val workouts: List<WorkoutLog> = emptyList(),
    val weighIns: List<WeighIn> = emptyList(),
    val food: List<FoodEntry> = emptyList(),
    val customFoods: List<CustomFood> = emptyList(),
    /** Millilitres drunk, by epoch day. */
    val water: Map<Long, Int> = emptyMap(),
    val waterGoalMl: Int = 2000,
    /** Steps by epoch day, the highest count any source gave. */
    val steps: Map<Long, Int> = emptyMap(),
    val stepGoal: Int = 7000,
    val phoneSteps: Boolean = false,
    /** Connected to Health Connect, where watch and ring apps leave their data. */
    val linked: Boolean = false,
    val lastSync: Long = 0,
    /** Measure outdoor sessions with GPS. */
    val gps: Boolean = true,
    /** Swaps chosen for one day's plan: exercise id to its replacement. */
    val swapDay: Long = 0,
    val swaps: Map<String, String> = emptyMap(),
    /** The day someone chose to go outside, or stay in, instead of what was planned. */
    val placeDay: Long = 0,
    val goOutside: Boolean = false,
)

class Food(val name: String, val portion: String, val kcal: Int)
class Phrase(val bisaya: String, val english: String)
