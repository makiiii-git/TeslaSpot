package io.github.makiiii_git.tsunaguruma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TutorialFlowTest {
    @Test
    fun firstLaunchStartsAtWelcome() {
        assertEquals(TutorialPage.WELCOME, TutorialFlow.pageOnLaunch(TutorialFlow.NOT_STARTED, alreadySetUp = false))
    }

    @Test
    fun updateFromOlderVersionSkipsTutorial() {
        assertNull(TutorialFlow.pageOnLaunch(TutorialFlow.NOT_STARTED, alreadySetUp = true))
    }

    /** 途中で車を登録した後に閉じても、続きから出る。 */
    @Test
    fun resumesWhereItWasClosed() {
        for (page in TutorialPage.entries) {
            assertEquals(page, TutorialFlow.pageOnLaunch(page.ordinal, alreadySetUp = true))
        }
    }

    @Test
    fun doneIsNotShownAgain() {
        assertNull(TutorialFlow.pageOnLaunch(TutorialFlow.DONE, alreadySetUp = false))
    }

    @Test
    fun nextAndPreviousStopAtTheEnds() {
        assertNull(TutorialFlow.previous(TutorialPage.WELCOME))
        assertEquals(TutorialPage.CAR, TutorialFlow.next(TutorialPage.WELCOME))
        assertEquals(TutorialPage.NOTIFICATION, TutorialFlow.previous(TutorialPage.FINISH))
        assertNull(TutorialFlow.next(TutorialPage.FINISH))
    }
}
