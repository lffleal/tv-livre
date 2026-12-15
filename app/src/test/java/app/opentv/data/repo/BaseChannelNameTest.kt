package app.opentv.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** "Puxar atrás" finds the recorded copy of a channel by its name without quality words. */
class BaseChannelNameTest {

    @Test
    fun `copies of the same channel share a name`() {
        val names = listOf(
            "SPORT TV 2 HD", "PT: SPORT TV 2 FHD", "PT | Sport TV 2 LOW", "|PT| SPORTTV 2 HQ",
            "PT - Sport TV 2 1080p", "SPORT TV 2 ᴴᴰ", "Sport TV 2 (PT)", "PT ➾ SPORT TV 2 HEVC",
        )
        names.forEach { assertEquals(it, "sporttv2", baseChannelName(it)) }
    }

    @Test
    fun `different channels stay apart`() {
        assertNotEquals(baseChannelName("Sport TV 1 HD"), baseChannelName("Sport TV 2 HD"))
        assertNotEquals(baseChannelName("SIC Notícias"), baseChannelName("SIC"))
        assertEquals("sicnotícias", baseChannelName("SIC - Notícias HD"))
        assertNotEquals(baseChannelName("Eleven 1"), baseChannelName("Eleven 2"))
    }
}
