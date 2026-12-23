package de.uekala.spotlight.handy

import java.util.Locale

/**
 * Deutsch oder Englisch, nach der Sprache des Handys (oder der in Android gewählten App-Sprache):
 * Deutsch, wenn das Handy deutsch spricht, sonst Englisch. Befehle und Werte an den Stick bleiben gleich.
 * Ohne [waehlen] bleibt alles deutsch, so auch in den Tests.
 */
object Sprache {
    @Volatile
    var englisch = false

    fun waehlen(locale: Locale = Locale.getDefault()) {
        englisch = !locale.language.equals("de", ignoreCase = true)
    }

    /** Anzeigename einer Ecke ([HandyLogik.ECKEN] bleiben als Werte deutsch). */
    fun ecke(wert: String): String = if (!englisch) wert else when (wert) {
        "oben rechts" -> "top right"
        "unten rechts" -> "bottom right"
        "unten links" -> "bottom left"
        "oben links" -> "top left"
        else -> wert
    }

    /** Anzeigename einer Größenstufe ([HandyLogik.GROESSEN]). */
    fun groesse(wert: String): String = if (!englisch) wert else when (wert) {
        "klein" -> "small"
        "mittel" -> "medium"
        "groß" -> "large"
        "sehr groß" -> "extra large"
        else -> wert
    }

    /** Anzeigename eines Ambilight-Stils ([HandyLogik.STILE]). */
    fun stil(wert: String): String = if (!englisch) wert else when (wert) {
        "ruhig" -> "calm"
        "dynamisch" -> "dynamic"
        else -> wert
    }
}

/** Text in der Sprache des Handys: [de] oder [en]. */
fun tr(de: String, en: String): String = if (Sprache.englisch) en else de
