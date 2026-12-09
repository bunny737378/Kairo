package wot.kairo

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun applicationId_isMigratedToWotKairo() {
        assertEquals("wot.kairo", BuildConfig.APPLICATION_ID)
    }
}
