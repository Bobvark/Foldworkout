package com.foldworkout.app.domain.logic

import com.foldworkout.app.domain.model.CardioInterval
import com.foldworkout.app.domain.model.CardioMachine
import com.foldworkout.app.domain.model.CardioPhase
import com.foldworkout.app.domain.model.CardioPlan
import kotlin.random.Random

object CardioGenerator {

    fun generateRandomPlan(random: Random = Random.Default): CardioPlan {
        val machines = CardioMachine.entries
        val machine = machines[random.nextInt(machines.size)]
        return generatePlanForMachine(machine)
    }

    fun generatePlanForMachine(machine: CardioMachine): CardioPlan {
        val intervals = when (machine) {
            CardioMachine.TREADMILL -> buildTreadmillKneeFriendlyIntervals()
            CardioMachine.PRECOR_ELLIPTICAL -> buildEllipticalIntervals()
            CardioMachine.STATIONARY_BIKE -> buildBikeIntervals()
            CardioMachine.MAXICLIMBER_XL -> buildMaxiClimberIntervals()
            CardioMachine.ROWING_MACHINE -> buildRowingIntervals()
            CardioMachine.BOWFLEX_MAX_TRAINER -> buildBowflexIntervals()
        }
        val total = intervals.sumOf { it.durationSeconds }
        val note = if (machine == CardioMachine.TREADMILL) {
            "Knee-Friendly Rule: Sprints capped at 30s bursts paired with incline power-walking."
        } else {
            "Low-impact structured interval finisher."
        }
        return CardioPlan(
            machineName = machine.displayName,
            totalDurationSeconds = total,
            kneeFriendlyNote = note,
            intervals = intervals
        )
    }

    private fun buildTreadmillKneeFriendlyIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Walk", CardioPhase.WARM_UP, 180, speedCue = "3.0 mph", inclineCue = "2%")
        )
        repeat(6) { round ->
            list.add(
                CardioInterval(
                    label = "Power Incline Walk ${round + 1}",
                    phase = CardioPhase.WALK,
                    durationSeconds = 90,
                    speedCue = "3.5 mph",
                    inclineCue = "10%"
                )
            )
            list.add(
                CardioInterval(
                    label = "Short Burst Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 30,
                    speedCue = "6.5 mph",
                    inclineCue = "2%"
                )
            )
            list.add(
                CardioInterval(
                    label = "Recovery Walk ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 60,
                    speedCue = "2.8 mph",
                    inclineCue = "4%"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Walk", CardioPhase.COOL_DOWN, 180, speedCue = "2.5 mph", inclineCue = "0%"))
        return list
    }

    private fun buildEllipticalIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Stride", CardioPhase.WARM_UP, 180, speedCue = "55 RPM", inclineCue = "4", resistanceCue = "4")
        )
        repeat(5) { round ->
            list.add(
                CardioInterval(
                    label = "Incline Climb ${round + 1}",
                    phase = CardioPhase.CLIMB,
                    durationSeconds = 90,
                    speedCue = "65 RPM",
                    inclineCue = "12",
                    resistanceCue = "10"
                )
            )
            list.add(
                CardioInterval(
                    label = "Fast Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 45,
                    speedCue = "80+ RPM",
                    inclineCue = "6",
                    resistanceCue = "7"
                )
            )
            list.add(
                CardioInterval(
                    label = "Active Recovery ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 75,
                    speedCue = "55 RPM",
                    inclineCue = "4",
                    resistanceCue = "4"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Glide", CardioPhase.COOL_DOWN, 180, speedCue = "45 RPM", inclineCue = "2", resistanceCue = "3"))
        return list
    }

    private fun buildBikeIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Spin", CardioPhase.WARM_UP, 180, speedCue = "75 RPM", resistanceCue = "3")
        )
        repeat(6) { round ->
            list.add(
                CardioInterval(
                    label = "Heavy Climb ${round + 1}",
                    phase = CardioPhase.CLIMB,
                    durationSeconds = 60,
                    speedCue = "65 RPM",
                    resistanceCue = "11"
                )
            )
            list.add(
                CardioInterval(
                    label = "Flat Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 30,
                    speedCue = "100+ RPM",
                    resistanceCue = "6"
                )
            )
            list.add(
                CardioInterval(
                    label = "Easy Spin ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 60,
                    speedCue = "70 RPM",
                    resistanceCue = "3"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Spin", CardioPhase.COOL_DOWN, 180, speedCue = "60 RPM", resistanceCue = "2"))
        return list
    }

    private fun buildMaxiClimberIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Climb", CardioPhase.WARM_UP, 120, speedCue = "Steady pace", resistanceCue = "Level 1")
        )
        repeat(6) { round ->
            list.add(
                CardioInterval(
                    label = "Power Climb ${round + 1}",
                    phase = CardioPhase.CLIMB,
                    durationSeconds = 45,
                    speedCue = "Full stroke",
                    resistanceCue = "Level 3"
                )
            )
            list.add(
                CardioInterval(
                    label = "Sprint Climb ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 30,
                    speedCue = "Fast short strokes",
                    resistanceCue = "Level 2"
                )
            )
            list.add(
                CardioInterval(
                    label = "Rest / Shakeout ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 45,
                    speedCue = "Slow or step off",
                    resistanceCue = "Level 1"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Climb", CardioPhase.COOL_DOWN, 120, speedCue = "Easy pace", resistanceCue = "Level 1"))
        return list
    }

    private fun buildRowingIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Row", CardioPhase.WARM_UP, 180, speedCue = "20 SPM", resistanceCue = "Damper 4")
        )
        repeat(5) { round ->
            list.add(
                CardioInterval(
                    label = "Tempo Row ${round + 1}",
                    phase = CardioPhase.JOG,
                    durationSeconds = 90,
                    speedCue = "24–26 SPM",
                    resistanceCue = "Damper 5"
                )
            )
            list.add(
                CardioInterval(
                    label = "Power Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 30,
                    speedCue = "30+ SPM",
                    resistanceCue = "Damper 6"
                )
            )
            list.add(
                CardioInterval(
                    label = "Paddle Recovery ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 60,
                    speedCue = "18 SPM",
                    resistanceCue = "Damper 4"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Row", CardioPhase.COOL_DOWN, 150, speedCue = "18 SPM", resistanceCue = "Damper 3"))
        return list
    }

    private fun buildBowflexIntervals(): List<CardioInterval> {
        val list = mutableListOf(
            CardioInterval("Warm-Up Step", CardioPhase.WARM_UP, 180, speedCue = "Low burn rate", resistanceCue = "Level 3")
        )
        repeat(7) { round ->
            list.add(
                CardioInterval(
                    label = "Max Burn Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 25,
                    speedCue = "Max effort",
                    resistanceCue = "Level 8"
                )
            )
            list.add(
                CardioInterval(
                    label = "Recovery Step ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 55,
                    speedCue = "Steady pace",
                    resistanceCue = "Level 3"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Step", CardioPhase.COOL_DOWN, 150, speedCue = "Easy pace", resistanceCue = "Level 2"))
        return list
    }

    /**
     * Ensures any AI-generated cardio plan respects the Knee-Friendly Rule for Treadmill.
     */
    fun enforceKneeFriendlyRule(plan: CardioPlan): CardioPlan {
        if (!plan.machineName.contains("Treadmill", ignoreCase = true)) return plan
        val sanitized = mutableListOf<CardioInterval>()
        for (interval in plan.intervals) {
            val isRun = interval.phase == CardioPhase.SPRINT || interval.phase == CardioPhase.JOG
            if (isRun && interval.durationSeconds > 45) {
                sanitized.add(
                    interval.copy(
                        durationSeconds = 40,
                        label = "${interval.label} (Knee-Safe Cap)"
                    )
                )
                sanitized.add(
                    CardioInterval(
                        label = "Incline Recovery Walk",
                        phase = CardioPhase.WALK,
                        durationSeconds = (interval.durationSeconds - 40).coerceAtLeast(45),
                        speedCue = "3.2 mph",
                        inclineCue = "8%"
                    )
                )
            } else {
                sanitized.add(interval)
            }
        }
        return plan.copy(
            intervals = sanitized,
            totalDurationSeconds = sanitized.sumOf { it.durationSeconds },
            kneeFriendlyNote = "Knee-Friendly Rule enforced: max 45s run bursts paired with incline walks."
        )
    }
}
