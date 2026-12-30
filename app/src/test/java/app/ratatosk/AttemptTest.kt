package app.ratatosk

import android.database.sqlite.SQLiteFullException
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/** A full disk must not close the app while someone is only reading. */
@RunWith(AndroidJUnit4::class)
class AttemptTest {
    private val uncaught = AtomicInteger()
    private val failed = AtomicInteger()
    private val scope = CoroutineScope(SupervisorJob() + CoroutineExceptionHandler { _, _ -> uncaught.incrementAndGet() })
    private fun run(block: suspend () -> Unit) = runBlocking { val job: Job = scope.attempt({ failed.incrementAndGet() }, block = block); job.join() }

    @Test fun aFullDiskIsReportedAndNothingElse() {
        run { throw SQLiteFullException() }
        run { throw IOException("No space left on device") }
        assertEquals(2 to 0, failed.get() to uncaught.get())
    }

    @Test fun successReportsNothing() {
        run { }
        assertEquals(0 to 0, failed.get() to uncaught.get())
    }

    @Test fun mistakesInTheAppStillShow() {
        run { error("bug") }
        assertEquals(0 to 1, failed.get() to uncaught.get())
    }
}
