package de.uekala.spotlight.handy

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.view.HapticFeedbackConstants
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Fernbedienung für Spotlight auf dem Stick: Modus, Quelle, Link öffnen, Größe, Ecke, Ambilight,
 * Favoriten. Die Oberfläche entsteht im Code (kein Layout-XML), wie die Einrichtungsseite der App.
 */
class MainActivity : Activity() {

    private lateinit var prefs: HandyPrefs
    private lateinit var verbindung: Verbindung
    private val arbeit = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val fragtGerade = AtomicBoolean(false)
    private var sichtbar = false
    private var ziehtGerade = false

    private lateinit var scroll: ScrollView
    private lateinit var zustand: TextView
    private lateinit var quellenReihe: LinearLayout
    private lateinit var favoritenReihe: LinearLayout
    private lateinit var linkFeld: EditText
    private lateinit var helligkeit: SeekBar
    private lateinit var helligkeitText: TextView
    private lateinit var suchErgebnis: TextView
    private lateinit var updateText: TextView
    private lateinit var stickUpdateKnopf: Button
    private lateinit var handyUpdateKnopf: Button
    private val modusKnoepfe = mutableMapOf<String, Button>()
    private val groessenKnoepfe = mutableMapOf<Int, Button>()
    private val eckenKnoepfe = mutableMapOf<String, Button>()
    private val stilKnoepfe = mutableMapOf<String, Button>()
    private val quellenKnoepfe = mutableMapOf<String, Button>()
    private lateinit var wiederholenKnopf: Button
    private lateinit var ambiAn: Button
    /** Abschnitte, die der Stick per Funktionsschalter abschalten kann (ab 1.25.0). */
    private lateinit var ambiBox: LinearLayout
    private lateinit var updateBox: LinearLayout
    private lateinit var ambiAus: Button
    private val ambiQuelleKnoepfe = mutableMapOf<String, Button>()
    private val startKnoepfe = mutableMapOf<String, Button>()
    private val ambiKnoepfe = mutableMapOf<Boolean, Button>()
    private val zoomKnoepfe = mutableMapOf<String, Button>()
    /** Zu welcher Gruppe ein Knopf gehört: Beim Tippen leuchtet er gleich auf, die anderen der Gruppe nicht. */
    private val gruppen = HashMap<Button, Map<*, Button>>()
    private val seiten = mutableListOf<LinearLayout>()
    private val reiter = mutableListOf<Button>()
    private lateinit var ambiMehrBox: LinearLayout
    private lateinit var kinoKnopf: Button
    private lateinit var dezentAutoKnopf: Button
    private lateinit var lautstaerkeText: TextView
    private lateinit var zuHauseFeld: EditText
    private lateinit var unterwegsFeld: EditText
    private lateinit var tokenFeld: EditText
    private lateinit var neuerungenText: TextView
    private lateinit var schlafText: TextView
    private var laedtHandy = false
    private var stand: Stand? = null
    private var quellenListe: List<String>? = null
    private var favoritenListe: List<String>? = null

    private lateinit var fensterAnpassenKnopf: Button
    private lateinit var vorschauBild: ImageView
    private lateinit var vorschauText: TextView
    private lateinit var vorschauFarben: LinearLayout
    private var aktuellerReiter = 0
    private val holtVorschau = AtomicBoolean(false)

    /** Ambilight-Vorschau: jede Sekunde neu, aber nur, solange sie zu sehen ist. */
    private val vorschauAbfrage = object : Runnable {
        override fun run() {
            if (aktuellerReiter == 1 && ambiMehrBox.visibility == View.VISIBLE) {
                if (stand?.ambilight == true) vorschauHolen() else vorschauLeer(getString(R.string.vorschau_aus))
            }
            main.postDelayed(this, 1000)
        }
    }

    private val abfrage = object : Runnable {
        override fun run() {
            zustandHolen()
            main.postDelayed(this, 4000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = HandyPrefs(this)
        verbindung = Verbindung(prefs)
        setContentView(aufbauen())
        verknuepfungenSetzen(emptyList())
        if (linkUebernehmen(intent)) {
            // Schon verbunden, kein Suchen nötig.
        } else if (!prefs.eingerichtet) {
            // Erster Start: gleich die Einrichtung zeigen und den Stick im WLAN suchen.
            zustand.text = tr("Noch nicht eingerichtet. Ich suche den Stick im WLAN …", "Not set up yet. Looking for the TV on Wi-Fi …")
            reiterZeigen(REITER.size - 1)
            suchen(zuHauseFeld, unterwegsFeld, tokenFeld)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        linkUebernehmen(intent)
    }

    /** „Handy-App verbinden“ auf der Einrichtungsseite des Sticks: Adresse und Token übernehmen. */
    private fun linkUebernehmen(intent: Intent?): Boolean {
        val (adresse, token) = HandyLogik.verbindenLink(intent?.dataString) ?: return false
        zuHauseFeld.setText(adresse)
        tokenFeld.setText(token)
        speichern(zuHauseFeld, unterwegsFeld, tokenFeld)
        kurz(tr("Mit Spotlight unter $adresse verbunden.", "Connected to Spotlight at $adresse."))
        reiterZeigen(0)
        return true
    }

    override fun onResume() {
        super.onResume()
        sichtbar = true
        main.post(abfrage)
        main.post(vorschauAbfrage)
    }

    override fun onPause() {
        sichtbar = false
        main.removeCallbacks(abfrage)
        main.removeCallbacks(vorschauAbfrage)
        super.onPause()
    }

    override fun onDestroy() {
        arbeit.shutdownNow()
        super.onDestroy()
    }

    // ---------- Aufbau ----------

    private fun aufbauen(): View {
        val wurzel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val kopf = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(4))
        }
        wurzel.addView(kopf)
        kopf.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.logo)
                contentDescription = null
            }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { marginEnd = dp(12) })
            addView(TextView(this@MainActivity).apply {
                text = "Spotlight"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                setTypeface(typeface, Typeface.BOLD)
            })
        })
        zustand = TextView(this).apply {
            text = tr("Verbinde …", "Connecting …")
            setPadding(0, dp(4), 0, dp(8))
        }
        kopf.addView(zustand)
        // Reiter: das Wichtigste ohne Scrollen, Seltenes und Einrichtung dahinter.
        reihe(kopf, REITER.mapIndexed { i, name -> knopf(name) { reiterZeigen(i) }.also { reiter.add(it) } })

        val seitenHalter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(32))
        }
        scroll = ScrollView(this).apply { addView(seitenHalter) }
        wurzel.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        val steuern = seite(seitenHalter)
        val mehr = seite(seitenHalter)
        val einrichtung = seite(seitenHalter)

        // ---------- Steuern ----------
        ueberschrift(steuern, tr("Fenster", "Window"))
        reihe(steuern, listOf(
            merken(modusKnoepfe, HandyLogik.BILD_IM_BILD, knopf(tr("Bild im Bild", "Picture in picture")) { befehl("mode", HandyLogik.BILD_IM_BILD) }),
            merken(modusKnoepfe, HandyLogik.DEZENT, knopf(tr("Dezent", "Subtle")) { befehl("mode", HandyLogik.DEZENT) }),
        ))
        reihe(steuern, listOf(
            merken(modusKnoepfe, HandyLogik.VOLLBILD, knopf(tr("Vollbild", "Full screen")) { befehl("mode", HandyLogik.VOLLBILD) }),
            merken(modusKnoepfe, HandyLogik.AUS, knopf(tr("Aus", "Off")) { befehl("mode", HandyLogik.AUS) }),
            knopf(tr("Kurz zeigen", "Peek")) { befehl("peek") },
        ))
        wiederholenKnopf = knopf(tr("Wiederholen", "Repeat")) { befehl("repeat", if (stand?.wiederholen == true) "off" else "on") }
        reihe(steuern, listOf(knopf(tr("Neu laden", "Reload")) { befehl("reload") }, wiederholenKnopf))

        ueberschrift(steuern, tr("Quelle", "Source"))
        quellenReihe = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        steuern.addView(quellenReihe)
        hinweis(steuern, tr("Lange drücken: die Seite, die gerade im Fenster ist, fest als diese Quelle merken.", "Long press: save the page currently in the window as this source."))

        ambiBox = box(steuern)
        ueberschrift(ambiBox, "Ambilight")
        ambiAn = merken(ambiKnoepfe, true, knopf(tr("An", "On")) { befehl("ambilight", "on") })
        ambiAus = merken(ambiKnoepfe, false, knopf(tr("Aus", "Off")) { befehl("ambilight", "off") })
        reihe(ambiBox, listOf(ambiAn, ambiAus))
        kinoKnopf = knopf(tr("Kino-Automatik", "Cinema automation")) { befehl("ambilight_auto", if (stand?.ambiAuto == true) "off" else "on") }
        reihe(ambiBox, listOf(kinoKnopf))
        hinweis(ambiBox, tr("Kino-Automatik: Ambilight startet von selbst, sobald Jellyfin läuft, und geht danach wieder aus.", "Cinema automation: Ambilight starts by itself as soon as Jellyfin runs, and stops again afterwards."))

        ueberschrift(steuern, tr("Fernbedienung fürs Fenster", "Remote for the window"))
        val leer = { View(this) }
        // Knöpfe, die nur ein Zeichen zeigen, bekommen für die Sprachausgabe einen Namen.
        reihe(steuern, listOf(leer(), knopf("▲", tr("Nach oben", "Up")) { taste("hoch") }, leer()))
        reihe(steuern, listOf(knopf("◀", tr("Nach links", "Left")) { taste("links") }, knopf("OK") { taste("ok") }, knopf("▶", tr("Nach rechts", "Right")) { taste("rechts") }))
        reihe(steuern, listOf(knopf(tr("↩ Zurück", "↩ Back"), tr("Zurück", "Back")) { taste("zurück") }, knopf("▼", tr("Nach unten", "Down")) { taste("runter") }, knopf("⌫", tr("Zeichen löschen", "Delete character")) { taste("löschen") }))
        val tippFeld = EditText(this).apply {
            hint = tr("Text ins Fenster tippen, z. B. Benutzername", "Type text into the window, e.g. user name")
            setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, _, _ -> tippen(this); true }
        }
        steuern.addView(tippFeld)
        reihe(steuern, listOf(knopf(tr("Tippen", "Type")) { tippen(tippFeld) }))
        hinweis(steuern, tr("Am besten im Vollbild: mit den Pfeilen ins Feld, Text tippen, mit OK bestätigen.", "Best in full screen: move into the field with the arrows, type text, confirm with OK."))

        ueberschrift(steuern, tr("Video im Fenster", "Video in the window"))
        reihe(steuern, HandyLogik.VIDEO.map { (wert, zeichen) -> knopf(zeichen, VORLESEN[wert]) { befehl("video", wert) } })
        reihe(steuern, HandyLogik.SPULEN.map { (wert, name) -> knopf(name, VORLESEN[wert]) { befehl("video", wert) } })
        hinweis(steuern, tr("Vorheriges und Nächstes gehen bei YouTube-Playlists, Pause, Weiter und Spulen auch bei Jellyfin im Fenster.", "Previous and next work with YouTube playlists; pause, play and seeking also with Jellyfin in the window."))
        lautstaerkeText = TextView(this).apply { setPadding(0, dp(8), 0, 0) }
        steuern.addView(lautstaerkeText)
        reihe(steuern, HandyLogik.LAUTSTAERKE.map { (wert, name) -> knopf(name, VORLESEN[wert]) { befehl("volume", wert) } })

        ueberschrift(steuern, tr("Favoriten", "Favorites"))
        favoritenReihe = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        steuern.addView(favoritenReihe)
        val favoritFeld = EditText(this).apply {
            hint = tr("Jetzigen Stand merken als …", "Save current setup as …")
            setSingleLine()
        }
        steuern.addView(favoritFeld)
        reihe(steuern, listOf(knopf(tr("Merken", "Save")) {
            val name = favoritFeld.text.toString().trim()
            if (name.isEmpty()) {
                kurz(tr("Erst einen Namen eintragen, z. B. Fußball.", "Enter a name first, e.g. Football."))
            } else {
                befehl("favorite_save", name) { favoritFeld.text.clear() }
            }
        }))

        // ---------- Mehr ----------
        ueberschrift(mehr, tr("Link im Fenster öffnen", "Open link in the window"))
        linkFeld = EditText(this).apply {
            hint = "https://youtu.be/…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            setSingleLine()
            setOnEditorActionListener { _, _, _ -> linkOeffnen(); true }
        }
        mehr.addView(linkFeld)
        reihe(mehr, listOf(
            knopf(tr("Einfügen", "Paste")) { einfuegen() },
            knopf(tr("Öffnen", "Open")) { linkOeffnen() },
        ))
        hinweis(mehr, tr("Schneller: In YouTube oder im Browser auf „Teilen“ tippen und „An Spotlight senden“ wählen.", "Faster: in YouTube or the browser tap “Share” and choose “Send to Spotlight”."))

        ueberschrift(mehr, tr("Größe", "Size"))
        val g = HandyLogik.GROESSEN.map { (name, breite) -> merken(groessenKnoepfe, breite, knopf(Sprache.groesse(name)) { befehl("size", name) }) }
        reihe(mehr, g.take(2))
        reihe(mehr, g.drop(2))
        reihe(mehr, listOf(knopf(tr("− kleiner", "− smaller")) { befehl("size", "kleiner") }, knopf(tr("+ größer", "+ larger")) { befehl("size", "größer") }))

        ueberschrift(mehr, tr("Ecke", "Corner"))
        val e = HandyLogik.ECKEN.map { ecke -> merken(eckenKnoepfe, ecke, knopf(Sprache.ecke(ecke)) { befehl("corner", ecke) }) }
        reihe(mehr, e.take(2))
        reihe(mehr, e.drop(2))

        ueberschrift(mehr, tr("Seitengröße", "Page size"))
        val z = HandyLogik.ZOOMS.map { (wert, name) -> knopf(name) { befehl("zoom", wert) }.also { zoomKnoepfe[wert] = it } }
        reihe(mehr, z.take(3))
        reihe(mehr, z.drop(3))
        hinweis(mehr, tr("Wie groß die Seite im Fenster erscheint, gemerkt je Seite. „An Fenster anpassen“ zeigt ein Dashboard wie ein kleines Vollbild.", "How big the page appears in the window, remembered per site. “Fit to window” shows a dashboard like a small full screen."))
        dezentAutoKnopf = knopf(tr("Von selbst dezent", "Subtle by itself")) { befehl("subtle_auto", if (stand?.dezentAuto == true) "off" else "on") }
        reihe(mehr, listOf(dezentAutoKnopf))
        hinweis(mehr, tr("Solange Jellyfin läuft, wird das Fenster von selbst dezent.", "While Jellyfin is running, the window turns subtle by itself."))

        ambiMehrBox = box(mehr)
        ueberschrift(ambiMehrBox, tr("Ambilight-Feinheiten", "Ambilight details"))
        reihe(ambiMehrBox, HandyLogik.STILE.map { stil -> merken(stilKnoepfe, stil, knopf(Sprache.stil(stil)) { befehl("ambilight_style", stil) }) })
        helligkeitText = TextView(this).apply { setPadding(0, dp(8), 0, 0) }
        ambiMehrBox.addView(helligkeitText)
        helligkeit = SeekBar(this).apply {
            max = 95 // 5 bis 100 %
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, wert: Int, vomNutzer: Boolean) {
                    helligkeitText.text = tr("Höchste Helligkeit: ${wert + 5} %", "Maximum brightness: ${wert + 5} %")
                }
                override fun onStartTrackingTouch(s: SeekBar) { ziehtGerade = true }
                override fun onStopTrackingTouch(s: SeekBar) {
                    ziehtGerade = false
                    befehl("ambilight_brightness", (s.progress + 5).toString())
                }
            })
        }
        ambiMehrBox.addView(helligkeit)
        hinweis(ambiMehrBox, tr("Welches Bild das Licht färbt:", "Which picture colours the lights:"))
        reihe(ambiMehrBox, HandyLogik.AMBI_QUELLEN.map { (wert, name) -> merken(ambiQuelleKnoepfe, wert, knopf(name) { befehl("ambilight_source", wert) }) })
        fensterAnpassenKnopf = knopf(getString(R.string.fenster_anpassen_an)) { befehl("window_adapt", if (stand?.fensterAnpassen == true) "off" else "on") }
        reihe(ambiMehrBox, listOf(fensterAnpassenKnopf))
        hinweis(ambiMehrBox, getString(R.string.fenster_anpassen_hinweis))

        ueberschrift(ambiMehrBox, getString(R.string.vorschau_titel))
        hinweis(ambiMehrBox, getString(R.string.vorschau_hinweis))
        vorschauBild = ImageView(this).apply {
            contentDescription = getString(R.string.vorschau_beschreibung)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.GONE
        }
        ambiMehrBox.addView(vorschauBild, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        vorschauText = TextView(this).apply { setPadding(0, dp(6), 0, dp(2)); text = getString(R.string.vorschau_aus) }
        ambiMehrBox.addView(vorschauText)
        vorschauFarben = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ambiMehrBox.addView(vorschauFarben)

        ueberschrift(mehr, tr("Schlaf-Timer", "Sleep timer"))
        schlafText = TextView(this).apply { setPadding(0, dp(4), 0, dp(4)) }
        mehr.addView(schlafText)
        reihe(mehr, HandyLogik.SCHLAF.map { (wert, name) -> knopf(name) { befehl("sleep", wert) } })
        hinweis(mehr, tr("Schaltet danach Ambilight und Fenster aus. Home Assistant bekommt das Ereignis spotlight_sleep, damit kann es z. B. den Beamer ausschalten.", "Then switches off Ambilight and the window. Home Assistant gets the event spotlight_sleep, so it can e.g. switch off the projector."))

        ueberschrift(mehr, tr("Knopf im Fenster drücken", "Press a button in the window"))
        val klickFeld = EditText(this).apply {
            hint = tr("Aufschrift, z. B. Jetzt fernsehen", "Label, e.g. Watch TV now")
            setSingleLine()
        }
        mehr.addView(klickFeld)
        reihe(mehr, listOf(knopf(tr("Drücken", "Press")) {
            val text = klickFeld.text.toString().trim()
            if (text.isEmpty()) kurz(tr("Erst die Aufschrift des Knopfs eintragen.", "Enter the button's label first.")) else befehl("click", text) { kurz(tr("Gedrückt.", "Pressed.")) }
        }))
        hinweis(mehr, tr("Bei Waipu klappt so vielleicht auch der Senderwechsel: den Sendernamen eintragen, z. B. ZDF, während die Senderliste zu sehen ist.", "With Waipu this may also switch channels: enter the channel name, e.g. ZDF, while the channel list is visible."))

        ueberschrift(mehr, tr("Hinweis im Bild zeigen", "Show a note on screen"))
        val hinweisFeld = EditText(this).apply {
            hint = tr("z. B. Essen ist fertig", "e.g. Dinner is ready")
            setSingleLine()
        }
        mehr.addView(hinweisFeld)
        reihe(mehr, listOf(knopf(tr("Zeigen", "Show")) {
            val text = hinweisFeld.text.toString().trim()
            if (text.isEmpty()) kurz(tr("Erst einen Text eintragen.", "Enter a text first.")) else befehl("notify", text) { kurz(tr("Steht 10 Sekunden oben im Bild.", "Shows for 10 seconds at the top of the screen.")); hinweisFeld.text.clear() }
        }))

        // ---------- Einrichtung ----------
        ueberschrift(einrichtung, tr("Beim Einschalten zeigen", "Show at power-on"))
        val start = HandyLogik.START_MODI.map { (wert, name) -> merken(startKnoepfe, wert, knopf(name) { befehl("start_mode", wert) }) }
        reihe(einrichtung, start.take(2))
        reihe(einrichtung, start.drop(2))
        hinweis(einrichtung, tr("Was nach dem Einschalten des Beamers erscheint.", "What appears after the TV or projector is switched on."))

        updateBox = box(einrichtung)
        ueberschrift(updateBox, "Updates")
        updateText = TextView(this).apply { setPadding(0, dp(4), 0, dp(4)) }
        updateBox.addView(updateText)
        neuerungenText = TextView(this).apply {
            setPadding(0, dp(4), 0, dp(4))
            visibility = View.GONE
        }
        updateBox.addView(neuerungenText)
        reihe(updateBox, listOf(knopf(tr("Nach Updates suchen", "Check for updates")) { befehl("update", "check") { kurz(tr("Suche nach Updates …", "Checking for updates …")) } }))
        stickUpdateKnopf = knopf(tr("Stick aktualisieren", "Update TV")) {
            befehl("update", "install") { kurz(tr("Der Stick lädt das Update. Fragt der Fernseher nach, dort bestätigen.", "The TV is downloading the update. If it asks, confirm there.")) }
        }.apply { visibility = View.GONE }
        handyUpdateKnopf = knopf(tr("Handy-App aktualisieren", "Update phone app")) { handyLaden() }.apply { visibility = View.GONE }
        reihe(updateBox, listOf(stickUpdateKnopf))
        reihe(updateBox, listOf(handyUpdateKnopf))
        hinweis(updateBox, tr("Die neue Handy-App holt der Stick von GitHub, das Handy legt sie in Downloads ab. Dort antippen und installieren.", "The TV fetches the new phone app from GitHub, the phone saves it to Downloads. Tap it there to install."))

        ueberschrift(einrichtung, tr("Verbindung", "Connection"))
        hinweis(einrichtung, tr("Zu Hause spricht die App den Stick im WLAN an, unterwegs über Tailscale. Sie nimmt von selbst die Adresse, die antwortet.", "At home the app talks to the TV on Wi-Fi, on the go via Tailscale. It picks whichever address answers."))
        zuHauseFeld = feld(einrichtung, tr("Im WLAN, z. B. 192.168.178.50", "On Wi-Fi, e.g. 192.168.178.50"), prefs.zuHause)
        unterwegsFeld = feld(einrichtung, tr("Über Tailscale, z. B. 100.101.102.103", "Via Tailscale, e.g. 100.101.102.103"), prefs.unterwegs)
        tokenFeld = feld(einrichtung, tr("Token (nur wenn auf dem Stick eins gesetzt ist)", "Token (only if one is set on the TV)"), prefs.token).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            typeface = Typeface.DEFAULT
        }
        reihe(einrichtung, listOf(
            knopf(tr("Im WLAN suchen", "Search on Wi-Fi")) { suchen(zuHauseFeld, unterwegsFeld, tokenFeld) },
            knopf(tr("Speichern", "Save")) { speichern(zuHauseFeld, unterwegsFeld, tokenFeld) },
        ))
        suchErgebnis = TextView(this).apply { setPadding(0, dp(4), 0, dp(4)) }
        einrichtung.addView(suchErgebnis)
        hinweis(einrichtung, tr("Die Tailscale-Adresse (100.…) steht in der Tailscale-App beim Stick. Spotlight auf dem Stick: Port ${HandyLogik.PORT}.", "The Tailscale address (100.…) is shown in the Tailscale app next to the TV. Spotlight on the TV: port ${HandyLogik.PORT}."))
        hinweis(einrichtung, tr("Tipps: In den Schnelleinstellungen des Handys (oben herunterwischen, Stift) gibt es die Kachel „Bild im Bild“. ", "Tips: the phone's quick settings (swipe down, pencil) have a “Picture in picture” tile. ") +
            tr("Lange aufs App-Symbol drücken bietet Bild im Bild, Vollbild, Aus und deine Favoriten direkt an.", "Long-pressing the app icon offers picture in picture, full screen, off and your favorites directly."))
        hinweis(einrichtung, "Version ${versionText()}")
        reiterZeigen(0)
        return wurzel
    }

    /** Eine Reiterseite: nur eine ist zu sehen. */
    private fun seite(halter: LinearLayout): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }.also { halter.addView(it); seiten.add(it) }

    /** Abschnitt, den der Stick per Funktionsschalter wegschalten kann. */
    private fun box(seite: LinearLayout): LinearLayout =
        LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }.also { seite.addView(it) }

    private fun reiterZeigen(i: Int) {
        aktuellerReiter = i
        seiten.forEachIndexed { j, s -> s.visibility = if (i == j) View.VISIBLE else View.GONE }
        reiter.forEachIndexed { j, b -> markieren(b, i == j) }
        scroll.scrollTo(0, 0)
    }

    private fun taste(name: String) = befehl("key", name)

    private fun tippen(feld: EditText) {
        val text = feld.text.toString()
        if (text.isEmpty()) {
            kurz(tr("Erst den Text eintragen.", "Enter the text first."))
            return
        }
        befehl("type", text) { feld.text.clear() }
    }

    /**
     * Lange aufs App-Symbol drücken: Bild im Bild, Vollbild, Aus und die ersten Favoriten.
     * Android zeigt höchstens vier bis fünf davon.
     */
    private fun verknuepfungenSetzen(favoriten: List<String>) {
        val sm = getSystemService(ShortcutManager::class.java) ?: return
        val feste = listOf(
            Triple("pip", tr("Bild im Bild", "Picture in picture"), "mode:${HandyLogik.BILD_IM_BILD}"),
            Triple("voll", tr("Vollbild", "Full screen"), "mode:${HandyLogik.VOLLBILD}"),
            Triple("aus", tr("Fenster aus", "Window off"), "mode:${HandyLogik.AUS}"),
        )
        val platz = (sm.maxShortcutCountPerActivity - feste.size).coerceAtLeast(0)
        val alle = favoriten.take(platz).map { Triple("fav_$it", it, "favorite:$it") } + feste
        val liste = alle.mapIndexed { rang, (id, titel, befehl) ->
            ShortcutInfo.Builder(this, id)
                .setShortLabel(titel.take(25))
                .setIcon(Icon.createWithResource(this, R.drawable.kachel))
                .setRank(rang)
                .setIntent(Intent(this, VerknuepfungActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(VerknuepfungActivity.BEFEHL, befehl))
                .build()
        }
        // ShortcutManager will nicht auf dem Haupt-Thread gerufen werden.
        arbeit.execute {
            try {
                sm.setDynamicShortcuts(liste)
            } catch (e: RuntimeException) {
                // Manche Startbildschirme begrenzen Änderungen; dann eben beim nächsten Mal.
            }
        }
    }

    private fun ueberschrift(spalte: LinearLayout, text: String): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(20), 0, dp(4))
        spalte.addView(this)
    }

    private fun hinweis(spalte: LinearLayout, text: String) {
        spalte.addView(TextView(this).apply {
            this.text = text
            alpha = 0.7f
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(4), 0, dp(4))
        })
    }

    private fun feld(spalte: LinearLayout, hinweis: String, wert: String): EditText = EditText(this).apply {
        hint = hinweis
        setText(wert)
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        spalte.addView(this)
    }

    private fun knopf(text: String, vorlesen: String? = null, aktion: () -> Unit): Button = Button(this).apply {
        this.text = text
        if (vorlesen != null) contentDescription = vorlesen
        isAllCaps = false
        // Eigener Hintergrund statt des Theme-Knopfs: der sah je nach Handy weiß aus, mit weißer Schrift.
        background = flaeche(KNOPF)
        backgroundTintList = null
        setTextColor(TEXT)
        minHeight = dp(48)
        setOnClickListener {
            // Gleich spürbar und sichtbar, nicht erst wenn der Stick geantwortet hat.
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val gedrueckt = this
            gruppen[gedrueckt]?.values?.forEach { markieren(it, it === gedrueckt) }
            aktion()
        }
    }

    private fun flaeche(farbe: Int) = GradientDrawable().apply {
        setColor(farbe)
        cornerRadius = dp(8).toFloat()
    }

    private fun <K> merken(karte: MutableMap<K, Button>, schluessel: K, b: Button): Button {
        karte[schluessel] = b
        gruppen[b] = karte
        return b
    }

    /** Knöpfe nebeneinander, gleich breit. */
    private fun reihe(spalte: LinearLayout, knoepfe: List<View>) {
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (k in knoepfe) {
            r.addView(k, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            })
        }
        spalte.addView(r)
    }

    private fun markieren(b: Button, an: Boolean) {
        b.background = flaeche(if (an) AKZENT else KNOPF)
        b.setTextColor(if (an) Color.BLACK else TEXT)
    }

    // ---------- Anzeige ----------

    private fun anzeigen(s: Stand, weg: String) {
        stand = s
        val modusText = HandyLogik.modusText(s.modus)
        val quelle = if (s.quelle.isNotEmpty() && s.modus != HandyLogik.AUS) " · ${s.quelle}" else ""
        zustand.text = tr("Verbunden $weg", "Connected $weg") + " · $modusText$quelle" + if (s.version.isNotEmpty()) tr("\nSpotlight ${s.version} auf dem Stick", "\nSpotlight ${s.version} on the TV") else ""
        zustand.setTextColor(TEXT)
        if (s.ladefehler.isNotEmpty()) {
            zustand.append(tr("\nFenster lädt nicht: ${s.ladefehler}", "\nWindow won't load: ${s.ladefehler}"))
            zustand.setTextColor(FEHLER)
        }
        schlafText.text = if (s.schlafIn > 0) tr("Schaltet in ${s.schlafIn} Min. ab.", "Switches off in ${s.schlafIn} min.") else tr("Aus.", "Off.")
        updatesAnzeigen(s)

        for ((m, b) in modusKnoepfe) markieren(b, m == s.modus)
        for ((breite, b) in groessenKnoepfe) markieren(b, s.modus == HandyLogik.BILD_IM_BILD && breite == s.breite)
        for ((ecke, b) in eckenKnoepfe) markieren(b, ecke == s.ecke)
        for ((stil, b) in stilKnoepfe) markieren(b, stil == s.ambiStil)
        markieren(wiederholenKnopf, s.wiederholen)
        wiederholenKnopf.text = if (s.wiederholen) tr("Wiederholen: an", "Repeat: on") else tr("Wiederholen: aus", "Repeat: off")
        ambiBox.visibility = if (s.an("ambilight")) View.VISIBLE else View.GONE
        ambiMehrBox.visibility = ambiBox.visibility
        fensterAnpassenKnopf.visibility = if (s.fensterAnpassen == null) View.GONE else View.VISIBLE
        markieren(fensterAnpassenKnopf, s.fensterAnpassen == true)
        fensterAnpassenKnopf.text = getString(if (s.fensterAnpassen == true) R.string.fenster_anpassen_an else R.string.fenster_anpassen_aus)
        markieren(kinoKnopf, s.ambiAuto)
        kinoKnopf.text = if (s.ambiAuto) tr("Kino-Automatik: an", "Cinema automation: on") else tr("Kino-Automatik: aus", "Cinema automation: off")
        markieren(dezentAutoKnopf, s.dezentAuto)
        dezentAutoKnopf.text = if (s.dezentAuto) tr("Von selbst dezent: an", "Subtle by itself: on") else tr("Von selbst dezent: aus", "Subtle by itself: off")
        for ((wert, b) in zoomKnoepfe) markieren(b, when (wert) { "anpassen" -> s.zoom == 0; "normal" -> s.zoom == 100; else -> false })
        lautstaerkeText.text = if (s.lautstaerke >= 0) tr("Lautstärke: ${s.lautstaerke} %", "Volume: ${s.lautstaerke} %") else tr("Lautstärke", "Volume")

        updateBox.visibility = if (s.an("updates")) View.VISIBLE else View.GONE
        markieren(ambiAn, s.ambilight)
        markieren(ambiAus, !s.ambilight)
        ambiAn.text = if (s.ambilight && !s.ambiLaeuft) tr("An (startet …)", "On (starting …)") else tr("An", "On")
        for ((wert, b) in ambiQuelleKnoepfe) markieren(b, wert == s.ambiQuelle)
        for ((wert, b) in startKnoepfe) markieren(b, wert == s.startModus)
        if (!ziehtGerade) {
            helligkeit.progress = (s.ambiHelligkeit - 5).coerceIn(0, 95)
            helligkeitText.text = tr("Höchste Helligkeit: ${s.ambiHelligkeit} %", "Maximum brightness: ${s.ambiHelligkeit} %")
        }

        if (s.quellen != quellenListe) {
            quellenListe = s.quellen
            quellenReihe.removeAllViews()
            quellenKnoepfe.clear()
            val knoepfe = s.quellen.map { name -> merken(quellenKnoepfe, name, knopf(name) { befehl("source", name) }
                .apply { setOnLongClickListener { quelleMerken(name); true } }) } +
                knopf(tr("Nächste ›", "Next ›")) { befehl("next") }
            knoepfe.chunked(2).forEach { reihe(quellenReihe, it) }
        }
        for ((name, b) in quellenKnoepfe) markieren(b, s.modus != HandyLogik.AUS && name == s.quelle)

        if (s.favoriten != favoritenListe) {
            favoritenListe = s.favoriten
            verknuepfungenSetzen(s.favoriten)
            favoritenReihe.removeAllViews()
            if (s.favoriten.isEmpty()) {
                hinweis(favoritenReihe, tr("Noch keine. Stell Größe, Ecke, Quelle und Modus ein und merk sie dir unten unter einem Namen.", "None yet. Set size, corner, source and mode, then save them below under a name."))
            } else {
                s.favoriten.map { name ->
                    knopf(name) { befehl("favorite", name) }.apply {
                        setOnLongClickListener { favoritLoeschen(name); true }
                    }
                }.chunked(2).forEach { reihe(favoritenReihe, it) }
                hinweis(favoritenReihe, tr("Lange drücken zum Löschen.", "Long press to delete."))
            }
        }
    }

    private fun updatesAnzeigen(s: Stand) {
        val eigene = versionText()
        val stick = HandyLogik.version(s.version) ?: "?"
        updateText.text = tr("Stick: $stick · Handy: $eigene", "TV: $stick · Phone: $eigene") + if (s.updateZustand.isNotEmpty()) "\n${s.updateZustand}" else ""
        val stickNeu = s.updateNeu?.takeIf { HandyLogik.neuer(s.version, it) }
        stickUpdateKnopf.visibility = if (stickNeu != null) View.VISIBLE else View.GONE
        stickUpdateKnopf.text = tr("Stick auf $stickNeu aktualisieren", "Update TV to $stickNeu")
        markieren(stickUpdateKnopf, stickNeu != null)
        val handyNeu = HandyLogik.handyUpdate(eigene, s)
        handyUpdateKnopf.visibility = if (handyNeu != null) View.VISIBLE else View.GONE
        if (!laedtHandy) handyUpdateKnopf.text = tr("Handy-App $handyNeu laden", "Download phone app $handyNeu")
        handyUpdateKnopf.tag = handyNeu
        markieren(handyUpdateKnopf, handyNeu != null)
        val neu = s.updateNeuerungen.takeIf { it.isNotBlank() && (stickNeu != null || handyNeu != null) }
        neuerungenText.visibility = if (neu != null) View.VISIBLE else View.GONE
        neuerungenText.text = tr("Neu darin:\n$neu", "What's new:\n$neu")
    }

    /**
     * Holt die neue Handy-App über den Stick: Der lädt sie mit seinem GitHub-Token, das Handy braucht
     * keine Anmeldung. Solange der Stick noch lädt, antwortet er 202; dann alle 2 Sekunden nachfragen.
     * Kennt der Stick das noch nicht (vor 1.14.0), geht es wie früher über den Browser.
     */
    private fun handyLaden() {
        val version = handyUpdateKnopf.tag as? String ?: return
        if (laedtHandy) return
        laedtHandy = true
        handyUpdateKnopf.text = tr("Lädt über den Stick …", "Downloading via the TV …")
        val ziel = File(cacheDir, "spotlight-handy.apk")
        arbeit.execute {
            var a = verbindung.laden(HandyLogik.handyApkPfad(version), ziel, applicationContext)
            var versuche = 0
            while (a.code == 202 && versuche++ < 90 && !Thread.currentThread().isInterrupted) {
                try { Thread.sleep(2000) } catch (e: InterruptedException) { break }
                a = verbindung.laden(HandyLogik.handyApkPfad(version), ziel, applicationContext)
            }
            main.post {
                if (isDestroyed) return@post
                laedtHandy = false
                handyUpdateKnopf.text = tr("Handy-App $version laden", "Download phone app $version")
                when {
                    a.code == 200 -> try {
                        Installieren.ablegen(this, ziel, version)?.let { kurz(it) } ?: imBrowser(version)
                    } catch (e: Exception) {
                        kurz(tr("Ablegen ging nicht: ${e.message}", "Saving failed: ${e.message}"))
                    }
                    a.code == 404 -> imBrowser(version)
                    a.code == 202 -> kurz(tr("Der Stick lädt noch. Bitte gleich nochmal tippen.", "The TV is still downloading. Please tap again shortly."))
                    else -> kurz(a.problem() ?: tr("Laden ging nicht.", "Download failed."))
                }
            }
        }
    }

    /** Download der Handy-App bei GitHub im Browser (Stick vor 1.14.0 oder Android vor 10). */
    private fun imBrowser(version: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(HandyLogik.handyApk(version))))
        } catch (e: ActivityNotFoundException) {
            kurz(tr("Kein Browser gefunden.", "No browser found."))
        }
    }

    private fun problemZeigen(text: String) {
        zustand.text = text
        zustand.setTextColor(FEHLER)
    }

    // ---------- Befehle ----------

    private fun zustandHolen() {
        if (!prefs.eingerichtet || !fragtGerade.compareAndSet(false, true)) return
        arbeit.execute {
            val a = verbindung.senden("/status", applicationContext)
            fragtGerade.set(false)
            val s = if (a.ok) HandyLogik.stand(a.text) else null
            main.post {
                if (isDestroyed) return@post
                when {
                    s != null -> anzeigen(s, verbindung.weg(a.ueber))
                    a.ok -> problemZeigen(tr("Unter dieser Adresse antwortet etwas anderes als Spotlight.", "Something other than Spotlight answers at this address."))
                    else -> problemZeigen(a.problem() ?: "")
                }
            }
        }
    }

    private fun vorschauHolen() {
        if (!prefs.eingerichtet || !holtVorschau.compareAndSet(false, true)) return
        arbeit.execute {
            val a = verbindung.senden("/ambilight_preview", applicationContext)
            holtVorschau.set(false)
            val v = if (a.ok) HandyLogik.ambiVorschau(a.text) else null
            main.post {
                if (isDestroyed) return@post
                when {
                    v != null -> vorschauZeigen(v)
                    a.code == 404 -> vorschauLeer(getString(R.string.vorschau_alt))
                    else -> Unit // Verbindungsproblem: zeigt schon die Zeile oben.
                }
            }
        }
    }

    private fun vorschauLeer(text: String) {
        vorschauBild.visibility = View.GONE
        vorschauFarben.removeAllViews()
        vorschauText.text = text
    }

    private fun vorschauZeigen(v: AmbiVorschau) {
        if (!v.laeuft) { vorschauLeer(getString(R.string.vorschau_aus)); return }
        val punkte = v.bild
        if (punkte == null) {
            vorschauBild.visibility = View.GONE
            vorschauText.text = getString(R.string.vorschau_warte)
        } else {
            vorschauBild.setImageBitmap(vorschauBitmap(v, punkte))
            vorschauBild.visibility = View.VISIBLE
            vorschauText.text = listOfNotNull(
                v.zustand.ifEmpty { null },
                v.filmHelligkeit?.let { getString(R.string.vorschau_film, it, v.fensterAbdunkeln) },
            ).joinToString(" · ")
        }
        vorschauFarben.removeAllViews()
        for (z in v.zonen) {
            val namen = z.lichter.joinToString(", ") { HandyLogik.lampenName(it) }
            val name = if (z.seite != null) getString(R.string.vorschau_seite, namen, z.seite) else namen
            val zeile = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            zeile.addView(View(this).apply {
                background = GradientDrawable().apply {
                    setColor(if (z.farbe != null) Color.rgb((z.farbe shr 16) and 0xFF, (z.farbe shr 8) and 0xFF, z.farbe and 0xFF) else KNOPF)
                    cornerRadius = dp(14).toFloat()
                    setStroke(dp(1), 0x66FFFFFF)
                }
                // Gedämpft wie die Lampe: dunkle Farbe bei wenig Helligkeit.
                alpha = (z.helligkeit ?: 100).coerceIn(15, 100) / 100f
            }, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(10) })
            zeile.addView(TextView(this).apply {
                text = if (z.farbe != null && z.helligkeit != null) getString(R.string.vorschau_farbe, name, z.helligkeit) else getString(R.string.vorschau_keine_farbe, name)
            })
            vorschauFarben.addView(zeile)
        }
    }

    /** Das kleine Bild groß und kantig (ohne Weichzeichnen), das Spotlight-Fenster als Rahmen. */
    private fun vorschauBitmap(v: AmbiVorschau, punkte: IntArray): Bitmap {
        val klein = Bitmap.createBitmap(v.breite, v.hoehe, Bitmap.Config.ARGB_8888)
        klein.setPixels(IntArray(punkte.size) { punkte[it] or 0xFF000000.toInt() }, 0, v.breite, 0, 0, v.breite, v.hoehe)
        val faktor = VORSCHAU_FAKTOR
        val gross = Bitmap.createScaledBitmap(klein, v.breite * faktor, v.hoehe * faktor, false)
        val f = v.fenster ?: return gross
        val bunt = if (gross.isMutable) gross else gross.copy(Bitmap.Config.ARGB_8888, true)
        val stift = Paint().apply { style = Paint.Style.STROKE; strokeWidth = faktor / 2f; color = AKZENT }
        Canvas(bunt).drawRect(f[0] * faktor.toFloat(), f[1] * faktor.toFloat(), f[2] * faktor.toFloat(), f[3] * faktor.toFloat(), stift)
        return bunt
    }

    private fun befehl(cmd: String, wert: String? = null, danach: () -> Unit = {}) {
        if (!prefs.eingerichtet) {
            kurz(tr("Erst unter „Einrichtung“ den Stick eintragen.", "Enter the TV under “Setup” first."))
            return
        }
        arbeit.execute {
            val a = verbindung.senden(HandyLogik.befehl(cmd, wert), applicationContext)
            main.post {
                if (isDestroyed) return@post
                val problem = if (cmd == "update" && a.code == 404) {
                    tr("Spotlight auf dem Stick ist zu alt für Updates per Knopf (erst ab 1.13.0). Einmal von Hand aktualisieren.", "Spotlight on the TV is too old for one-tap updates (from 1.13.0). Update it once by hand.")
                } else if (a.code == 404) {
                    tr("Das kann Spotlight auf dem Stick noch nicht. Bitte den Stick aktualisieren.", "Spotlight on the TV can't do that yet. Please update the TV.")
                } else {
                    a.problem()
                }
                if (problem != null) {
                    kurz(problem)
                } else {
                    danach()
                    if (cmd == "update" && wert == "check") main.postDelayed({ if (sichtbar) zustandHolen() }, 3000)
                    if (cmd == "ambilight" && a.code == 202) kurz(tr("Ambilight startet. Fragt der Fernseher nach der Aufnahme, dort bestätigen.", "Ambilight is starting. If the TV asks about screen capture, confirm there."))
                }
                if (sichtbar) zustandHolen()
            }
        }
    }

    private fun linkOeffnen() {
        val eingabe = linkFeld.text.toString().trim()
        val link = HandyLogik.linkAusText(eingabe) ?: eingabe.ifEmpty { null }
        if (link == null) {
            kurz(tr("Erst einen Link eintragen oder einfügen.", "Enter or paste a link first."))
            return
        }
        befehl("url", link) { kurz(tr("Im Fenster geöffnet.", "Opened in the window.")) }
    }

    private fun einfuegen() {
        val cm = getSystemService(ClipboardManager::class.java)
        val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        val link = HandyLogik.linkAusText(text)
        if (link == null) kurz(tr("In der Zwischenablage ist kein Link.", "There is no link on the clipboard.")) else linkFeld.setText(link)
    }

    /** Lange auf eine Quelle drücken: Die Seite, die gerade im Fenster ist, wird ihre feste Adresse. */
    private fun quelleMerken(name: String) {
        val url = stand?.url.orEmpty()
        val was = if (url.isEmpty()) tr("die Seite, die gerade im Fenster ist,", "the page currently in the window") else tr("die Seite, die gerade im Fenster ist ($url),", "the page currently in the window ($url)")
        AlertDialog.Builder(this)
            .setTitle(tr("Als „$name“ merken?", "Save as “$name”?"))
            .setMessage(tr("Ab jetzt öffnet „$name“ direkt $was statt der bisherigen Adresse.", "From now on “$name” opens $was instead of the previous address."))
            .setPositiveButton(tr("Merken", "Save")) { _, _ -> befehl("source_save", name) { kurz(tr("„$name“ öffnet jetzt diese Seite.", "“$name” now opens this page.")) } }
            .setNegativeButton(tr("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun favoritLoeschen(name: String) {
        AlertDialog.Builder(this)
            .setMessage(tr("Favorit „$name“ löschen?", "Delete favorite “$name”?"))
            .setPositiveButton(tr("Löschen", "Delete")) { _, _ -> befehl("favorite_delete", name) }
            .setNegativeButton(tr("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun speichern(zuHause: EditText, unterwegs: EditText, token: EditText) {
        val a = zuHause.text.toString()
        val b = unterwegs.text.toString()
        for ((feld, text) in listOf(zuHause to a, unterwegs to b)) {
            if (text.isNotBlank() && HandyLogik.grundadresse(text) == null) {
                feld.error = tr("Bitte nur die IP-Adresse, z. B. 192.168.178.50", "Just the IP address, please, e.g. 192.168.178.50")
                return
            }
        }
        if (a.isBlank() && b.isBlank()) {
            zuHause.error = tr("Mindestens eine Adresse eintragen", "Enter at least one address")
            return
        }
        prefs.zuHause = a
        prefs.unterwegs = b
        prefs.token = token.text.toString()
        prefs.zuletzt = ""
        kurz("Gespeichert.")
        zustand.text = tr("Verbinde …", "Connecting …")
        zustand.setTextColor(TEXT)
        zustandHolen()
    }

    private fun suchen(zuHause: EditText, unterwegs: EditText, token: EditText) {
        val t = token.text.toString().trim()
        val uebersicht = Verbindung.netzUebersicht(applicationContext).ifEmpty { "keine" }
        if (Verbindung.eigeneWlanAdresse(applicationContext) == null) {
            suchErgebnis.text = tr("Das Handy ist gerade nicht im WLAN. Zum Suchen bitte ins WLAN, in dem auch der Stick ist.\nNetze des Handys: $uebersicht", "The phone is not on Wi-Fi. To search, join the Wi-Fi the TV is on.\nPhone networks: $uebersicht")
            return
        }
        suchErgebnis.text = tr("Suche Spotlight im WLAN …\nNetze des Handys: $uebersicht", "Looking for Spotlight on Wi-Fi …\nPhone networks: $uebersicht")
        arbeit.execute {
            val ergebnis = Verbindung.suchen(applicationContext, t, zuHause.text.toString().ifBlank { prefs.zuHause })
            main.post {
                if (isDestroyed) return@post
                val ip = ergebnis.ip
                val durchsucht = ergebnis.netze.joinToString(", ")
                if (ip != null && ergebnis.ueberRouter) {
                    zuHause.setText(ip)
                    suchErgebnis.text = tr("Der Stick antwortet unter $ip. Er ist in einem anderen Netz als das Handy ", "The TV answers at $ip. It is on a different network than the phone ") +
                        tr("($durchsucht), dein Router verbindet beide. Alles in Ordnung.\nNetze des Handys: $uebersicht", "($durchsucht); your router connects both. All good.\nPhone networks: $uebersicht")
                    speichern(zuHause, unterwegs, token)
                } else if (ip != null) {
                    zuHause.setText(ip)
                    suchErgebnis.text = tr("Gefunden: $ip – gespeichert.", "Found: $ip – saved.")
                    speichern(zuHause, unterwegs, token)
                } else {
                    val stickNetz = HandyLogik.netz24(HandyLogik.host(HandyLogik.grundadresse(prefs.zuHause)))
                    val anderes = stickNetz != null && ergebnis.netze.none { it == "$stickNetz.x" }
                    suchErgebnis.text = (if (anderes) {
                        tr("Das Handy ist in einem anderen WLAN ($durchsucht) als der Stick ($stickNetz.x). ", "The phone is on a different Wi-Fi ($durchsucht) than the TV ($stickNetz.x). ") +
                            tr("Bitte das Handy ins WLAN des Sticks bringen. Unterwegs-Adresse (Tailscale) geht trotzdem.", "Please join the TV's Wi-Fi. The on-the-go address (Tailscale) still works.")
                    } else {
                        tr("In $durchsucht antwortet kein Spotlight. Läuft die App auf dem Stick? Sonst die Adresse von Hand eintragen.", "No Spotlight answers in $durchsucht. Is the app running on the TV? Otherwise enter the address by hand.")
                    }) + tr("\nNetze des Handys: $uebersicht", "\nPhone networks: $uebersicht")
                }
            }
        }
    }

    // ---------- Kleinkram ----------

    private var letzteMeldung: Toast? = null

    /** Kurze Rückmeldung. Eine neue ersetzt die vorige, damit sich bei schnellem Tippen nichts staut. */
    private fun kurz(text: String) {
        letzteMeldung?.cancel()
        val dauer = if (text.length > 40) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        letzteMeldung = Toast.makeText(this, text, dauer).also { it.show() }
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun versionText(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    companion object {
        /** Namen für Knöpfe, deren Aufschrift nur ein Zeichen ist; Schlüssel ist der Wert des Befehls. */
        private val VORLESEN get() = mapOf(
            "previous" to tr("Vorheriges Video", "Previous video"),
            "pause" to "Pause",
            "play" to tr("Weiter abspielen", "Play"),
            "next" to tr("Nächstes Video", "Next video"),
            "rewind" to tr("10 Sekunden zurück", "Back 10 seconds"),
            "forward" to tr("10 Sekunden vor", "Forward 10 seconds"),
            "leiser" to tr("Leiser", "Quieter"),
            "stumm" to tr("Stumm schalten", "Mute"),
            "lauter" to tr("Lauter", "Louder"),
        )

        private val REITER get() = listOf(tr("Steuern", "Control"), tr("Mehr", "More"), tr("Einrichtung", "Setup"))
        private const val VORSCHAU_FAKTOR = 16
        private const val AKZENT = 0xFF41BDF5.toInt()
        private const val KNOPF = 0xFF4A4A50.toInt()
        private const val TEXT = 0xFFFFFFFF.toInt()
        private const val FEHLER = 0xFFFF8A80.toInt()
    }
}
