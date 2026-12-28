package com.foldworkout.app.domain.logic

import kotlin.random.Random

object RoastGenerator {
    private val roasts = listOf(
        "Go work out, fat ass!",
        "Get up and work out, fat ass! That barbell isn't lifting itself.",
        "Your barbell is gathering more dust than your excuses. Get up!",
        "Even the MaxiClimber is judging you from the corner. Move!",
        "Your Pixel Watch thinks you're a houseplant right now. Prove it wrong!",
        "Those adjustable dumbbells aren't going to lift themselves, champ.",
        "You built a whole home gym and you're losing to a blanket? Get up!",
        "Skip today and the Everlast bag wins by default. Get in there!",
        "Your couch does not need another dent. Hit the rack!",
        "Half a workout beats zero workout. Roll out of bed and lift something!",
        "The Precor Elliptical is lonely and your quads are getting soft. Let's go!",
        "Stop negotiating with your snooze button—it never won a championship.",
        "Coffee can wait 20 minutes. Your muscles are filing a missing-persons report.",
        "Gravity is winning right now. Stand up and fight back!",
        "You survived harder practices than this in your sleep. Get moving!",
        "Don't make your future self pay rent for today's laziness. Start Circuit A!"
    )

    fun randomRoast(random: Random = Random.Default): String {
        return roasts[random.nextInt(roasts.size)]
    }
}
