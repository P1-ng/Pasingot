package com.pasingot.app.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.pasingot.app.domain.PlannedSet
import com.pasingot.app.domain.shownDuration
import java.util.Locale

/** Speaks workout cues with the phone's own text-to-speech, lowering any music while it talks. */
class VoiceCoach(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    @Volatile private var ready = false
    @Volatile private var spoken = 0
    private var waiting: String? = null
    private var tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                if (tts.setLanguage(Locale.US) >= TextToSpeech.LANG_AVAILABLE) {
                    tts.setAudioAttributes(attributes)
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) = release(id)
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) = release(id)
                    })
                    ready = true
                    waiting?.let { say(it) }
                }
                waiting = null
            }
        }
    }

    /** Gives the volume back to other apps, unless a newer line has already started. */
    private fun release(id: String?) {
        if (id == spoken.toString()) audio.abandonAudioFocusRequest(focus)
    }

    /** Read out after whatever is being said, so it never cuts off a cue. */
    fun note(text: String) = say(text, TextToSpeech.QUEUE_ADD)

    private fun say(text: String, queue: Int = TextToSpeech.QUEUE_FLUSH) {
        if (!ready) {
            waiting = text
            return
        }
        audio.requestAudioFocus(focus)
        tts.speak(text, queue, null, (++spoken).toString())
    }

    fun speak(cue: Cue) {
        say(
            when (cue) {
                is Cue.Ready -> when {
                    cue.first -> "Get ready. First, ${cue.set.spoken()}"
                    cue.seconds >= 15 -> "Rest for ${cue.seconds} seconds. Next, ${cue.set.spoken()}"
                    else -> "Next, ${cue.set.spoken()}"
                }
                is Cue.Go -> if (cue.announce) "Now, ${cue.set.spoken()}" else "Go!"
                is Cue.Count -> cue.number.toString()
                Cue.SwitchSides -> "Switch sides."
                Cue.Halfway -> "Halfway."
                Cue.Finished -> "Workout done. Great job!"
            },
        )
    }

    private fun PlannedSet.spoken(): String {
        val amount = when {
            seconds != null && exercise.perSide -> "${seconds / 2} seconds each side"
            seconds != null -> shownDuration(seconds).replace("sec", "seconds").replace("min", if (seconds < 120) "minute" else "minutes")
            exercise.perSide -> "$reps on each side"
            else -> "$reps reps"
        }
        return "${exercise.name}. $amount."
    }

    fun hush() {
        waiting = null
        if (ready) tts.stop()
        audio.abandonAudioFocusRequest(focus)
    }

    fun shutdown() {
        hush()
        tts.shutdown()
    }
}
