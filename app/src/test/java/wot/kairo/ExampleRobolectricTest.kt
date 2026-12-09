package wot.kairo

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExampleRobolectricTest {
    @Test
    fun appContext_matchesWotKairoPackage() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals("wot.kairo", ctx.packageName)
    }
}
