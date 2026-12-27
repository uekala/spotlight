package de.uekala.spotlight

import java.util.Locale

/**
 * Deutsch oder Englisch, nach der Systemsprache des Sticks: Deutsch, wenn der Stick deutsch spricht,
 * sonst Englisch. Gilt für alles, was man sieht (App, Einrichtungsseite, Hinweise). Befehle, Werte und
 * Antworten der Steuerung (/status, Fehlergründe) bleiben, wie sie sind – darauf bauen Automationen.
 *
 * Steht bewusst nicht in Android-Ressourcen: Fast alle Texte entstehen in reinem Kotlin (Einrichtungsseite,
 * Logik), das ohne Android getestet wird. Ohne [waehlen] bleibt alles deutsch, so auch in den Tests.
 */
object Sprache {
    @Volatile
    var englisch = false

    fun waehlen(locale: Locale = Locale.getDefault()) {
        englisch = !locale.language.equals("de", ignoreCase = true)
    }

    /** Für &lt;html lang&gt;. */
    val code: String get() = if (englisch) "en" else "de"

    /** Anzeigename einer Ecke ([Logik.ECKEN] bleiben als Werte deutsch). */
    fun ecke(wert: String): String = if (!englisch) wert else when (wert) {
        "oben rechts" -> "top right"
        "unten rechts" -> "bottom right"
        "unten links" -> "bottom left"
        "oben links" -> "top left"
        else -> wert
    }

    /** Anzeigename einer Größenstufe ([Logik.GROESSEN]). */
    fun groesse(wert: String): String = if (!englisch) wert else when (wert) {
        "klein" -> "small"
        "mittel" -> "medium"
        "groß" -> "large"
        "sehr groß" -> "extra large"
        else -> wert
    }

    /** Anzeigetext eines Zustands von [Ambilight] (die Werte selbst bleiben deutsch). */
    fun ambi(zustand: String): String = if (!englisch) zustand else when (zustand) {
        "läuft" -> "running"
        "angehalten" -> "on hold"
        "aus" -> "off"
        "Bild schwarz – Licht bleibt" -> "picture black – lights stay"
        "Bild schwarz – Licht wie vorher" -> "picture black – lights as before"
        "von Android beendet" -> "stopped by Android"
        else -> zustand
    }
}

/** Text in der Sprache des Sticks: [de] oder [en]. */
fun tr(de: String, en: String): String = if (Sprache.englisch) en else de
