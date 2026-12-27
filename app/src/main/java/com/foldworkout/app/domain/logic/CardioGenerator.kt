package com.foldworkout.app.domain.logic

import com.foldworkout.app.domain.model.CardioInterval
import com.foldworkout.app.domain.model.CardioMachine
import com.foldworkout.app.domain.model.CardioPhase
import com.foldworkout.app.domain.model.CardioPlan
import kotlin.random.Random

object CardioGenerator {

    fun generateRandomPlan(
        targetDurationSeconds: Int = 600,
        random: Random = Random.Default
    ): CardioPlan {
        val machines = CardioMachine.entries
        val machine = machines[random.nextInt(machines.size)]
        return generatePlanForMachine(machine, targetDurationSeconds)
    }

    fun generatePlanForMachine(
        machine: CardioMachine,
        targetDurationSeconds: Int = 600
    ): CardioPlan {
        val target = targetDurationSeconds.coerceIn(300, 1800)
        val intervals = when (machine) {
            CardioMachine.TREADMILL -> buildTreadmillKneeFriendlyIntervals(target)
            CardioMachine.PRECOR_ELLIPTICAL -> buildEllipticalIntervals(target)
            CardioMachine.STATIONARY_BIKE -> buildBikeIntervals(target)
            CardioMachine.MAXICLIMBER_XL -> buildMaxiClimberIntervals(target)
            CardioMachine.ROWING_MACHINE -> buildRowingIntervals(target)
            CardioMachine.BOWFLEX_MAX_TRAINER -> buildBowflexIntervals(target)
            CardioMachine.JUMP_ROPE -> buildJumpRopeIntervals(target)
            CardioMachine.PUNCHING_BAG -> buildPunchingBagIntervals(target)
        }
        val total = intervals.sumOf { it.durationSeconds }
        val note = when (machine) {
            CardioMachine.TREADMILL -> "Knee-Friendly Rule: Sprints capped at 30s bursts paired with incline power-walking."
            CardioMachine.MAXICLIMBER_XL -> "Resistance fixed at Level 5/10. Mix Full Steps, Half Steps & Short Steps at faster or slower paces."
            CardioMachine.PUNCHING_BAG -> "Hands up, stay light on your feet. Breathe out on every punch."
            CardioMachine.JUMP_ROPE -> "Soft knees, small jumps on balls of feet."
            else -> "Low-impact structured interval finisher."
        }
        return CardioPlan(
            machineName = machine.displayName,
            totalDurationSeconds = total,
            kneeFriendlyNote = note,
            intervals = intervals
        )
    }

    private fun roundsFor(targetSeconds: Int, warmupCoolDownSec: Int, roundSec: Int, minRounds: Int = 2, maxRounds: Int = 8): Int {
        val workBudget = (targetSeconds - warmupCoolDownSec).coerceAtLeast(roundSec * minRounds)
        return (workBudget / roundSec).coerceIn(minRounds, maxRounds)
    }

    private fun buildTreadmillKneeFriendlyIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 120
        val cooldown = 120
        val rounds = roundsFor(targetSec, warmup + cooldown, 180)
        val list = mutableListOf(
            CardioInterval("Warm-Up Walk", CardioPhase.WARM_UP, warmup, speedCue = "3.0 mph", inclineCue = "2%")
        )
        repeat(rounds) { round ->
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
        list.add(CardioInterval("Cool-Down Walk", CardioPhase.COOL_DOWN, cooldown, speedCue = "2.5 mph", inclineCue = "0%"))
        return list
    }

    private fun buildEllipticalIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 120
        val cooldown = 120
        val rounds = roundsFor(targetSec, warmup + cooldown, 210)
        val list = mutableListOf(
            CardioInterval("Warm-Up Stride", CardioPhase.WARM_UP, warmup, speedCue = "55 RPM", inclineCue = "4", resistanceCue = "4")
        )
        repeat(rounds) { round ->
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
        list.add(CardioInterval("Cool-Down Glide", CardioPhase.COOL_DOWN, cooldown, speedCue = "45 RPM", inclineCue = "2", resistanceCue = "3"))
        return list
    }

    private fun buildBikeIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 120
        val cooldown = 120
        val rounds = roundsFor(targetSec, warmup + cooldown, 150)
        val list = mutableListOf(
            CardioInterval("Warm-Up Spin", CardioPhase.WARM_UP, warmup, speedCue = "75 RPM", resistanceCue = "3")
        )
        repeat(rounds) { round ->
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
        list.add(CardioInterval("Cool-Down Spin", CardioPhase.COOL_DOWN, cooldown, speedCue = "60 RPM", resistanceCue = "2"))
        return list
    }

    private fun buildMaxiClimberIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 90
        val cooldown = 90
        val rounds = roundsFor(targetSec, warmup + cooldown, 135)
        val list = mutableListOf(
            CardioInterval("Warm-Up Climb", CardioPhase.WARM_UP, warmup, speedCue = "Full Steps • Slower (40–45 SPM)", resistanceCue = "5/10")
        )
        repeat(rounds) { round ->
            list.add(
                CardioInterval(
                    label = "Full Steps ${round + 1}",
                    phase = CardioPhase.CLIMB,
                    durationSeconds = 45,
                    speedCue = if (round % 2 == 0) "Full Steps • Steady (50–55 SPM)" else "Full Steps • Faster (60+ SPM)",
                    resistanceCue = "5/10"
                )
            )
            list.add(
                CardioInterval(
                    label = "Half Steps ${round + 1}",
                    phase = CardioPhase.JOG,
                    durationSeconds = 35,
                    speedCue = if (round % 2 == 0) "Half Steps • Faster (65–75 SPM)" else "Half Steps • Slower (55 SPM)",
                    resistanceCue = "5/10"
                )
            )
            list.add(
                CardioInterval(
                    label = "Short Steps Sprint ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 25,
                    speedCue = "Short Steps • Fast (85+ SPM)",
                    resistanceCue = "5/10"
                )
            )
            list.add(
                CardioInterval(
                    label = "Slow Recovery ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 30,
                    speedCue = "Full Steps • Slower (35 SPM)",
                    resistanceCue = "5/10"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Climb", CardioPhase.COOL_DOWN, cooldown, speedCue = "Full Steps • Slower (35 SPM)", resistanceCue = "5/10"))
        return list
    }

    private fun buildRowingIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 120
        val cooldown = 120
        val rounds = roundsFor(targetSec, warmup + cooldown, 180)
        val list = mutableListOf(
            CardioInterval("Warm-Up Row", CardioPhase.WARM_UP, warmup, speedCue = "20 SPM", resistanceCue = "Damper 4")
        )
        repeat(rounds) { round ->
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
        list.add(CardioInterval("Cool-Down Row", CardioPhase.COOL_DOWN, cooldown, speedCue = "18 SPM", resistanceCue = "Damper 3"))
        return list
    }

    private fun buildBowflexIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 120
        val cooldown = 120
        val rounds = roundsFor(targetSec, warmup + cooldown, 80, minRounds = 3, maxRounds = 10)
        val list = mutableListOf(
            CardioInterval("Warm-Up Step", CardioPhase.WARM_UP, warmup, speedCue = "Low burn rate", resistanceCue = "Level 3")
        )
        repeat(rounds) { round ->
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
        list.add(CardioInterval("Cool-Down Step", CardioPhase.COOL_DOWN, cooldown, speedCue = "Easy pace", resistanceCue = "Level 2"))
        return list
    }

    private fun buildJumpRopeIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 90
        val cooldown = 60
        val rounds = roundsFor(targetSec, warmup + cooldown, 90, minRounds = 2, maxRounds = 10)
        val list = mutableListOf(
            CardioInterval("Warm-Up Bounce", CardioPhase.WARM_UP, warmup, speedCue = "Light two-foot bounce")
        )
        repeat(rounds) { round ->
            list.add(
                CardioInterval(
                    label = "Boxer Step ${round + 1}",
                    phase = CardioPhase.JOG,
                    durationSeconds = 40,
                    speedCue = "Alternating feet • steady rhythm"
                )
            )
            list.add(
                CardioInterval(
                    label = "Fast Skip ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 20,
                    speedCue = "Quick wrists • fast pace"
                )
            )
            list.add(
                CardioInterval(
                    label = "Rest / Shakeout ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 30,
                    speedCue = "Deep breaths • march in place"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Stretch", CardioPhase.COOL_DOWN, cooldown, speedCue = "Calf & shoulder stretch"))
        return list
    }

    private fun buildPunchingBagIntervals(targetSec: Int): List<CardioInterval> {
        val warmup = 90
        val cooldown = 60
        val rounds = roundsFor(targetSec, warmup + cooldown, 120, minRounds = 2, maxRounds = 8)
        val combos = listOf(
            "Jab - Cross - Hook",
            "Double Jab - Cross",
            "Jab - Cross - Uppercut - Hook",
            "Body Shots & Hooks"
        )
        val list = mutableListOf(
            CardioInterval("Warm-Up Shadowbox", CardioPhase.WARM_UP, warmup, speedCue = "Light footwork & loose jabs")
        )
        repeat(rounds) { round ->
            val combo = combos[round % combos.size]
            list.add(
                CardioInterval(
                    label = "Bag Round ${round + 1}: $combo",
                    phase = CardioPhase.CLIMB,
                    durationSeconds = 60,
                    speedCue = "$combo • steady power"
                )
            )
            list.add(
                CardioInterval(
                    label = "Speed Flurry ${round + 1}",
                    phase = CardioPhase.SPRINT,
                    durationSeconds = 20,
                    speedCue = "Non-stop fast 1-2s"
                )
            )
            list.add(
                CardioInterval(
                    label = "Active Rest ${round + 1}",
                    phase = CardioPhase.RECOVERY,
                    durationSeconds = 40,
                    speedCue = "Hands up • circle the bag"
                )
            )
        }
        list.add(CardioInterval("Cool-Down Shadowbox", CardioPhase.COOL_DOWN, cooldown, speedCue = "Slow breathing & arm shakeout"))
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
