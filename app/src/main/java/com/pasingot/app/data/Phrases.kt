package com.pasingot.app.data

import com.pasingot.app.model.Phrase

/** Bisaya lines shown on screen, always with their English meaning. The voice coach stays in English. */
object Phrases {
    val start = Phrase("Pasingot ta!", "Let's sweat!")
    val almost = Phrase("Hapit na!", "Almost there!")
    val done = Phrase("Human na!", "All done!")

    val work = listOf(
        Phrase("Kaya nimo ni!", "You can do this!"),
        Phrase("Padayon!", "Keep going!"),
        Phrase("Sige pa!", "Go on, more!"),
        Phrase("Ayaw og undang!", "Don't stop!"),
        Phrase("Kusog kaayo ka!", "You're so strong!"),
    )
    val rest = listOf(
        Phrase("Pahulay sa.", "Rest for now."),
        Phrase("Ginhawa og lawom.", "Breathe deeply."),
        Phrase("Inom og tubig.", "Drink some water."),
        Phrase("Hinay-hinay lang.", "Take it easy."),
    )

    fun greeting(hour: Int) = when (hour) {
        in 4..10 -> Phrase("Maayong buntag", "Good morning")
        in 11..12 -> Phrase("Maayong udto", "Good noon")
        in 13..17 -> Phrase("Maayong hapon", "Good afternoon")
        else -> Phrase("Maayong gabii", "Good evening")
    }
}
