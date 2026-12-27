package de.uekala.spotlight

import java.net.URLEncoder
import java.util.Locale

/** Ein Wert der Diagnose: Name für JSON, Beschriftung für die Seite, Wert. */
data class Messwert(val name: String, val text: String, val wert: Any?)

/** Was die Seite „Einrichtung“ anzeigt. */
data class Einstellungen(
    val quellenText: String,
    val quellen: List<Quelle>,
    val aktiv: Int,
    val sichtbar: Boolean,
    val ecke: String,
    val breite: Int,
    val hoehe: Int,
    val deckkraft: Int,
    val autostart: Boolean,
    val token: String,
    val version: String,
    val diagnose: List<Messwert> = emptyList(),
    val ambi: AmbiStand = AmbiStand(),
    val modus: String = if (sichtbar) Logik.BILD_IM_BILD else Logik.AUS,
    val favoriten: List<String> = emptyList(),
    val wiederholen: Boolean = false,
    /** Seitengröße der Seite im Fenster in Prozent. */
    val zoom: Int = 100,
    val startModus: String = Logik.AUS,
    val update: UpdateStand = UpdateStand(),
    val dezent: DezentStand = DezentStand(),
    /** Restminuten des Schlaf-Timers, 0 = keiner. */
    val schlafIn: Int = 0,
    /** Welche der [Funktionen] an sind. */
    val funktionen: Map<String, Boolean> = Funktionen.ALLE.associate { it.name to true },
)

/** Abschnitt „Dezent“: kleines, durchsichtiges, abgedunkeltes Fenster zum Nebenbei-Schauen. */
data class DezentStand(
    /** Gerade dezent zu sehen (von Hand oder weil eine Film-App vorne läuft). */
    val aktiv: Boolean = false,
    val groesse: Int = 20,
    val deckkraft: Int = 50,
    val abdunkeln: Int = 40,
    val auto: Boolean = true,
    val apps: String = Logik.STANDARD_DEZENT_APPS,
    /** App, die gerade vorne läuft; null = unbekannt. */
    val vorne: String? = null,
    /** Ob Spotlight sehen darf, welche App vorne läuft. */
    val erlaubt: Boolean = false,
    /** Ambilight von selbst an, solange eine dieser Apps vorne läuft (Kino). */
    val ambiAuto: Boolean = false,
    /** [ambiAuto] gilt für jede App, nicht nur für die Film-Apps. */
    val ambiAlle: Boolean = false,
    /** Fenster in dunklen Filmszenen dunkler (über das Ambilight-Bild). */
    val fensterAnpassen: Boolean = true,
    /** Dezentes Fenster bei Filmen mit schwarzen Balken in den unteren Balken setzen. */
    val balken: Boolean = true,
)

/** Abschnitt „Updates“. Das GitHub-Token steht nie darin. */
data class UpdateStand(
    val neu: String? = null,
    val zustand: String = "",
    val auto: Boolean = true,
    val tokenGesetzt: Boolean = false,
    val laeuft: Boolean = false,
    /** Neuerungen der gefundenen Version, eine pro Zeile. */
    val neuerungen: String = "",
)

/** Abschnitt „Ambilight“ der Einrichtungsseite. Das Token von Home Assistant steht nie darin. */
data class AmbiStand(
    val gewuenscht: Boolean = false,
    val zustand: String = "aus",
    val farbe: Lichtfarbe? = null,
    /** Grobes Abbild dessen, was Ambilight sieht (0xRRGGBB, Zeile für Zeile), und seine Breite. */
    val vorschau: IntArray? = null,
    val vorschauBreite: Int = 0,
    /** Bilder ausgewertet / davon schwarz / Sekunden seit dem letzten. */
    val bilder: String? = null,
    val fehler: String? = null,
    val haAdresse: String = "",
    val haTokenGesetzt: Boolean = false,
    val lichter: String = "",
    val links: String = "",
    val rechts: String = "",
    val langsam: String = "",
    val stil: String = "normal",
    val helligkeit: Int = 80,
    val nurFenster: Boolean = false,
    val quelle: String = AmbiLogik.QUELLE_AUTO,
)

/**
 * Die Seite, die der Steuer-Server im Browser zeigt: Spotlight vom Handy oder PC aus bedienen
 * und einrichten, statt Adressen mit der Fernbedienung zu tippen. Reines HTML ohne Skripte.
 */
object Einrichtung {

    const val PFAD = "einrichtung"

    /** Logo (Fenster mit Ambilight-Leuchtrand), für Favicon und Überschrift. */
    private const val LOGO = """<svg aria-hidden="true" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><defs><linearGradient id="lg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ff4fa3"/><stop offset=".5" stop-color="#ffb347"/><stop offset="1" stop-color="#36d1ff"/></linearGradient><linearGradient id="lh" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1b1640"/><stop offset="1" stop-color="#07060f"/></linearGradient></defs><rect width="64" height="64" rx="14" fill="url(#lh)"/><rect x="9" y="15" width="46" height="34" rx="6" fill="#0d0b1e" stroke="url(#lg)" stroke-width="4"/><rect x="29" y="30" width="22" height="15" rx="3" fill="url(#lg)"/></svg>"""
    private val FAVICON = "data:image/svg+xml," + LOGO.replace("#", "%23").replace("<", "%3C").replace(">", "%3E").replace("\"", "'")

    /** Wo es die Handy-App gibt. */
    const val HANDY_APP = "https://github.com/uekala/spotlight/releases/latest"

    fun adresse(token: String, meldung: String? = null, fehler: String? = null): String {
        val teile = mutableListOf<String>()
        if (token.isNotEmpty()) teile += "token=" + kodiert(token)
        if (meldung != null) teile += "m=" + kodiert(meldung)
        if (fehler != null) teile += "f=" + kodiert(fehler)
        return "/$PFAD" + if (teile.isEmpty()) "" else "?" + teile.joinToString("&")
    }

    private fun kodiert(text: String) = URLEncoder.encode(text, "UTF-8")

    /** [stick]: Adresse, unter der die Seite aufgerufen wurde (Host-Kopfzeile), für den Handy-App-Link. */
    fun seite(e: Einstellungen, meldung: String? = null, fehler: String? = null, stick: String? = null): String {
        val h = Logik::html
        val geheim = """<input type="hidden" name="token" value="${h(e.token)}">"""

        fun knopf(text: String, aktion: String, wert: String = "", klasse: String = "") =
            """<form method="post" action="/$PFAD">$geheim<input type="hidden" name="aktion" value="${h(aktion)}">""" +
                """<input type="hidden" name="wert" value="${h(wert)}"><button class="$klasse">${h(text)}</button></form>"""

        val anAus = { an: Boolean -> if (an) tr("an", "on") else tr("aus", "off") }
        val aktuell = e.quellen.getOrNull(e.aktiv.coerceIn(0, maxOf(0, e.quellen.size - 1)))
        val quellenKnoepfe = e.quellen.mapIndexed { i, q ->
            knopf(q.name, "source", (i + 1).toString(), if (e.sichtbar && q == aktuell) "an" else "")
        }.joinToString("")
        val ecken = Logik.ECKEN.joinToString("") {
            """<option value="${h(it)}"${if (it == e.ecke) " selected" else ""}>${h(Sprache.ecke(it))}</option>"""
        }
        val favoriten = e.favoriten.joinToString("") { knopf(it, "favorite", it) }
        val loeschen = e.favoriten.joinToString("") { knopf("✕ $it", "favorite_delete", it) }
        val imFenster = e.modus == Logik.BILD_IM_BILD
        val vollbild = tr("Vollbild", "Full screen")
        val groessen = knopf(tr("− kleiner", "− smaller"), "size", "kleiner") +
            Logik.GROESSEN.joinToString("") { (name, b, hh) -> knopf(Sprache.groesse(name), "size", "${b}x$hh", if (imFenster && b == e.breite && hh == e.hoehe) "an" else "") } +
            knopf(tr("+ größer", "+ larger"), "size", "größer") +
            knopf(vollbild, "mode", Logik.VOLLBILD, if (e.modus == Logik.VOLLBILD) "an" else "")
        val modi = knopf(tr("Bild im Bild", "Picture in picture"), "mode", Logik.BILD_IM_BILD, if (imFenster) "an" else "") +
            knopf(tr("Dezent", "Subtle"), "mode", Logik.DEZENT, if (e.modus == Logik.DEZENT) "an" else "") +
            knopf(vollbild, "mode", Logik.VOLLBILD, if (e.modus == Logik.VOLLBILD) "an" else "") +
            knopf(tr("Aus – Stick normal", "Off – normal TV"), "mode", Logik.AUS, if (e.modus == Logik.AUS) "an" else "")
        val startModi = Logik.START_MODI.joinToString("") {
            val text = when (it) {
                Logik.AUS -> tr("nichts (Stick wie gewohnt)", "nothing (TV as usual)")
                Logik.ZULETZT -> tr("wie beim Ausschalten", "as when switched off")
                Logik.VOLLBILD -> vollbild
                Logik.DEZENT -> tr("Bild im Bild, dezent", "Picture in picture, subtle")
                else -> tr("Bild im Bild", "Picture in picture")
            }
            """<option value="${h(it)}"${if (it == e.startModus) " selected" else ""}>${h(text)}</option>"""
        }
        val filmApp = h(e.dezent.vorne ?: tr("eine Film-App", "a movie app"))
        val modusText = when (e.modus) {
            Logik.VOLLBILD -> tr("im <b>Vollbild</b>", "in <b>full screen</b>")
            Logik.BILD_IM_BILD -> tr("als <b>Bild im Bild</b> zu sehen", "showing as <b>picture in picture</b>") +
                if (e.dezent.aktiv) tr(" (gerade <b>dezent</b>, weil $filmApp läuft)", " (<b>subtle</b> right now because $filmApp is running)") else ""
            Logik.DEZENT -> tr("<b>dezent</b> zu sehen (klein, durchsichtig, abgedunkelt)", "showing <b>subtle</b> (small, see-through, dimmed)")
            else -> tr("<b>aus</b>, der Stick läuft normal", "<b>off</b>, the TV runs as usual")
        }

        fun an(f: String) = e.funktionen[f] == true
        val ha = an(Funktionen.HOME_ASSISTANT)
        val funktionen = "\n<h2>${tr("Funktionen", "Features")}</h2>\n<p class=\"klein\">" +
            tr("Was du nicht brauchst, bleibt aus und taucht hier und in der Handy-App nicht auf.",
                "Whatever you don't need stays off and doesn't show up here or in the phone app.") + "</p>\n" +
            Funktionen.ALLE.joinToString("\n") { f ->
                val ist = an(f.name)
                "<div class=\"reihe\">" + knopf("${f.titel()}: ${anAus(ist)}", "feature", "${f.name}:${if (ist) "off" else "on"}", if (ist) "an" else "") +
                    "</div><p class=\"klein\">${h(f.beschreibung())}</p>"
            } + "\n"

        val gespeichert = tr("gespeichert – leer lassen, um es zu behalten", "saved – leave empty to keep it")
        val keinsGespeichert = tr("noch keins gespeichert", "none saved yet")
        val updateFelder = if (!an(Funktionen.UPDATES)) "" else """<input type="hidden" name="updates_felder" value="1">
<label class="haken"><input type="checkbox" name="update_auto"${if (e.update.auto) " checked" else ""}> ${tr("Updates von selbst installieren, wenn das Fenster nicht zu sehen ist", "Install updates automatically while the window is hidden")}</label>
<label for="github_token_neu">${tr("GitHub-Token für Updates (nur für ein privates Repo nötig; Lesen von Inhalten reicht)", "GitHub token for updates (only needed for a private repo; read access to contents is enough)")}</label>
<input id="github_token_neu" name="github_token_neu" type="password" autocomplete="off" placeholder="${if (e.update.tokenGesetzt) gespeichert else keinsGespeichert}">
${if (e.update.tokenGesetzt) "<label class=\"haken\"><input type=\"checkbox\" name=\"github_token_loeschen\"> ${tr("GitHub-Token löschen", "Delete GitHub token")}</label>" else ""}
"""

        val u = e.update
        val updateText = when {
            u.laeuft -> tr("Läuft gerade …", "Running …")
            u.neu != null -> tr("Version <b>${h(u.neu)}</b> ist da.", "Version <b>${h(u.neu)}</b> is available.")
            else -> tr("Installiert ist ${h(e.version)}.", "Installed: ${h(e.version)}.")
        }
        val updates = if (!an(Funktionen.UPDATES)) "" else "\n<h2>Updates</h2>\n<p>$updateText${if (u.zustand.isNotEmpty()) " <span class=\"klein\">${h(u.zustand)}</span>" else ""}</p>\n" +
            "<div class=\"reihe\">" + knopf(tr("Nach Update suchen", "Check for update"), "update", "check") +
            (if (u.neu != null) knopf(tr("Jetzt installieren", "Install now"), "update", "install", "an") else "") + "</div>\n" +
            (if (u.neuerungen.isNotEmpty()) "<p><b>${tr("Neu darin:", "What's new:")}</b><br>${u.neuerungen.lines().joinToString("<br>") { h(it) }}</p>\n" else "") +
            "<p class=\"klein\">" + tr(
                "Beim ersten Update fragt der Fernseher einmal nach, danach installiert Spotlight Updates selbst. " +
                    "Klappt das Installieren nicht, einmal am PC <code>adb shell appops set de.uekala.bildfenster REQUEST_INSTALL_PACKAGES allow</code> ausführen.",
                "The TV asks once on the first update; after that Spotlight installs updates by itself. " +
                    "If installing fails, run <code>adb shell appops set de.uekala.bildfenster REQUEST_INSTALL_PACKAGES allow</code> once on a PC.",
            ) + "</p>\n"

        val diagnose = if (e.diagnose.isEmpty()) "" else {
            val zeilen = e.diagnose.joinToString("") { m ->
                val wert = when (m.wert) { true -> tr("ja", "yes"); false -> tr("nein", "no"); null -> "–"; else -> m.wert.toString() }
                "<tr><th scope=\"row\">${h(m.text)}</th><td>${h(wert)}</td></tr>"
            }
            "\n<h2>${tr("Diagnose", "Diagnostics")}</h2>\n<table>$zeilen</table>\n<p class=\"klein\">" + tr(
                "Dieselben Werte zum Kopieren: <code>/diagnose</code>. " +
                    "Steigt „Dienst unerwartet neu gestartet“, hat Android die App beendet – meist wegen Speichermangel, manchmal auch, weil die Google-Dienste neu gestartet sind. Das Fenster kommt danach von selbst wieder. " +
                    "Meldet der Fernseher „Schalten Sie Ihr Gerät aus“, obwohl ein Video läuft: Das ist die Abschaltung ohne Tastendruck (0 = nie). Befehle übers Handy oder Home Assistant zählen dafür nicht als Tastendruck. Ausschalten per adb: <code>settings put secure attentive_timeout -1</code>.",
                "The same values to copy: <code>/diagnose</code>. " +
                    "If “service restarted unexpectedly” goes up, Android ended the app – usually for lack of memory, sometimes because Google services restarted. The window comes back by itself. " +
                    "If the TV says it will switch off while a video plays: that is the inactivity timeout (0 = never). Commands from the phone or Home Assistant don't count as key presses. Turn it off via adb: <code>settings put secure attentive_timeout -1</code>.",
            ) + "</p>"
        }

        val handyLink = if (stick == null) "" else "<p class=\"klein\"><a href=\"${h(Assistent.handyLink(stick, e.token))}\">" +
            tr("Handy-App mit diesem Stick verbinden", "Connect the phone app to this TV") + "</a> – " +
            tr("öffnet die Spotlight-Handy-App, Adresse${if (e.token.isNotEmpty()) " und Token" else ""} sind dann schon eingetragen. Noch keine Handy-App?",
                "opens the Spotlight phone app with the address${if (e.token.isNotEmpty()) " and token" else ""} filled in. No phone app yet?") +
            " <a href=\"$HANDY_APP\">spotlight-handy-….apk ${tr("bei GitHub", "on GitHub")}</a>.</p>"

        val ambiAn = an(Funktionen.AMBILIGHT)
        val schlafText = tr("Schaltet nach der Zeit ${if (ambiAn) "Ambilight und " else ""}Fenster aus", "Switches off ${if (ambiAn) "Ambilight and " else ""}the window after the time") +
            (if (ha) tr(" und meldet <code>spotlight_sleep</code> an Home Assistant (z. B. Beamer aus)", " and sends <code>spotlight_sleep</code> to Home Assistant (e.g. projector off)") else "") + "." +
            if (e.schlafIn > 0) " <b>${tr("Läuft noch ${e.schlafIn} Min.", "${e.schlafIn} min left.")}</b>" else ""

        return kopf("Spotlight") + """
<h1>$LOGO Spotlight <small>${h(e.version)}</small></h1>
${if (meldung != null) """<p class="ok" role="status">${h(meldung)}</p>""" else ""}
${if (fehler != null) """<p class="fehler" role="alert">${h(fehler)}</p>""" else ""}
<p>${tr("Das Fenster ist gerade", "The window is")} $modusText${if (aktuell != null) tr(", Quelle: ", ", source: ") + "<b>${h(aktuell.name)}</b>" else ""}.</p>
$handyLink

<h2>${tr("Bedienen", "Control")}</h2>
<div class="reihe">$modi${knopf(tr("Neu laden", "Reload"), "reload")}</div>
<p class="klein">${tr("Im Vollbild bedienst du die Seite mit der Fernbedienung (Pfeiltasten, OK). „Zurück“ geht eine Seite zurück und auf der ersten Seite wieder ins Bild im Bild.", "In full screen the remote controls the page (arrow keys, OK). “Back” goes back one page, and on the first page returns to picture in picture.")}</p>
<h3>${tr("Quelle", "Source")}</h3>
<div class="reihe">$quellenKnoepfe</div>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="url">
<label for="oeffnen">${tr("Im Fenster öffnen – Adresse oder YouTube-Link (spielt gleich ab)", "Open in the window – address or YouTube link (plays right away)")}</label>
<input id="oeffnen" name="wert" placeholder="https://youtu.be/…" autocapitalize="off" spellcheck="false">
<button>${tr("Öffnen", "Open")}</button>
</form>
<div class="reihe">${knopf(tr("⏮ Vorheriges", "⏮ Previous"), "video", "previous")}${knopf("⏸ Pause", "video", "pause")}${knopf(tr("▶ Weiter", "▶ Play"), "video", "play")}${knopf(tr("⏭ Nächstes", "⏭ Next"), "video", "next")}${knopf(tr("Wiederholen", "Repeat") + ": " + anAus(e.wiederholen), "repeat", if (e.wiederholen) "off" else "on", if (e.wiederholen) "an" else "")}</div>
<h3>${tr("Seitengröße", "Page size")} <small>${if (e.zoom == Logik.ANPASSEN) tr("an Fenster angepasst", "fit to window") else "${e.zoom} %"}</small></h3>
<div class="reihe">${knopf(tr("− kleiner", "− smaller"), "zoom", "kleiner")}${listOf(50, 67, 75, 100).joinToString("") { knopf("$it %", "zoom", it.toString(), if (it == e.zoom) "an" else "") }}${knopf(tr("+ größer", "+ larger"), "zoom", "größer")}${knopf(tr("An Fenster anpassen", "Fit to window"), "zoom", "anpassen", if (e.zoom == Logik.ANPASSEN) "an" else "")}</div>
<p class="klein">${tr("Ist eine Seite wie Jellyfin zu groß und passt das Menü nicht aufs Bild: kleiner stellen. „An Fenster anpassen“ zeigt die Seite in jeder Fenstergröße wie im Vollbild, nur verkleinert (gut für Dashboards). Spotlight merkt sich das für jede Seite (nach Rechnername).", "If a page like Jellyfin is too big and its menu doesn't fit: make it smaller. “Fit to window” shows the page at any window size as in full screen, just scaled down (good for dashboards). Spotlight remembers this per site (by host name).")}</p>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="click">
<label for="klick">${tr("Knopf im Fenster drücken, den die Fernbedienung nicht erreicht – seine Aufschrift", "Press a button in the window that the remote can't reach – its label")}</label>
<input id="klick" name="wert" maxlength="80" placeholder="${tr("Weiter", "Continue")}" spellcheck="false">
<button>${tr("Drücken", "Press")}</button>
</form>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="notify">
<label for="hinweis">${tr("Hinweis oben im Bild zeigen (10 Sekunden, auch wenn das Fenster aus ist)", "Show a note at the top of the screen (10 seconds, even when the window is off)")}</label>
<input id="hinweis" name="wert" maxlength="${Logik.MAX_HINWEIS}" placeholder="${tr("Essen ist fertig", "Dinner is ready")}">
<button>${tr("Zeigen", "Show")}</button>
</form>
<h3>${tr("Schlaf-Timer", "Sleep timer")}</h3>
<p class="klein">$schlafText</p>
<div class="reihe">${knopf("30 Min", "sleep", "30")}${knopf("60 Min", "sleep", "60")}${knopf("90 Min", "sleep", "90")}${knopf(tr("Aus", "Off"), "sleep", "aus")}</div>
<h3>${tr("Größe", "Size")}</h3>
<div class="reihe">$groessen</div>
<h3>${tr("Favoriten", "Favorites")}</h3>
${if (e.favoriten.isEmpty()) "<p class=\"klein\">${tr("Noch keine. Stell Größe, Ecke, Quelle und Modus ein und merk sie dir hier unter einem Namen.", "None yet. Set size, corner, source and mode, then save them here under a name.")}</p>" else "<div class=\"reihe\">$favoriten</div>"}
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="favorite_save">
<label for="favorit">${tr("Jetzigen Stand merken als", "Save the current setup as")}</label>
<input id="favorit" name="wert" maxlength="30" placeholder="${tr("Fußball", "Football")}">
<button>${tr("Merken", "Save")}</button>
</form>
${if (e.favoriten.isEmpty()) "" else "<details><summary>${tr("Favoriten löschen", "Delete favorites")}</summary><div class=\"reihe\">$loeschen</div></details>"}

<h2>${tr("Einrichten", "Settings")}</h2>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="speichern">
<label for="quellen">${tr("Quellen – eine pro Zeile: Name = Adresse", "Sources – one per line: Name = address")}</label>
<textarea id="quellen" name="quellen" rows="6" spellcheck="false" autocapitalize="off">${h(e.quellenText)}</textarea>
<div class="felder">
<div><label for="ecke">${tr("Ecke", "Corner")}</label><select id="ecke" name="ecke">$ecken</select></div>
<div><label for="breite">${tr("Breite in %", "Width in %")}</label><input id="breite" name="breite" type="number" min="10" max="90" value="${e.breite}"></div>
<div><label for="hoehe">${tr("Höhe in %", "Height in %")}</label><input id="hoehe" name="hoehe" type="number" min="10" max="90" value="${e.hoehe}"></div>
<div><label for="deckkraft">${tr("Deckkraft in %", "Opacity in %")}</label><input id="deckkraft" name="deckkraft" type="number" min="20" max="100" value="${e.deckkraft}"></div>
</div>
<h3>${tr("Dezent – zum Nebenbei-Schauen beim Film", "Subtle – for glancing at while watching a movie")}</h3>
<div class="felder">
<div><label for="dezent_groesse">${tr("Größe in %", "Size in %")}</label><input id="dezent_groesse" name="dezent_groesse" type="number" min="10" max="50" value="${e.dezent.groesse}"></div>
<div><label for="dezent_deckkraft">${tr("Deckkraft in %", "Opacity in %")}</label><input id="dezent_deckkraft" name="dezent_deckkraft" type="number" min="20" max="100" value="${e.dezent.deckkraft}"></div>
<div><label for="dezent_abdunkeln">${tr("Abdunkeln in %", "Dimming in %")}</label><input id="dezent_abdunkeln" name="dezent_abdunkeln" type="number" min="0" max="90" value="${e.dezent.abdunkeln}"></div>
</div>
<label class="haken"><input type="checkbox" name="dezent_auto"${if (e.dezent.auto) " checked" else ""}> ${tr("Von selbst dezent, solange eine dieser Apps läuft", "Subtle by itself while one of these apps is running")}</label>
${if (!ambiAn) "" else "<input type=\"hidden\" name=\"ambi_auto_feld\" value=\"1\"><label class=\"haken\"><input type=\"checkbox\" name=\"ambi_auto\"${if (e.dezent.ambiAuto) " checked" else ""}> ${tr("Kino: Ambilight von selbst an, solange eine dieser Apps läuft, danach Licht zurück", "Cinema: Ambilight on by itself while one of these apps is running, then lights back")}</label>\n<input type=\"hidden\" name=\"ambi_alle_feld\" value=\"1\"><label class=\"haken\"><input type=\"checkbox\" name=\"ambi_alle\"${if (e.dezent.ambiAlle) " checked" else ""}> ${tr("Das gilt für jede App, nicht nur für diese (außer Startbildschirm und Einstellungen)", "This applies to every app, not just these (except home screen and settings)")}</label>\n<label class=\"haken\"><input type=\"checkbox\" name=\"fenster_anpassen\"${if (e.dezent.fensterAnpassen) " checked" else ""}> ${tr("Fenster passt sich dem Film an: in dunklen Szenen dunkler (solange Ambilight läuft)", "Window adapts to the movie: darker in dark scenes (while Ambilight is running)")}</label>\n<input type=\"hidden\" name=\"dezent_balken_feld\" value=\"1\"><label class=\"haken\"><input type=\"checkbox\" name=\"dezent_balken\"${if (e.dezent.balken) " checked" else ""}> ${tr("Dezent bei Filmen mit schwarzen Balken: Fenster in den unteren Balken setzen (solange Ambilight läuft)", "Subtle with letterboxed movies: put the window into the bottom bar (while Ambilight is running)")}</label>\n"}<input id="dezent_apps" name="dezent_apps" value="${h(e.dezent.apps)}" aria-label="${tr("Apps für dezent (Paketnamen)", "Apps for subtle (package names)")}" placeholder="${Logik.STANDARD_DEZENT_APPS}" autocapitalize="off" spellcheck="false">
<p class="klein">${tr("Paketnamen mit Komma getrennt, z. B. <code>org.jellyfin.androidtv</code> (Jellyfin). Gerade vorne:", "Package names separated by commas, e.g. <code>org.jellyfin.androidtv</code> (Jellyfin). In front right now:")} <b>${h(e.dezent.vorne ?: tr("unbekannt", "unknown"))}</b>.${if (e.dezent.erlaubt) "" else tr(" Damit Spotlight das sehen darf, einmal am PC <code>adb shell appops set de.uekala.bildfenster GET_USAGE_STATS allow</code> ausführen.", " To let Spotlight see this, run <code>adb shell appops set de.uekala.bildfenster GET_USAGE_STATS allow</code> once on a PC.")} ${tr("Abdunkeln hilft bei hellen Seiten mehr als Deckkraft: Eine weiße Seite bleibt sonst auch halb durchsichtig ein heller Fleck. <code>/peek</code> zeigt das Fenster 10 Sekunden normal, eine neue Adresse oder Quelle ebenso.", "Dimming helps more than opacity with bright pages: a white page stays a bright spot even when half see-through. <code>/peek</code> shows the window normally for 10 seconds, as does a new address or source.")}</p>
<label class="haken"><input type="checkbox" name="autostart"${if (e.autostart) " checked" else ""}> ${tr("Nach dem Einschalten automatisch starten", "Start automatically after power-on")}</label>
<label for="start_modus">${tr("Beim Einschalten zeigen", "Show at power-on")}</label>
<select id="start_modus" name="start_modus">$startModi</select>
<p class="klein">${tr("„Vollbild“ legt Spotlight gleich über den Startbildschirm des Sticks, mit der zuletzt gewählten Quelle. Mit Zurück auf der Fernbedienung wird es zum kleinen Fenster, unter „Aus“ erscheint der Stick wie gewohnt.", "“Full screen” puts Spotlight right over the home screen, with the last chosen source. Back on the remote turns it into the small window; with “Off” the TV starts as usual.")}</p>
$updateFelder<label for="token_neu">${tr("Token (optional). Schützt Steuerung und diese Seite.", "Token (optional). Protects control and this page.")}</label>
<input id="token_neu" name="token_neu" value="${h(e.token)}" autocomplete="off" autocapitalize="off" spellcheck="false">
<button class="haupt">${tr("Speichern", "Save")}</button>
</form>
${when {
    ambiAn -> ambiAbschnitt(e.ambi, geheim, ::knopf)
    ha -> haAbschnitt(e.ambi, geheim)
    else -> ""
}}$funktionen
<p class="klein">${tr("Anmelden bei Home Assistant oder Jellyfin geht nur am Fernseher: in der App „Bei aktueller Quelle anmelden“. Den Port änderst du ebenfalls dort.", "Signing in to Home Assistant or Jellyfin only works on the TV: in the app, “Sign in to current source”. The port is changed there too.")}</p>$updates$diagnose
</body></html>"""
    }

    /** Was Ambilight zuletzt gesehen hat, als Raster aus farbigen Feldern (ohne Bild-Datei). */
    fun vorschauHtml(a: AmbiStand): String {
        val v = a.vorschau
        val b = a.vorschauBreite
        val zahlen = a.bilder?.let { tr(" Bilder ausgewertet / davon schwarz / letztes vor Sekunden: ", " Frames analysed / of them black / seconds since last: ") + Logik.html(it) } ?: ""
        if (v == null || b <= 0 || v.size % b != 0) return if (zahlen.isEmpty()) "" else "<p class=\"klein\">$zahlen</p>\n"
        val felder = StringBuilder()
        for (p in v) felder.append(String.format(Locale.ROOT, "<i style=\"background:#%06x\"></i>", p and 0xFFFFFF))
        return """<p class="klein">${tr("So sieht Ambilight das Bild gerade.", "This is how Ambilight sees the picture right now.")}$zahlen</p>
<div class="sieht" style="grid-template-columns:repeat($b,1fr)">$felder</div>
"""
    }

    /** Felder für Adresse und Zugangstoken von Home Assistant, gleich in beiden Abschnitten. */
    private fun haFelder(a: AmbiStand): String {
        val h = Logik::html
        val tokenHinweis = if (a.haTokenGesetzt) tr("gespeichert – leer lassen, um es zu behalten", "saved – leave empty to keep it") else tr("noch keins gespeichert", "none saved yet")
        return """<label for="ha_adresse">${tr("Adresse von Home Assistant", "Home Assistant address")}</label>
<input id="ha_adresse" name="ha_adresse" value="${h(a.haAdresse)}" placeholder="http://192.168.178.20:8123" autocapitalize="off" spellcheck="false">
<label for="ha_token_neu">${tr("Zugangstoken von Home Assistant (Profil → Sicherheit → Langlebige Zugangstoken)", "Home Assistant access token (Profile → Security → Long-lived access tokens)")}</label>
<input id="ha_token_neu" name="ha_token_neu" type="password" autocomplete="off" placeholder="$tokenHinweis">"""
    }

    private fun ambiAbschnitt(a: AmbiStand, geheim: String, knopf: (String, String, String, String) -> String): String {
        val h = Logik::html
        val farbe = a.farbe?.let { f ->
            val hex = String.format(Locale.ROOT, "#%02x%02x%02x", f.r, f.g, f.b)
            """ <span class="farbe" style="background:$hex" title="$hex"></span> ${f.helligkeit} %"""
        } ?: ""
        val fehler = if (a.fehler != null) """<p class="fehler">${h(a.fehler)}</p>""" else ""
        val sieht = vorschauHtml(a)
        val quellenNamen = mapOf(
            AmbiLogik.QUELLE_AUTO to tr("Automatisch: das größere Bild", "Automatic: the larger picture"),
            AmbiLogik.QUELLE_FENSTER to tr("Nur das Fenster", "Only the window"),
            AmbiLogik.QUELLE_HINTERGRUND to tr("Nur das Bild hinter dem Fenster", "Only the picture behind the window"),
        )
        val quellen = AmbiLogik.QUELLEN.joinToString("") { """<option value="$it"${if (it == a.quelle) " selected" else ""}>${quellenNamen[it]}</option>""" }
        val stile = AmbiLogik.STILE.joinToString("") { """<option${if (it.name == a.stil) " selected" else ""}>${it.name}</option>""" }
        return """
<h2>Ambilight</h2>
<p>${tr("Färbt das Licht passend zum Fernsehbild, über Home Assistant. Zurzeit:", "Colours your lights to match the TV picture, via Home Assistant. Currently:")} <b>${h(a.zustand)}</b>$farbe</p>
$fehler$sieht<div class="reihe">
${knopf(tr("Ambilight an", "Ambilight on"), "ambilight", "on", if (a.gewuenscht) "an" else "haupt")}${knopf(tr("Ambilight aus", "Ambilight off"), "ambilight", "off", "")}
</div>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="ambilight_speichern">
${haFelder(a)}
<div class="felder">
<div><label for="lichter">${tr("Licht fürs ganze Bild", "Light for the whole picture")}</label><input id="lichter" name="lichter" value="${h(a.lichter)}" placeholder="light.wohnzimmer" autocapitalize="off" spellcheck="false"></div>
<div><label for="helligkeit">${tr("Höchste Helligkeit in %", "Maximum brightness in %")}</label><input id="helligkeit" name="helligkeit" type="number" min="5" max="100" value="${a.helligkeit}"></div>
<div><label for="links">${tr("Lampen links (linke Bildhälfte)", "Lamps left (left half of the picture)")}</label><input id="links" name="links" value="${h(a.links)}" placeholder="light.wohnzimmer_1, light.wohnzimmer_2" autocapitalize="off" spellcheck="false"></div>
<div><label for="rechts">${tr("Lampen rechts (rechte Bildhälfte)", "Lamps right (right half of the picture)")}</label><input id="rechts" name="rechts" value="${h(a.rechts)}" placeholder="light.wohnzimmer_5, light.wohnzimmer_6" autocapitalize="off" spellcheck="false"></div>
<div><label for="langsam">${tr("Langsame Lampen (immer ruhig)", "Slow lamps (always calm)")}</label><input id="langsam" name="langsam" value="${h(a.langsam)}" placeholder="light.kueche_streifen" autocapitalize="off" spellcheck="false"></div>
<div><label for="stil">${tr("Stil", "Style")}</label><select id="stil" name="stil">$stile</select></div>
</div>
<p class="klein">${tr(
            "Stil: <b>ruhig</b> wechselt selten und blendet weich über (Filme), <b>normal</b> folgt zügig, <b>dynamisch</b> folgt jedem Schnitt (Musik, Sport). Lampen links und rechts sind freiwillig: Sie bekommen die Farbe ihrer Bildhälfte, das Licht fürs ganze Bild kann dann leer bleiben. <b>Langsame Lampen</b> folgen dem ganzen Bild immer im ruhigen Tempo, gleich welcher Stil gewählt ist: für Lampen, die bei schnellen Wechseln flackern (etwa Zigbee-Streifen). Eine Lampe hier zählt in den anderen Feldern nicht mit.",
            "Style: <b>ruhig</b> (calm) changes rarely and fades softly (movies), <b>normal</b> follows quickly, <b>dynamisch</b> (dynamic) follows every cut (music, sports). Lamps left and right are optional: they get the colour of their half of the picture, and the light for the whole picture can stay empty. <b>Slow lamps</b> always follow the whole picture at the calm pace, whatever style is chosen: for lamps that flicker with fast changes (such as Zigbee strips). A lamp listed here is ignored in the other fields.",
        )}</p>
<label for="quelle">${tr("Was Ambilight auswertet", "What Ambilight analyses")}</label><select id="quelle" name="quelle">$quellen</select>
<p class="klein">${tr(
            "<b>Automatisch</b> nimmt das Bild, das mehr Platz einnimmt: Ist das Fenster mindestens halb so groß wie das ganze Bild (oder im Vollbild), das Fenster, sonst das Bild dahinter. Ist dieses schwarz, etwa bei der YouTube-App des Fernsehers oder Waipu, die ihr Bild nicht herausgeben, nimmt es das andere.",
            "<b>Automatic</b> takes the picture that covers more space: the window if it is at least half the size of the screen (or in full screen), otherwise the picture behind it. If that one is black, as with the TV's YouTube app or Waipu, which don't hand out their picture, it takes the other.",
        )}</p>
<button class="haupt">${tr("Ambilight speichern", "Save Ambilight")}</button>
</form>
<p class="klein">${tr(
            "Beim Einschalten merkt sich Home Assistant, wie das Licht gerade ist, und stellt es beim Ausschalten wieder her. Kopiergeschützte Videos (etwa Waipu oder Netflix) und die YouTube-App des Fernsehers gibt Android nicht heraus: Dann bleibt das Licht, wie es ist. Fragt der Fernseher beim Start jedes Mal nach der Aufnahme, einmal am PC <code>adb shell appops set de.uekala.bildfenster PROJECT_MEDIA allow</code> ausführen.",
            "When switched on, Home Assistant remembers how the lights are and restores them when switched off. Android doesn't hand out copy-protected video (such as Waipu or Netflix) or the TV's YouTube app: the lights then stay as they are. If the TV asks about screen capture every time, run <code>adb shell appops set de.uekala.bildfenster PROJECT_MEDIA allow</code> once on a PC.",
        )}</p>"""
    }

    /** Nur Adresse und Token von Home Assistant (für Kameras und Ereignisse), wenn Ambilight aus ist. */
    private fun haAbschnitt(a: AmbiStand, geheim: String): String = """
<h2>Home Assistant</h2>
<form class="gross" method="post" action="/$PFAD">
$geheim<input type="hidden" name="aktion" value="ambilight_speichern">
${haFelder(a)}
<button class="haupt">${tr("Speichern", "Save")}</button>
</form>
<p class="klein">${tr(
        "Damit gehen Kameras im Fenster (<code>camera.klingel</code>) und Ereignisse für eigene Automationen: <code>spotlight_sleep</code> (Schlaf-Timer um) und <code>spotlight_load_error</code> (Seite lädt nicht).",
        "This enables cameras in the window (<code>camera.doorbell</code>) and events for your own automations: <code>spotlight_sleep</code> (sleep timer done) and <code>spotlight_load_error</code> (page won't load).",
    )}</p>"""

    /** Seite, die nach dem Token fragt. */
    fun anmeldung(falsch: Boolean): String = kopf("Spotlight – Token") + """
<h1>$LOGO Spotlight</h1>
${if (falsch) """<p class="fehler" role="alert">${tr("Das Token stimmt nicht.", "The token is wrong.")}</p>""" else ""}
<form class="gross" method="get" action="/$PFAD">
<label for="token">${tr("Token (steht in der App unter „Erweitert“)", "Token (shown in the app under “Advanced”)")}</label>
<input id="token" name="token" type="password" autocomplete="current-password" autofocus>
<button class="haupt">${tr("Weiter", "Continue")}</button>
</form>
</body></html>"""

    /** Kurze Seite mit einer Meldung, z. B. wenn die Seite über einen fremden Namen aufgerufen wurde. */
    fun hinweis(text: String): String = kopf("Spotlight") + "\n<h1>$LOGO Spotlight</h1>\n<p class=\"fehler\" role=\"alert\">${Logik.html(text)}</p>\n</body></html>"

    private fun kopf(titel: String) = """<!doctype html>
<html lang="${Sprache.code}"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="same-origin">
<title>${Logik.html(titel)}</title>
<link rel="icon" type="image/svg+xml" href="$FAVICON">
<style>
:root{color-scheme:dark}
body{margin:0 auto;max-width:40rem;padding:1rem;background:#111827;color:#f3f4f6;font:1rem/1.5 system-ui,sans-serif}
h1{font-size:1.6rem;margin:.5rem 0;display:flex;align-items:center;gap:.6rem}h1 svg{width:2.2rem;height:2.2rem;flex:none}h1 small{font-size:.9rem;color:#9ca3af;font-weight:400}
h2{font-size:1.2rem;margin:1.8rem 0 .6rem;border-top:1px solid #374151;padding-top:1.2rem}
h3{font-size:1rem;margin:1rem 0 .4rem;color:#d1d5db}
.reihe{display:flex;flex-wrap:wrap;gap:.5rem}
.felder{display:grid;grid-template-columns:repeat(auto-fit,minmax(8rem,1fr));gap:.75rem}
label{display:block;margin:1rem 0 .3rem;color:#d1d5db}.felder label{margin-top:.6rem}
.haken{display:flex;gap:.6rem;align-items:center;min-height:2.75rem}
input,select,textarea,button{font:inherit;color:inherit;border-radius:.5rem;border:1px solid #4b5563;background:#1f2937;padding:.6rem .8rem;box-sizing:border-box}
input:not([type=checkbox]),select,textarea{width:100%}
input[type=checkbox]{width:1.4rem;height:1.4rem}
textarea{font-family:ui-monospace,monospace;font-size:.9rem;white-space:pre;overflow-x:auto}
button{min-height:2.75rem;cursor:pointer;background:#374151}
button.haupt{background:#2563eb;border-color:#2563eb;font-weight:600}
button.an{border-color:#4ade80;color:#4ade80}
form.gross>button.haupt{margin-top:1.2rem;width:100%}
:focus-visible{outline:3px solid #93c5fd;outline-offset:2px}
.ok,.fehler{padding:.7rem .9rem;border-radius:.5rem}
.ok{background:#064e3b}.fehler{background:#7f1d1d}
.sieht{display:grid;max-width:32rem;aspect-ratio:16/9;border:1px solid #6b7280;margin:.4rem 0}.sieht i{display:block}
.farbe{display:inline-block;width:1.2rem;height:1.2rem;border-radius:50%;vertical-align:middle;border:1px solid #6b7280}
.klein{color:#9ca3af;font-size:.9rem;margin-top:1.5rem}
table{border-collapse:collapse;width:100%}th,td{text-align:left;vertical-align:top;padding:.3rem .6rem .3rem 0;font-weight:400}
th{color:#d1d5db;width:55%}td{overflow-wrap:anywhere}
</style></head><body>"""
}
