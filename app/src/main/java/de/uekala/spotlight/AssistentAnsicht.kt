package de.uekala.spotlight

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Einrichtungs-Assistent für neue Installationen: vier kurze Schritte, alles mit der Fernbedienung
 * machbar. Tippen ist mit dem Steuerkreuz mühsam, deshalb gibt es Vorlagen für Quellen und am
 * Ende einen QR-Code, mit dem man am Handy weitermacht.
 *
 * Läuft in der [MainActivity] statt als eigene Activity: Mit einem Sprung in eine zweite Activity gleich
 * beim Start blieb der Probelauf bei `am start -W` hängen. [ende] bekommt, ob danach das Fenster erscheinen soll.
 *
 * Schritte: 0 Willkommen + Overlay-Recht, 1 Quellen, 2 Funktionen, 3 Steuerung schützen, 4 Fertig.
 */
class AssistentAnsicht(
    private val a: Activity,
    private val prefs: Prefs,
    private val ende: (zeigen: Boolean) -> Unit,
) {
    private var schritt = 0
    // Neue Installationen haben noch keine eigenen Quellen; dann mit leerer Liste beginnen.
    private var quellen = if (prefs.quellenText == Prefs.STANDARD_QUELLEN && prefs.assistentNoetig) "" else prefs.quellenText
    private lateinit var quellenFeld: EditText

    /** Nach dem Erlaubnis-Dialog zurück: Seite neu zeichnen, damit der Hinweis verschwindet. */
    fun fortsetzen() {
        if (schritt == 0) zeigen()
    }

    /** Taste „Zurück“: einen Schritt zurück; false auf dem ersten Schritt. */
    fun zurueck(): Boolean {
        if (schritt == 0) return false
        weiter(schritt - 1)
        return true
    }

    private fun weiter(neu: Int) {
        if (schritt == 1) quellen = quellenFeld.text.toString()
        schritt = neu
        zeigen()
    }

    fun zeigen() {
        val pad = (24 * a.resources.displayMetrics.density).toInt()
        val liste = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad * 3, pad, pad * 3, pad)
        }

        fun text(t: String, groesse: Float = 18f) = TextView(a).apply {
            text = t; textSize = groesse; setPadding(0, pad / 2, 0, 4)
        }.also { liste.addView(it) }

        fun titel(t: String) {
            text(tr("Schritt ${schritt + 1} von 5", "Step ${schritt + 1} of 5"), 14f)
            text(t, 28f).setTypeface(null, Typeface.BOLD)
        }

        fun knopf(t: String, ziel: LinearLayout = liste, aktion: (View) -> Unit) = Button(a).apply {
            text = t; setOnClickListener(aktion)
        }.also { ziel.addView(it) }

        var fokus: View? = null

        when (schritt) {
            0 -> {
                titel(tr("Willkommen bei Spotlight", "Welcome to Spotlight"))
                text(tr("Spotlight zeigt eine Webseite als Bild im Bild über dem Fernsehbild: YouTube, Home Assistant, ", "Spotlight shows a web page as picture in picture over the TV picture: YouTube, Home Assistant, ") +
                    tr("Jellyfin oder jede andere Seite. Du steuerst es mit der Fernbedienung, am Handy oder aus Home Assistant.", "Jellyfin or any other site. You control it with the remote, from your phone or from Home Assistant."))
                text(tr("Die Einrichtung dauert eine Minute. Mit „Zurück“ auf der Fernbedienung kommst du jederzeit einen Schritt zurück.", "Setup takes a minute. “Back” on the remote always takes you one step back."), 16f)
                if (!Settings.canDrawOverlays(a)) {
                    text(tr("Zuerst braucht Spotlight die Erlaubnis, sich über andere Apps zu legen. Such in der Liste Spotlight und schalte es ein.", "First, Spotlight needs permission to appear over other apps. Find Spotlight in the list and switch it on."))
                    fokus = knopf(tr("Erlaubnis erteilen", "Grant permission")) { berechtigungAnfragen() }
                    knopf(tr("Später", "Later")) { weiter(1) }
                } else {
                    fokus = knopf(tr("Los geht's", "Let's go")) { weiter(1) }
                }
                knopf(tr("Assistent überspringen", "Skip setup")) { fertig(zeigen = false) }
            }
            1 -> {
                titel(tr("Was willst du sehen?", "What do you want to watch?"))
                text(tr("Wähl eine oder mehrere Quellen. Später wechselst du mit einem Knopf zwischen ihnen.", "Pick one or more sources. Later you switch between them with one button."), 16f)
                val reihe = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }.also { liste.addView(it) }
                val knoepfe = Assistent.VORLAGEN.map { v -> v to knopf("", reihe) {} }
                quellenFeld = EditText(a).apply {
                    setText(quellen); minLines = 3; isSingleLine = false
                }
                fun beschriften() {
                    val jetzt = quellenFeld.text.toString()
                    for ((v, b) in knoepfe) b.text = (if (Assistent.gewaehlt(jetzt, v)) "✓ " else "") + v.name
                }
                for ((v, b) in knoepfe) b.setOnClickListener {
                    quellenFeld.setText(Assistent.umschalten(quellenFeld.text.toString(), v))
                    beschriften()
                }
                text(tr("Eine Quelle pro Zeile, Name = Adresse. Passe die Adressen an, etwa die IP deines Jellyfin-Servers:", "One source per line, Name = address. Adjust the addresses, such as the IP of your Jellyfin server:"), 14f)
                liste.addView(quellenFeld)
                text(tr("Tippen geht am Handy leichter: Im letzten Schritt zeigt Spotlight einen QR-Code dafür.", "Typing is easier on a phone: the last step shows a QR code for that."), 14f)
                beschriften()
                fokus = knoepfe.first().second
                knopf(tr("Weiter", "Next")) {
                    val jetzt = quellenFeld.text.toString()
                    if (Assistent.beispielOffen(jetzt)) {
                        Toast.makeText(a, tr("Eine Adresse ist noch ein Beispiel. Bitte anpassen oder am Handy nachtragen.", "One address is still an example. Please adjust it or add it later on your phone."), Toast.LENGTH_LONG).show()
                    }
                    weiter(2)
                }
            }
            2 -> {
                titel(tr("Was soll Spotlight noch können?", "What else should Spotlight do?"))
                text(tr("Alles hier ist freiwillig. Du kannst es später in den Einstellungen ändern.", "Everything here is optional. You can change it later in the settings."), 16f)
                for (f in Funktionen.ALLE) {
                    val b = knopf("") {}
                    fun beschriften() { b.text = (if (prefs.an(f.name)) "✓ " else "✗ ") + f.titel() }
                    b.setOnClickListener { prefs.setzen(f.name, !prefs.an(f.name)); beschriften() }
                    beschriften()
                    if (fokus == null) fokus = b
                    text(f.beschreibung(), 14f)
                }
                knopf(tr("Weiter", "Next")) { weiter(3) }
            }
            3 -> {
                titel(tr("Steuerung schützen", "Protect control"))
                text(tr("Spotlight lässt sich im Heimnetz steuern: vom Handy, vom PC und aus Home Assistant. ", "Spotlight can be controlled on your home network: from a phone, a PC and Home Assistant. ") +
                    tr("Mit einem Token darf das nur, wer es kennt. Empfohlen, sobald noch andere in deinem WLAN sind.", "With a token, only those who know it can. Recommended if others use your Wi-Fi."), 16f)
                if (prefs.token.isEmpty()) {
                    fokus = knopf(tr("Token erzeugen (empfohlen)", "Create token (recommended)")) { tokenSetzen(Assistent.zufallsToken()) }
                    knopf(tr("Ohne Token weiter", "Continue without token")) { weiter(4) }
                } else {
                    text(tr("Dein Token: ${prefs.token}", "Your token: ${prefs.token}"), 24f)
                    text(tr("Das Handy übernimmt es im nächsten Schritt per QR-Code. Für Home Assistant: Kopfzeile ", "Your phone picks it up via QR code in the next step. For Home Assistant: add the header ") +
                        tr("„Authorization: Bearer ${prefs.token}“ oder ?token=${prefs.token} an die Adresse hängen.", "“Authorization: Bearer ${prefs.token}” or append ?token=${prefs.token} to the address."), 14f)
                    fokus = knopf(tr("Weiter", "Next")) { weiter(4) }
                    knopf(tr("Neues Token", "New token")) { tokenSetzen(Assistent.zufallsToken()) }
                    knopf(tr("Token entfernen", "Remove token")) { tokenSetzen("") }
                }
            }
            else -> {
                titel(tr("Fertig", "Done"))
                val ip = MainActivity.ip()
                if (ip != MainActivity.KEINE_IP && OverlayService.steuerungFehler == null) {
                    text(tr("Scann den Code mit dem Handy: Dort trägst du Quellen bequem ein, und die Handy-App ", "Scan the code with your phone: there you can enter sources comfortably, and the phone app ") +
                        tr("verbindet sich mit einem Tipp – Adresse und Token sind schon drin.", "connects with one tap – address and token are already in."), 16f)
                    val inhalt = "http://$ip:${prefs.port}" + Einrichtung.adresse(prefs.token)
                    ImageView(a).apply {
                        contentDescription = tr("QR-Code: Einrichtungsseite am Handy öffnen", "QR code: open the settings page on your phone")
                        try { setImageBitmap(MainActivity.qrBild(inhalt, 400)) } catch (e: Exception) { }
                    }.also { liste.addView(it, LinearLayout.LayoutParams(pad * 8, pad * 8)) }
                    text(inhalt, 14f)
                } else {
                    text(tr("Der Stick ist gerade in keinem Netz. Sobald er im WLAN ist, zeigt Spotlight die Adresse und einen QR-Code in den Einstellungen.", "The TV is not on a network right now. Once it is on Wi-Fi, Spotlight shows the address and a QR code in the settings."), 16f)
                }
                text(tr("Tipp: Spotlight lässt sich auch auf eine Taste der Fernbedienung legen (App-Kachel „Spotlight ein/aus“).", "Tip: you can also put Spotlight on a remote button (app tile “Spotlight on/off”)."), 14f)
                fokus = knopf(tr("Fenster zeigen", "Show window")) { fertig(zeigen = true) }
                knopf(tr("Zu den Einstellungen", "To the settings")) { fertig(zeigen = false) }
            }
        }

        a.setContentView(ScrollView(a).apply { addView(liste) })
        fokus?.requestFocus()
    }

    private fun tokenSetzen(neu: String) {
        prefs.token = neu
        // Der Steuer-Server liest das Token beim Start.
        if (OverlayService.laeuft) OverlayService.neuStarten(a)
        zeigen()
    }

    private fun fertig(zeigen: Boolean) {
        if (schritt == 1) quellen = quellenFeld.text.toString()
        val gewaehlt = quellen.lines().filter { it.isNotBlank() }.joinToString("\n")
        if (gewaehlt.isNotEmpty()) {
            prefs.quellenText = gewaehlt
            prefs.aktiveQuelle = 0
        }
        if (zeigen && !Settings.canDrawOverlays(a)) {
            Toast.makeText(a, tr("Ohne Overlay-Erlaubnis kann Spotlight kein Fenster zeigen.", "Without overlay permission Spotlight can't show a window."), Toast.LENGTH_LONG).show()
            schritt = 0; zeigen(); return
        }
        prefs.assistentNoetig = false
        ende(zeigen)
    }

    private fun berechtigungAnfragen() {
        try {
            a.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${a.packageName}")))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(a, tr("Dieses Gerät hat keinen Dialog dafür. Per ADB: adb shell appops set ${a.packageName} SYSTEM_ALERT_WINDOW allow", "This device has no dialog for it. Via ADB: adb shell appops set ${a.packageName} SYSTEM_ALERT_WINDOW allow"), Toast.LENGTH_LONG).show()
        }
    }
}
