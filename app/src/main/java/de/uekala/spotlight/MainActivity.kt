package de.uekala.spotlight

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.Inet4Address
import java.net.NetworkInterface
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Einstellungen für die Fernbedienung: Was man oft braucht, steht oben und wirkt sofort.
 * Größe und Deckkraft wählt man per Knopf aus festen Stufen – Zahlen tippen ist mit dem
 * Steuerkreuz mühsam. Eigene Werte gehen weiter unter „Erweitert“.
 */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var status: TextView
    private lateinit var qr: ImageView
    private var qrInhalt: String? = null
    private lateinit var rechtBlock: LinearLayout
    private lateinit var zeigenKnopf: Button
    private lateinit var quellen: EditText
    private lateinit var breite: EditText
    private lateinit var hoehe: EditText
    private lateinit var deckkraft: EditText
    private lateinit var port: EditText
    private lateinit var token: EditText
    private lateinit var eckeKnopf: Button
    private lateinit var quelleKnopf: Button
    private lateinit var groesseKnopf: Button
    private lateinit var deckkraftKnopf: Button
    private lateinit var autostart: CheckBox
    private lateinit var einstellungen: View
    private var assistent: AssistentAnsicht? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val pad = (24 * resources.displayMetrics.density).toInt()
        val liste = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad * 2, pad, pad * 2, pad)
        }

        fun text(t: String, groesse: Float = 16f, ziel: LinearLayout = liste) = TextView(this).apply {
            text = t; textSize = groesse; setPadding(0, pad / 2, 0, 4)
        }.also { ziel.addView(it) }

        fun abschnitt(t: String) = text(t, 20f).apply {
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, pad, 0, 4)
        }

        fun feld(titel: String, wert: String, zahl: Boolean = false, zeilen: Int = 1): EditText {
            text(titel, 14f)
            return EditText(this).apply {
                setText(wert)
                if (zahl) inputType = InputType.TYPE_CLASS_NUMBER
                if (zeilen > 1) { minLines = zeilen; isSingleLine = false }
            }.also { liste.addView(it) }
        }

        fun knopf(t: String, ziel: LinearLayout = liste, aktion: (View) -> Unit) = Button(this).apply {
            text = t; setOnClickListener(aktion)
        }.also { ziel.addView(it) }

        text("Spotlight", 28f)
        status = text("")
        qr = ImageView(this).apply {
            contentDescription = tr("QR-Code: Einrichtungsseite am Handy öffnen", "QR code: open the settings page on your phone")
            setPadding(0, pad / 2, 0, pad / 2)
        }.also { liste.addView(it, LinearLayout.LayoutParams(pad * 8, pad * 8)) }

        // Fehlt das Overlay-Recht, steht das ganz oben – ohne geht nichts.
        rechtBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }.also { liste.addView(it) }
        text(tr("Overlay-Berechtigung fehlt. Ohne sie kann Spotlight nichts über die TV-App legen.", "Overlay permission is missing. Without it Spotlight can't appear over the TV app."), 16f, rechtBlock)
        knopf(tr("Overlay-Berechtigung erteilen", "Grant overlay permission"), rechtBlock) { berechtigungAnfragen() }

        zeigenKnopf = knopf(tr("Fenster zeigen und zurück zur TV-App", "Show window and return to TV")) {
            val portAlt = prefs.port; val tokenAlt = prefs.token
            speichern()
            if (prefs.port != portAlt || prefs.token != tokenAlt) OverlayService.neuStarten(this)
            OverlayService.senden(this, "layout")
            OverlayService.senden(this, "reload")
            OverlayService.senden(this, "mode", Logik.BILD_IM_BILD)
            moveTaskToBack(true) // zurück zur TV-App, Fenster bleibt
        }
        knopf(tr("Dezent zeigen (klein, durchsichtig, zum Film)", "Show subtle (small, see-through, for movies)")) {
            speichern()
            OverlayService.senden(this, "mode", Logik.DEZENT)
            moveTaskToBack(true)
        }
        knopf(tr("Vollbild (Fernbedienung bedient das Fenster)", "Full screen (remote controls the window)")) {
            speichern()
            OverlayService.senden(this, "mode", Logik.VOLLBILD)
            moveTaskToBack(true)
        }
        knopf(tr("Fenster aus – Stick normal nutzen", "Window off – use the TV normally")) { OverlayService.senden(this, "hide") }

        abschnitt(tr("Fenster", "Window"))
        quelleKnopf = knopf("") {
            prefs.quellenText = quellen.text.toString()
            prefs.naechsteQuelle(); beschriften()
            // Ist das Fenster zu sehen, wechselt es sofort; sonst lädt es die neue Quelle beim nächsten Einblenden.
            if (prefs.sichtbar) OverlayService.senden(this, "source", (prefs.aktiveQuelle + 1).toString())
            else if (OverlayService.laeuft) OverlayService.senden(this, "reload")
        }
        eckeKnopf = knopf("") {
            val i = (Prefs.ECKEN.indexOf(prefs.ecke) + 1) % Prefs.ECKEN.size
            prefs.ecke = Prefs.ECKEN[i]; layoutGeaendert()
        }
        groesseKnopf = knopf("") {
            val stufe = Logik.GROESSEN.firstOrNull { (_, b, h) -> b > prefs.breiteProzent || (b == prefs.breiteProzent && h > prefs.hoeheProzent) }
                ?: Logik.GROESSEN.first()
            prefs.breiteProzent = stufe.second; prefs.hoeheProzent = stufe.third
            prefs.vollbild = false
            breite.setText(prefs.breiteProzent.toString()); hoehe.setText(prefs.hoeheProzent.toString())
            layoutGeaendert()
        }
        deckkraftKnopf = knopf("") {
            prefs.deckkraft = DECKKRAFT.firstOrNull { it < prefs.deckkraft } ?: DECKKRAFT.first()
            deckkraft.setText(prefs.deckkraft.toString())
            layoutGeaendert()
        }

        abschnitt(tr("Quellen", "Sources"))
        quellen = feld(tr("Eine pro Zeile: Name = Adresse (http oder https)", "One per line: Name = address (http or https)"), prefs.quellenText, zeilen = 4)
        knopf(tr("Bei aktueller Quelle anmelden (Home Assistant, Jellyfin)", "Sign in to current source (Home Assistant, Jellyfin)")) {
            speichern()
            val q = prefs.aktuelleQuelle()
            if (q == null) {
                Toast.makeText(this, tr("Keine Quelle eingetragen. Eine pro Zeile: Name = Adresse", "No source entered. One per line: Name = address"), Toast.LENGTH_LONG).show()
                return@knopf
            }
            if (Logik.kamera(q.url) != null) {
                Toast.makeText(this, tr("Kameras brauchen keine Anmeldung, nur Adresse und Token von Home Assistant (Ambilight).", "Cameras need no sign-in, only the Home Assistant address and token (Ambilight)."), Toast.LENGTH_LONG).show()
                return@knopf
            }
            startActivity(Intent(this, LoginActivity::class.java).putExtra("url", q.url))
        }

        abschnitt(tr("Erweitert", "Advanced"))
        breite = feld(tr("Breite in % des Bildes (10–90)", "Width in % of the screen (10–90)"), prefs.breiteProzent.toString(), zahl = true)
        hoehe = feld(tr("Höhe in % des Bildes (10–90)", "Height in % of the screen (10–90)"), prefs.hoeheProzent.toString(), zahl = true)
        deckkraft = feld(tr("Deckkraft in % (20–100)", "Opacity in % (20–100)"), prefs.deckkraft.toString(), zahl = true)
        port = feld(tr("Port für die Steuerung aus Home Assistant (1024–65535)", "Port for control from Home Assistant (1024–65535)"), prefs.port.toString(), zahl = true)
        token = feld(tr("Token (optional, schützt die Steuerung)", "Token (optional, protects control)"), prefs.token)
        autostart = CheckBox(this).apply {
            text = tr("Nach dem Einschalten automatisch starten", "Start automatically after power-on"); isChecked = prefs.autostart
        }.also { liste.addView(it) }
        knopf(tr("Speichern", "Save")) { speichernMitRueckmeldung(); layoutGeaendert() }
        knopf(tr("Einrichtungs-Assistent noch einmal", "Run setup wizard again")) { speichern(); assistentStarten() }

        einstellungen = ScrollView(this).apply { addView(liste) }
        setContentView(einstellungen)
        beschriften()
        // Dienst gleich starten: Die Steuerung aus Home Assistant geht dann schon nach dem ersten Öffnen.
        if (!OverlayService.laeuft) OverlayService.senden(this, OverlayService.ACTION_START)
        // Neue Installation: erst der Assistent.
        if (prefs.assistentNoetig) assistentStarten()
    }

    private fun assistentStarten() {
        assistent = AssistentAnsicht(this, prefs) { zeigen ->
            assistent = null
            setContentView(einstellungen)
            felderLaden() // Felder zeigen, was der Assistent gespeichert hat
            if (zeigen) {
                OverlayService.senden(this, "reload")
                OverlayService.senden(this, "mode", Logik.BILD_IM_BILD)
                moveTaskToBack(true) // zurück zur TV-App, Fenster bleibt
            }
        }.also { it.zeigen() }
    }

    @Deprecated("Activity.onBackPressed")
    override fun onBackPressed() {
        if (assistent?.zurueck() == true) return
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        if (!::status.isInitialized) return
        assistent?.let { it.fortsetzen(); return }
        felderLaden()
    }

    private fun felderLaden() {
        // Größe und Deckkraft können inzwischen aus Home Assistant geändert worden sein.
        // Im Browser eingerichtete Werte übernehmen, sonst überschriebe „Fenster zeigen“ sie mit den alten.
        quellen.setText(prefs.quellenText)
        breite.setText(prefs.breiteProzent.toString()); hoehe.setText(prefs.hoeheProzent.toString())
        deckkraft.setText(prefs.deckkraft.toString())
        token.setText(prefs.token); autostart.isChecked = prefs.autostart
        beschriften()
        // Ob der Port frei war, steht erst kurz nach dem Start des Dienstes fest.
        status.postDelayed({ beschriften() }, 1000)
    }

    private fun layoutGeaendert() {
        beschriften()
        if (OverlayService.laeuft) OverlayService.senden(this, "layout")
    }

    private fun speichern() {
        prefs.quellenText = quellen.text.toString()
        breite.text.toString().toIntOrNull()?.let { prefs.breiteProzent = it }
        hoehe.text.toString().toIntOrNull()?.let { prefs.hoeheProzent = it }
        deckkraft.text.toString().toIntOrNull()?.let { prefs.deckkraft = it }
        port.text.toString().toIntOrNull()?.let { prefs.port = it }
        prefs.token = token.text.toString().trim()
        prefs.autostart = autostart.isChecked
    }

    /**
     * „Speichern“ per Knopf: danach zeigen die Felder, was wirklich gilt. Werte außerhalb des
     * erlaubten Bereichs setzt [Prefs] auf die Grenze, leere oder ungültige Felder behalten den alten Wert.
     */
    private fun speichernMitRueckmeldung() {
        val felder = listOf<Pair<EditText, () -> Int>>(
            breite to { prefs.breiteProzent }, hoehe to { prefs.hoeheProzent },
            deckkraft to { prefs.deckkraft }, port to { prefs.port },
        )
        val eingegeben = felder.map { it.first.text.toString().trim() }
        speichern()
        val gespeichert = felder.map { it.second().toString() }
        felder.forEachIndexed { i, (feld, _) -> if (eingegeben[i] != gespeichert[i]) feld.setText(gespeichert[i]) }
        val text = if (eingegeben == gespeichert) tr("Gespeichert", "Saved") else tr("Gespeichert. Nicht erlaubte Werte wurden ersetzt – die Felder zeigen, was gilt.", "Saved. Values out of range were replaced – the fields show what applies.")
        Toast.makeText(this, text, if (eingegeben == gespeichert) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
    }

    private fun beschriften() {
        val recht = Settings.canDrawOverlays(this)
        rechtBlock.visibility = if (recht) View.GONE else View.VISIBLE
        status.text = if (OverlayService.steuerungFehler == null) {
            tr("Einrichten am Handy oder PC: http://${ip()}:${prefs.port}/ (oder den QR-Code mit dem Handy scannen)\n", "Set up on a phone or PC: http://${ip()}:${prefs.port}/ (or scan the QR code with your phone)\n") +
                tr("Steuerung aus Home Assistant: http://${ip()}:${prefs.port}/toggle", "Control from Home Assistant: http://${ip()}:${prefs.port}/toggle")
        } else {
            tr("Steuerung aus Home Assistant geht gerade nicht: Port ${prefs.port} ist belegt. ", "Control from Home Assistant isn't working: port ${prefs.port} is in use. ") +
                tr("Läuft daneben die Testversion? Sonst unter „Erweitert“ einen anderen Port eintragen.", "Is the test version running alongside? Otherwise enter another port under “Advanced”.")
        }
        qrZeigen()
        quelleKnopf.text = tr("Quelle", "Source") + ": ${prefs.aktuelleQuelle()?.name ?: tr("keine", "none")}  ›"
        eckeKnopf.text = "Position: ${Sprache.ecke(prefs.ecke)}  ›"
        val stufe = Logik.GROESSEN.firstOrNull { (_, b, h) -> b == prefs.breiteProzent && h == prefs.hoeheProzent }
        groesseKnopf.text = tr("Größe", "Size") + ": ${stufe?.first?.let { Sprache.groesse(it) } ?: tr("eigene", "custom")} (${prefs.breiteProzent} × ${prefs.hoeheProzent} %)  ›"
        deckkraftKnopf.text = tr("Deckkraft", "Opacity") + ": ${prefs.deckkraft} %  ›"
        // Die Fernbedienung soll beim Öffnen gleich auf dem wichtigsten Knopf stehen.
        val start = if (recht) zeigenKnopf else rechtBlock.getChildAt(1)
        if (currentFocus == null || currentFocus === start) start.requestFocus()
    }

    /** QR-Code zur Einrichtungsseite, mit Token: Mit der Handy-Kamera scannen, schon ist man drin. */
    private fun qrZeigen() {
        val ip = ip()
        if (OverlayService.steuerungFehler != null || ip == KEINE_IP) {
            qr.visibility = View.GONE
            return
        }
        val inhalt = "http://$ip:${prefs.port}" + Einrichtung.adresse(prefs.token)
        qr.visibility = View.VISIBLE
        if (inhalt == qrInhalt) return
        qrInhalt = inhalt
        qr.setImageBitmap(try { qrBild(inhalt, 400) } catch (e: Exception) { null })
    }

    private fun berechtigungAnfragen() {
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        } catch (e: ActivityNotFoundException) {
            status.text = tr("Dieses Gerät hat keinen Einstellungsdialog dafür.\nPer ADB freischalten:\n", "This device has no settings dialog for it.\nAllow via ADB:\n") +
                "adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow"
        }
    }

    companion object {
        /** Deckkraftstufen, absteigend. */
        val DECKKRAFT = listOf(100, 95, 85, 70, 50)
        const val KEINE_IP = "IP-des-Sticks"

        /** Erste IPv4-Adresse des Sticks im Netz (ohne VPN). */
        fun ip(): String = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.name.startsWith("tun") }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address }?.hostAddress ?: KEINE_IP
        } catch (e: Exception) { KEINE_IP }

        fun qrBild(text: String, groesse: Int): Bitmap {
            val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, groesse, groesse, mapOf(EncodeHintType.MARGIN to 2))
            val punkte = IntArray(groesse * groesse) { i -> if (m[i % groesse, i / groesse]) Color.BLACK else Color.WHITE }
            return Bitmap.createBitmap(punkte, groesse, groesse, Bitmap.Config.RGB_565)
        }
    }
}
