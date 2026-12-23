package com.pasingot.app.domain

import com.pasingot.app.model.AppData
import com.pasingot.app.model.Goal
import com.pasingot.app.model.Profile
import com.pasingot.app.model.Schedule
import com.pasingot.app.model.Sex
import com.pasingot.app.model.WorkoutLog
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

const val LB_PER_KG = 2.2046226218
private const val HEALTHY_BMI = 18.5

fun List<Schedule>.daysOn(day: Long): Set<Int> =
    filter { it.from <= day }.maxByOrNull { it.from }?.days.orEmpty()

fun List<Schedule>.isTrainingDay(day: Long): Boolean =
    LocalDate.ofEpochDay(day).dayOfWeek.value in daysOn(day)

/** Replaces the training days from [today] on; earlier days keep the schedule they had. */
fun List<Schedule>.changedTo(days: Set<Int>, today: Long): List<Schedule> =
    filter { it.from < today } + Schedule(today, days)

/** Whole minutes to show. Any finished workout counts as at least one. */
fun List<WorkoutLog>.minutes(): Int = if (isEmpty()) 0 else (sumOf { it.seconds } / 60.0).roundToInt().coerceAtLeast(1)

object Stats {
    /**
     * Workout days in a row without missing a training day. Rest days never break it, and today
     * only counts once it's done.
     */
    fun streak(data: AppData, today: Long): Int {
        val done = data.workouts.filter { it.counts }.mapTo(HashSet()) { it.day }
        val first = done.minOrNull() ?: return 0
        var count = 0
        var day = today
        while (day >= first) {
            if (day in done) count++
            else if (day != today && data.schedules.isTrainingDay(day)) break
            day--
        }
        return count
    }

    fun age(p: Profile, today: LocalDate) = today.year - p.birthYear

    private fun bmi(kg: Double, cm: Double) = kg / (cm / 100 * cm / 100)
    fun lowestHealthyKg(p: Profile): Double = HEALTHY_BMI * p.heightCm / 100 * p.heightCm / 100

    /**
     * A daily calorie guide (Mifflin-St Jeor with an activity factor). Null for anyone under 18,
     * and it never suggests eating less to someone already at a low weight.
     */
    fun calorieGuide(p: Profile, trainingDays: Int, today: LocalDate): Int? {
        val age = age(p, today)
        if (age < 18) return null
        val offset = when (p.sex) { Sex.MALE -> 5; Sex.FEMALE -> -161; Sex.UNSPECIFIED -> -78 }
        val resting = 10 * p.weightKg + 6.25 * p.heightCm - 5 * age + offset
        val daily = resting * (1.25 + 0.04 * trainingDays)
        val adjusted = when {
            p.goal == Goal.LOSE_WEIGHT && bmi(p.weightKg, p.heightCm) > HEALTHY_BMI + 1.5 -> daily * 0.85
            p.goal == Goal.BUILD_MUSCLE -> daily * 1.08
            else -> daily
        }
        val floor = if (p.sex == Sex.MALE) 1500.0 else 1200.0
        return (max(adjusted, floor) / 50).roundToInt() * 50
    }
}

fun Double.toShownWeight(metric: Boolean): String {
    val v = if (metric) this else this * LB_PER_KG
    return "%.1f %s".format(v, if (metric) "kg" else "lb")
}
