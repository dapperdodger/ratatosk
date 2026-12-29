package app.ratatosk

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ManifestTest {
    @Test fun asksForNoPermissions() {
        val c = InstrumentationRegistry.getInstrumentation().targetContext
        val asked = c.packageManager.getPackageInfo(c.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            .requestedPermissions.orEmpty().toList()
        // AndroidX adds this one to keep other apps out of our own receivers. It grants the app nothing.
        assertEquals(emptyList<String>(), asked - "${c.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
    }
}
