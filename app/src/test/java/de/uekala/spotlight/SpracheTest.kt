package de.uekala.spotlight

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SpracheTest {

    @After
    fun zurueck() { Sprache.englisch = false }

    @Test
    fun `deutsch nur bei deutscher systemsprache`() {
        Sprache.waehlen(Locale.GERMANY)
        assertFalse(Sprache.englisch)
        Sprache.waehlen(Locale("de", "AT"))
        assertFalse(Sprache.englisch)
        Sprache.waehlen(Locale.US)
        assertTrue(Sprache.englisch)
        Sprache.waehlen(Locale.FRANCE)
        assertTrue(Sprache.englisch)
    }

    @Test
    fun `einrichtungsseite auf englisch, werte bleiben deutsch`() {
        Sprache.englisch = true
        val e = Einstellungen("A = http://a", Logik.quellen("A = http://a"), 0, true, "unten links", 30, 35, 95, true, "", "1.30.0")
        val seite = Einrichtung.seite(e)
        assertTrue(seite.contains("<html lang=\"en\">"))
        assertTrue(seite.contains("<h2>Settings</h2>"))
        assertTrue(seite.contains("<option value=\"unten links\" selected>bottom left</option>"))
        assertTrue(seite.contains("value=\"bild im bild\"><button class=\"an\">Picture in picture</button>"))
        assertFalse(seite.contains("Einrichten"))
        assertEquals("Updates from GitHub", Funktionen.gibt("updates")!!.titel())
        assertTrue(Logik.fehlerSeite("jellyfin", "timeout", "", 30).contains("jellyfin is not responding"))
    }

    @Test
    fun `ohne wahl bleibt alles deutsch`() {
        val e = Einstellungen("", emptyList(), 0, false, "oben rechts", 30, 35, 95, true, "", "1.30.0")
        val seite = Einrichtung.seite(e)
        assertTrue(seite.contains("<html lang=\"de\">"))
        assertTrue(seite.contains("<h2>Einrichten</h2>"))
    }
}
