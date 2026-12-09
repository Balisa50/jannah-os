package com.jannahos.siraj.flow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Excerpts of narrations as worded in the bundled edition (Muslim 6643, Muslim 4431). */
class ForwardCheckTest {
    private val strongMan = "Abu Huraira reported Allah's Messenger (ﷺ) as saying:The strong-man is not one who " +
        "wrestles well but the strong man is one who controls himself when he is in a fit of rage"
    private val maiz = "go back and ask forgiveness of Allah and turn to Him in repentance. He made pronouncement " +
        "about him and he was stoned to death. The people had been (divided) into two groups about him. One of them " +
        "said: He has been undone for his sins had encompassed him, whereas another said: There is no repentance " +
        "more excellent than the repentance of Ma'iz. Ask forgiveness for Ma'iz b. Malik. They said: May Allah forgive"

    private fun share(message: String, hadith: String) = ForwardCheck.shared(ForwardCheck.runs(message), hadith)

    @Test
    fun aForwardedAuthenticHadithIsFoundDespiteSmallWordingChanges() {
        val forward = "The Prophet said: The strong man is not the one who wrestles well, but the strong man is " +
            "the one who controls himself when angry. Please share!"
        assertTrue(ForwardCheck.isMatch(share(forward, strongMan)))
    }

    @Test
    fun aChainMessageDoesNotBorrowAnAuthenticNarrationsWords() {
        // Bag-of-words matching scored this 0.78 against Muslim 4431: the reason runs are used.
        val chain = "Allah will forgive all your sins if you forward this to 7 groups before maghrib"
        assertFalse(ForwardCheck.isMatch(share(chain, maiz)))
        assertFalse(ForwardCheck.isMatch(share("Whoever shares this message with 10 people will hear good news within 3 days", maiz)))
    }

    @Test
    fun tooLittleTextIsNotChecked() {
        assertFalse(ForwardCheck.checkable("be patient"))
        assertTrue(ForwardCheck.checkable("the strong man controls himself when angry"))
    }
}
