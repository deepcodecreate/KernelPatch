package su.kernelpatch.deepcode.test

import android.os.ParcelFileDescriptor.AutoCloseInputStream
import androidx.annotation.Keep
import androidx.test.ext.junit.runners.AndroidJUnit4
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.model.su.SuPolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith

@Keep
@RunWith(AndroidJUnit4::class)
class SmokeTest : TestCommon {

    companion object {
        @BeforeClass
        @JvmStatic
        fun before() = TestCommon.prerequisite()
    }

    @Test
    fun testZygisk() {
        assertTrue("Zygisk should be enabled", Info.isZygiskEnabled)
    }

    @Test
    fun testSu() {
        val policy = SuPolicy(
            uid = 2000,
            policy = SuPolicy.ALLOW,
            logging = false,
            notification = false,
        )
        runBlocking {
            ServiceLocator.policyDB.update(policy)
        }

        val pfd = uiAutomation.executeShellCommand("su -c id")

        AutoCloseInputStream(pfd).reader().use {
            assertTrue(
                "Cannot grant root permission from shell",
                it.readText().contains("uid=0")
            )
        }
    }
}
