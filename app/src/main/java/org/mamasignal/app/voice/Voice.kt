package org.mamasignal.app.voice

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import org.mamasignal.core.Language
import org.mamasignal.core.Phrase
import org.mamasignal.core.PhraseBook
import org.mamasignal.core.PhraseText
import java.util.Locale

/**
 * Speaks phrases to the mother in her language.
 *  1. A recorded file assets/voice/<code>/<PHRASE_KEY>.mp3, if present (recorded by native speakers).
 *  2. Otherwise the phone's text-to-speech in that language, if the phrase is translated and the phone has the voice.
 *  3. Otherwise English text-to-speech, and the screen shows that the phrase is not yet translated.
 */
class Voice(private val context: Context) {

    val book: PhraseBook = runCatching {
        context.assets.open("translations.csv").bufferedReader().use { PhraseBook.fromCsv(it.readText()) }
    }.getOrDefault(PhraseBook())

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pending: Pair<String, Locale>? = null
    private var player: MediaPlayer? = null

    fun text(p: Phrase, lang: Language): PhraseText = book.text(p, lang)

    fun hasRecording(p: Phrase, lang: Language): Boolean =
        runCatching { context.assets.openFd("voice/${lang.code}/${p.name}.mp3").close(); true }.getOrDefault(false)

    fun say(p: Phrase, lang: Language) {
        stop()
        if (hasRecording(p, lang)) {
            runCatching {
                val fd = context.assets.openFd("voice/${lang.code}/${p.name}.mp3")
                player = MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    fd.close()
                    setOnCompletionListener { it.release(); if (player === it) player = null }
                    prepare(); start()
                }
                return
            }
        }
        val t = book.text(p, lang)
        speak(t.text, Locale(t.language.code))
    }

    fun speakEnglish(text: String) = speak(text, Locale.ENGLISH)

    private fun speak(text: String, locale: Locale) {
        val engine = tts
        if (engine == null) {
            pending = text to locale
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                pending?.let { (txt, loc) -> if (ttsReady) doSpeak(txt, loc) }
                pending = null
            }
        } else if (ttsReady) doSpeak(text, locale)
    }

    private fun doSpeak(text: String, locale: Locale) {
        val engine = tts ?: return
        val ok = engine.setLanguage(locale)
        if (ok == TextToSpeech.LANG_MISSING_DATA || ok == TextToSpeech.LANG_NOT_SUPPORTED) engine.setLanguage(Locale.ENGLISH)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mamasignal")
    }

    fun stop() {
        player?.runCatching { stop(); release() }
        player = null
        tts?.stop()
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
    }
}
