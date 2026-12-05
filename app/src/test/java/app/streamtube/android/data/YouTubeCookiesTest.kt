package app.streamtube.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeCookiesTest {

    @Test
    fun `normalizes a pasted cookie header`() {
        val raw = "Cookie: SID=abc;  HSID=def;\n SAPISID=ghi "
        assertEquals("SID=abc; HSID=def; SAPISID=ghi", YouTubeCookies.normalize(raw))
    }

    @Test
    fun `drops fragments without a value`() {
        assertEquals("SID=abc; HSID=def", YouTubeCookies.normalize("SID=abc; broken; HSID=def;"))
    }

    @Test
    fun `rejects an empty cookie header`() {
        assertNull(YouTubeCookies.normalize(null))
        assertNull(YouTubeCookies.normalize(""))
        assertNull(YouTubeCookies.normalize("Cookie:"))
        assertNull(YouTubeCookies.normalize("broken; values"))
    }

    @Test
    fun `builds the sapisid hash`() {
        val header = YouTubeCookies.sapisidHash("SID=x; SAPISID=abc123", timestampSeconds = 1700000000)
        assertEquals("SAPISIDHASH 1700000000_9e5071f149fc514366f78b22d1a169786d40ed32", header)
    }

    @Test
    fun `falls back to the secure cookie`() {
        val header = YouTubeCookies.sapisidHash(
            "__Secure-3PAPISID=abc123",
            timestampSeconds = 1700000000,
        )
        assertEquals(
            "__Secure-3PAPISIDHASH 1700000000_9e5071f149fc514366f78b22d1a169786d40ed32",
            header,
        )
    }

    @Test
    fun `has no hash without sapisid`() {
        assertNull(YouTubeCookies.sapisidHash("SID=x; HSID=y"))
    }

    @Test
    fun `limits authentication to youtube hosts`() {
        assertEquals(true, YouTubeCookies.isYouTubeHost("www.youtube.com"))
        assertEquals(true, YouTubeCookies.isYouTubeHost("youtubei.googleapis.com"))
        assertEquals(false, YouTubeCookies.isYouTubeHost("i.ytimg.com"))
        assertEquals(false, YouTubeCookies.isYouTubeHost("notyoutube.com"))
    }
}
