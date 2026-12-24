package data.conversation

import kotlin.test.Test
import kotlin.test.assertEquals

class VoiceBoostTest {

    @Test
    fun `apply lifts a soft voice and leaves a loud one alone`() {
        val boost = VoiceBoost()

        assertEquals(0.1f, boost.apply(floatArrayOf(0.01f)).single(), 0.001f)
        assertEquals(-0.9f, boost.apply(floatArrayOf(-0.9f)).single(), 0.001f)
        // Same turn: the gain set by the loud sample stays
        assertEquals(0.01f, boost.apply(floatArrayOf(0.01f)).single(), 0.001f)
    }
}
