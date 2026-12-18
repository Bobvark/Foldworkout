package com.foldworkout.app.domain.logic

object ExerciseClassifier {

    private val cardioKeywords = listOf(
        "elliptical", "cycling", "treadmill", "rowing", "stair stepper",
        "vertical climber", "jump rope", "running", "walking - treadmill"
    )

    fun isCardioName(name: String): Boolean {
        val lower = name.lowercase()
        return cardioKeywords.any { lower.contains(it) }
    }

    fun isTimeBasedExercise(name: String): Boolean {
        val lower = name.lowercase()
        return lower.contains("plank") ||
            lower.contains("wall sit") ||
            lower.contains("hold") ||
            lower.contains("v-sit") ||
            lower.contains("side bridge") ||
            lower.contains("dead hang") ||
            lower.contains("jump rope") ||
            lower.contains("australian crawl")
    }

    fun inferMuscleGroup(name: String): String {
        val lower = name.lowercase()
        return when {
            isCardioName(lower) -> "Cardio"
            lower.contains("bench") || lower.contains("fly") || lower.contains("push up") ||
                lower.contains("svend") || lower.contains("floor press") -> "Chest"
            lower.contains("row") || lower.contains("pulldown") || lower.contains("pull down") ||
                lower.contains("pull up") || lower.contains("chin up") || lower.contains("rack pull") ||
                lower.contains("superman") || lower.contains("prone y") || lower.contains("prone i") ||
                lower.contains("back extension") || lower.contains("hyperextension") -> "Back"
            lower.contains("squat") || lower.contains("lunge") || lower.contains("deadlift") ||
                lower.contains("calf") || lower.contains("leg extension") || lower.contains("leg curl") ||
                lower.contains("hip thrust") || lower.contains("glute") || lower.contains("hip bridge") ||
                lower.contains("step up") || lower.contains("clam") || lower.contains("kickback") ||
                lower.contains("wall sit") || lower.contains("frog pump") || lower.contains("good morning") ||
                lower.contains("fire hydrant") || lower.contains("lateral bound") || lower.contains("wall knee") ||
                lower.contains("side leg") -> "Legs"
            lower.contains("shoulder") || lower.contains("front raise") || lower.contains("lateral raise") ||
                lower.contains("rear delt") || lower.contains("arnold") || lower.contains("push press") ||
                lower.contains("front press") || lower.contains("overhead press") || lower.contains("landmine press") ||
                lower.contains("cuban") || lower.contains("around the worlds") || lower.contains("thruster") ||
                lower.contains("side laterals") -> "Shoulders"
            lower.contains("curl") || lower.contains("tricep") || lower.contains("skull") ||
                lower.contains("kickbacks") || lower.contains("tate press") || lower.contains("bench dip") ||
                lower.contains("punches") -> "Arms"
            lower.contains("plank") || lower.contains("crunch") || lower.contains("sit up") ||
                lower.contains("sit-up") || lower.contains("v-up") || lower.contains("v-sit") ||
                lower.contains("russian twist") || lower.contains("dead bug") || lower.contains("bird dog") ||
                lower.contains("flutter") || lower.contains("scissor") || lower.contains("leg raise") ||
                lower.contains("knee raise") || lower.contains("mountain climber") || lower.contains("rollout") ||
                lower.contains("roll out") || lower.contains("toe toucher") || lower.contains("heel touch") ||
                lower.contains("side bend") || lower.contains("windmill") || lower.contains("pike") ||
                lower.contains("pull-in") || lower.contains("pull in") || lower.contains("side bridge") ||
                lower.contains("rotation") || lower.contains("hip lift") -> "Core"
            else -> "Full Body"
        }
    }

    fun inferEquipment(name: String): String {
        val lower = name.lowercase()
        return when {
            lower.contains("barbell") || lower.contains("bench press") || lower.contains("back squat") ||
                lower.contains("sumo squat") || lower.contains("deadlift") && !lower.contains("dumbbell") && !lower.contains("landmine") ||
                lower.contains("rack pull") || lower.contains("pendlay") || lower.contains("good morning") && !lower.contains("dumbbell") -> "Barbell"
            lower.contains("ez-bar") || lower.contains("ez bar") -> "EZ-Bar"
            lower.contains("dumbbell") || lower.contains("hammer") || lower.contains("arnold") ||
                lower.contains("zottman") || lower.contains("concentration") || lower.contains("waiter") ||
                lower.contains("tate press") || lower.contains("spider curl") || lower.contains("renegade") ||
                lower.contains("thruster") -> "Dumbbell"
            lower.contains("landmine") -> "Landmine"
            lower.contains("cable") || lower.contains("pulldown") || lower.contains("pull down") -> "Cable"
            lower.contains("machine") || lower.contains("leg extension") -> "Machine"
            lower.contains("stability ball") || lower.contains("exercise ball") || lower.contains("balance trainer") -> "Stability Ball"
            lower.contains("band") -> "Resistance Band"
            lower.contains("plate") -> "Plate"
            else -> "Bodyweight"
        }
    }
}
