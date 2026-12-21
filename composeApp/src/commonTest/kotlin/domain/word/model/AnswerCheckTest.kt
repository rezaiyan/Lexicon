package domain.word.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnswerCheckTest {

    @Test
    fun `case punctuation and a leading article or to are ignored`() {
        assertTrue(AnswerCheck.matches("The Train!", "train"))
        assertTrue(AnswerCheck.matches("miss", "to miss"))
        assertTrue(AnswerCheck.matches("Termin", "der Termin"))
    }

    @Test
    fun `any one of several meanings counts`() {
        assertTrue(AnswerCheck.matches("actually", "actually, in fact"))
        assertTrue(AnswerCheck.matches("in fact", "actually; in fact"))
        assertTrue(AnswerCheck.matches("delicious", "tasty / delicious"))
    }

    @Test
    fun `one typo is forgiven only in longer words`() {
        assertTrue(AnswerCheck.matches("delicous", "delicious"))
        assertFalse(AnswerCheck.matches("cot", "cat"))
        assertFalse(AnswerCheck.matches("delic", "delicious"))
    }

    @Test
    fun `a blank or wrong answer does not match`() {
        assertFalse(AnswerCheck.matches("  ", "train"))
        assertFalse(AnswerCheck.matches("bus", "train"))
    }
}
