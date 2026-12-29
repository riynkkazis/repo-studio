package app.riynkk.repostudio

import app.riynkk.repostudio.data.AppLogStore
import app.riynkk.repostudio.data.LogLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogStoreTest {

    @Test
    fun recordsLogsAndBuildsReport() {
        AppLogStore.clear()
        AppLogStore.record(LogLevel.INFO, "Sync", "Mulai cek repository")
        AppLogStore.record(LogLevel.ERROR, "Asset", "Gagal decode PNG", IllegalStateException("corrupt"))

        val logs = AppLogStore.getEntries()
        assertEquals(2, logs.size)
        assertEquals(LogLevel.ERROR, logs.first().level)

        val report = AppLogStore.buildReportText(appVersion = "2.1.0", customNote = "Gambar gagal dibuka")
        assertTrue(report.contains("Gambar gagal dibuka"))
        assertTrue(report.contains("Gagal decode PNG"))
    }
}
