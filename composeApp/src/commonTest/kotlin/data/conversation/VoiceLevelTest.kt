package data.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoiceLevelTest {

    @Test
    fun `louder speech gives a higher level that stays within 0 and 1`() {
        assertEquals(0f, VoiceLevel.of(FloatArray(0)))
        assertEquals(0f, VoiceLevel.of(FloatArray(512)))
        val quiet = VoiceLevel.of(FloatArray(512) { 0.02f })
        val normal = VoiceLevel.of(FloatArray(512) { 0.07f })

        assertTrue(quiet in 0.1f..normal)
        assertTrue(normal < 1f)
        assertEquals(1f, VoiceLevel.of(FloatArray(512) { -0.9f }))
    }
}
